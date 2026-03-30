package com.example.wifi_direct.presentation.viewmodel

import android.app.Application
import android.net.Uri
import android.net.wifi.p2p.WifiP2pDevice
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.wifi_direct.data.wifi.TransferManager
import com.example.wifi_direct.data.wifi.WifiP2pRepository
import com.example.wifi_direct.domain.model.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WifiP2pViewModel(
    private val app: Application,
    private val repository: WifiP2pRepository
) : AndroidViewModel(app) {

    val peers: StateFlow<List<WifiP2pDevice>> = repository.peers
    val connectionStatus: StateFlow<String> = repository.connectionStatus

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _uiState = MutableStateFlow("Idle")
    val uiState: StateFlow<String> = _uiState.asStateFlow()

    private var targetIp: String? = null

    init {
        repository.initialize()
        startMonitoringConnection()
    }

    private fun startMonitoringConnection() {
        viewModelScope.launch {
            repository.connectionStatus.collect { status ->
                if (status.contains("Connected")) {
                    startChatServer()
                    startFileServer()
                    // If Client, we know Host IP immediately
                    if (!status.contains("Host")) {
                        targetIp = repository.groupOwnerAddress
                    }
                }
            }
        }
    }

    // --- 1. Chat Server (Receiver) ---
    private fun startChatServer() {
        viewModelScope.launch(Dispatchers.IO) {
            val result = TransferManager.startChatServer()
            if (result != null) {
                val (message, senderIp) = result

                // Add "From Them" message to history
                val newMessage = ChatMessage(
                    message = message,
                    isFromMe = false,
                    isFile = false
                )
                _messages.value = _messages.value + newMessage

                // Host saves the Client IP here
                if (targetIp == null) targetIp = senderIp
                startChatServer()
            }
        }
    }

    // --- 2. File Server (Receiver) ---
    private fun startFileServer() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.value = "File Server Ready..."
            val filePath = TransferManager.startFileServer(getApplication())

            if (filePath != null) {
                // Add "File Received" message to history with the PATH
                val newMessage = ChatMessage(
                    message = "File received",
                    isFromMe = false,
                    isFile = true,
                    filePath = filePath // Important: Save path so we can open it!
                )
                _messages.value = _messages.value + newMessage
                _uiState.value = "File Saved!"

                // Restart server to listen for next file
                startFileServer()
            }
        }
    }

    // --- 3. Send Message (TEXT ONLY) ---
    fun sendMessage(text: String) {
        val isHost = connectionStatus.value.contains("Host")
        val destinationIp = if (isHost) targetIp else repository.groupOwnerAddress

        if (destinationIp != null) {
            viewModelScope.launch(Dispatchers.IO) {
                TransferManager.sendMessage(destinationIp, text)

                // Add to history
                val newMessage = ChatMessage(
                    message = text,
                    isFromMe = true,
                    isFile = false
                )
                _messages.value = _messages.value + newMessage
            }
        } else {
            val errorMsg = ChatMessage(message = "Wait for client to connect...", isFromMe = true)
            _messages.value = _messages.value + errorMsg
        }
    }

    // --- 4. Send File (FILE ONLY) ---
    fun sendFile(uri: Uri) {
        val isHost = connectionStatus.value.contains("Host")
        val destinationIp = if (isHost) targetIp else repository.groupOwnerAddress

        if (destinationIp != null) {
            viewModelScope.launch(Dispatchers.IO) {
                _uiState.value = "Sending File..."
                TransferManager.sendFile(getApplication(), uri, destinationIp)
                _uiState.value = "File Sent!"

                // Add to history
                val newMessage = ChatMessage(
                    message = "File sent",
                    isFromMe = true,
                    isFile = true,
                    filePath = null // We don't open files we just sent
                )
                _messages.value = _messages.value + newMessage
            }
        } else {
            _uiState.value = "Wait for connection..."
        }
    }

    // --- Boilerplate ---
    fun startDiscovery() = repository.startDiscovery()
    fun connectToDevice(device: WifiP2pDevice) = repository.connectToDevice(device)
    override fun onCleared() { super.onCleared(); repository.cleanup() }
}

class WifiP2pViewModelFactory(
    private val app: Application,
    private val repository: WifiP2pRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(WifiP2pViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return WifiP2pViewModel(app, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}