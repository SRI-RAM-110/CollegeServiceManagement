package com.nec.collegeservices.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nec.collegeservices.dto.LoginRequest;
import com.nec.collegeservices.dto.report.ReportFilterRequest;
import com.nec.collegeservices.model.PushSubscription;
import com.nec.collegeservices.model.SeminarBooking;
import com.nec.collegeservices.model.User;
import com.nec.collegeservices.repository.PushSubscriptionRepository;
import com.nec.collegeservices.repository.SeminarBookingRepository;
import com.nec.collegeservices.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("isolated-test")
public class Phase6HttpAuthorizationAndExportTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PushSubscriptionRepository pushSubscriptionRepository;

    @Autowired
    private SeminarBookingRepository seminarBookingRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private final List<String> createdUserIds = new ArrayList<>();
    private final List<String> createdBookingIds = new ArrayList<>();
    private final List<String> createdPushIds = new ArrayList<>();

    @AfterEach
    void cleanup() {
        createdPushIds.forEach(pushSubscriptionRepository::deleteById);
        createdBookingIds.forEach(seminarBookingRepository::deleteById);
        createdUserIds.forEach(userRepository::deleteById);
    }

    private String loginAndGetJwt(String userId, String rawPassword) throws Exception {
        LoginRequest req = new LoginRequest(userId, rawPassword);
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString())
                .get("data").get("token").asText();
    }

    private User createTempUser(String userId, String dept, String role, List<String> roles, List<String> assignedHostels, List<String> assignedHalls) {
        userRepository.findByUserId(userId).ifPresent(userRepository::delete);
        User u = userRepository.save(User.builder()
                .userId(userId)
                .name("Temp " + userId)
                .email(userId + "@test.nec.edu")
                .department(dept)
                .role(role)
                .roles(roles)
                .assignedHostels(assignedHostels)
                .assignedHallIds(assignedHalls)
                .password(passwordEncoder.encode("pass123"))
                .mustChangePassword(false)
                .active(true)
                .build());
        createdUserIds.add(u.getId());
        return u;
    }

    @Test
    @DisplayName("HTTP Filter Chain: Unauthenticated and invalid JWT requests are rejected cleanly without secret leakage")
    void testUnauthenticatedAndInvalidJwt() throws Exception {
        mockMvc.perform(post("/api/notifications/test-email").param("targetEmail", "x@test.nec.edu"))
                .andExpect(status().is4xxClientError());

        mockMvc.perform(post("/api/reports/data")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().is4xxClientError());

        MvcResult invalidJwt = mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer invalid.jwt.token"))
                .andExpect(status().is4xxClientError())
                .andReturn();

        String body = invalidJwt.getResponse().getContentAsString();
        assertFalse(body.contains("mongodb"), "Error response must not expose MongoDB details");
        assertFalse(body.contains("Exception"), "Error response must not expose stack traces");
    }

    @Test
    @DisplayName("HTTP Filter Chain: /api/notifications/test-email enforces AO_ADMIN and stays disabled in isolated-test")
    void testTestEmailEndpointHttpAuthorization() throws Exception {
        String deptJwt = loginAndGetJwt("CSE001", "dept123");
        mockMvc.perform(post("/api/notifications/test-email")
                        .header("Authorization", "Bearer " + deptJwt)
                        .param("targetEmail", "x@test.nec.edu"))
                .andExpect(status().isForbidden());

        String aoJwt = loginAndGetJwt("AO001", "admin123");
        mockMvc.perform(post("/api/notifications/test-email")
                        .header("Authorization", "Bearer " + aoJwt)
                        .param("targetEmail", "x@test.nec.edu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISABLED_IN_ISOLATED_TEST"));
    }

    @Test
    @DisplayName("HTTP Filter Chain: Push unsubscribe enforces ownership and does not delete another user's subscription")
    void testPushUnsubscribeHttpOwnership() throws Exception {
        createTempUser("HTTP_PUSH_OWNER", "CSE", "DEPARTMENT_USER", List.of("DEPARTMENT_USER"), List.of(), List.of());
        createTempUser("HTTP_PUSH_ATTACKER", "CSE", "DEPARTMENT_USER", List.of("DEPARTMENT_USER"), List.of(), List.of());

        PushSubscription sub = pushSubscriptionRepository.save(PushSubscription.builder()
                .userId("HTTP_PUSH_OWNER")
                .endpoint("https://push.example.test/sub-owner-1")
                .p256dh("key")
                .auth("auth")
                .build());
        createdPushIds.add(sub.getId());

        String attackerJwt = loginAndGetJwt("HTTP_PUSH_ATTACKER", "pass123");
        mockMvc.perform(post("/api/push/unsubscribe")
                        .header("Authorization", "Bearer " + attackerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("endpoint", "https://push.example.test/sub-owner-1"))))
                .andExpect(status().isOk());

        assertTrue(pushSubscriptionRepository.findByEndpoint("https://push.example.test/sub-owner-1").isPresent(),
                "Attacker must NOT be able to delete owner's push subscription");
    }

    @Test
    @DisplayName("HTTP Report Exports (JSON/PDF/Excel): Department HOD sees zero cross-department leakage")
    void testReportExportsEnforceDepartmentScope() throws Exception {
        createTempUser("HTTP_CSE_HOD", "CSE", "DEPARTMENT_HOD",
                List.of("DEPARTMENT_HOD"), List.of(), List.of());

        SeminarBooking cseBooking = seminarBookingRepository.save(SeminarBooking.builder()
                .bookingId("HTTP-CSE-BK-1")
                .hallId("SH-1")
                .hallName("Seminar Hall 1")
                .department("CSE")
                .eventTitle("CSE Dept Symposium")
                .date("2026-12-20")
                .slot("FORENOON")
                .status("APPROVED")
                .requesterUserId("CSE001")
                .build());
        createdBookingIds.add(cseBooking.getId());

        SeminarBooking eceBooking = seminarBookingRepository.save(SeminarBooking.builder()
                .bookingId("HTTP-ECE-BK-1")
                .hallId("SH-1")
                .hallName("Seminar Hall 1")
                .department("ECE")
                .eventTitle("ECE Dept Symposium")
                .date("2026-12-21")
                .slot("FORENOON")
                .status("APPROVED")
                .requesterUserId("ECE001")
                .build());
        createdBookingIds.add(eceBooking.getId());

        String hodJwt = loginAndGetJwt("HTTP_CSE_HOD", "pass123");
        ReportFilterRequest filter = new ReportFilterRequest();
        filter.setDepartment("ECE"); // Attempt cross-department query

        MvcResult jsonRes = mockMvc.perform(post("/api/reports/data")
                        .header("Authorization", "Bearer " + hodJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(filter)))
                .andExpect(status().isOk())
                .andReturn();

        String jsonBody = jsonRes.getResponse().getContentAsString();
        assertFalse(jsonBody.contains("HTTP-ECE-BK-1"), "CSE HOD must NEVER see ECE booking in JSON report");
        assertTrue(jsonBody.contains("HTTP-CSE-BK-1"), "CSE HOD must see own CSE booking in JSON report");

        MvcResult pdfRes = mockMvc.perform(post("/api/reports/export/pdf")
                        .header("Authorization", "Bearer " + hodJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(filter)))
                .andExpect(status().isOk())
                .andReturn();
        byte[] pdfBytes = pdfRes.getResponse().getContentAsByteArray();
        assertTrue(pdfBytes.length > 100 && pdfBytes[0] == '%' && pdfBytes[1] == 'P' && pdfBytes[2] == 'D' && pdfBytes[3] == 'F',
                "PDF export must return valid %PDF bytes");

        MvcResult excelRes = mockMvc.perform(post("/api/reports/export/excel")
                        .header("Authorization", "Bearer " + hodJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(filter)))
                .andExpect(status().isOk())
                .andReturn();
        byte[] xlsxBytes = excelRes.getResponse().getContentAsByteArray();
        assertTrue(xlsxBytes.length > 100 && xlsxBytes[0] == 'P' && xlsxBytes[1] == 'K',
                "Excel export must return valid OOXML (PK) bytes");
    }

    @Test
    @DisplayName("HTTP Report Scope (Policy A): Multi-role HOD+Coordinator is strictly isolated to assigned halls")
    void testMultiRoleCoordinatorHallIsolationInReports() throws Exception {
        createTempUser("HTTP_CSE_COORD_HOD", "CSE", "DEPARTMENT_HOD",
                List.of("DEPARTMENT_HOD", "SEMINAR_COORDINATOR"), List.of(), List.of("SH-1"));

        SeminarBooking sh2Booking = seminarBookingRepository.save(SeminarBooking.builder()
                .bookingId("HTTP-SH2-BK-1")
                .hallId("SH-2")
                .hallName("Seminar Hall 2")
                .department("ECE")
                .eventTitle("SH-2 Unassigned Hall Event")
                .date("2026-12-22")
                .slot("FORENOON")
                .status("APPROVED")
                .requesterUserId("ECE001")
                .build());
        createdBookingIds.add(sh2Booking.getId());

        String coordJwt = loginAndGetJwt("HTTP_CSE_COORD_HOD", "pass123");
        MvcResult jsonRes = mockMvc.perform(post("/api/reports/data")
                        .header("Authorization", "Bearer " + coordJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andReturn();

        assertFalse(jsonRes.getResponse().getContentAsString().contains("HTTP-SH2-BK-1"),
                "Coordinator assigned only to SH-1 must NEVER see SH-2 booking");
    }

    @Test
    @DisplayName("HTTP CORS Hardening: Trusted localhost origin allowed, untrusted origin rejected")
    void testCorsPolicy() throws Exception {
        mockMvc.perform(options("/api/auth/login")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));

        mockMvc.perform(options("/api/auth/login")
                        .header("Origin", "https://evil-attacker.example.com")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }
}
