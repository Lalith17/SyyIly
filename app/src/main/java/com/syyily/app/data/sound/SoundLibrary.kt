package com.syyily.app.data.sound

import java.net.URLDecoder
import java.net.URLEncoder

data class SoundLibraryEntry(
    val name: String,
    val reference: String,
)

/** Minimal string storage so the library logic does not depend on Android. */
interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String?)
}

/**
 * Previously picked sounds and the default sound, kept in SharedPreferences.
 * [bundled] sounds are offered alongside picked ones but are never written to the store.
 *
 * Callers must only [remember] references whose persisted URI permission was granted.
 */
class SoundLibrary(
    private val store: KeyValueStore,
    private val bundled: List<SoundLibraryEntry> = emptyList(),
) {
    private val lock = Any()

    /** Bundled sounds first, then picked sounds. */
    fun allEntries(): List<SoundLibraryEntry> = bundled + entries()

    fun bundledEntries(): List<SoundLibraryEntry> = bundled

    /** Most recently picked first. Entries that cannot be decoded or are invalid are skipped. */
    fun entries(): List<SoundLibraryEntry> = synchronized(lock) {
        store.getString(ENTRIES_KEY).orEmpty()
            .lines()
            .mapNotNull(::decodeEntry)
    }

    /** Adds the entry, or moves an existing entry with the same reference to the front. Bundled entries are not stored. */
    fun remember(entry: SoundLibraryEntry) {
        if (bundled.any { it.reference == entry.reference }) return
        synchronized(lock) {
            val existing = store.getString(ENTRIES_KEY).orEmpty()
                .lines()
                .mapNotNull(::decodeEntry)
            val updated = listOf(entry) + existing.filterNot { it.reference == entry.reference }
            store.putString(ENTRIES_KEY, updated.joinToString(separator = "\n", transform = ::encodeEntry))
        }
    }

    fun defaultReference(): String? = store.getString(DEFAULT_KEY)?.takeIf(String::isNotBlank)

    fun setDefaultReference(reference: String?) {
        store.putString(DEFAULT_KEY, reference)
    }

    private fun encodeEntry(entry: SoundLibraryEntry): String {
        return "${encode(entry.reference)}\t${encode(entry.name)}"
    }

    private fun decodeEntry(line: String): SoundLibraryEntry? {
        if (line.isBlank()) return null
        val parts = line.split('\t')
        if (parts.size != 2) return null
        return try {
            val reference = decode(parts[0])
            SoundReference.validate(reference)
            SoundLibraryEntry(name = decode(parts[1]), reference = reference)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun decode(value: String): String = URLDecoder.decode(value, Charsets.UTF_8.name())

    companion object {
        const val PREFERENCES_NAME = "sound_settings"
        const val ENTRIES_KEY = "library_entries"
        const val DEFAULT_KEY = "default_sound"
    }
}
