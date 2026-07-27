package com.footballpredictor.dto.response;

import com.footballpredictor.enums.CreditTransactionType;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class CreditTransactionResponse {
    private Long id;
    private int amount;
    private CreditTransactionType transactionType;
    private String description;
    private int balanceAfter;
    private Long leagueId;
    private Instant createdAt;
}
