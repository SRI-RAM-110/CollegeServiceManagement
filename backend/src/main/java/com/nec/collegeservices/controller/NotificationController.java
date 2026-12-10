package com.nec.collegeservices.controller;

import com.nec.collegeservices.dto.ApiResponse;
import com.nec.collegeservices.model.Notification;
import com.nec.collegeservices.model.User;
import com.nec.collegeservices.service.AuthService;
import com.nec.collegeservices.service.EmailRecipientValidator;
import com.nec.collegeservices.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private AuthService authService;

    @Autowired
    private com.nec.collegeservices.service.EmailService emailService;

    @Value("${app.mail.test-email.enabled:false}")
    private boolean testEmailEnabled = false;

    @Value("${app.mail.test-email.allowed-recipients:}")
    private String allowedTestRecipients = "";

    @Value("${app.mail.test-email.cooldown-seconds:60}")
    private long testEmailCooldownSeconds = 60;

    private final ConcurrentHashMap<String, Instant> lastTestDispatchByKey = new ConcurrentHashMap<>();

    @PostMapping("/test-email")
    @PreAuthorize("hasRole('AO_ADMIN')")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> sendTestEmail(
            @RequestParam(required = false) String targetEmail) {
        User user = authService.getCurrentUser();
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("Unauthorized"));
        }
        if (!user.hasRole("AO_ADMIN")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("Forbidden: Only AO_ADMIN is authorized to dispatch test emails."));
        }
        if (!testEmailEnabled) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("Test email endpoint is disabled in server configuration."));
        }
        if (targetEmail == null || targetEmail.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Recipient email address is required. Please supply a valid target email."));
        }
        String normalizedTarget = EmailRecipientValidator.normalizeEmail(targetEmail);
        if (normalizedTarget == null || !EmailRecipientValidator.isValidRecipient(normalizedTarget)) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Invalid recipient email address format."));
        }
        Set<String> allowlist = parseAllowlist(allowedTestRecipients);
        if (allowlist.isEmpty() || !allowlist.contains(normalizedTarget)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error("Recipient is not in the configured test-email allowlist."));
        }

        String rateKey = user.getUserId() + ":" + normalizedTarget;
        Instant now = Instant.now();
        if (testEmailCooldownSeconds > 0) {
            Instant previous = lastTestDispatchByKey.get(rateKey);
            if (previous != null && now.isBefore(previous.plusSeconds(testEmailCooldownSeconds))) {
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                        .body(ApiResponse.error("Test email rate limit exceeded. Please wait before retrying."));
            }
            lastTestDispatchByKey.put(rateKey, now);
        }

        java.util.Map<String, Object> result = emailService.sendTestEmail(user.getUserId(), normalizedTarget);
        if ("VALIDATION_ERROR".equals(result.get("status"))) {
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error(String.valueOf(result.get("message"))));
        }
        return ResponseEntity.ok(ApiResponse.ok("Test email execution completed", result));
    }

    private Set<String> parseAllowlist(String rawAllowlist) {
        if (rawAllowlist == null || rawAllowlist.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(rawAllowlist.split(","))
                .map(EmailRecipientValidator::normalizeEmail)
                .filter(e -> e != null && EmailRecipientValidator.isValidRecipient(e))
                .collect(Collectors.toSet());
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
