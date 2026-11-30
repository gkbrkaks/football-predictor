package com.footballpredictor.service;

import com.footballpredictor.dto.request.CreateLeagueRequest;
import com.footballpredictor.dto.request.JoinLeagueRequest;
import com.footballpredictor.dto.request.RegisterRequest;
import com.footballpredictor.dto.response.LeagueResponse;
import com.footballpredictor.entity.CreditWallet;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.CreditTransactionType;
import com.footballpredictor.enums.LeagueType;
import com.footballpredictor.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "football.sync.enabled=false")
@ActiveProfiles("test")
@Transactional
class WeeklyCreditIntegrationTest {

    @Autowired AuthService authService;
    @Autowired LeagueService leagueService;
    @Autowired AccountDeletionService accountDeletionService;
    @Autowired UserRepository userRepository;
    @Autowired CreditWalletRepository walletRepository;
    @Autowired CreditBonusGrantRepository grantRepository;
    @Autowired CreditWalletService walletService;
    @Autowired NotificationService notificationService;
    @Autowired LeagueMemberRepository memberRepository;
    @Autowired LeagueRepository leagueRepository;
    @Autowired JdbcTemplate jdbc;

    @Test
    void signUpAndJoiningGive1000AndEveryMondayAdds1000PerLeague() {
        User ali = register("ali");
        User ayse = register("ayse");
        LeagueResponse ofis = leagueService.createLeague(ali, league("Ofis", LeagueType.PRIVATE));
        JoinLeagueRequest join = new JoinLeagueRequest();
        join.setInviteCode(leagueService.getLeague(ofis.getId(), ali).getInviteCode());
        leagueService.joinPrivateLeague(ayse, join);
        LeagueResponse acik = leagueService.createLeague(ayse, league("Açık", LeagueType.PUBLIC));

        // start balances: 1000 per wallet
        assertThat(balances(ali).values()).containsOnly(1000);
        assertThat(balances(ayse)).hasSize(3).allSatisfy((k, v) -> assertThat(v).isEqualTo(1000));

        // ayse leaves the public league before Monday: no credit there
        memberRepository.findByLeagueAndUser(leagueRepository.findById(acik.getId()).orElseThrow(), ayse)
                .ifPresent(memberRepository::delete);

        CreditBonusService nextMonday = service(nextMondayAt(0, 30));
        int granted = nextMonday.grantWeeklyCredits();

        assertThat(balances(ali)).allSatisfy((k, v) -> assertThat(v).isEqualTo(2000));
        Map<String, Integer> a = balances(ayse);
        assertThat(a.get("GLOBAL")).isEqualTo(2000);
        assertThat(a.get("PRIVATE")).isEqualTo(2000);
        assertThat(a.get("PUBLIC")).isEqualTo(1000);
        assertThat(granted).isGreaterThanOrEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM credit_transactions WHERE user_id = ? AND transaction_type = ?",
                Long.class, ali.getId(), CreditTransactionType.WEEKLY_CREDIT.name())).isEqualTo(2);
        assertThat(notificationService.getUnreadCount(ali)).isGreaterThanOrEqualTo(1);

        // same week again (Wednesday): nothing more
        service(nextMondayAt(0, 30).plus(Duration.ofDays(2))).grantWeeklyCredits();
        assertThat(balances(ali)).allSatisfy((k, v) -> assertThat(v).isEqualTo(2000));

        // the Monday after: again +1000
        service(nextMondayAt(0, 30).plus(Duration.ofDays(7))).grantWeeklyCredits();
        assertThat(balances(ali)).allSatisfy((k, v) -> assertThat(v).isEqualTo(3000));
    }

    @Test
    void walletsOpenedThisWeekWaitForNextMondayAndDeletedAccountsGetNothing() {
        User cem = register("cem");
        // "now" is in the week the wallet was created: it opened after this week's Monday 00:00
        service(Instant.now()).grantWeeklyCredits();
        assertThat(balances(cem).values()).containsOnly(1000);

        User deniz = register("deniz");
        accountDeletionService.deleteAccount(deniz, "secret123");
        service(nextMondayAt(1, 0)).grantWeeklyCredits();
        assertThat(walletRepository.findByUser(userRepository.findById(deniz.getId()).orElseThrow())).isEmpty();
        assertThat(balances(cem).values()).containsOnly(2000);
    }

    @Test
    void weekStartsOnMondayInTurkeyTime() {
        // Sunday 23:30 Istanbul = still the previous week; Monday 00:10 Istanbul = new week
        assertThat(CreditBonusService.weekStart(Instant.parse("2026-12-06T20:30:00Z"))).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(CreditBonusService.weekStart(Instant.parse("2026-12-06T21:10:00Z"))).isEqualTo(LocalDate.of(2026, 12, 7));
    }

    private CreditBonusService service(Instant now) {
        return new CreditBonusService(walletRepository, grantRepository, walletService, notificationService,
                Clock.fixed(now, ZoneOffset.UTC));
    }

    private static Instant nextMondayAt(int hour, int minute) {
        LocalDate monday = LocalDate.now(CreditBonusService.ZONE).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        return monday.atTime(hour, minute).atZone(CreditBonusService.ZONE).toInstant();
    }

    private Map<String, Integer> balances(User u) {
        return walletRepository.findByUser(u).stream()
                .collect(Collectors.toMap(w -> w.getLeagueType().name(), CreditWallet::getBalance, (x, y) -> x));
    }

    private User register(String name) {
        String s = UUID.randomUUID().toString().substring(0, 6);
        RegisterRequest r = new RegisterRequest();
        r.setUsername(name + s);
        r.setEmail(name + s + "@test.dev");
        r.setPassword("secret123");
        r.setAgeConfirmed(true);
        authService.register(r);
        return userRepository.findByEmail(name + s + "@test.dev").orElseThrow();
    }

    private static CreateLeagueRequest league(String name, LeagueType type) {
        CreateLeagueRequest r = new CreateLeagueRequest();
        r.setName(name);
        r.setLeagueType(type);
        return r;
    }
}
