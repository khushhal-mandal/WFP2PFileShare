package com.example.wifi_direct.data.wifi

interface WifiDirectActionListener {
    fun onWifiStateChanged(enabled: Boolean)
    fun onPeersChanged()
    fun onConnectionChanged()
    fun onDeviceChanged()
}