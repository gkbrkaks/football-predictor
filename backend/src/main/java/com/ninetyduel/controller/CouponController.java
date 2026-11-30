package com.ninetyduel.controller;

import com.ninetyduel.dto.request.CouponSubmitRequest;
import com.ninetyduel.dto.response.CouponResponse;
import com.ninetyduel.entity.User;
import com.ninetyduel.security.CurrentUserService;
import com.ninetyduel.service.CouponService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/coupons")
@RequiredArgsConstructor
public class CouponController {

    private final CouponService couponService;
    private final CurrentUserService currentUserService;

    @PostMapping("/global")
    public CouponResponse submitGlobal(
            @Valid @RequestBody CouponSubmitRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        User user = currentUserService.requireUser(userDetails);
        return couponService.submitGlobal(user, request);
    }

    @PostMapping("/private/{leagueId}")
    public CouponResponse submitPrivate(
            @PathVariable Long leagueId,
            @Valid @RequestBody CouponSubmitRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        User user = currentUserService.requireUser(userDetails);
        return couponService.submitPrivate(user, leagueId, request);
    }

    @PostMapping("/public/{leagueId}")
    public CouponResponse submitPublic(
            @PathVariable Long leagueId,
            @Valid @RequestBody CouponSubmitRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        User user = currentUserService.requireUser(userDetails);
        return couponService.submitPublic(user, leagueId, request);
    }

    @GetMapping("/history")
    public List<CouponResponse> history(@AuthenticationPrincipal UserDetails userDetails) {
        User user = currentUserService.requireUser(userDetails);
        return couponService.getHistory(user);
    }
}
