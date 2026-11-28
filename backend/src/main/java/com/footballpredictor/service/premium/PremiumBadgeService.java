package com.footballpredictor.service.premium;

import com.footballpredictor.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;
import java.util.function.BiConsumer;

/**
 * Which users show the premium badge (star next to the name in rankings, member lists, profiles).
 * One query per list; the badge is purely cosmetic.
 */
@Service
@RequiredArgsConstructor
public class PremiumBadgeService {

    private final SubscriptionRepository subscriptionRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Set<Long> premiumUserIds(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(subscriptionRepository.findEntitledUserIds(
                new HashSet<>(userIds), PremiumService.ENTITLED, Instant.now(clock)));
    }

    public boolean isPremium(Long userId) {
        return userId != null && premiumUserIds(Set.of(userId)).contains(userId);
    }

    /** Sets the badge flag on every row of a response list. */
    public <T> void mark(Collection<T> rows, Function<T, Long> userId, BiConsumer<T, Boolean> setter) {
        Set<Long> premium = premiumUserIds(rows.stream().map(userId).toList());
        rows.forEach(r -> setter.accept(r, premium.contains(userId.apply(r))));
    }
}
