package online.yawmatic.soundbox

import org.junit.Test
import org.junit.Assert.*

class RulesTest {
    private val phone = "com.phonepe.app"
    private val sms = "com.google.android.apps.messaging"
    @Test fun uco() {
        val msg = "A/c XX4567 is credited by Rs. 1,23,456.07. Avl Bal Rs. 5,00,000.00 UPI Ref No: 123456789012"
        val value = Parser.parse(sms, "VM-UCOBNK-S", msg)!!
        assertEquals(12345607L, value.paise)
        assertEquals("123456789012", value.reference)
        assertEquals(5000L, Parser.parse(sms,"VM-UCOBNK","Rs 50 credited via UPI/CR/123456789012. If not you call bank.")!!.paise)
        assertNull(Parser.parse(sms,"Friend VM-UCOBNK",msg))
        assertNull(Parser.parse(sms,"VM-UCOBNK-P",msg))
        assertEquals(125L,Parser.parse(sms,"UCOBANK","INR 1.25 credited to account. Bal INR 1000")!!.paise)
        assertNull(Parser.parse(sms,"UCOBANK","Account credited. Available balance INR 8000"))
    }
    @Test fun rejectAmbiguity() {
        listOf("0", "0.000", "01,33", "10.777", "100.1.3", "2 lakh", "5000k", "4,56,77", "123456789012345678901")
            .forEach { assertNull(it, Parser.parse(phone,"Received ₹" + it,"")) }
        listOf("OTP","refund","debit","offer","paid to","pending","failed","did not","not credited",
            "collect","payment request","unsuccessful","cash back","reversal","UPI PIN","will be credited",
            "reversed","cashback","loan","win","claim","credited soon","reward","total","cancelled")
            .forEach { assertNull(it, Parser.parse(phone,"Received ₹500",it)) }
        assertNull(Parser.parse(phone,"Payment of ₹900",""))
        assertNull(Parser.parse(phone,"Received ₹500","₹600 paid"))
        assertNull(Parser.parse(phone,"Payment received","Amount hidden"))
    }
    @Test fun apps() {
        for (pkg in listOf(phone,"net.one97.paytm","com.google.android.apps.nbu.paisa.user",
            "com.paytm.business","com.phonepe.app.business","com.google.android.apps.nbu.paisa.merchant")) {
            assertEquals(50000L,Parser.parse(pkg,"Maya paid you ₹500","")!!.paise)
            assertEquals(505L,Parser.parse(pkg,"You received","₹5.05 from Maya")!!.paise)
            assertEquals(210000L,Parser.parse(pkg,"Payment received","₹2,100.00")!!.paise)
        }
    }
    @Test fun deduplication() {
        val a = Signal(50000,10000,"PhonePe","key",null,"a")
        assertTrue(a.repeats(a))
        assertFalse(a.copy(source="Google Pay").repeats(a))
        assertTrue(a.copy(time=10200,content="b").repeats(a))
        assertFalse(a.copy(time=11000,key="new",content="different").repeats(a))
        assertTrue(a.copy(time=17300,source="UCO Bank SMS",key="sms",content="sms").repeats(a))
        assertFalse(a.copy(time=40000,source="UCO Bank SMS",key="sms").repeats(a))
        assertFalse(a.copy(reference="one").repeats(a.copy(reference="two")))
        assertTrue(a.copy(reference="abc").repeats(a.copy(reference="abc", time=500000)))
        assertFalse(a.copy(amount=40000).repeats(a))
    }
    @Test fun multipleBanks() {
        for (id in listOf("VM-UCOBNK","AX-SBIUPI-T","JD-AXISBK","AX-HDFCBK-S","JD-FEDBNK","AD-ICICIB","VK-CANBNK","VK-NEWBNK-T")) {
            assertEquals(50100L,Parser.parse(sms,id,"A/c XX00 credited with INR 501 via UPI. Bal INR 6000")!!.paise)
            assertNull(Parser.parse(sms,id,"A/c credited with INR 501 via UPI. If not you OTP 000000"))
            assertNull(Parser.parse(sms,id,"A/c debited INR 500 via UPI"))
        }
        assertNull(Parser.parse(sms,"VM-NEWBNK-T","INR 50 credited"))
        assertFalse(Signal(10,1,"SBI SMS","a",null,"a").repeats(Signal(10,2,"UCO Bank SMS","b",null,"b")))
    }

    @Test fun languages() {
        assertEquals("Payment received. 500 rupees.",announceText(50000,"en"))
        assertEquals("1 രൂപ 25 പൈസ ലഭിച്ചു.",announceText(125,"ml"))
        assertEquals("50 पैसे प्राप्त हुए।", announceText(50,"hi"))
        assertTrue(announceText(50000,"en",true).startsWith("Test"))
    }
}
