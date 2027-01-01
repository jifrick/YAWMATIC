package online.yawmatic.soundbox
import android.content.Context
import android.database.sqlite.SQLiteOpenHelper
import android.database.sqlite.SQLiteDatabase
import android.content.ContentValues
class Store(context:Context):SQLiteOpenHelper(context,"payments.db",null,1){
 override fun onCreate(db:SQLiteDatabase){db.execSQL("CREATE TABLE payments(id INTEGER PRIMARY KEY, amount INTEGER NOT NULL, source TEXT NOT NULL, stamp INTEGER NOT NULL, ref TEXT, fingerprint TEXT NOT NULL UNIQUE)")}
 override fun onUpgrade(db:SQLiteDatabase,oldVersion:Int,newVersion:Int){}
 @Synchronized fun record(p:Parser.Payment, stamp:Long, fingerprint:String):Boolean {
 val db=writableDatabase; db.beginTransaction(); try {
 val duplicate=db.rawQuery("SELECT 1 FROM payments WHERE fingerprint=? OR (ref IS NOT NULL AND ref=?) LIMIT 1",arrayOf(fingerprint,p.reference ?: "")).use{it.moveToFirst()}
 if(duplicate)return false
 val v=ContentValues().apply{put("amount",p.paise);put("source",p.source);put("stamp",stamp);put("ref",p.reference);put("fingerprint",fingerprint)}
 val ok=db.insertOrThrow("payments",null,v)>0;db.setTransactionSuccessful();return ok
 }finally{db.endTransaction()}}
 fun history():List<String> = readableDatabase.rawQuery("SELECT amount,source,stamp FROM payments ORDER BY stamp DESC LIMIT 100",null).use{c-> buildList{while(c.moveToNext())add("₹${format(c.getLong(0))} · ${c.getString(1)}\n${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(c.getLong(2)))}")}}
 fun clear(){writableDatabase.delete("payments",null,null)}
 companion object {fun format(p:Long)=java.math.BigDecimal.valueOf(p,2).stripTrailingZeros().toPlainString()}
}
