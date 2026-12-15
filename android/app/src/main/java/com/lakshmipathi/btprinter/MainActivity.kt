package com.lakshmipathi.btprinter

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.*
import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.util.UUID
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private lateinit var status: TextView
    private lateinit var deviceSpinner: Spinner
    private lateinit var sendButton: Button
    private var devices: List<BluetoothDevice> = emptyList()
    private var selectedFile: Uri? = null
    private val pickFile = 1001
    private val permissionRequest = 1002

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 48, 32, 32) }
        layout.addView(TextView(this).apply { text = "BT Printer"; textSize = 26f })
        layout.addView(TextView(this).apply { text = "Offline Bluetooth PDF / image transfer"; textSize = 15f })
        deviceSpinner = Spinner(this)
        layout.addView(deviceSpinner)
        val refresh = Button(this).apply { text = "Refresh paired devices"; setOnClickListener { loadDevices() } }
        layout.addView(refresh)
        val choose = Button(this).apply { text = "Choose PDF or image"; setOnClickListener {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/pdf", "image/jpeg", "image/png"))
            }, pickFile)
        } }
        layout.addView(choose)
        sendButton = Button(this).apply { text = "Send to PC"; isEnabled = false; setOnClickListener { sendFile() } }
        layout.addView(sendButton)
        status = TextView(this).apply { text = "Allow Bluetooth permission, pair your PC, then refresh devices."; textSize = 14f }
        layout.addView(status)
        setContentView(ScrollView(this).apply { addView(layout) })
        requestBluetoothPermission()
    }

    private fun requestBluetoothPermission() {
        if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN), permissionRequest)
        } else loadDevices()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == permissionRequest && grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) loadDevices()
        else status.text = "Bluetooth permission is required."
    }

    @Suppress("MissingPermission")
    private fun loadDevices() {
        try {
            val adapter = BluetoothAdapter.getDefaultAdapter()
            if (adapter == null) { status.text = "This phone has no Bluetooth adapter."; return }
            if (!adapter.isEnabled) { status.text = "Turn on Bluetooth and try again."; return }
            devices = adapter.bondedDevices.sortedBy { it.name ?: it.address }
            deviceSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
                devices.map { "${it.name ?: "Unknown device"} — ${it.address}" })
            status.text = if (devices.isEmpty()) "No paired devices. Pair the Windows PC in Android Bluetooth settings first." else "Choose your paired Windows PC."
        } catch (e: Exception) { status.text = "Bluetooth error: ${e.message}" }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickFile && resultCode == RESULT_OK) {
            selectedFile = data?.data
            sendButton.isEnabled = selectedFile != null && devices.isNotEmpty()
            status.text = if (selectedFile != null) "File selected. Choose the paired PC and tap Send." else "No file selected."
        }
    }

    @Suppress("MissingPermission")
    private fun sendFile() {
        val uri = selectedFile ?: return
        val device = devices.getOrNull(deviceSpinner.selectedItemPosition) ?: return
        sendButton.isEnabled = false
        status.text = "Connecting to ${device.name ?: device.address}…"
        thread {
            var socket: BluetoothSocket? = null
            try {
                socket = device.createRfcommSocketToServiceRecord(sppUuid)
                socket.connect()
                val input = contentResolver.openInputStream(uri) ?: error("Cannot read selected file")
                input.use { stream ->
                    val bytes = stream.readBytes()
                    require(bytes.isNotEmpty() && bytes.size <= 25 * 1024 * 1024) { "File must be between 1 byte and 25 MB." }
                    val output = DataOutputStream(BufferedOutputStream(socket.outputStream))
                    output.writeInt(bytes.size)
                    output.write(bytes)
                    output.flush()
                }
                runOnUiThread { status.text = "Transfer completed. Check the Windows receiver and printer queue." }
            } catch (e: Exception) {
                runOnUiThread { status.text = "Transfer failed: ${e.message}. Confirm PC receiver is running and Bluetooth SPP is supported." }
            } finally {
                try { socket?.close() } catch (_: Exception) {}
                runOnUiThread { sendButton.isEnabled = true }
            }
        }
    }
}
