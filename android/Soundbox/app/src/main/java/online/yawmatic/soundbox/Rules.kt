package online.yawmatic.soundbox

import java.security.MessageDigest

fun digest(value: String): String = MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray()).joinToString("") { "%02x".format(it) }

data class Signal(val amount: Long, val time: Long, val source: String,
                  val key: String, val reference: String?, val content: String) {
    fun repeats(previous: Signal): Boolean {
        if (amount != previous.amount) return false
        if (reference != null && previous.reference != null) return reference == previous.reference
        val elapsed = kotlin.math.abs(time - previous.time)
        // Reposted notifications may update the balance or description.
        return (source == previous.source && key == previous.key && (elapsed <= 2500 || content == previous.content && elapsed <= 15000)) ||
            (source == previous.source && content == previous.content && elapsed <= 1500) ||
            (source != previous.source && elapsed <= 8000 &&
                (source.endsWith(" SMS") != previous.source.endsWith(" SMS")))
    }
}

fun announceText(amount: Long, lang: String, sample: Boolean = false): String {
    val r = amount / 100
    val p = amount % 100
    val pieces = when (lang) {
        "hi" -> listOf("परीक्षण। ", "रुपये", "पैसे", "प्राप्त हुए।")
        "ml" -> listOf("പരിശോധന. ", "രൂപ", "പൈസ", "ലഭിച്ചു.")
        else -> listOf("Test. ", if (r == 1L) "rupee" else "rupees", if (p == 1L) "paisa" else "paise", "")
    }
    val units = listOfNotNull(if (r > 0) "$r "+pieces[1] else null,
        if (p > 0) "$p "+pieces[2] else null).joinToString(" ")
    return (if (sample) pieces[0] else "") +
        if (lang == "en") "Payment received. $units." else "$units " + pieces[3]
}
