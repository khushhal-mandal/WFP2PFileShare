package com.example.wifi_direct.data.wifi

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.RequiresApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.FileOutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

object TransferManager {
    // We use two different ports so Chat and Files don't block each other
    private const val PORT_CHAT = 8888
    private const val PORT_FILE = 8988

    // ========================================================================
    //                          CHAT SECTION (Port 8888)
    // ========================================================================

    // 1. Receive Chat (Server)
    suspend fun startChatServer(): Pair<String, String>? = withContext(Dispatchers.IO) {
        var serverSocket: ServerSocket? = null
        try {
            serverSocket = ServerSocket(PORT_CHAT)
            Log.d("TransferManager", "Chat Server: Waiting for connection...")

            // Blocks here until a message arrives
            val client = serverSocket.accept()

            // Grab the sender's IP so we can reply
            val senderIp = client.inetAddress.hostAddress

            // Read the message
            val inputStream = client.getInputStream()
            val message = inputStream.bufferedReader().use { it.readText() }

            client.close()
            return@withContext Pair(message, senderIp)
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext null
        } finally {
            serverSocket?.close()
        }
    }

    // 2. Send Chat (Client)
    suspend fun sendMessage(hostAddress: String, message: String) = withContext(Dispatchers.IO) {
        try {
            val socket = Socket()
            socket.bind(null)
            socket.connect(InetSocketAddress(hostAddress, PORT_CHAT), 5000)

            val outputStream = socket.getOutputStream()
            outputStream.write(message.toByteArray())

            outputStream.close()
            socket.close()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // ========================================================================
    //                          FILE SECTION (Port 8988)
    // ========================================================================

    // 3. Receive File (Server)
    // Inside TransferManager object ...

    suspend fun startFileServer(context: Context): String? = withContext(Dispatchers.IO) {
        var serverSocket: ServerSocket? = null
        try {
            serverSocket = ServerSocket(PORT_FILE)
            Log.d("TransferManager", "File Server: Waiting for file...")

            val client = serverSocket.accept()
            val inputStream = DataInputStream(client.getInputStream())

            // 1. Read Header
            val fileName = inputStream.readUTF()
            val fileSize = inputStream.readLong()

            // 2. Prepare MediaStore
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "*/*")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/WifiDirectApp")
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)

            if (uri != null) {
                resolver.openOutputStream(uri)?.use { fileOutput ->
                    val buffer = ByteArray(4096)
                    var bytesRead: Int
                    var totalBytesRead: Long = 0

                    while (totalBytesRead < fileSize) {
                        bytesRead = inputStream.read(buffer)
                        if (bytesRead == -1) break
                        fileOutput.write(buffer, 0, bytesRead)
                        totalBytesRead += bytesRead
                    }
                }
            }

            inputStream.close()
            client.close()

            // CRITICAL FIX: Return the URI string (e.g., "content://media/external/...")
            return@withContext uri?.toString()

        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext null
        } finally {
            serverSocket?.close()
        }
    }
    // ... (Keep sendFile EXACTLY as it was) ...
    suspend fun sendFile(context: Context, uri: Uri, hostAddress: String) = withContext(Dispatchers.IO) {
        // ... (Paste your existing sendFile code here) ...
        try {
            val socket = Socket()
            socket.bind(null)
            socket.connect(InetSocketAddress(hostAddress, PORT_FILE), 5000)

            val outputStream = DataOutputStream(socket.getOutputStream())
            val contentResolver = context.contentResolver

            // A. Get File Info
            val cursor = contentResolver.query(uri, null, null, null, null)
            val nameIndex = cursor?.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor?.getColumnIndex(android.provider.OpenableColumns.SIZE)

            cursor?.moveToFirst()
            val fileName = cursor?.getString(nameIndex ?: 0) ?: "unknown_file"
            val fileSize = cursor?.getLong(sizeIndex ?: 0) ?: 0L
            cursor?.close()

            // B. Send Header
            outputStream.writeUTF(fileName)
            outputStream.writeLong(fileSize)

            // C. Send Body
            val inputStream = contentResolver.openInputStream(uri)
            val buffer = ByteArray(4096)
            var bytesRead: Int

            while (inputStream?.read(buffer).also { bytesRead = it ?: -1 } != -1) {
                outputStream.write(buffer, 0, bytesRead)
            }

            inputStream?.close()
            outputStream.close()
            socket.close()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}