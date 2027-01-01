package online.yawmatic.soundbox

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import android.content.ComponentName
import android.app.NotificationManager
import android.os.SystemClock
import org.junit.Test
import org.junit.Assert.*

class DeviceTest {
    @Test fun runMerchantFlow() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val ctx = instrumentation.targetContext
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            activity.onActivity { assertFalse(it.isFinishing) }
            val nm = ctx.getSystemService(NotificationManager::class.java)
            assertTrue(nm.isNotificationListenerAccessGranted(ComponentName(ctx, PaymentListener::class.java)))
            for (i in 1..40) {
                if (ServiceState.connected.value) break
                SystemClock.sleep(250)
            }
            assertTrue("Listener bound", ServiceState.connected.value)
            activity.recreate()
            activity.onActivity { assertTrue(it.window.decorView.isShown) }
        }
    }

    @Test fun database() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val p = Parser.parse("com.google.android.apps.messaging","VM-UCOBNK",
            "A/c credited with INR 500.00. Balance INR 9000")!!
        val s = Signal(p.paise,100000,p.source,"key",null,"abc")
        Store(ctx).use {
            it.clear()
            assertTrue(it.record(s))
            assertFalse(it.record(s.copy(source="PhonePe",reference=digest("123456789012"))))
            assertFalse(it.record(s.copy(time=300000,reference=digest("123456789012"))))
            assertTrue(it.record(s.copy(time=101000,reference=digest("123456789013"))))
        }
        Store(ctx).use {
            assertEquals(2,it.history().size)
            assertEquals("₹500",it.history().first().amount)
            it.clear()
            assertTrue(it.history().isEmpty())
        }
    }
}
