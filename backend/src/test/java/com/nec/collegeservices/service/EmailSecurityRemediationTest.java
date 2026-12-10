package com.nec.collegeservices.service;

import com.nec.collegeservices.controller.AnnouncementController;
import com.nec.collegeservices.controller.NotificationController;
import com.nec.collegeservices.dto.ApiResponse;
import com.nec.collegeservices.model.Announcement;
import com.nec.collegeservices.model.EmailLog;
import com.nec.collegeservices.model.Notification;
import com.nec.collegeservices.model.User;
import com.nec.collegeservices.repository.*;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EmailSecurityRemediationTest {

    @Mock private UserRepository userRepository;
    @Mock private EmailLogRepository emailLogRepository;
    @Mock private SeminarBookingRepository seminarBookingRepository;
    @Mock private SeminarHallRepository seminarHallRepository;
    @Mock private NotificationRepository notificationRepository;
    @Mock private PushService pushService;
    @Mock private FcmService fcmService;
    @Mock private AnnouncementRepository announcementRepository;
    @Mock private AuthService authService;
    @Mock private JavaMailSender mailSender;
    @Mock private EmailService mockEmailService;

    private EmailService emailService;
    private NotificationService notificationService;
    private NotificationController notificationController;
    private AnnouncementController announcementController;

    private User aoAdmin;
    private User seminarAdmin;
    private User regularFaculty;

    @BeforeEach
    void setUp() {
        emailService = new EmailService();
        ReflectionTestUtils.setField(emailService, "userRepository", userRepository);
        ReflectionTestUtils.setField(emailService, "emailLogRepository", emailLogRepository);
        ReflectionTestUtils.setField(emailService, "seminarBookingRepository", seminarBookingRepository);
        ReflectionTestUtils.setField(emailService, "seminarHallRepository", seminarHallRepository);
        ReflectionTestUtils.setField(emailService, "mailEnabled", true);
        ReflectionTestUtils.setField(emailService, "mailProvider", "local");
        ReflectionTestUtils.setField(emailService, "mailUsername", "sender@nrtec.in");
        ReflectionTestUtils.setField(emailService, "mailPassword", "super_secret_smtp_pass");
        ReflectionTestUtils.setField(emailService, "appsScriptSecret", "super_secret_relay_key");
        ReflectionTestUtils.setField(emailService, "mailFrom", "sender@nrtec.in");
        ReflectionTestUtils.setField(emailService, "mailFromName", "NEC Service Management");
        ReflectionTestUtils.setField(emailService, "frontendUrl", "https://college-service-management.vercel.app");

        notificationService = new NotificationService();
        ReflectionTestUtils.setField(notificationService, "notificationRepository", notificationRepository);
        ReflectionTestUtils.setField(notificationService, "pushService", pushService);
        ReflectionTestUtils.setField(notificationService, "fcmService", fcmService);
        ReflectionTestUtils.setField(notificationService, "emailService", mockEmailService);

        notificationController = new NotificationController();
        ReflectionTestUtils.setField(notificationController, "authService", authService);
        ReflectionTestUtils.setField(notificationController, "emailService", mockEmailService);
        ReflectionTestUtils.setField(notificationController, "notificationService", notificationService);

        announcementController = new AnnouncementController();
        ReflectionTestUtils.setField(announcementController, "announcementRepository", announcementRepository);
        ReflectionTestUtils.setField(announcementController, "notificationService", notificationService);
        ReflectionTestUtils.setField(announcementController, "authService", authService);

        aoAdmin = User.builder()
                .userId("ao_admin").name("AO Admin").email("ao@nrtec.in")
                .role("AO_ADMIN").roles(List.of("AO_ADMIN")).department("ADMIN").active(true).build();
        seminarAdmin = User.builder()
                .userId("sem_admin").name("Seminar Admin").email("semadmin@nrtec.in")
                .role("SEMINAR_ADMIN").roles(List.of("SEMINAR_ADMIN")).department("ADMIN").active(true).build();
        regularFaculty = User.builder()
                .userId("fac1").name("Faculty One").email("fac1@nrtec.in")
                .role("DEPARTMENT_USER").roles(List.of("DEPARTMENT_USER")).department("CSE").active(true).build();
    }

    @Test
    @DisplayName("SEC-01: test-email disabled by default, enforces allowlist, rejects invalid email, and rate-limits")
    void testTestEmailEndpointSecurityControls() {
        when(authService.getCurrentUser()).thenReturn(aoAdmin);

        // 1. Disabled by default -> 403
        ResponseEntity<ApiResponse<Map<String, Object>>> disabledResp =
                notificationController.sendTestEmail("approved@nrtec.in");
        assertEquals(HttpStatus.FORBIDDEN, disabledResp.getStatusCode());
        verify(mockEmailService, never()).sendTestEmail(anyString(), anyString());

        // 2. Enabled, but unapproved recipient -> 403
        ReflectionTestUtils.setField(notificationController, "testEmailEnabled", true);
        ReflectionTestUtils.setField(notificationController, "allowedTestRecipients", "approved@nrtec.in");
        ResponseEntity<ApiResponse<Map<String, Object>>> unapprovedResp =
                notificationController.sendTestEmail("arbitrary@gmail.com");
        assertEquals(HttpStatus.FORBIDDEN, unapprovedResp.getStatusCode());
        verify(mockEmailService, never()).sendTestEmail(anyString(), anyString());

        // 3. Invalid email format -> 400
        ResponseEntity<ApiResponse<Map<String, Object>>> invalidResp =
                notificationController.sendTestEmail("bad-email");
        assertEquals(HttpStatus.BAD_REQUEST, invalidResp.getStatusCode());

        // 4. Approved recipient -> 200 OK
        when(mockEmailService.sendTestEmail("ao_admin", "approved@nrtec.in"))
                .thenReturn(Map.of("status", "SMTP_ACCEPTED"));
        ResponseEntity<ApiResponse<Map<String, Object>>> okResp =
                notificationController.sendTestEmail("Approved@nrtec.in");
        assertEquals(HttpStatus.OK, okResp.getStatusCode());
        verify(mockEmailService, times(1)).sendTestEmail("ao_admin", "approved@nrtec.in");

        // 5. Immediate repeat within cooldown -> 429 TOO_MANY_REQUESTS
        ResponseEntity<ApiResponse<Map<String, Object>>> rateLimitedResp =
                notificationController.sendTestEmail("approved@nrtec.in");
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, rateLimitedResp.getStatusCode());
        verify(mockEmailService, times(1)).sendTestEmail("ao_admin", "approved@nrtec.in");
    }

    @Test
    @DisplayName("SEC-02: Announcement creation preserves browser/push notifications and disables email broadcast by default")
    void testAnnouncementBroadcastDisabledByDefaultAndPreservesBrowserPush() {
        when(authService.getCurrentUser()).thenReturn(aoAdmin);
        Announcement input = Announcement.builder()
                .title("Campus Maintenance")
                .content("Power maintenance at 5 PM")
                .type("NOTICE")
                .audience("ALL")
                .build();
        when(announcementRepository.save(any(Announcement.class))).thenAnswer(inv -> {
            Announcement a = inv.getArgument(0);
            a.setId("ANN-1");
            return a;
        });
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        ResponseEntity<ApiResponse<Announcement>> resp = announcementController.createAnnouncement(input);
        assertEquals(HttpStatus.OK, resp.getStatusCode());

        // Browser notification + Web Push + FCM preserved
        verify(notificationRepository, times(1)).save(any(Notification.class));
        verify(pushService, times(1)).sendPushToRoleAndDept(eq("ALL"), eq("ALL"), anyString(), anyString(), anyString(), eq("ANN-1"));
        verify(fcmService, times(1)).sendPushToRoleAndDept(eq("ALL"), eq("ALL"), anyString(), anyString(), anyString(), eq("ANN-1"), eq("System"), eq("INFO"));
        // Bulk email NOT triggered
        verify(mockEmailService, never()).sendNotificationEmailAsync(any());
    }

    @Test
    @DisplayName("SEC-02: Announcement email broadcast when enabled requires AO_ADMIN/CREATOR and excludes synthetic accounts")
    void testAnnouncementBroadcastAuthorizationAndSyntheticExclusion() {
        when(announcementRepository.save(any(Announcement.class))).thenAnswer(inv -> {
            Announcement a = inv.getArgument(0);
            a.setId("ANN-2");
            return a;
        });
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));
        ReflectionTestUtils.setField(announcementController, "emailBroadcastEnabled", true);

        // Non-AO/CREATOR (SEMINAR_ADMIN) -> email still suppressed
        when(authService.getCurrentUser()).thenReturn(seminarAdmin);
        announcementController.createAnnouncement(Announcement.builder().title("Test").content("Body").audience("ALL").build());
        verify(mockEmailService, never()).sendNotificationEmailAsync(any());

        // AO_ADMIN -> email triggered
        when(authService.getCurrentUser()).thenReturn(aoAdmin);
        announcementController.createAnnouncement(Announcement.builder().title("Test2").content("Body2").audience("ALL").build());
        verify(mockEmailService, times(1)).sendNotificationEmailAsync(any());

        // Synthetic test accounts excluded on ALL broadcasts
        User syntheticEdu = User.builder().userId("mod_user").email("mod_user@nrtec.edu").role("TRANSPORT_ADMIN").active(true).build();
        User syntheticBlocked = User.builder().userId("dept_user_blocked").email("blocked@gmail.com").role("DEPARTMENT_USER").active(true).build();
        User devAccount = User.builder().userId("sriramsriram123654").email("sriramsriram123654@gmail.com").role("AO_ADMIN").active(true).build();
        when(userRepository.findAll()).thenReturn(List.of(aoAdmin, regularFaculty, syntheticEdu, syntheticBlocked, devAccount));

        Notification allNotif = Notification.builder().recipientRole("ALL").recipientDept("ALL").build();
        List<String> resolved = emailService.resolvePrimaryRecipients(allNotif);
        assertTrue(resolved.contains("ao@nrtec.in"));
        assertTrue(resolved.contains("fac1@nrtec.in"));
        assertFalse(resolved.contains("mod_user@nrtec.edu"));
        assertFalse(resolved.contains("blocked@gmail.com"));
        assertFalse(resolved.contains("sriramsriram123654@gmail.com"));
    }

    @Test
    @DisplayName("SEC-03: HTML escaping prevents script/markup injection in notification and password reset emails")
    void testHtmlEscapingInTemplates() {
        Notification xssNotif = Notification.builder()
                .title("<script>alert('xss')</script> Request")
                .message("Reason: <img src=x onerror=alert(1)> & \"quoted\"")
                .service("Seminar Hall")
                .referenceId("SEM-<123>")
                .build();

        String html = emailService.buildHtmlEmailBody(xssNotif, "REQUEST_REJECTED", "SEM-<123>", "fac1@nrtec.in");
        assertFalse(html.contains("<script>"));
        assertFalse(html.contains("<img src=x"));
        assertTrue(html.contains("&lt;script&gt;alert(&#39;xss&#39;)&lt;/script&gt;"));
        assertTrue(html.contains("&lt;img src=x onerror=alert(1)&gt;"));

        String resetHtml = ReflectionTestUtils.invokeMethod(
                emailService, "buildPasswordResetHtml", "<b onclick=alert(1)>User</b>", "https://example.com?t=1&x=<y>");
        assertNotNull(resetHtml);
        assertFalse(resetHtml.contains("<b onclick=alert(1)>"));
        assertTrue(resetHtml.contains("&lt;b onclick=alert(1)&gt;User&lt;/b&gt;"));
    }

    @Test
    @DisplayName("SEC-04: isOperationalWorkflow classifies ELE, STA, MEAL prefixes consistently with resolvePortalPath")
    void testOperationalPrefixConsistency() {
        List<String> operationalIds = List.of(
                "ECE-ELEC-0004", "ELE-0001", "ELC-0001",
                "CSE-STA-0002", "STA-0002", "STN-0002",
                "IT-MEAL-0003", "MEAL-0003", "MLS-0003",
                "AO-SEM-0045", "ACC-0012", "TRN-0009"
        );
        for (String refId : operationalIds) {
            Notification n = Notification.builder()
                    .recipientRole("AO_ADMIN")
                    .referenceId(refId)
                    .title("Update")
                    .build();
            assertTrue(emailService.isOperationalWorkflow(n), "Expected operational=true for refId: " + refId);
        }

        when(userRepository.findByEmailIgnoreCase("ao@nrtec.in")).thenReturn(Optional.of(aoAdmin));
        assertEquals("/admin/electrical-issues?q=ELE-0001",
                emailService.resolvePortalPath(Notification.builder().build(), "ELE-0001", "ao@nrtec.in"));
        assertEquals("/admin/stationery?q=STA-0002",
                emailService.resolvePortalPath(Notification.builder().build(), "STA-0002", "ao@nrtec.in"));
        assertEquals("/admin/meals?q=MEAL-0003",
                emailService.resolvePortalPath(Notification.builder().build(), "MEAL-0003", "ao@nrtec.in"));
    }

    @Test
    @DisplayName("SEC-05: dispatchAttachmentViaSmtp redacts SMTP password and Apps Script secret in EmailLog errorMessage")
    void testDispatchAttachmentExceptionSanitization() {
        emailService.setMailSender(mailSender);
        when(mailSender.createMimeMessage()).thenThrow(new RuntimeException(
                "SMTP auth failed with pass=super_secret_smtp_pass and secret=super_secret_relay_key\r\nnewline"));
        when(emailLogRepository.existsByDeduplicationKeyAndStatusIn(anyString(), anyCollection())).thenReturn(false);
        when(emailLogRepository.findFirstByDeduplicationKeyAndStatus(anyString(), anyString())).thenReturn(Optional.empty());

        byte[] pdfBytes = "%PDF-1.4\n%test\n".getBytes();
        boolean sent = emailService.sendEmailWithAttachment(
                "fac1@nrtec.in", Collections.emptyList(), "Subject", "<p>Hi</p>", "Hi",
                "report.pdf", pdfBytes, "SEM-TEST-SEC05");

        assertFalse(sent);
        ArgumentCaptor<EmailLog> captor = ArgumentCaptor.forClass(EmailLog.class);
        verify(emailLogRepository, atLeastOnce()).save(captor.capture());
        EmailLog savedLog = captor.getValue();
        assertEquals(EmailLog.STATUS_FAILED, savedLog.getStatus());
        assertFalse(savedLog.getErrorMessage().contains("super_secret_smtp_pass"));
        assertFalse(savedLog.getErrorMessage().contains("super_secret_relay_key"));
        assertTrue(savedLog.getErrorMessage().contains("[REDACTED_PASSWORD]"));
        assertTrue(savedLog.getErrorMessage().contains("[REDACTED_SECRET]"));
    }

    @Test
    @DisplayName("Deduplication: claimEventKey prevents duplicate dispatch for identical reference, category, and recipient")
    void testDuplicateEmailPrevention() {
        when(emailLogRepository.existsByDeduplicationKeyAndStatusIn(anyString(), anyCollection())).thenReturn(false);
        when(emailLogRepository.findFirstByDeduplicationKeyAndStatus(anyString(), anyString())).thenReturn(Optional.empty());

        String key = emailService.buildDeduplicationKey("AO-SEM-9999", "REQUEST_APPROVED", "fac1@nrtec.in");
        assertTrue(emailService.claimEventKey(key));
        assertFalse(emailService.claimEventKey(key));
        emailService.releaseEventKey(key);
        assertTrue(emailService.claimEventKey(key));
    }

    @Test
    @DisplayName("Role-based recipient resolution: HOD and Hostel wardens resolve accurately")
    void testRoleBasedRecipientResolution() {
        User cseHod = User.builder().userId("csehod").email("csehod@nrtec.in")
                .role("DEPARTMENT_HOD").roles(List.of("DEPARTMENT_HOD")).department("CSE").active(true).build();
        User boysWarden = User.builder().userId("hodeee").email("hodeee@nrtec.in")
                .role("DEPARTMENT_HOD").assignedHostels(List.of("Boys Hostel")).department("EEE").active(true).build();
        when(userRepository.findAll()).thenReturn(List.of(cseHod, boysWarden, regularFaculty));

        assertEquals(List.of("csehod@nrtec.in"), emailService.resolveDepartmentHodEmails("CSE"));
        Notification boysNotif = Notification.builder()
                .recipientRole("BOYS_HOSTEL_ADMIN").recipientDept("ADMIN").service("Accommodation").build();
        assertEquals(List.of("hodeee@nrtec.in"), emailService.resolvePrimaryRecipients(boysNotif));
    }
}
