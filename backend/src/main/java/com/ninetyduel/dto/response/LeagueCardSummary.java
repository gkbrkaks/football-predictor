package com.ninetyduel.dto.response;

import com.ninetyduel.enums.LeagueType;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class LeagueCardSummary {
    private LeagueType leagueType;
    private Long leagueId;
    private String leagueName;
    private boolean joined;
    private Integer rank;
    private int creditBalance;
    private int memberCount;
    private LastCouponSummary lastCoupon;
    private boolean canCreate;
    private boolean canJoin;
    /** Over the free limit after premium ended: visible, but no new coupons. */
    private boolean readOnly;
}
