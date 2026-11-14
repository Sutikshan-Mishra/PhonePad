package com.example.phonepad

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt

private val Grey = Color(0xFF9AA0A6)
private val GreenA = Color(0xFF4CAF50)
private val RedB = Color(0xFFE53935)
private val BlueX = Color(0xFF1E88E5)
private val YellowY = Color(0xFFFDD835)

// =============================================================================================
// Root
// =============================================================================================

@Composable
fun PhonePadApp(
    pad: HidGamepad,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onMakeDiscoverable: () -> Unit,
) {
    var showPad by remember { mutableStateOf(false) }

    // Jump straight to the controller as soon as the TV connects.
    LaunchedEffect(pad.link) {
        if (pad.link == LinkState.CONNECTED) showPad = true
    }

    if (showPad) {
        ControllerScreen(pad = pad, onBack = { showPad = false })
    } else {
        ConnectScreen(
            pad = pad,
            hasPermission = hasPermission,
            onRequestPermission = onRequestPermission,
            onMakeDiscoverable = onMakeDiscoverable,
            onOpenPad = { showPad = true },
        )
    }
}

// =============================================================================================
// Connect screen
// =============================================================================================

@Composable
fun ConnectScreen(
    pad: HidGamepad,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onOpenPad: () -> Unit,
) {
    var tick by remember { mutableIntStateOf(0) }
    val devices = remember(tick, pad.link, hasPermission) {
        if (hasPermission) pad.pairedDevices() else emptyList()
    }

    val status = when {
        !hasPermission -> "Bluetooth permission needed"
        pad.link == LinkState.UNAVAILABLE -> pad.error ?: "Gamepad mode unavailable"
        pad.link == LinkState.STARTING -> "Starting…"
        pad.link == LinkState.READY -> "Ready. Pair with your TV, then tap it in the list."
        pad.link == LinkState.CONNECTING -> "Connecting to ${pad.hostName ?: "TV"}…"
        else -> "Connected to ${pad.hostName ?: "TV"}"
    }

    Row(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(32.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("PhonePad", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text(status, color = Color(0xFF8AB4F8), fontSize = 15.sp)
            Text(
                "1. On the TV: Settings → Remotes & Accessories → Add accessory.\n" +
                    "2. Tap “Make phone visible”, then pick this phone on the TV and accept the pairing.\n" +
                    "3. Tap the TV in the list on the right to connect.",
                color = Color(0xFFBDC1C6),
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
            if (!hasPermission) {
                Button(onClick = onRequestPermission) { Text("Grant Bluetooth permission") }
            } else {
                Button(onClick = onMakeDiscoverable) { Text("Make phone visible (5 min)") }
            }
            OutlinedButton(onClick = onOpenPad) { Text("Open controller") }
            if (pad.link == LinkState.CONNECTED) {
                TextButton(onClick = { pad.disconnect() }) { Text("Disconnect") }
            }
        }

        Column(Modifier.weight(1f)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Paired devices", color = Color.White, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { tick++ }) { Text("Refresh") }
            }
            if (devices.isEmpty()) {
                Text(
                    "Nothing paired yet. Pair the TV first (steps on the left).",
                    color = Color(0xFF9AA0A6),
                    fontSize = 13.sp,
                )
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(devices, key = { it.address }) { device ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1B1D24))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            pad.nameOf(device),
                            color = Color.White,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                        )
                        TextButton(
                            onClick = { pad.connect(device) },
                            enabled = pad.link == LinkState.READY,
                        ) { Text("Connect") }
                    }
                }
            }
        }
    }
}

// =============================================================================================
// Controller screen
// =============================================================================================

@Composable
fun ControllerScreen(pad: HidGamepad, onBack: () -> Unit) {
    DisposableEffect(Unit) { onDispose { pad.releaseAll() } }

    Box(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        // ---- left side: LT/LB, left stick, d-pad ----
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth(0.36f)
        ) {
            Row(Modifier.align(Alignment.TopStart), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PadButton("LT", width = 66.dp, height = 40.dp, shape = RoundedCornerShape(10.dp)) {
                    pad.setTrigger(0, it)
                }
                PadButton("LB", width = 66.dp, height = 40.dp, shape = RoundedCornerShape(10.dp)) {
                    pad.setButton(Btn.LB, it)
                }
            }
            Stick(128.dp, Modifier.align(Alignment.TopStart).padding(top = 58.dp, start = 6.dp)) { x, y ->
                pad.setStick(false, x, y)
            }
            DPad(116.dp, Modifier.align(Alignment.BottomEnd)) { u, d, l, r ->
                pad.setDpad(u, d, l, r)
            }
        }

        // ---- right side: RB/RT, face buttons, right stick ----
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .fillMaxWidth(0.36f)
        ) {
            Row(Modifier.align(Alignment.TopEnd), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PadButton("RB", width = 66.dp, height = 40.dp, shape = RoundedCornerShape(10.dp)) {
                    pad.setButton(Btn.RB, it)
                }
                PadButton("RT", width = 66.dp, height = 40.dp, shape = RoundedCornerShape(10.dp)) {
                    pad.setTrigger(1, it)
                }
            }
            Box(Modifier.align(Alignment.TopEnd).padding(top = 52.dp, end = 6.dp).size(136.dp)) {
                PadButton("Y", Modifier.align(Alignment.TopCenter), color = YellowY) { pad.setButton(Btn.Y, it) }
                PadButton("A", Modifier.align(Alignment.BottomCenter), color = GreenA) { pad.setButton(Btn.A, it) }
                PadButton("X", Modifier.align(Alignment.CenterStart), color = BlueX) { pad.setButton(Btn.X, it) }
                PadButton("B", Modifier.align(Alignment.CenterEnd), color = RedB) { pad.setButton(Btn.B, it) }
            }
            Stick(128.dp, Modifier.align(Alignment.BottomStart)) { x, y ->
                pad.setStick(true, x, y)
            }
        }

        // ---- center: Back / Guide / Start + status ----
        Row(
            Modifier.align(Alignment.TopCenter).padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PadButton("BACK", width = 62.dp, height = 32.dp, shape = RoundedCornerShape(16.dp)) {
                pad.setButton(Btn.BACK, it)
            }
            PadButton("◉", width = 44.dp, height = 44.dp) { pad.setButton(Btn.GUIDE, it) }
            PadButton("START", width = 62.dp, height = 32.dp, shape = RoundedCornerShape(16.dp)) {
                pad.setButton(Btn.START, it)
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                if (pad.link == LinkState.CONNECTED) "Connected to ${pad.hostName ?: "TV"}" else "Not connected",
                color = if (pad.link == LinkState.CONNECTED) GreenA else Color(0xFFFF8A80),
                fontSize = 12.sp,
            )
            TextButton(onClick = onBack) { Text("Connection settings", fontSize = 12.sp) }
        }
    }
}

// =============================================================================================
// Controls
// =============================================================================================

@Composable
fun PadButton(
    label: String,
    modifier: Modifier = Modifier,
    width: Dp = 50.dp,
    height: Dp = 50.dp,
    color: Color = Grey,
    shape: Shape = CircleShape,
    onChange: (Boolean) -> Unit,
) {
    var down by remember { mutableStateOf(false) }
    val view = LocalView.current
    val callback by rememberUpdatedState(onChange)

    Box(
        modifier
            .size(width, height)
            .clip(shape)
            .background(if (down) color else color.copy(alpha = 0.28f))
            .border(2.dp, color, shape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    down = true
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    callback(true)
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        down = false
                        callback(false)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

/** Analog stick. Reports x/y in -1..1 (y positive = down). */
@Composable
fun Stick(diameter: Dp, modifier: Modifier = Modifier, onMove: (Float, Float) -> Unit) {
    var knob by remember { mutableStateOf(Offset.Zero) } // normalized, -1..1
    val callback by rememberUpdatedState(onMove)
    var travelPx by remember { mutableStateOf(0f) }

    Box(
        modifier
            .size(diameter)
            .clip(CircleShape)
            .background(Color(0x22FFFFFF))
            .border(2.dp, Color(0x66FFFFFF), CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val radius = size.width / 2f
                    val center = Offset(radius, size.height / 2f)
                    val max = radius * 0.7f
                    travelPx = max
                    try {
                        var change: PointerInputChange = down
                        while (true) {
                            val d = change.position - center
                            val dist = d.getDistance()
                            val clamped = if (dist > max) d * (max / dist) else d
                            knob = clamped / max
                            callback(knob.x, knob.y)
                            change.consume()
                            val event = awaitPointerEvent()
                            change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                        }
                    } finally {
                        knob = Offset.Zero
                        callback(0f, 0f)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .offset { IntOffset((knob.x * travelPx).roundToInt(), (knob.y * travelPx).roundToInt()) }
                .size(diameter * 0.45f)
                .clip(CircleShape)
                .background(Color(0xCCFFFFFF))
        )
    }
}

/** Slide-friendly d-pad: one touch region, diagonals when you press toward a corner. */
@Composable
fun DPad(
    diameter: Dp,
    modifier: Modifier = Modifier,
    onDir: (up: Boolean, down: Boolean, left: Boolean, right: Boolean) -> Unit,
) {
    var up by remember { mutableStateOf(false) }
    var down by remember { mutableStateOf(false) }
    var left by remember { mutableStateOf(false) }
    var right by remember { mutableStateOf(false) }
    val callback by rememberUpdatedState(onDir)

    fun apply(u: Boolean, d: Boolean, l: Boolean, r: Boolean) {
        if (u == up && d == down && l == left && r == right) return
        up = u; down = d; left = l; right = r
        callback(u, d, l, r)
    }

    Box(
        modifier
            .size(diameter)
            .clip(CircleShape)
            .background(Color(0x22FFFFFF))
            .border(2.dp, Color(0x66FFFFFF), CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down0 = awaitFirstDown(requireUnconsumed = false)
                    val radius = size.width / 2f
                    val center = Offset(radius, size.height / 2f)
                    val t = radius * 0.28f
                    try {
                        var change: PointerInputChange = down0
                        while (true) {
                            val d = change.position - center
                            apply(d.y < -t, d.y > t, d.x < -t, d.x > t)
                            change.consume()
                            val event = awaitPointerEvent()
                            change = event.changes.firstOrNull { it.id == down0.id } ?: break
                            if (!change.pressed) break
                        }
                    } finally {
                        apply(false, false, false, false)
                    }
                }
            },
    ) {
        val on = Color.White
        val off = Color(0x55FFFFFF)
        Text("▲", Modifier.align(Alignment.TopCenter).padding(top = 8.dp), color = if (up) on else off, fontSize = 20.sp)
        Text("▼", Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp), color = if (down) on else off, fontSize = 20.sp)
        Text("◀", Modifier.align(Alignment.CenterStart).padding(start = 10.dp), color = if (left) on else off, fontSize = 20.sp)
        Text("▶", Modifier.align(Alignment.CenterEnd).padding(end = 10.dp), color = if (right) on else off, fontSize = 20.sp)
    }
}
