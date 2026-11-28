package com.footballpredictor.controller;

import com.footballpredictor.dto.response.PremiumProductsResponse;
import com.footballpredictor.dto.response.PremiumStatusResponse;
import com.footballpredictor.entity.User;
import com.footballpredictor.security.CurrentUserService;
import com.footballpredictor.service.premium.PremiumService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/premium")
@RequiredArgsConstructor
public class PremiumController {

    private final PremiumService premiumService;
    private final CurrentUserService currentUserService;
    private final com.footballpredictor.service.premium.LeagueAccessService leagueAccessService;

    public record AppleVerifyRequest(@NotBlank String transactionId) {}

    public record GoogleVerifyRequest(@NotBlank String productId, @NotBlank String purchaseToken) {}

    @GetMapping("/status")
    public PremiumStatusResponse status(@AuthenticationPrincipal UserDetails principal) {
        User user = user(principal);
        return leagueAccessService.enrich(user, premiumService.status(user));
    }

    @GetMapping("/products")
    public PremiumProductsResponse products() {
        return premiumService.products();
    }

    /** Called by the iOS app after a purchase / restore with the StoreKit transaction id. */
    @PostMapping("/apple/verify")
    public PremiumStatusResponse verifyApple(@AuthenticationPrincipal UserDetails principal,
                                             @Valid @RequestBody AppleVerifyRequest request) {
        User user = user(principal);
        return leagueAccessService.enrich(user, premiumService.verifyApple(user, request.transactionId()));
    }

    /** Called by the Android app after a purchase / restore with the Play purchase token. */
    @PostMapping("/google/verify")
    public PremiumStatusResponse verifyGoogle(@AuthenticationPrincipal UserDetails principal,
                                              @Valid @RequestBody GoogleVerifyRequest request) {
        User user = user(principal);
        return leagueAccessService.enrich(user,
                premiumService.verifyGoogle(user, request.productId(), request.purchaseToken()));
    }

    private User user(UserDetails principal) {
        return currentUserService.requireUser(principal);
    }
}
