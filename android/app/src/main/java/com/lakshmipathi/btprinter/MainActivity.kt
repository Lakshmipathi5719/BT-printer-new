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
    private val navy = Color.rgb(12, 36, 115)
    private val blue = Color.rgb(15, 82, 225)
    private val purple = Color.rgb(117, 54, 218)
    private val green = Color.rgb(16, 166, 91)
    private val pale = Color.rgb(244, 247, 255)
    private lateinit var body: LinearLayout
    private lateinit var status: TextView
    private lateinit var deviceSpinner: Spinner
    private lateinit var fileLabel: TextView
    private lateinit var progress: ProgressBar
    private lateinit var sendButton: Button
    private var devices: List<BluetoothDevice> = emptyList()
    private var selectedFile: Uri? = null
    private var currentPage = "home"
    private var colorMode = "Color"
    private var orientationMode = "Portrait"
    private var copies = 1
    private var pageMode = "All Pages"
    private var duplexMode = "Off"
    private var qualityMode = "High"
    private val pickFile = 1001
    private val permissionRequest = 1002

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = navy
        window.navigationBarColor = navy
        buildShell()
        showPage("home")
        requestBluetoothPermission()
    }

    private fun rounded(color: Int, radius: Float = 22f): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = radius }

    private fun gradient(): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.rgb(15, 52, 150), Color.rgb(92, 48, 190), Color.rgb(20, 125, 205))).apply {
            cornerRadius = 28f
        }

    private fun button(label: String, color: Int = blue): Button = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 15f
        setTextColor(Color.WHITE)
        background = rounded(color, 18f)
        stateListAnimator = null
        minHeight = 52
        setPadding(16, 8, 16, 8)
    }

    private fun text(value: String, size: Float = 14f, color: Int = Color.DKGRAY, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        }

    private fun buildShell() {
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(pale)
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 18, 22, 18)
            background = gradient()
        }
        header.addView(text("ᛒ  BT PRINTER", 25f, Color.WHITE, true))
        header.addView(text("OFFLINE  •  BLUETOOTH WIRELESS PRINTING", 11f, Color.rgb(230, 238, 255), true))
        outer.addView(header, LinearLayout.LayoutParams(-1, -2))
        val scroll = ScrollView(this)
        body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 22)
        }
        scroll.addView(body)
        outer.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val nav = LinearLayout(this).apply {
            setPadding(8, 8, 8, 8)
            setBackgroundColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        listOf("Home", "Connect", "File", "Settings").forEach { item ->
            val b = Button(this).apply {
                text = item
                isAllCaps = false
                textSize = 11f
                setTextColor(navy)
                background = rounded(Color.WHITE, 12f)
                setOnClickListener { showPage(item.lowercase()) }
            }
            nav.addView(b, LinearLayout.LayoutParams(0, 48, 1f))
        }
        outer.addView(nav)
        setContentView(outer)
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(18, 16, 18, 18)
        background = rounded(Color.WHITE, 22f)
        elevation = 5f
    }

    private fun heading(value: String) {
        body.addView(text(value, 17f, navy, true).apply { setPadding(0, 8, 0, 12) })
    }

    private fun addAction(label: String, color: Int = blue, action: () -> Unit) {
        body.addView(button(label, color).apply { setOnClickListener { action() } },
            LinearLayout.LayoutParams(-1, 54).apply { topMargin = 10 })
    }

    private fun showPage(page: String) {
        currentPage = page
        body.removeAllViews()
        when (page) {
            "home" -> {
                val hero = card().apply {
                    background = gradient()
                    gravity = Gravity.CENTER
                    addView(text("🖨", 48f, Color.WHITE))
                    addView(text("Wireless Printing Made Easy", 21f, Color.WHITE, true))
                    addView(text("Send documents from your phone to your PC using Bluetooth.", 13f, Color.WHITE))
                }
                body.addView(hero, LinearLayout.LayoutParams(-1, -2))
                heading("QUICK ACTIONS")
                addAction("ᛒ  CONNECT TO PC", blue) { showPage("connect") }
                addAction("▣  SELECT FILE", Color.rgb(238, 145, 12)) { chooseFile() }
                addAction("⚙  PRINT SETTINGS", green) { showPage("settings") }
                addAction("➤  SEND TO PC", purple) { sendFile() }
                heading("HOW IT WORKS")
                body.addView(text("1. Pair your phone and Windows PC.\n2. Start BT Printer Receiver on the PC.\n3. Choose a file and send it.\n4. The PC saves the file and offers printing.", 14f))
                status = text("Ready. Turn on Bluetooth and pair your Windows PC.", 13f, navy)
                body.addView(status.apply { setPadding(0, 16, 0, 8) })
            }
            "connect" -> {
                heading("1. BLUETOOTH CONNECTION")
                body.addView(text("Pair your phone with the Windows PC in Android and Windows Bluetooth settings. Start the Windows Receiver before sending.", 14f))
                deviceSpinner = Spinner(this)
                body.addView(deviceSpinner, LinearLayout.LayoutParams(-1, 54))
                addAction("↻  REFRESH PAIRED DEVICES", purple) { loadDevices() }
                addAction("NEXT: SELECT FILE  →", green) { showPage("file") }
                status = text("Select your Windows PC, not earbuds or another phone.", 13f, navy)
                body.addView(status)
                loadDevices()
            }
            "file" -> {
                heading("2. FILE SELECTION")
                body.addView(text("Choose a document available on your phone. Maximum transfer size: 25 MB.", 14f))
                fileLabel = text(selectedFile?.let { getDisplayName(it) } ?: "No file selected", 15f, navy, true).apply {
                    setPadding(14, 18, 14, 18)
                    background = rounded(pale, 14f)
                }
                body.addView(fileLabel, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 12 })
                addAction("＋  CHOOSE FILE", Color.rgb(238, 145, 12)) { chooseFile() }
                addAction("NEXT: PRINT SETTINGS  →", green) { showPage("settings") }
            }
            "settings" -> {
                heading("3. PRINT SETTINGS")
                body.addView(text("Choose the options you want. Actual application depends on printer and receiver support.", 13f))
                addSetting("Color Mode", listOf("Color", "Black & White"), colorMode) { colorMode = it }
                addSetting("Orientation", listOf("Portrait", "Landscape"), orientationMode) { orientationMode = it }
                addSetting("Pages", listOf("All Pages", "Selected Pages"), pageMode) { pageMode = it }
                addSetting("Duplex", listOf("Off", "Long Edge", "Short Edge"), duplexMode) { duplexMode = it }
                addSetting("Quality", listOf("Draft", "Normal", "High"), qualityMode) { qualityMode = it }
                body.addView(text("Copies", 14f, navy, true).apply { setPadding(0, 12, 0, 4) })
                val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
                val minus = button("−", purple)
                val count = text(copies.toString(), 18f, navy, true).apply { gravity = Gravity.CENTER }
                val plus = button("+", purple)
                minus.setOnClickListener { copies = (copies - 1).coerceAtLeast(1); count.text = copies.toString() }
                plus.setOnClickListener { copies = (copies + 1).coerceAtMost(99); count.text = copies.toString() }
                row.addView(minus, LinearLayout.LayoutParams(0, 48, 1f))
                row.addView(count, LinearLayout.LayoutParams(0, 48, 1f))
                row.addView(plus, LinearLayout.LayoutParams(0, 48, 1f))
                body.addView(row)
                addAction("CONTINUE TO SEND  →", green) { showPage("send") }
            }
            "send" -> {
                heading("4. SEND TO WINDOWS PC")
                body.addView(text("Selected file: " + (selectedFile?.let { getDisplayName(it) } ?: "None"), 14f, navy, true))
                body.addView(text("Printer options: $colorMode • $orientationMode • $copies copies • $pageMode • Duplex $duplexMode • $qualityMode", 13f))
                progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                    visibility = View.GONE
                    isIndeterminate = true
                }
                body.addView(progress, LinearLayout.LayoutParams(-1, 8).apply { topMargin = 16 })
                sendButton = button("➤  SEND TO PC", green).apply { isEnabled = selectedFile != null }
                body.addView(sendButton, LinearLayout.LayoutParams(-1, 56).apply { topMargin = 14 })
                sendButton.setOnClickListener { sendFile() }
                status = text("Make sure the Windows Receiver is running and the PC is paired.", 13f, navy)
                body.addView(status.apply { setPadding(0, 14, 0, 0) })
            }
        }
    }

    private fun addSetting(label: String, options: List<String>, selected: String, save: (String) -> Unit) {
        body.addView(text(label, 14f, navy, true).apply { setPadding(0, 12, 0, 4) })
        val spinner = Spinner(this)
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, options)
        spinner.setSelection(options.indexOf(selected).coerceAtLeast(0))
        spinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                save(options[position])
            }
        }
        body.addView(spinner, LinearLayout.LayoutParams(-1, 48))
    }

    private fun chooseFile() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }, pickFile)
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
            else if (::status.isInitialized) status.text = "Nearby devices permission denied. Allow it in Android Settings."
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
            if (adapter == null) { if (::status.isInitialized) status.text = "This phone has no Bluetooth adapter."; return }
            if (!adapter.isEnabled) { if (::status.isInitialized) status.text = "Turn ON Bluetooth, then refresh."; return }
            devices = adapter.bondedDevices.sortedBy { it.name ?: it.address }
            if (::deviceSpinner.isInitialized) {
                deviceSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
                    devices.map { "${it.name ?: "Unknown"}  •  ${it.address}" })
            }
            if (::status.isInitialized) status.text =
                if (devices.isEmpty()) "No paired devices. Pair the Windows PC first."
                else "Found ${devices.size} paired device(s). Select your Windows PC."
        } catch (e: Exception) { if (::status.isInitialized) status.text = "Bluetooth error: ${e.message}" }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickFile && resultCode == RESULT_OK) {
            selectedFile = data?.data
            if (currentPage == "file") showPage("file") else if (currentPage == "send") showPage("send")
            else showPage("file")
        }
    }

    private fun getDisplayName(uri: Uri): String {
        var name = "shared_file"
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (i >= 0) name = c.getString(i) ?: name
            }
        }
        return name
    }

    @Suppress("MissingPermission")
    private fun sendFile() {
        val uri = selectedFile
        if (uri == null) { showPage("file"); Toast.makeText(this, "Choose a file first", Toast.LENGTH_SHORT).show(); return }
        if (devices.isEmpty()) { showPage("connect"); Toast.makeText(this, "Pair and select the Windows PC first", Toast.LENGTH_LONG).show(); return }
        val position = if (::deviceSpinner.isInitialized) deviceSpinner.selectedItemPosition else 0
        val device = devices.getOrNull(position) ?: devices.first()
        if (::sendButton.isInitialized) sendButton.isEnabled = false
        if (::progress.isInitialized) progress.visibility = View.VISIBLE
        if (::status.isInitialized) status.text = "Connecting to ${device.name ?: device.address}…"
        thread {
            var socket: BluetoothSocket? = null
            try {
                socket = device.createRfcommSocketToServiceRecord(sppUuid)
                socket.connect()
                val nameBytes = getDisplayName(uri).toByteArray(Charsets.UTF_8)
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
                runOnUiThread { if (::status.isInitialized) status.text = "File sent. Check Windows Receiver for received-file status." }
            } catch (e: Exception) {
                runOnUiThread { if (::status.isInitialized) status.text = "Transfer error: ${e.message}. Check PC Bluetooth RFCOMM and Receiver." }
            } finally {
                try { socket?.close() } catch (_: Exception) {}
                runOnUiThread {
                    if (::progress.isInitialized) progress.visibility = View.GONE
                    if (::sendButton.isInitialized) sendButton.isEnabled = selectedFile != null
                }
            }
        }
    }
}