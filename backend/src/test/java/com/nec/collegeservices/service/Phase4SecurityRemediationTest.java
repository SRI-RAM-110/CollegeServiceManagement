package com.nec.collegeservices.service;

import com.nec.collegeservices.controller.AccommodationController;
import com.nec.collegeservices.controller.NotificationController;
import com.nec.collegeservices.controller.PushController;
import com.nec.collegeservices.controller.SeminarController;
import com.nec.collegeservices.dto.AccommodationRequestDTO;
import com.nec.collegeservices.dto.ApiResponse;
import com.nec.collegeservices.dto.report.ReportDataDTO;
import com.nec.collegeservices.dto.report.ReportFilterRequest;
import com.nec.collegeservices.dto.report.UserReportPermissionsDTO;
import com.nec.collegeservices.exception.BadRequestException;
import com.nec.collegeservices.model.*;
import com.nec.collegeservices.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Phase4SecurityRemediationTest {

    @Mock private AuthService authService;
    @Mock private EmailService emailService;
    @Mock private NotificationService notificationService;
    @Mock private PushSubscriptionRepository pushSubscriptionRepository;
    @Mock private FcmService fcmService;
    @Mock private UserRepository userRepository;
    @Mock private AccommodationRoomRepository roomRepository;
    @Mock private AccommodationRequestRepository accommodationRepository;
    @Mock private RequestIdService requestIdService;
    @Mock private RequesterResolver requesterResolver;
    @Mock private SeminarBookingRepository seminarBookingRepository;
    @Mock private SeminarHallRepository seminarHallRepository;
    @Mock private TransportRequestRepository transportRequestRepository;
    @Mock private StationeryRequestRepository stationeryRequestRepository;
    @Mock private MealRequestRepository mealRequestRepository;
    @Mock private PdfReportGenerator pdfReportGenerator;
    @Mock private ExcelReportGenerator excelReportGenerator;
    @Mock private SeminarEventInspectionRepository inspectionRepository;

    private NotificationController notificationController;
    private PushService pushService;
    private PushController pushController;
    private AccommodationService accommodationService;
    private ReportService reportService;
    private SeminarService seminarService;
    private SeminarController seminarController;
    private SeminarInspectionService seminarInspectionService;

    private User aoAdmin;
    private User boysWarden;
    private User girlsWarden;
    private User mealsAdmin;
    private User transportAdmin;
    private User stationeryAdmin;
    private User deptHod;
    private User deptUser;
    private User coordinatorSh1;

    @BeforeEach
    void setUp() {
        aoAdmin = User.builder()
                .userId("ao_admin_1").name("AO Admin").role("AO_ADMIN").roles(List.of("AO_ADMIN"))
                .department("ADMIN").active(true).build();

        boysWarden = User.builder()
                .userId("hodeee").name("Boys Warden").role("DEPARTMENT_HOD")
                .roles(List.of("DEPARTMENT_HOD", "DEPARTMENT_USER"))
                .servicePermissions(List.of("ACCOMMODATION_ADMIN"))
                .assignedHostels(List.of("Boys Hostel"))
                .department("EEE").active(true).build();

        girlsWarden = User.builder()
                .userId("moturi").name("Girls Warden").role("DEPARTMENT_USER")
                .roles(List.of("DEPARTMENT_USER", "GIRLS_HOSTEL_ADMIN"))
                .servicePermissions(List.of("ACCOMMODATION_ADMIN"))
                .assignedHostels(List.of("Girls Hostel"))
                .department("CSE").active(true).build();

        mealsAdmin = User.builder()
                .userId("meals_1").name("Meals Admin").role("SERVICE_ADMIN")
                .servicePermissions(List.of("MEALS_ADMIN")).department("ADMIN").active(true).build();

        transportAdmin = User.builder()
                .userId("trans_1").name("Transport Admin").role("SERVICE_ADMIN")
                .servicePermissions(List.of("TRANSPORT_ADMIN")).department("ADMIN").active(true).build();

        stationeryAdmin = User.builder()
                .userId("stat_1").name("Stationery Admin").role("SERVICE_ADMIN")
                .servicePermissions(List.of("STATIONERY_ADMIN")).department("ADMIN").active(true).build();

        deptHod = User.builder()
                .userId("csehod").name("CSE HOD").role("DEPARTMENT_HOD")
                .roles(List.of("DEPARTMENT_HOD", "DEPARTMENT_USER")).department("CSE").active(true).build();

        deptUser = User.builder()
                .userId("cse_fac").name("CSE Faculty").role("DEPARTMENT_USER")
                .roles(List.of("DEPARTMENT_USER")).department("CSE").active(true).build();

        coordinatorSh1 = User.builder()
                .userId("coord_sh1").name("SH-1 Coordinator").role("SEMINAR_COORDINATOR")
                .roles(List.of("SEMINAR_COORDINATOR")).assignedHallIds(List.of("SH-1"))
                .department("CSE").active(true).build();

        notificationController = new NotificationController();
        ReflectionTestUtils.setField(notificationController, "authService", authService);
        ReflectionTestUtils.setField(notificationController, "emailService", emailService);
        ReflectionTestUtils.setField(notificationController, "notificationService", notificationService);

        pushService = new PushService();
        ReflectionTestUtils.setField(pushService, "subscriptionRepository", pushSubscriptionRepository);
        ReflectionTestUtils.setField(pushService, "userRepository", userRepository);

        pushController = new PushController();
        ReflectionTestUtils.setField(pushController, "pushService", pushService);
        ReflectionTestUtils.setField(pushController, "fcmService", fcmService);
        ReflectionTestUtils.setField(pushController, "authService", authService);

        accommodationService = new AccommodationService();
        ReflectionTestUtils.setField(accommodationService, "roomRepository", roomRepository);
        ReflectionTestUtils.setField(accommodationService, "requestRepository", accommodationRepository);
        ReflectionTestUtils.setField(accommodationService, "notificationService", notificationService);
        ReflectionTestUtils.setField(accommodationService, "requestIdService", requestIdService);
        ReflectionTestUtils.setField(accommodationService, "requesterResolver", requesterResolver);
        ReflectionTestUtils.setField(accommodationService, "authService", authService);

        reportService = new ReportService();
        ReflectionTestUtils.setField(reportService, "seminarBookingRepository", seminarBookingRepository);
        ReflectionTestUtils.setField(reportService, "accommodationRequestRepository", accommodationRepository);
        ReflectionTestUtils.setField(reportService, "transportRequestRepository", transportRequestRepository);
        ReflectionTestUtils.setField(reportService, "stationeryRequestRepository", stationeryRequestRepository);
        ReflectionTestUtils.setField(reportService, "mealRequestRepository", mealRequestRepository);
        ReflectionTestUtils.setField(reportService, "seminarHallRepository", seminarHallRepository);
        ReflectionTestUtils.setField(reportService, "userRepository", userRepository);
        ReflectionTestUtils.setField(reportService, "pdfReportGenerator", pdfReportGenerator);
        ReflectionTestUtils.setField(reportService, "excelReportGenerator", excelReportGenerator);

        seminarService = new SeminarService();
        ReflectionTestUtils.setField(seminarService, "bookingRepository", seminarBookingRepository);
        ReflectionTestUtils.setField(seminarService, "hallRepository", seminarHallRepository);
        ReflectionTestUtils.setField(seminarService, "notificationService", notificationService);
        ReflectionTestUtils.setField(seminarService, "requestIdService", requestIdService);
        ReflectionTestUtils.setField(seminarService, "requesterResolver", requesterResolver);
        ReflectionTestUtils.setField(seminarService, "authService", authService);
        ReflectionTestUtils.setField(seminarService, "userRepository", userRepository);

        seminarController = new SeminarController();
        ReflectionTestUtils.setField(seminarController, "seminarService", seminarService);
        ReflectionTestUtils.setField(seminarController, "authService", authService);

        seminarInspectionService = new SeminarInspectionService();
        ReflectionTestUtils.setField(seminarInspectionService, "inspectionRepository", inspectionRepository);
    }

    // =========================================================================
    // 1. TEST EMAIL AUTHORIZATION
    // =========================================================================
    @Test
    @DisplayName("1a. NotificationController.sendTestEmail enforces @PreAuthorize('hasRole(AO_ADMIN)') and rejects non-AO users")
    void testSendTestEmail_AuthorizedAndUnauthorized() throws NoSuchMethodException {
        Method m = NotificationController.class.getMethod("sendTestEmail", String.class);
        PreAuthorize preAuth = m.getAnnotation(PreAuthorize.class);
        assertNotNull(preAuth, "sendTestEmail must have @PreAuthorize");
        assertEquals("hasRole('AO_ADMIN')", preAuth.value());

        // Unauthorized: regular faculty -> 403 Forbidden
        when(authService.getCurrentUser()).thenReturn(deptUser);
        ResponseEntity<ApiResponse<Map<String, Object>>> respForbidden = notificationController.sendTestEmail("test@nrtec.in");
        assertEquals(HttpStatus.FORBIDDEN, respForbidden.getStatusCode());
        verify(emailService, never()).sendTestEmail(anyString(), anyString());

        // Unauthorized: service admin -> 403 Forbidden
        when(authService.getCurrentUser()).thenReturn(mealsAdmin);
        assertEquals(HttpStatus.FORBIDDEN, notificationController.sendTestEmail("test@nrtec.in").getStatusCode());

        // Authorized: AO_ADMIN with feature flag disabled -> 403 Forbidden
        when(authService.getCurrentUser()).thenReturn(aoAdmin);
        assertEquals(HttpStatus.FORBIDDEN, notificationController.sendTestEmail("test@nrtec.in").getStatusCode());

        // Authorized: AO_ADMIN with feature flag enabled + allowlisted recipient -> 200 OK
        ReflectionTestUtils.setField(notificationController, "testEmailEnabled", true);
        ReflectionTestUtils.setField(notificationController, "allowedTestRecipients", "test@nrtec.in");
        when(emailService.sendTestEmail("ao_admin_1", "test@nrtec.in")).thenReturn(Map.of("status", "SENT"));
        ResponseEntity<ApiResponse<Map<String, Object>>> respOk = notificationController.sendTestEmail("test@nrtec.in");
        assertEquals(HttpStatus.OK, respOk.getStatusCode());
        verify(emailService, times(1)).sendTestEmail("ao_admin_1", "test@nrtec.in");
    }

    // =========================================================================
    // 2. HOSTEL & GUEST HOUSE AUTHORIZATION (CROSS-HOSTEL + CANCEL/RESCHEDULE)
    // =========================================================================
    @Test
    @DisplayName("2a. User.isAssignedToHostel denies Guest House to Boys/Girls Hostel wardens")
    void testUserIsAssignedToHostel_GuestHouseDeniedToWardens() {
        assertTrue(boysWarden.isAssignedToHostel("Boys Hostel"));
        assertFalse(boysWarden.isAssignedToHostel("Girls Hostel"));
        assertFalse(boysWarden.isAssignedToHostel("Guest House"));

        assertTrue(girlsWarden.isAssignedToHostel("Girls Hostel"));
        assertFalse(girlsWarden.isAssignedToHostel("Boys Hostel"));
        assertFalse(girlsWarden.isAssignedToHostel("Guest House"));

        assertTrue(aoAdmin.isAssignedToHostel("Guest House"));
        assertTrue(aoAdmin.isAssignedToHostel("Boys Hostel"));
        assertTrue(aoAdmin.isAssignedToHostel("Girls Hostel"));
    }

    @Test
    @DisplayName("2b. Cross-hostel cancellation & reschedule approval denied for wrong warden and Guest House")
    void testCrossHostelCancelAndRescheduleIsolation() {
        AccommodationRequest girlsCancelReq = AccommodationRequest.builder()
                .id("ACC-G1").requestId("CSE-ACC-G1").hostel("Girls Hostel").roomId("GH-AC-1")
                .requesterUserId("cse_fac").status("CANCELLATION_REQUESTED").build();

        AccommodationRequest boysCancelReq = AccommodationRequest.builder()
                .id("ACC-B1").requestId("CSE-ACC-B1").hostel("Boys Hostel").roomId("BH-AC-1")
                .requesterUserId("cse_fac").status("CANCELLATION_REQUESTED").build();

        AccommodationRequest guestHouseCancelReq = AccommodationRequest.builder()
                .id("ACC-GH1").requestId("CSE-ACC-GH1").hostel("Guest House").roomId("GUEST-1")
                .requesterUserId("cse_fac").status("CANCELLATION_REQUESTED").build();

        when(accommodationRepository.findById("ACC-G1")).thenReturn(Optional.of(girlsCancelReq));
        when(accommodationRepository.findById("ACC-B1")).thenReturn(Optional.of(boysCancelReq));
        when(accommodationRepository.findById("ACC-GH1")).thenReturn(Optional.of(guestHouseCancelReq));
        when(accommodationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        // Boys warden cannot approve/reject Girls Hostel or Guest House cancellations
        assertThrows(AccessDeniedException.class, () -> accommodationService.approveCancellation("ACC-G1", boysWarden));
        assertThrows(AccessDeniedException.class, () -> accommodationService.rejectCancellation("ACC-G1", "no", boysWarden));
        assertThrows(AccessDeniedException.class, () -> accommodationService.approveCancellation("ACC-GH1", boysWarden));

        // Girls warden cannot approve/reject Boys Hostel or Guest House cancellations
        assertThrows(AccessDeniedException.class, () -> accommodationService.approveCancellation("ACC-B1", girlsWarden));
        assertThrows(AccessDeniedException.class, () -> accommodationService.rejectCancellation("ACC-B1", "no", girlsWarden));
        assertThrows(AccessDeniedException.class, () -> accommodationService.approveCancellation("ACC-GH1", girlsWarden));

        // Authorized Boys warden CAN approve Boys Hostel cancellation
        AccommodationRequest boysApproved = accommodationService.approveCancellation("ACC-B1", boysWarden);
        assertEquals("CANCELLED", boysApproved.getStatus());

        // Authorized AO_ADMIN CAN approve Guest House cancellation
        AccommodationRequest ghApproved = accommodationService.approveCancellation("ACC-GH1", aoAdmin);
        assertEquals("CANCELLED", ghApproved.getStatus());
    }

    @Test
    @DisplayName("2c. Cross-hostel reschedule approval checks both source and target hostel")
    void testCrossHostelRescheduleTargetCheck() {
        AccommodationRequest boysResched = AccommodationRequest.builder()
                .id("ACC-R1").requestId("CSE-ACC-R1").hostel("Boys Hostel").roomId("BH-AC-1")
                .rescheduledRoomId("GH-AC-1")
                .rescheduledCheckInDate(LocalDate.now().plusDays(3).toString())
                .rescheduledCheckOutDate(LocalDate.now().plusDays(5).toString())
                .requesterUserId("cse_fac").status("RESCHEDULE_REQUESTED").build();

        AccommodationRoom girlsRoom = AccommodationRoom.builder()
                .roomId("GH-AC-1").hostel("Girls Hostel").active(true).build();

        when(accommodationRepository.findById("ACC-R1")).thenReturn(Optional.of(boysResched));
        when(roomRepository.findByRoomId("GH-AC-1")).thenReturn(Optional.of(girlsRoom));
        when(accommodationRepository.findActiveBookingsForRoom("GH-AC-1")).thenReturn(Collections.emptyList());
        when(accommodationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        // Boys warden cannot approve reschedule into Girls Hostel
        assertThrows(AccessDeniedException.class, () -> accommodationService.approveReschedule("ACC-R1", boysWarden));

        // AO_ADMIN can approve cross-hostel reschedule
        AccommodationRequest approved = accommodationService.approveReschedule("ACC-R1", aoAdmin);
        assertEquals("APPROVED", approved.getStatus());
        assertEquals("Girls Hostel", approved.getHostel());
    }

    @Test
    @DisplayName("2d. AccommodationController cancel/reschedule @PreAuthorize includes BOYS_HOSTEL_ADMIN and GIRLS_HOSTEL_ADMIN")
    void testAccommodationControllerAnnotationsIncludeHostelAdmins() throws NoSuchMethodException {
        for (String name : List.of("approveCancellation", "approveReschedule")) {
            Method m = AccommodationController.class.getMethod(name, String.class);
            PreAuthorize pa = m.getAnnotation(PreAuthorize.class);
            assertNotNull(pa);
            assertTrue(pa.value().contains("BOYS_HOSTEL_ADMIN"));
            assertTrue(pa.value().contains("GIRLS_HOSTEL_ADMIN"));
        }
    }

    // =========================================================================
    // 3. GUEST HOUSE BOOKING CREATION
    // =========================================================================
    @Test
    @DisplayName("3. Guest House booking creation is permitted and routed to Guest House room")
    void testGuestHouseBookingCreationAllowed() {
        AccommodationRoom ghRoom = AccommodationRoom.builder()
                .roomId("GUEST-1").hostel("Guest House").roomType("AC Suite").active(true).build();

        when(roomRepository.findByRoomId("GUEST-1")).thenReturn(Optional.of(ghRoom));
        when(accommodationRepository.findActiveBookingsForRoom("GUEST-1")).thenReturn(Collections.emptyList());
        when(requestIdService.generateRequestId(anyString(), any(), anyString())).thenReturn("CSE-ACC-999");
        when(accommodationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        AccommodationRequestDTO dto = new AccommodationRequestDTO();
        dto.setHostel("Guest House");
        dto.setRoomId("GUEST-1");
        dto.setRoomType("AC Suite");
        dto.setGuestsCount(1);
        dto.setFacultyOrGuestName("Dr. Visiting Prof");
        dto.setCheckInDate(LocalDate.now().plusDays(2).toString());
        dto.setCheckOutDate(LocalDate.now().plusDays(4).toString());
        dto.setPurpose("Guest Lecture");

        AccommodationRequest created = accommodationService.createRequest(dto, deptUser);
        assertNotNull(created);
        assertEquals("Guest House", created.getHostel());
        assertEquals("PENDING_AO_APPROVAL", created.getStatus());
    }

    // =========================================================================
    // 4. PUSH SUBSCRIPTION OWNERSHIP
    // =========================================================================
    @Test
    @DisplayName("4. PushController.unsubscribe enforces authentication and user-scoped deletion")
    void testPushUnsubscribeOwnership() {
        // Unauthenticated -> 401
        when(authService.getCurrentUser()).thenReturn(null);
        ResponseEntity<ApiResponse<Void>> unauthResp = pushController.unsubscribe(Map.of("endpoint", "https://push.example/ep1"));
        assertEquals(HttpStatus.UNAUTHORIZED, unauthResp.getStatusCode());
        verify(pushSubscriptionRepository, never()).deleteByEndpoint(anyString());
        verify(pushSubscriptionRepository, never()).deleteByUserIdAndEndpoint(anyString(), anyString());

        // Authenticated -> deletes strictly by caller userId + endpoint
        when(authService.getCurrentUser()).thenReturn(deptUser);
        ResponseEntity<ApiResponse<Void>> okResp = pushController.unsubscribe(Map.of("endpoint", "https://push.example/ep1"));
        assertEquals(HttpStatus.OK, okResp.getStatusCode());
        verify(pushSubscriptionRepository, times(1)).deleteByUserIdAndEndpoint("cse_fac", "https://push.example/ep1");
        verify(pushSubscriptionRepository, never()).deleteByEndpoint(anyString());
    }

    // =========================================================================
    // 5. REPORT SERVICE ISOLATION (JSON, PDF, EXCEL)
    // =========================================================================
    @Test
    @DisplayName("5a. Service admins are restricted to their own service in JSON, PDF, and Excel reports")
    void testReportServiceIsolation_ServiceAdmins() {
        when(seminarHallRepository.findAll()).thenReturn(Collections.emptyList());
        when(userRepository.findAll()).thenReturn(Collections.emptyList());
        when(seminarBookingRepository.findAll()).thenReturn(List.of(
                SeminarBooking.builder().bookingId("S1").department("CSE").hallId("SH-1").status("APPROVED").date("2026-11-20").createdAt(LocalDateTime.now()).build()));
        when(transportRequestRepository.findAll()).thenReturn(List.of(
                TransportRequest.builder().requestId("T1").department("CSE").status("APPROVED").tripDate("2026-11-20").createdAt(LocalDateTime.now()).build()));
        when(stationeryRequestRepository.findAll()).thenReturn(List.of(
                StationeryRequest.builder().requestId("ST1").department("CSE").status("APPROVED").createdAt(LocalDateTime.now()).build()));
        when(mealRequestRepository.findAll()).thenReturn(List.of(
                MealRequest.builder().requestId("M1").department("CSE").status("APPROVED").date("2026-11-20").createdAt(LocalDateTime.now()).build()));
        when(accommodationRepository.findAll()).thenReturn(Collections.emptyList());
        when(pdfReportGenerator.generatePdf(any())).thenReturn(new byte[]{1, 2, 3});
        when(excelReportGenerator.generateExcel(any())).thenReturn(new byte[]{4, 5, 6});

        // MEALS_ADMIN permissions only allow MEALS
        UserReportPermissionsDTO mealsPerm = reportService.getUserPermissions(mealsAdmin);
        assertEquals(List.of("MEALS"), mealsPerm.getAllowedServices());

        // MEALS_ADMIN querying ALL returns only MEALS across JSON, PDF, and Excel
        ReportFilterRequest allFilter = ReportFilterRequest.builder().service("ALL").dateRangeType("ALL").build();
        ReportDataDTO mealsData = reportService.generateReportData(allFilter, mealsAdmin);
        assertEquals(1, mealsData.getDetailedRecords().size());
        assertEquals("Snacks & Meals", mealsData.getDetailedRecords().get(0).getService());

        assertNotNull(reportService.generateReportPdf(allFilter, mealsAdmin));
        assertNotNull(reportService.generateReportExcel(allFilter, mealsAdmin));

        // MEALS_ADMIN explicitly requesting TRANSPORT -> AccessDeniedException across JSON, PDF, Excel
        ReportFilterRequest transFilter = ReportFilterRequest.builder().service("TRANSPORT").dateRangeType("ALL").build();
        assertThrows(AccessDeniedException.class, () -> reportService.generateReportData(transFilter, mealsAdmin));
        assertThrows(AccessDeniedException.class, () -> reportService.generateReportPdf(transFilter, mealsAdmin));
        assertThrows(AccessDeniedException.class, () -> reportService.generateReportExcel(transFilter, mealsAdmin));

        // TRANSPORT_ADMIN denied STATIONERY
        ReportFilterRequest statFilter = ReportFilterRequest.builder().service("STATIONERY").dateRangeType("ALL").build();
        assertThrows(AccessDeniedException.class, () -> reportService.generateReportData(statFilter, transportAdmin));

        // STATIONERY_ADMIN denied MEALS
        ReportFilterRequest mealFilter = ReportFilterRequest.builder().service("MEALS").dateRangeType("ALL").build();
        assertThrows(AccessDeniedException.class, () -> reportService.generateReportData(mealFilter, stationeryAdmin));
    }

    @Test
    @DisplayName("5b. Hostel-only admin (BOYS_HOSTEL_ADMIN without ACCOMMODATION_ADMIN) is not treated as department user")
    void testReportServiceIsolation_HostelOnlyAdmin() {
        User boysOnly = User.builder()
                .userId("boys_only").name("Boys Only").role("BOYS_HOSTEL_ADMIN")
                .assignedHostels(List.of("Boys Hostel")).department("EEE").active(true).build();

        when(seminarHallRepository.findAll()).thenReturn(Collections.emptyList());
        when(userRepository.findAll()).thenReturn(Collections.emptyList());

        UserReportPermissionsDTO perm = reportService.getUserPermissions(boysOnly);
        assertTrue(perm.isServiceAdmin());
        assertFalse(perm.isDepartmentUser());
        assertEquals(List.of("ACCOMMODATION"), perm.getAllowedServices());
    }

    @Test
    @DisplayName("5c. Department HOD retains department-scoped access across services")
    void testReportService_DeptHodRetainsDeptScope() {
        when(seminarHallRepository.findAll()).thenReturn(Collections.emptyList());
        when(userRepository.findAll()).thenReturn(Collections.emptyList());
        when(seminarBookingRepository.findAll()).thenReturn(List.of(
                SeminarBooking.builder().bookingId("S-CSE").department("CSE").hallId("SH-1").status("APPROVED").date("2026-11-20").createdAt(LocalDateTime.now()).build(),
                SeminarBooking.builder().bookingId("S-ECE").department("ECE").hallId("SH-2").status("APPROVED").date("2026-11-20").createdAt(LocalDateTime.now()).build()));
        when(accommodationRepository.findAll()).thenReturn(Collections.emptyList());
        when(transportRequestRepository.findAll()).thenReturn(Collections.emptyList());
        when(stationeryRequestRepository.findAll()).thenReturn(Collections.emptyList());
        when(mealRequestRepository.findAll()).thenReturn(Collections.emptyList());

        ReportFilterRequest filter = ReportFilterRequest.builder().service("ALL").department("ECE").dateRangeType("ALL").build();
        ReportDataDTO data = reportService.generateReportData(filter, deptHod);
        assertEquals(1, data.getDetailedRecords().size());
        assertEquals("CSE", data.getDetailedRecords().get(0).getDepartment());
    }

    // =========================================================================
    // 6. SEMINAR COORDINATOR ISOLATION
    // =========================================================================
    @Test
    @DisplayName("6a. SeminarController.getBookedSlots restricts coordinator to assigned halls only")
    void testSeminarBookedSlots_CoordinatorHallIsolation() {
        SeminarBooking b1 = SeminarBooking.builder().bookingId("B1").hallId("SH-1").date("2026-11-10").requestedBy("Other").build();
        SeminarBooking b2 = SeminarBooking.builder().bookingId("B2").hallId("SH-2").date("2026-11-12").requestedBy("Other").build();

        when(seminarBookingRepository.findAll()).thenReturn(List.of(b1, b2));
        when(authService.getCurrentUser()).thenReturn(coordinatorSh1);

        ResponseEntity<ApiResponse<List<SeminarBooking>>> coordResp = seminarController.getBookedSlots("2026-11-01", "2026-11-30", null);
        List<SeminarBooking> coordList = coordResp.getBody().getData();
        assertEquals(1, coordList.size());
        assertEquals("SH-1", coordList.get(0).getHallId());

        when(authService.getCurrentUser()).thenReturn(aoAdmin);
        ResponseEntity<ApiResponse<List<SeminarBooking>>> aoResp = seminarController.getBookedSlots("2026-11-01", "2026-11-30", null);
        assertEquals(2, aoResp.getBody().getData().size());
    }

    @Test
    @DisplayName("6b. SeminarInspectionService normalizes hall aliases via User.isAssignedToHall")
    void testSeminarInspection_HallAliasNormalization() {
        SeminarEventInspection insp = SeminarEventInspection.builder()
                .id("INSP-1")
                .hallId("Seminar Hall 1") // alias for SH-1
                .department("ECE")
                .requesterUserId("ece_user")
                .build();

        when(inspectionRepository.findById("INSP-1")).thenReturn(Optional.of(insp));

        // coordinatorSh1 has assignedHallIds=["SH-1"], which matches "Seminar Hall 1"
        SeminarEventInspection fetched = seminarInspectionService.getInspectionById("INSP-1", coordinatorSh1);
        assertNotNull(fetched);
        assertEquals("INSP-1", fetched.getId());
    }

    // =========================================================================
    // 7. SELF-APPROVAL AUTHORIZATION FOR ASSIGNED SEMINAR COORDINATOR
    // =========================================================================
    @Test
    @DisplayName("7. Assigned SeminarCoordinator can self-approve on their assigned hall")
    void testSeminarCoordinatorCanSelfApproveOnAssignedHall() {
        SeminarBooking ownBooking = SeminarBooking.builder()
                .id("SEM-SELF").bookingId("CSE-SEM-SELF").hallId("SH-1")
                .requesterUserId("coord_sh1").requestedBy("SH-1 Coordinator")
                .status("PENDING").date("2026-12-10").slot("FORENOON").build();

        when(seminarBookingRepository.findById("SEM-SELF")).thenReturn(Optional.of(ownBooking));
        when(seminarBookingRepository.findActiveBookingsForHallAndDate(anyString(), anyString()))
                .thenReturn(Collections.emptyList());
        when(seminarBookingRepository.save(any(SeminarBooking.class))).thenAnswer(inv -> inv.getArgument(0));

        SeminarBooking approved = seminarService.approveBooking("SEM-SELF", coordinatorSh1);
        assertEquals("APPROVED", approved.getStatus());
        assertEquals("SH-1 Coordinator", approved.getApprovedBy());
    }
}
