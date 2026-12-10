package com.nec.collegeservices.service;

import com.nec.collegeservices.exception.BadRequestException;
import com.nec.collegeservices.exception.ConflictException;
import com.nec.collegeservices.model.SeminarBooking;
import com.nec.collegeservices.model.User;
import com.nec.collegeservices.repository.SeminarBookingRepository;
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

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class SeminarMultiRoleHodApprovalTest {

    @Mock private SeminarBookingRepository seminarBookingRepository;
    @Mock private SeminarHallRepository seminarHallRepository;
    @Mock private NotificationService notificationService;
    @Mock private RequesterResolver requesterResolver;
    @Mock private AuthService authService;
    @Mock private RequestIdService requestIdService;
    @Mock private UserRepository userRepository;

    @InjectMocks
    private SeminarService seminarService;

    private User cseHodCoord;
    private User eceHodCoord;
    private User pharmHodCoord;
    private User coordFive;
    private User vicePrincipalCoord;
    private User mechHodOnly;

    @BeforeEach
    void setUp() {
        cseHodCoord = User.builder()
                .userId("csehod")
                .name("Dr. S. N. Thirumala Rao")
                .department("CSE")
                .role("DEPARTMENT_HOD")
                .roles(List.of("DEPARTMENT_HOD", "DEPARTMENT_USER", "SEMINAR_COORDINATOR"))
                .assignedHallIds(List.of("SH-1"))
                .active(true)
                .build();

        eceHodCoord = User.builder()
                .userId("ecehod")
                .name("Dr. V. Venkata Rao")
                .department("ECE")
                .role("DEPARTMENT_HOD")
                .roles(List.of("DEPARTMENT_HOD", "DEPARTMENT_USER", "SEMINAR_COORDINATOR"))
                .assignedHallIds(List.of("SH-2"))
                .active(true)
                .build();

        pharmHodCoord = User.builder()
                .userId("PHARM001")
                .name("Dr. J N Suresh Kumar")
                .department("PHARM")
                .role("DEPARTMENT_HOD")
                .roles(List.of("DEPARTMENT_HOD", "SEMINAR_COORDINATOR", "DEPARTMENT_USER"))
                .assignedHallIds(List.of("SH-5"))
                .active(true)
                .build();

        coordFive = User.builder()
                .userId("seminarcoordinator5")
                .name("Dr. Ananda Oliveti")
                .department("PLACEMENT OFFICER")
                .role("SEMINAR_COORDINATOR")
                .roles(List.of("SEMINAR_COORDINATOR"))
                .assignedHallIds(List.of("SH-3", "TH-1"))
                .active(true)
                .build();

        vicePrincipalCoord = User.builder()
                .userId("viceprincipal")
                .name("Dr. D. Suneel")
                .department("ADMIN")
                .role("SEMINAR_COORDINATOR")
                .roles(List.of("SEMINAR_COORDINATOR"))
                .assignedHallIds(List.of("SH-4"))
                .active(true)
                .build();

        mechHodOnly = User.builder()
                .userId("mechhod")
                .name("Mech HOD")
                .department("ME")
                .role("DEPARTMENT_HOD")
                .roles(List.of("DEPARTMENT_HOD", "DEPARTMENT_USER"))
                .assignedHallIds(Collections.emptyList())
                .active(true)
                .build();

        when(seminarBookingRepository.save(any(SeminarBooking.class))).thenAnswer(inv -> inv.getArgument(0));
        when(seminarBookingRepository.findActiveBookingsForHallAndDate(anyString(), anyString()))
                .thenReturn(Collections.emptyList());
    }

    private SeminarBooking pendingBooking(String id, String hallId, String requesterUserId, String requestedBy, String dept) {
        return SeminarBooking.builder()
                .id(id)
                .bookingId(dept + "-" + id)
                .hallId(hallId)
                .requesterUserId(requesterUserId)
                .requestedBy(requestedBy)
                .department(dept)
                .date("2026-12-20")
                .slot("FORENOON")
                .status("PENDING")
                .build();
    }

    @Test
    @DisplayName("SH-1: CSE HOD + Coordinator can approve own & department booking on assigned hall")
    void testCseHodCanApproveOwnBookingOnSh1() {
        SeminarBooking b = pendingBooking("B-SH1", "SH-1", "csehod", "Dr. S. N. Thirumala Rao", "CSE");
        when(seminarBookingRepository.findById("B-SH1")).thenReturn(Optional.of(b));

        SeminarBooking result = seminarService.approveBooking("B-SH1", cseHodCoord);
        assertEquals("APPROVED", result.getStatus());
        assertEquals("Dr. S. N. Thirumala Rao", result.getApprovedBy());
        assertFalse(result.getStatusHistory().isEmpty());
        assertEquals("Dr. S. N. Thirumala Rao", result.getStatusHistory().get(result.getStatusHistory().size() - 1).getActor());
    }

    @Test
    @DisplayName("SH-1: CSE HOD + Coordinator can reject own booking on assigned hall")
    void testCseHodCanRejectOwnBookingOnSh1() {
        SeminarBooking b = pendingBooking("B-SH1-REJ", "SH-1", "csehod", "Dr. S. N. Thirumala Rao", "CSE");
        when(seminarBookingRepository.findById("B-SH1-REJ")).thenReturn(Optional.of(b));

        SeminarBooking result = seminarService.rejectBooking("B-SH1-REJ", "Schedule changed", cseHodCoord);
        assertEquals("REJECTED", result.getStatus());
        assertEquals("Schedule changed", result.getRejectionReason());
    }

    @Test
    @DisplayName("SH-2 & SH-5: ECE HOD and PHARM HOD can self-approve on their assigned halls")
    void testEceAndPharmHodsCanSelfApproveOnAssignedHalls() {
        SeminarBooking b2 = pendingBooking("B-SH2", "SH-2", "ecehod", "Dr. V. Venkata Rao", "ECE");
        SeminarBooking b5 = pendingBooking("B-SH5", "SH-5", "PHARM001", "Dr. J N Suresh Kumar", "PHARM");
        when(seminarBookingRepository.findById("B-SH2")).thenReturn(Optional.of(b2));
        when(seminarBookingRepository.findById("B-SH5")).thenReturn(Optional.of(b5));

        assertEquals("APPROVED", seminarService.approveBooking("B-SH2", eceHodCoord).getStatus());
        assertEquals("APPROVED", seminarService.approveBooking("B-SH5", pharmHodCoord).getStatus());
    }

    @Test
    @DisplayName("SH-3, SH-4, TH-1: Coordinator-only accounts can approve own & other department bookings on assigned halls")
    void testCoordinatorOnlyAccountsAcrossAssignedHalls() {
        SeminarBooking b3 = pendingBooking("B-SH3", "SH-3", "csehod", "Dr. S. N. Thirumala Rao", "CSE");
        SeminarBooking bTh1 = pendingBooking("B-TH1", "TH-1", "seminarcoordinator5", "Dr. Ananda Oliveti", "PLACEMENT OFFICER");
        SeminarBooking b4 = pendingBooking("B-SH4", "SH-4", "ao", "Mr. I. Sridhar", "ADMIN");
        when(seminarBookingRepository.findById("B-SH3")).thenReturn(Optional.of(b3));
        when(seminarBookingRepository.findById("B-TH1")).thenReturn(Optional.of(bTh1));
        when(seminarBookingRepository.findById("B-SH4")).thenReturn(Optional.of(b4));

        assertEquals("APPROVED", seminarService.approveBooking("B-SH3", coordFive).getStatus());
        assertEquals("APPROVED", seminarService.approveBooking("B-TH1", coordFive).getStatus());
        assertEquals("APPROVED", seminarService.approveBooking("B-SH4", vicePrincipalCoord).getStatus());
    }

    @Test
    @DisplayName("HOD without SEMINAR_COORDINATOR role cannot approve any hall")
    void testHodWithoutCoordinatorRoleDenied() {
        SeminarBooking b1 = pendingBooking("B-MECH", "SH-1", "mechhod", "Mech HOD", "ME");
        when(seminarBookingRepository.findById("B-MECH")).thenReturn(Optional.of(b1));

        assertThrows(AccessDeniedException.class, () -> seminarService.approveBooking("B-MECH", mechHodOnly));
        assertThrows(AccessDeniedException.class, () -> seminarService.rejectBooking("B-MECH", "No", mechHodOnly));
    }

    @Test
    @DisplayName("Assigned coordinator cannot approve or reject an unassigned hall")
    void testCoordinatorDeniedOnUnassignedHall() {
        SeminarBooking b2 = pendingBooking("B-SH2-DENY", "SH-2", "csehod", "Dr. S. N. Thirumala Rao", "CSE");
        SeminarBooking b4 = pendingBooking("B-SH4-DENY", "SH-4", "seminarcoordinator5", "Dr. Ananda Oliveti", "PLACEMENT OFFICER");
        when(seminarBookingRepository.findById("B-SH2-DENY")).thenReturn(Optional.of(b2));
        when(seminarBookingRepository.findById("B-SH4-DENY")).thenReturn(Optional.of(b4));

        assertThrows(AccessDeniedException.class, () -> seminarService.approveBooking("B-SH2-DENY", cseHodCoord));
        assertThrows(AccessDeniedException.class, () -> seminarService.approveBooking("B-SH4-DENY", coordFive));
        assertThrows(AccessDeniedException.class, () -> seminarService.rejectBooking("B-SH2-DENY", "No", cseHodCoord));
    }

    @Test
    @DisplayName("Multiple coordinators assigned to one hall can all approve")
    void testMultipleCoordinatorsOnSameHallCanApprove() {
        User coCoord = User.builder()
                .userId("cse_co_coord")
                .name("CSE Co-Coordinator")
                .department("CSE")
                .role("SEMINAR_COORDINATOR")
                .roles(List.of("SEMINAR_COORDINATOR"))
                .assignedHallIds(List.of("SH-1"))
                .active(true)
                .build();

        SeminarBooking bA = pendingBooking("B-MULTI-A", "SH-1", "csehod", "Dr. S. N. Thirumala Rao", "CSE");
        SeminarBooking bB = pendingBooking("B-MULTI-B", "SH-1", "cse_co_coord", "CSE Co-Coordinator", "CSE");
        when(seminarBookingRepository.findById("B-MULTI-A")).thenReturn(Optional.of(bA));
        when(seminarBookingRepository.findById("B-MULTI-B")).thenReturn(Optional.of(bB));

        assertEquals("APPROVED", seminarService.approveBooking("B-MULTI-A", cseHodCoord).getStatus());
        assertEquals("APPROVED", seminarService.approveBooking("B-MULTI-B", coCoord).getStatus());
    }

    @Test
    @DisplayName("Already approved, rejected, or conflicting bookings cannot be approved")
    void testDuplicateRejectedAndConflictingBookingsBlocked() {
        SeminarBooking alreadyApproved = pendingBooking("B-APP", "SH-1", "csehod", "Dr. S. N. Thirumala Rao", "CSE");
        alreadyApproved.setStatus("APPROVED");
        when(seminarBookingRepository.findById("B-APP")).thenReturn(Optional.of(alreadyApproved));
        assertThrows(BadRequestException.class, () -> seminarService.approveBooking("B-APP", cseHodCoord));

        SeminarBooking alreadyRejected = pendingBooking("B-REJ", "SH-1", "csehod", "Dr. S. N. Thirumala Rao", "CSE");
        alreadyRejected.setStatus("REJECTED");
        when(seminarBookingRepository.findById("B-REJ")).thenReturn(Optional.of(alreadyRejected));
        assertThrows(BadRequestException.class, () -> seminarService.approveBooking("B-REJ", cseHodCoord));

        SeminarBooking conflictingTarget = pendingBooking("B-CONF", "SH-1", "csehod", "Dr. S. N. Thirumala Rao", "CSE");
        SeminarBooking existingApproved = pendingBooking("B-EXIST", "SH-1", "ao", "Mr. I. Sridhar", "ADMIN");
        existingApproved.setStatus("APPROVED");
        when(seminarBookingRepository.findById("B-CONF")).thenReturn(Optional.of(conflictingTarget));
        when(seminarBookingRepository.findActiveBookingsForHallAndDate("SH-1", "2026-12-20"))
                .thenReturn(List.of(existingApproved));
        assertThrows(ConflictException.class, () -> seminarService.approveBooking("B-CONF", cseHodCoord));
    }
}
