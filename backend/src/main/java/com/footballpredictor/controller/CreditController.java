package com.footballpredictor.controller;

import com.footballpredictor.dto.response.CreditStatusResponse;
import com.footballpredictor.dto.response.CreditTransactionResponse;
import com.footballpredictor.entity.User;
import com.footballpredictor.security.CurrentUserService;
import com.footballpredictor.service.CreditWalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/credits")
@RequiredArgsConstructor
public class CreditController {

    private final CreditWalletService creditWalletService;
    private final CurrentUserService currentUserService;

    @GetMapping("/global")
    public CreditStatusResponse getGlobal(@AuthenticationPrincipal UserDetails userDetails) {
        User user = currentUserService.requireUser(userDetails);
        return creditWalletService.getGlobalStatus(user);
    }

    @GetMapping("/private")
    public CreditStatusResponse getPrivate(@AuthenticationPrincipal UserDetails userDetails) {
        User user = currentUserService.requireUser(userDetails);
        return creditWalletService.getPrivateStatus(user);
    }

    @GetMapping("/public")
    public CreditStatusResponse getPublic(@AuthenticationPrincipal UserDetails userDetails) {
        User user = currentUserService.requireUser(userDetails);
        return creditWalletService.getPublicStatus(user);
    }

    @GetMapping("/transactions")
    public Page<CreditTransactionResponse> getTransactions(
            @AuthenticationPrincipal UserDetails userDetails,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        User user = currentUserService.requireUser(userDetails);
        return creditWalletService.getTransactions(user, pageable);
    }
}
