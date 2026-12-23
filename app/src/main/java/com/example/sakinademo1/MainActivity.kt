package com.example.sakinademo1

import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.sakinademo1.data.receiver.SmsReceiver
import com.example.sakinademo1.ui.screens.ExtractionScreen
import com.example.sakinademo1.ui.theme.SakinaDemo1Theme

class MainActivity : ComponentActivity() {

    private val smsReceiver = SmsReceiver()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Register dynamic SmsReceiver for instant live SMS extraction
        try {
            val filter = IntentFilter("android.provider.Telephony.SMS_RECEIVED")
            filter.priority = 999
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(smsReceiver, filter, RECEIVER_EXPORTED)
            } else {
                registerReceiver(smsReceiver, filter)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        setContent {
            SakinaDemo1Theme {
                ExtractionScreen()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(smsReceiver)
        } catch (e: Exception) {
            // Receiver might not be registered
        }
    }
}
