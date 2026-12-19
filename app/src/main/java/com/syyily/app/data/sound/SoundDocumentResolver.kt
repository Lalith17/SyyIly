package com.syyily.app.data.sound

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import java.io.FileNotFoundException
import java.io.IOException

class SoundDocumentResolver(
    private val contentResolver: ContentResolver,
) {
    /** Keeps read access across app restarts. Returns false when Android refuses the grant. */
    fun takePersistableAccess(reference: String): Boolean {
        if (BundledSounds.nameFor(reference) != null) return true
        return try {
            contentResolver.takePersistableUriPermission(
                Uri.parse(SoundReference.validate(reference)),
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
            true
        } catch (_: IllegalArgumentException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: UnsupportedOperationException) {
            false
        }
    }

    fun hasPersistedAccess(reference: String): Boolean {
        if (BundledSounds.nameFor(reference) != null) return true
        return contentResolver.persistedUriPermissions.any { permission ->
            permission.isReadPermission && permission.uri.toString() == reference
        }
    }

    fun displayName(reference: String): String {
        SoundReference.validate(reference)
        BundledSounds.nameFor(reference)?.let { return it }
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
        } catch (exception: IllegalArgumentException) {
            throw IllegalStateException("The selected sound file is missing or unavailable.", exception)
        } catch (exception: UnsupportedOperationException) {
            throw IllegalStateException("The selected sound file is missing or unavailable.", exception)
        } catch (exception: IOException) {
            throw IllegalStateException("The selected sound file is missing or unavailable.", exception)
        }
    }
}
