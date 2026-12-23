package com.example.sakinademo1.data.repository

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.sakinademo1.data.model.ChannelType
import com.example.sakinademo1.data.model.ExtractedMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

object ExtractionRepository {

    private val _smsMessages = MutableStateFlow<List<ExtractedMessage>>(emptyList())
    val smsMessages: StateFlow<List<ExtractedMessage>> = _smsMessages.asStateFlow()

    private val _gmailMessages = MutableStateFlow<List<ExtractedMessage>>(emptyList())
    val gmailMessages: StateFlow<List<ExtractedMessage>> = _gmailMessages.asStateFlow()

    private val _allExtractedMessages = MutableStateFlow<List<ExtractedMessage>>(emptyList())
    val allExtractedMessages: StateFlow<List<ExtractedMessage>> = _allExtractedMessages.asStateFlow()

    private var smsObserver: ContentObserver? = null

    fun addSmsMessage(message: ExtractedMessage) {
        val current = _smsMessages.value.toMutableList()
        // Prevent duplicate IDs
        if (current.none { it.id == message.id || (it.body == message.body && it.sender == message.sender && Math.abs(it.timestamp - message.timestamp) < 2000) }) {
            current.add(0, message)
            _smsMessages.value = current
            updateCombinedList()
        }
    }

    fun setGmailMessages(messages: List<ExtractedMessage>) {
        _gmailMessages.value = messages
        updateCombinedList()
    }

    fun addGmailMessage(message: ExtractedMessage) {
        val current = _gmailMessages.value.toMutableList()
        if (current.none { it.id == message.id }) {
            current.add(0, message)
            _gmailMessages.value = current
            updateCombinedList()
        }
    }

    private fun updateCombinedList() {
        val combined = (_smsMessages.value + _gmailMessages.value)
            .sortedByDescending { it.timestamp }
        _allExtractedMessages.value = combined
    }

    /**
     * Agent 1: Real-time ContentObserver for automatic SMS inbox detection
     */
    fun startSmsContentObserver(context: Context) {
        if (smsObserver != null) return
        try {
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean, uri: Uri?) {
                    super.onChange(selfChange, uri)
                    Log.d("SakinaAgent1", "SMS ContentObserver triggered: $uri")
                    extractDeviceSmsInbox(context, limit = 20)
                }
            }
            context.contentResolver.registerContentObserver(
                Uri.parse("content://sms"),
                true,
                observer
            )
            smsObserver = observer
            Log.d("SakinaAgent1", "Registered SMS ContentObserver for real-time extraction")
        } catch (e: Exception) {
            Log.e("SakinaAgent1", "Failed to register SMS ContentObserver", e)
        }
    }

    /**
     * Agent 1: Extracts recent SMS messages from device inbox (content://sms/inbox)
     */
    fun extractDeviceSmsInbox(context: Context, limit: Int = 20) {
        val messages = mutableListOf<ExtractedMessage>()
        val inboxUri = Uri.parse("content://sms/inbox")

        try {
            val cursor = context.contentResolver.query(
                inboxUri,
                arrayOf("_id", "address", "body", "date"),
                null,
                null,
                "date DESC LIMIT $limit"
            )

            cursor?.use { c ->
                val idIndex = c.getColumnIndex("_id")
                val addressIndex = c.getColumnIndex("address")
                val bodyIndex = c.getColumnIndex("body")
                val dateIndex = c.getColumnIndex("date")

                while (c.moveToNext()) {
                    val id = if (idIndex != -1) c.getString(idIndex) else UUID.randomUUID().toString()
                    val sender = if (addressIndex != -1) c.getString(addressIndex) ?: "Unknown Sender" else "Unknown Sender"
                    val body = if (bodyIndex != -1) c.getString(bodyIndex) ?: "" else ""
                    val timestamp = if (dateIndex != -1) c.getLong(dateIndex) else System.currentTimeMillis()

                    messages.add(
                        ExtractedMessage(
                            id = id,
                            sender = sender,
                            body = body,
                            timestamp = timestamp,
                            channel = ChannelType.SMS
                        )
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (messages.isNotEmpty()) {
            _smsMessages.value = messages
            updateCombinedList()
        }
    }
}
