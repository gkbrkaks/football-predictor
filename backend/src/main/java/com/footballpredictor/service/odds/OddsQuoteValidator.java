package com.footballpredictor.service.odds;

import com.footballpredictor.dto.response.OddsOptionResponse;
import com.footballpredictor.entity.Match;
import com.footballpredictor.enums.MarketType;
import com.footballpredictor.exception.ApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resolves a coupon selection against the odds stored on the server.
 * Never trusts odds, market or outcome values sent by the client.
 */
@Component
@Slf4j
public class OddsQuoteValidator {

    private static final Pattern SCORE = Pattern.compile("^(\\d+)-(\\d+)$");
    private static final Pattern ODDS_SUFFIX = Pattern.compile("\\s*@\\s*[\\d.]+$");

    private final MatchOddsStore matchOddsStore;
    private final Duration maxOddsAge;
    private final Clock clock;

    public OddsQuoteValidator(MatchOddsStore matchOddsStore,
                              @Value("${football.odds.max-age-minutes:720}") long maxOddsAgeMinutes,
                              Clock clock) {
        this.matchOddsStore = matchOddsStore;
        this.maxOddsAge = Duration.ofMinutes(maxOddsAgeMinutes);
        this.clock = clock;
    }

    /**
     * @param clientOdds the price the user saw; if it differs from the server price the request is rejected
     *                   so the user can confirm the new price.
     */
    public OddsOptionResponse resolve(Match match, String selectionKey, BigDecimal clientOdds) {
        if (!matchOddsStore.hasOdds(match)) {
            throw new ApiException("Bu maç için oran bulunamadı: " + matchLabel(match), HttpStatus.CONFLICT);
        }

        Instant fetchedAt = match.getOddsFetchedAt();
        if (fetchedAt == null || fetchedAt.plus(maxOddsAge).isBefore(Instant.now(clock))) {
            throw new ApiException("Oranlar güncel değil, lütfen daha sonra tekrar dene: " + matchLabel(match),
                    HttpStatus.CONFLICT);
        }

        OddsOptionResponse option = matchOddsStore.findOption(match, selectionKey)
                .filter(o -> MarketType.classify(o.getMarketName()).isSupported())
                .orElseThrow(() -> new ApiException(
                        "Seçtiğin oran artık mevcut değil, kuponu yenile: " + matchLabel(match),
                        HttpStatus.CONFLICT));

        if (option.getOdds() == null || option.getOdds().compareTo(BigDecimal.ONE) <= 0) {
            throw new ApiException("Geçersiz oran: " + matchLabel(match), HttpStatus.CONFLICT);
        }

        if (clientOdds == null || clientOdds.compareTo(option.getOdds()) != 0) {
            log.info("Odds changed for match {} key {}: client={} server={}",
                    match.getId(), selectionKey, clientOdds, option.getOdds());
            throw new ApiException(String.format("Oran değişti (%s → %s): %s. Kuponu güncelleyip tekrar gönder.",
                    clientOdds != null ? clientOdds.stripTrailingZeros().toPlainString() : "-",
                    option.getOdds().stripTrailingZeros().toPlainString(),
                    matchLabel(match)), HttpStatus.CONFLICT);
        }

        return option;
    }

    /** Returns {home, away} for correct-score selections, otherwise null. */
    public static int[] parseCorrectScore(OddsOptionResponse option) {
        if (MarketType.classify(option.getMarketName()) != MarketType.CORRECT_SCORE || option.getOutcome() == null) {
            return null;
        }
        Matcher m = SCORE.matcher(option.getOutcome().trim());
        if (!m.matches()) {
            return null;
        }
        return new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))};
    }

    public static String buildSelectionLabel(OddsOptionResponse option) {
        String label = option.getLabel() != null
                ? ODDS_SUFFIX.matcher(option.getLabel()).replaceAll("")
                : option.getOutcome();
        return option.getMarketName() + ": " + label;
    }

    private static String matchLabel(Match match) {
        return match.getHomeTeam() + " - " + match.getAwayTeam();
    }
}
