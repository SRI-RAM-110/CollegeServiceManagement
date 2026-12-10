package com.nec.collegeservices.service;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfTemplate;
import com.lowagie.text.pdf.PdfWriter;
import com.nec.collegeservices.model.AccommodationRequest;
import com.nec.collegeservices.model.MealRequest;
import com.nec.collegeservices.model.SeminarBooking;
import com.nec.collegeservices.model.SeminarEventInspection;
import com.nec.collegeservices.model.StationeryRequest;
import com.nec.collegeservices.model.TransportRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javax.imageio.ImageIO;

@Service
public class PdfGenerationService {

    private static final Logger logger = LoggerFactory.getLogger(PdfGenerationService.class);

    // Color Palette - Institutional Navy & Arctic Blue Glass
    private static final Color PRIMARY_NAVY = new Color(15, 30, 60);      // #0f1e3c
    private static final Color SECONDARY_BLUE = new Color(14, 116, 144);  // #0e7490
    private static final Color ACCENT_GREEN = new Color(22, 101, 52);     // #166534
    private static final Color BG_HEADER = new Color(241, 245, 249);      // #f1f5f9
    private static final Color BG_SECTION = new Color(248, 250, 252);     // #f8fafc
    private static final Color BORDER_GRAY = new Color(203, 213, 225);    // #cbd5e1
    private static final Color TEXT_DARK = new Color(30, 41, 59);         // #1e293b
    private static final Color TEXT_MUTED = new Color(100, 116, 139);     // #64748b

    // Standard Document Fonts
    private static final Font FONT_COLLEGE_NAME = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15, PRIMARY_NAVY);
    private static final Font FONT_COLLEGE_SUB = FontFactory.getFont(FontFactory.HELVETICA, 8.5f, TEXT_MUTED);
    private static final Font FONT_SYSTEM_NAME = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, SECONDARY_BLUE);
    private static final Font FONT_DOC_TITLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, PRIMARY_NAVY);
    private static final Font FONT_SECTION_HEADER = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);
    private static final Font FONT_LABEL = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, PRIMARY_NAVY);
    private static final Font FONT_VALUE = FontFactory.getFont(FontFactory.HELVETICA, 8.5f, TEXT_DARK);
    private static final Font FONT_STATUS_APPROVED = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9.5f, ACCENT_GREEN);
    private static final Font FONT_TABLE_HEADER = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, Color.WHITE);
    private static final Font FONT_FOOTER = FontFactory.getFont(FontFactory.HELVETICA, 7.5f, TEXT_MUTED);

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    public byte[] generateRequestPdf(UnifiedRequestService.UnifiedRequestItem item) {
        Document document = new Document(PageSize.A4, 36, 36, 40, 48); // margins: left, right, top, bottom
        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        try {
            PdfWriter writer = PdfWriter.getInstance(document, baos);
            HeaderFooterPageEvent event = new HeaderFooterPageEvent(item.getRequestId());
            writer.setPageEvent(event);

            document.open();

            // 1. College Header with Official Logo
            addCollegeHeader(document, item);

            // 2. Request Information Section
            addRequestInfoSection(document, item);

            // 3. Service Details Section (Specific to service)
            addServiceDetailsSection(document, item);

            // 4. Approval Information Section
            addApprovalSection(document, item);

            // 5. Verification Sign-off Box
            addSignaturesSection(document);

            document.close();
            return baos.toByteArray();
        } catch (Exception e) {
            logger.error("Failed to generate PDF for request: " + item.getRequestId(), e);
            throw new RuntimeException("Error generating official PDF document: " + e.getMessage(), e);
        }
    }

    private void addCollegeHeader(Document document, UnifiedRequestService.UnifiedRequestItem item) throws DocumentException {
        PdfPTable headerTable = new PdfPTable(2);
        headerTable.setWidthPercentage(100);
        headerTable.setWidths(new float[]{1.2f, 4.8f});
        headerTable.getDefaultCell().setBorder(Rectangle.NO_BORDER);

        // Logo Cell
        PdfPCell logoCell = new PdfPCell();
        logoCell.setBorder(Rectangle.NO_BORDER);
        logoCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        logoCell.setHorizontalAlignment(Element.ALIGN_CENTER);

        Image logo = loadCollegeLogo();
        if (logo != null) {
            logo.scaleToFit(85, 85);
            logoCell.addElement(logo);
        } else {
            Paragraph logoPlaceholder = new Paragraph("[ NEC LOGO ]", FONT_SYSTEM_NAME);
            logoPlaceholder.setAlignment(Element.ALIGN_CENTER);
            logoCell.addElement(logoPlaceholder);
        }
        headerTable.addCell(logoCell);

        // College & Document Details Cell
        PdfPCell textCell = new PdfPCell();
        textCell.setBorder(Rectangle.NO_BORDER);
        textCell.setVerticalAlignment(Element.ALIGN_MIDDLE);

        Paragraph collegeName = new Paragraph("NARASARAOPETA ENGINEERING COLLEGE", FONT_COLLEGE_NAME);
        collegeName.setSpacingAfter(1);
        textCell.addElement(collegeName);

        Paragraph collegeSub = new Paragraph("(Autonomous) • Approved by AICTE • Permanently Affiliated to JNTUK • Accredited by NAAC with 'A+' Grade", FONT_COLLEGE_SUB);
        collegeSub.setSpacingAfter(2);
        textCell.addElement(collegeSub);

        Paragraph systemTitle = new Paragraph("COLLEGE DEPARTMENT SERVICES MANAGEMENT SYSTEM", FONT_SYSTEM_NAME);
        systemTitle.setSpacingAfter(4);
        textCell.addElement(systemTitle);

        headerTable.addCell(textCell);
        document.add(headerTable);

        // Document Banner Bar
        PdfPTable banner = new PdfPTable(2);
        banner.setWidthPercentage(100);
        banner.setWidths(new float[]{3.5f, 1.5f});
        banner.setSpacingBefore(8);
        banner.setSpacingAfter(10);

        PdfPCell titleCell = new PdfPCell(new Phrase("SERVICE REQUEST DOCUMENT", FONT_DOC_TITLE));
        titleCell.setBackgroundColor(BG_HEADER);
        titleCell.setBorderColor(BORDER_GRAY);
        titleCell.setPadding(6);
        titleCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        banner.addCell(titleCell);

        String rawSt = item.getStatus() != null ? item.getStatus().toUpperCase() : "";
        boolean isApproved = "APPROVED".equals(rawSt) || "BOOKED".equals(rawSt) ||
                             "READY_FOR_COLLECTION".equals(rawSt) || "COLLECTED".equals(rawSt) ||
                             "AO_DIRECT_APPROVED".equals(rawSt) || "COMPLETED".equals(rawSt);
        boolean isRejected = "REJECTED".equals(rawSt) || "AO_REJECTED".equals(rawSt);
        boolean isCancelled = "CANCELLED".equals(rawSt) || "CANCELED".equals(rawSt);

        String statusText;
        Color statusBg;
        Color statusBorder;
        Color statusTextColor;

        if (isApproved) {
            statusText = "APPROVED";
            statusBg = new Color(240, 253, 244); // light green
            statusBorder = new Color(187, 247, 208);
            statusTextColor = ACCENT_GREEN;
        } else if (isRejected) {
            statusText = "REJECTED";
            statusBg = new Color(254, 242, 242); // light red
            statusBorder = new Color(254, 202, 202);
            statusTextColor = new Color(185, 28, 28);
        } else if (isCancelled) {
            statusText = "CANCELLED";
            statusBg = new Color(243, 244, 246); // light gray
            statusBorder = new Color(209, 213, 219);
            statusTextColor = new Color(107, 114, 128);
        } else {
            // When request has been successfully submitted and is awaiting approval
            statusText = "SUBMITTED";
            statusBg = new Color(254, 243, 199); // light amber
            statusBorder = new Color(253, 230, 138);
            statusTextColor = new Color(180, 83, 9);
        }

        Font fontStatus = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9.5f, statusTextColor);
        PdfPCell statusCell = new PdfPCell(new Phrase("STATUS: " + statusText, fontStatus));
        statusCell.setBackgroundColor(statusBg);
        statusCell.setBorderColor(statusBorder);
        statusCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        statusCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        statusCell.setPadding(6);
        banner.addCell(statusCell);

        document.add(banner);
    }

    private void addRequestInfoSection(Document document, UnifiedRequestService.UnifiedRequestItem item) throws DocumentException {
        addSectionHeader(document, "1. REQUEST INFORMATION");

        PdfPTable table = new PdfPTable(4);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{1.3f, 1.7f, 1.3f, 1.7f});
        table.setSpacingAfter(10);

        String submittedDate = item.getCreatedAt() != null ? item.getCreatedAt().format(DATE_FORMATTER) : formatCustomDate(item.getDate());

        addGridRow(table, "Request ID", item.getRequestId(), "Service Category", item.getService());
        addGridRow(table, "Department", item.getDepartment(), "Requested By", item.getRequestedBy() != null ? item.getRequestedBy() : item.getDepartment() + " Department");
        addGridRow(table, "Submitted Date", submittedDate, "Submission Status", "Submitted");

        document.add(table);
    }

    private void addServiceDetailsSection(Document document, UnifiedRequestService.UnifiedRequestItem item) throws DocumentException {
        String category = item.getServiceCategory() != null ? item.getServiceCategory().toUpperCase() : "";
        Object raw = item.getRawObject();

        addSectionHeader(document, "2. SERVICE DETAILS — " + item.getService().toUpperCase());

        if ("SEMINAR".equalsIgnoreCase(category) && raw instanceof SeminarBooking b) {
            renderSeminarDetails(document, b);
        } else if ("ACCOMMODATION".equalsIgnoreCase(category) && raw instanceof AccommodationRequest a) {
            renderAccommodationDetails(document, a);
        } else if ("TRANSPORT".equalsIgnoreCase(category) && raw instanceof TransportRequest t) {
            renderTransportDetails(document, t);
        } else if ("STATIONERY".equalsIgnoreCase(category) && raw instanceof StationeryRequest s) {
            renderStationeryDetails(document, s);
        } else if ("MEALS".equalsIgnoreCase(category) && raw instanceof MealRequest m) {
            renderMealsDetails(document, m);
        } else {
            // General Fallback
            PdfPTable table = new PdfPTable(2);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{1.5f, 4.5f});
            table.setSpacingAfter(10);

            addGridRow2Col(table, "Service Description", item.getDetails());
            addGridRow2Col(table, "Service Date", formatCustomDate(item.getDate()));
            document.add(table);
        }
    }

    private void renderSeminarDetails(Document document, SeminarBooking b) throws DocumentException {
        PdfPTable table = new PdfPTable(4);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{1.3f, 1.7f, 1.3f, 1.7f});
        table.setSpacingAfter(10);

        String slotText = formatSlot(b.getSlot());
        String bookingTypeDisplay = b.getBookingType() != null ? b.getBookingType().replace("_", "-") : "ONE-TIME";
        if (Boolean.TRUE.equals(b.getIsRecurring())) {
            bookingTypeDisplay = "RECURRING (WEEKLY)";
        }

        String locationStr = b.getHallLocation() != null && !b.getHallLocation().isBlank()
                ? b.getHallLocation()
                : (b.getHallId() != null ? b.getHallId() : "Campus");

        addGridRow(table, "Hall Name", b.getHallName(), "Hall Location", locationStr);
        addGridRow(table, "Hall ID", b.getHallId(), "Time Slot", slotText);
        addGridRow(table, "Booking Date", formatCustomDate(b.getDate()), "Expected Participants", String.valueOf(b.getExpectedParticipants() != null ? b.getExpectedParticipants() : "N/A"));
        addGridRow(table, "Booking Type", bookingTypeDisplay, "Service Status", b.getStatus());

        if (b.getSeriesId() != null || Boolean.TRUE.equals(b.getIsRecurring())) {
            String occStr = (b.getDates() != null && !b.getDates().isEmpty())
                    ? ("All " + b.getDates().size() + " Occurrences")
                    : (b.getOccurrenceIndex() != null && b.getTotalOccurrences() != null)
                    ? (b.getOccurrenceIndex() + " of " + b.getTotalOccurrences())
                    : "Series Booking";
            addGridRow(table, "Series ID", b.getSeriesId() != null ? b.getSeriesId() : "N/A", "Occurrence", occStr);

            String rangeStr = (b.getStartDate() != null && b.getEndDate() != null)
                    ? (formatCustomDate(b.getStartDate()) + " to " + formatCustomDate(b.getEndDate()))
                    : "N/A";
            String repeatDays = (b.getRecurrenceDays() != null && !b.getRecurrenceDays().isEmpty())
                    ? String.join(", ", b.getRecurrenceDays())
                    : "Weekly";
            addGridRow(table, "Date Range", rangeStr, "Repeat On", repeatDays);

            if (b.getDates() != null && !b.getDates().isEmpty()) {
                addGridRowSpan(table, "Scheduled Occurrence Dates", String.join(", ", b.getDates()));
            }
        }

        addGridRowSpan(table, "Event Title", b.getEventTitle());
        addGridRowSpan(table, "Purpose of Booking", b.getPurpose());
        addGridRowSpan(table, "Additional Requirements", b.getAdditionalRequirements() != null && !b.getAdditionalRequirements().isBlank() ? b.getAdditionalRequirements() : "None");

        if (b.getCancellationReason() != null && !b.getCancellationReason().isBlank()) {
            addGridRowSpan(table, "Cancellation Reason", b.getCancellationReason());
        }
        if (b.getRescheduleReason() != null && !b.getRescheduleReason().isBlank()) {
            addGridRowSpan(table, "Reschedule Reason", b.getRescheduleReason());
        }

        document.add(table);
    }

    private void renderAccommodationDetails(Document document, AccommodationRequest a) throws DocumentException {
        PdfPTable table = new PdfPTable(4);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{1.3f, 1.7f, 1.3f, 1.7f});
        table.setSpacingAfter(10);

        String roomLocation = a.getRoomLocation() != null && !a.getRoomLocation().isBlank()
                ? a.getRoomLocation()
                : a.getHostel();

        addGridRow(table, "Hostel", a.getHostel(), "Room Type", a.getRoomType());
        addGridRow(table, "Allocated Room", a.getRoomId() != null ? a.getRoomId() : "Pending Allocation", "Room Location", roomLocation);
        addGridRow(table, "Check-in Date", formatCustomDate(a.getCheckInDate()), "Check-out Date", formatCustomDate(a.getCheckOutDate()));
        addGridRow(table, "Faculty / Guest Name", a.getFacultyOrGuestName() != null ? a.getFacultyOrGuestName() : "Department Guest", "Number of Guests", String.valueOf(a.getGuestsCount() != null ? a.getGuestsCount() : "N/A"));
        addGridRow(table, "Booking Type", a.getBookingType() != null ? a.getBookingType().replace("_", "-") : "ONE-TIME", "Service Status", a.getStatus());
        addGridRowSpan(table, "Purpose of Stay", a.getPurpose());
        addGridRowSpan(table, "Additional Requirements", a.getAdditionalNotes() != null && !a.getAdditionalNotes().isBlank() ? a.getAdditionalNotes() : "None");

        if (a.getCancellationReason() != null && !a.getCancellationReason().isBlank()) {
            addGridRowSpan(table, "Cancellation Reason", a.getCancellationReason());
        }
        if (a.getRescheduleReason() != null && !a.getRescheduleReason().isBlank()) {
            String reschedInfo = a.getRescheduleReason();
            if (a.getOriginalRoomId() != null) {
                reschedInfo += " (Rescheduled from " + a.getOriginalRoomId() + " [" + formatCustomDate(a.getOriginalCheckInDate()) + " to " + formatCustomDate(a.getOriginalCheckOutDate()) + "])";
            }
            addGridRowSpan(table, "Reschedule Details", reschedInfo);
        }

        document.add(table);
    }

    private void renderTransportDetails(Document document, TransportRequest t) throws DocumentException {
        PdfPTable table = new PdfPTable(4);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{1.3f, 1.7f, 1.3f, 1.7f});
        table.setSpacingAfter(10);

        addGridRow(table, "Vehicle / Trip Type", t.getTripType(), "Trip Nature", t.isRoundTrip() ? "Round Trip (Two Way)" : "One Way Trip");
        addGridRow(table, "Trip Date", formatCustomDate(t.getTripDate()), "Departure Time", t.getDepartureTime());
        addGridRow(table, "Pickup Location", t.getPickupLocation(), "Return Time", t.getReturnTime() != null ? t.getReturnTime() : "N/A");
        addGridRow(table, "Destination", t.getDestination(), "Passenger Count", String.valueOf(t.getExpectedPassengers() != null ? t.getExpectedPassengers() : "N/A"));
        addGridRow(table, "Allocated Vehicle", t.getVehicleName() != null ? t.getVehicleName() : "To be assigned by Transport Admin", "Vehicle ID", t.getVehicleId() != null ? t.getVehicleId() : "N/A");
        addGridRowSpan(table, "Purpose of Travel", t.getPurpose());
        addGridRowSpan(table, "Special Requirements", t.getAdditionalNotes() != null && !t.getAdditionalNotes().isBlank() ? t.getAdditionalNotes() : "None");

        document.add(table);
    }

    private void renderStationeryDetails(Document document, StationeryRequest s) throws DocumentException {
        // 1. Context details
        PdfPTable infoTable = new PdfPTable(2);
        infoTable.setWidthPercentage(100);
        infoTable.setWidths(new float[]{1.3f, 4.7f});
        infoTable.setSpacingAfter(8);

        addGridRow2Col(infoTable, "Purpose of Request", s.getPurpose());
        addGridRow2Col(infoTable, "Special Notes / Instructions", s.getAdditionalNotes() != null && !s.getAdditionalNotes().isBlank() ? s.getAdditionalNotes() : "None");
        document.add(infoTable);

        // 2. Table of Requested Items (STRICTLY NO INVENTORY OR STOCK DATA)
        Paragraph itemTableTitle = new Paragraph("REQUESTED STATIONERY ITEMS", FONT_LABEL);
        itemTableTitle.setSpacingBefore(4);
        itemTableTitle.setSpacingAfter(4);
        document.add(itemTableTitle);

        PdfPTable itemTable = new PdfPTable(4);
        itemTable.setWidthPercentage(100);
        itemTable.setWidths(new float[]{0.8f, 3.2f, 1.5f, 1.2f});
        itemTable.setSpacingAfter(10);

        // Header
        addTableHeaderCell(itemTable, "S.No.");
        addTableHeaderCell(itemTable, "Item Name");
        addTableHeaderCell(itemTable, "Requested Quantity");
        addTableHeaderCell(itemTable, "Unit");

        List<StationeryRequest.RequestedItem> items = s.getItemsRequested();
        if (items != null && !items.isEmpty()) {
            int idx = 1;
            for (StationeryRequest.RequestedItem item : items) {
                Color rowBg = (idx % 2 == 1) ? Color.WHITE : BG_SECTION;
                addItemTableCell(itemTable, String.valueOf(idx++), rowBg, Element.ALIGN_CENTER);
                addItemTableCell(itemTable, item.getName(), rowBg, Element.ALIGN_LEFT);
                addItemTableCell(itemTable, String.valueOf(item.getQuantity()), rowBg, Element.ALIGN_CENTER);
                addItemTableCell(itemTable, item.getUnit() != null ? item.getUnit() : "pcs", rowBg, Element.ALIGN_CENTER);
            }
        } else {
            PdfPCell emptyCell = new PdfPCell(new Phrase("No items recorded in this request", FONT_VALUE));
            emptyCell.setColspan(4);
            emptyCell.setPadding(8);
            emptyCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            itemTable.addCell(emptyCell);
        }

        document.add(itemTable);
    }

    private void renderMealsDetails(Document document, MealRequest m) throws DocumentException {
        PdfPTable table = new PdfPTable(4);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{1.3f, 1.7f, 1.3f, 1.7f});
        table.setSpacingAfter(8);

        String mealTypesStr = m.getMealTypes() != null ? String.join(", ", m.getMealTypes()) : "N/A";
        addGridRow(table, "Event / Occasion", m.getEventTitle(), "Event Date", formatCustomDate(m.getDate()));
        addGridRow(table, "Venue / Location", m.getVenue(), "Total Guest Count", String.valueOf(m.getTotalGuests() != null ? m.getTotalGuests() : "N/A"));
        if (m.getServiceTime() != null && !m.getServiceTime().isBlank()) {
            addGridRow(table, "Selected Meal Types", mealTypesStr, "Service Time", m.getServiceTime());
        } else {
            addGridRow(table, "Selected Meal Types", mealTypesStr, "Service Status", m.getStatus());
        }
        addGridRowSpan(table, "Dietary Requirements", m.getSpecialRequirements() != null && !m.getSpecialRequirements().isBlank() ? m.getSpecialRequirements() : "Standard catering required");
        addGridRowSpan(table, "Additional Instructions", m.getAdditionalNotes() != null && !m.getAdditionalNotes().isBlank() ? m.getAdditionalNotes() : "None");

        document.add(table);

        // Itemized Schedule if available
        if (m.getMealItems() != null && !m.getMealItems().isEmpty()) {
            Paragraph scheduleTitle = new Paragraph("MEAL SCHEDULE & MENU BREAKDOWN", FONT_LABEL);
            scheduleTitle.setSpacingBefore(4);
            scheduleTitle.setSpacingAfter(4);
            document.add(scheduleTitle);

            PdfPTable scheduleTable = new PdfPTable(5);
            scheduleTable.setWidthPercentage(100);
            scheduleTable.setWidths(new float[]{0.8f, 1.6f, 1.2f, 1.4f, 2.5f});
            scheduleTable.setSpacingAfter(10);

            addTableHeaderCell(scheduleTable, "S.No.");
            addTableHeaderCell(scheduleTable, "Meal Type");
            addTableHeaderCell(scheduleTable, "Guests");
            addTableHeaderCell(scheduleTable, "Service / Time");
            addTableHeaderCell(scheduleTable, "Menu / Items Description");

            int idx = 1;
            for (MealRequest.MealItemDetail detail : m.getMealItems()) {
                Color rowBg = (idx % 2 == 1) ? Color.WHITE : BG_SECTION;
                addItemTableCell(scheduleTable, String.valueOf(idx++), rowBg, Element.ALIGN_CENTER);
                addItemTableCell(scheduleTable, detail.getMealType(), rowBg, Element.ALIGN_LEFT);
                addItemTableCell(scheduleTable, String.valueOf(detail.getGuestCount() != null ? detail.getGuestCount() : m.getTotalGuests()), rowBg, Element.ALIGN_CENTER);
                String displayTime = detail.getPreferredTime() != null ? detail.getPreferredTime() : (m.getServiceTime() != null ? m.getServiceTime() : "Scheduled");
                addItemTableCell(scheduleTable, displayTime, rowBg, Element.ALIGN_CENTER);
                addItemTableCell(scheduleTable, detail.getDescription() != null ? detail.getDescription() : "Standard College Menu", rowBg, Element.ALIGN_LEFT);
            }
            document.add(scheduleTable);
        }
    }

    private void addApprovalSection(Document document, UnifiedRequestService.UnifiedRequestItem item) throws DocumentException {
        addSectionHeader(document, "3. OFFICIAL APPROVAL & AUTHORIZATION");

        PdfPTable table = new PdfPTable(4);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{1.3f, 1.7f, 1.3f, 1.7f});
        table.setSpacingAfter(10);

        String rawSt = item.getStatus() != null ? item.getStatus().toUpperCase() : "";
        boolean isApproved = "APPROVED".equals(rawSt) || "BOOKED".equals(rawSt) ||
                             "READY_FOR_COLLECTION".equals(rawSt) || "COLLECTED".equals(rawSt) ||
                             "AO_DIRECT_APPROVED".equals(rawSt) || "COMPLETED".equals(rawSt);
        boolean isRejected = "REJECTED".equals(rawSt) || "AO_REJECTED".equals(rawSt);
        boolean isCancelled = "CANCELLED".equals(rawSt) || "CANCELED".equals(rawSt);

        String approvalStatusDisplay = isApproved ? (item.getStatus() != null ? item.getStatus().toUpperCase() : "APPROVED")
                : (isRejected ? "REJECTED" : (isCancelled ? "CANCELLED" : "PENDING APPROVAL"));

        String approver = item.getApprovedBy();
        if (approver == null || approver.isBlank()) {
            approver = isApproved ? determineDefaultApprover(item.getServiceCategory()) : "Pending Review";
        }

        String approvalDate;
        if (item.getApprovedAt() != null) {
            approvalDate = item.getApprovedAt().format(DATE_TIME_FORMATTER);
        } else if (isApproved && item.getCreatedAt() != null) {
            approvalDate = item.getCreatedAt().format(DATE_TIME_FORMATTER);
        } else if (isApproved) {
            approvalDate = LocalDateTime.now().format(DATE_TIME_FORMATTER);
        } else {
            approvalDate = "Pending Approval";
        }

        String remarks = item.getAdminRemarks();
        if (remarks == null || remarks.isBlank()) {
            remarks = isApproved
                    ? "Approved as requested. Authorized for official service delivery."
                    : (isRejected ? "Request rejected by administrator." : (isCancelled ? "Request cancelled." : "Awaiting administrative review and approval."));
        }

        addGridRow(table, "Approval Status", approvalStatusDisplay, "Approved By", approver);
        addGridRow(table, "Approved Date & Time", approvalDate, "Authority Level", "Institutional Administrator");
        addGridRowSpan(table, "Administrator Remarks", remarks);

        document.add(table);
    }

    private void addSignaturesSection(Document document) throws DocumentException {
        PdfPTable sigTable = new PdfPTable(2);
        sigTable.setWidthPercentage(100);
        sigTable.setWidths(new float[]{1f, 1f});
        sigTable.setSpacingBefore(18);
        sigTable.setKeepTogether(true);

        // Requester block
        PdfPCell leftCell = new PdfPCell();
        leftCell.setBorder(Rectangle.NO_BORDER);
        leftCell.setHorizontalAlignment(Element.ALIGN_LEFT);
        Paragraph leftSign = new Paragraph("\n\n___________________________________\nDepartment In-Charge / Requester\nNarasaraopeta Engineering College", FONT_VALUE);
        leftCell.addElement(leftSign);
        sigTable.addCell(leftCell);

        // Admin block
        PdfPCell rightCell = new PdfPCell();
        rightCell.setBorder(Rectangle.NO_BORDER);
        rightCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        Paragraph rightSign = new Paragraph("\n\n___________________________________\nAdministrative Officer / Authorised Signatory\nNarasaraopeta Engineering College", FONT_VALUE);
        rightSign.setAlignment(Element.ALIGN_RIGHT);
        rightCell.addElement(rightSign);
        sigTable.addCell(rightCell);

        document.add(sigTable);
    }

    // Helper: Section Banner
    private void addSectionHeader(Document document, String title) throws DocumentException {
        PdfPTable sectionTable = new PdfPTable(1);
        sectionTable.setWidthPercentage(100);
        sectionTable.setSpacingBefore(4);
        sectionTable.setSpacingAfter(4);

        PdfPCell cell = new PdfPCell(new Phrase(title, FONT_SECTION_HEADER));
        cell.setBackgroundColor(PRIMARY_NAVY);
        cell.setPaddingTop(4);
        cell.setPaddingBottom(4);
        cell.setPaddingLeft(6);
        cell.setBorder(Rectangle.NO_BORDER);
        sectionTable.addCell(cell);

        document.add(sectionTable);
    }

    // Helper: 4-column key-value row
    private void addGridRow(PdfPTable table, String label1, String value1, String label2, String value2) {
        PdfPCell c1 = new PdfPCell(new Phrase(label1, FONT_LABEL));
        c1.setBackgroundColor(BG_HEADER);
        c1.setBorderColor(BORDER_GRAY);
        c1.setPadding(4);
        table.addCell(c1);

        PdfPCell c2 = new PdfPCell(new Phrase(value1 != null ? value1 : "—", FONT_VALUE));
        c2.setBorderColor(BORDER_GRAY);
        c2.setPadding(4);
        table.addCell(c2);

        PdfPCell c3 = new PdfPCell(new Phrase(label2, FONT_LABEL));
        c3.setBackgroundColor(BG_HEADER);
        c3.setBorderColor(BORDER_GRAY);
        c3.setPadding(4);
        table.addCell(c3);

        PdfPCell c4 = new PdfPCell(new Phrase(value2 != null ? value2 : "—", FONT_VALUE));
        c4.setBorderColor(BORDER_GRAY);
        c4.setPadding(4);
        table.addCell(c4);
    }

    // Helper: 2-column key-value row
    private void addGridRow2Col(PdfPTable table, String label, String value) {
        PdfPCell c1 = new PdfPCell(new Phrase(label, FONT_LABEL));
        c1.setBackgroundColor(BG_HEADER);
        c1.setBorderColor(BORDER_GRAY);
        c1.setPadding(4);
        table.addCell(c1);

        PdfPCell c2 = new PdfPCell(new Phrase(value != null && !value.isBlank() ? value : "—", FONT_VALUE));
        c2.setBorderColor(BORDER_GRAY);
        c2.setPadding(4);
        table.addCell(c2);
    }

    // Helper: Row spanning full width
    private void addGridRowSpan(PdfPTable table, String label, String value) {
        PdfPCell c1 = new PdfPCell(new Phrase(label, FONT_LABEL));
        c1.setBackgroundColor(BG_HEADER);
        c1.setBorderColor(BORDER_GRAY);
        c1.setPadding(4);
        table.addCell(c1);

        PdfPCell c2 = new PdfPCell(new Phrase(value != null && !value.isBlank() ? value : "—", FONT_VALUE));
        c2.setColspan(3);
        c2.setBorderColor(BORDER_GRAY);
        c2.setPadding(4);
        table.addCell(c2);
    }

    private void addTableHeaderCell(PdfPTable table, String title) {
        PdfPCell cell = new PdfPCell(new Phrase(title, FONT_TABLE_HEADER));
        cell.setBackgroundColor(SECONDARY_BLUE);
        cell.setBorderColor(SECONDARY_BLUE);
        cell.setPadding(5);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        table.addCell(cell);
    }

    private void addItemTableCell(PdfPTable table, String text, Color bg, int alignment) {
        PdfPCell cell = new PdfPCell(new Phrase(text != null ? text : "—", FONT_VALUE));
        cell.setBackgroundColor(bg);
        cell.setBorderColor(BORDER_GRAY);
        cell.setPadding(4);
        cell.setHorizontalAlignment(alignment);
        table.addCell(cell);
    }

    private String formatCustomDate(String d) {
        if (d == null || d.isBlank()) return "—";
        try {
            if (d.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
                String[] parts = d.split("-");
                return parts[2] + "-" + parts[1] + "-" + parts[0];
            }
        } catch (Exception ignored) {}
        return d;
    }

    private String formatSlot(String slot) {
        if (slot == null) return "—";
        return switch (slot.toUpperCase()) {
            case "FORENOON" -> "FORENOON (09:00 AM - 12:00 PM)";
            case "AFTERNOON" -> "AFTERNOON (01:00 PM - 04:00 PM)";
            case "FULL_DAY" -> "FULL DAY (09:00 AM - 04:00 PM)";
            default -> slot;
        };
    }

    private String determineDefaultApprover(String serviceCategory) {
        if (serviceCategory == null) return "Administrative Office";
        return switch (serviceCategory.toUpperCase()) {
            case "SEMINAR" -> "Seminar Hall Admin";
            case "ACCOMMODATION" -> "Accommodation Admin";
            case "TRANSPORT" -> "Transport Admin";
            case "STATIONERY" -> "Stationery Admin";
            case "MEALS" -> "Snacks & Meals Admin";
            default -> "Administrative Office";
        };
    }

    private static byte[] cachedLogoPngBytes = null;

    private Image loadCollegeLogo() {
        if (cachedLogoPngBytes != null) {
            try {
                return Image.getInstance(cachedLogoPngBytes);
            } catch (Exception ignored) {}
        }

        try {
            byte[] rawBytes = null;

            // 1. Try Classpath
            ClassPathResource res = new ClassPathResource("NEClogo.png");
            if (res.exists()) {
                try (InputStream is = res.getInputStream()) {
                    rawBytes = is.readAllBytes();
                }
            }

            // 2. Fallback to filesystem
            if (rawBytes == null || rawBytes.length == 0) {
                Path directPath = Paths.get("src/main/resources/NEClogo.png");
                if (Files.exists(directPath)) {
                    rawBytes = Files.readAllBytes(directPath);
                } else {
                    Path rootPath = Paths.get("../NEClogo.png");
                    if (Files.exists(rootPath)) {
                        rawBytes = Files.readAllBytes(rootPath);
                    }
                }
            }

            if (rawBytes != null && rawBytes.length > 0) {
                // Try direct OpenPDF Image instantiation
                try {
                    Image directImg = Image.getInstance(rawBytes);
                    cachedLogoPngBytes = rawBytes;
                    return directImg;
                } catch (Exception notDirectlySupported) {
                    // Raw bytes are WebP; decode using ImageIO (supported via TwelveMonkeys ImageIO-WebP)
                    BufferedImage bi = ImageIO.read(new ByteArrayInputStream(rawBytes));
                    if (bi != null) {
                        ByteArrayOutputStream pngOut = new ByteArrayOutputStream();
                        ImageIO.write(bi, "png", pngOut);
                        cachedLogoPngBytes = pngOut.toByteArray();
                        return Image.getInstance(cachedLogoPngBytes);
                    }
                }
            }
        } catch (Exception e) {
            logger.warn("Could not load NEClogo.png: " + e.getMessage());
        }
        return null;
    }

    // =========================================================================
    // SEMINAR EVENT INSPECTION REPORT (PRE-EVENT & POST-EVENT AUDIT)
    // =========================================================================

    public byte[] generateInspectionReportPdf(SeminarEventInspection inspection) {
        return generateInspectionReportPdf(inspection, "ALL");
    }

    public byte[] generateInspectionReportPdf(SeminarEventInspection inspection, String stage) {
        String normalizedStage = (stage == null || stage.isBlank()) ? "ALL" : stage.trim().toUpperCase();
        Document document = new Document(PageSize.A4, 36, 36, 40, 48);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        try {
            PdfWriter writer = PdfWriter.getInstance(document, baos);
            HeaderFooterPageEvent event = new HeaderFooterPageEvent(inspection.getBookingId());
            writer.setPageEvent(event);

            document.open();

            // 1. College Header
            addInspectionHeader(document, inspection, normalizedStage);

            // 2. Section A: Event Information
            addInspectionEventInfo(document, inspection);

            if ("PRE_EVENT".equals(normalizedStage)) {
                addPreEventInspectionSection(document, inspection);
                addIssuesAndMaintenanceSection(document, inspection);
            } else if ("POST_EVENT".equals(normalizedStage)) {
                addPostEventInspectionSection(document, inspection);
                addIssuesAndMaintenanceSection(document, inspection);
                addFinalSummarySection(document, inspection);
            } else {
                // 3. Section B: Pre-Event Inspection
                addPreEventInspectionSection(document, inspection);

                // 4. Section C: Post-Event Inspection
                addPostEventInspectionSection(document, inspection);

                // 5. Section D: Issues & Maintenance
                addIssuesAndMaintenanceSection(document, inspection);

                // 6. Section E: Final Event Summary
                addFinalSummarySection(document, inspection);
            }

            // 7. Signatures
            addInspectionSignaturesSection(document);

            document.close();
            return baos.toByteArray();
        } catch (Exception e) {
            logger.error("Failed to generate inspection report PDF for booking: " + inspection.getBookingId(), e);
            throw new RuntimeException("Error generating official inspection PDF: " + e.getMessage(), e);
        }
    }

    private void addInspectionHeader(Document document, SeminarEventInspection inspection, String stage) throws DocumentException {
        PdfPTable headerTable = new PdfPTable(2);
        headerTable.setWidthPercentage(100);
        headerTable.setWidths(new float[]{1.2f, 4.8f});
        headerTable.getDefaultCell().setBorder(Rectangle.NO_BORDER);

        PdfPCell logoCell = new PdfPCell();
        logoCell.setBorder(Rectangle.NO_BORDER);
        logoCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        logoCell.setHorizontalAlignment(Element.ALIGN_CENTER);

        Image logo = loadCollegeLogo();
        if (logo != null) {
            logo.scaleToFit(85, 85);
            logoCell.addElement(logo);
        } else {
            Paragraph logoPlaceholder = new Paragraph("[ NEC LOGO ]", FONT_SYSTEM_NAME);
            logoPlaceholder.setAlignment(Element.ALIGN_CENTER);
            logoCell.addElement(logoPlaceholder);
        }
        headerTable.addCell(logoCell);

        PdfPCell textCell = new PdfPCell();
        textCell.setBorder(Rectangle.NO_BORDER);
        textCell.setVerticalAlignment(Element.ALIGN_MIDDLE);

        Paragraph collegeName = new Paragraph("NARASARAOPETA ENGINEERING COLLEGE", FONT_COLLEGE_NAME);
        collegeName.setSpacingAfter(1);
        textCell.addElement(collegeName);

        Paragraph collegeSub = new Paragraph("(Autonomous) • Approved by AICTE • Permanently Affiliated to JNTUK • Accredited by NAAC with 'A+' Grade", FONT_COLLEGE_SUB);
        collegeSub.setSpacingAfter(2);
        textCell.addElement(collegeSub);

        Paragraph systemTitle = new Paragraph("COLLEGE DEPARTMENT SERVICES MANAGEMENT SYSTEM", FONT_SYSTEM_NAME);
        systemTitle.setSpacingAfter(4);
        textCell.addElement(systemTitle);

        headerTable.addCell(textCell);
        document.add(headerTable);

        // Document Banner Bar
        PdfPTable banner = new PdfPTable(2);
        banner.setWidthPercentage(100);
        banner.setWidths(new float[]{3.6f, 1.4f});
        banner.setSpacingBefore(8);
        banner.setSpacingAfter(10);

        String bannerTitle = "PRE_EVENT".equals(stage)
                ? "NEC - PRE-EVENT SEMINAR INSPECTION REPORT"
                : ("POST_EVENT".equals(stage)
                    ? "NEC - POST-EVENT SEMINAR INSPECTION REPORT"
                    : "NEC - SEMINAR EVENT INSPECTION REPORT");
        PdfPCell titleCell = new PdfPCell(new Phrase(bannerTitle, FONT_DOC_TITLE));
        titleCell.setBackgroundColor(BG_HEADER);
        titleCell.setBorderColor(BORDER_GRAY);
        titleCell.setPadding(6);
        titleCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        banner.addCell(titleCell);

        String statusText = inspection.getOverallStatus() != null ? inspection.getOverallStatus().toUpperCase() : "COMPLETED";
        Color statusBg = "COMPLETED".equals(statusText) ? new Color(240, 253, 244) : new Color(254, 243, 199);
        Color statusBorder = "COMPLETED".equals(statusText) ? new Color(187, 247, 208) : new Color(253, 230, 138);
        Color statusTextColor = "COMPLETED".equals(statusText) ? ACCENT_GREEN : new Color(180, 83, 9);

        Font fontStatus = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9.5f, statusTextColor);
        PdfPCell statusCell = new PdfPCell(new Phrase("STATUS: " + statusText, fontStatus));
        statusCell.setBackgroundColor(statusBg);
        statusCell.setBorderColor(statusBorder);
        statusCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        statusCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        statusCell.setPadding(6);
        banner.addCell(statusCell);

        document.add(banner);
    }

    private void addInspectionEventInfo(Document document, SeminarEventInspection inspection) throws DocumentException {
        addSectionHeader(document, "A. EVENT INFORMATION");

        PdfPTable table = new PdfPTable(4);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{1.3f, 1.7f, 1.3f, 1.7f});
        table.setSpacingAfter(10);

        String occDate = inspection.getOccurrenceDate() != null ? inspection.getOccurrenceDate() : "—";
        String occIndex = inspection.getOccurrenceIndex() != null ? " (Session #" + inspection.getOccurrenceIndex() + ")" : "";

        addGridRow(table, "Event Title", inspection.getEventTitle(), "Booking ID", inspection.getBookingId() + occIndex);
        addGridRow(table, "Event Date", occDate, "Session / Slot", formatSlot(inspection.getSlot()));
        addGridRow(table, "Seminar Hall", inspection.getHallName(), "Location", inspection.getHallLocation());
        addGridRow(table, "Department", inspection.getDepartment(), "Booked By", inspection.getRequestedBy() != null ? inspection.getRequestedBy() : "—");
        addGridRow(table, "Coordinator", inspection.getCoordinatorName() != null ? inspection.getCoordinatorName() : "—",
                "Assigned Technician", inspection.getTechnicianName() != null ? inspection.getTechnicianName() : "—");
        addGridRowSpan(table, "Event Purpose", inspection.getPurpose() != null && !inspection.getPurpose().isBlank() ? inspection.getPurpose() : "Institutional Academic Event");

        document.add(table);
    }

    private void addPreEventInspectionSection(Document document, SeminarEventInspection inspection) throws DocumentException {
        addSectionHeader(document, "B. PRE-EVENT INSPECTION (VERIFIED BEFORE EVENT)");

        SeminarEventInspection.InspectionChecklist pre = inspection.getPreEventInspection();
        PdfPTable metaTable = new PdfPTable(4);
        metaTable.setWidthPercentage(100);
        metaTable.setWidths(new float[]{1.3f, 1.7f, 1.3f, 1.7f});
        metaTable.setSpacingAfter(4);

        String inspectTime = pre != null && pre.getInspectedAt() != null ? pre.getInspectedAt().format(DATE_TIME_FORMATTER) : "—";
        String inspector = pre != null && pre.getInspectedByName() != null ? pre.getInspectedByName() : (inspection.getTechnicianName() != null ? inspection.getTechnicianName() : "—");

        addGridRow(metaTable, "Technician", inspector, "Inspection Time", inspectTime);
        addGridRow(metaTable, "Pre-Event Status", inspection.getPreEventStatus(), "Issues Found", Boolean.TRUE.equals(pre != null ? pre.getIssuesIdentified() : false) ? "Yes (Defects Noted)" : "None (All Satisfactory)");
        document.add(metaTable);

        // Checklist Table
        renderChecklistItemsTable(document, pre != null ? pre.getItems() : null);

        if (pre != null && pre.getOverallNotes() != null && !pre.getOverallNotes().isBlank()) {
            PdfPTable notesTable = new PdfPTable(1);
            notesTable.setWidthPercentage(100);
            notesTable.setSpacingAfter(8);
            PdfPCell c = new PdfPCell(new Phrase("Pre-Event Technician Notes: " + pre.getOverallNotes(), FONT_VALUE));
            c.setBackgroundColor(BG_SECTION);
            c.setBorderColor(BORDER_GRAY);
            c.setPadding(4);
            notesTable.addCell(c);
            document.add(notesTable);
        }
    }

    private void addPostEventInspectionSection(Document document, SeminarEventInspection inspection) throws DocumentException {
        addSectionHeader(document, "C. POST-EVENT INSPECTION (VERIFIED AFTER EVENT CONCLUDED)");

        SeminarEventInspection.InspectionChecklist post = inspection.getPostEventInspection();
        PdfPTable metaTable = new PdfPTable(4);
        metaTable.setWidthPercentage(100);
        metaTable.setWidths(new float[]{1.3f, 1.7f, 1.3f, 1.7f});
        metaTable.setSpacingAfter(4);

        String inspectTime = post != null && post.getInspectedAt() != null ? post.getInspectedAt().format(DATE_TIME_FORMATTER) : "—";
        String inspector = post != null && post.getInspectedByName() != null ? post.getInspectedByName() : (inspection.getTechnicianName() != null ? inspection.getTechnicianName() : "—");

        addGridRow(metaTable, "Technician", inspector, "Inspection Time", inspectTime);
        addGridRow(metaTable, "Post-Event Status", inspection.getPostEventStatus(), "Damages / Defects", Boolean.TRUE.equals(post != null ? post.getIssuesIdentified() : false) ? "Yes (Issues Noted)" : "None (All Normal)");
        document.add(metaTable);

        // Checklist Table
        renderChecklistItemsTable(document, post != null ? post.getItems() : null);

        if (post != null && post.getOverallNotes() != null && !post.getOverallNotes().isBlank()) {
            PdfPTable notesTable = new PdfPTable(1);
            notesTable.setWidthPercentage(100);
            notesTable.setSpacingAfter(8);
            PdfPCell c = new PdfPCell(new Phrase("Post-Event Technician Notes: " + post.getOverallNotes(), FONT_VALUE));
            c.setBackgroundColor(BG_SECTION);
            c.setBorderColor(BORDER_GRAY);
            c.setPadding(4);
            notesTable.addCell(c);
            document.add(notesTable);
        }
    }

    private void renderChecklistItemsTable(Document document, List<SeminarEventInspection.InspectionItem> items) throws DocumentException {
        PdfPTable table = new PdfPTable(4);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{1.5f, 2.3f, 1.2f, 2.0f});
        table.setSpacingAfter(6);

        // Header Row
        String[] headers = {"Category", "Inspection Item", "Condition / Status", "Technician Remarks"};
        for (String h : headers) {
            PdfPCell hc = new PdfPCell(new Phrase(h, FONT_TABLE_HEADER));
            hc.setBackgroundColor(SECONDARY_BLUE);
            hc.setBorderColor(BORDER_GRAY);
            hc.setPadding(4);
            table.addCell(hc);
        }

        if (items == null || items.isEmpty()) {
            PdfPCell empty = new PdfPCell(new Phrase("No checklist items recorded", FONT_VALUE));
            empty.setColspan(4);
            empty.setPadding(6);
            empty.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(empty);
            document.add(table);
            return;
        }

        for (SeminarEventInspection.InspectionItem item : items) {
            PdfPCell catCell = new PdfPCell(new Phrase(item.getCategory() != null ? item.getCategory() : "General", FONT_LABEL));
            catCell.setBackgroundColor(BG_SECTION);
            catCell.setBorderColor(BORDER_GRAY);
            catCell.setPadding(3);
            table.addCell(catCell);

            PdfPCell nameCell = new PdfPCell(new Phrase(item.getName() != null ? item.getName() : item.getKey(), FONT_VALUE));
            nameCell.setBorderColor(BORDER_GRAY);
            nameCell.setPadding(3);
            table.addCell(nameCell);

            String cond = item.getCondition() != null ? item.getCondition().toUpperCase() : "WORKING";
            String condDisplay;
            Color condColor;
            if ("NOT_WORKING".equals(cond)) {
                condDisplay = "Not Working";
                condColor = new Color(185, 28, 28);
            } else if ("NOT_AVAILABLE".equals(cond)) {
                condDisplay = "Not Available";
                condColor = new Color(180, 83, 9);
            } else if ("NOT_APPLICABLE".equals(cond)) {
                condDisplay = "Not Applicable";
                condColor = TEXT_MUTED;
            } else {
                condDisplay = "Satisfactory";
                condColor = ACCENT_GREEN;
            }

            Font condFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, condColor);
            PdfPCell statusCell = new PdfPCell(new Phrase(condDisplay, condFont));
            statusCell.setBorderColor(BORDER_GRAY);
            statusCell.setPadding(3);
            table.addCell(statusCell);

            String remarks = item.getRemarks() != null && !item.getRemarks().isBlank() ? item.getRemarks() : "—";
            PdfPCell remCell = new PdfPCell(new Phrase(remarks, FONT_VALUE));
            remCell.setBorderColor(BORDER_GRAY);
            remCell.setPadding(3);
            table.addCell(remCell);
        }

        document.add(table);
    }

    private void addIssuesAndMaintenanceSection(Document document, SeminarEventInspection inspection) throws DocumentException {
        addSectionHeader(document, "D. ISSUES AND MAINTENANCE ACTIONS");

        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{2.0f, 4.0f});
        table.setSpacingAfter(8);

        SeminarEventInspection.InspectionChecklist pre = inspection.getPreEventInspection();
        SeminarEventInspection.InspectionChecklist post = inspection.getPostEventInspection();

        boolean hasPreMaintenance = pre != null && pre.getMaintenanceRequestId() != null && !pre.getMaintenanceRequestId().isBlank();
        boolean hasPostMaintenance = post != null && post.getMaintenanceRequestId() != null && !post.getMaintenanceRequestId().isBlank();

        String preMaintenanceVal = hasPreMaintenance
                ? "Ticket ID: " + pre.getMaintenanceRequestId() + (pre.getMaintenanceNotes() != null ? " — " + pre.getMaintenanceNotes() : "")
                : "No maintenance action required prior to event.";
        addGridRow2Col(table, "Pre-Event Maintenance", preMaintenanceVal);

        String postMaintenanceVal = hasPostMaintenance
                ? "Ticket ID: " + post.getMaintenanceRequestId() + (post.getMaintenanceNotes() != null ? " — " + post.getMaintenanceNotes() : "")
                : "No maintenance action or repair required after event.";
        addGridRow2Col(table, "Post-Event Maintenance", postMaintenanceVal);

        document.add(table);
    }

    private void addFinalSummarySection(Document document, SeminarEventInspection inspection) throws DocumentException {
        addSectionHeader(document, "E. FINAL EVENT SUMMARY AND OPERATIONAL READINESS");

        PdfPTable table = new PdfPTable(4);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{1.3f, 1.7f, 1.3f, 1.7f});
        table.setSpacingAfter(10);

        SeminarEventInspection.FinalSummary summary = inspection.getFinalSummary();
        String conducted = summary != null && Boolean.FALSE.equals(summary.getEventConducted()) ? "No" : "Yes (Successfully Conducted)";
        String damage = summary != null && Boolean.TRUE.equals(summary.getDamageIdentified()) ? "Yes (Defects Reported)" : "None";

        addGridRow(table, "Event Conducted", conducted, "Damages / Loss", damage);
        addGridRow(table, "Pre-Event Readiness", "COMPLETED".equals(inspection.getPreEventStatus()) ? "Verified Satisfactory" : inspection.getPreEventStatus(),
                "Post-Event Handover", "COMPLETED".equals(inspection.getPostEventStatus()) ? "Secured & Cleared" : inspection.getPostEventStatus());

        String remarks = summary != null && summary.getTechnicianFinalRemarks() != null && !summary.getTechnicianFinalRemarks().isBlank()
                ? summary.getTechnicianFinalRemarks()
                : "Hall inspected, verified, and secured in ready condition for subsequent institutional activities.";
        addGridRowSpan(table, "Technician Final Remarks", remarks);

        document.add(table);
    }

    private void addInspectionSignaturesSection(Document document) throws DocumentException {
        PdfPTable sigTable = new PdfPTable(3);
        sigTable.setWidthPercentage(100);
        sigTable.setWidths(new float[]{1f, 1f, 1f});
        sigTable.setSpacingBefore(16);
        sigTable.setKeepTogether(true);

        // 1. Technician
        PdfPCell c1 = new PdfPCell();
        c1.setBorder(Rectangle.NO_BORDER);
        c1.setHorizontalAlignment(Element.ALIGN_LEFT);
        Paragraph s1 = new Paragraph("\n\n___________________________\nSeminar Equipment Technician\nInspected & Verified", FONT_VALUE);
        c1.addElement(s1);
        sigTable.addCell(c1);

        // 2. Coordinator
        PdfPCell c2 = new PdfPCell();
        c2.setBorder(Rectangle.NO_BORDER);
        c2.setHorizontalAlignment(Element.ALIGN_CENTER);
        Paragraph s2 = new Paragraph("\n\n___________________________\nSeminar Hall Coordinator\nReviewed & Accepted", FONT_VALUE);
        s2.setAlignment(Element.ALIGN_CENTER);
        c2.addElement(s2);
        sigTable.addCell(c2);

        // 3. AO / Authority
        PdfPCell c3 = new PdfPCell();
        c3.setBorder(Rectangle.NO_BORDER);
        c3.setHorizontalAlignment(Element.ALIGN_RIGHT);
        Paragraph s3 = new Paragraph("\n\n___________________________\nAdministrative Officer\nAuthorised Official Signatory", FONT_VALUE);
        s3.setAlignment(Element.ALIGN_RIGHT);
        c3.addElement(s3);
        sigTable.addCell(c3);

        document.add(sigTable);
    }

    // Page Event for Footer: "College Department Services Management System | Request ID: X | Generated On: ... | Page X of Y"
    private static class HeaderFooterPageEvent extends PdfPageEventHelper {
        private final String requestId;
        private PdfTemplate totalPagesTemplate;
        private BaseFont baseFont;

        public HeaderFooterPageEvent(String requestId) {
            this.requestId = requestId;
        }

        @Override
        public void onOpenDocument(PdfWriter writer, Document document) {
            try {
                totalPagesTemplate = writer.getDirectContent().createTemplate(30, 16);
                baseFont = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED);
            } catch (Exception e) {
                logger.warn("Error creating page event template: " + e.getMessage());
            }
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte cb = writer.getDirectContent();

            // Footer line
            cb.setColorStroke(BORDER_GRAY);
            cb.setLineWidth(0.5f);
            cb.moveTo(36, 32);
            cb.lineTo(document.getPageSize().getWidth() - 36, 32);
            cb.stroke();

            // Footer text
            String leftText = "College Department Services Management System • NEC";
            String centerText = "Request ID: " + (requestId != null ? requestId : "—");
            String genDate = LocalDateTime.now().format(DATE_TIME_FORMATTER);
            String pageText = "Generated: " + genDate + "   Page " + writer.getPageNumber() + " of ";

            ColumnText.showTextAligned(cb, Element.ALIGN_LEFT,
                    new Phrase(leftText, FONT_FOOTER), 36, 20, 0);

            ColumnText.showTextAligned(cb, Element.ALIGN_CENTER,
                    new Phrase(centerText, FONT_FOOTER), document.getPageSize().getWidth() / 2, 20, 0);

            float rightX = document.getPageSize().getWidth() - 36 - 15;
            ColumnText.showTextAligned(cb, Element.ALIGN_RIGHT,
                    new Phrase(pageText, FONT_FOOTER), rightX, 20, 0);

            // Append the template for total page count
            if (totalPagesTemplate != null) {
                cb.addTemplate(totalPagesTemplate, rightX, 20);
            }
        }

        @Override
        public void onCloseDocument(PdfWriter writer, Document document) {
            if (totalPagesTemplate != null && baseFont != null) {
                totalPagesTemplate.beginText();
                totalPagesTemplate.setFontAndSize(baseFont, 7.5f);
                totalPagesTemplate.setColorFill(TEXT_MUTED);
                totalPagesTemplate.setTextMatrix(0, 0);
                totalPagesTemplate.showText(String.valueOf(writer.getPageNumber() - 1));
                totalPagesTemplate.endText();
            }
        }
    }
}
