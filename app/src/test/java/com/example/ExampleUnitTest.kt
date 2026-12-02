package com.example

import com.example.domain.model.GymMember
import com.example.domain.model.GymWorkspace
import com.example.domain.model.ReminderTriggerType
import com.example.util.KolkataTime
import com.example.util.WhatsAppService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `kolkata time uses Asia Kolkata and computes plan expiry accurately`() {
        assertEquals("Asia/Kolkata", KolkataTime.ZONE.id)
        assertEquals("2026-03-03", KolkataTime.addDays("2026-02-01", 30))
        assertEquals("2026-05-02", KolkataTime.addDays("2026-02-01", 90))
        assertEquals(7L, KolkataTime.daysBetween("2026-06-01", "2026-06-08"))
    }

    @Test
    fun `expiry tracking flags 7 day window and already expired dates`() {
        val today = KolkataTime.todayIso()
        val inThreeDays = KolkataTime.addDays(today, 3)
        val inSevenDays = KolkataTime.addDays(today, 7)
        val inTenDays = KolkataTime.addDays(today, 10)
        val yesterday = KolkataTime.addDays(today, -1)

        assertTrue(KolkataTime.isExpiringWithin7Days(today))
        assertTrue(KolkataTime.isExpiringWithin7Days(inThreeDays))
        assertTrue(KolkataTime.isExpiringWithin7Days(inSevenDays))
        assertFalse(KolkataTime.isExpiringWithin7Days(inTenDays))
        assertTrue(KolkataTime.isExpired(yesterday))
        assertFalse(KolkataTime.isExpired(today))
    }

    @Test
    fun `inr currency formatter includes rupee symbol and indian grouping`() {
        val formatted = KolkataTime.formatInr(13500.0)
        assertTrue("Expected rupee symbol in $formatted", formatted.contains("₹"))
        assertTrue("Expected 13,500 in $formatted", formatted.contains("13,500"))
    }

    @Test
    fun `whatsapp service formats indian mobile numbers and interpolates templates`() {
        assertEquals("919876543210", WhatsAppService.formatPhoneForWhatsApp("9876543210"))
        assertEquals("919876543210", WhatsAppService.formatPhoneForWhatsApp("09876543210"))
        assertEquals("919876543210", WhatsAppService.formatPhoneForWhatsApp("+91 98765-43210"))

        val gym = GymWorkspace(gymName = "IronPulse Fitness")
        val member = GymMember(
            memberCode = "GM-1001",
            fullName = "Aarav Sharma",
            phone = "9876543210",
            planName = "Quarterly Pro",
            expiryDate = "2026-12-10",
            pendingBalanceInr = 1500.0
        )

        val msg7d = WhatsAppService.renderTemplate(
            WhatsAppService.resolveTemplateForTrigger(gym, ReminderTriggerType.EXPIRY_7_DAYS),
            member,
            gym.gymName
        )
        assertTrue(msg7d.contains("Aarav Sharma"))
        assertTrue(msg7d.contains("IronPulse Fitness"))
        assertTrue(msg7d.contains("10 Dec 2026"))

        val msgPending = WhatsAppService.renderTemplate(
            WhatsAppService.resolveTemplateForTrigger(gym, ReminderTriggerType.PAYMENT_PENDING),
            member,
            gym.gymName
        )
        assertTrue(msgPending.contains("₹1,500"))
    }
}
