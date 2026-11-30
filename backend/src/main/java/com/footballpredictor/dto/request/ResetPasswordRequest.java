package com.footballpredictor.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank @Email String email,
        @NotBlank @Pattern(regexp = "\\d{6}", message = "6 haneli kod olmalı") String code,
        @NotBlank @Size(min = 6, message = "En az 6 karakter olmalı") String newPassword) {}
