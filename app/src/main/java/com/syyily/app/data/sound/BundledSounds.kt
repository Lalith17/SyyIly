package com.syyily.app.data.sound

import java.net.URI
import java.net.URISyntaxException

/** Sounds shipped in res/raw. They are always available and never need document permission. */
object BundledSounds {
    const val SCHEME = "android.resource"
    private const val RAW_PATH_PREFIX = "/raw/"

    private val definitions = listOf(
        "Chime" to "sound_chime",
        "Bell" to "sound_bell",
        "Ping" to "sound_ping",
        "Pop" to "sound_pop",
        "Pulse" to "sound_pulse",
        "Harp" to "sound_harp",
        "Drop" to "sound_drop",
    )

    fun entries(packageName: String): List<SoundLibraryEntry> = definitions.map { (name, rawName) ->
        SoundLibraryEntry(name = name, reference = "$SCHEME://$packageName$RAW_PATH_PREFIX$rawName")
    }

    /** Returns the bundled sound's name for an android.resource reference, or null if it is not bundled. */
    fun nameFor(reference: String): String? {
        val uri = try {
            URI(reference)
        } catch (_: URISyntaxException) {
            return null
        }
        if (!uri.scheme.equals(SCHEME, ignoreCase = true)) return null
        val path = uri.path ?: return null
        return definitions.firstOrNull { (_, rawName) -> path == RAW_PATH_PREFIX + rawName }?.first
    }
}
