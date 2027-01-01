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
    private val sender = rx("""(?:[a-z]{2}-)?UCO(?:BNK|BANK)(?:-[ST])?""")
    private val blocked = rx("""\b(?:debit(?:ed)?|dr|withdrawn|spent|sent|paid to|failed|failure|pending|processing|declined|otp|pin|password|one.time|verification|request\w*|collect|refund\w*|cash\s*back|reward\w*|offer\w*|promo\w*|voucher|coupon|win|won|bonus|prize|loan|limit|reversed|reversal|cancel\w*|unsuccessful|not|never|if|may|will|soon|unable|scheduled|mandate|due|expected|up to|upto|click|claim|scratch|reminder|total|summary|yesterday|today's)\b|https?://""")
    private val spaces = Regex("""[\s\p{Z}]+""")
    private val balance = rx("""\b(?:avl|avail(?:able)?|closing|current|ledger|clear|bal(?:ance)?)\b""")
    private val money = rx("""(?<![\p{L}\d])(?:₹|INR|Rs\.?)\s*((?:\d{1,3}(?:,\d{3})+|\d{1,2}(?:,\d{2})+,\d{3}|\d+)(?:\.\d{1,2})?)(?![\p{L}\d]|[.,]\d|\s+[0-9]|\s*(?:lakh|lac|crore|thousand|million|k)\b)""")
    private val before = rx("""\b(?:received|credited|payment of|paid you|sent you|payment received for)(?: (?:with|of|amount|for|by))?\s*[:=-]?\s*$""")
    private val after = rx("""^\s*(?:/-)?\s*(?:(?:has been|is|was|successfully) )?(?:credited|received)\b""")
    private val ref = rx("""\b(?:UTR|(?:UPI[ /-]*)?(?:Ref(?:erence)?|RRN))(?:\.? *(?:No|ID))?[.# :/-]*([0-9]{12})\b""")

    fun supports(pkg: String) = pkg in apps || pkg in messages

    fun parse(pkg: String, title: String, body: String): Payment? {
        val sms = pkg in messages
        val source = apps[pkg] ?: if (sms && sender.matches(title.trim())) "UCO Bank SMS" else return null
        if (title.length > 220 || body.length > 1400) return null
        val text = (if (sms) body else "$title $body").replace(spaces, " ").trim()
        val screened = if (sms) text else text.replace(rx("""\bsent you\b"""), "paid you")
        if (blocked.containsMatchIn(screened)) return null
        val main = text.substring(0, balance.find(text)?.range?.first ?: text.length)
        if (sms && !rx("""\bcredited\b""").containsMatchIn(main)) return null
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
                after.containsMatchIn(right) ||
                    (before.containsMatchIn(left) && !left.trimEnd().endsWith("payment of", true)) ||
                    (!sms && left.trimEnd().endsWith("payment of", true) && rx("""^\s+received\b""").containsMatchIn(right))
            }) return null
        val ids = ref.findAll(text).map { it.groupValues[1] }.distinct().toList()
        if (ids.size > 1) return null
        return Payment(amount, source, ids.singleOrNull())
    }
}
