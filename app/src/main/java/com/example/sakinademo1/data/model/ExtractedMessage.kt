package com.example.sakinademo1.data.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ChannelType {
    SMS,
    GMAIL
}

data class ExtractedMessage(
    val id: String,
    val sender: String,
    val body: String,
    val timestamp: Long,
    val channel: ChannelType,
    val subject: String? = null,
    val extractedBy: String = "Sakina Agent 1 (Extraction)"
) {
    val formattedTime: String
        get() = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(timestamp))
}
