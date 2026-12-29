package com.ninetyduel.dto.response;

import com.ninetyduel.enums.CouponContext;
import com.ninetyduel.enums.CouponStatus;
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
    /**
     * Not yet scored coupons: points if every open selection wins, with already settled selections
     * counted at their result (void = 1, half won/lost etc.). Null once the coupon is scored.
     */
    private Integer potentialPoints;
    private CouponStatus status;
    private int selectionsCount;
    private int scoredCount;
    private int remainingCredits;
    /** Tüm maçlar sonuçlandığında: hepsi doğruysa true */
    private Boolean won;
    private List<CouponSelectionResponse> selections;
    private Instant createdAt;
}
