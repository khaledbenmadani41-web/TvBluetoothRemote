package com.example.tvbtremote

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.*
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

@SuppressLint("MissingPermission")
class MainActivity : AppCompatActivity() {

    private var hidDevice: BluetoothHidDevice? = null
    private var hostDevice: BluetoothDevice? = null
    private lateinit var statusText: TextView

    private val hidDescriptor = byteArrayOf(
        0x05, 0x0C,
        0x09, 0x01,
        0xA1.toByte(), 0x01,
        0x85.toByte(), 0x01,
        0x19, 0x00,
        0x2A, 0xFF.toByte(), 0x03,
        0x15, 0x00,
        0x26, 0xFF.toByte(), 0x03,
        0x75, 0x10,
        0x95.toByte(), 0x01,
        0x81.toByte(), 0x00,
        0xC0.toByte()
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)
        checkPermissionsAndInit()

        findViewById<Button>(R.id.btnConnect).setOnClickListener { showPairedDevices() }
        findViewById<Button>(R.id.btnUp).setOnClickListener { sendConsumerKey(0x0042) }
        findViewById<Button>(R.id.btnDown).setOnClickListener { sendConsumerKey(0x0043) }
        findViewById<Button>(R.id.btnLeft).setOnClickListener { sendConsumerKey(0x0044) }
        findViewById<Button>(R.id.btnRight).setOnClickListener { sendConsumerKey(0x0045) }
        findViewById<Button>(R.id.btnOk).setOnClickListener { sendConsumerKey(0x0041) }
        findViewById<Button>(R.id.btnBack).setOnClickListener { sendConsumerKey(0x0224) }
        findViewById<Button>(R.id.btnHome).setOnClickListener { sendConsumerKey(0x0223) }
        findViewById<Button>(R.id.btnVolUp).setOnClickListener { sendConsumerKey(0x00E9) }
        findViewById<Button>(R.id.btnVolDown).setOnClickListener { sendConsumerKey(0x00EA) }
    }

    private fun checkPermissionsAndInit() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val perms = arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_SCAN
            )
            if (perms.any { ActivityCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }) {
                ActivityCompat.requestPermissions(this, perms, 100)
                return
            }
        }
        setupHidProfile()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        setupHidProfile()
    }

    private fun setupHidProfile() {
        val adapter = BluetoothAdapter.getDefaultAdapter() ?: return
        adapter.getProfileProxy(this, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                hidDevice = proxy as BluetoothHidDevice
                val sdp = BluetoothHidDeviceAppSdpSettings(
                    "TV Remote", "Google TV BT Remote", "Android",
                    BluetoothHidDevice.SUBCLASS1_COMBO, hidDescriptor
                )
                hidDevice?.registerApp(sdp, null, null, mainExecutor, object : BluetoothHidDevice.Callback() {
                    override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
                        runOnUiThread {
                            statusText.text = if (registered) "الحالة: جاهز للاتصال" else "الحالة: فشل التسجيل"
                        }
                    }

                    override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
                        runOnUiThread {
                            if (state == BluetoothProfile.STATE_CONNECTED) {
                                hostDevice = device
                                statusText.text = "متصل بـ: ${device?.name}"
                            } else if (state == BluetoothProfile.STATE_DISCONNECTED) {
                                hostDevice = null
                                statusText.text = "الحالة: غير متصل"
                            }
                        }
                    }
                })
            }
            override fun onServiceDisconnected(profile: Int) {
                hidDevice = null
            }
        }, BluetoothProfile.HID_DEVICE)
    }

    private fun showPairedDevices() {
        val adapter = BluetoothAdapter.getDefaultAdapter() ?: return
        val devices = adapter.bondedDevices?.toList() ?: emptyList()
        if (devices.isEmpty()) {
            Toast.makeText(this, "اقرن التلفزيون من إعدادات البلوتوث أولاً", Toast.LENGTH_LONG).show()
            return
        }
        val names = devices.map { it.name ?: it.address }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("اختر التلفزيون")
            .setItems(names) { _, which ->
                val target = devices[which]
                statusText.text = "جاري الاتصال بـ ${target.name}..."
                hidDevice?.connect(target)
            }
            .show()
    }

    private fun sendConsumerKey(code: Int) {
        val device = hostDevice ?: return
        val low = (code and 0xFF).toByte()
        val high = ((code shr 8) and 0xFF).toByte()
        hidDevice?.sendReport(device, 1, byteArrayOf(low, high))
        hidDevice?.sendReport(device, 1, byteArrayOf(0x00, 0x00))
    }
}
