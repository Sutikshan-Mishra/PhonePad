package com.example.phonepad

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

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
        pad.link == LinkState.STARTING -> "Starting"
        pad.link == LinkState.READY -> "Ready to pair"
        pad.link == LinkState.CONNECTING -> "Connecting to ${pad.hostName ?: "TV"}"
        else -> "Connected to ${pad.hostName ?: "TV"}"
    }
    val statusColor = when {
        !hasPermission || pad.link == LinkState.UNAVAILABLE -> Ios.Red
        pad.link == LinkState.STARTING || pad.link == LinkState.CONNECTING -> Ios.Orange
        pad.link == LinkState.READY -> Ios.Blue
        else -> Ios.Green
    }

    Row(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 40.dp, vertical = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(40.dp),
    ) {
        // ---- left: title, status, actions ----
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                "PhonePad",
                color = Ios.Label,
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1).sp,
            )
            Spacer(Modifier.height(6.dp))
            StatusPill(status, statusColor)
            Spacer(Modifier.height(22.dp))

            if (!hasPermission) {
                IosButton("Allow Bluetooth", Modifier.fillMaxWidth(), onClick = onRequestPermission)
            } else {
                IosButton("Make Phone Visible", Modifier.fillMaxWidth(), onClick = onMakeDiscoverable)
            }
            Spacer(Modifier.height(10.dp))
            IosButton(
                "Open Controller",
                Modifier.fillMaxWidth(),
                style = ButtonStyle.Tinted,
                onClick = onOpenPad,
            )
            if (pad.link == LinkState.CONNECTED) {
                Spacer(Modifier.height(10.dp))
                IosButton(
                    "Disconnect",
                    Modifier.fillMaxWidth(),
                    style = ButtonStyle.Destructive,
                    onClick = { pad.disconnect() },
                )
            }

            Spacer(Modifier.height(18.dp))
            Text(
                "On the TV, open Settings, Remotes & Accessories, Add accessory. " +
                    "Tap Make Phone Visible, pick this phone on the TV, then tap the TV in the list.",
                color = Ios.Label2,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
        }

        // ---- right: paired devices ----
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "PAIRED DEVICES",
                    color = Ios.Label2,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.4.sp,
                )
                TextAction("Refresh") { tick++ }
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Ios.Cell)
            ) {
                if (devices.isEmpty()) {
                    Text(
                        "Nothing paired yet. Pair the TV first.",
                        color = Ios.Label2,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                devices.forEachIndexed { index, device ->
                    if (index > 0) {
                        Box(
                            Modifier
                                .padding(start = 16.dp)
                                .fillMaxWidth()
                                .height(0.5.dp)
                                .background(Ios.Separator)
                        )
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 4.dp)
                            .height(52.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            pad.nameOf(device),
                            color = Ios.Label,
                            fontSize = 16.sp,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                        )
                        TextAction("Connect", enabled = pad.link == LinkState.READY) {
                            pad.connect(device)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(8.dp))
        Text(text, color = Ios.Label2, fontSize = 15.sp, maxLines = 2)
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
                PadButton("LT", width = 66.dp, height = 40.dp, shape = RoundedCornerShape(12.dp)) {
                    pad.setTrigger(0, it)
                }
                PadButton("LB", width = 66.dp, height = 40.dp, shape = RoundedCornerShape(12.dp)) {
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
                PadButton("RB", width = 66.dp, height = 40.dp, shape = RoundedCornerShape(12.dp)) {
                    pad.setButton(Btn.RB, it)
                }
                PadButton("RT", width = 66.dp, height = 40.dp, shape = RoundedCornerShape(12.dp)) {
                    pad.setTrigger(1, it)
                }
            }
            Box(Modifier.align(Alignment.TopEnd).padding(top = 52.dp, end = 6.dp).size(136.dp)) {
                FaceButton("Y", Ios.Yellow, Modifier.align(Alignment.TopCenter)) { pad.setButton(Btn.Y, it) }
                FaceButton("A", Ios.Green, Modifier.align(Alignment.BottomCenter)) { pad.setButton(Btn.A, it) }
                FaceButton("X", Ios.Blue, Modifier.align(Alignment.CenterStart)) { pad.setButton(Btn.X, it) }
                FaceButton("B", Ios.Red, Modifier.align(Alignment.CenterEnd)) { pad.setButton(Btn.B, it) }
            }
            Stick(128.dp, Modifier.align(Alignment.BottomStart)) { x, y ->
                pad.setStick(true, x, y)
            }
        }

        // ---- center: Back / Guide / Start ----
        Row(
            Modifier.align(Alignment.TopCenter).padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PadButton("Back", width = 62.dp, height = 32.dp, shape = RoundedCornerShape(16.dp), fontSize = 12.sp) {
                pad.setButton(Btn.BACK, it)
            }
            PadButton(
                "",
                width = 40.dp,
                height = 40.dp,
                shape = CircleShape,
                content = {
                    Canvas(Modifier.size(18.dp)) {
                        drawCircle(Ios.Blue, radius = size.minDimension / 2f - 1.dp.toPx(), style = Stroke(width = 2.dp.toPx()))
                        drawCircle(Ios.Blue, radius = size.minDimension / 5f)
                    }
                },
            ) {
                pad.setButton(Btn.GUIDE, it)
            }
            PadButton("Start", width = 62.dp, height = 32.dp, shape = RoundedCornerShape(16.dp), fontSize = 12.sp) {
                pad.setButton(Btn.START, it)
            }
        }

        // ---- bottom center: status ----
        Column(
            Modifier.align(Alignment.BottomCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val connected = pad.link == LinkState.CONNECTED
            StatusPill(
                if (connected) "Connected to ${pad.hostName ?: "TV"}" else "Not connected",
                if (connected) Ios.Green else Ios.Red,
            )
            TextAction("Connection Settings", onClick = onBack)
        }
    }
}

// =============================================================================================
// Controls
// =============================================================================================

/** Round A/B/X/Y button: tinted at rest, solid color while pressed. */
@Composable
fun FaceButton(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    onChange: (Boolean) -> Unit,
) {
    PadButton(
        label,
        modifier,
        width = 52.dp,
        height = 52.dp,
        shape = CircleShape,
        idle = color.copy(alpha = 0.16f),
        active = color,
        textColor = color,
        activeTextColor = Ios.Black,
        fontSize = 19.sp,
        onChange = onChange,
    )
}

@Composable
fun PadButton(
    label: String,
    modifier: Modifier = Modifier,
    width: Dp = 50.dp,
    height: Dp = 50.dp,
    shape: Shape = CircleShape,
    idle: Color = Ios.Cell,
    active: Color = Ios.Cell3,
    textColor: Color = Ios.Label2,
    activeTextColor: Color = Ios.Label,
    fontSize: TextUnit = 14.sp,
    content: (@Composable BoxScope.() -> Unit)? = null,
    onChange: (Boolean) -> Unit,
) {
    var down by remember { mutableStateOf(false) }
    val view = LocalView.current
    val callback by rememberUpdatedState(onChange)
    val scale by animateFloatAsState(if (down) 0.94f else 1f, label = "padScale")

    Box(
        modifier
            .size(width, height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(if (down) active else idle)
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
        if (content != null) {
            content()
        } else {
            Text(
                label,
                color = if (down) activeTextColor else textColor,
                fontWeight = FontWeight.SemiBold,
                fontSize = fontSize,
            )
        }
    }
}

/** Analog stick. Reports x/y in -1..1 (y positive = down). */
@Composable
fun Stick(diameter: Dp, modifier: Modifier = Modifier, onMove: (Float, Float) -> Unit) {
    var knob by remember { mutableStateOf(Offset.Zero) } // normalized, -1..1
    val callback by rememberUpdatedState(onMove)
    var travelPx by remember { mutableStateOf(0f) }
    val active = knob != Offset.Zero

    Box(
        modifier
            .size(diameter)
            .clip(CircleShape)
            .background(Ios.Cell)
            .border(1.dp, Ios.Cell2, CircleShape)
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
                .size(diameter * 0.44f)
                .clip(CircleShape)
                .background(if (active) Color(0xFFE5E5EA) else Ios.Knob)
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
            .background(Ios.Cell)
            .border(1.dp, Ios.Cell2, CircleShape)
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
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension / 2f
            val dist = r * 0.62f
            val s = r * 0.14f
            val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

            fun chevron(ux: Float, uy: Float, on: Boolean) {
                val px = -uy
                val py = ux
                val tip = Offset(c.x + ux * (dist + s * 0.5f), c.y + uy * (dist + s * 0.5f))
                val a = Offset(c.x + ux * (dist - s * 0.5f) + px * s, c.y + uy * (dist - s * 0.5f) + py * s)
                val b = Offset(c.x + ux * (dist - s * 0.5f) - px * s, c.y + uy * (dist - s * 0.5f) - py * s)
                val path = Path().apply {
                    moveTo(a.x, a.y)
                    lineTo(tip.x, tip.y)
                    lineTo(b.x, b.y)
                }
                drawPath(path, if (on) Ios.Label else Ios.Label3, style = stroke)
            }
            chevron(0f, -1f, up)
            chevron(0f, 1f, down)
            chevron(-1f, 0f, left)
            chevron(1f, 0f, right)
        }
    }
}

// =============================================================================================
// iOS-style buttons
// =============================================================================================

enum class ButtonStyle { Filled, Tinted, Destructive }

@Composable
fun IosButton(
    text: String,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Filled,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val alpha by animateFloatAsState(
        if (!enabled) 0.4f else if (pressed) 0.6f else 1f,
        label = "buttonAlpha",
    )
    val bg = when (style) {
        ButtonStyle.Filled -> Ios.Blue
        ButtonStyle.Tinted -> Ios.Cell
        ButtonStyle.Destructive -> Ios.Cell
    }
    val fg = when (style) {
        ButtonStyle.Filled -> Color.White
        ButtonStyle.Tinted -> Ios.Blue
        ButtonStyle.Destructive -> Ios.Red
    }
    Box(
        modifier
            .height(50.dp)
            .alpha(alpha)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = fg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Plain blue text action, like a navigation bar button. */
@Composable
fun TextAction(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val alpha by animateFloatAsState(
        if (!enabled) 0.35f else if (pressed) 0.5f else 1f,
        label = "actionAlpha",
    )
    Text(
        text,
        color = Ios.Blue,
        fontSize = 15.sp,
        modifier = Modifier
            .alpha(alpha)
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
    )
}
