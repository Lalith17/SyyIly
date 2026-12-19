package com.syyily.app.data.sound

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class SoundReferenceTest {
    @Test
    fun acceptsDocumentProviderContentUris() {
        val reference = "content://com.example.documents/document/audio%3A42"

        assertEquals(reference, SoundReference.validate(reference))
    }

    @Test
    fun acceptsBundledAndroidResourceUris() {
        val reference = "android.resource://com.syyily.app/raw/sound_chime"

        assertEquals(reference, SoundReference.validate(reference))
    }

    @Test
    fun rejectsMalformedAndNonContentReferences() {
        listOf("", "not-a-uri", "file:///sdcard/music.mp3", "content://").forEach { reference ->
            assertThrows(IllegalArgumentException::class.java) {
                SoundReference.validate(reference)
            }
        }
    }
}
