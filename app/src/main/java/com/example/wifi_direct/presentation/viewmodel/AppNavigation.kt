package com.example.wifi_direct.presentation.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.wifi_direct.domain.model.ChatMessage
import com.example.wifi_direct.presentation.viewmodel.WifiP2pViewModel

@Composable
fun AppNavigation(viewModel: WifiP2pViewModel) {
    val navController = rememberNavController()
    val connectionStatus by viewModel.connectionStatus.collectAsState()

    LaunchedEffect(connectionStatus) {
        if (connectionStatus.contains("Connected")) {
            navController.navigate("chat") {
                popUpTo("discovery") { inclusive = true }
            }
        }
    }

    NavHost(navController = navController, startDestination = "discovery") {
        composable("discovery") { DiscoveryScreen(viewModel) }
        composable("chat") { ChatScreen(viewModel) }
    }
}

@Composable
fun DiscoveryScreen(viewModel: WifiP2pViewModel) {
    val peers by viewModel.peers.collectAsState()
    val state by viewModel.uiState.collectAsState()

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Wi-Fi Direct Scanner", style = MaterialTheme.typography.headlineMedium)
        Text("Status: $state", color = Color.Gray)
        Spacer(modifier = Modifier.height(16.dp))

        Button(onClick = { viewModel.startDiscovery() }, modifier = Modifier.fillMaxWidth()) {
            Text("Scan for Devices")
        }

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn {
            items(peers) { device ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(4.dp).clickable { viewModel.connectToDevice(device) },
                    elevation = CardDefaults.cardElevation(4.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(device.deviceName ?: "Unknown", style = MaterialTheme.typography.titleMedium)
                        Text(device.deviceAddress, style = MaterialTheme.typography.bodySmall)
                        Text(getDeviceStatus(device.status), color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
fun ChatScreen(viewModel: WifiP2pViewModel) {
    val messages by viewModel.messages.collectAsState()
    var text by remember { mutableStateOf("") }
    val context = LocalContext.current

    // We reverse the list for the UI so the newest message is at the bottom (index 0)
    val reversedMessages = remember(messages) { messages.reversed() }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { viewModel.sendFile(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFECE5DD)) // WhatsApp-like beige background
            .imePadding()
    ) {

        // 1. Chat List
        LazyColumn(
            modifier = Modifier.weight(1f).padding(8.dp),
            reverseLayout = true // CRITICAL FIX: This anchors items to the bottom
        ) {
            items(reversedMessages) { msg ->
                ChatBubble(
                    message = msg,
                    onOpenFile = { uriString ->
                        openFile(context, uriString)
                    }
                )
            }
        }

        // 2. Input Area
        Row(
            modifier = Modifier.fillMaxWidth().background(Color.White).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { launcher.launch("*/*") }) {
                Icon(Icons.Default.Add, contentDescription = "Attach")
            }

            TextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Type a message...") },
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                shape = RoundedCornerShape(24.dp)
            )

            IconButton(onClick = {
                if (text.isNotBlank()) {
                    viewModel.sendMessage(text)
                    text = ""
                }
            }) {
                Icon(Icons.Default.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun ChatBubble(
    message: ChatMessage,
    onOpenFile: (String) -> Unit
) {
    val isMe = message.isFromMe

    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        contentAlignment = if (isMe) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isMe) Color(0xFFDCF8C6) else Color.White, // WhatsApp Green for me
            shadowElevation = 2.dp,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (message.isFile) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("📄 ", style = MaterialTheme.typography.titleMedium)
                        Text(if(isMe) "File Sent" else "File Received", style = MaterialTheme.typography.labelLarge)
                    }

                    // Show Open Button only if it's a file path (content://)
                    if (message.filePath != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { onOpenFile(message.filePath) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Black.copy(alpha=0.1f), contentColor = Color.Black),
                            modifier = Modifier.height(36.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp)
                        ) {
                            Text("Open", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                } else {
                    Text(
                        text = message.message,
                        color = Color.Black
                    )
                }
            }
        }
    }
}

// --- FIX: Open File using Content URI ---
fun openFile(context: Context, uriString: String) {
    try {
        val uri = Uri.parse(uriString)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "*/*") // Let Android figure out the app
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

fun getDeviceStatus(status: Int): String {
    return when (status) {
        0 -> "Connected"
        1 -> "Invited"
        2 -> "Failed"
        3 -> "Available"
        4 -> "Unavailable"
        else -> "Unknown"
    }
}