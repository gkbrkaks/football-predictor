package com.footballpredictor.service;

import com.footballpredictor.dto.response.CreditStatusResponse;
import com.footballpredictor.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * @deprecated Use {@link CreditWalletService} directly. Kept for backward compatibility.
 */
@Service
@RequiredArgsConstructor
@Deprecated
public class CreditService {

    public static final int DEFAULT_MAX_CREDITS = CreditWalletService.INITIAL_BALANCE;
    public static final int MIN_STAKE = CreditWalletService.MIN_STAKE;

    private final CreditWalletService creditWalletService;

    public CreditStatusResponse refreshAndGetStatus(User user) {
        return creditWalletService.getGlobalStatus(user);
    }

    public CreditStatusResponse getStatus(User user) {
        return creditWalletService.getGlobalStatus(user);
    }

    public int deductStake(User user, int stake) {
        var wallet = creditWalletService.ensureGlobalWallet(user);
        return creditWalletService.deductStake(wallet, stake, null);
    }

    public void validateStake(User user, int stake) {
        var wallet = creditWalletService.ensureGlobalWallet(user);
        creditWalletService.validateStake(wallet, stake);
    }

    public static int applyStakeMultiplier(int basePoints, int stakeAmount) {
        return CreditWalletService.applyStakeMultiplier(basePoints, stakeAmount);
    }
}
