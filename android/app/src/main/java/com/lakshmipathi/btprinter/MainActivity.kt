package com.lakshmipathi.btprinter

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.widget.*
import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.util.UUID
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val sppUuid = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private lateinit var status: TextView
    private lateinit var deviceSpinner: Spinner
    private lateinit var sendButton: Button
    private lateinit var fileLabel: TextView
    private lateinit var progress: ProgressBar
    private var devices: List<BluetoothDevice> = emptyList()
    private var selectedFile: Uri? = null
    private val pickFile = 1001
    private val permissionRequest = 1002
    private val navy = Color.rgb(20, 29, 65)
    private val purple = Color.rgb(100, 75, 220)
    private val blue = Color.rgb(45, 120, 245)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = navy
        window.navigationBarColor = navy
        window.decorView.systemUiVisibility = 0
        buildScreen()
        requestBluetoothPermission()
    }

    private fun rounded(color: Int, radius: Float = 22f): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = radius }

    private fun styledButton(label: String, color: Int): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 15f
            setTextColor(Color.WHITE)
            background = rounded(color, 18f)
            stateListAnimator = null
            minHeight = 54
            setPadding(18, 10, 18, 10)
        }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 22, 22, 24)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(30, 42, 100), Color.rgb(93, 57, 176), Color.rgb(32, 117, 190)))
        }
        val scroll = ScrollView(this).apply { addView(root) }
        val brand = TextView(this).apply {
            text = "BT PRINTER"
            textSize = 28f
            setTextColor(Color.WHITE)
            setTypeface(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = .08f
        }
        root.addView(brand)
        root.addView(TextView(this).apply {
            text = "OFFLINE • BLUETOOTH PRINTING"
            textSize = 12f
            setTextColor(Color.rgb(220, 228, 255))
            setPadding(0, 4, 0, 20)
            letterSpacing = .06f
        })

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 20, 20, 20)
            background = rounded(Color.WHITE, 26f)
            elevation = 8f
        }
        root.addView(card, LinearLayout.LayoutParams(-1, -2))
        card.addView(sectionTitle("1. CONNECT TO WINDOWS PC"))
        card.addView(TextView(this).apply {
            text = "Pair your phone and PC in Android / Windows Bluetooth settings. Start the Windows Receiver before sending."
            textSize = 13f
            setTextColor(Color.DKGRAY)
            setPadding(0, 5, 0, 12)
        })
        deviceSpinner = Spinner(this)
        card.addView(deviceSpinner, LinearLayout.LayoutParams(-1, 52))
        val refresh = styledButton("↻  Refresh paired devices", purple)
        card.addView(refresh, LinearLayout.LayoutParams(-1, 52).apply { topMargin = 8 })
        refresh.setOnClickListener { loadDevices() }

        card.addView(sectionTitle("2. SELECT A DOCUMENT"))
        fileLabel = TextView(this).apply {
            text = "No file selected"
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(12, 14, 12, 14)
            background = rounded(Color.rgb(241, 244, 252), 14f)
        }
        card.addView(fileLabel, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 })
        val choose = styledButton("＋  CHOOSE FILE", blue)
        card.addView(choose, LinearLayout.LayoutParams(-1, 52).apply { topMargin = 10 })
        choose.setOnClickListener {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }, pickFile)
        }

        card.addView(sectionTitle("3. SEND TO PRINTER PC"))
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            visibility = View.GONE
            isIndeterminate = true
        }
        card.addView(progress, LinearLayout.LayoutParams(-1, 8).apply { topMargin = 8 })
        sendButton = styledButton("➤  SEND TO PC", Color.rgb(16, 160, 120)).apply { isEnabled = false; alpha = .55f }
        card.addView(sendButton, LinearLayout.LayoutParams(-1, 56).apply { topMargin = 12 })
        sendButton.setOnClickListener { sendFile() }

        status = TextView(this).apply {
            text = "Turn on Bluetooth, pair your Windows PC, then tap Refresh."
            textSize = 13f
            setTextColor(Color.rgb(45, 55, 80))
            setPadding(12, 16, 12, 4)
        }
        card.addView(status)
        root.addView(TextView(this).apply {
            text = "Supports common PDF, image, Office and text files • Maximum 25 MB"
            textSize = 11f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(6, 16, 6, 0)
        })
        setContentView(scroll)
    }

    private fun sectionTitle(value: String) = TextView(this).apply {
        text = value
        textSize = 15f
        setTextColor(navy)
        setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        setPadding(0, 18, 0, 3)
    }

    private fun requestBluetoothPermission() {
        if (Build.VERSION.SDK_INT >= 31 &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), permissionRequest)
        } else loadDevices()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == permissionRequest) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) loadDevices()
            else status.text = "Permission denied. Android Settings > Apps > BT Printer > Permissions > Nearby devices > Allow."
        }
    }

    @Suppress("MissingPermission")
    private fun loadDevices() {
        if (Build.VERSION.SDK_INT >= 31 &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestBluetoothPermission(); return
        }
        try {
            val adapter = BluetoothAdapter.getDefaultAdapter()
            if (adapter == null) { status.text = "ERROR: This phone has no Bluetooth adapter."; return }
            if (!adapter.isEnabled) { status.text = "Turn ON Bluetooth in phone settings, then refresh."; return }
            devices = adapter.bondedDevices.sortedBy { it.name ?: it.address }
            val labels = devices.map { "${it.name ?: "Unknown"}  •  ${it.address}" }
            deviceSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)
            updateSendEnabled()
            status.text = if (devices.isEmpty()) "No paired devices. Pair the Windows PC first in Bluetooth settings."
                else "Found ${devices.size} paired device(s). Select your WINDOWS PC (not earbuds)."
        } catch (e: Exception) { status.text = "BLUETOOTH ERROR: ${e.message}" }
    }

    private fun updateSendEnabled() {
        val ready = selectedFile != null && devices.isNotEmpty()
        sendButton.isEnabled = ready
        sendButton.alpha = if (ready) 1f else .55f
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickFile && resultCode == RESULT_OK) {
            selectedFile = data?.data
            val name = selectedFile?.let { getDisplayName(it) }
            fileLabel.text = name ?: "No file selected"
            updateSendEnabled()
            status.text = if (selectedFile != null) "File selected. Choose your Windows PC and tap SEND TO PC."
                else "File selection cancelled."
        }
    }

    private fun getDisplayName(uri: Uri): String {
        var name = "shared_file"
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) { val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME); if (i >= 0) name = c.getString(i) ?: name }
        }
        return name
    }

    @Suppress("MissingPermission")
    private fun sendFile() {
        val uri = selectedFile ?: return
        val device = devices.getOrNull(deviceSpinner.selectedItemPosition) ?: return
        sendButton.isEnabled = false
        progress.visibility = View.VISIBLE
        status.text = "CONNECTING to ${device.name ?: device.address}… Make sure Windows Receiver says RUNNING."
        thread {
            var socket: BluetoothSocket? = null
            try {
                socket = device.createRfcommSocketToServiceRecord(sppUuid)
                socket.connect()
                val fileName = getDisplayName(uri)
                val nameBytes = fileName.toByteArray(Charsets.UTF_8)
                require(nameBytes.isNotEmpty() && nameBytes.size <= 255) { "Invalid file name." }
                val input = contentResolver.openInputStream(uri) ?: error("Cannot read selected file")
                input.use { stream ->
                    val bytes = stream.readBytes()
                    require(bytes.isNotEmpty() && bytes.size <= 25 * 1024 * 1024) { "File must be between 1 byte and 25 MB." }
                    val output = DataOutputStream(BufferedOutputStream(socket.outputStream))
                    output.writeInt(bytes.size)
                    output.writeShort(nameBytes.size)
                    output.write(nameBytes)
                    output.write(bytes)
                    output.flush()
                }
                runOnUiThread { status.text = "TRANSFER SENT. Check the Windows Receiver for the received file and print prompt." }
            } catch (e: Exception) {
                runOnUiThread { status.text = "CONNECTION / TRANSFER ERROR: ${e.message}. Start Windows Receiver and confirm PC Bluetooth supports RFCOMM." }
            } finally {
                try { socket?.close() } catch (_: Exception) {}
                runOnUiThread { progress.visibility = View.GONE; updateSendEnabled() }
            }
        }
    }
}
