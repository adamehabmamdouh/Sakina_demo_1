package com.example.sakinademo1.data.gmail

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.sakinademo1.data.model.ChannelType
import com.example.sakinademo1.data.model.ExtractedMessage
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.gmail.Gmail
import com.google.api.services.gmail.GmailScopes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Collections
import java.util.UUID

class GmailHelper(private val context: Context) {

    private val gmailScope = Scope(GmailScopes.GMAIL_READONLY)

    val googleSignInClient: GoogleSignInClient by lazy {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(gmailScope)
            .build()
        GoogleSignIn.getClient(context, gso)
    }

    fun getSignedInAccount(): GoogleSignInAccount? {
        return GoogleSignIn.getLastSignedInAccount(context)
    }

    fun getSignInIntent(): Intent {
        return googleSignInClient.signInIntent
    }

    suspend fun fetchGmailMessages(account: GoogleSignInAccount): List<ExtractedMessage> = withContext(Dispatchers.IO) {
        val extractedList = mutableListOf<ExtractedMessage>()

        try {
            val credential = GoogleAccountCredential.usingOAuth2(
                context,
                Collections.singleton(GmailScopes.GMAIL_READONLY)
            )
            credential.selectedAccount = account.account

            val service = Gmail.Builder(
                NetHttpTransport(),
                GsonFactory.getDefaultInstance(),
                credential
            )
                .setApplicationName("Sakina Scam Protection")
                .build()

            // List recent 15 inbox messages
            val response = service.users().messages().list("me")
                .setQ("label:INBOX")
                .setMaxResults(15L)
                .execute()

            val messages = response.messages ?: emptyList()

            for (msgItem in messages) {
                try {
                    val message = service.users().messages().get("me", msgItem.id).execute()
                    val headers = message.payload?.headers ?: emptyList()

                    var subject = "No Subject"
                    var sender = account.email ?: "Gmail User"
                    var dateStr = ""

                    for (header in headers) {
                        when (header.name.lowercase()) {
                            "subject" -> subject = header.value
                            "from" -> sender = header.value
                            "date" -> dateStr = header.value
                        }
                    }

                    val snippet = message.snippet ?: ""
                    val internalDate = message.internalDate ?: System.currentTimeMillis()

                    extractedList.add(
                        ExtractedMessage(
                            id = msgItem.id ?: UUID.randomUUID().toString(),
                            sender = sender,
                            body = if (snippet.isNotBlank()) snippet else "Subject: $subject",
                            timestamp = internalDate,
                            channel = ChannelType.GMAIL,
                            subject = subject
                        )
                    )
                } catch (e: Exception) {
                    Log.e("GmailHelper", "Error parsing message ID ${msgItem.id}", e)
                }
            }
        } catch (e: Exception) {
            Log.e("GmailHelper", "Gmail API fetch failed or required OAuth credentials", e)
            throw e
        }

        return@withContext extractedList
    }

    /**
     * Demo / Simulated Gmail extraction generator for offline testing
     */
    fun getSampleGmailMessages(): List<ExtractedMessage> {
        val now = System.currentTimeMillis()
        return listOf(
            ExtractedMessage(
                id = "gmail-sample-1",
                sender = "security-alert@bank-verify-sa.net",
                subject = "تنبيه أمني عاجل: تم تجميد حسابك البنكي",
                body = "عزيزي العميل، تم رصد نشاط غير عادي في حسابك. يرجى تزويدنا برقم الهوية الوطنية ورمز التحقق OTP لتفادي الإيقاف: http://bank-verify-sa.net/login",
                timestamp = now - 3600000 * 2,
                channel = ChannelType.GMAIL
            ),
            ExtractedMessage(
                id = "gmail-sample-2",
                sender = "service@national-portal.com",
                subject = "تحديث بيانات الهوية الوطنية",
                body = "نحيطكم علماً بضرورة تحديث رقم الهوية الوطنية وكلمة المرور عبر الرابط المرفق خلال 24 ساعة لتجنب الغرامة.",
                timestamp = now - 3600000 * 6,
                channel = ChannelType.GMAIL
            ),
            ExtractedMessage(
                id = "gmail-sample-3",
                sender = "support@store-orders.sa",
                subject = "تأكيد طلب الشراء #9482",
                body = "شكراً لتسوقكم معنا. تم تسجيل طلبكم رقم #9482 بنجاح وسيتم توصيله خلال يومين عمل.",
                timestamp = now - 3600000 * 24,
                channel = ChannelType.GMAIL
            )
        )
    }
}
