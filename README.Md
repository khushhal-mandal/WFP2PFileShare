# Wi-Fi Direct File Share & Chat

A high-speed Android application designed for offline device-to-device communication using Wi-Fi Direct (Peer-to-Peer). This app enables users to establish a direct, high-bandwidth connection to transfer large files and chat in real-time, offering significantly faster transfer rates and a wider range compared to standard Bluetooth.

## 🚀 Features

* **High-Speed File Transfer:** Quickly and securely share large documents, images, videos, and custom files utilizing the high throughput of Wi-Fi P2P.
* **Real-Time Chat:** Integrated messaging system to communicate seamlessly with the connected peer.
* **No Router Required:** Creates a local P2P group between devices, bypassing the need for a central Wi-Fi access point or cellular network.
* **Modern UI:** Built entirely with Jetpack Compose for a clean, responsive, and state-driven user experience.
* **Seamless Peer Discovery:** Built-in scanner to discover nearby Wi-Fi Direct enabled devices and negotiate group ownership.

## 🛠️ Tech Stack

* **Language:** Kotlin
* **UI Framework:** Jetpack Compose
* **Connectivity:** Android Wi-Fi P2P API (`android.net.wifi.p2p`)
* **Asynchronous Programming:** Kotlin Coroutines & Flow
* **Architecture:** MVVM (Model-View-ViewModel)

## ⚙️ Prerequisites and Setup

To build and run this project, you will need:

* Android Studio (Latest stable version)
* **Two or more physical Android devices** (Emulators do not fully support Wi-Fi Direct connections).
* Devices must support Wi-Fi Direct (available on Android 4.0 / API level 14 and higher, though modern APIs are utilized).

## 🔒 Permissions Required

Wi-Fi Direct requires specific network and location permissions to discover and connect to peers:

* `ACCESS_FINE_LOCATION` (Required for discovering nearby devices on older Android versions)
* `NEARBY_WIFI_DEVICES` (Required for Android 13 / API 33+ to use Wi-Fi Direct without needing location services enabled)
* `CHANGE_WIFI_STATE` & `ACCESS_WIFI_STATE` (To manage the Wi-Fi P2P state and discover peers)
* `INTERNET` (Required to open network sockets for data transfer over the established P2P connection, even though no actual internet access is used)