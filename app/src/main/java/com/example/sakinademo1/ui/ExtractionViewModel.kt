package com.example.sakinademo1.ui

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sakinademo1.data.gmail.GmailHelper
import com.example.sakinademo1.data.model.ChannelType
import com.example.sakinademo1.data.model.ExtractedMessage
import com.example.sakinademo1.data.repository.ExtractionRepository
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.common.api.ApiException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

class ExtractionViewModel : ViewModel() {

    val smsList: StateFlow<List<ExtractedMessage>> = ExtractionRepository.smsMessages
    val gmailList: StateFlow<List<ExtractedMessage>> = ExtractionRepository.gmailMessages
    val allExtractedList: StateFlow<List<ExtractedMessage>> = ExtractionRepository.allExtractedMessages

    var isSmsPermissionGranted by mutableStateOf(false)
        private set

    var googleAccount by mutableStateOf<GoogleSignInAccount?>(null)
        private set

    var isSyncingGmail by mutableStateOf(false)
        private set

    var gmailErrorMessage by mutableStateOf<String?>(null)
        private set

    private var autoGmailSyncJob: Job? = null

    fun checkPermissions(context: Context) {
        val hasReceive = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.RECEIVE_SMS
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        val hasRead = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.READ_SMS
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        val granted = hasReceive || hasRead
        isSmsPermissionGranted = granted

        if (granted) {
            ExtractionRepository.startSmsContentObserver(context.applicationContext)
            readDeviceSmsInbox(context)
        }
    }

    fun onSmsPermissionChanged(granted: Boolean, context: Context) {
        isSmsPermissionGranted = granted
        if (granted) {
            ExtractionRepository.startSmsContentObserver(context.applicationContext)
            readDeviceSmsInbox(context)
        }
    }

    fun readDeviceSmsInbox(context: Context) {
        viewModelScope.launch {
            ExtractionRepository.extractDeviceSmsInbox(context)
        }
    }

    fun initGoogleSignIn(context: Context) {
        val helper = GmailHelper(context)
        val account = helper.getSignedInAccount()
        googleAccount = account
        if (account != null) {
            startAutoGmailSync(context)
        }
    }

    fun handleGoogleSignInResult(intent: Intent?, context: Context) {
        val task = GoogleSignIn.getSignedInAccountFromIntent(intent)
        try {
            val account = task.getResult(ApiException::class.java)
            googleAccount = account
            gmailErrorMessage = null
            fetchGmailMessages(context)
            startAutoGmailSync(context)
        } catch (e: ApiException) {
            gmailErrorMessage = "Google Sign-In status code: ${e.statusCode}"
            Log.e("GmailAuth", "Sign in failed", e)
        }
    }

    fun fetchGmailMessages(context: Context) {
        val account = googleAccount ?: return
        viewModelScope.launch {
            isSyncingGmail = true
            gmailErrorMessage = null
            val helper = GmailHelper(context)
            try {
                val messages = helper.fetchGmailMessages(account)
                ExtractionRepository.setGmailMessages(messages)
                if (messages.isEmpty()) {
                    gmailErrorMessage = "Gmail API connected! 0 messages found in INBOX."
                }
            } catch (e: Exception) {
                Log.e("GmailFetch", "Error fetching real Gmail messages", e)
                gmailErrorMessage = "Gmail API Exception: ${e.localizedMessage ?: e.javaClass.simpleName}"
            } finally {
                isSyncingGmail = false
            }
        }
    }

    /**
     * Agent 1: Real-time background sync loop for Gmail API (polls every 10 seconds)
     */
    fun startAutoGmailSync(context: Context) {
        autoGmailSyncJob?.cancel()
        autoGmailSyncJob = viewModelScope.launch {
            while (isActive) {
                delay(10000) // Auto sync every 10 seconds
                val account = googleAccount ?: break
                try {
                    val helper = GmailHelper(context)
                    val messages = helper.fetchGmailMessages(account)
                    if (messages.isNotEmpty()) {
                        ExtractionRepository.setGmailMessages(messages)
                    }
                } catch (e: Exception) {
                    Log.d("SakinaAgent1", "Auto Gmail sync check: ${e.localizedMessage}")
                }
            }
        }
    }

    fun loadSampleGmailData(context: Context) {
        val helper = GmailHelper(context)
        ExtractionRepository.setGmailMessages(helper.getSampleGmailMessages())
        gmailErrorMessage = null
    }

    fun injectSimulatedSms() {
        val sampleSms = ExtractedMessage(
            id = UUID.randomUUID().toString(),
            sender = "BANK-ALERT",
            body = "عزيزي العميل، تم إيقاف بطاقتك الائتمانية. يرجى إدخال كلمة المرور ورمز OTP وتفاصيل الحساب على الرابط: http://secure-bank-sa.com/verify",
            timestamp = System.currentTimeMillis(),
            channel = ChannelType.SMS
        )
        ExtractionRepository.addSmsMessage(sampleSms)
    }

    fun signOutGmail(context: Context) {
        autoGmailSyncJob?.cancel()
        val helper = GmailHelper(context)
        helper.googleSignInClient.signOut().addOnCompleteListener {
            googleAccount = null
            ExtractionRepository.setGmailMessages(emptyList())
            gmailErrorMessage = null
        }
    }
}
