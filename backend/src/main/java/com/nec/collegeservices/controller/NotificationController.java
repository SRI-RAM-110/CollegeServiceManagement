package com.nec.collegeservices.controller;

import com.nec.collegeservices.dto.ApiResponse;
import com.nec.collegeservices.model.Notification;
import com.nec.collegeservices.model.User;
import com.nec.collegeservices.service.AuthService;
import com.nec.collegeservices.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private AuthService authService;

    @Autowired
    private com.nec.collegeservices.service.EmailService emailService;

    @PostMapping("/test-email")
    @PreAuthorize("hasRole('AO_ADMIN')")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> sendTestEmail(
            @RequestParam(required = false) String targetEmail) {
        User user = authService.getCurrentUser();
        if (user == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("Unauthorized"));
        }
        if (!user.hasRole("AO_ADMIN")) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("Forbidden: Only AO_ADMIN is authorized to dispatch test emails."));
        }
        if (targetEmail == null || targetEmail.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Recipient email address is required. Please supply a valid target email."));
        }
        java.util.Map<String, Object> result = emailService.sendTestEmail(user.getUserId(), targetEmail);
        if ("VALIDATION_ERROR".equals(result.get("status"))) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error(String.valueOf(result.get("message"))));
        }
        return ResponseEntity.ok(ApiResponse.ok("Test email execution completed", result));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<Notification>>> getNotifications() {
        User user = authService.getCurrentUser();
        List<Notification> list = notificationService.getNotificationsForUser(user);
        return ResponseEntity.ok(ApiResponse.ok("Notifications list", list));
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<ApiResponse<Void>> markAsRead(@PathVariable String id) {
        User user = authService.getCurrentUser();
        notificationService.markAsRead(id, user);
        return ResponseEntity.ok(ApiResponse.ok("Notification marked as read"));
    }

    @PutMapping("/read-all")
    public ResponseEntity<ApiResponse<Void>> markAllAsRead() {
        User user = authService.getCurrentUser();
        notificationService.markAllAsReadForUser(user);
        return ResponseEntity.ok(ApiResponse.ok("All notifications marked as read"));
    }

    @DeleteMapping
    public ResponseEntity<ApiResponse<Void>> clearNotifications() {
        User user = authService.getCurrentUser();
        if (user == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("Unauthorized"));
        }
        notificationService.clearNotificationsForUser(user);
        return ResponseEntity.ok(ApiResponse.ok("All notifications cleared"));
    }
}
