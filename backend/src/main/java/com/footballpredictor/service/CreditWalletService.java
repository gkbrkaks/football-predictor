package com.footballpredictor.service;

import com.footballpredictor.dto.response.CreditStatusResponse;
import com.footballpredictor.dto.response.CreditTransactionResponse;
import com.footballpredictor.entity.*;
import com.footballpredictor.enums.CreditTransactionType;
import com.footballpredictor.enums.LeagueType;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.CreditTransactionRepository;
import com.footballpredictor.repository.CreditWalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CreditWalletService {

    public static final int INITIAL_BALANCE = 1000;
    public static final int MIN_STAKE = 100;
    /** Added every Monday to each league wallet of every player (same for free and premium). */
    public static final int WEEKLY_CREDIT = 1000;

    private final CreditWalletRepository walletRepository;
    private final CreditTransactionRepository transactionRepository;

    @Transactional
    public CreditWallet ensureGlobalWallet(User user) {
        return walletRepository.findByUserAndLeagueTypeAndLeagueIsNull(user, LeagueType.GLOBAL)
                .orElseGet(() -> createWallet(user, null, LeagueType.GLOBAL, INITIAL_BALANCE,
                        CreditTransactionType.INITIAL_CREDIT, "Global başlangıç kredisi"));
    }

    @Transactional
    public CreditWallet ensureLeagueWallet(User user, League league) {
        if (league.getLeagueType() == LeagueType.GLOBAL) {
            return ensureGlobalWallet(user);
        }
        return walletRepository.findByUserAndLeague(user, league)
                .orElseGet(() -> createWallet(user, league, league.getLeagueType(), INITIAL_BALANCE,
                        CreditTransactionType.INITIAL_CREDIT,
                        league.getLeagueType() + " lig başlangıç kredisi"));
    }

    @Transactional
    public CreditStatusResponse getGlobalStatus(User user) {
        return toStatus(ensureGlobalWallet(user));
    }

    @Transactional
    public CreditStatusResponse getPrivateStatus(User user) {
        CreditWallet wallet = walletRepository.findFirstByUserAndLeagueTypeOrderByIdAsc(user, LeagueType.PRIVATE)
                .orElseThrow(() -> new ApiException("Özel lig cüzdanı bulunamadı", HttpStatus.NOT_FOUND));
        return toStatus(wallet);
    }

    @Transactional
    public CreditStatusResponse getPublicStatus(User user) {
        CreditWallet wallet = walletRepository.findFirstByUserAndLeagueTypeOrderByIdAsc(user, LeagueType.PUBLIC)
                .orElseThrow(() -> new ApiException("Açık lig cüzdanı bulunamadı", HttpStatus.NOT_FOUND));
        return toStatus(wallet);
    }

    /** Wallet of one specific league (users can be in several private/public leagues). */
    @Transactional
    public CreditStatusResponse getLeagueStatus(User user, League league) {
        if (league.getLeagueType() == LeagueType.GLOBAL) {
            return getGlobalStatus(user);
        }
        return toStatus(ensureLeagueWallet(user, league));
    }

    @Transactional(readOnly = true)
    public CreditStatusResponse getWalletStatus(CreditWallet wallet) {
        return toStatus(wallet);
    }

    @Transactional(readOnly = true)
    public Page<CreditTransactionResponse> getTransactions(User user, Pageable pageable) {
        return transactionRepository.findByUserOrderByCreatedAtDesc(user, pageable)
                .map(this::toTransactionResponse);
    }

    @Transactional
    public int deductStake(CreditWallet wallet, int stake, Long couponId) {
        validateStake(wallet, stake);
        return applyDelta(wallet.getId(), -stake, CreditTransactionType.COUPON_STAKE,
                "Kupon #" + couponId + " bahis", null);
    }

    @Transactional
    public void applyCouponWin(CreditWallet wallet, int stake, int points, Long couponId) {
        int winAmount = stake + points;
        applyDelta(wallet.getId(), winAmount, CreditTransactionType.COUPON_WIN,
                "Kupon #" + couponId + " kazancı", null);
    }

    @Transactional
    public void applyCouponLoss(CreditWallet wallet, Long couponId) {
        applyDelta(wallet.getId(), 0, CreditTransactionType.COUPON_LOSS,
                "Kupon #" + couponId + " kaybı", null);
    }

    /** Returns credits when a coupon is (partially) void: all selections void/push or half-lost lines. */
    @Transactional
    public void applyCouponRefund(CreditWallet wallet, int amount, Long couponId) {
        applyDelta(wallet.getId(), Math.max(0, amount), CreditTransactionType.COUPON_REFUND,
                "Kupon #" + couponId + " iadesi", "coupon-refund-" + couponId);
    }

    @Transactional
    public int applyBonus(CreditWallet wallet, int amount, CreditTransactionType type,
                          String description, String idempotencyKey) {
        if (idempotencyKey != null && transactionRepository.existsByIdempotencyKey(idempotencyKey)) {
            return wallet.getBalance();
        }
        return applyDelta(wallet.getId(), amount, type, description, idempotencyKey);
    }

    public void validateStake(CreditWallet wallet, int stake) {
        if (stake < MIN_STAKE) {
            throw new ApiException("Minimum kupon kredisi " + MIN_STAKE, HttpStatus.BAD_REQUEST);
        }
        if (stake > wallet.getBalance()) {
            throw new ApiException(
                    "Yetersiz kredi. Mevcut: " + wallet.getBalance() + ", gerekli: " + stake,
                    HttpStatus.BAD_REQUEST);
        }
    }

    public static int applyStakeMultiplier(int basePoints, int stakeAmount) {
        if (basePoints <= 0 || stakeAmount <= 0) {
            return 0;
        }
        return basePoints * stakeAmount / 100;
    }

    private CreditWallet createWallet(User user, League league, LeagueType leagueType, int balance,
                                      CreditTransactionType type, String description) {
        CreditWallet wallet = walletRepository.save(CreditWallet.builder()
                .user(user)
                .league(league)
                .leagueType(leagueType)
                .balance(balance)
                .build());

        recordTransaction(wallet, balance, type, description, null);
        return wallet;
    }

    private int applyDelta(Long walletId, int delta, CreditTransactionType type,
                           String description, String idempotencyKey) {
        CreditWallet wallet = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> new ApiException("Cüzdan bulunamadı", HttpStatus.NOT_FOUND));

        if (idempotencyKey != null && transactionRepository.existsByIdempotencyKey(idempotencyKey)) {
            return wallet.getBalance();
        }

        int newBalance = wallet.getBalance() + delta;
        if (newBalance < 0) {
            throw new ApiException("Yetersiz kredi", HttpStatus.BAD_REQUEST);
        }

        wallet.setBalance(newBalance);
        walletRepository.save(wallet);
        recordTransaction(wallet, delta, type, description, idempotencyKey);
        return newBalance;
    }

    private void recordTransaction(CreditWallet wallet, int amount, CreditTransactionType type,
                                   String description, String idempotencyKey) {
        transactionRepository.save(CreditTransaction.builder()
                .wallet(wallet)
                .user(wallet.getUser())
                .league(wallet.getLeague())
                .amount(amount)
                .transactionType(type)
                .description(description)
                .idempotencyKey(idempotencyKey)
                .balanceAfter(wallet.getBalance())
                .build());
    }

    private CreditStatusResponse toStatus(CreditWallet wallet) {
        return CreditStatusResponse.builder()
                .credits(wallet.getBalance())
                .maxCredits(wallet.getBalance())
                .minStake(MIN_STAKE)
                .leagueType(wallet.getLeagueType())
                .leagueId(wallet.getLeague() != null ? wallet.getLeague().getId() : null)
                .walletId(wallet.getId())
                .build();
    }

    private CreditTransactionResponse toTransactionResponse(CreditTransaction tx) {
        return CreditTransactionResponse.builder()
                .id(tx.getId())
                .amount(tx.getAmount())
                .transactionType(tx.getTransactionType())
                .description(tx.getDescription())
                .balanceAfter(tx.getBalanceAfter())
                .leagueId(tx.getLeague() != null ? tx.getLeague().getId() : null)
                .createdAt(tx.getCreatedAt())
                .build();
    }
}
