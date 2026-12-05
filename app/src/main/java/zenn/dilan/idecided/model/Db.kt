package zenn.dilan.idecided.model

import android.content.Context
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Entry(
    val id: Long,
    val tool: String,
    val title: String,
    val body: String,
    val createdAt: Long,
    val score: Int = 0,
    val counter: Int = 0,
    val outcome: Int = 0,
    val cardIndex: Int = 0,
    val reversed: Boolean = false,
    val note: String = "",
    val noteSketch: String = ""
)

class Db(context: Context) : SQLiteOpenHelper(context.applicationContext, NAME, null, VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE entries (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                tool TEXT NOT NULL,
                title TEXT NOT NULL,
                body TEXT NOT NULL DEFAULT '',
                createdAt INTEGER NOT NULL,
                score INTEGER NOT NULL DEFAULT 0,
                counter INTEGER NOT NULL DEFAULT 0,
                outcome INTEGER NOT NULL DEFAULT 0,
                cardIndex INTEGER NOT NULL DEFAULT 0,
                reversed INTEGER NOT NULL DEFAULT 0,
                note TEXT NOT NULL DEFAULT '',
                noteSketch TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_entries_created ON entries(createdAt)")
        db.execSQL("CREATE INDEX idx_entries_tool ON entries(tool)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE entries ADD COLUMN note TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE entries ADD COLUMN noteSketch TEXT NOT NULL DEFAULT ''")
        }
    }

    fun insert(e: Entry): Long {
        val cv = ContentValues().apply {
            put("tool", e.tool)
            put("title", e.title)
            put("body", e.body)
            put("createdAt", e.createdAt)
            put("score", e.score)
            put("counter", e.counter)
            put("outcome", e.outcome)
            put("cardIndex", e.cardIndex)
            put("reversed", if (e.reversed) 1 else 0)
        }
        return writableDatabase.insert("entries", null, cv)
    }

    fun delete(id: Long) {
        writableDatabase.delete("entries", "id = ?", arrayOf(id.toString()))
    }

    fun setOutcome(id: Long, outcome: Int) {
        val cv = ContentValues().apply { put("outcome", outcome) }
        writableDatabase.update("entries", cv, "id = ?", arrayOf(id.toString()))
    }

    fun setNote(id: Long, note: String, sketch: String) {
        val cv = ContentValues().apply {
            put("note", note)
            put("noteSketch", sketch)
        }
        writableDatabase.update("entries", cv, "id = ?", arrayOf(id.toString()))
    }

    fun countForDay(tool: String, dayStart: Long, dayEnd: Long): Int {
        readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM entries WHERE tool = ? AND createdAt BETWEEN ? AND ?",
            arrayOf(tool, dayStart.toString(), dayEnd.toString())
        ).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    fun recent(limit: Int, toolLike: String? = null): List<Entry> {
        val where = if (toolLike == null) "" else "WHERE tool IN ($toolLike)"
        val sql = "SELECT * FROM entries $where ORDER BY createdAt DESC LIMIT $limit"
        return query(sql)
    }

    fun byId(id: Long): Entry? = query("SELECT * FROM entries WHERE id = $id").firstOrNull()

    fun all(): List<Entry> = query("SELECT * FROM entries ORDER BY createdAt DESC")

    /** Отметки по каждому дню за последние [days] дней: сумма записей и суммарный исход. */
    fun days(days: Int, from: Long, to: Long): List<Pair<Long, Int>> {
        val result = ArrayList<Pair<Long, Int>>()
        readableDatabase.rawQuery(
            "SELECT createdAt FROM entries WHERE createdAt BETWEEN ? AND ?",
            arrayOf(from.toString(), to.toString())
        ).use { c ->
            val dayMs = 86_400_000L
            val acc = HashMap<Long, Int>()
            while (c.moveToNext()) {
                val day = c.getLong(0) / dayMs
                acc[day] = (acc[day] ?: 0) + 1
            }
            acc.toSortedMap().forEach { (k, v) -> result.add(k * dayMs to v) }
        }
        return result
    }

    private fun query(sql: String): List<Entry> {
        val list = ArrayList<Entry>()
        readableDatabase.rawQuery(sql, null).use { c ->
            while (c.moveToNext()) {
                list.add(
                    Entry(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        tool = c.getString(c.getColumnIndexOrThrow("tool")),
                        title = c.getString(c.getColumnIndexOrThrow("title")),
                        body = c.getString(c.getColumnIndexOrThrow("body")),
                        createdAt = c.getLong(c.getColumnIndexOrThrow("createdAt")),
                        score = c.getInt(c.getColumnIndexOrThrow("score")),
                        counter = c.getInt(c.getColumnIndexOrThrow("counter")),
                        outcome = c.getInt(c.getColumnIndexOrThrow("outcome")),
                        cardIndex = c.getInt(c.getColumnIndexOrThrow("cardIndex")),
                        reversed = c.getInt(c.getColumnIndexOrThrow("reversed")) == 1,
                        note = if (c.getColumnIndex("note") >= 0) c.getString(c.getColumnIndexOrThrow("note")) else "",
                        noteSketch = if (c.getColumnIndex("noteSketch") >= 0) c.getString(c.getColumnIndexOrThrow("noteSketch")) else ""
                    )
                )
            }
        }
        return list
    }

    companion object {
        private const val NAME = "decided.db"
        private const val VERSION = 2

        @Volatile
        private var instance: Db? = null

        fun get(context: Context): Db =
            instance ?: synchronized(this) {
                instance ?: Db(context).also { instance = it }
            }
    }
}
