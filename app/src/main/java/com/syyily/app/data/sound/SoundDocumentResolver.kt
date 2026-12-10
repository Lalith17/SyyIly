package com.syyily.app.data.sound

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import java.io.FileNotFoundException

class SoundDocumentResolver(
    private val contentResolver: ContentResolver,
) {
    fun displayName(reference: String): String {
        SoundReference.validate(reference)
        val uri = Uri.parse(reference)
        try {
            contentResolver.openFileDescriptor(uri, "r")?.use { }
                ?: throw FileNotFoundException("The selected sound file could not be opened.")
            val name = contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameColumn >= 0) cursor.getString(nameColumn) else null
                } else {
                    null
                }
            }
            return name?.takeIf(String::isNotBlank) ?: uri.lastPathSegment ?: "Selected audio"
        } catch (exception: SecurityException) {
            throw IllegalStateException("SyyIly can no longer access this sound. Select it again.", exception)
        } catch (exception: FileNotFoundException) {
            throw IllegalStateException("The selected sound file is missing or unavailable.", exception)
        }
    }
}
