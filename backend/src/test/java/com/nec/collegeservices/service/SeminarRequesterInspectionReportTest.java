package com.nec.collegeservices.service;

import com.nec.collegeservices.dto.SeminarInspectionSubmitDTO;
import com.nec.collegeservices.exception.BadRequestException;
import com.nec.collegeservices.model.SeminarBooking;
import com.nec.collegeservices.model.SeminarEventInspection;
import com.nec.collegeservices.model.SeminarHall;
import com.nec.collegeservices.model.User;
import com.nec.collegeservices.repository.SeminarBookingRepository;
import com.nec.collegeservices.repository.SeminarEventInspectionRepository;
import com.nec.collegeservices.repository.SeminarHallRepository;
import com.nec.collegeservices.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class SeminarRequesterInspectionReportTest {

    private static final ZoneId COLLEGE_ZONE = ZoneId.of("Asia/Kolkata");

    @Mock private SeminarEventInspectionRepository inspectionRepository;
    @Mock private SeminarBookingRepository bookingRepository;
    @Mock private SeminarHallRepository hallRepository;
    @Mock private UserRepository userRepository;
    @Mock private PdfGenerationService pdfGenerationService;
    @Mock private EmailService emailService;
    @Mock private NotificationService notificationService;

    @InjectMocks
    private SeminarInspectionService inspectionService;

    private User cseHod;
    private User otherCseUser;
    private User eceUser;
    private User techSh1;
    private SeminarBooking block2Booking;
    private SeminarEventInspection inspection;

    @BeforeEach
    void setUp() {
        Instant clockAfterEvent = LocalDate.of(2026, 12, 10)
                .atTime(17, 0)
                .atZone(COLLEGE_ZONE)
                .toInstant();
        inspectionService.setClock(Clock.fixed(clockAfterEvent, COLLEGE_ZONE));

        cseHod = User.builder()
                .userId("csehod")
                .name("Dr. S. N. Thirumala Rao")
                .department("CSE")
                .role("DEPARTMENT_HOD")
                .roles(List.of("DEPARTMENT_HOD", "DEPARTMENT_USER", "SEMINAR_COORDINATOR"))
                .assignedHallIds(List.of("SH-1"))
                .email("csehod@nrtec.in")
                .active(true)
                .build();

        otherCseUser = User.builder()
                .userId("cse_faculty_2")
                .name("CSE Faculty Member")
                .department("CSE")
                .role("DEPARTMENT_USER")
                .roles(List.of("DEPARTMENT_USER"))
                .email("cse2@nrtec.in")
                .active(true)
                .build();

        eceUser = User.builder()
                .userId("ece_user")
                .name("ECE Faculty")
                .department("ECE")
                .role("DEPARTMENT_USER")
                .roles(List.of("DEPARTMENT_USER"))
                .email("ece@nrtec.in")
                .active(true)
                .build();

        techSh1 = User.builder()
                .userId("knag1999")
                .name("K.NAGESWARA RAO")
                .department("CSE")
                .role("SEMINAR_TECHNICIAN")
                .roles(List.of("SEMINAR_TECHNICIAN"))
                .assignedHallIds(List.of("SH-1"))
                .email("knag1999@nrtec.in")
                .active(true)
                .build();

        block2Booking = SeminarBooking.builder()
                .id("B-SH1-100")
                .bookingId("CSE-SEM-0100")
                .hallId("SH-1")
                .hallName("Block 2 Seminar hall")
                .department("CSE")
                .requesterUserId("csehod")
                .requestedBy("Dr. S. N. Thirumala Rao")
                .date("2026-12-10")
                .slot("FORENOON")
                .status("APPROVED")
                .build();

        inspection = SeminarEventInspection.builder()
                .id("INSP-SH1-100")
                .bookingId("CSE-SEM-0100")
                .occurrenceDate("2026-12-10")
                .occurrenceIndex(1)
                .hallId("SH-1")
                .hallName("Block 2 Seminar hall")
                .hallLocation("2104-Ground Floor")
                .eventTitle("CSE AI Workshop")
                .slot("FORENOON")
                .department("CSE")
                .requesterUserId("csehod")
                .requestedBy("Dr. S. N. Thirumala Rao")
                .coordinatorUserId("csehod")
                .technicianUserId("knag1999")
                .technicianName("K.NAGESWARA RAO")
                .overallStatus("PRE_EVENT_PENDING")
                .preEventStatus("PENDING")
                .postEventStatus("PENDING")
                .build();

        when(inspectionRepository.save(any(SeminarEventInspection.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.findByUserId("csehod")).thenReturn(Optional.of(cseHod));
        when(userRepository.findByUserId("knag1999")).thenReturn(Optional.of(techSh1));
        when(bookingRepository.findByBookingId("CSE-SEM-0100")).thenReturn(Optional.of(block2Booking));
        when(pdfGenerationService.generateInspectionReportPdf(any(SeminarEventInspection.class), eq("PRE_EVENT")))
                .thenReturn("PRE-PDF".getBytes());
        when(pdfGenerationService.generateInspectionReportPdf(any(SeminarEventInspection.class)))
                .thenReturn("FULL-PDF".getBytes());
        when(pdfGenerationService.generateInspectionReportPdf(any(SeminarEventInspection.class), eq("POST_EVENT")))
                .thenReturn("POST-PDF".getBytes());
        when(emailService.sendEmailWithAttachment(anyString(), anyList(), anyString(), anyString(), anyString(), anyString(), any(), anyString()))
                .thenReturn(true);
    }

    @Test
    @DisplayName("Pre-event completion generates PRE_EVENT PDF, notifies requester in-app & via email, and prevents duplicates")
    void testPreEventCompletionNotifiesRequesterAndAllowsPreEventPdfDownload() {
        when(inspectionRepository.findById("INSP-SH1-100")).thenReturn(Optional.of(inspection));

        SeminarInspectionSubmitDTO preDto = new SeminarInspectionSubmitDTO();
        preDto.setItems(List.of(
                new SeminarEventInspection.InspectionItem("PROJECTOR_WORKING", "Projector working", "Audio and Visual Equipment", "WORKING", null, null)
        ));
        preDto.setOverallNotes("Projector and PA system verified.");

        SeminarEventInspection saved = inspectionService.submitPreEventInspection("INSP-SH1-100", preDto, techSh1);
        assertEquals("COMPLETED", saved.getPreEventStatus());
        assertEquals("POST_EVENT_PENDING", saved.getOverallStatus());
        assertTrue(saved.getReportMetadata().isPreEventReportDistributed());

        // Verify PRE_EVENT notification and email sent to original requester
        verify(notificationService, times(1)).sendNotification(
                eq("DEPARTMENT_USER"), eq("CSE"), eq("csehod"),
                contains("PRE-EVENT"), contains("CSE-SEM-0100"),
                eq("Seminar Hall"), eq("SUCCESS"), eq("CSE-SEM-0100")
        );
        verify(emailService, times(1)).sendEmailWithAttachment(
                eq("csehod@nrtec.in"), anyList(), contains("PRE-EVENT"),
                anyString(), anyString(), contains("PreEvent"), any(), eq("CSE-SEM-0100")
        );

        // Requester can download PRE_EVENT PDF, but POST_EVENT PDF is still blocked
        byte[] prePdf = inspectionService.generateInspectionReportPdf("INSP-SH1-100", cseHod, "PRE_EVENT");
        assertArrayEquals("PRE-PDF".getBytes(), prePdf);
        assertThrows(BadRequestException.class, () ->
                inspectionService.generateInspectionReportPdf("INSP-SH1-100", cseHod, "POST_EVENT"));

        // Duplicate pre-event distribution call does NOT re-send
        inspectionService.distributePreEventInspectionReport(saved);
        verify(emailService, times(1)).sendEmailWithAttachment(
                eq("csehod@nrtec.in"), anyList(), contains("PRE-EVENT"),
                anyString(), anyString(), anyString(), any(), eq("CSE-SEM-0100")
        );
    }

    @Test
    @DisplayName("Post-event completion generates POST_EVENT PDF and notifies requester")
    void testPostEventCompletionNotifiesRequesterAndAllowsPostEventPdfDownload() {
        inspection.setPreEventStatus("COMPLETED");
        inspection.setOverallStatus("POST_EVENT_PENDING");
        when(inspectionRepository.findById("INSP-SH1-100")).thenReturn(Optional.of(inspection));

        SeminarInspectionSubmitDTO postDto = new SeminarInspectionSubmitDTO();
        postDto.setItems(List.of(
                new SeminarEventInspection.InspectionItem("KEYS_RETURNED", "Keys returned", "Security and Closure", "WORKING", null, null)
        ));
        postDto.setEventConducted(true);
        postDto.setDamageIdentified(false);

        SeminarEventInspection saved = inspectionService.submitPostEventInspection("INSP-SH1-100", postDto, techSh1);
        assertEquals("COMPLETED", saved.getPostEventStatus());
        assertEquals("COMPLETED", saved.getOverallStatus());
        assertTrue(saved.getReportMetadata().isReportDistributed());

        byte[] postPdf = inspectionService.generateInspectionReportPdf("INSP-SH1-100", cseHod, "POST_EVENT");
        assertArrayEquals("POST-PDF".getBytes(), postPdf);
    }

    @Test
    @DisplayName("Same-department non-requester and unrelated department users are denied access to report & PDF")
    void testUnrelatedDepartmentAndSameDepartmentNonRequesterDenied() {
        inspection.setPreEventStatus("COMPLETED");
        when(inspectionRepository.findById("INSP-SH1-100")).thenReturn(Optional.of(inspection));
        when(inspectionRepository.findByBookingId("CSE-SEM-0100")).thenReturn(List.of(inspection));

        assertThrows(AccessDeniedException.class, () -> inspectionService.getInspectionById("INSP-SH1-100", otherCseUser));
        assertThrows(AccessDeniedException.class, () -> inspectionService.generateInspectionReportPdf("INSP-SH1-100", otherCseUser, "PRE_EVENT"));
        assertThrows(AccessDeniedException.class, () -> inspectionService.getInspectionById("INSP-SH1-100", eceUser));
        assertThrows(AccessDeniedException.class, () -> inspectionService.generateInspectionReportPdf("INSP-SH1-100", eceUser, "PRE_EVENT"));
        assertTrue(inspectionService.getInspectionsByBooking("CSE-SEM-0100", otherCseUser).isEmpty());
    }

    @Test
    @DisplayName("Cancelled bookings cannot be downloaded as completed reports")
    void testCancelledBookingBlocksPdfDownload() {
        inspection.setPreEventStatus("COMPLETED");
        inspection.setOverallStatus("CANCELLED");
        when(inspectionRepository.findById("INSP-SH1-100")).thenReturn(Optional.of(inspection));

        assertThrows(BadRequestException.class, () ->
                inspectionService.generateInspectionReportPdf("INSP-SH1-100", cseHod, "PRE_EVENT"));
    }

    @Test
    @DisplayName("Recurring booking occurrences are returned independently for original requester")
    void testRecurringBookingOccurrencesReturnedIndependently() {
        SeminarEventInspection occ1 = SeminarEventInspection.builder()
                .id("INSP-OCC-1").bookingId("CSE-REC-1").occurrenceDate("2026-12-10").occurrenceIndex(1)
                .hallId("SH-2").requesterUserId("csehod").preEventStatus("COMPLETED").postEventStatus("PENDING").build();
        SeminarEventInspection occ2 = SeminarEventInspection.builder()
                .id("INSP-OCC-2").bookingId("CSE-REC-1").occurrenceDate("2026-12-11").occurrenceIndex(2)
                .hallId("SH-2").requesterUserId("csehod").preEventStatus("PENDING").postEventStatus("PENDING").build();

        when(inspectionRepository.findByBookingId("CSE-REC-1")).thenReturn(List.of(occ2, occ1));

        List<SeminarEventInspection> list = inspectionService.getInspectionsByBooking("CSE-REC-1", cseHod);
        assertEquals(2, list.size());
        assertEquals("2026-12-10", list.get(0).getOccurrenceDate());
        assertEquals("2026-12-11", list.get(1).getOccurrenceDate());
    }
}
