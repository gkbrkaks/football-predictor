package com.ninetyduel.admin;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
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

    @GetMapping("/overview")
    public Map<String, Object> overview(@RequestHeader(value = TOKEN_HEADER, required = false) String token,
                                        @RequestParam(defaultValue = "7") int days) {
        security.requireAdminToken(token);
        return statsService.overview(days);
    }

    @GetMapping("/users")
    public Map<String, Object> users(@RequestHeader(value = TOKEN_HEADER, required = false) String token,
                                     @RequestParam(required = false) String q,
                                     @RequestParam(required = false) String premium,
                                     @RequestParam(required = false) String platform,
                                     @RequestParam(required = false) String language,
                                     @RequestParam(required = false) String activity,
                                     @RequestParam(defaultValue = "seen") String sort,
                                     @RequestParam(defaultValue = "0") int page) {
        security.requireAdminToken(token);
        return statsService.users(q, premium, platform, language, activity, sort, page);
    }

    @GetMapping("/users/{id}")
    public Map<String, Object> user(@RequestHeader(value = TOKEN_HEADER, required = false) String token,
                                    @PathVariable long id) {
        security.requireAdminToken(token);
        return statsService.user(id);
    }

    @GetMapping("/growth")
    public Map<String, Object> growth(@RequestHeader(value = TOKEN_HEADER, required = false) String token,
                                      @RequestParam(defaultValue = "30") int days) {
        security.requireAdminToken(token);
        return statsService.growth(days);
    }

    @GetMapping("/game")
    public Map<String, Object> game(@RequestHeader(value = TOKEN_HEADER, required = false) String token,
                                    @RequestParam(defaultValue = "7") int days) {
        security.requireAdminToken(token);
        return statsService.game(days);
    }

    @GetMapping("/premium")
    public Map<String, Object> premium(@RequestHeader(value = TOKEN_HEADER, required = false) String token,
                                       @RequestParam(defaultValue = "30") int days) {
        security.requireAdminToken(token);
        return statsService.premium(days);
    }

    @GetMapping("/system")
    public Map<String, Object> system(@RequestHeader(value = TOKEN_HEADER, required = false) String token) {
        security.requireAdminToken(token);
        Map<String, Object> out = statsService.system();
        out.put("adminAccess", security.recentAccess());
        return out;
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
