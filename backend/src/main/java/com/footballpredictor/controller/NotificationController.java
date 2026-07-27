package com.footballpredictor.controller;

import com.footballpredictor.dto.response.NotificationResponse;
import com.footballpredictor.security.CurrentUserService;
import com.footballpredictor.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final CurrentUserService currentUserService;

    @GetMapping
    public List<NotificationResponse> list(@AuthenticationPrincipal UserDetails userDetails) {
        return notificationService.getNotifications(currentUserService.requireUser(userDetails)).stream()
                .map(n -> NotificationResponse.builder()
                        .id(n.getId())
                        .type(n.getType().name())
                        .title(n.getTitle())
                        .body(n.getBody())
                        .dataJson(n.getDataJson())
                        .relatedEntityId(n.getRelatedEntityId())
                        .read(n.isRead())
                        .readAt(n.getReadAt())
                        .createdAt(n.getCreatedAt())
                        .build())
                .toList();
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount(@AuthenticationPrincipal UserDetails userDetails) {
        long count = notificationService.getUnreadCount(currentUserService.requireUser(userDetails));
        return Map.of("count", count);
    }

    @PostMapping("/{id}/read")
    public void markRead(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        notificationService.markRead(currentUserService.requireUser(userDetails), id);
    }

    @PostMapping("/read-all")
    public void markAllRead(@AuthenticationPrincipal UserDetails userDetails) {
        notificationService.markAllRead(currentUserService.requireUser(userDetails));
    }
}
