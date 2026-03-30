package com.example.wifi_direct.data.wifi

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.IntentFilter
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pManager
import android.net.wifi.p2p.WifiP2pInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class WifiP2pRepository(
    private val context: Context
) : WifiDirectActionListener {

    private val manager: WifiP2pManager? by lazy(LazyThreadSafetyMode.NONE) {
        context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    }

    private var channel: WifiP2pManager.Channel? = null
    private var receiver: WifiDirectBroadcastReceiver? = null

    // 1. Peer List State
    private val _peers = MutableStateFlow<List<WifiP2pDevice>>(emptyList())
    val peers: StateFlow<List<WifiP2pDevice>> = _peers.asStateFlow()

    // 2. Connection Status State (THIS WAS MISSING)
    private val _connectionStatus = MutableStateFlow("Idle")
    val connectionStatus: StateFlow<String> = _connectionStatus.asStateFlow()

    var isHost: Boolean = false
        private set // Only this class can change it

    var groupOwnerAddress: String? = null
        private set

    fun initialize() {
        channel = manager?.initialize(context, context.mainLooper, null)
        receiver = WifiDirectBroadcastReceiver(manager!!, channel!!, this)

        val intentFilter = IntentFilter().apply {
            addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
        }
        context.registerReceiver(receiver, intentFilter)
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery() {
        manager?.discoverPeers(channel, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                _connectionStatus.value = "Discovery Started"
            }
            override fun onFailure(reason: Int) {
                _connectionStatus.value = "Discovery Failed: $reason"
            }
        })
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(device: WifiP2pDevice) {
        val config = WifiP2pConfig().apply {
            deviceAddress = device.deviceAddress
        }
        manager?.connect(channel, config, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                _connectionStatus.value = "Connecting to ${device.deviceName}..."
            }
            override fun onFailure(reason: Int) {
                _connectionStatus.value = "Connection Failed"
            }
        })
    }

    fun cleanup() {
        try {
            context.unregisterReceiver(receiver)
        } catch (e: Exception) {
            // Already unregistered
        }
    }

    // --- Listener Implementation ---
    override fun onWifiStateChanged(enabled: Boolean) {
        if (!enabled) {
            _peers.value = emptyList()
            _connectionStatus.value = "Wi-Fi is Off"
        }
    }

    @SuppressLint("MissingPermission")
    override fun onPeersChanged() {
        manager?.requestPeers(channel) { peersList ->
            val devices = peersList.deviceList.toList()
            _peers.value = devices
            if (devices.isEmpty()) {
                _connectionStatus.value = "No devices found"
            } else {
                _connectionStatus.value = "Found ${devices.size} devices"
            }
        }
    }

    override fun onConnectionChanged() {
        manager?.requestConnectionInfo(channel) { info ->
            if (info.groupFormed && info.isGroupOwner) {
                // I AM THE HOST
                _connectionStatus.value = "Host (Connected)"
                isHost = true
                groupOwnerAddress = "192.168.49.1" // Standard Host IP
            } else if (info.groupFormed) {
                // I AM THE CLIENT
                _connectionStatus.value = "Client (Connected)"
                isHost = false
                groupOwnerAddress = info.groupOwnerAddress.hostAddress
            } else {
                // DISCONNECTED
                _connectionStatus.value = "Disconnected"
                isHost = false
                groupOwnerAddress = null
            }
        }
    }

    override fun onDeviceChanged() { }
}