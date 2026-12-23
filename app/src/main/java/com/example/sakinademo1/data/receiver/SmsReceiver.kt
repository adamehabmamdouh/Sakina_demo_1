package com.example.sakinademo1.data.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.SmsMessage
import android.util.Log
import com.example.sakinademo1.data.model.ChannelType
import com.example.sakinademo1.data.model.ExtractedMessage
import com.example.sakinademo1.data.repository.ExtractionRepository
import java.util.UUID

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "android.provider.Telephony.SMS_RECEIVED") {
            val bundle = intent.extras ?: return
            try {
                val pdus = bundle.get("pdus") as? Array<*> ?: return
                val format = bundle.getString("format")

                val fullBody = StringBuilder()
                var senderAddress = "Unknown"
                var timestamp = System.currentTimeMillis()

                for (pdu in pdus) {
                    val pduBytes = pdu as? ByteArray ?: continue
                    val smsMessage = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                        SmsMessage.createFromPdu(pduBytes, format)
                    } else {
                        @Suppress("DEPRECATION")
                        SmsMessage.createFromPdu(pduBytes)
                    }

                    if (smsMessage != null) {
                        senderAddress = smsMessage.displayOriginatingAddress ?: smsMessage.originatingAddress ?: "Unknown"
                        fullBody.append(smsMessage.messageBody)
                        timestamp = smsMessage.timestampMillis
                    }
                }

                if (fullBody.isNotEmpty()) {
                    val extractedSms = ExtractedMessage(
                        id = UUID.randomUUID().toString(),
                        sender = senderAddress,
                        body = fullBody.toString(),
                        timestamp = timestamp,
                        channel = ChannelType.SMS
                    )

                    Log.d("SakinaAgent1", "SMS Extracted by Agent 1: $extractedSms")
                    ExtractionRepository.addSmsMessage(extractedSms)
                }

            } catch (e: Exception) {
                Log.e("SakinaAgent1", "Error extracting incoming SMS", e)
            }
        }
    }
}
