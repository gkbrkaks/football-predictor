package com.ninetyduel.controller;

import com.ninetyduel.dto.request.SupportMessageRequest;
import com.ninetyduel.security.CurrentUserService;
import com.ninetyduel.service.SupportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/support")
@RequiredArgsConstructor
public class SupportController {

    private final SupportService supportService;
    private final CurrentUserService currentUserService;

    @PostMapping
    public ResponseEntity<Void> send(@AuthenticationPrincipal UserDetails principal,
                                     @Valid @RequestBody SupportMessageRequest request) {
        supportService.send(currentUserService.requireUser(principal), request);
        return ResponseEntity.noContent().build();
    }
}
