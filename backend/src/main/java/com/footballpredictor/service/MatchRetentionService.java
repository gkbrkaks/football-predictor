package com.footballpredictor.service;

import com.footballpredictor.config.ActiveDataProvider;
import com.footballpredictor.repository.MatchOddsRepository;
import com.footballpredictor.repository.MatchRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Keeps the matches table small: drops odds of started matches and deletes matches nobody
 * played on that are old or come from a previous data provider. Matches referenced by a coupon
 * or prediction are never deleted.
 */
@Service
@Slf4j
public class MatchRetentionService {

    private static final int DELETE_CHUNK = 1000;

    private final MatchRepository matchRepository;
    private final MatchOddsRepository matchOddsRepository;
    private final ActiveDataProvider activeProvider;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final Duration retention;

    public MatchRetentionService(MatchRepository matchRepository,
                                 MatchOddsRepository matchOddsRepository,
                                 ActiveDataProvider activeProvider,
                                 PlatformTransactionManager transactionManager,
                                 Clock clock,
                                 @Value("${football.retention.unused-match-days:30}") long retentionDays) {
        this.matchRepository = matchRepository;
        this.matchOddsRepository = matchOddsRepository;
        this.activeProvider = activeProvider;
        this.tx = new TransactionTemplate(transactionManager);
        this.clock = clock;
        this.retention = Duration.ofDays(retentionDays);
    }

    public record Result(int oddsRowsDeleted, int matchesDeleted) {}

    public Result cleanup() {
        Instant now = Instant.now(clock);
        Integer odds = tx.execute(s -> matchOddsRepository.deleteForMatchesStartedBefore(now));

        Instant cutoff = now.minus(retention);
        int deleted = 0;
        while (true) {
            Integer chunk = tx.execute(s -> {
                List<Long> ids = matchRepository.findUnusedIdsForCleanup(
                        cutoff, activeProvider.name(), PageRequest.of(0, DELETE_CHUNK));
                if (ids.isEmpty()) {
                    return 0;
                }
                matchOddsRepository.deleteForMatches(ids);
                return matchRepository.deleteByIdIn(ids);
            });
            if (chunk == null || chunk == 0) {
                break;
            }
            deleted += chunk;
        }
        Result result = new Result(odds != null ? odds : 0, deleted);
        log.info("Match retention: {} odds rows and {} unused matches deleted", result.oddsRowsDeleted(), deleted);
        return result;
    }
}
