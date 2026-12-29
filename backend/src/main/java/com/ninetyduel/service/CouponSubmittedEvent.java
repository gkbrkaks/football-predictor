package com.ninetyduel.service;

/** Published when a coupon is submitted; followers are notified after the transaction commits. */
public record CouponSubmittedEvent(Long couponId, Long userId) {}
