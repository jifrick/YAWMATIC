package online.yawmatic.soundbox

import android.content.Context
import android.database.sqlite.SQLiteOpenHelper
import android.database.sqlite.SQLiteDatabase
import android.content.ContentValues
import android.database.Cursor
import java.math.BigDecimal
import java.util.Date
import java.text.DateFormat

class Store(context: Context) : SQLiteOpenHelper(context, "payments.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE payments(id INTEGER PRIMARY KEY, amount INTEGER NOT NULL,
            source TEXT NOT NULL, stamp INTEGER NOT NULL, ref TEXT, origin TEXT NOT NULL, bodyhash TEXT NOT NULL)""")
        db.execSQL("CREATE INDEX recent ON payments(stamp)")
        db.execSQL("CREATE INDEX reference ON payments(ref)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion == 1) {
            db.execSQL("ALTER TABLE payments RENAME TO legacy")
            onCreate(db)
            db.execSQL("""INSERT INTO payments(amount,source,stamp,origin,bodyhash)
                SELECT amount,source,stamp,fingerprint,fingerprint FROM legacy""")
            db.execSQL("DROP TABLE legacy")
        }
    }

    private fun read(c: Cursor) = Signal(c.getLong(0), c.getLong(1), c.getString(2),
        c.getString(3), c.getString(4), c.getString(5))

    fun record(event: Signal): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.rawQuery("""SELECT amount,stamp,source,origin,ref,bodyhash,id FROM payments
                 WHERE (stamp >= ? OR ref = ?) AND amount = ? ORDER BY stamp DESC""",
                arrayOf((event.time - 15000).toString(), event.reference.orEmpty(), event.amount.toString())).use { c ->
                while (c.moveToNext()) {
                    val prior = read(c)
                    if (event.repeats(prior)) {
                        if (prior.reference == null && event.reference != null) {
                            db.execSQL("UPDATE payments SET ref=? WHERE id=?", arrayOf(event.reference, c.getLong(6)))
                        }
                        db.setTransactionSuccessful()
                        return false
                    }
                }
            }
            db.insertOrThrow("payments", null, ContentValues().apply {
                put("amount", event.amount)
                put("stamp", event.time)
                put("source", event.source)
                put("origin", event.key)
                put("bodyhash", event.content)
                put("ref", event.reference)
            })
            db.execSQL("DELETE FROM payments WHERE id <= (SELECT MAX(id) FROM payments)-500")
            db.setTransactionSuccessful()
            return true
        } finally { db.endTransaction() }
    }

    data class Row(val amount: String, val source: String, val whenText: String)
    fun history(): List<Row> = readableDatabase.rawQuery(
        "SELECT amount,source,stamp FROM payments ORDER BY stamp DESC LIMIT 500", null
    ).use { c ->
        val format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
        buildList {
            while (c.moveToNext()) add(Row("₹" + BigDecimal.valueOf(c.getLong(0), 2)
                .stripTrailingZeros().toPlainString(), c.getString(1), format.format(Date(c.getLong(2)))))
        }
    }

    fun clear() { writableDatabase.delete("payments", null, null) }
}
