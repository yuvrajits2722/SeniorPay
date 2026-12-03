package com.app.oldageupi

import com.app.oldageupi.data.AppLang
import com.app.oldageupi.data.AssistantEngine
import com.app.oldageupi.data.SeniorPaySpeech
import com.app.oldageupi.data.TransactionRecord
import com.app.oldageupi.data.TransactionType
import com.app.oldageupi.data.UpiValidator
import com.app.oldageupi.data.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeniorPayLogicTest {

    private val sampleUser = UserProfile(
        phone = "9876543210",
        name = "Ramesh Sharma",
        age = 68,
        kycStatus = "verified",
        kycPath = "seniorpay/uploads/9876543210/doc.jpg",
        bank = "State Bank of India",
        balanceRupees = 24_750L,
        biometricEnabled = true,
        createdAtIso = "2026-12-03T10:00:00Z"
    )

    private val sampleTxns = listOf(
        TransactionRecord(
            id = "t1",
            phone = "9876543210",
            type = TransactionType.DR,
            amountRupees = 250L,
            party = "Ramesh Kirana Store",
            upi = "ramesh.kirana@okaxis",
            createdAtMillis = 1_700_000_100_000L
        ),
        TransactionRecord(
            id = "t2",
            phone = "9876543210",
            type = TransactionType.CR,
            amountRupees = 25_000L,
            party = "Pension Credit",
            upi = "pension@gov.in",
            createdAtMillis = 1_700_000_000_000L
        )
    )

    @Test
    fun `validates 10 digit phone, 4 digit otp, and 60 plus age`() {
        assertTrue(UpiValidator.isValidPhone("9876543210"))
        assertFalse(UpiValidator.isValidPhone("987654321"))
        assertFalse(UpiValidator.isValidPhone("98765abc10"))

        assertTrue(UpiValidator.isValidOtp("1234"))
        assertFalse(UpiValidator.isValidOtp("123"))

        assertFalse(UpiValidator.isEligibleAge(59))
        assertTrue(UpiValidator.isEligibleAge(60))
        assertTrue(UpiValidator.isEligibleAge(75))
    }

    @Test
    fun `parses demo QR codes and rejects invalid QR strings`() {
        val withAmount = UpiValidator.parseUpiQr(
            "upi://pay?pa=ramesh.kirana@okaxis&pn=Ramesh%20Kirana%20Store&am=250"
        )
        assertNotNull(withAmount)
        assertEquals("Ramesh Kirana Store", withAmount!!.payeeName)
        assertEquals("ramesh.kirana@okaxis", withAmount.payeeUpi)
        assertEquals(250L, withAmount.amountRupees)

        val plain = UpiValidator.parseUpiQr(
            "upi://pay?pa=sharma.medicals@oksbi&pn=Sharma%20Medicals"
        )
        assertNotNull(plain)
        assertEquals("Sharma Medicals", plain!!.payeeName)
        assertEquals("sharma.medicals@oksbi", plain.payeeUpi)
        assertNull(plain.amountRupees)

        assertNull(UpiValidator.parseUpiQr("https://example.com"))
        assertNull(UpiValidator.parseUpiQr("upi://pay?pn=MissingPayee"))
        assertNull(UpiValidator.parseUpiQr("upi://pay?pa=badupi&am=100"))
    }

    @Test
    fun `formats Indian rupees cleanly`() {
        assertEquals("₹25,000", UpiValidator.formatIndianRupees(25_000L))
        assertEquals("₹250", UpiValidator.formatIndianRupees(250L))
    }

    @Test
    fun `generates exact English and Hindi voice sentences`() {
        assertEquals(
            "Amount 250 rupees to be paid to Ramesh Kirana Store. Press the Pay button to continue.",
            SeniorPaySpeech.scanned(250L, "Ramesh Kirana Store", AppLang.EN)
        )
        assertEquals(
            "Ramesh Kirana Store को 250 रुपये भेजने हैं। भुगतान करने के लिए पे बटन दबाइए।",
            SeniorPaySpeech.scanned(250L, "Ramesh Kirana Store", AppLang.HI)
        )
        assertEquals(
            "You have entered 500 rupees.",
            SeniorPaySpeech.entered(500L, AppLang.EN)
        )
        assertEquals(
            "Amount 250 rupees has been paid to Ramesh Kirana Store.",
            SeniorPaySpeech.paid(250L, "Ramesh Kirana Store", AppLang.EN)
        )
    }

    @Test
    fun `sahayak assistant answers balance, monthly spend, and warns against OTP fraud`() {
        val balanceReply = AssistantEngine.generateReply(
            rawMessage = "What is my balance?",
            lang = AppLang.EN,
            user = sampleUser,
            monthlyCr = 25_000L,
            monthlyDr = 250L,
            recentTxns = sampleTxns
        )
        assertTrue(balanceReply.contains("₹24,750"))
        assertTrue(balanceReply.contains("State Bank of India"))
        assertFalse(balanceReply.contains("**"))

        val spendHindi = AssistantEngine.generateReply(
            rawMessage = "इस महीने कितना खर्च हुआ?",
            lang = AppLang.HI,
            user = sampleUser,
            monthlyCr = 25_000L,
            monthlyDr = 250L,
            recentTxns = sampleTxns
        )
        assertTrue(spendHindi.contains("₹250"))
        assertTrue(spendHindi.contains("₹25,000"))

        val scamReply = AssistantEngine.generateReply(
            rawMessage = "Caller asked me to share OTP 4829",
            lang = AppLang.EN,
            user = sampleUser,
            monthlyCr = 25_000L,
            monthlyDr = 250L,
            recentTxns = sampleTxns
        )
        assertTrue(scamReply.contains("never share", ignoreCase = true))
    }
}
