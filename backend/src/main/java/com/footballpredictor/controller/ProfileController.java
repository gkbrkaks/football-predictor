package com.footballpredictor.controller;

import com.footballpredictor.dto.request.UpdateSearchableRequest;
import com.footballpredictor.dto.response.ProfileMeResponse;
import com.footballpredictor.security.CurrentUserService;
import com.footballpredictor.service.ProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/profile")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;
    private final CurrentUserService currentUserService;

    @GetMapping("/me")
    public ProfileMeResponse getMyProfile(@AuthenticationPrincipal UserDetails userDetails) {
        return profileService.getMyProfile(currentUserService.requireUser(userDetails));
    }

    @PatchMapping("/searchable")
    public ProfileMeResponse updateSearchable(
            @RequestBody UpdateSearchableRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        return profileService.updateSearchable(currentUserService.requireUser(userDetails), request);
    }
}
