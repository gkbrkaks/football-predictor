package com.ninetyduel.dto.response;

import com.ninetyduel.enums.CouponStatus;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class LastCouponSummary {
    private Long couponId;
    private int stakeAmount;
    private int totalPoints;
    private CouponStatus status;
    private int selectionsCount;
    private Instant createdAt;
}
