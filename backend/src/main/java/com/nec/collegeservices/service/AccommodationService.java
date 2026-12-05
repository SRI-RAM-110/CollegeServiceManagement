package com.nec.collegeservices.service;

import com.nec.collegeservices.dto.AccommodationBulkAvailabilityRequestDTO;
import com.nec.collegeservices.dto.AccommodationCancelRequestDTO;
import com.nec.collegeservices.dto.AccommodationRequestDTO;
import com.nec.collegeservices.dto.AccommodationRescheduleRequestDTO;
import com.nec.collegeservices.exception.BadRequestException;
import com.nec.collegeservices.exception.ConflictException;
import com.nec.collegeservices.exception.ResourceNotFoundException;
import com.nec.collegeservices.model.AccommodationRequest;
import com.nec.collegeservices.model.AccommodationRoom;
import com.nec.collegeservices.model.User;
import com.nec.collegeservices.repository.AccommodationRequestRepository;
import com.nec.collegeservices.repository.AccommodationRoomRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class AccommodationService {

    private static final Logger logger = LoggerFactory.getLogger(AccommodationService.class);
    private static final AtomicLong ID_COUNTER = new AtomicLong(System.currentTimeMillis() % 100000);

    @Autowired
    private AccommodationRoomRepository roomRepository;

    @Autowired
    private AccommodationRequestRepository requestRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private RequesterResolver requesterResolver;

    @Autowired
    private AuthService authService;

    @Autowired
    private RequestIdService requestIdService;

    public void requireAOAdmin(User user, String operation) {
        if (user == null || (!user.hasRole("AO_ADMIN") && !"AO_ADMIN".equalsIgnoreCase(user.getRole()))) {
            throw new AccessDeniedException("Unauthorized: Only AO_ADMIN can perform resource management operations (" + operation + ").");
        }
    }

    public List<AccommodationRoom> getAllRooms() {
        List<AccommodationRoom> rooms = roomRepository.findAll();
        for (AccommodationRoom r : rooms) {
            if (r.getStatus() == null || r.getStatus().isBlank()) {
                r.setStatus(r.isAvailable() ? "Available" : "Maintenance");
            }
        }
        return rooms;
    }

    public List<AccommodationRoom> getActiveRooms(String hostel) {
        List<AccommodationRoom> rooms = (hostel != null && !hostel.isBlank() && !"ALL".equalsIgnoreCase(hostel))
                ? getRoomsByHostel(hostel)
                : getAllRooms();
        return rooms.stream().filter(AccommodationRoom::isResourceActive).toList();
    }

    public List<AccommodationRoom> getAllRoomsForAdmin(User user, String hostel) {
        requireAOAdmin(user, "retrieve all rooms");
        if (hostel != null && !hostel.isBlank() && !"ALL".equalsIgnoreCase(hostel)) {
            return getRoomsByHostel(hostel);
        }
        return roomRepository.findAll();
    }

    public List<AccommodationRoom> getRoomsByHostel(String hostel) {
        if (hostel == null || hostel.isBlank() || hostel.equalsIgnoreCase("ALL")) {
            return getAllRooms();
        }
        String clean = hostel.trim();
        String normalized = clean;
        String lower = clean.toLowerCase();
        if (lower.contains("girl")) {
            normalized = "Girls Hostel";
        } else if (lower.contains("boy")) {
            normalized = "Boys Hostel";
        }
        List<AccommodationRoom> rooms = roomRepository.findByHostel(normalized);
        if (rooms.isEmpty()) {
            rooms = getAllRooms().stream()
                    .filter(r -> r.getHostel() != null && r.getHostel().toLowerCase().contains(lower.contains("girl") ? "girl" : "boy"))
                    .toList();
        }
        return rooms;
    }

    public Optional<AccommodationRoom> getRoomById(String roomId) {
        if (roomId == null) return Optional.empty();
        return roomRepository.findByRoomId(roomId).or(() -> roomRepository.findByRoomIdIgnoreCase(roomId));
    }

    public AccommodationRoom createRoom(AccommodationRoom room, User user) {
        requireAOAdmin(user, "create accommodation room");
        if (room.getRoomId() == null || room.getRoomId().isBlank()) {
            throw new BadRequestException("Room ID is required (e.g. GH-AC-02).");
        }
        if (room.getHostel() == null || room.getHostel().isBlank()) {
            throw new BadRequestException("Hostel category is required (e.g. Girls Hostel, Boys Hostel, Guest House).");
        }
        String roomId = room.getRoomId().trim().toUpperCase();
        if (roomRepository.existsByRoomIdIgnoreCase(roomId)) {
            throw new ConflictException("Accommodation room with ID '" + roomId + "' already exists.");
        }
        room.setRoomId(roomId);
        if (room.getStatus() == null || room.getStatus().isBlank()) {
            room.setStatus("Available");
        }
        room.setAvailable("Available".equalsIgnoreCase(room.getStatus()));
        if (room.getActive() == null) {
            room.setActive(true);
        }
        String now = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        room.setCreatedAt(now);
        room.setCreatedBy(user != null ? user.getUserId() : "ADMIN");
        room.setUpdatedAt(now);
        room.setUpdatedBy(user != null ? user.getUserId() : "ADMIN");
        return roomRepository.save(room);
    }

    public AccommodationRoom updateRoom(String roomId, AccommodationRoom updated, User user) {
        requireAOAdmin(user, "update accommodation room");
        AccommodationRoom room = roomRepository.findByRoomIdIgnoreCase(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + roomId));

        if (updated.getHostel() != null) room.setHostel(updated.getHostel().trim());
        if (updated.getRoomType() != null) room.setRoomType(updated.getRoomType().trim());
        if (updated.getCapacity() != null) room.setCapacity(updated.getCapacity());
        if (updated.getAmenities() != null) room.setAmenities(updated.getAmenities());
        if (updated.getLocation() != null) room.setLocation(updated.getLocation().trim());
        if (updated.getImage() != null) room.setImage(updated.getImage());
        if (updated.getStatus() != null) {
            room.setStatus(updated.getStatus());
            room.setAvailable("Available".equalsIgnoreCase(updated.getStatus()));
        }
        if (updated.getActive() != null) room.setActive(updated.getActive());

        String now = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        room.setUpdatedAt(now);
        room.setUpdatedBy(user != null ? user.getUserId() : "ADMIN");
        return roomRepository.save(room);
    }

    public AccommodationRoom toggleRoomActive(String roomId, User user) {
        requireAOAdmin(user, "toggle accommodation room active state");
        AccommodationRoom room = roomRepository.findByRoomIdIgnoreCase(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + roomId));
        boolean current = room.getActive() == null || room.getActive();
        room.setActive(!current);
        String now = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        room.setUpdatedAt(now);
        room.setUpdatedBy(user != null ? user.getUserId() : "ADMIN");
        return roomRepository.save(room);
    }

    public AccommodationRoom updateRoomStatus(String roomId, String status, User user) {
        requireAOAdmin(user, "update accommodation room status");
        AccommodationRoom room = roomRepository.findByRoomIdIgnoreCase(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + roomId));

        String normalizedStatus = "Available";
        if (status != null && (status.equalsIgnoreCase("Maintenance") || status.equalsIgnoreCase("Under Maintenance"))) {
            normalizedStatus = "Maintenance";
        } else if (status != null && status.equalsIgnoreCase("Unavailable")) {
            normalizedStatus = "Unavailable";
        }

        room.setStatus(normalizedStatus);
        room.setAvailable(normalizedStatus.equalsIgnoreCase("Available"));
        String now = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        room.setUpdatedAt(now);
        room.setUpdatedBy(user != null ? user.getUserId() : "ADMIN");
        return roomRepository.save(room);
    }

    public void deleteRoom(String roomId, User user) {
        requireAOAdmin(user, "delete accommodation room");
        AccommodationRoom room = roomRepository.findByRoomIdIgnoreCase(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + roomId));

        boolean hasBookings = requestRepository.existsByRoomId(room.getRoomId())
                || !requestRepository.findByRoomId(room.getRoomId()).isEmpty();
        if (hasBookings) {
            throw new BadRequestException("Cannot delete accommodation room '" + room.getRoomId() + "' because historical request records reference it. Deactivate the room instead to preserve audit records.");
        }
        roomRepository.delete(room);
    }

    /**
     * Check if two date ranges overlap.
     * Date intervals: [existingIn, existingOut) and [requestedIn, requestedOut).
     * Overlap condition: existingIn < requestedOut && existingOut > requestedIn.
     */
    public boolean isDatesConflicting(String existingIn, String existingOut, String requestedIn, String requestedOut) {
        if (existingIn == null || existingOut == null || requestedIn == null || requestedOut == null) return false;
        return existingIn.compareTo(requestedOut) < 0 && existingOut.compareTo(requestedIn) > 0;
    }

    public boolean isBlockingStatus(String status) {
        if (status == null) return false;
        String s = status.toUpperCase().trim();
        return s.equals("PENDING") ||
               s.equals("PENDING_AO_APPROVAL") ||
               s.equals("AO_APPROVED") ||
               s.equals("FORWARDED_TO_BOYS_ADMIN") ||
               s.equals("FORWARDED_TO_GIRLS_ADMIN") ||
               s.equals("APPROVED") ||
               s.equals("BOOKED") ||
               s.equals("CANCELLATION_REQUESTED") ||
               s.equals("RESCHEDULE_REQUESTED");
    }

    public boolean isSuperAdmin(User user) {
        if (user == null) return false;
        return user.hasRole("CREATOR") || user.hasRole("AO_ADMIN") || user.hasRole("ADMIN") ||
                "AO_ADMIN".equalsIgnoreCase(user.getRole()) || "ADMIN".equalsIgnoreCase(user.getRole());
    }

    public boolean isAccommodationAdmin(User user) {
        if (user == null) return false;
        return user.hasRole("ACCOMMODATION_ADMIN") ||
               user.hasRole("BOYS_HOSTEL_ADMIN") ||
               user.hasRole("GIRLS_HOSTEL_ADMIN") ||
               user.hasServicePermission("ACCOMMODATION_ADMIN") ||
               isSuperAdmin(user);
    }

    public boolean isGuestHouse(String hostel) {
        return hostel != null && hostel.trim().toLowerCase().contains("guest");
    }

    public boolean isBoysHostel(String hostel) {
        return hostel != null && hostel.trim().toLowerCase().contains("boy");
    }

    /**
     * Live room availability check for a given date range.
     */
    public Map<String, Object> getRoomAvailability(String roomId, String checkInDate, String checkOutDate) {
        AccommodationRoom room = roomRepository.findByRoomId(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + roomId));

        boolean available = true;
        String unavailableReason = null;

        if (room.getStatus() != null && !room.getStatus().equalsIgnoreCase("Available")) {
            available = false;
            unavailableReason = "Room is currently under " + room.getStatus();
        } else if (checkInDate != null && checkOutDate != null && !checkInDate.isBlank() && !checkOutDate.isBlank()) {
            List<AccommodationRequest> activeBookings = requestRepository.findActiveBookingsForRoom(roomId);
            for (AccommodationRequest existing : activeBookings) {
                if (isBlockingStatus(existing.getStatus()) && isDatesConflicting(existing.getCheckInDate(), existing.getCheckOutDate(), checkInDate, checkOutDate)) {
                    available = false;
                    unavailableReason = "Conflicting booking " + existing.getRequestId() + " (" + existing.getStatus() + ") from " + existing.getCheckInDate() + " to " + existing.getCheckOutDate();
                    break;
                }
            }
        }

        Map<String, Object> res = new HashMap<>();
        res.put("roomId", room.getRoomId());
        res.put("hostel", room.getHostel());
        res.put("roomType", room.getRoomType());
        res.put("capacity", room.getCapacity());
        res.put("status", room.getStatus());
        res.put("isAvailable", available);
        res.put("unavailableReason", unavailableReason);
        return res;
    }

    /**
     * Check availability across multiple dates for recurring or multi-day room booking.
     */
    public Map<String, Object> checkBulkAvailability(AccommodationBulkAvailabilityRequestDTO dto) {
        String roomId = dto.getRoomId();
        List<String> dates = dto.getDates() != null ? dto.getDates() : Collections.emptyList();
        String bookingType = dto.getBookingType() != null && !dto.getBookingType().isBlank()
                ? dto.getBookingType().toUpperCase()
                : (dates.size() > 1 ? "MULTI_DAY" : "ONE_TIME");

        AccommodationRoom room = roomRepository.findByRoomId(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + roomId));

        boolean isMaintenance = room.getStatus() != null && !room.getStatus().equalsIgnoreCase("Available");
        String maintenanceReason = isMaintenance
                ? "Room " + room.getRoomId() + " (" + room.getHostel() + ") is currently under " + room.getStatus() + "."
                : null;

        List<Map<String, Object>> conflicts = new ArrayList<>();
        List<Map<String, Object>> occurrences = new ArrayList<>();
        int availableCount = 0;

        List<AccommodationRequest> activeBookings = requestRepository.findActiveBookingsForRoom(roomId);

        for (String dateStr : dates) {
            String dayOfWeek = "";
            try {
                LocalDate ld = LocalDate.parse(dateStr);
                dayOfWeek = ld.getDayOfWeek().getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH);
            } catch (Exception ignored) {}

            Map<String, Object> occ = new HashMap<>();
            occ.put("date", dateStr);
            occ.put("day", dayOfWeek);
            occ.put("roomId", roomId);
            occ.put("roomType", room.getRoomType());
            occ.put("hostel", room.getHostel());
            occ.put("bookingType", bookingType);

            if (isMaintenance) {
                occ.put("status", "UNAVAILABLE");
                occ.put("conflictReason", maintenanceReason);
                occ.put("isMaintenance", true);

                Map<String, Object> c = new HashMap<>();
                c.put("date", dateStr);
                c.put("day", dayOfWeek);
                c.put("roomId", roomId);
                c.put("status", "MAINTENANCE");
                c.put("conflictReason", maintenanceReason);
                conflicts.add(c);
                occurrences.add(occ);
                continue;
            }

            LocalDate inDate = LocalDate.parse(dateStr);
            LocalDate outDate = inDate.plusDays(1);
            AccommodationRequest conflictingBooking = null;

            for (AccommodationRequest existing : activeBookings) {
                if (isBlockingStatus(existing.getStatus()) &&
                        isDatesConflicting(existing.getCheckInDate(), existing.getCheckOutDate(), inDate.toString(), outDate.toString())) {
                    conflictingBooking = existing;
                    break;
                }
            }

            if (conflictingBooking != null) {
                String reason = "Room " + roomId + " is already booked (" + conflictingBooking.getRequestId() + " [" + conflictingBooking.getStatus() + "]).";
                occ.put("status", "CONFLICT");
                occ.put("conflictReason", reason);

                Map<String, Object> c = new HashMap<>();
                c.put("date", dateStr);
                c.put("day", dayOfWeek);
                c.put("roomId", roomId);
                c.put("status", "CONFLICT");
                c.put("conflictReason", reason);
                conflicts.add(c);
            } else {
                occ.put("status", "AVAILABLE");
                availableCount++;
            }
            occurrences.add(occ);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("roomId", roomId);
        result.put("totalDates", dates.size());
        result.put("availableCount", availableCount);
        result.put("conflictCount", conflicts.size());
        result.put("occurrences", occurrences);
        result.put("conflicts", conflicts);
        return result;
    }

    /**
     * Submit Accommodation Request (supports single stay and multiple dates).
     */
    public String generateParentRequestId(User user, String dept) {
        return requestIdService.generateParentRequestId("ACC", user, dept);
    }

    public String generateParentRequestId() {
        return generateParentRequestId(null, null);
    }

    /**
     * Submit Accommodation Request (supports single stay and multiple dates).
     */
    public AccommodationRequest createRequest(AccommodationRequestDTO dto, User user) {
        if (user == null) {
            throw new AccessDeniedException("Authentication required.");
        }
        if (("BOTH".equalsIgnoreCase(dto.getSelectionMode()) || "Both".equalsIgnoreCase(dto.getHostel())) &&
                dto.getBoysRequest() != null && dto.getGirlsRequest() != null) {
            Map<String, Object> dual = createDualRequest(
                    com.nec.collegeservices.dto.AccommodationDualRequestDTO.builder()
                            .boysRequest(dto.getBoysRequest())
                            .girlsRequest(dto.getGirlsRequest())
                            .selectionMode("BOTH")
                            .build(),
                    user
            );
            return (AccommodationRequest) dual.get("boysRequest");
        }
        return doCreateSingleRequest(dto, user, null);
    }

    public Map<String, Object> createDualRequest(com.nec.collegeservices.dto.AccommodationDualRequestDTO dualDto, User user) {
        if (user == null) {
            throw new AccessDeniedException("Authentication required.");
        }
        if (dualDto.getBoysRequest() == null || dualDto.getGirlsRequest() == null) {
            throw new BadRequestException("Both Boys Hostel and Girls Hostel requests are required for dual accommodation request.");
        }
        dualDto.getBoysRequest().setHostel("Boys Hostel");
        dualDto.getGirlsRequest().setHostel("Girls Hostel");

        String parentRequestId = generateParentRequestId(user, user != null ? user.getDepartment() : null);

        AccommodationRequest boysReq = doCreateSingleRequest(dualDto.getBoysRequest(), user, parentRequestId);
        AccommodationRequest girlsReq = doCreateSingleRequest(dualDto.getGirlsRequest(), user, parentRequestId);

        String notifyMsg = user.getDepartment() + " submitted dual accommodation request (Boys & Girls Hostel: " +
                parentRequestId + ") requiring AO approval.";
        notificationService.sendNotification("AO_ADMIN", "ADMIN", "ao", "New Dual Accommodation Request", notifyMsg, "Accommodation", "INFO", parentRequestId);

        // Explicit confirmation to original requester
        notificationService.sendNotification(
                "DEPARTMENT_USER",
                user.getDepartment(),
                user.getUserId(),
                "Dual Accommodation Request Submitted",
                "Your dual accommodation request (Boys & Girls Hostel: " + parentRequestId + ") has been submitted and is pending AO approval.",
                "Accommodation",
                "INFO",
                parentRequestId
        );

        Map<String, Object> res = new HashMap<>();
        res.put("parentRequestId", parentRequestId);
        res.put("boysRequest", boysReq);
        res.put("girlsRequest", girlsReq);
        return res;
    }

    public AccommodationRequest doCreateSingleRequest(AccommodationRequestDTO dto, User user, String parentRequestId) {
        LocalDate today = LocalDate.now();
        String bookingType = dto.getBookingType() != null && !dto.getBookingType().isBlank()
                ? dto.getBookingType().toUpperCase().trim()
                : "ONE_TIME";

        // Determine target dates
        List<LocalDate> targetDates = new ArrayList<>();
        if (dto.getDates() != null && !dto.getDates().isEmpty()) {
            for (String dStr : dto.getDates()) {
                try {
                    LocalDate d = LocalDate.parse(dStr.trim());
                    if (d.isBefore(today)) {
                        throw new BadRequestException("Accommodation date cannot be in the past (" + dStr + ").");
                    }
                    if (!targetDates.contains(d)) {
                        targetDates.add(d);
                    }
                } catch (DateTimeParseException e) {
                    throw new BadRequestException("Invalid date format: " + dStr);
                }
            }
            Collections.sort(targetDates);
        } else if ("RECURRING".equals(bookingType)) {
            String startDateStr = dto.getStartDate() != null ? dto.getStartDate() : dto.getCheckInDate();
            String endDateStr = dto.getEndDate() != null ? dto.getEndDate() : dto.getCheckOutDate();
            if (startDateStr == null || endDateStr == null || startDateStr.isBlank() || endDateStr.isBlank()) {
                throw new BadRequestException("Both start date and end date are required for recurring stay.");
            }
            LocalDate start = LocalDate.parse(startDateStr);
            LocalDate end = LocalDate.parse(endDateStr);
            if (end.isBefore(start)) {
                throw new BadRequestException("End date (" + endDateStr + ") cannot be earlier than start date (" + startDateStr + ").");
            }
            if (start.isBefore(today)) {
                throw new BadRequestException("Start date cannot be in the past (" + startDateStr + ").");
            }
            List<String> repeatDays = dto.getRecurrenceDays();
            if (repeatDays == null || repeatDays.isEmpty()) {
                throw new BadRequestException("Select at least one weekday for recurring accommodation.");
            }
            Set<DayOfWeek> targetDays = new HashSet<>();
            for (String day : repeatDays) {
                targetDays.add(DayOfWeek.valueOf(day.toUpperCase().trim()));
            }
            LocalDate curr = start;
            while (!curr.isAfter(end)) {
                if (targetDays.contains(curr.getDayOfWeek())) {
                    targetDates.add(curr);
                }
                curr = curr.plusDays(1);
            }
        } else if ("MULTI_DAY".equals(bookingType) && dto.getStartDate() != null && !dto.getStartDate().isBlank()) {
            String startDateStr = dto.getStartDate();
            String endDateStr = dto.getEndDate() != null ? dto.getEndDate() : startDateStr;
            LocalDate start = LocalDate.parse(startDateStr);
            LocalDate end = LocalDate.parse(endDateStr);
            if (end.isBefore(start)) {
                throw new BadRequestException("End date (" + endDateStr + ") cannot be earlier than start date (" + startDateStr + ").");
            }
            if (start.isBefore(today)) {
                throw new BadRequestException("Start date cannot be in the past (" + startDateStr + ").");
            }
            LocalDate curr = start;
            while (!curr.isAfter(end)) {
                targetDates.add(curr);
                curr = curr.plusDays(1);
            }
        }

        // 1. Single stay Date parsing and validation fallback
        LocalDate checkIn = null;
        LocalDate checkOut = null;
        if (targetDates.isEmpty()) {
            if (dto.getCheckInDate() == null || dto.getCheckInDate().isBlank()) {
                throw new BadRequestException("Check-in date is required.");
            }
            if (dto.getCheckOutDate() == null || dto.getCheckOutDate().isBlank()) {
                throw new BadRequestException("Check-out date is required.");
            }
            try {
                checkIn = LocalDate.parse(dto.getCheckInDate());
                checkOut = LocalDate.parse(dto.getCheckOutDate());
            } catch (DateTimeParseException e) {
                throw new BadRequestException("Invalid date format. Expected YYYY-MM-DD.");
            }
            if (checkIn.isBefore(today)) {
                throw new BadRequestException("Check-in date cannot be in the past (" + dto.getCheckInDate() + ").");
            }
            if (checkIn.equals(checkOut)) {
                throw new BadRequestException("Same-day check-in and check-out is not allowed. Check-out must be after check-in.");
            }
            if (!checkOut.isAfter(checkIn)) {
                throw new BadRequestException("Check-out date (" + dto.getCheckOutDate() + ") must be after check-in date (" + dto.getCheckInDate() + ").");
            }
        }

        // 2. Hostel validation (Boys Hostel, Girls Hostel, and Guest House)
        String rawHostel = dto.getHostel() != null ? dto.getHostel().trim() : "";
        String hostel;
        if (rawHostel.equalsIgnoreCase("Girls Hostel")) {
            hostel = "Girls Hostel";
        } else if (rawHostel.equalsIgnoreCase("Boys Hostel")) {
            hostel = "Boys Hostel";
        } else if (isGuestHouse(rawHostel)) {
            hostel = "Guest House";
        } else {
            throw new BadRequestException("Invalid hostel: " + dto.getHostel() + ". Must be 'Boys Hostel', 'Girls Hostel', or 'Guest House'.");
        }

        // 3. Room identification and resolution
        AccommodationRoom room;
        if (dto.getRoomId() != null && !dto.getRoomId().isBlank()) {
            room = roomRepository.findByRoomId(dto.getRoomId().trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + dto.getRoomId()));
            if (!room.getHostel().equalsIgnoreCase(hostel)) {
                throw new BadRequestException("Room " + dto.getRoomId() + " does not belong to " + hostel + ".");
            }
        } else {
            List<AccommodationRoom> matching = roomRepository.findByHostel(hostel).stream()
                    .filter(r -> r.getRoomType().equalsIgnoreCase(dto.getRoomType()))
                    .toList();
            if (matching.isEmpty()) {
                throw new ResourceNotFoundException("No rooms match hostel '" + hostel + "' and room type '" + dto.getRoomType() + "'.");
            }
            room = matching.get(0);
        }

        // 4. Room Maintenance / Status check
        if (room.getStatus() != null && !room.getStatus().equalsIgnoreCase("Available")) {
            throw new BadRequestException("Room " + room.getRoomId() + " is currently under " + room.getStatus() + " and cannot be booked.");
        }

        // 5. Guest Count Validation (1 to 50 guests)
        if (dto.getGuestsCount() == null || dto.getGuestsCount() < 1) {
            throw new BadRequestException("Number of guests must be at least 1.");
        }
        if (dto.getGuestsCount() > 50) {
            throw new BadRequestException("Number of guests cannot exceed 50.");
        }

        // 6. Purpose check
        if (dto.getPurpose() == null || dto.getPurpose().isBlank()) {
            throw new BadRequestException("Purpose of stay is required.");
        }

        List<AccommodationRequest> activeBookings = requestRepository.findActiveBookingsForRoom(room.getRoomId());
        String requesterName = user.getName() != null ? user.getName() : user.getUserId();

        // 7. MULTIPLE DATES HANDLING (like Seminar Hall)
        if (targetDates.size() > 1) {
            List<String> conflictMessages = new ArrayList<>();
            for (LocalDate d : targetDates) {
                String inStr = d.toString();
                String outStr = d.plusDays(1).toString();
                for (AccommodationRequest existing : activeBookings) {
                    if (isBlockingStatus(existing.getStatus()) && isDatesConflicting(existing.getCheckInDate(), existing.getCheckOutDate(), inStr, outStr)) {
                        conflictMessages.add("Room " + room.getRoomId() + " is unavailable on " + inStr +
                                " (Conflict with: " + existing.getRequestId() + " [" + existing.getStatus() + "])");
                    }
                }
            }
            if (!conflictMessages.isEmpty()) {
                throw new ConflictException(String.join(" | ", conflictMessages));
            }

            int totalOccurrences = targetDates.size();
            String seriesId = generateSeriesId(user, user.getDepartment());
            List<AccommodationRequest> createdList = new ArrayList<>();
            int occurrenceIndex = 1;
            String startDateStr = targetDates.get(0).toString();
            String endDateStr = targetDates.get(targetDates.size() - 1).plusDays(1).toString();
            List<String> dateStrings = targetDates.stream().map(LocalDate::toString).toList();

            for (LocalDate d : targetDates) {
                String inStr = d.toString();
                String outStr = d.plusDays(1).toString();
                String requestId = generateRequestId(user, user.getDepartment());

                AccommodationRequest.StatusHistoryEntry initialHistory = AccommodationRequest.StatusHistoryEntry.builder()
                        .status("PENDING_AO_APPROVAL")
                        .actor(requesterName)
                        .timestamp(LocalDateTime.now())
                        .comment("Accommodation request submitted by " + user.getDepartment() + " Department. Pending AO Admin approval.")
                        .build();

                AccommodationRequest request = AccommodationRequest.builder()
                        .requestId(requestId)
                        .department(user.getDepartment())
                        .facultyOrGuestName(dto.getFacultyOrGuestName() != null && !dto.getFacultyOrGuestName().isBlank() ? dto.getFacultyOrGuestName() : requesterName)
                        .hostel(room.getHostel())
                        .roomType(room.getRoomType())
                        .roomId(room.getRoomId())
                        .roomLocation(room.getLocation())
                        .checkInDate(inStr)
                        .checkOutDate(outStr)
                        .startDate(startDateStr)
                        .endDate(endDateStr)
                        .dates(dateStrings)
                        .guestsCount(dto.getGuestsCount())
                        .purpose(dto.getPurpose())
                        .additionalNotes(dto.getAdditionalNotes())
                        .bookingType(bookingType)
                        .isRecurring("RECURRING".equals(bookingType))
                        .seriesId(seriesId)
                        .parentRequestId(parentRequestId)
                        .recurrencePattern("RECURRING".equals(bookingType) ? dto.getRecurrencePattern() : null)
                        .recurrenceDays("RECURRING".equals(bookingType) ? dto.getRecurrenceDays() : null)
                        .occurrenceIndex(occurrenceIndex)
                        .totalOccurrences(totalOccurrences)
                        .status("PENDING_AO_APPROVAL")
                        .aoApprovalStatus("PENDING")
                        .requestedBy(requesterName)
                        .requesterUserId(user.getUserId())
                        .statusHistory(new ArrayList<>(List.of(initialHistory)))
                        .createdAt(LocalDateTime.now())
                        .updatedAt(LocalDateTime.now())
                        .build();

                createdList.add(requestRepository.save(request));
                occurrenceIndex++;
            }

            AccommodationRequest primary = createdList.get(0);
            if (parentRequestId == null) {
                String notifyMsg = user.getDepartment() + " requested " + totalOccurrences + " stay occurrences for room " +
                        room.getRoomId() + " (" + room.getHostel() + "). Pending AO approval.";
                notificationService.sendNotification("AO_ADMIN", "ADMIN", "ao", "New Accommodation Request", notifyMsg, "Accommodation", "INFO", primary.getRequestId());

                // Explicit confirmation to original requester
                notificationService.sendNotification(
                        "DEPARTMENT_USER",
                        user.getDepartment(),
                        user.getUserId(),
                        "Accommodation Request Submitted",
                        "Your recurring accommodation request for room " + room.getRoomId() + " (" + room.getHostel() + ") has been submitted (" + primary.getRequestId() + ").",
                        "Accommodation",
                        "INFO",
                        primary.getRequestId()
                );
            }
            return primary;
        }

        // 8. SINGLE DATE / CONTINUOUS STAY
        String finalCheckIn = dto.getCheckInDate() != null && !dto.getCheckInDate().isBlank()
                ? dto.getCheckInDate()
                : (!targetDates.isEmpty() ? targetDates.get(0).toString() : null);
        String finalCheckOut = dto.getCheckOutDate() != null && !dto.getCheckOutDate().isBlank()
                ? dto.getCheckOutDate()
                : (!targetDates.isEmpty() ? targetDates.get(0).plusDays(1).toString() : null);

        for (AccommodationRequest existing : activeBookings) {
            if (isBlockingStatus(existing.getStatus()) && isDatesConflicting(existing.getCheckInDate(), existing.getCheckOutDate(), finalCheckIn, finalCheckOut)) {
                throw new ConflictException("Room " + room.getRoomId() + " is unavailable from " + finalCheckIn +
                        " to " + finalCheckOut + " (Conflict with: " + existing.getRequestId() + " [" + existing.getStatus() + "]).");
            }
        }

        String requestId = generateRequestId(user, user.getDepartment());
        String effBookingType = (checkIn != null && checkIn.plusDays(1).equals(checkOut)) ? "ONE_TIME" : bookingType;

        AccommodationRequest.StatusHistoryEntry initialHistory = AccommodationRequest.StatusHistoryEntry.builder()
                .status("PENDING_AO_APPROVAL")
                .actor(requesterName)
                .timestamp(LocalDateTime.now())
                .comment("Accommodation request submitted by " + user.getDepartment() + " Department. Pending AO Admin approval.")
                .build();

        AccommodationRequest request = AccommodationRequest.builder()
                .requestId(requestId)
                .department(user.getDepartment())
                .facultyOrGuestName(dto.getFacultyOrGuestName() != null && !dto.getFacultyOrGuestName().isBlank() ? dto.getFacultyOrGuestName() : requesterName)
                .hostel(room.getHostel())
                .roomType(room.getRoomType())
                .roomId(room.getRoomId())
                .roomLocation(room.getLocation())
                .checkInDate(finalCheckIn)
                .checkOutDate(finalCheckOut)
                .startDate(finalCheckIn)
                .endDate(finalCheckOut)
                .guestsCount(dto.getGuestsCount())
                .purpose(dto.getPurpose())
                .additionalNotes(dto.getAdditionalNotes())
                .bookingType(effBookingType)
                .parentRequestId(parentRequestId)
                .status("PENDING_AO_APPROVAL")
                .aoApprovalStatus("PENDING")
                .requestedBy(requesterName)
                .requesterUserId(user.getUserId())
                .statusHistory(new ArrayList<>(List.of(initialHistory)))
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        AccommodationRequest saved = requestRepository.save(request);

        // Notify AO Admin
        if (parentRequestId == null) {
            String notifyMsg = user.getDepartment() + " requested " + room.getRoomId() + " (" + room.getHostel() + ") from " +
                    finalCheckIn + " to " + finalCheckOut + " for " + dto.getGuestsCount() + " guest(s). Pending AO approval.";
            notificationService.sendNotification("AO_ADMIN", "ADMIN", "ao", "New Accommodation Request", notifyMsg, "Accommodation", "INFO", saved.getRequestId());

            // Explicit confirmation to original requester
            notificationService.sendNotification(
                    "DEPARTMENT_USER",
                    user.getDepartment(),
                    user.getUserId(),
                    "Accommodation Request Submitted",
                    "Your accommodation request for room " + room.getRoomId() + " (" + room.getHostel() + ") has been submitted (" + saved.getRequestId() + ").",
                    "Accommodation",
                    "INFO",
                    saved.getRequestId()
            );
        }

        return saved;
    }

    private String generateRequestId(User user, String dept) {
        return requestIdService.generateRequestId("ACC", user, dept);
    }

    private String generateRequestId() {
        return generateRequestId(null, null);
    }

    private String generateSeriesId(User user, String dept) {
        return requestIdService.generateSeriesId("ACC", user, dept);
    }

    private String generateSeriesId() {
        return generateSeriesId(null, null);
    }

    public List<AccommodationRequest> getAllRequests(String status, String hostel, String date, String fromDate, String toDate, String department, User user) {
        if (fromDate != null && toDate != null && !fromDate.isBlank() && !toDate.isBlank()) {
            if (toDate.compareTo(fromDate) < 0) {
                throw new BadRequestException("To date cannot be earlier than From date.");
            }
        }

        List<AccommodationRequest> all = requestRepository.findAll();
        boolean isSuper = isSuperAdmin(user);
        boolean isStaffOrAdmin = user != null && (isSuper || isAccommodationAdmin(user));

        return all.stream()
                .filter(r -> {
                    if (!isStaffOrAdmin && user != null) {
                        return UnifiedRequestService.isRequestedByUser(r.getRequestedBy(), user);
                    }
                    if (!isSuper && isAccommodationAdmin(user) && user != null) {
                        // Hostel Admin only receives requests for their assigned hostel
                        if (!user.isAssignedToHostel(r.getHostel())) {
                            return false;
                        }
                        // Hostel Admin must NOT see:
                        // - Pending AO requests
                        // - Requests AO directly approved
                        // - AO rejected requests
                        // - Requests belonging to another hostel
                        if ("PENDING_AO_APPROVAL".equalsIgnoreCase(r.getStatus()) || "AO_REJECTED".equalsIgnoreCase(r.getStatus())) {
                            return false;
                        }
                        if ("DIRECT_APPROVE".equalsIgnoreCase(r.getAoAction())) {
                            return false;
                        }
                        boolean isForwardedToThisAdmin = "FORWARD".equalsIgnoreCase(r.getAoAction()) ||
                                "AO_APPROVED".equalsIgnoreCase(r.getStatus()) ||
                                (r.getStatus() != null && r.getStatus().startsWith("FORWARDED_TO_"));
                        if (!isForwardedToThisAdmin) {
                            return false;
                        }
                    }
                    return department == null || department.isBlank() || department.equalsIgnoreCase("ALL") || r.getDepartment().equalsIgnoreCase(department);
                })
                .filter(r -> status == null || status.isBlank() || status.equalsIgnoreCase("ALL") || r.getStatus().equalsIgnoreCase(status))
                .filter(r -> hostel == null || hostel.isBlank() || hostel.equalsIgnoreCase("ALL") || r.getHostel().equalsIgnoreCase(hostel))
                .filter(r -> {
                    if (fromDate != null && !fromDate.isBlank() && toDate != null && !toDate.isBlank()) {
                        return r.getCheckInDate().compareTo(toDate) <= 0 && r.getCheckOutDate().compareTo(fromDate) >= 0;
                    }
                    return date == null || date.isBlank() || (r.getCheckInDate().compareTo(date) <= 0 && r.getCheckOutDate().compareTo(date) >= 0);
                })
                .sorted((a, b) -> b.getCreatedAt() != null && a.getCreatedAt() != null ? b.getCreatedAt().compareTo(a.getCreatedAt()) : 0)
                .toList();
    }

    public List<AccommodationRequest> getAllRequests(String status, String hostel, String date, String fromDate, String toDate, String department) {
        return getAllRequests(status, hostel, date, fromDate, toDate, department, null);
    }

    public List<AccommodationRequest> getRequestsByDepartment(String department) {
        return requestRepository.findByDepartment(department).stream()
                .sorted((a, b) -> b.getCreatedAt() != null && a.getCreatedAt() != null ? b.getCreatedAt().compareTo(a.getCreatedAt()) : 0)
                .toList();
    }

    /**
     * Get Accommodation Request by ID with Department Privacy Enforcement (Step 15).
     */
    public AccommodationRequest getRequestById(String id, User user) {
        AccommodationRequest req = requestRepository.findById(id)
                .or(() -> requestRepository.findByRequestId(id))
                .orElseThrow(() -> new ResourceNotFoundException("Accommodation request not found: " + id));

        if (user == null) {
            throw new AccessDeniedException("Authentication required.");
        }

        if (isSuperAdmin(user)) {
            return req;
        }

        if (isAccommodationAdmin(user)) {
            if (!user.isAssignedToHostel(req.getHostel())) {
                throw new AccessDeniedException("You are not authorized to view accommodation requests for " + req.getHostel());
            }
            if ("DIRECT_APPROVE".equalsIgnoreCase(req.getAoAction())) {
                throw new AccessDeniedException("This request was directly approved by AO Admin and is not accessible to hostel admins.");
            }
            if ("PENDING_AO_APPROVAL".equalsIgnoreCase(req.getStatus()) || "AO_REJECTED".equalsIgnoreCase(req.getStatus())) {
                throw new AccessDeniedException("This request is awaiting AO Admin review.");
            }
            return req;
        }

        if (UnifiedRequestService.isRequestedByUser(req.getRequestedBy(), user)) {
            return req;
        }

        throw new AccessDeniedException("You are not authorized to view accommodation requests created by other users.");
    }

    /**
     * Level 1 Option A: AO Admin Direct Approval
     * The request becomes APPROVED immediately. Neither hostel admin needs to approve it.
     */
    public AccommodationRequest aoDirectApproveRequest(String id, String remarks, User user) {
        AccommodationRequest req = requestRepository.findById(id)
                .or(() -> requestRepository.findByRequestId(id))
                .orElseThrow(() -> new ResourceNotFoundException("Accommodation request not found: " + id));

        if (user == null) {
            try { user = authService.getCurrentUser(); } catch (Exception ignored) {}
        }
        if (!isSuperAdmin(user)) {
            throw new AccessDeniedException("Only AO Admin / Super Admin can perform Level 1 AO Direct Approval.");
        }

        // Self-approval guard: Requesters cannot approve their own requests regardless of administrative role
        if (user != null && (UnifiedRequestService.isRequestedByUser(req.getRequestedBy(), user) ||
                (req.getRequesterUserId() != null && req.getRequesterUserId().equalsIgnoreCase(user.getUserId())))) {
            throw new BadRequestException("Self-approval is not permitted. Requesters cannot approve their own requests.");
        }

        String currentStatus = req.getStatus() != null ? req.getStatus().toUpperCase().trim() : "";
        if (!currentStatus.equals("PENDING_AO_APPROVAL") && !currentStatus.equals("PENDING")) {
            throw new BadRequestException("Request is not awaiting AO approval. Current status: " + currentStatus);
        }

        // Recheck room conflicts on approval against already APPROVED / BOOKED reservations
        List<AccommodationRequest> activeBookings = requestRepository.findActiveBookingsForRoom(req.getRoomId());
        for (AccommodationRequest existing : activeBookings) {
            if (!existing.getId().equals(req.getId()) && !existing.getRequestId().equals(req.getRequestId())) {
                boolean isAlreadyApproved = "APPROVED".equalsIgnoreCase(existing.getStatus()) || "BOOKED".equalsIgnoreCase(existing.getStatus());
                if (isAlreadyApproved && isDatesConflicting(existing.getCheckInDate(), existing.getCheckOutDate(), req.getCheckInDate(), req.getCheckOutDate())) {
                    throw new ConflictException("Room " + req.getRoomId() + " is no longer available. Conflicting reservation " +
                            existing.getRequestId() + " is already " + existing.getStatus() + " from " + existing.getCheckInDate() +
                            " to " + existing.getCheckOutDate() + ".");
                }
            }
        }

        String actor = user != null ? (user.getName() != null ? user.getName() : user.getUserId()) : "AO Admin";
        String comment = (remarks != null && !remarks.isBlank()) ? remarks.trim() : "Directly approved by AO Administrator.";

        req.setStatus("APPROVED");
        req.setAoAction("DIRECT_APPROVE");
        req.setAoApprovalStatus("APPROVED");
        req.setAoApprovedBy(actor);
        req.setAoApprovedAt(LocalDateTime.now());
        req.setApprovedBy(actor);
        req.setApprovedAt(LocalDateTime.now());
        req.setAoRemarks(comment);
        req.setUpdatedAt(LocalDateTime.now());

        if (req.getStatusHistory() == null) req.setStatusHistory(new ArrayList<>());
        req.getStatusHistory().add(AccommodationRequest.StatusHistoryEntry.builder()
                .status("AO_DIRECT_APPROVED")
                .actor(actor)
                .timestamp(LocalDateTime.now())
                .comment(comment)
                .build());
        req.getStatusHistory().add(AccommodationRequest.StatusHistoryEntry.builder()
                .status("APPROVED")
                .actor(actor)
                .timestamp(LocalDateTime.now())
                .comment("Accommodation request approved directly by AO Administrator.")
                .build());

        AccommodationRequest saved = requestRepository.save(req);

        // Update room occupancy
        if (req.getRoomId() != null) {
            roomRepository.findByRoomId(req.getRoomId()).ifPresent(room -> {
                room.setCurrentOccupancy(req.getGuestsCount());
                roomRepository.save(room);
            });
        }

        // Notify Department User (Requester)
        String requesterId = requesterResolver.resolveRequesterUserId(req.getRequesterUserId(), req.getRequestedBy(), req.getDepartment());
        notificationService.sendNotification(
                "DEPARTMENT_USER",
                req.getDepartment(),
                requesterId,
                "Accommodation Request Approved",
                "Your accommodation request for " + req.getRoomId() + " (" + req.getHostel() + ", " + req.getCheckInDate() + " to " + req.getCheckOutDate() + ") was directly approved by AO Admin.",
                "Accommodation",
                "SUCCESS",
                saved.getRequestId()
        );

        // Notify assigned hostel warden or AO for Guest House
        if (isGuestHouse(req.getHostel())) {
            notificationService.sendNotification(
                    "AO_ADMIN",
                    "ADMIN",
                    "ao",
                    "Accommodation Request Approved Directly",
                    "Accommodation request " + saved.getRequestId() + " (" + req.getHostel() + ", room " + req.getRoomId() + ") was directly approved by AO Admin.",
                    "Accommodation",
                    "INFO",
                    saved.getRequestId()
            );
        } else {
            String wardenRole = isBoysHostel(req.getHostel()) ? "BOYS_HOSTEL_ADMIN" : "GIRLS_HOSTEL_ADMIN";
            notificationService.sendNotification(
                    wardenRole,
                    "ADMIN",
                    null,
                    "Accommodation Request Approved Directly",
                    "Accommodation request " + saved.getRequestId() + " (" + req.getHostel() + ", room " + req.getRoomId() + ") was directly approved by AO Admin.",
                    "Accommodation",
                    "INFO",
                    saved.getRequestId()
            );
        }

        return saved;
    }

    public AccommodationRequest aoDirectApproveRequest(String id) {
        return aoDirectApproveRequest(id, null, null);
    }

    /**
     * Level 1 Option B: AO Admin Forward to Hostel Admin
     * For Boys Hostel -> Forwarded strictly to Boys Hostel Admin (FORWARDED_TO_BOYS_ADMIN)
     * For Girls Hostel -> Forwarded strictly to Girls Hostel Admin (FORWARDED_TO_GIRLS_ADMIN)
     */
    public AccommodationRequest aoForwardRequest(String id, String remarks, User user) {
        AccommodationRequest req = requestRepository.findById(id)
                .or(() -> requestRepository.findByRequestId(id))
                .orElseThrow(() -> new ResourceNotFoundException("Accommodation request not found: " + id));

        if (user == null) {
            try { user = authService.getCurrentUser(); } catch (Exception ignored) {}
        }
        if (!isSuperAdmin(user)) {
            throw new AccessDeniedException("Only AO Admin / Super Admin can forward accommodation requests.");
        }

        String currentStatus = req.getStatus() != null ? req.getStatus().toUpperCase().trim() : "";
        if (!currentStatus.equals("PENDING_AO_APPROVAL") && !currentStatus.equals("PENDING")) {
            throw new BadRequestException("Request is not awaiting AO approval. Current status: " + currentStatus);
        }

        boolean isGuest = isGuestHouse(req.getHostel());
        boolean isBoys = isBoysHostel(req.getHostel());
        String targetRole = isGuest ? "AO_ADMIN" : (isBoys ? "BOYS_HOSTEL_ADMIN" : "GIRLS_HOSTEL_ADMIN");
        String targetUid = isGuest ? "ao" : null;
        String newStatus = isGuest ? "FORWARDED_TO_AO_ADMIN" : (isBoys ? "FORWARDED_TO_BOYS_ADMIN" : "FORWARDED_TO_GIRLS_ADMIN");

        String actor = user != null ? (user.getName() != null ? user.getName() : user.getUserId()) : "AO Admin";
        String comment = (remarks != null && !remarks.isBlank()) ? remarks.trim() : ("Forwarded by AO Admin to " + req.getHostel() + " Admin.");

        req.setStatus(newStatus);
        req.setAoAction("FORWARD");
        req.setForwardedTo(targetRole);
        req.setForwardedAt(LocalDateTime.now());
        req.setAoApprovalStatus("FORWARDED");
        req.setAoApprovedBy(actor);
        req.setAoApprovedAt(LocalDateTime.now());
        req.setAoRemarks(comment);
        req.setUpdatedAt(LocalDateTime.now());

        if (req.getStatusHistory() == null) req.setStatusHistory(new ArrayList<>());
        req.getStatusHistory().add(AccommodationRequest.StatusHistoryEntry.builder()
                .status(newStatus)
                .actor(actor)
                .timestamp(LocalDateTime.now())
                .comment(comment)
                .build());

        AccommodationRequest saved = requestRepository.save(req);

        // Notify ONLY the Respective Hostel Admin or AO for Guest House
        String notifyMsg = "Accommodation request " + req.getRequestId() + " (" + req.getHostel() + ") from " +
                req.getDepartment() + " has been forwarded to you by AO Admin and is awaiting your review.";
        notificationService.sendNotification(targetRole, "ADMIN", targetUid, "New Accommodation Request Forwarded", notifyMsg, "Accommodation", "INFO", saved.getRequestId());

        return saved;
    }

    public AccommodationRequest aoForwardRequest(String id) {
        return aoForwardRequest(id, null, null);
    }

    /**
     * Level 1: AO Admin Approval (Delegates to Forwarding for backwards-compatibility)
     */
    public AccommodationRequest aoApproveRequest(String id, String remarks, User user) {
        return aoForwardRequest(id, remarks, user);
    }

    public AccommodationRequest aoApproveRequest(String id) {
        return aoForwardRequest(id, null, null);
    }

    /**
     * Level 1: AO Admin Rejection
     */
    public AccommodationRequest aoRejectRequest(String id, String reason, User user) {
        AccommodationRequest req = requestRepository.findById(id)
                .or(() -> requestRepository.findByRequestId(id))
                .orElseThrow(() -> new ResourceNotFoundException("Accommodation request not found: " + id));

        if (user == null) {
            try { user = authService.getCurrentUser(); } catch (Exception ignored) {}
        }
        if (!isSuperAdmin(user)) {
            throw new AccessDeniedException("Only AO Admin / Super Admin can perform Level 1 AO Rejection.");
        }

        String currentStatus = req.getStatus() != null ? req.getStatus().toUpperCase().trim() : "";
        if (!currentStatus.equals("PENDING_AO_APPROVAL") && !currentStatus.equals("PENDING")) {
            throw new BadRequestException("Request is not awaiting AO approval. Current status: " + currentStatus);
        }

        String actor = user != null ? (user.getName() != null ? user.getName() : user.getUserId()) : "AO Admin";
        String comment = (reason != null && !reason.isBlank()) ? reason.trim() : "Declined by AO Administrator";

        req.setStatus("AO_REJECTED");
        req.setAoApprovalStatus("REJECTED");
        req.setRejectionReason(comment);
        req.setAoApprovedBy(actor);
        req.setAoApprovedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());

        if (req.getStatusHistory() == null) req.setStatusHistory(new ArrayList<>());
        req.getStatusHistory().add(AccommodationRequest.StatusHistoryEntry.builder()
                .status("AO_REJECTED")
                .actor(actor)
                .timestamp(LocalDateTime.now())
                .comment(comment)
                .build());

        AccommodationRequest saved = requestRepository.save(req);

        // Notify Department User that request was rejected by AO
        String requesterId = requesterResolver.resolveRequesterUserId(req.getRequesterUserId(), req.getRequestedBy(), req.getDepartment());
        notificationService.sendNotification(
                "DEPARTMENT_USER",
                req.getDepartment(),
                requesterId,
                "Accommodation Request Rejected by AO",
                "Your " + req.getHostel() + " accommodation request (" + req.getRequestId() + ") was rejected by AO Admin. Reason: " + comment,
                "Accommodation",
                "DANGER",
                saved.getRequestId()
        );

        return saved;
    }

    public AccommodationRequest aoRejectRequest(String id, String reason) {
        return aoRejectRequest(id, reason, null);
    }

    /**
     * Approve Accommodation Request with Fresh Conflict Check (Level 2 Hostel Admin or Super Admin).
     */
    public AccommodationRequest approveRequest(String id, User user) {
        AccommodationRequest req = requestRepository.findById(id)
                .or(() -> requestRepository.findByRequestId(id))
                .orElseThrow(() -> new ResourceNotFoundException("Accommodation request not found: " + id));

        if (user == null) {
            try { user = authService.getCurrentUser(); } catch (Exception ignored) {}
        }

        // Self-approval guard: Requesters cannot approve their own requests regardless of administrative role
        if (user != null && (UnifiedRequestService.isRequestedByUser(req.getRequestedBy(), user) ||
                (req.getRequesterUserId() != null && req.getRequesterUserId().equalsIgnoreCase(user.getUserId())))) {
            throw new BadRequestException("Self-approval is not permitted. Requesters cannot approve their own requests.");
        }

        String currentStatus = req.getStatus() != null ? req.getStatus().toUpperCase().trim() : "";

        // If in PENDING_AO_APPROVAL:
        if (currentStatus.equals("PENDING_AO_APPROVAL")) {
            if (isSuperAdmin(user)) {
                return aoDirectApproveRequest(id, "Directly approved by AO Admin", user);
            } else if ("ADMIN".equalsIgnoreCase(req.getDepartment()) || (req.getRequesterUserId() != null && req.getRequesterUserId().startsWith("AO"))) {
                // Personal request submitted by AO Admin: can be reviewed and approved directly by authorized Hostel Admin
            } else {
                throw new BadRequestException("This accommodation request must first be processed by AO Admin before Hostel Admin review.");
            }
        }

        validateHostelAdminAuthorization(user, req.getHostel(), "approve accommodation request");

        if ("DIRECT_APPROVE".equalsIgnoreCase(req.getAoAction())) {
            throw new BadRequestException("Cannot approve request: request was already directly approved by AO Admin.");
        }

        // State validation guards
        if (currentStatus.equals("APPROVED") || currentStatus.equals("BOOKED")) {
            throw new BadRequestException("Cannot approve request: request is already approved.");
        }
        if (currentStatus.equals("REJECTED") || currentStatus.equals("AO_REJECTED")) {
            throw new BadRequestException("Cannot approve request: request has already been rejected.");
        }
        if (currentStatus.equals("CANCELLED")) {
            throw new BadRequestException("Cannot approve request: request has already been cancelled.");
        }

        // Respective admin routing guard:
        if (!isSuperAdmin(user) && !user.isAssignedToHostel(req.getHostel())) {
            throw new AccessDeniedException("You are not authorized to approve requests for " + req.getHostel());
        }

        // Fresh Conflict Recheck on Approval against already APPROVED / BOOKED reservations
        List<AccommodationRequest> activeBookings = requestRepository.findActiveBookingsForRoom(req.getRoomId());
        for (AccommodationRequest existing : activeBookings) {
            if (!existing.getId().equals(req.getId()) && !existing.getRequestId().equals(req.getRequestId())) {
                boolean isAlreadyApproved = "APPROVED".equalsIgnoreCase(existing.getStatus()) || "BOOKED".equalsIgnoreCase(existing.getStatus());
                if (isAlreadyApproved && isDatesConflicting(existing.getCheckInDate(), existing.getCheckOutDate(), req.getCheckInDate(), req.getCheckOutDate())) {
                    throw new ConflictException("Room " + req.getRoomId() + " is no longer available. Conflicting reservation " +
                            existing.getRequestId() + " is already " + existing.getStatus() + " from " + existing.getCheckInDate() +
                            " to " + existing.getCheckOutDate() + ".");
                }
            }
        }

        String actor = user != null ? (user.getName() != null ? user.getName() : user.getUserId()) : "Accommodation Admin";

        req.setStatus("APPROVED");
        req.setApprovedBy(actor);
        req.setApprovedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());

        if (req.getStatusHistory() == null) {
            req.setStatusHistory(new ArrayList<>());
        }
        req.getStatusHistory().add(AccommodationRequest.StatusHistoryEntry.builder()
                .status("APPROVED")
                .actor(actor)
                .timestamp(LocalDateTime.now())
                .comment("Accommodation request approved and confirmed by " + actor)
                .build());

        AccommodationRequest saved = requestRepository.save(req);

        // Update room occupancy
        if (req.getRoomId() != null) {
            roomRepository.findByRoomId(req.getRoomId()).ifPresent(room -> {
                room.setCurrentOccupancy(req.getGuestsCount());
                roomRepository.save(room);
            });
        }

        // Notify requester
        String requesterId = requesterResolver.resolveRequesterUserId(req.getRequesterUserId(), req.getRequestedBy(), req.getDepartment());
        notificationService.sendNotification(
                "DEPARTMENT_USER",
                req.getDepartment(),
                requesterId,
                "Accommodation Request Approved",
                "Your accommodation request for " + req.getRoomId() + " (" + req.getHostel() + ", " + req.getCheckInDate() + " to " + req.getCheckOutDate() + ") has been approved!",
                "Accommodation",
                "SUCCESS",
                saved.getRequestId()
        );

        // Notify AO Admin of warden approval
        notificationService.sendNotification(
                "AO_ADMIN",
                "ADMIN",
                "ao",
                "Accommodation Request Approved by Warden",
                "Accommodation request " + saved.getRequestId() + " (" + req.getHostel() + ", room " + req.getRoomId() + ") has been approved by the hostel warden.",
                "Accommodation",
                "INFO",
                saved.getRequestId()
        );

        return saved;
    }

    public AccommodationRequest approveRequest(String id) {
        return approveRequest(id, null);
    }

    /**
     * Reject Accommodation Request (Level 2 Hostel Admin or Super Admin).
     */
    public AccommodationRequest rejectRequest(String id, String reason, User user) {
        AccommodationRequest req = requestRepository.findById(id)
                .or(() -> requestRepository.findByRequestId(id))
                .orElseThrow(() -> new ResourceNotFoundException("Accommodation request not found: " + id));

        if (user == null) {
            try { user = authService.getCurrentUser(); } catch (Exception ignored) {}
        }

        String currentStatus = req.getStatus() != null ? req.getStatus().toUpperCase().trim() : "";

        // If in PENDING_AO_APPROVAL:
        if (currentStatus.equals("PENDING_AO_APPROVAL")) {
            if (isSuperAdmin(user)) {
                return aoRejectRequest(id, reason, user);
            } else {
                throw new BadRequestException("This accommodation request requires AO Admin review.");
            }
        }

        validateHostelAdminAuthorization(user, req.getHostel(), "reject accommodation request");

        // State validation guards
        if (currentStatus.equals("APPROVED") || currentStatus.equals("BOOKED")) {
            throw new BadRequestException("Cannot reject approved request. Use cancellation workflow instead.");
        }
        if (currentStatus.equals("REJECTED") || currentStatus.equals("AO_REJECTED")) {
            throw new BadRequestException("Cannot reject request: request is already rejected.");
        }
        if (currentStatus.equals("CANCELLED")) {
            throw new BadRequestException("Cannot reject request: request has already been cancelled.");
        }

        // Respective admin routing guard:
        if (!isSuperAdmin(user) && !user.isAssignedToHostel(req.getHostel())) {
            throw new AccessDeniedException("You are not authorized to reject requests for " + req.getHostel());
        }

        String comment = (reason != null && !reason.isBlank()) ? reason.trim() : "Declined by Accommodation Administrator";
        String actor = user != null ? (user.getName() != null ? user.getName() : user.getUserId()) : "Accommodation Admin";

        req.setStatus("REJECTED");
        req.setRejectionReason(comment);
        req.setUpdatedAt(LocalDateTime.now());

        if (req.getStatusHistory() == null) {
            req.setStatusHistory(new ArrayList<>());
        }
        req.getStatusHistory().add(AccommodationRequest.StatusHistoryEntry.builder()
                .status("REJECTED")
                .actor(actor)
                .timestamp(LocalDateTime.now())
                .comment(comment)
                .build());

        AccommodationRequest saved = requestRepository.save(req);

        // Notify requester
        String requesterId = requesterResolver.resolveRequesterUserId(req.getRequesterUserId(), req.getRequestedBy(), req.getDepartment());
        notificationService.sendNotification(
                "DEPARTMENT_USER",
                req.getDepartment(),
                requesterId,
                "Accommodation Request Rejected",
                "Your accommodation request for " + req.getRoomId() + " (" + req.getHostel() + ") was rejected. Reason: " + comment,
                "Accommodation",
                "DANGER",
                saved.getRequestId()
        );

        return saved;
    }

    public AccommodationRequest rejectRequest(String id, String reason) {
        return rejectRequest(id, reason, null);
    }

    /**
     * Cancellation Request Handler (Step 11).
     * - If PENDING: Department user cancels directly -> CANCELLED.
     * - If APPROVED: Department user requests cancellation -> CANCELLATION_REQUESTED.
     */
    public AccommodationRequest cancelRequest(String id, AccommodationCancelRequestDTO dto, User user) {
        AccommodationRequest req = requestRepository.findById(id)
                .or(() -> requestRepository.findByRequestId(id))
                .orElseThrow(() -> new ResourceNotFoundException("Accommodation request not found: " + id));

        // Ownership check
        boolean isAdmin = isSuperAdmin(user) || (user != null && !isGuestHouse(req.getHostel()) && user.isAssignedToHostel(req.getHostel()) &&
                (user.hasRole("ACCOMMODATION_ADMIN") || user.hasRole("BOYS_HOSTEL_ADMIN") || user.hasRole("GIRLS_HOSTEL_ADMIN")));
        if (!isAdmin && !UnifiedRequestService.isRequestedByUser(req.getRequestedBy(), user)) {
            throw new AccessDeniedException("You are not authorized to cancel accommodation requests created by other users.");
        }

        String reason = dto != null ? dto.getReason() : null;
        if (reason == null || reason.isBlank()) {
            throw new BadRequestException("Cancellation reason is required.");
        }

        String currentStatus = req.getStatus() != null ? req.getStatus().toUpperCase().trim() : "";
        if (currentStatus.equals("CANCELLED") || currentStatus.equals("REJECTED")) {
            throw new BadRequestException("Request is already " + currentStatus + ".");
        }

        boolean directCancel = currentStatus.equals("PENDING") || currentStatus.equals("UNDER_REVIEW");
        String newStatus = directCancel ? "CANCELLED" : "CANCELLATION_REQUESTED";
        String actor = user != null ? (user.getName() != null ? user.getName() : user.getUserId()) : "User";

        req.setStatus(newStatus);
        req.setCancellationReason(reason);
        req.setCancellationRequestedAt(LocalDateTime.now());
        req.setCancellationRequestedBy(actor);
        req.setUpdatedAt(LocalDateTime.now());

        if (req.getStatusHistory() == null) {
            req.setStatusHistory(new ArrayList<>());
        }
        req.getStatusHistory().add(AccommodationRequest.StatusHistoryEntry.builder()
                .status(newStatus)
                .actor(actor)
                .timestamp(LocalDateTime.now())
                .comment(directCancel ? "Cancelled directly: " + reason : "Cancellation requested: " + reason)
                .build());

        AccommodationRequest saved = requestRepository.save(req);

        if (!directCancel) {
            notificationService.sendNotification(
                    "AO_ADMIN",
                    "ADMIN",
                    "ao",
                    "Accommodation Cancellation Requested",
                    user.getDepartment() + " requested cancellation for " + req.getRoomId() + " (" + req.getCheckInDate() + " to " + req.getCheckOutDate() + "). Reason: " + reason,
                    "Accommodation",
                    "WARNING",
                    req.getRequestId()
            );
        }

        return saved;
    }

    private void validateHostelAdminAuthorization(User user, String hostel, String actionDescription) {
        if (user == null) {
            throw new AccessDeniedException("Authentication required to " + actionDescription + ".");
        }
        if (isSuperAdmin(user)) {
            return;
        }
        if (isGuestHouse(hostel)) {
            throw new AccessDeniedException("Only AO Admin / Super Admin is authorized to " + actionDescription + " for Guest House.");
        }
        boolean hasHostelRole = user.hasRole("ACCOMMODATION_ADMIN") || user.hasRole("BOYS_HOSTEL_ADMIN") || user.hasRole("GIRLS_HOSTEL_ADMIN");
        if (!hasHostelRole || !user.isAssignedToHostel(hostel)) {
            throw new AccessDeniedException("User " + user.getUserId() + " is not authorized to " + actionDescription + " for hostel: " + hostel);
        }
    }

    /**
     * Admin Approve Cancellation (Step 11).
     */
    public AccommodationRequest approveCancellation(String id, User user) {
        AccommodationRequest req = requestRepository.findById(id)
                .or(() -> requestRepository.findByRequestId(id))
                .orElseThrow(() -> new ResourceNotFoundException("Accommodation request not found: " + id));

        if (user == null) {
            try { user = authService.getCurrentUser(); } catch (Exception ignored) {}
        }
        validateHostelAdminAuthorization(user, req.getHostel(), "approve cancellation");

        if (!"CANCELLATION_REQUESTED".equalsIgnoreCase(req.getStatus())) {
            throw new BadRequestException("Request is not in CANCELLATION_REQUESTED status.");
        }

        String actor = user != null ? (user.getName() != null ? user.getName() : user.getUserId()) : "Accommodation Admin";

        req.setStatus("CANCELLED");
        req.setCancellationReviewedAt(LocalDateTime.now());
        req.setCancellationReviewedBy(actor);
        req.setUpdatedAt(LocalDateTime.now());

        if (req.getStatusHistory() == null) {
            req.setStatusHistory(new ArrayList<>());
        }
        req.getStatusHistory().add(AccommodationRequest.StatusHistoryEntry.builder()
                .status("CANCELLED")
                .actor(actor)
                .timestamp(LocalDateTime.now())
                .comment("Cancellation approved by " + actor)
                .build());

        AccommodationRequest saved = requestRepository.save(req);

        String requesterId = requesterResolver.resolveRequesterUserId(req.getRequesterUserId(), req.getRequestedBy(), req.getDepartment());
        notificationService.sendNotification(
                "DEPARTMENT_USER",
                req.getDepartment(),
                requesterId,
                "Cancellation Approved",
                "Your cancellation request for " + req.getRoomId() + " has been approved.",
                "Accommodation",
                "INFO",
                saved.getRequestId()
        );

        // Notify assigned hostel warden or AO for Guest House
        if (isGuestHouse(req.getHostel())) {
            notificationService.sendNotification(
                    "AO_ADMIN",
                    "ADMIN",
                    "ao",
                    "Accommodation Cancellation Approved",
                    "Cancellation for room " + req.getRoomId() + " (" + req.getHostel() + ", " + saved.getRequestId() + ") has been approved.",
                    "Accommodation",
                    "INFO",
                    saved.getRequestId()
            );
        } else {
            String wardenRole = isBoysHostel(req.getHostel()) ? "BOYS_HOSTEL_ADMIN" : "GIRLS_HOSTEL_ADMIN";
            notificationService.sendNotification(
                    wardenRole,
                    "ADMIN",
                    null,
                    "Accommodation Cancellation Approved",
                    "Cancellation for room " + req.getRoomId() + " (" + req.getHostel() + ", " + saved.getRequestId() + ") has been approved.",
                    "Accommodation",
                    "INFO",
                    saved.getRequestId()
            );
        }

        return saved;
    }

    public AccommodationRequest approveCancellation(String id) {
        return approveCancellation(id, null);
    }

    /**
     * Admin Reject Cancellation (Step 11).
     */
    public AccommodationRequest rejectCancellation(String id, String reason, User user) {
        AccommodationRequest req = requestRepository.findById(id)
                .or(() -> requestRepository.findByRequestId(id))
                .orElseThrow(() -> new ResourceNotFoundException("Accommodation request not found: " + id));

        if (user == null) {
            try { user = authService.getCurrentUser(); } catch (Exception ignored) {}
        }
        validateHostelAdminAuthorization(user, req.getHostel(), "reject cancellation");

        if (!"CANCELLATION_REQUESTED".equalsIgnoreCase(req.getStatus())) {
            throw new BadRequestException("Request is not in CANCELLATION_REQUESTED status.");
        }

        String actor = user != null ? (user.getName() != null ? user.getName() : user.getUserId()) : "Accommodation Admin";

        req.setStatus("APPROVED");
        req.setCancellationReviewedAt(LocalDateTime.now());
        req.setCancellationReviewedBy(actor);
        req.setUpdatedAt(LocalDateTime.now());

        String comment = "Cancellation request rejected by Administrator: " + (reason != null ? reason : "Reservation retained");
        if (req.getStatusHistory() == null) {
            req.setStatusHistory(new ArrayList<>());
        }
        req.getStatusHistory().add(AccommodationRequest.StatusHistoryEntry.builder()
                .status("APPROVED")
                .actor(actor)
                .timestamp(LocalDateTime.now())
                .comment(comment)
                .build());

        AccommodationRequest saved = requestRepository.save(req);

        String requesterId = requesterResolver.resolveRequesterUserId(req.getRequesterUserId(), req.getRequestedBy(), req.getDepartment());
        notificationService.sendNotification(
                "DEPARTMENT_USER",
                req.getDepartment(),
                requesterId,
                "Cancellation Declined",
                "Your cancellation request for " + req.getRoomId() + " was declined. Booking remains active.",
                "Accommodation",
                "INFO",
                saved.getRequestId()
        );

        return saved;
    }

    public AccommodationRequest rejectCancellation(String id, String reason) {
        return rejectCancellation(id, reason, null);
    }

    /**
     * Rescheduling Request Handler (Step 12).
     */
    public AccommodationRequest requestReschedule(String id, AccommodationRescheduleRequestDTO dto, User user) {
        AccommodationRequest req = requestRepository.findById(id)
                .or(() -> requestRepository.findByRequestId(id))
                .orElseThrow(() -> new ResourceNotFoundException("Accommodation request not found: " + id));

        // Ownership check
        boolean isAdmin = isSuperAdmin(user) || (user != null && !isGuestHouse(req.getHostel()) && user.isAssignedToHostel(req.getHostel()) &&
                (user.hasRole("ACCOMMODATION_ADMIN") || user.hasRole("BOYS_HOSTEL_ADMIN") || user.hasRole("GIRLS_HOSTEL_ADMIN")));
        if (!isAdmin && !UnifiedRequestService.isRequestedByUser(req.getRequestedBy(), user)) {
            throw new AccessDeniedException("You are not authorized to reschedule accommodation requests created by other users.");
        }

        if (!"APPROVED".equalsIgnoreCase(req.getStatus()) && !"BOOKED".equalsIgnoreCase(req.getStatus())) {
            throw new BadRequestException("Only approved reservations can be rescheduled.");
        }

        String targetRoomId = dto.getTargetRoomId() != null ? dto.getTargetRoomId().trim() : "";
        String targetCheckInStr = dto.getTargetCheckInDate() != null ? dto.getTargetCheckInDate().trim() : "";
        String targetCheckOutStr = dto.getTargetCheckOutDate() != null ? dto.getTargetCheckOutDate().trim() : "";
        String reason = dto.getReason() != null ? dto.getReason().trim() : "";

        if (reason.isBlank()) {
            throw new BadRequestException("Reschedule reason is required.");
        }

        LocalDate targetCheckIn;
        LocalDate targetCheckOut;
        try {
            targetCheckIn = LocalDate.parse(targetCheckInStr);
            targetCheckOut = LocalDate.parse(targetCheckOutStr);
        } catch (DateTimeParseException e) {
            throw new BadRequestException("Invalid target date format. Expected YYYY-MM-DD.");
        }

        LocalDate today = LocalDate.now();
        if (targetCheckIn.isBefore(today)) {
            throw new BadRequestException("Target check-in date cannot be in the past (" + targetCheckInStr + ").");
        }
        if (targetCheckIn.equals(targetCheckOut)) {
            throw new BadRequestException("Same-day check-in and check-out is not allowed for reschedule.");
        }
        if (!targetCheckOut.isAfter(targetCheckIn)) {
            throw new BadRequestException("Target check-out date must be after check-in date.");
        }

        AccommodationRoom targetRoom = roomRepository.findByRoomId(targetRoomId)
                .orElseThrow(() -> new ResourceNotFoundException("Target room not found: " + targetRoomId));

        if (targetRoom.getStatus() != null && !targetRoom.getStatus().equalsIgnoreCase("Available")) {
            throw new BadRequestException("Target room " + targetRoom.getRoomId() + " is currently under " + targetRoom.getStatus() + ".");
        }

        if (req.getGuestsCount() != null && req.getGuestsCount() > 50) {
            throw new BadRequestException("Number of guests cannot exceed 50.");
        }

        // Check if target room is already occupied during target dates by any blocking booking
        List<AccommodationRequest> activeBookings = requestRepository.findActiveBookingsForRoom(targetRoomId);
        for (AccommodationRequest existing : activeBookings) {
            if (!existing.getId().equals(req.getId()) && !existing.getRequestId().equals(req.getRequestId())) {
                if (isBlockingStatus(existing.getStatus()) && isDatesConflicting(existing.getCheckInDate(), existing.getCheckOutDate(), targetCheckInStr, targetCheckOutStr)) {
                    throw new ConflictException("Cannot reschedule: target room " + targetRoom.getRoomId() + " is already " +
                            existing.getStatus() + " from " + existing.getCheckInDate() + " to " + existing.getCheckOutDate() + ".");
                }
            }
        }

        String actor = user != null ? (user.getName() != null ? user.getName() : user.getUserId()) : "User";

        req.setStatus("RESCHEDULE_REQUESTED");
        req.setRescheduledRoomId(targetRoom.getRoomId());
        req.setRescheduledHostel(targetRoom.getHostel());
        req.setRescheduledRoomType(targetRoom.getRoomType());
        req.setRescheduledRoomLocation(targetRoom.getLocation());
        req.setRescheduledCheckInDate(targetCheckInStr);
        req.setRescheduledCheckOutDate(targetCheckOutStr);
        req.setRescheduleReason(reason);
        req.setRescheduleRequestedAt(LocalDateTime.now());
        req.setRescheduleRequestedBy(actor);
        req.setUpdatedAt(LocalDateTime.now());

        if (req.getStatusHistory() == null) {
            req.setStatusHistory(new ArrayList<>());
        }
        req.getStatusHistory().add(AccommodationRequest.StatusHistoryEntry.builder()
                .status("RESCHEDULE_REQUESTED")
                .actor(actor)
                .timestamp(LocalDateTime.now())
                .comment("Reschedule requested to " + targetRoom.getRoomId() + " (" + targetCheckInStr + " to " + targetCheckOutStr + "). Reason: " + reason)
                .build());

        AccommodationRequest saved = requestRepository.save(req);

        notificationService.sendNotification(
                "AO_ADMIN",
                "ADMIN",
                "ao",
                "Accommodation Reschedule Requested",
                user.getDepartment() + " requested reschedule for " + req.getRequestId() + " to " + targetRoom.getRoomId() + " (" + targetCheckInStr + " to " + targetCheckOutStr + ")",
                "Accommodation",
                "WARNING",
                saved.getRequestId()
        );

        return saved;
    }

    /**
     * Admin Approve Reschedule (Step 13).
     */
    public AccommodationRequest approveReschedule(String id, User user) {
        AccommodationRequest req = requestRepository.findById(id)
                .or(() -> requestRepository.findByRequestId(id))
                .orElseThrow(() -> new ResourceNotFoundException("Accommodation request not found: " + id));

        if (user == null) {
            try { user = authService.getCurrentUser(); } catch (Exception ignored) {}
        }
        validateHostelAdminAuthorization(user, req.getHostel(), "approve reschedule");

        if (!"RESCHEDULE_REQUESTED".equalsIgnoreCase(req.getStatus())) {
            throw new BadRequestException("Request is not in RESCHEDULE_REQUESTED status.");
        }

        String targetRoomId = req.getRescheduledRoomId();
        String targetCheckIn = req.getRescheduledCheckInDate();
        String targetCheckOut = req.getRescheduledCheckOutDate();

        AccommodationRoom targetRoom = roomRepository.findByRoomId(targetRoomId)
                .orElseThrow(() -> new ResourceNotFoundException("Target room not found: " + targetRoomId));

        validateHostelAdminAuthorization(user, targetRoom.getHostel(), "approve reschedule to target hostel");

        // Fresh conflict check on target room/dates
        List<AccommodationRequest> activeBookings = requestRepository.findActiveBookingsForRoom(targetRoomId);
        for (AccommodationRequest existing : activeBookings) {
            if (!existing.getId().equals(req.getId()) && !existing.getRequestId().equals(req.getRequestId())) {
                boolean isAlreadyApproved = "APPROVED".equalsIgnoreCase(existing.getStatus()) || "BOOKED".equalsIgnoreCase(existing.getStatus());
                if (isAlreadyApproved && isDatesConflicting(existing.getCheckInDate(), existing.getCheckOutDate(), targetCheckIn, targetCheckOut)) {
                    throw new ConflictException("Cannot approve reschedule: target room " + targetRoom.getRoomId() +
                            " is no longer available from " + targetCheckIn + " to " + targetCheckOut + ".");
                }
            }
        }

        String actor = user != null ? (user.getName() != null ? user.getName() : user.getUserId()) : "Accommodation Admin";

        // Archive original values
        req.setOriginalRoomId(req.getRoomId());
        req.setOriginalCheckInDate(req.getCheckInDate());
        req.setOriginalCheckOutDate(req.getCheckOutDate());

        // Apply new values
        req.setRoomId(targetRoom.getRoomId());
        req.setHostel(targetRoom.getHostel());
        req.setRoomType(targetRoom.getRoomType());
        req.setRoomLocation(targetRoom.getLocation());
        req.setCheckInDate(targetCheckIn);
        req.setCheckOutDate(targetCheckOut);
        req.setStatus("APPROVED");
        req.setRescheduleReviewedAt(LocalDateTime.now());
        req.setRescheduleReviewedBy(actor);
        req.setUpdatedAt(LocalDateTime.now());

        if (req.getStatusHistory() == null) {
            req.setStatusHistory(new ArrayList<>());
        }
        req.getStatusHistory().add(AccommodationRequest.StatusHistoryEntry.builder()
                .status("APPROVED")
                .actor(actor)
                .timestamp(LocalDateTime.now())
                .comment("Reschedule approved to " + targetRoom.getRoomId() + " (" + targetCheckIn + " to " + targetCheckOut + ") by " + actor)
                .build());

        AccommodationRequest saved = requestRepository.save(req);

        String requesterId = requesterResolver.resolveRequesterUserId(req.getRequesterUserId(), req.getRequestedBy(), req.getDepartment());
        notificationService.sendNotification(
                "DEPARTMENT_USER",
                req.getDepartment(),
                requesterId,
                "Accommodation Reschedule Approved",
                "Your accommodation request was rescheduled to " + targetRoom.getRoomId() + " (" + targetCheckIn + " to " + targetCheckOut + ").",
                "Accommodation",
                "SUCCESS",
                saved.getRequestId()
        );

        // Notify target room hostel warden or AO for Guest House
        if (isGuestHouse(targetRoom.getHostel())) {
            notificationService.sendNotification(
                    "AO_ADMIN",
                    "ADMIN",
                    "ao",
                    "Accommodation Reschedule Approved",
                    "Accommodation request " + saved.getRequestId() + " was rescheduled to room " + targetRoom.getRoomId() + " (" + targetRoom.getHostel() + ").",
                    "Accommodation",
                    "SUCCESS",
                    saved.getRequestId()
            );
        } else {
            String targetWardenRole = isBoysHostel(targetRoom.getHostel()) ? "BOYS_HOSTEL_ADMIN" : "GIRLS_HOSTEL_ADMIN";
            notificationService.sendNotification(
                    targetWardenRole,
                    "ADMIN",
                    null,
                    "Accommodation Reschedule Approved",
                    "Accommodation request " + saved.getRequestId() + " was rescheduled to room " + targetRoom.getRoomId() + " (" + targetRoom.getHostel() + ").",
                    "Accommodation",
                    "SUCCESS",
                    saved.getRequestId()
            );
        }

        // If moved to a different hostel, also notify previous hostel warden
        String origHostel = req.getOriginalRoomId() != null
                ? roomRepository.findByRoomId(req.getOriginalRoomId()).map(AccommodationRoom::getHostel).orElse(null)
                : null;
        if (origHostel != null && !origHostel.equalsIgnoreCase(targetRoom.getHostel())) {
            if (isGuestHouse(origHostel)) {
                notificationService.sendNotification(
                        "AO_ADMIN",
                        "ADMIN",
                        "ao",
                        "Accommodation Rescheduled to Another Hostel",
                        "Accommodation request " + saved.getRequestId() + " previously in " + origHostel + " was rescheduled to " + targetRoom.getHostel() + ".",
                        "Accommodation",
                        "INFO",
                        saved.getRequestId()
                );
            } else {
                String origWardenRole = isBoysHostel(origHostel) ? "BOYS_HOSTEL_ADMIN" : "GIRLS_HOSTEL_ADMIN";
                notificationService.sendNotification(
                        origWardenRole,
                        "ADMIN",
                        null,
                        "Accommodation Rescheduled to Another Hostel",
                        "Accommodation request " + saved.getRequestId() + " previously in " + origHostel + " was rescheduled to " + targetRoom.getHostel() + ".",
                        "Accommodation",
                        "INFO",
                        saved.getRequestId()
                );
            }
        }

        return saved;
    }

    public AccommodationRequest approveReschedule(String id) {
        return approveReschedule(id, null);
    }

    /**
     * Admin Reject Reschedule (Step 14).
     */
    public AccommodationRequest rejectReschedule(String id, String reason, User user) {
        AccommodationRequest req = requestRepository.findById(id)
                .or(() -> requestRepository.findByRequestId(id))
                .orElseThrow(() -> new ResourceNotFoundException("Accommodation request not found: " + id));

        if (user == null) {
            try { user = authService.getCurrentUser(); } catch (Exception ignored) {}
        }
        validateHostelAdminAuthorization(user, req.getHostel(), "reject reschedule");

        if (!"RESCHEDULE_REQUESTED".equalsIgnoreCase(req.getStatus())) {
            throw new BadRequestException("Request is not in RESCHEDULE_REQUESTED status.");
        }

        String actor = user != null ? (user.getName() != null ? user.getName() : user.getUserId()) : "Accommodation Admin";

        req.setStatus("APPROVED");
        req.setRescheduleReviewedAt(LocalDateTime.now());
        req.setRescheduleReviewedBy(actor);
        req.setUpdatedAt(LocalDateTime.now());

        String comment = "Reschedule request declined by Administrator: " + (reason != null ? reason : "Retained at original room and dates");
        if (req.getStatusHistory() == null) {
            req.setStatusHistory(new ArrayList<>());
        }
        req.getStatusHistory().add(AccommodationRequest.StatusHistoryEntry.builder()
                .status("APPROVED")
                .actor(actor)
                .timestamp(LocalDateTime.now())
                .comment(comment)
                .build());

        AccommodationRequest saved = requestRepository.save(req);

        String requesterId = requesterResolver.resolveRequesterUserId(req.getRequesterUserId(), req.getRequestedBy(), req.getDepartment());
        notificationService.sendNotification(
                "DEPARTMENT_USER",
                req.getDepartment(),
                requesterId,
                "Reschedule Declined",
                "Your accommodation reschedule request for " + req.getRoomId() + " was declined. Original booking remains active.",
                "Accommodation",
                "INFO",
                saved.getRequestId()
        );

        return saved;
    }

    public AccommodationRequest rejectReschedule(String id, String reason) {
        return rejectReschedule(id, reason, null);
    }

    /**
     * Test fixture endpoint: directly creates a pending booking (bypassing creation conflict checks)
     * strictly for testing approval-time concurrency and conflict checks.
     */
    public AccommodationRequest createPendingBookingTestFixture(AccommodationRequestDTO dto, User user) {
        AccommodationRoom room = roomRepository.findByRoomId(dto.getRoomId())
                .orElseGet(() -> roomRepository.findAll().get(0));

        String dept = (dto.getFacultyOrGuestName() != null && !dto.getFacultyOrGuestName().isBlank())
                ? dto.getFacultyOrGuestName()
                : (user != null ? user.getDepartment() : "CSE");

        AccommodationRequest booking = AccommodationRequest.builder()
                .requestId(generateRequestId(user, dept))
                .department(dept)
                .facultyOrGuestName(dto.getFacultyOrGuestName() != null ? dto.getFacultyOrGuestName() : "Test Fixture Guest")
                .hostel(room.getHostel())
                .roomType(room.getRoomType())
                .roomId(room.getRoomId())
                .roomLocation(room.getLocation())
                .checkInDate(dto.getCheckInDate())
                .checkOutDate(dto.getCheckOutDate())
                .guestsCount(dto.getGuestsCount() != null ? dto.getGuestsCount() : 1)
                .purpose(dto.getPurpose() != null ? dto.getPurpose() : "Pending Fixture")
                .status("PENDING")
                .requestedBy(user != null ? user.getName() : "Admin")
                .statusHistory(new ArrayList<>(List.of(
                        AccommodationRequest.StatusHistoryEntry.builder()
                                .status("PENDING")
                                .actor("TestFixture")
                                .timestamp(LocalDateTime.now())
                                .comment("Direct pending test fixture creation")
                                .build()
                )))
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        return requestRepository.save(booking);
    }
}
