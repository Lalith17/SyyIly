package com.syyily.app.data.sound

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SoundLibraryTest {
    private val store = FakeKeyValueStore()
    private val library = SoundLibrary(store)

    @Test
    fun emptyLibraryHasNoEntriesAndNoDefault() {
        assertEquals(emptyList<SoundLibraryEntry>(), library.entries())
        assertNull(library.defaultReference())
    }

    @Test
    fun rememberedEntriesRoundTripWithTabsNewlinesAndUnicode() {
        val entry = SoundLibraryEntry(
            name = "Tab\tand\nnewline ✓ café.mp3",
            reference = "content://com.example.docs/document/audio%3A1",
        )

        library.remember(entry)

        assertEquals(listOf(entry), SoundLibrary(store).entries())
    }

    @Test
    fun rememberingSameReferenceMovesItToFrontWithoutDuplicating() {
        val first = SoundLibraryEntry("first", REFERENCE_ONE)
        val second = SoundLibraryEntry("second", REFERENCE_TWO)
        library.remember(first)
        library.remember(second)

        library.remember(first.copy(name = "renamed"))

        assertEquals(
            listOf(SoundLibraryEntry("renamed", REFERENCE_ONE), second),
            library.entries(),
        )
    }

    @Test
    fun malformedAndInvalidLinesAreSkipped() {
        store.putString(
            SoundLibrary.ENTRIES_KEY,
            listOf(
                "no-tab-here",
                "",
                "a\tb\tc",
                "not%20a%20content%20uri\tname",
                encodedLine(REFERENCE_ONE, "good"),
            ).joinToString("\n"),
        )

        assertEquals(listOf(SoundLibraryEntry("good", REFERENCE_ONE)), library.entries())
    }

    @Test
    fun defaultCanBeSetAndCleared() {
        library.setDefaultReference(REFERENCE_ONE)
        assertEquals(REFERENCE_ONE, library.defaultReference())

        library.setDefaultReference(null)
        assertNull(library.defaultReference())
    }

    @Test
    fun blankDefaultIsTreatedAsNoDefault() {
        store.putString(SoundLibrary.DEFAULT_KEY, "   ")

        assertNull(library.defaultReference())
    }

    @Test
    fun bundledSoundsAreOfferedButNeverStored() {
        val bundled = SoundLibraryEntry("Chime", BUNDLED_REFERENCE)
        val bundledLibrary = SoundLibrary(store, bundled = listOf(bundled))

        bundledLibrary.remember(bundled)

        assertNull(store.getString(SoundLibrary.ENTRIES_KEY))
        assertEquals(listOf(bundled), bundledLibrary.allEntries())
    }

    private fun encodedLine(reference: String, name: String): String =
        "${java.net.URLEncoder.encode(reference, "UTF-8")}\t${java.net.URLEncoder.encode(name, "UTF-8")}"

    private class FakeKeyValueStore : KeyValueStore {
        private val values = mutableMapOf<String, String?>()

        override fun getString(key: String): String? = values[key]

        override fun putString(key: String, value: String?) {
            if (value == null) values.remove(key) else values[key] = value
        }
    }

    private companion object {
        const val REFERENCE_ONE = "content://example.documents/document/audio%3A1"
        const val REFERENCE_TWO = "content://example.documents/document/audio%3A2"
        const val BUNDLED_REFERENCE = "android.resource://com.syyily.app/raw/sound_chime"
    }
}
