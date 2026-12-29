package com.ninetyduel.admin;

import com.ninetyduel.exception.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Admin page API. Step 1: the normal app login (Bearer token) of an allow-listed e-mail opens
 * {@code /session/*}. Step 2: a valid authenticator code returns a one-hour admin token, sent as
 * {@code X-Admin-Token}; only that token opens the data endpoints. Non-admins get 404.
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    public static final String TOKEN_HEADER = "X-Admin-Token";

    private final AdminStatsService statsService;
    private final AdminSecurityService security;

    @GetMapping("/session/status")
    public Map<String, Object> status(@AuthenticationPrincipal UserDetails user) {
        String email = requireAdminUser(user);
        return Map.of("enrolled", security.isEnrolled(email));
    }

    @PostMapping("/session/setup")
    public Map<String, String> setup(@AuthenticationPrincipal UserDetails user, HttpServletRequest request) {
        return security.setup(requireAdminUser(user), request);
    }

    @PostMapping("/session")
    public Map<String, Object> start(@AuthenticationPrincipal UserDetails user,
                                     @RequestBody Map<String, String> body, HttpServletRequest request) {
        return security.startSession(requireAdminUser(user), body.get("code"), request);
    }

    @GetMapping("/stats")
    public Map<String, Object> stats(@RequestHeader(value = TOKEN_HEADER, required = false) String token) {
        security.requireAdminToken(token);
        Map<String, Object> out = statsService.stats();
        out.put("adminAccess", security.recentAccess());
        return out;
    }

    @GetMapping("/users")
    public List<Map<String, Object>> users(@RequestHeader(value = TOKEN_HEADER, required = false) String token,
                                           @RequestParam("q") String q) {
        security.requireAdminToken(token);
        if (q == null || q.trim().length() < 2) {
            throw new ApiException("En az 2 karakter yaz.", HttpStatus.BAD_REQUEST);
        }
        return statsService.searchUsers(q);
    }

    @GetMapping("/support")
    public List<Map<String, Object>> support(@RequestHeader(value = TOKEN_HEADER, required = false) String token) {
        security.requireAdminToken(token);
        return statsService.supportMessages();
    }

    @PostMapping("/support/{id}/status")
    public Map<String, Object> supportStatus(@RequestHeader(value = TOKEN_HEADER, required = false) String token,
                                             @PathVariable long id, @RequestBody Map<String, String> body) {
        security.requireAdminToken(token);
        statsService.setSupportStatus(id, body.get("status"));
        return Map.of("ok", true);
    }

    private String requireAdminUser(UserDetails user) {
        String email = user == null ? null : user.getUsername();
        security.requireAdmin(email);
        return email;
    }
}
