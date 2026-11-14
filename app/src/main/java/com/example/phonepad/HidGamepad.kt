package com.example.phonepad

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.roundToInt

enum class LinkState { UNAVAILABLE, STARTING, READY, CONNECTING, CONNECTED }

/** Button bit positions. They line up with Android's generic gamepad key layout. */
object Btn {
    const val A = 0
    const val B = 1
    const val X = 3
    const val Y = 4
    const val LB = 6
    const val RB = 7
    const val BACK = 10
    const val START = 11
    const val GUIDE = 12
}

/**
 * Makes this phone show up as a Bluetooth HID gamepad (Android 9+, BluetoothHidDevice).
 * The TV pairs with the phone like any other Bluetooth controller.
 */
@SuppressLint("MissingPermission")
class HidGamepad(context: Context) {

    var link by mutableStateOf(LinkState.STARTING)
        private set
    var hostName by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private val adapter: BluetoothAdapter? =
        (context.applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    private val appContext = context.applicationContext
    private val executor = Executors.newSingleThreadExecutor()

    private var hid: BluetoothHidDevice? = null
    private var host: BluetoothDevice? = null
    private var registered = false

    // ---- input state (guarded by lock) ----
    private val lock = Any()
    private var buttons = 0
    private val dpad = BooleanArray(4) // up, down, left, right
    private val axes = IntArray(4)     // left X, left Y, right X, right Y  (-127..127)
    private val triggers = IntArray(2) // left, right (0..255)
    private var lastSent: ByteArray? = null

    // ---------------------------------------------------------------------------------------
    // Lifecycle
    // ---------------------------------------------------------------------------------------

    fun start() {
        if (hid != null) return
        val a = adapter
        if (a == null) {
            fail("This device has no Bluetooth.")
            return
        }
        if (!a.isEnabled) {
            fail("Turn Bluetooth on, then reopen the app.")
            return
        }
        link = LinkState.STARTING
        error = null
        val ok = try {
            a.getProfileProxy(appContext, profileListener, BluetoothProfile.HID_DEVICE)
        } catch (e: SecurityException) {
            false
        }
        if (!ok) fail("This phone can't act as a Bluetooth gamepad.")
    }

    fun stop() {
        try { hid?.unregisterApp() } catch (_: Exception) {}
        try { adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hid) } catch (_: Exception) {}
        hid = null
        host = null
        registered = false
    }

    private fun fail(message: String) {
        error = message
        link = LinkState.UNAVAILABLE
    }

    // ---------------------------------------------------------------------------------------
    // Pairing / connection
    // ---------------------------------------------------------------------------------------

    fun pairedDevices(): List<BluetoothDevice> = try {
        adapter?.bondedDevices?.toList().orEmpty()
    } catch (e: SecurityException) {
        emptyList()
    }

    fun nameOf(device: BluetoothDevice): String = try {
        device.name ?: device.address
    } catch (e: SecurityException) {
        device.address
    }

    fun connect(device: BluetoothDevice) {
        val h = hid ?: return
        hostName = nameOf(device)
        link = LinkState.CONNECTING
        try {
            h.connect(device)
        } catch (e: SecurityException) {
            error = "Bluetooth permission missing."
            link = if (registered) LinkState.READY else LinkState.UNAVAILABLE
        }
    }

    fun disconnect() {
        val d = host ?: return
        try { hid?.disconnect(d) } catch (_: SecurityException) {}
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            val h = proxy as BluetoothHidDevice
            hid = h
            val sdp = BluetoothHidDeviceAppSdpSettings(
                "PhonePad",
                "Phone as a gamepad",
                "PhonePad",
                BluetoothHidDevice.SUBCLASS2_GAMEPAD,
                DESCRIPTOR
            )
            try {
                h.registerApp(sdp, null, null, executor, callback)
            } catch (e: SecurityException) {
                fail("Bluetooth permission missing.")
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            hid = null
            host = null
            registered = false
            fail("Bluetooth gamepad service stopped.")
        }
    }

    private val callback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            this@HidGamepad.registered = registered
            if (registered) {
                error = null
                if (link != LinkState.CONNECTED) link = LinkState.READY
            } else if (hid != null) {
                fail("Couldn't register as a gamepad. Another app may be using Bluetooth HID.")
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            if (device == null) return
            when (state) {
                BluetoothProfile.STATE_CONNECTING -> {
                    hostName = nameOf(device)
                    link = LinkState.CONNECTING
                }
                BluetoothProfile.STATE_CONNECTED -> {
                    host = device
                    hostName = nameOf(device)
                    link = LinkState.CONNECTED
                    lastSent = null
                    push()
                }
                BluetoothProfile.STATE_DISCONNECTING,
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (host?.address == device.address) host = null
                    if (host == null) {
                        hostName = null
                        if (registered) link = LinkState.READY
                    }
                }
            }
        }

        override fun onGetReport(device: BluetoothDevice?, type: Byte, id: Byte, bufferSize: Int) {
            val d = device ?: return
            try {
                hid?.replyReport(d, type, id, synchronized(lock) { buildReport() })
            } catch (_: SecurityException) {}
        }

        override fun onSetReport(device: BluetoothDevice?, type: Byte, id: Byte, data: ByteArray?) {
            val d = device ?: return
            try {
                hid?.reportError(d, BluetoothHidDevice.ERROR_RSP_UNSUPPORTED_REQ)
            } catch (_: SecurityException) {}
        }
    }

    // ---------------------------------------------------------------------------------------
    // Input setters (called from the UI)
    // ---------------------------------------------------------------------------------------

    fun setButton(bit: Int, pressed: Boolean) {
        synchronized(lock) {
            buttons = if (pressed) buttons or (1 shl bit) else buttons and (1 shl bit).inv()
        }
        push()
    }

    /** index 0 = left trigger, 1 = right trigger. Sets both the analog axis and the L2/R2 button. */
    fun setTrigger(index: Int, pressed: Boolean) {
        synchronized(lock) {
            triggers[index] = if (pressed) 255 else 0
            val bit = 1 shl (8 + index)
            buttons = if (pressed) buttons or bit else buttons and bit.inv()
        }
        push()
    }

    fun setDpad(up: Boolean, down: Boolean, left: Boolean, right: Boolean) {
        synchronized(lock) {
            dpad[0] = up
            dpad[1] = down
            dpad[2] = left
            dpad[3] = right
        }
        push()
    }

    /** x and y in -1..1, y positive = down. */
    fun setStick(right: Boolean, x: Float, y: Float) {
        synchronized(lock) {
            val o = if (right) 2 else 0
            axes[o] = toAxis(x)
            axes[o + 1] = toAxis(y)
        }
        push()
    }

    fun releaseAll() {
        synchronized(lock) {
            buttons = 0
            dpad.fill(false)
            axes.fill(0)
            triggers.fill(0)
        }
        push()
    }

    private fun toAxis(v: Float): Int {
        val a = if (abs(v) < DEADZONE) 0f else v
        return (a * 127f).roundToInt().coerceIn(-127, 127)
    }

    // ---------------------------------------------------------------------------------------
    // Report building / sending
    // ---------------------------------------------------------------------------------------

    private fun hatValue(): Int {
        val x = (if (dpad[3]) 1 else 0) - (if (dpad[2]) 1 else 0)
        val y = (if (dpad[1]) 1 else 0) - (if (dpad[0]) 1 else 0) // down = +1
        return when {
            x == 0 && y == -1 -> 0
            x == 1 && y == -1 -> 1
            x == 1 && y == 0 -> 2
            x == 1 && y == 1 -> 3
            x == 0 && y == 1 -> 4
            x == -1 && y == 1 -> 5
            x == -1 && y == 0 -> 6
            x == -1 && y == -1 -> 7
            else -> 8 // neutral (outside 0..7 = null state)
        }
    }

    /** Must be called with [lock] held. 9 bytes, matching the descriptor below. */
    private fun buildReport(): ByteArray = byteArrayOf(
        (buttons and 0xFF).toByte(),
        ((buttons shr 8) and 0xFF).toByte(),
        (hatValue() and 0x0F).toByte(),
        axes[0].toByte(), axes[1].toByte(), axes[2].toByte(), axes[3].toByte(),
        triggers[0].toByte(), triggers[1].toByte()
    )

    private fun push() {
        val h = hid ?: return
        val d = host ?: return
        val report = synchronized(lock) {
            val r = buildReport()
            if (lastSent?.contentEquals(r) == true) return
            lastSent = r
            r
        }
        executor.execute {
            try {
                h.sendReport(d, REPORT_ID, report)
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        private const val REPORT_ID = 1
        private const val DEADZONE = 0.08f

        private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

        /**
         * HID report descriptor: 16 buttons, hat switch (d-pad), left stick (X/Y),
         * right stick (Z/Rz), two analog triggers (Rx/Ry). Report ID 1, 9 bytes.
         */
        private val DESCRIPTOR = bytes(
            0x05, 0x01,             // Usage Page (Generic Desktop)
            0x09, 0x05,             // Usage (Game Pad)
            0xA1, 0x01,             // Collection (Application)
            0x85, REPORT_ID,        //   Report ID
            // 16 buttons
            0x05, 0x09,             //   Usage Page (Button)
            0x19, 0x01,             //   Usage Min (1)
            0x29, 0x10,             //   Usage Max (16)
            0x15, 0x00,             //   Logical Min (0)
            0x25, 0x01,             //   Logical Max (1)
            0x75, 0x01,             //   Report Size (1)
            0x95, 0x10,             //   Report Count (16)
            0x81, 0x02,             //   Input (Data,Var,Abs)
            // Hat switch (d-pad)
            0x05, 0x01,             //   Usage Page (Generic Desktop)
            0x09, 0x39,             //   Usage (Hat switch)
            0x15, 0x00,             //   Logical Min (0)
            0x25, 0x07,             //   Logical Max (7)
            0x35, 0x00,             //   Physical Min (0)
            0x46, 0x3B, 0x01,       //   Physical Max (315)
            0x65, 0x14,             //   Unit (degrees)
            0x75, 0x04,             //   Report Size (4)
            0x95, 0x01,             //   Report Count (1)
            0x81, 0x42,             //   Input (Data,Var,Abs,Null state)
            0x65, 0x00,             //   Unit (none)
            0x75, 0x04,             //   padding to a full byte
            0x95, 0x01,
            0x81, 0x03,             //   Input (Const,Var,Abs)
            // Sticks: X, Y, Z, Rz
            0x35, 0x00,             //   Physical Min (0)
            0x45, 0x00,             //   Physical Max (0)
            0x05, 0x01,             //   Usage Page (Generic Desktop)
            0x09, 0x30,             //   Usage (X)
            0x09, 0x31,             //   Usage (Y)
            0x09, 0x32,             //   Usage (Z)
            0x09, 0x35,             //   Usage (Rz)
            0x15, 0x81,             //   Logical Min (-127)
            0x25, 0x7F,             //   Logical Max (127)
            0x75, 0x08,             //   Report Size (8)
            0x95, 0x04,             //   Report Count (4)
            0x81, 0x02,             //   Input (Data,Var,Abs)
            // Triggers: Rx, Ry
            0x05, 0x01,             //   Usage Page (Generic Desktop)
            0x09, 0x33,             //   Usage (Rx)
            0x09, 0x34,             //   Usage (Ry)
            0x15, 0x00,             //   Logical Min (0)
            0x26, 0xFF, 0x00,       //   Logical Max (255)
            0x75, 0x08,             //   Report Size (8)
            0x95, 0x02,             //   Report Count (2)
            0x81, 0x02,             //   Input (Data,Var,Abs)
            0xC0                    // End Collection
        )
    }
}
