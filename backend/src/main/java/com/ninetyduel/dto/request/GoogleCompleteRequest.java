package com.ninetyduel.dto.request;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;

public record GoogleCompleteRequest(
        @NotBlank String signupToken,
        @NotBlank String username,
        @AssertTrue(message = "18 yaşından büyük olduğunu onaylamalısın") boolean ageConfirmed,
        @AssertTrue(message = "Kullanım şartlarını kabul etmelisin") boolean termsAccepted) {}
