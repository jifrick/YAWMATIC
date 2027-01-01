package online.yawmatic.soundbox
import java.util.Locale
import java.math.BigDecimal
object Parser {
 data class Payment(val paise: Long, val source: String, val reference: String?)
 private val apps = mapOf("com.google.android.apps.nbu.paisa.user" to "Google Pay", "com.phonepe.app" to "PhonePe", "net.one97.paytm" to "Paytm", "com.paytm.business" to "Paytm")
 private val sms = setOf("com.google.android.apps.messaging", "com.android.mms", "com.samsung.android.messaging")
 private val reject = Regex("\\b(debit(?:ed)?|sent|paid to|failed|pending|declined|otp|verification code|request(?:ed)?|refund(?:ed)?|cashback|offer|reversed|reversal|unsuccessful|not received|not credited|will be credited)\\b", RegexOption.IGNORE_CASE)
 private val credit = Regex("\\b(credited|received|payment from)\\b", RegexOption.IGNORE_CASE)
 private val money = "(?:₹|INR\\s*|Rs\\.?\\s*)\\s*([0-9]+(?:,[0-9]+)*(?:\\.[0-9]{1,2})?)(?![0-9,]|\\.[0-9])"
 private val patterns = listOf(Regex("(?:credited|received|payment from)\\s*(?:with\\s*|of\\s*|amount\\s*|:\\s*)?$money", RegexOption.IGNORE_CASE), Regex("$money\\s*(?:has been\\s+|is\\s+|was\\s+)?(?:credited|received)", RegexOption.IGNORE_CASE), Regex("$money\\s+from\\b", RegexOption.IGNORE_CASE))
 fun parse(pkg:String, title:String, body:String):Payment? {
  val source = apps[pkg] ?: if(pkg in sms && Regex("(?:^|[- ])UCO(?:BANK|BNK)(?:$|[- ])",RegexOption.IGNORE_CASE).containsMatchIn(title)) "UCO Bank SMS" else return null
  val text = "$title $body".replace(Regex("\\s+")," ")
  if(reject.containsMatchIn(text) || !credit.containsMatchIn(text)) return null
  val values = patterns.flatMap { it.findAll(text).map { m -> m.groupValues[1].replace(",", "") }.toList() }.mapNotNull { runCatching { BigDecimal(it).movePointRight(2).longValueExact() }.getOrNull() }.distinct()
  val amount = values.singleOrNull()?.takeIf { it > 0 } ?: return null
  val ref = Regex("(?:UTR|UPI Ref(?:erence)?|Ref(?:erence)?(?: No)?)[ :.-]+([0-9]{12})\\b",RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)
  return Payment(amount,source,ref)
 }
}
