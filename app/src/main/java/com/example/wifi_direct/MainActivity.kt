package com.example.wifi_direct

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.wifi_direct.data.wifi.WifiP2pRepository
import com.example.wifi_direct.presentation.home.AppNavigation
import com.example.wifi_direct.presentation.viewmodel.WifiP2pViewModel
import com.example.wifi_direct.presentation.viewmodel.WifiP2pViewModelFactory

class MainActivity : ComponentActivity() {

    // 1. Define the permissions we need based on Android Version
    private val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        // Android 13+ (API 33) needs these:
        arrayOf(
            Manifest.permission.NEARBY_WIFI_DEVICES,
            Manifest.permission.ACCESS_FINE_LOCATION // Still often needed for P2P groups
        )
    } else {
        // Android 12 and below needs these:
        arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_WIFI_STATE,
            Manifest.permission.CHANGE_WIFI_STATE
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 2. Create the Repository
        val repository = WifiP2pRepository(this)

        // 3. Check/Request Permissions immediately on launch
        if (!hasPermissions()) {
            requestPermissionsLauncher.launch(permissions)
        }

        setContent {
            // 4. Create the ViewModel using our Factory
            // FIX: We must pass 'application' as the first argument now!
            // In MainActivity.kt inside setContent { ... }

            val viewModel: WifiP2pViewModel = viewModel(
                factory = WifiP2pViewModelFactory(application, repository)
            )

// REPLACE THIS:
// HomeScreen(viewModel = viewModel)

// WITH THIS:
            AppNavigation(viewModel = viewModel)
        }
    }

    // Helper to check if we already have permissions
    private fun hasPermissions(): Boolean {
        return permissions.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    // Register the permission callback
    private val requestPermissionsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { perms ->
            val allGranted = perms.all { it.value }
            if (allGranted) {
                Toast.makeText(this, "Permissions Granted! You can scan now.", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Permissions Denied. App won't work.", Toast.LENGTH_LONG).show()
            }
        }
}