package app.dodora.dodostream

import android.content.Context
import android.database.sqlite.SQLiteDatabaseCorruptException
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import app.dodora.dodostream.core.data.db.CacheSchema
import app.dodora.dodostream.core.data.db.DatabaseDrivers
import app.dodora.dodostream.core.data.db.OpenedUserDatabase
import app.dodora.dodostream.core.data.db.markSuspect
import app.dodora.dodostream.core.data.db.openUserDatabase
import app.dodora.dodostream.core.data.db.user.UserDatabase
import okio.Path.Companion.toOkioPath

/** The databases on Android's own SQLite. */
class AndroidDatabaseDrivers(
    private val context: Context,
) : DatabaseDrivers {
    private val userPath = context.getDatabasePath(USER_FILE).toOkioPath()

    override fun openUser(): OpenedUserDatabase =
        openUserDatabase(
            path = userPath,
            nowMillis = System.currentTimeMillis(),
            isDamage = { error -> generateSequence(error) { it.cause }.any { it is SQLiteDatabaseCorruptException } },
        ) { open(USER_FILE, UserCallback()) }

    override fun openCache(): SqlDriver = open(CACHE_FILE, CacheCallback())

    /** Opens the file at once, so damage shows here and not in the middle of the first query. */
    private fun open(
        name: String,
        callback: SupportSQLiteOpenHelper.Callback,
    ): SqlDriver {
        val helper =
            FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration
                    .builder(context)
                    .name(name)
                    .callback(callback)
                    .build(),
            )
        helper.setWriteAheadLoggingEnabled(true)
        try {
            helper.writableDatabase
        } catch (error: SQLiteDatabaseCorruptException) {
            helper.close()
            throw error
        }
        return AndroidSqliteDriver(helper)
    }

    private inner class UserCallback : AndroidSqliteDriver.Callback(UserDatabase.Schema) {
        override fun onUpgrade(
            db: SupportSQLiteDatabase,
            oldVersion: Int,
            newVersion: Int,
        ) {
            super.onUpgrade(db, oldVersion, newVersion)
            // Still inside the transaction of the upgrade: an error here leaves the old file as it was.
            db.query("PRAGMA foreign_key_check").use { check(!it.moveToFirst()) { "The migration broke a reference" } }
        }

        override fun onOpen(db: SupportSQLiteDatabase) {
            // Not in onConfigure, which runs before migrations: rebuilding a table would delete everything that refers to it.
            db.setForeignKeyConstraintsEnabled(true)
            // Android relaxes this to NORMAL with write-ahead logging, where a power cut loses the latest commits. After
            // the line above, which may configure the connection again.
            db.execSQL("PRAGMA synchronous=FULL")
        }

        /** Android would delete the file here. */
        override fun onCorruption(db: SupportSQLiteDatabase) = markSuspect(userPath)
    }

    private class CacheCallback : AndroidSqliteDriver.Callback(CacheSchema) {
        override fun onUpgrade(
            db: SupportSQLiteDatabase,
            oldVersion: Int,
            newVersion: Int,
        ) = CacheSchema.recreate(AndroidSqliteDriver(db))

        override fun onDowngrade(
            db: SupportSQLiteDatabase,
            oldVersion: Int,
            newVersion: Int,
        ) = onUpgrade(db, oldVersion, newVersion)
    }

    private companion object {
        const val USER_FILE = "user.db"
        const val CACHE_FILE = "cache.db"
    }
}
