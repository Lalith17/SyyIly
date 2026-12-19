package com.syyily.app.data.notification

import com.syyily.app.domain.model.CapturedNotification
import com.syyily.app.domain.model.MatchedCondition
import com.syyily.app.domain.model.RuleMatchEvent
import com.syyily.app.domain.model.isFor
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

    @Test
    fun capturedNotificationAndMatchEventToStringRedactPrivateContent() {
        val captured = notification(key = "k1", title = "Secret title").copy(
            text = "Private body",
            sender = "Alice",
        )
        val event = RuleMatchEvent(
            ruleName = "Rule",
            soundReference = null,
            notificationTitle = "Secret title",
            matchedAtMillis = 1L,
            notificationKey = "k1",
            notificationVersion = captured.version(),
            matchedConditions = listOf(MatchedCondition(description = "Title contains", evidence = "Private body")),
        )

        assertFalse(captured.toString().contains("Secret title"))
        assertFalse(captured.toString().contains("Private body"))
        assertFalse(captured.toString().contains("Alice"))
        assertFalse(event.toString().contains("Secret title"))
        assertFalse(event.matchedConditions.single().toString().contains("Private body"))
    }

    @Test
    fun matchEventOnlyAppliesToTheNotificationVersionItWasRecordedFor() {
        val original = notification(key = "k1", postedAtMillis = 1L)
        val reusedKey = notification(key = "k1", postedAtMillis = 2L)
        val event = RuleMatchEvent(
            ruleName = "Rule",
            soundReference = null,
            notificationTitle = "Title",
            matchedAtMillis = 1L,
            notificationKey = "k1",
            notificationVersion = original.version(),
            matchedConditions = emptyList(),
        )

        assertTrue(event.isFor(original))
        assertFalse(event.isFor(reusedKey))
    }

    @Test
    fun ruleMatchHistoryKeepsOnly50MostRecentEventsAndClears() {
        val history = InMemoryRuleMatchHistory()
        repeat(51) { index ->
            history.record(
                RuleMatchEvent(
                    ruleName = "Rule $index",
                    soundReference = null,
                    notificationTitle = null,
                    matchedAtMillis = index.toLong(),
                    notificationKey = "key-$index",
                    notificationVersion = notification(key = "key-$index", postedAtMillis = index.toLong()).version(),
                ),
            )
        }

        assertEquals(50, history.matches.value.size)
        assertEquals("key-50", history.matches.value.first().notificationKey)
        assertFalse(history.matches.value.any { it.notificationKey == "key-0" })

        history.clear()
        assertTrue(history.matches.value.isEmpty())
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
