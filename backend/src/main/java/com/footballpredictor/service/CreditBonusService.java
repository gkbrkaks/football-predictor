package com.footballpredictor.service;

import com.footballpredictor.entity.CreditBonusGrant;
import com.footballpredictor.entity.CreditWallet;
import com.footballpredictor.entity.User;
import com.footballpredictor.enums.CreditTransactionType;
import com.footballpredictor.enums.NotificationType;
import com.footballpredictor.repository.CreditBonusGrantRepository;
import com.footballpredictor.repository.CreditWalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Credit rules (same for every player, free or premium):
 * <ul>
 *   <li>sign-up: 1000 in the global league; joining / creating a private or public league: 1000 there
 *       (both in {@link CreditWalletService});</li>
 *   <li>every Monday 00:00 (Turkey time): +1000 in each league the player is a member of.</li>
 * </ul>
 * The weekly grant is idempotent per wallet and week. If the server was down on Monday, the hourly job
 * catches up during the week; wallets opened after Monday 00:00 wait for the next Monday.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CreditBonusService {

    static final ZoneId ZONE = ZoneId.of("Europe/Istanbul");
    static final String WEEKLY_TYPE = "WEEKLY_CREDIT";

    private final CreditWalletRepository walletRepository;
    private final CreditBonusGrantRepository bonusGrantRepository;
    private final CreditWalletService creditWalletService;
    private final NotificationService notificationService;
    private final Clock clock;

    /** @return number of wallets credited in this run */
    @Transactional
    public int grantWeeklyCredits() {
        LocalDate monday = weekStart(Instant.now(clock));
        Instant weekStart = monday.atStartOfDay(ZONE).toInstant();
        String periodKey = monday.toString();

        Map<Long, User> creditedUsers = new LinkedHashMap<>();
        Map<Long, Integer> leaguesPerUser = new LinkedHashMap<>();
        int granted = 0;
        for (CreditWallet wallet : walletRepository.findEligibleForWeeklyCredit(weekStart)) {
            if (bonusGrantRepository.findByWalletAndBonusTypeAndPeriodKey(wallet, WEEKLY_TYPE, periodKey).isPresent()) {
                continue;
            }
            creditWalletService.applyBonus(wallet, CreditWalletService.WEEKLY_CREDIT, CreditTransactionType.WEEKLY_CREDIT,
                    "Haftalık kredi (" + periodKey + ")", wallet.getId() + ":" + WEEKLY_TYPE + ":" + periodKey);
            bonusGrantRepository.save(CreditBonusGrant.builder()
                    .wallet(wallet)
                    .bonusType(WEEKLY_TYPE)
                    .periodKey(periodKey)
                    .amount(CreditWalletService.WEEKLY_CREDIT)
                    .build());
            creditedUsers.putIfAbsent(wallet.getUser().getId(), wallet.getUser());
            leaguesPerUser.merge(wallet.getUser().getId(), 1, Integer::sum);
            granted++;
        }
        creditedUsers.forEach((id, user) -> notificationService.notify(user, NotificationType.CREDIT_REFILL,
                "Haftalık kredin yüklendi",
                leaguesPerUser.get(id) + " lig için " + CreditWalletService.WEEKLY_CREDIT + "'er kredi eklendi. İyi tahminler!",
                null));
        if (granted > 0) {
            log.info("Weekly credit {}: {} wallets of {} players", periodKey, granted, creditedUsers.size());
        }
        return granted;
    }

    /** Monday of the (Turkey time) week that contains the instant. */
    static LocalDate weekStart(Instant instant) {
        return instant.atZone(ZONE).toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
