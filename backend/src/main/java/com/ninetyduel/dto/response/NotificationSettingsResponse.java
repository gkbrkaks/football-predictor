package com.ninetyduel.dto.response;

/** Push categories on/off; also used as the update request. */
public record NotificationSettingsResponse(boolean coupons, boolean credits, boolean friends, boolean leagues,
                                           /** Premium follows; null from older apps = unchanged. */ Boolean following) {}
