package com.syyily.app.data.notification

import com.syyily.app.domain.model.CapturedNotification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InMemoryNotificationRepositoryTest {
    private val repository = InMemoryNotificationRepository()

    @Test
    fun keepsOnlyThe50MostRecentNotifications() {
        repeat(51) { index ->
            repository.upsert(notification(key = "key-$index", postedAtMillis = index.toLong()))
        }

        val captured = repository.notifications.value
        assertEquals(50, captured.size)
        assertEquals("key-50", captured.first().key)
        assertFalse(captured.any { it.key == "key-0" })
        assertTrue(captured.any { it.key == "key-1" })
    }

    @Test
    fun updateReplacesExistingNotificationAndMovesItToTheTop() {
        repository.upsert(notification(key = "first", title = "Original"))
        repository.upsert(notification(key = "second"))
        repository.upsert(notification(key = "first", title = "Updated"))

        val captured = repository.notifications.value
        assertEquals(2, captured.size)
        assertEquals("first", captured.first().key)
        assertEquals("Updated", captured.first().title)
    }

    @Test
    fun keepsDifferentKeysWhenNotificationContentIsIdentical() {
        repository.upsert(notification(key = "first"))
        repository.upsert(notification(key = "second"))

        val captured = repository.notifications.value
        assertEquals(2, captured.size)
        assertEquals(listOf("second", "first"), captured.map(CapturedNotification::key))
        assertEquals(captured.first().title, captured.last().title)
        assertEquals(captured.first().text, captured.last().text)
    }

    @Test
    fun removeDeletesNotificationWithMatchingKey() {
        repository.upsert(notification(key = "keep"))
        repository.upsert(notification(key = "remove"))

        repository.remove("remove")

        assertEquals(listOf("keep"), repository.notifications.value.map(CapturedNotification::key))
    }

    @Test
    fun removingUnknownKeyDoesNotChangeNotifications() {
        repository.upsert(notification(key = "keep"))

        repository.remove("unknown")

        assertEquals(listOf("keep"), repository.notifications.value.map(CapturedNotification::key))
    }

    private fun notification(
        key: String,
        title: String = "Title",
        postedAtMillis: Long = 1L,
    ) = CapturedNotification(
        key = key,
        packageName = "example.app",
        applicationLabel = "Example",
        title = title,
        text = "Text",
        postedAtMillis = postedAtMillis,
        sender = null,
    )
}
