package com.footballpredictor.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class FriendRequestDto {
    @NotNull
    private Long userId;
}
