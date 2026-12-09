package com.ninetyduel.admin;

import com.ninetyduel.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Read-only usage numbers for the owner. Only the e-mails in {@code app.admin.emails} get an answer;
 * everybody else sees 404, so the endpoint does not reveal that it exists.
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminStatsService statsService;

    @Value("${app.admin.emails:}")
    private String adminEmails;

    @GetMapping("/stats")
    public Map<String, Object> stats(@AuthenticationPrincipal UserDetails user) {
        requireAdmin(user);
        return statsService.stats();
    }

    void requireAdmin(UserDetails user) {
        Set<String> allowed = Arrays.stream(adminEmails.split(","))
                .map(e -> e.trim().toLowerCase(Locale.ROOT))
                .filter(e -> !e.isEmpty())
                .collect(Collectors.toSet());
        if (user == null || !allowed.contains(user.getUsername().toLowerCase(Locale.ROOT))) {
            throw new ApiException("Not found", HttpStatus.NOT_FOUND);
        }
    }
}
