package com.footballpredictor.dto.response;

/** Push categories on/off; also used as the update request. */
public record NotificationSettingsResponse(boolean coupons, boolean credits, boolean friends, boolean leagues) {}
