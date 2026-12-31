package com.ninetyduel.dto.request;

import jakarta.validation.constraints.NotBlank;

public record GoogleSignInRequest(@NotBlank String idToken) {}
