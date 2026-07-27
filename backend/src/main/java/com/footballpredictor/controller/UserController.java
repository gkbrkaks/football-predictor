package com.footballpredictor.controller;

import com.footballpredictor.dto.response.CreditStatusResponse;
import com.footballpredictor.dto.response.PredictionResponse;
import com.footballpredictor.dto.response.UserProfileResponse;
import com.footballpredictor.dto.response.UserStatsResponse;
import com.footballpredictor.security.CurrentUserService;
import com.footballpredictor.service.CreditService;
import com.footballpredictor.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final CreditService creditService;
    private final CurrentUserService currentUserService;

    @GetMapping("/me/credits")
    public CreditStatusResponse getCredits(@AuthenticationPrincipal UserDetails userDetails) {
        return creditService.refreshAndGetStatus(currentUserService.requireUser(userDetails));
    }

    @GetMapping("/me")
    public UserProfileResponse getProfile(@AuthenticationPrincipal UserDetails userDetails) {
        return userService.getProfile(currentUserService.requireUser(userDetails));
    }

    @GetMapping("/me/stats")
    public UserStatsResponse getStats(@AuthenticationPrincipal UserDetails userDetails) {
        return userService.getStats(currentUserService.requireUser(userDetails));
    }

    @GetMapping("/me/predictions")
    public List<PredictionResponse> getPredictionHistory(@AuthenticationPrincipal UserDetails userDetails) {
        return userService.getPredictionHistory(currentUserService.requireUser(userDetails));
    }
}
