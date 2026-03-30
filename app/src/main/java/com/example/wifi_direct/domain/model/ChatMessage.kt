package com.example.wifi_direct.domain.model

data class ChatMessage(
    val message: String,
    val isFromMe: Boolean,
    val isFile: Boolean = false,
    val filePath: String? = null // New field to store the actual file location
)