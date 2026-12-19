package com.syyily.app.domain.rules

import com.syyily.app.domain.model.CapturedNotification
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryMatchConditionTest {
    @Test
    fun matchesTheCategoryIgnoringCase() {
        val condition = CategoryMatchCondition("MSG")

        assertTrue(condition.matches(notification(category = "msg")))
    }

    @Test
    fun doesNotMatchADifferentCategory() {
        val condition = CategoryMatchCondition("email")

        assertFalse(condition.matches(notification(category = "msg")))
    }

    @Test
    fun doesNotPartiallyMatchCategories() {
        val condition = CategoryMatchCondition("ms")

        assertFalse(condition.matches(notification(category = "msg")))
    }

    @Test
    fun notificationWithoutCategoryNeverMatches() {
        val condition = CategoryMatchCondition("msg")

        assertFalse(condition.matches(notification(category = null)))
    }

    private fun notification(category: String?) = CapturedNotification(
        key = "key",
        packageName = "example.app",
        applicationLabel = "Example",
        title = "Title",
        text = "Text",
        postedAtMillis = 1L,
        sender = null,
        category = category,
    )
}

