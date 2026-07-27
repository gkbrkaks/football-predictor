package com.footballpredictor.dto.response;

import com.footballpredictor.enums.CouponContext;
import com.footballpredictor.enums.CouponStatus;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class CouponResponse {
    private Long id;
    private CouponContext context;
    private Long leagueId;
    private String leagueName;
    private int stakeAmount;
    private int totalPoints;
    private CouponStatus status;
    private int selectionsCount;
    private int scoredCount;
    private int remainingCredits;
    /** Tüm maçlar sonuçlandığında: hepsi doğruysa true */
    private Boolean won;
    private List<CouponSelectionResponse> selections;
    private Instant createdAt;
}
