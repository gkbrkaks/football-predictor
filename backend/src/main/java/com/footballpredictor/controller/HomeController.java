package com.footballpredictor.controller;

import com.footballpredictor.dto.response.HomeSummaryResponse;
import com.footballpredictor.entity.User;
import com.footballpredictor.security.CurrentUserService;
import com.footballpredictor.service.HomeService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/home")
@RequiredArgsConstructor
public class HomeController {

    private final HomeService homeService;
    private final CurrentUserService currentUserService;

    @GetMapping("/summary")
    public HomeSummaryResponse getSummary(@AuthenticationPrincipal UserDetails userDetails) {
        User user = currentUserService.requireUser(userDetails);
        return homeService.getSummary(user);
    }
}
