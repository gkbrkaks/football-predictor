package com.footballpredictor.service;

import com.footballpredictor.entity.CreditBonusGrant;
import com.footballpredictor.entity.CreditWallet;
import com.footballpredictor.enums.CreditTransactionType;
import com.footballpredictor.repository.CreditBonusGrantRepository;
import com.footballpredictor.repository.CreditWalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class CreditBonusService {

    private static final String HOURLY_TYPE = "HOURLY_BONUS";
    private static final String QUARTER_TYPE = "QUARTER_HOUR_BONUS";

    private final CreditWalletRepository walletRepository;
    private final CreditBonusGrantRepository bonusGrantRepository;
    private final CreditWalletService creditWalletService;

    @Transactional
    public void grantHourlyBonuses() {
        String periodKey = hourKey(Instant.now());
        grantToAllWallets(CreditWalletService.HOURLY_BONUS, CreditTransactionType.HOURLY_BONUS,
                HOURLY_TYPE, periodKey, "Saatlik kredi bonusu");
    }

    @Transactional
    public void grantQuarterHourBonuses() {
        String periodKey = quarterHourKey(Instant.now());
        grantToAllWallets(CreditWalletService.QUARTER_HOUR_BONUS, CreditTransactionType.QUARTER_HOUR_BONUS,
                QUARTER_TYPE, periodKey, "15 dakikalık kredi bonusu");
    }

    private void grantToAllWallets(int amount, CreditTransactionType txType, String bonusType,
                                   String periodKey, String description) {
        List<CreditWallet> wallets = walletRepository.findAll();
        int granted = 0;
        for (CreditWallet wallet : wallets) {
            if (bonusGrantRepository.findByWalletAndBonusTypeAndPeriodKey(wallet, bonusType, periodKey).isPresent()) {
                continue;
            }
            String idempotencyKey = wallet.getId() + ":" + bonusType + ":" + periodKey;
            creditWalletService.applyBonus(wallet, amount, txType, description, idempotencyKey);
            bonusGrantRepository.save(CreditBonusGrant.builder()
                    .wallet(wallet)
                    .bonusType(bonusType)
                    .periodKey(periodKey)
                    .amount(amount)
                    .build());
            granted++;
        }
        log.info("{} granted to {} wallets for period {}", bonusType, granted, periodKey);
    }

    static String hourKey(Instant instant) {
        ZonedDateTime zdt = instant.atZone(ZoneOffset.UTC).truncatedTo(ChronoUnit.HOURS);
        return zdt.toString();
    }

    static String quarterHourKey(Instant instant) {
        ZonedDateTime zdt = instant.atZone(ZoneOffset.UTC);
        int minute = zdt.getMinute();
        int slot = (minute / 15) * 15;
        ZonedDateTime slotStart = zdt.withMinute(slot).withSecond(0).withNano(0);
        return slotStart.toString();
    }
}
