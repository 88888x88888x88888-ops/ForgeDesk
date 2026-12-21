package com.dimsotis.forgedesk.core.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.dimsotis.forgedesk.core.grid.GridItem
import com.dimsotis.forgedesk.core.grid.GridItemType
import com.dimsotis.forgedesk.data.InstalledApp

/**
 * Lightweight, crash-safe SQLite store matching the spec schema:
 * - WorkspacePage(id, idx, gridCols, gridRows)
 * - GridItem(id, pageIndex, type, x, y, spanX, spanY, zIndex, payloadJson)
 * - AppCache(packageName, componentName, label, normalizedLabel)
 */
class WorkspaceDatabase(context: Context) :
    SQLiteOpenHelper(context, "forgedesk_workspace.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS WorkspacePage (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                pageIndex INTEGER NOT NULL UNIQUE,
                gridCols INTEGER NOT NULL,
                gridRows INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS GridItem (
                id TEXT PRIMARY KEY,
                pageIndex INTEGER NOT NULL,
                type TEXT NOT NULL,
                x REAL NOT NULL,
                y REAL NOT NULL,
                spanX INTEGER NOT NULL,
                spanY INTEGER NOT NULL,
                zIndex INTEGER NOT NULL,
                payloadJson TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS AppCache (
                packageName TEXT PRIMARY KEY,
                componentName TEXT NOT NULL,
                label TEXT NOT NULL,
                normalizedLabel TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Non-destructive placeholder for future schema migrations
    }

    fun replacePages(pageCount: Int, cols: Int, rows: Int) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("WorkspacePage", null, null)
            for (i in 0 until pageCount.coerceAtLeast(1)) {
                val cv = ContentValues().apply {
                    put("pageIndex", i)
                    put("gridCols", cols)
                    put("gridRows", rows)
                }
                db.insert("WorkspacePage", null, cv)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun replaceGridItems(items: List<GridItem>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("GridItem", null, null)
            for (item in items) {
                val cv = ContentValues().apply {
                    put("id", item.id)
                    put("pageIndex", item.pageIndex)
                    put("type", item.type.name)
                    put("x", item.x)
                    put("y", item.y)
                    put("spanX", item.spanX)
                    put("spanY", item.spanY)
                    put("zIndex", item.zIndex)
                    put("payloadJson", item.payloadJson)
                }
                db.insertWithOnConflict("GridItem", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun loadGridItems(): List<GridItem> {
        val out = mutableListOf<GridItem>()
        readableDatabase.rawQuery("SELECT id, pageIndex, type, x, y, spanX, spanY, zIndex, payloadJson FROM GridItem", null).use { c ->
            while (c.moveToNext()) {
                val type = runCatching { GridItemType.valueOf(c.getString(2)) }.getOrDefault(GridItemType.APP)
                out.add(
                    GridItem(
                        id = c.getString(0),
                        pageIndex = c.getInt(1),
                        type = type,
                        x = c.getFloat(3),
                        y = c.getFloat(4),
                        spanX = c.getInt(5),
                        spanY = c.getInt(6),
                        zIndex = c.getInt(7),
                        payloadJson = c.getString(8),
                    )
                )
            }
        }
        return out
    }

    fun replaceAppCache(apps: List<InstalledApp>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("AppCache", null, null)
            for (a in apps) {
                val cv = ContentValues().apply {
                    put("packageName", a.packageName)
                    put("componentName", a.activityName)
                    put("label", a.systemLabel)
                    put("normalizedLabel", a.systemLabel.trim().lowercase())
                }
                db.insertWithOnConflict("AppCache", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
