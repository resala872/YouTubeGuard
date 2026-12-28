package com.youtubeguard.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    YouTubeGuardApp()
                }
            }
        }
    }
}

@Composable
fun YouTubeGuardApp() {
    val context = LocalContext.current
    val prefs = remember { GuardPreferences(context) }

    var isUnlocked by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }

    if (!isUnlocked) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "YouTube Guard",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "أدخل رمز الوالدين للمتابعة (الافتراضي: 1234)",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = pinInput,
                onValueChange = {
                    pinInput = it
                    pinError = false
                },
                label = { Text("رمز PIN") },
                visualTransformation = PasswordVisualTransformation(),
                isError = pinError,
                singleLine = true
            )
            if (pinError) {
                Text(
                    text = "الرمز غير صحيح",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    if (pinInput == prefs.parentPin) {
                        isUnlocked = true
                    } else {
                        pinError = true
                    }
                }
            ) {
                Text("دخول")
            }
        }
    } else {
        ParentDashboard(prefs = prefs)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParentDashboard(prefs: GuardPreferences) {
    val context = LocalContext.current
    var serviceEnabled by remember { mutableStateOf(isAccessibilityServiceEnabled(context)) }
    var whitelistMode by remember { mutableStateOf(prefs.isWhitelistModeEnabled) }
    var logs by remember { mutableStateOf(prefs.getLast24HoursLogs()) }
    var approved by remember { mutableStateOf(prefs.getApprovedChannels().toList().sorted()) }
    var blocked by remember { mutableStateOf(prefs.getBlockedChannels().toList().sorted()) }
    var newChannelInput by remember { mutableStateOf("") }

    fun refreshAll() {
        serviceEnabled = isAccessibilityServiceEnabled(context)
        logs = prefs.getLast24HoursLogs()
        approved = prefs.getApprovedChannels().toList().sorted()
        blocked = prefs.getBlockedChannels().toList().sorted()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("تقرير اليوتيوب (24 ساعة)") },
                actions = {
                    IconButton(onClick = { refreshAll() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "تحديث")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Accessibility Service Status Card
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (serviceEnabled)
                            MaterialTheme.colorScheme.primaryContainer
                        else
                            MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (serviceEnabled) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (serviceEnabled) "خدمة المراقبة مفعّلة" else "خدمة المراقبة متوقفة",
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (serviceEnabled)
                                        "يتم رصد قنوات اليوتيوب وحظر غير المعتمد"
                                    else
                                        "فعّل خدمة إمكانية الوصول لبدء المراقبة",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        if (!serviceEnabled) {
                            Button(
                                onClick = {
                                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                }
                            ) {
                                Text("تفعيل")
                            }
                        }
                    }
                }
            }

            // Whitelist Mode Toggle
            item {
                Card {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "حظر تلقائي للقنوات غير المعتمدة",
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "إغلاق أي قناة غير موجودة في قائمة السماح تلقائياً",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = whitelistMode,
                            onCheckedChange = {
                                whitelistMode = it
                                prefs.isWhitelistModeEnabled = it
                            }
                        )
                    }
                }
            }

            // Add channel manually
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newChannelInput,
                        onValueChange = { newChannelInput = it },
                        label = { Text("اسم قناة للسماح بها") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            if (newChannelInput.isNotBlank()) {
                                prefs.approveChannel(newChannelInput)
                                newChannelInput = ""
                                refreshAll()
                            }
                        }
                    ) {
                        Text("إضافة")
                    }
                }
            }

            // 24-Hour Report Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "القنوات المشاهدة آخر 24 ساعة (${logs.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (logs.isNotEmpty()) {
                        TextButton(onClick = {
                            prefs.clearLogs()
                            refreshAll()
                        }) {
                            Text("مسح السجل")
                        }
                    }
                }
            }

            if (logs.isEmpty()) {
                item {
                    Text(
                        text = "لا توجد مشاهدات مسجلة في آخر 24 ساعة.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(logs) { entry ->
                    val isApproved = approved.any { it.equals(entry.channelName, ignoreCase = true) }
                    val isBlocked = blocked.any { it.equals(entry.channelName, ignoreCase = true) }
                    val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault())
                        .format(Date(entry.lastWatchedMs))

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = entry.channelName,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "المشاهدات: ${entry.watchCount} • $timeStr",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        prefs.approveChannel(entry.channelName)
                                        refreshAll()
                                    },
                                    enabled = !isApproved
                                ) {
                                    Text(if (isApproved) "معتمدة ✓" else "سماح")
                                }
                                OutlinedButton(
                                    onClick = {
                                        prefs.blockChannel(entry.channelName)
                                        refreshAll()
                                    },
                                    enabled = !isBlocked
                                ) {
                                    Text(if (isBlocked) "محظورة ✕" else "حظر")
                                }
                            }
                        }
                    }
                }
            }

            // Approved Channels List
            if (approved.isNotEmpty()) {
                item {
                    Text(
                        text = "القنوات المعتمدة (${approved.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(approved) { ch ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = ch)
                        IconButton(onClick = {
                            prefs.removeChannelFromLists(ch)
                            refreshAll()
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "إزالة")
                        }
                    }
                }
            }
        }
    }
}

fun isAccessibilityServiceEnabled(context: Context): Boolean {
    val expectedComponent = "${context.packageName}/${YouTubeMonitorService::class.java.name}"
    val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    val splitter = TextUtils.SimpleStringSplitter(':')
    splitter.setString(enabledServices)
    while (splitter.hasNext()) {
        if (splitter.next().equals(expectedComponent, ignoreCase = true)) {
            return true
        }
    }
    return false
}
