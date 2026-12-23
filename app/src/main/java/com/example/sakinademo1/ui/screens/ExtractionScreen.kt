package com.example.sakinademo1.ui.screens

import android.Manifest
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.sakinademo1.data.gmail.GmailHelper
import com.example.sakinademo1.data.model.ChannelType
import com.example.sakinademo1.data.model.ExtractedMessage
import com.example.sakinademo1.ui.ExtractionViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtractionScreen(
    viewModel: ExtractionViewModel = viewModel()
) {
    val context = LocalContext.current

    val allMessages by viewModel.allExtractedList.collectAsState()
    val smsMessages by viewModel.smsList.collectAsState()
    val gmailMessages by viewModel.gmailList.collectAsState()

    var selectedTabIndex by remember { mutableIntStateOf(0) }

    // Launcher for SMS Permissions
    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.RECEIVE_SMS] == true ||
                permissions[Manifest.permission.READ_SMS] == true
        viewModel.onSmsPermissionChanged(granted, context)
    }

    // Launcher for Google Sign-In
    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.handleGoogleSignInResult(result.data, context)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.checkPermissions(context)
        viewModel.initGoogleSignIn(context)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Sakina (سكينة)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                        Text(
                            text = "Agent 1: SMS & Gmail Extraction",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                actions = {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF4CAF50).copy(alpha = 0.2f),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(Color(0xFF2E7D32), CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Agent 1 Active",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1B5E20)
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.surface)
        ) {
            // Pipeline Summary Header
            SummaryStatsCard(
                totalCount = allMessages.size,
                smsCount = smsMessages.size,
                gmailCount = gmailMessages.size
            )

            // Tabs Header
            TabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Tab(
                    selected = selectedTabIndex == 0,
                    onClick = { selectedTabIndex = 0 },
                    text = { Text("Combined Feed (${allMessages.size})") },
                    icon = { Icon(Icons.Default.RssFeed, contentDescription = null) }
                )
                Tab(
                    selected = selectedTabIndex == 1,
                    onClick = { selectedTabIndex = 1 },
                    text = { Text("SMS (${smsMessages.size})") },
                    icon = { Icon(Icons.Default.Sms, contentDescription = null) }
                )
                Tab(
                    selected = selectedTabIndex == 2,
                    onClick = { selectedTabIndex = 2 },
                    text = { Text("Gmail (${gmailMessages.size})") },
                    icon = { Icon(Icons.Default.Email, contentDescription = null) }
                )
            }

            // Tab Content
            when (selectedTabIndex) {
                0 -> CombinedFeedTab(
                    messages = allMessages,
                    onSimulateSms = { viewModel.injectSimulatedSms() },
                    onLoadSampleGmail = { viewModel.loadSampleGmailData(context) }
                )
                1 -> SmsChannelTab(
                    messages = smsMessages,
                    isPermissionGranted = viewModel.isSmsPermissionGranted,
                    onRequestPermission = {
                        smsPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.RECEIVE_SMS,
                                Manifest.permission.READ_SMS
                            )
                        )
                    },
                    onRefreshInbox = { viewModel.readDeviceSmsInbox(context) },
                    onSimulateSms = { viewModel.injectSimulatedSms() }
                )
                2 -> GmailChannelTab(
                    messages = gmailMessages,
                    googleAccount = viewModel.googleAccount,
                    isSyncing = viewModel.isSyncingGmail,
                    errorMessage = viewModel.gmailErrorMessage,
                    onSignIn = {
                        val helper = GmailHelper(context)
                        googleSignInLauncher.launch(helper.getSignInIntent())
                    },
                    onSignOut = { viewModel.signOutGmail(context) },
                    onFetchGmail = { viewModel.fetchGmailMessages(context) },
                    onLoadSampleGmail = { viewModel.loadSampleGmailData(context) }
                )
            }
        }
    }
}

@Composable
fun SummaryStatsCard(totalCount: Int, smsCount: Int, gmailCount: Int) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Agent 1: Extraction Pipeline Overview",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Captures incoming SMS broadcasts & Gmail API emails in real-time for Agent 2 scoring.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatBadge(label = "Total Captured", count = "$totalCount", color = MaterialTheme.colorScheme.primary)
                StatBadge(label = "SMS Channel", count = "$smsCount", color = Color(0xFF0288D1))
                StatBadge(label = "Gmail Channel", count = "$gmailCount", color = Color(0xFFD32F2F))
            }
        }
    }
}

@Composable
fun StatBadge(label: String, count: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.12f),
        modifier = Modifier.padding(end = 4.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(text = count, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = color)
            Text(text = label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun CombinedFeedTab(
    messages: List<ExtractedMessage>,
    onSimulateSms: () -> Unit,
    onLoadSampleGmail: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Live Stream (Agent 1 Output)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Row {
                OutlinedButton(
                    onClick = onSimulateSms,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.AddComment, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Test SMS", fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.width(6.dp))
                OutlinedButton(
                    onClick = onLoadSampleGmail,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.MarkEmailRead, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Test Gmail", fontSize = 12.sp)
                }
            }
        }

        if (messages.isEmpty()) {
            EmptyStateView(
                title = "No Messages Extracted Yet",
                description = "Agent 1 is waiting for incoming SMS broadcasts or Gmail API sync. Use the test buttons above to simulate incoming messages."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    ExtractedMessageCard(message = msg)
                }
            }
        }
    }
}

@Composable
fun SmsChannelTab(
    messages: List<ExtractedMessage>,
    isPermissionGranted: Boolean,
    onRequestPermission: () -> Unit,
    onRefreshInbox: () -> Unit,
    onSimulateSms: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isPermissionGranted) Color(0xFFE8F5E9) else Color(0xFFFFF3E0)
            )
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isPermissionGranted) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (isPermissionGranted) Color(0xFF2E7D32) else Color(0xFFE65100)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isPermissionGranted) "SMS Extraction Receiver Active" else "SMS Permission Required",
                        fontWeight = FontWeight.Bold,
                        color = if (isPermissionGranted) Color(0xFF1B5E20) else Color(0xFFE65100)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isPermissionGranted)
                        "Agent 1 automatically intercepts all incoming SMS broadcasts on this device in real-time."
                    else
                        "Please grant RECEIVE_SMS permission so Sakina can monitor incoming SMS threats.",
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row {
                    if (!isPermissionGranted) {
                        Button(onClick = onRequestPermission) {
                            Text("Grant SMS Permission")
                        }
                    } else {
                        Button(onClick = onRefreshInbox) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Read Device SMS Inbox")
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(onClick = onSimulateSms) {
                        Text("Simulate Incoming SMS")
                    }
                }
            }
        }

        if (messages.isEmpty()) {
            EmptyStateView(
                title = "No SMS Messages Extracted",
                description = "Tap 'Read Device SMS Inbox' or 'Simulate Incoming SMS' to test Agent 1 extraction."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    ExtractedMessageCard(message = msg)
                }
            }
        }
    }
}

@Composable
fun GmailChannelTab(
    messages: List<ExtractedMessage>,
    googleAccount: com.google.android.gms.auth.api.signin.GoogleSignInAccount?,
    isSyncing: Boolean,
    errorMessage: String?,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onFetchGmail: () -> Unit,
    onLoadSampleGmail: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Gmail API Extraction Agent",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))

                if (googleAccount != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = googleAccount.displayName ?: "Google User",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = googleAccount.email ?: "",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row {
                        Button(
                            onClick = onFetchGmail,
                            enabled = !isSyncing
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Fetching Gmail...")
                            } else {
                                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sync Gmail API")
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(onClick = onSignOut) {
                            Text("Sign Out")
                        }
                    }
                } else {
                    Text(
                        text = "Sign in with your Google Account to grant read-only access to Gmail API for Sakina threat monitoring.",
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row {
                        Button(onClick = onSignIn) {
                            Icon(Icons.Default.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Google Sign-In (Gmail API)")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(onClick = onLoadSampleGmail) {
                            Text("Load Sample Emails")
                        }
                    }
                }

                AnimatedVisibility(visible = errorMessage != null) {
                    Column {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = errorMessage ?: "",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            }
        }

        if (messages.isEmpty()) {
            EmptyStateView(
                title = "No Gmail Emails Extracted",
                description = "Click 'Google Sign-In (Gmail API)' or 'Load Sample Emails' to fetch emails into Agent 1."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    ExtractedMessageCard(message = msg)
                }
            }
        }
    }
}

@Composable
fun ExtractedMessageCard(message: ExtractedMessage) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Channel Tag
                val (channelBg, channelTextColor, icon) = when (message.channel) {
                    ChannelType.SMS -> Triple(Color(0xFFE1F5FE), Color(0xFF0288D1), Icons.Default.Sms)
                    ChannelType.GMAIL -> Triple(Color(0xFFFFEBEE), Color(0xFFD32F2F), Icons.Default.Email)
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = channelBg
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Icon(icon, contentDescription = null, tint = channelTextColor, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = message.channel.name,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = channelTextColor
                        )
                    }
                }

                Text(
                    text = message.formattedTime,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Sender Information
            Text(
                text = "From: ${message.sender}",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Subject Header if present
            if (!message.subject.isNull_or_empty()) {
                Text(
                    text = "Subject: ${message.subject}",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Message Body Text (Arabic & English supported)
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = message.body,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(10.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Agent 1 Tag
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = message.extractedBy,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

private fun String?.isNull_or_empty(): Boolean = this == null || this.isEmpty()

@Composable
fun EmptyStateView(title: String, description: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.Inbox,
                contentDescription = null,
                modifier = Modifier.size(54.dp),
                tint = MaterialTheme.colorScheme.outline
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
