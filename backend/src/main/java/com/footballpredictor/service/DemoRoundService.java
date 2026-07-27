package com.footballpredictor.service;

import com.footballpredictor.dto.response.DemoStatusResponse;
import com.footballpredictor.entity.CouponSelection;
import com.footballpredictor.entity.DemoRoundState;
import com.footballpredictor.entity.Match;
import com.footballpredictor.entity.Prediction;
import com.footballpredictor.enums.DemoPhase;
import com.footballpredictor.enums.MatchStatus;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.repository.CouponSelectionRepository;
import com.footballpredictor.repository.DemoRoundStateRepository;
import com.footballpredictor.repository.MatchRepository;
import com.footballpredictor.repository.PredictionRepository;
import com.footballpredictor.service.football.FootballDataProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class DemoRoundService {

    private static final long STATE_ID = 1L;
    private final Object stateLock = new Object();

    private final DemoRoundStateRepository demoRoundStateRepository;
    private final MatchRepository matchRepository;
    private final PredictionRepository predictionRepository;
    private final CouponSelectionRepository couponSelectionRepository;
    private final MatchSyncService matchSyncService;
    private final FootballDataProvider footballDataProvider;

    @Value("${football.demo-cycle.enabled:false}")
    private boolean demoCycleEnabled;

    @Value("${football.demo-cycle.wait-seconds:60}")
    private int waitSeconds;

    @Value("${football.demo-cycle.show-seconds:60}")
    private int showSeconds;

    public boolean isEnabled() {
        return demoCycleEnabled;
    }

    @Transactional
    public DemoRoundState getState() {
        return demoRoundStateRepository.findById(STATE_ID).orElseGet(this::createInitialState);
    }

    private DemoRoundState createInitialState() {
        synchronized (stateLock) {
            return demoRoundStateRepository.findById(STATE_ID).orElseGet(() -> {
                try {
                    return demoRoundStateRepository.saveAndFlush(
                            DemoRoundState.builder().id(STATE_ID).phase(DemoPhase.BETTING).build());
                } catch (DataIntegrityViolationException ex) {
                    return demoRoundStateRepository.findById(STATE_ID)
                            .orElseThrow(() -> new IllegalStateException("Demo state init failed", ex));
                }
            });
        }
    }

    @Transactional
    public void recoverOverdueTransitions() {
        if (!demoCycleEnabled) {
            return;
        }
        DemoRoundState state = getState();
        while (state.getTransitionAt() != null && !Instant.now().isBefore(state.getTransitionAt())) {
            applyTransition(state);
            state = getState();
        }
        log.info("Demo round ready: phase={}", state.getPhase());
    }

    @Transactional
    public void forceResetToBetting() {
        if (!demoCycleEnabled) {
            return;
        }
        resetRound();
        DemoRoundState state = getState();
        state.setPhase(DemoPhase.BETTING);
        state.setTransitionAt(null);
        demoRoundStateRepository.save(state);
        log.info("Demo round force-reset to BETTING");
    }

    @Transactional
    public void assertCanSubmit() {
        if (!demoCycleEnabled) {
            return;
        }
        recoverOverdueTransitions();
        if (getState().getPhase() != DemoPhase.BETTING) {
            throw new ApiException(
                    "Şu an kupon yapılamaz. " + getStatus().getMessage(),
                    HttpStatus.CONFLICT);
        }
    }

    @Transactional
    public void onCouponSubmitted() {
        if (!demoCycleEnabled) {
            return;
        }
        DemoRoundState state = getState();
        if (state.getPhase() != DemoPhase.BETTING) {
            throw new ApiException("Kupon dönemi kapalı", HttpStatus.CONFLICT);
        }
        state.setPhase(DemoPhase.WAITING_RESULTS);
        state.setTransitionAt(Instant.now().plusSeconds(waitSeconds));
        demoRoundStateRepository.save(state);
        log.info("Kupon alındı → sonuçlar {} sn sonra", waitSeconds);
    }

    @Transactional
    public void tick() {
        if (!demoCycleEnabled) {
            return;
        }
        DemoRoundState state = getState();
        if (state.getTransitionAt() == null || Instant.now().isBefore(state.getTransitionAt())) {
            return;
        }
        applyTransition(state);
    }

    @Transactional(readOnly = true)
    public DemoStatusResponse getStatus() {
        if (!demoCycleEnabled) {
            return DemoStatusResponse.builder()
                    .enabled(false)
                    .phase(DemoPhase.BETTING)
                    .message("Standart mod")
                    .build();
        }

        DemoRoundState state = getState();
        long seconds = 0;
        if (state.getTransitionAt() != null) {
            seconds = Math.max(0, Duration.between(Instant.now(), state.getTransitionAt()).getSeconds());
        }

        return DemoStatusResponse.builder()
                .enabled(true)
                .phase(state.getPhase())
                .transitionAt(state.getTransitionAt())
                .secondsRemaining(seconds)
                .message(phaseMessage(state.getPhase(), seconds))
                .build();
    }

    @Transactional(readOnly = true)
    public boolean isBettingOpen() {
        if (!demoCycleEnabled) {
            return true;
        }
        return getState().getPhase() == DemoPhase.BETTING;
    }

    private void applyTransition(DemoRoundState state) {
        if (state.getPhase() == DemoPhase.WAITING_RESULTS) {
            publishResults();
            state.setPhase(DemoPhase.SHOWING_RESULTS);
            state.setTransitionAt(Instant.now().plusSeconds(showSeconds));
            demoRoundStateRepository.save(state);
            log.info("Sonuçlar yayınlandı → sıfırlama {} sn sonra", showSeconds);
        } else if (state.getPhase() == DemoPhase.SHOWING_RESULTS) {
            resetRound();
            state.setPhase(DemoPhase.BETTING);
            state.setTransitionAt(null);
            demoRoundStateRepository.save(state);
            log.info("Yeni tur açıldı — kupon yapılabilir");
        }
    }

    private String phaseMessage(DemoPhase phase, long seconds) {
        return switch (phase) {
            case BETTING -> "Kupon yapabilirsiniz";
            case WAITING_RESULTS -> "Sonuçlar " + seconds + " sn sonra";
            case SHOWING_RESULTS -> "Puanlar gösteriliyor · Yeni tur " + seconds + " sn sonra";
        };
    }

    private void publishResults() {
        Set<String> externalIds = new HashSet<>();
        for (Prediction prediction : predictionRepository.findAll()) {
            if (!prediction.isSubmitted() || prediction.isScored()) {
                continue;
            }
            Match match = prediction.getMatch();
            if (match != null && match.getExternalId() != null) {
                externalIds.add(match.getExternalId());
            }
        }

        for (CouponSelection selection : couponSelectionRepository.findByScoredFalse()) {
            Match match = selection.getMatch();
            if (match != null && match.getExternalId() != null) {
                externalIds.add(match.getExternalId());
            }
        }

        for (String externalId : externalIds) {
            footballDataProvider.fetchMatchResult(externalId).ifPresent(result ->
                    matchSyncService.syncMatchResult(externalId));
        }
    }

    private void resetRound() {
        predictionRepository.deleteAll();

        for (Match match : matchRepository.findAll()) {
            match.setStatus(MatchStatus.SCHEDULED);
            match.setHomeScore(null);
            match.setAwayScore(null);
            match.setResult(null);
            matchRepository.save(match);
        }

        // Kupon geçmişi korunur (son 7 gün); demo turu tahminleri ve maç durumunu sıfırlar.
        log.info("Demo tur sıfırlandı: tahminler silindi, maçlar yenilendi (kupon geçmişi korundu)");
    }
}
