package com.syyily.app.data.rules

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.syyily.app.domain.repository.RuleRepository
import com.syyily.app.domain.rules.AllOfCondition
import com.syyily.app.domain.rules.AnyOfCondition
import com.syyily.app.domain.rules.NotificationField
import com.syyily.app.domain.rules.NotificationRule
import com.syyily.app.domain.rules.NotificationRuleEventProcessor
import com.syyily.app.domain.rules.NotificationRuleSnapshot
import com.syyily.app.domain.rules.RuleAction
import com.syyily.app.domain.rules.TextMatchCondition
import com.syyily.app.domain.rules.TextOperator
import com.syyily.app.domain.model.CapturedNotification
import com.syyily.app.domain.model.RuleMatchEvent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RoomRuleRepositoryTest {
    private lateinit var database: RuleDatabase
    private lateinit var repository: RuleRepository

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, RuleDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = RoomRuleRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun savesAndReconstructsNestedConditionTree() = runBlocking {
        val rule = rule(
            id = "nested",
            order = 0,
            condition = AllOfCondition(
                listOf(
                    TextMatchCondition(
                        NotificationField.APP_PACKAGE,
                        TextOperator.EQUALS,
                        "com.example",
                    ),
                    AnyOfCondition(
                        listOf(
                            TextMatchCondition(NotificationField.SENDER, TextOperator.CONTAINS, "Sam"),
                            TextMatchCondition(NotificationField.TEXT, TextOperator.REGEX, "hello.*"),
                        ),
                    ),
                ),
            ),
        )

        repository.save(rule)

        assertEquals(rule, repository.getRule("nested"))
        assertEquals(listOf(rule), repository.rules.first())
    }

    @Test
    fun customSoundReferencePersistsWhenChangedAndRemoved() = runBlocking {
        val originalReference = "content://com.example.documents/document/audio%3A1"
        val replacementReference = "content://com.example.documents/document/audio%3A2"
        val rule = rule(id = "sound", order = 0).copy(
            action = RuleAction.PlaySound(originalReference),
        )

        repository.save(rule)
        assertEquals(rule, repository.getRule("sound"))

        val replaced = rule.copy(action = RuleAction.PlaySound(replacementReference))
        repository.save(replaced)
        assertEquals(replaced, repository.getRule("sound"))

        val removed = replaced.copy(action = RuleAction.PlaySound(null))
        repository.save(removed)
        assertEquals(removed, repository.getRule("sound"))
    }

    @Test
    fun updatesEnabledStateAndPersistsExplicitOrder() = runBlocking {
        repository.save(rule(id = "one", order = 0))
        repository.save(rule(id = "two", order = 1))
        repository.save(rule(id = "three", order = 2))

        repository.setEnabled("two", false)
        repository.reorder(listOf("three", "one", "two"))

        val rules = repository.rules.first()
        assertEquals(listOf("three", "one", "two"), rules.map(NotificationRule::id))
        assertFalse(rules.last().enabled)
        assertEquals(listOf(0, 1, 2), rules.map(NotificationRule::order))
    }

    @Test
    fun loadedRoomRulesAndReorderDriveTheExpectedWinningSound() = runBlocking {
        val first = rule(id = "first", order = 0).copy(
            action = RuleAction.PlaySound("content://example.documents/document/audio%3A1"),
        )
        val second = rule(id = "second", order = 1).copy(
            action = RuleAction.PlaySound("content://example.documents/document/audio%3A2"),
        )
        repository.save(first)
        repository.save(second)
        val processor = NotificationRuleEventProcessor()
        val notification = CapturedNotification(
            key = "room-integration-test",
            packageName = "com.example",
            applicationLabel = "Example",
            title = null,
            text = "hello",
            postedAtMillis = 1L,
            sender = null,
        )

        processor.updateRules(NotificationRuleSnapshot.Loaded(repository.rules.first()))
        assertEquals(
            listOf("content://example.documents/document/audio%3A1"),
            processor.onNotificationPosted(notification).map(RuleMatchEvent::soundReference),
        )

        repository.reorder(listOf("second", "first"))
        processor.updateRules(NotificationRuleSnapshot.Loaded(repository.rules.first()))
        assertEquals(
            listOf("content://example.documents/document/audio%3A2"),
            processor.onNotificationPosted(notification.copy(key = "room-integration-test-reordered"))
                .map(RuleMatchEvent::soundReference),
        )
    }

    @Test
    fun duplicateCreatesIndependentStableRuleAndDeleteCascadesConditions() = runBlocking {
        repository.save(rule(id = "original", order = 0))

        val duplicateId = repository.duplicate("original")
        val duplicate = requireNotNull(repository.getRule(duplicateId))

        assertEquals("Example (copy)", duplicate.name)
        assertEquals(1, duplicate.order)
        assertEquals(rule(id = "original", order = 0).condition, duplicate.condition)

        repository.delete("original")

        assertEquals(listOf(duplicate), repository.rules.first())
        assertEquals(0, database.ruleDao().getConditionNodes("original").size)
    }

    @Test
    fun rejectsReorderListsThatDoNotContainEveryRule() = runBlocking {
        repository.save(rule(id = "one", order = 0))
        repository.save(rule(id = "two", order = 1))

        val error = runCatching { repository.reorder(listOf("one")) }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
        assertEquals(listOf("one", "two"), repository.rules.first().map(NotificationRule::id))
    }

    @Test
    fun orderSurvivesClosingAndReopeningTheDatabase() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val fileName = "rule-order-persistence-test.db"
        context.deleteDatabase(fileName)
        val persistentDatabase = Room.databaseBuilder(context, RuleDatabase::class.java, fileName)
            .allowMainThreadQueries()
            .build()
        val persistentRepository = RoomRuleRepository(persistentDatabase)
        persistentRepository.save(rule(id = "one", order = 0))
        persistentRepository.save(rule(id = "two", order = 1))
        persistentRepository.reorder(listOf("two", "one"))
        persistentDatabase.close()

        val reopenedDatabase = Room.databaseBuilder(context, RuleDatabase::class.java, fileName)
            .allowMainThreadQueries()
            .build()
        try {
            val reopenedRepository = RoomRuleRepository(reopenedDatabase)
            assertEquals(
                listOf("two", "one"),
                reopenedRepository.rules.first().map(NotificationRule::id),
            )
        } finally {
            reopenedDatabase.close()
            context.deleteDatabase(fileName)
        }
    }

    private fun rule(
        id: String,
        order: Int,
        condition: com.syyily.app.domain.rules.NotificationRuleCondition =
            TextMatchCondition(NotificationField.TEXT, TextOperator.CONTAINS, "hello"),
    ) = NotificationRule(
        id = id,
        name = if (id == "original") "Example" else id,
        order = order,
        enabled = true,
        condition = condition,
        action = RuleAction.PlaySound(null),
    )
}
