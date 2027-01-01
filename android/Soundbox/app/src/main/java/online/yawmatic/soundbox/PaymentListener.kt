package online.yawmatic.soundbox

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf

object ServiceState {
    val connected = mutableStateOf(false)
    val change = mutableIntStateOf(0)
    val warning = mutableStateOf("")
}

open class PaymentListener : NotificationListenerService() {
    private val worker = Executors.newSingleThreadExecutor()
    private val ui = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("settings", MODE_PRIVATE) }
    private val store by lazy { Store(applicationContext) }
    private var voice: Voice? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        ServiceState.connected.value = true
        ServiceState.warning.value = ""
    }

    override fun onListenerDisconnected() {
        ServiceState.connected.value = false
        voice?.close()
        voice = null
        super.onListenerDisconnected()
        runCatching { requestRebind(android.content.ComponentName(this, PaymentListener::class.java)) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        if (!Parser.supports(pkg) || !ServiceState.connected.value) return
        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0 || sbn.isOngoing) return
        val stamp = sbn.postTime
        if (System.currentTimeMillis() - stamp !in -5000L..120000L) return
        val e = n.extras ?: return
        val title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val body = e.getCharSequence(Notification.EXTRA_BIG_TEXT)?.takeIf { it.isNotBlank() }
            ?.toString() ?: e.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val key = sbn.key
        val sound = prefs.getBoolean("enabled", true)
        worker.execute {
            try {
                val p = Parser.parse(pkg, title, body) ?: return@execute
                val event = Signal(p.paise, stamp, p.source, digest(key), p.reference?.let(::digest),
                    digest("$title|$body"))
                val result = store.recordAlert(event)
                if (result != Store.Outcome.REPEATED) ui.post {
                    ServiceState.change.intValue++
                    if (result == Store.Outcome.NEW && sound && ServiceState.connected.value && prefs.getBoolean("enabled", true)) {
                        announce(p.paise)
                    }
                }
            } catch (_: Exception) {
                ui.post { ServiceState.warning.value = "Could not save an alert. Check free space." }
            }
        }
    }

    protected open fun announce(paise: Long) {
        val engine = voice ?: Voice(applicationContext) {
            ServiceState.warning.value = it
        }.also { voice = it }
        engine.speak(paise)
    }

    override fun onDestroy() {
        ServiceState.connected.value = false
        voice?.close()
        worker.execute { store.close() }
        worker.shutdown()
        super.onDestroy()
    }
}
