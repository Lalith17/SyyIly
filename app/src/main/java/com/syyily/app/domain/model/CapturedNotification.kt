package com.syyily.app.domain.model

data class CapturedNotification(
    val key: String,
    val packageName: String,
    val applicationLabel: String,
    val title: String?,
    val text: String?,
    val postedAtMillis: Long,
    val sender: String?,
    val category: String? = null,
) {
    // Redact notification content so accidental logging or stack traces never expose it.
    override fun toString(): String =
        "CapturedNotification(key=$key, packageName=$packageName, postedAtMillis=$postedAtMillis, category=$category)"

    fun version(): NotificationVersion = NotificationVersion(
        packageName = packageName,
        title = title,
        text = text,
        sender = sender,
        category = category,
        postedAtMillis = postedAtMillis,
    )
}

/** Content identity of one captured update for a notification key. Keys can be reused, so matches need this too. */
data class NotificationVersion(
    val packageName: String,
    val title: String?,
    val text: String?,
    val sender: String?,
    val category: String?,
    val postedAtMillis: Long,
) {
    override fun toString(): String =
        "NotificationVersion(packageName=$packageName, postedAtMillis=$postedAtMillis, category=$category)"
}
