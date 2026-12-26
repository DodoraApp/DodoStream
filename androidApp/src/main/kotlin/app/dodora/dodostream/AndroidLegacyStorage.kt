package app.dodora.dodostream

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import app.dodora.dodostream.core.data.legacy.LegacyContent
import app.dodora.dodostream.core.data.legacy.LegacyStorage

/** The key-value store of the old app (up to 0.12), whose files are here once this app was installed as its update. */
class AndroidLegacyStorage(
    private val context: Context,
) : LegacyStorage {
    override fun read(): LegacyContent {
        val file = context.getDatabasePath(FILE)
        if (!file.exists()) return LegacyContent.None
        return try {
            // Not read-only: after a crash of the old app SQLite first has to undo what it left half written. Android would
            // answer damage by deleting the file, unless it is told to do nothing.
            SQLiteDatabase
                .openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS) {}
                .use { LegacyContent.Found(profiles = it.value(PROFILES), addons = it.value(ADDONS)) }
        } catch (_: SQLiteException) {
            LegacyContent.Unreadable
        } catch (_: IllegalStateException) {
            // How Android says that it lost a row while reading it.
            LegacyContent.Unreadable
        }
    }

    /** In pieces, because Android cannot read a row of more than two megabytes at once, and manifests can be long. */
    private fun SQLiteDatabase.value(key: String): String? {
        val text = StringBuilder()
        while (true) {
            val piece =
                rawQuery("SELECT substr(value,${text.codePointCount(0, text.length) + 1},$PIECE) FROM $TABLE WHERE key=?", arrayOf(key))
                    .use { if (it.moveToFirst()) it.getString(0) else null } ?: return null
            if (piece.isEmpty()) return text.toString()
            text.append(piece)
        }
    }

    private companion object {
        const val FILE = "RKStorage"
        const val TABLE = "catalystLocalStorage"
        const val PROFILES = "profiles-registry"
        const val ADDONS = "addon-storage"

        /** In characters, of which each has four bytes at most. */
        const val PIECE = 250_000
    }
}
