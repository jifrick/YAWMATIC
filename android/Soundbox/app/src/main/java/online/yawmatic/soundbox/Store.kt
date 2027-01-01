package online.yawmatic.soundbox

import android.content.Context
import android.database.sqlite.SQLiteOpenHelper
import android.database.sqlite.SQLiteDatabase
import android.content.ContentValues
import android.database.Cursor
import java.math.BigDecimal
import java.util.Date
import java.text.DateFormat

class Store(context: Context) : SQLiteOpenHelper(context, "payments.db", null, 3) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE payments(id INTEGER PRIMARY KEY, amount INTEGER NOT NULL,
            source TEXT NOT NULL, stamp INTEGER NOT NULL, ref TEXT, origin TEXT NOT NULL, bodyhash TEXT NOT NULL, uncertain INTEGER NOT NULL DEFAULT 0)""")
        db.execSQL("CREATE INDEX recent ON payments(stamp)")
        db.execSQL("CREATE INDEX reference ON payments(ref)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion == 2) db.execSQL("ALTER TABLE payments ADD COLUMN uncertain INTEGER NOT NULL DEFAULT 0")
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

    fun record(event: Signal): Boolean = recordAlert(event) == Outcome.NEW
    enum class Outcome { NEW, REPEATED, UNCERTAIN }

    fun recordAlert(event: Signal): Outcome {
        var uncertain = false
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.rawQuery("""SELECT amount,stamp,source,origin,ref,bodyhash,id FROM payments
                 WHERE (stamp >= ? OR ref = ?) AND amount = ? ORDER BY stamp DESC""",
                arrayOf((event.time - 15000).toString(), event.reference.orEmpty(), event.amount.toString())).use { c ->
                while (c.moveToNext()) {
                    val prior = read(c)
                    if (event.repeats(prior)) {
                        val sameId = event.reference != null && event.reference == prior.reference
                        val repost = event.source == prior.source && event.key == prior.key && event.content == prior.content
                        if (sameId || repost) {
                            db.setTransactionSuccessful()
                            return Outcome.REPEATED
                        }
                        // A short interval alone is not proof. Preserve both entries for review.
                        uncertain = true
                    }
                }
            }
            db.insertOrThrow("payments", null, ContentValues().apply {
                put("amount", event.amount)
                put("uncertain", if (uncertain) 1 else 0)
                put("stamp", event.time)
                put("source", event.source)
                put("origin", event.key)
                put("bodyhash", event.content)
                put("ref", event.reference)
            })
            db.setTransactionSuccessful()
            return if (uncertain) Outcome.UNCERTAIN else Outcome.NEW
        } finally { db.endTransaction() }
    }

    data class Row(val amount: String, val source: String, val whenText: String, val uncertain: Boolean)
    fun history(limit: Int = 100): List<Row> = readableDatabase.rawQuery(
        "SELECT amount,source,stamp,uncertain FROM payments ORDER BY stamp DESC,id DESC LIMIT ?", arrayOf(limit.toString())
    ).use { c ->
        val format = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.MEDIUM)
        buildList {
            while (c.moveToNext()) add(Row("₹" + BigDecimal.valueOf(c.getLong(0), 2)
                .stripTrailingZeros().toPlainString(), c.getString(1), format.format(Date(c.getLong(2))), c.getInt(3) == 1))
        }
    }

    fun clear() { writableDatabase.delete("payments", null, null) }
}
