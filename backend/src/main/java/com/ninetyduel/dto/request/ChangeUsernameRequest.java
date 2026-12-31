package com.ninetyduel.dto.request;

import jakarta.validation.constraints.NotBlank;

public record ChangeUsernameRequest(@NotBlank String username) {}
