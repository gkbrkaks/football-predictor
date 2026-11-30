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
    private final com.footballpredictor.service.PasswordResetService passwordResetService;

    @PostMapping("/register")
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    /** Sends a 6-digit reset code by e-mail. Always 204, whether or not the e-mail has an account. */
    @PostMapping("/password/forgot")
    public org.springframework.http.ResponseEntity<Void> forgotPassword(
            @Valid @RequestBody com.footballpredictor.dto.request.ForgotPasswordRequest request) {
        passwordResetService.requestCode(request.email());
        return org.springframework.http.ResponseEntity.noContent().build();
    }

    @PostMapping("/password/reset")
    public org.springframework.http.ResponseEntity<Void> resetPassword(
            @Valid @RequestBody com.footballpredictor.dto.request.ResetPasswordRequest request) {
        passwordResetService.resetPassword(request.email(), request.code(), request.newPassword());
        return org.springframework.http.ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            throw new ApiException("Oturum geçersiz. Tekrar giriş yap.", HttpStatus.UNAUTHORIZED);
        }
        return authService.getCurrentUser(userDetails.getUsername());
    }
}
