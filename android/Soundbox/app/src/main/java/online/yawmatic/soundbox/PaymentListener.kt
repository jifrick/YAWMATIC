package online.yawmatic.soundbox
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.app.Notification
import java.security.MessageDigest
class PaymentListener:NotificationListenerService(){
 private lateinit var store:Store;private lateinit var voice:Voice
 override fun onCreate(){super.onCreate();store=Store(this);voice=Voice(this)}
 override fun onNotificationPosted(sbn:StatusBarNotification){
 if(sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0)return
 val e=sbn.notification.extras;val title=e.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty();val body=(e.getCharSequence(Notification.EXTRA_BIG_TEXT)?:e.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
 val p=Parser.parse(sbn.packageName,title,body)?:return
 val fingerprint=MessageDigest.getInstance("SHA-256").digest("${sbn.key}|${p.paise}|$title|$body".toByteArray()).joinToString(""){"%02x".format(it)}
 if(store.record(p,sbn.postTime,fingerprint)&&getSharedPreferences("settings",0).getBoolean("enabled",true))voice.speak(p.paise)
 }
 override fun onDestroy(){voice.close();store.close();super.onDestroy()}
}
