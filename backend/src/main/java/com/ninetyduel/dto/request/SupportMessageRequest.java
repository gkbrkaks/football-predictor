package com.ninetyduel.dto.request;

import com.ninetyduel.enums.SupportCategory;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SupportMessageRequest(
        @NotNull SupportCategory category,
        @NotNull @Size(min = 10, max = 2000) String message,
        @Size(max = 20) String appVersion,
        @Size(max = 10) String platform) {
}
