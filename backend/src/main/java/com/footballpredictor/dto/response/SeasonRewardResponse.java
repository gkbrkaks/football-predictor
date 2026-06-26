package com.footballpredictor.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class SeasonRewardResponse {
    private Long id;
    private int rankFrom;
    private int rankTo;
    private String rewardType;
    private String title;
    private String description;
    private int xpAmount;
    private String badgeCode;
}
