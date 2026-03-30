package com.example.wifi_direct.domain.model

data class WifiP2pDeviceModel(
    val name: String,
    val address: String,
    val status: Int // Connected, Invited, Failed, Available
)