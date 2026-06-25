package com.footballpredictor.controller;

import com.footballpredictor.dto.request.LoginRequest;
import com.footballpredictor.dto.request.RegisterRequest;
import com.footballpredictor.dto.response.AuthResponse;
import com.footballpredictor.dto.response.UserResponse;
import com.footballpredictor.exception.ApiException;
import com.footballpredictor.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            throw new ApiException("Oturum geçersiz. Tekrar giriş yap.", HttpStatus.UNAUTHORIZED);
        }
        return authService.getCurrentUser(userDetails.getUsername());
    }
}
