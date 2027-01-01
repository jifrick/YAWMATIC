package online.yawmatic.soundbox

import java.math.BigDecimal

object Parser {
    data class Payment(val paise: Long, val source: String, val reference: String?)

    private val apps = mapOf(
        "com.google.android.apps.nbu.paisa.user" to "Google Pay",
        "com.google.android.apps.nbu.paisa.merchant" to "Google Pay",
        "com.phonepe.app" to "PhonePe", "com.phonepe.app.business" to "PhonePe",
        "net.one97.paytm" to "Paytm", "com.paytm.business" to "Paytm"
    )
    private val messages = setOf("com.google.android.apps.messaging", "com.android.mms",
        "com.samsung.android.messaging", "com.android.messaging", "com.miui.sms")
    private fun rx(s: String) = Regex(s, RegexOption.IGNORE_CASE)
    private val sender = rx("""(?:[a-z]{2}-)?([a-z]{6,7})(?:-[ST])?""")
    private val bankCodes = mapOf(
        "UCOBNK" to "UCO Bank", "UCOBANK" to "UCO Bank",
        "SBIINB" to "SBI", "SBIPSG" to "SBI", "SBIUPI" to "SBI", "SBIBNK" to "SBI",
        "HDFCBK" to "HDFC Bank", "ICICIB" to "ICICI Bank", "ICICIT" to "ICICI Bank",
        "AXISBK" to "Axis Bank", "AXISIN" to "Axis Bank", "CANBNK" to "Canara Bank",
        "FEDBNK" to "Federal Bank", "FEDSOU" to "Federal Bank", "KOTAKB" to "Kotak",
        "PNBSMS" to "PNB", "PNBUPI" to "PNB", "BOBTXN" to "Bank of Baroda",
        "BOBUPI" to "Bank of Baroda", "BOIIND" to "Bank of India", "INDBNK" to "Indian Bank",
        "UNIONB" to "Union Bank", "UBINBK" to "Union Bank", "IOBCHN" to "IOB",
        "IDFCFB" to "IDFC FIRST", "YESBNK" to "YES Bank", "SIBSMS" to "South Indian Bank",
        "KARNBK" to "Karnataka Bank", "IDBIBK" to "IDBI", "INDUSB" to "IndusInd"
    )
    private fun bank(title: String, message: String): String? {
        val code = sender.matchEntire(title.trim())?.groupValues?.get(1)?.uppercase() ?: return null
        bankCodes[code]?.let { return "$it SMS" }
        // Unknown header requires a transactional suffix AND clear account & transfer markers.
        if (!rx("""[a-z]{2}-[a-z]{6}-T""").matches(title.trim())) return null
        if (!rx("""\b(?:a/c|acct|account)\b""").containsMatchIn(message)) return null
        if (!rx("""\b(?:UPI|NEFT|IMPS|UTR|RTGS)\b""").containsMatchIn(message)) return null
        return "Bank SMS"
    }
    private val blocked = rx("""\b(?:debit(?:ed)?|dr|withdrawn|spent|sent|paid to|failed|failure|pending|processing|declined|otp|pin|password|one.time|verification|request\w*|collect|refund\w*|cash\s*back|reward\w*|offer\w*|promo\w*|voucher|coupon|win|won|bonus|prize|loan|limit|reversed|reversal|cancel\w*|unsuccessful|not|never|if|may|will|soon|unable|scheduled|mandate|due|expected|up to|upto|click|claim|scratch|reminder|total|summary|in the last|yesterday|today's)\b|https?://""")
    private val spaces = Regex("""[\s\p{Z}]+""")
    private val balance = rx("""\b(?:avl|avail(?:able)?|closing|current|ledger|clear|bal(?:ance)?)\b""")
    private val money = rx("""(?<![\p{L}\d])(?:₹|INR|Rs\.?)\s*((?:\d{1,3}(?:,\d{3})+|\d{1,2}(?:,\d{2})+,\d{3}|\d+)(?:\.\d{1,2})?)(?![\p{L}\d]|[.,]\d|\s+[0-9]|\s*(?:lakh|lac|crore|thousand|million|k)\b)""")
    private val before = rx("""\b(?:received|credited|deposited|paid you)(?: (?:with|of|amount|for|by))?\s*[:=-]?\s*$""")
    private val after = rx("""^\s*(?:/-)?\s*(?:(?:has been|is|was|successfully) )?(?:credited|received|deposited)\b""")
    private val ref = rx("""\b(?:UTR|UPI/CR|(?:UPI[ /-]*)?(?:Ref(?:erence)?|RRN))(?:\.? *(?:No|ID))?[.# :/-]*([0-9]{12})\b""")

    fun supports(pkg: String) = pkg in apps || pkg in messages

    fun parse(pkg: String, title: String, body: String): Payment? {
        if (title.length > 220 || body.length > 1400) return null
        val sms = pkg in messages
        val source = apps[pkg] ?: (if (sms) bank(title, body) else null) ?: return null
        val text = (if (sms) body else "$title $body").replace(spaces, " ").trim()
        if (rx("""\b(?:OTP|PIN|CVV|password|passcode|verification code|one[- ]time)\b""").containsMatchIn(text)) return null
        val screened = if (sms) text.split(rx("""\b(?:if )?not (?:you|done by you|initiated by you)\b"""), limit = 2)[0] else text.replace(rx("""\bsent you\b"""), "paid you")
        if (blocked.containsMatchIn(screened)) return null
        val main = screened.substring(0, balance.find(screened)?.range?.first ?: screened.length)
        if (sms && !rx("""\b(?:credited|deposited)\b""").containsMatchIn(main)) return null
        val hits = money.findAll(main).toList()
        if (hits.isEmpty()) return null
        val amounts = hits.map {
            runCatching { BigDecimal(it.groupValues[1].replace(",", "")).movePointRight(2).longValueExact() }
                .getOrNull() ?: return null
        }.distinct()
        val amount = amounts.singleOrNull()?.takeIf { it > 0 } ?: return null
        if (hits.none {
                val left = main.take(it.range.first)
                val right = main.drop(it.range.last + 1)
                after.containsMatchIn(right) || before.containsMatchIn(left)
            }) return null
        val ids = ref.findAll(text).map { it.groupValues[1] }.distinct().toList()
        if (ids.size > 1) return null
        return Payment(amount, source, ids.singleOrNull())
    }
}
