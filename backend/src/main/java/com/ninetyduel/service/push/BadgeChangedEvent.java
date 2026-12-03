package com.ninetyduel.service.push;

/** Published when notifications were marked read: the iPhone app-icon badge is updated after commit. */
public record BadgeChangedEvent(Long userId) {}
