package com.footballpredictor.controller;

import com.footballpredictor.dto.request.DeleteAccountRequest;
import com.footballpredictor.security.CurrentUserService;
import com.footballpredictor.service.AccountDeletionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/account")
@RequiredArgsConstructor
public class AccountController {

    private final AccountDeletionService accountDeletionService;
    private final CurrentUserService currentUserService;

    /** Records that the user read the "no real money" info screen. */
    @PostMapping("/disclaimer")
    public ResponseEntity<Void> acceptDisclaimer(@AuthenticationPrincipal UserDetails principal) {
        accountDeletionService.acceptDisclaimer(currentUserService.requireUser(principal));
        return ResponseEntity.noContent().build();
    }

    /** Deletes the account immediately and permanently (requires the password). */
    @PostMapping("/delete")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UserDetails principal,
                                       @Valid @RequestBody DeleteAccountRequest request) {
        accountDeletionService.deleteAccount(currentUserService.requireUser(principal), request.password());
        return ResponseEntity.noContent().build();
    }
}
