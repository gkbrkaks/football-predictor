package com.ninetyduel.controller;

import com.ninetyduel.dto.request.UpdateSearchableRequest;
import com.ninetyduel.dto.response.ProfileMeResponse;
import com.ninetyduel.security.CurrentUserService;
import com.ninetyduel.service.ProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/profile")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;
    private final com.ninetyduel.service.MarketStatsService marketStatsService;
    private final CurrentUserService currentUserService;

    @GetMapping("/me")
    public ProfileMeResponse getMyProfile(@AuthenticationPrincipal UserDetails userDetails) {
        return profileService.getMyProfile(currentUserService.requireUser(userDetails));
    }

    /** Premium: own hit rate per bet type over the last 30 days of coupons. */
    @GetMapping("/me/market-stats")
    public com.ninetyduel.dto.response.MarketStatsResponse getMyMarketStats(
            @AuthenticationPrincipal UserDetails userDetails) {
        return marketStatsService.myStats(currentUserService.requireUser(userDetails));
    }

    /** Body: {"shareCoupons": true|false} */
    @PatchMapping("/share-coupons")
    public ProfileMeResponse updateShareCoupons(@RequestBody java.util.Map<String, Boolean> request,
                                                @AuthenticationPrincipal UserDetails userDetails) {
        return profileService.updateShareCoupons(currentUserService.requireUser(userDetails),
                Boolean.TRUE.equals(request.get("shareCoupons")));
    }

    /** Body: {"username": "..."}; allowed once every 30 days. */
    @PatchMapping("/username")
    public ProfileMeResponse changeUsername(@jakarta.validation.Valid @RequestBody com.ninetyduel.dto.request.ChangeUsernameRequest request,
                                            @AuthenticationPrincipal UserDetails userDetails) {
        return profileService.changeUsername(currentUserService.requireUser(userDetails), request.username());
    }

    @PatchMapping("/searchable")
    public ProfileMeResponse updateSearchable(
            @RequestBody UpdateSearchableRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return profileService.updateSearchable(currentUserService.requireUser(userDetails), request);
    }
}
