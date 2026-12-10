package com.syyily.app.domain.model

data class CapturedNotification(
    val key: String,
    val packageName: String,
    val applicationLabel: String,
    val title: String?,
    val text: String?,
    val postedAtMillis: Long,
    val sender: String?,
)
