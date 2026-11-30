package com.ninetyduel.controller;

import com.ninetyduel.dto.response.HomeSummaryResponse;
import com.ninetyduel.entity.User;
import com.ninetyduel.security.CurrentUserService;
import com.ninetyduel.service.HomeService;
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
