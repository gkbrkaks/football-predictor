package com.ninetyduel.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeviceTokenRequest(@NotBlank @Size(max = 512) String token, String platform, Boolean silentBadge) {}
