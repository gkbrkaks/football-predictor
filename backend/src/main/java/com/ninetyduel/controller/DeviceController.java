package com.ninetyduel.controller;

import com.ninetyduel.dto.request.DeviceTokenRequest;
import com.ninetyduel.dto.response.NotificationSettingsResponse;
import com.ninetyduel.security.CurrentUserService;
import com.ninetyduel.service.push.DeviceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class DeviceController {

    private final DeviceService deviceService;
    private final CurrentUserService currentUserService;

    @PostMapping("/api/devices")
    public ResponseEntity<Void> register(@AuthenticationPrincipal UserDetails principal,
                                         @Valid @RequestBody DeviceTokenRequest request) {
        deviceService.register(currentUserService.requireUser(principal), request.token(), request.platform(),
                Boolean.TRUE.equals(request.silentBadge()));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/devices/unregister")
    public ResponseEntity<Void> unregister(@AuthenticationPrincipal UserDetails principal,
                                           @Valid @RequestBody DeviceTokenRequest request) {
        deviceService.unregister(currentUserService.requireUser(principal), request.token());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/profile/notification-settings")
    public NotificationSettingsResponse settings(@AuthenticationPrincipal UserDetails principal) {
        return deviceService.settings(currentUserService.requireUser(principal));
    }

    @PutMapping("/api/profile/notification-settings")
    public NotificationSettingsResponse update(@AuthenticationPrincipal UserDetails principal,
                                               @RequestBody NotificationSettingsResponse request) {
        return deviceService.update(currentUserService.requireUser(principal), request);
    }
}
