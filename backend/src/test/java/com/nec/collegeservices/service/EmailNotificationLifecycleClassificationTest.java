package com.nec.collegeservices.service;

import com.nec.collegeservices.model.Notification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class EmailNotificationLifecycleClassificationTest {

    private final EmailService emailService = new EmailService();

    @Test
    @DisplayName("Distinct lifecycle notifications for the same referenceId produce distinct event categories")
    void testLifecycleStagesDoNotCollideOnDeduplicationCategory() {
        List<String> titles = List.of(
                "Electrical Issue Reported",
                "Electrical Issue Assigned",
                "Electrical Issue Accepted",
                "Repair Work In Progress",
                "Electrical Issue Completed",
                "Electrical Issue Reopened",
                "PRE-EVENT Inspection Report Ready: Block 2 Seminar hall",
                "POST-EVENT Inspection Report Ready: Block 2 Seminar hall",
                "Stationery Ready for Collection",
                "Stationery Collected"
        );

        Set<String> categories = new HashSet<>();
        for (String t : titles) {
            Notification n = Notification.builder()
                    .title(t)
                    .message("Update for REQ-ELEC-0005")
                    .referenceId("REQ-ELEC-0005")
                    .build();
            String cat = emailService.classifyEvent(n);
            assertNotEquals("GENERAL_NOTIFICATION", cat, "Title should not collapse into GENERAL_NOTIFICATION: " + t);
            assertTrue(categories.add(cat), "Duplicate event category '" + cat + "' for title: " + t);
        }
        assertEquals(titles.size(), categories.size());
    }
}
