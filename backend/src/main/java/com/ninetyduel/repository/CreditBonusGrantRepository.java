package com.ninetyduel.repository;

import com.ninetyduel.entity.CreditBonusGrant;
import com.ninetyduel.entity.CreditWallet;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CreditBonusGrantRepository extends JpaRepository<CreditBonusGrant, Long> {

    Optional<CreditBonusGrant> findByWalletAndBonusTypeAndPeriodKey(
            CreditWallet wallet, String bonusType, String periodKey);
}
