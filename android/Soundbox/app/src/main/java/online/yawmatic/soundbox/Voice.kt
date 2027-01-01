package online.yawmatic.soundbox
import android.content.Context
import android.speech.tts.TextToSpeech
import android.os.Bundle
import java.util.Locale
class Voice(private val context:Context){
 private var ready=false
 private val pending=ArrayDeque<Long>()
 private val prefs=context.getSharedPreferences("settings",0)
 private val tts=TextToSpeech(context){status->ready=status==TextToSpeech.SUCCESS;if(ready)while(pending.isNotEmpty())speak(pending.removeFirst())}
 fun speak(paise:Long){if(!ready){if(pending.size<20)pending.add(paise);return};val lang=prefs.getString("language","en")?:"en";val voices=tts.voices.orEmpty().filter{!it.isNetworkConnectionRequired && it.locale.language==lang};val voice=voices.firstOrNull{it.name==prefs.getString("voice","")}?:voices.firstOrNull()?:return;tts.voice=voice;val a=Store.format(paise);val phrase=when(lang){"ml"->"$a രൂപ ലഭിച്ചു";"hi"->"$a रुपये प्राप्त हुए";else->"Payment received: $a rupees"};tts.speak(phrase,TextToSpeech.QUEUE_ADD,Bundle().apply{putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,prefs.getFloat("volume",1f))},java.util.UUID.randomUUID().toString())}
 fun names(lang:String)=if(ready)tts.voices.orEmpty().filter{!it.isNetworkConnectionRequired&&it.locale.language==lang}.map{it.name}.sorted() else emptyList()
 fun close(){tts.stop();tts.shutdown()}
}
