package com.mita.schedule.data.notification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ReminderIdsTest {

    @Test
    public void notificationIdIsStableForSameReminderId() {
        assertEquals(
                ReminderIds.notificationId("daily:1:2026-12-15"),
                ReminderIds.notificationId("daily:1:2026-12-15"));
    }

    @Test
    public void notificationIdDiffersAcrossReminderIds() {
        int daily = ReminderIds.notificationId("daily:1:2026-12-15");
        int nextDay = ReminderIds.notificationId("daily:1:2026-12-16");
        int override = ReminderIds.notificationId("override:1:2026-12-15");

        assertNotEquals(daily, nextDay);
        assertNotEquals(daily, override);
    }

    @Test
    public void notificationIdIsNonNegative31Bit() {
        String[] reminderIds = {
                "daily:1:2026-12-15",
                "daily:987654:2099-01-01",
                "override:42:2026-02-28"
        };
        for (String reminderId : reminderIds) {
            int notificationId = ReminderIds.notificationId(reminderId);
            assertTrue(notificationId >= 0);
            assertTrue(notificationId <= 0x7fffffff);
        }
    }

    @Test
    public void notificationIdRejectsNull() {
        assertThrows(NullPointerException.class, () -> ReminderIds.notificationId(null));
    }
}
