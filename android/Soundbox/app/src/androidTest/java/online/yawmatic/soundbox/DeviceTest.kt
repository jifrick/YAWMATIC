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

    @Test fun privacyAndHistory() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)
        assertFalse(info.requestedPermissions.orEmpty().any { it.startsWith("android.permission.") })
        assertEquals(0, ctx.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_ALLOW_BACKUP)
        Store(ctx).use { db ->
            db.clear()
            for (n in 1..505) {
                assertTrue(db.record(Signal(n.toLong(),n.toLong(),"UCO Bank SMS","local",null,"hash")))
            }
            assertEquals(100,db.history().size)
            assertEquals(505,db.history(600).size)
            db.clear()
            assertTrue(db.history().isEmpty())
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
            assertEquals(Store.Outcome.UNCERTAIN,it.recordAlert(s.copy(source="PhonePe",reference=digest("123456789012"))))
            assertEquals(Store.Outcome.REPEATED,it.recordAlert(s.copy(time=300000,reference=digest("123456789012"))))
            assertTrue(it.record(s.copy(time=301000,reference=digest("123456789013"))))
        }
        Store(ctx).use {
            assertEquals(3,it.history().size)
            assertTrue(it.history().any { r -> r.uncertain })
            assertEquals("₹500",it.history().first().amount)
            it.clear()
            assertTrue(it.history().isEmpty())
        }
    }
}

// A synthetic callback exercises the Android extraction path, without posting
// a fake payment to the user's phone or requiring any financial application.
class CallbackTest {
    private class Probe(ctx: android.content.Context) : PaymentListener() {
        init { attachBaseContext(ctx) }
        val calls = java.util.concurrent.LinkedBlockingQueue<Long>()
        override fun announce(paise: Long) { calls.add(paise) }
    }

    @Suppress("DEPRECATION")
    @Test fun notificationPipeline() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val ctx = instrumentation.targetContext
        val prefs = ctx.getSharedPreferences("settings",0)
        val original = prefs.getBoolean("enabled",true)
        val probe = Probe(ctx)
        fun dispatch(pkg: String, title: String, body: String, id: Int, summary: Boolean = false) {
            val notification = android.app.Notification.Builder(ctx, "test")
                .setContentTitle(title).setContentText(body).setSmallIcon(android.R.drawable.ic_dialog_info).build()
            if (summary) notification.flags = notification.flags or android.app.Notification.FLAG_GROUP_SUMMARY
            val posted = android.service.notification.StatusBarNotification(pkg, pkg, id, null,
                android.os.Process.myUid(), android.os.Process.myPid(), 0, notification,
                android.os.Process.myUserHandle(), System.currentTimeMillis())
            instrumentation.runOnMainSync { probe.onNotificationPosted(posted) }
        }
        Store(ctx).use { db ->
            db.clear()
            val previous = ServiceState.connected.value
            try {
                prefs.edit().putBoolean("enabled",true).commit()
                instrumentation.runOnMainSync { ServiceState.connected.value = true }
                dispatch("com.phonepe.app","Received ₹50","OTP 000000",1)
                dispatch("com.phonepe.app","Received ₹90","",2,true)
                dispatch("com.phonepe.app","Received ₹50","Payment failed",3)
                dispatch("com.phonepe.app","Received ₹50","UTR 123456789012",4)
                dispatch("com.google.android.apps.messaging","VM-UCOBNK","INR 50 credited. Ref: 123456789012",5)
                dispatch("net.one97.paytm","Received ₹42.50","from Maya",6)
                assertEquals(5000L,probe.calls.poll(6,java.util.concurrent.TimeUnit.SECONDS) ?: -1L)
                assertEquals(4250L,probe.calls.poll(6,java.util.concurrent.TimeUnit.SECONDS) ?: -1L)
                prefs.edit().putBoolean("enabled",false).commit()
                dispatch("com.phonepe.app","Received ₹90","",7)
                for (i in 1..50) {
                    if (db.history().size >= 3) break
                    SystemClock.sleep(100)
                }
                instrumentation.waitForIdleSync()
                assertEquals(3,db.history().size)
                assertTrue(probe.calls.isEmpty())
            } finally {
                instrumentation.runOnMainSync {
                    probe.onDestroy()
                    ServiceState.connected.value = previous
                }
                prefs.edit().putBoolean("enabled",original).commit()
                db.clear()
            }
        }
    }
}
