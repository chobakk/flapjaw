package com.flapjaw.game.editor

import com.flapjaw.game.Edition
import android.content.ClipData
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.flapjaw.game.model.Clip
import java.io.File
import java.io.FileNotFoundException

/** Hands packed clips to the app the player shares them with: content://<package>.flap/<id>/<title>.flap, read only. */
class FlapProvider : ContentProvider() {
    companion object {
        const val AUTHORITY = "${Edition.PACKAGE}.flap"
        fun fileName(title: String) = title.map { if (it.isLetterOrDigit() || it == ' ' || it == '-') it else '-' }.joinToString("").trim().ifEmpty { "film" } + ".flap"
        /** [ClipStore.pack] the clip first. */
        fun send(clip: Clip): Intent {
            val uri = Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(clip.id).appendPath(fileName(clip.title)).build()
            return Intent(Intent.ACTION_SEND).setType("application/octet-stream").putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_SUBJECT, clip.title)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).apply { clipData = ClipData.newRawUri(clip.title, uri) }
        }
    }
    private fun file(ctx: Context, uri: Uri): File {
        val id = uri.pathSegments.firstOrNull().orEmpty()
        if (!safeId(id)) throw FileNotFoundException()
        return File(ctx.cacheDir, "packs/$id.flap").also { if (!it.exists()) throw FileNotFoundException() }
    }
    override fun onCreate() = true
    override fun getType(uri: Uri) = "application/octet-stream"
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException("read only")
        return ParcelFileDescriptor.open(file(context!!, uri), ParcelFileDescriptor.MODE_READ_ONLY)
    }
    override fun query(uri: Uri, projection: Array<String>?, s: String?, a: Array<String>?, o: String?): Cursor {
        val f = file(context!!, uri); val cols = (projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE))
        return MatrixCursor(cols).apply { addRow(cols.map { when (it) { OpenableColumns.DISPLAY_NAME -> uri.lastPathSegment; OpenableColumns.SIZE -> f.length(); else -> null } }) }
    }
    override fun insert(uri: Uri, v: ContentValues?) = null
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<String>?) = 0
    override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0
}
