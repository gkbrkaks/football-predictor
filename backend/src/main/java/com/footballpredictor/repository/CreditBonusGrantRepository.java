package com.footballpredictor.repository;

import com.footballpredictor.entity.CreditBonusGrant;
import com.footballpredictor.entity.CreditWallet;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CreditBonusGrantRepository extends JpaRepository<CreditBonusGrant, Long> {

    Optional<CreditBonusGrant> findByWalletAndBonusTypeAndPeriodKey(
            CreditWallet wallet, String bonusType, String periodKey);
}
