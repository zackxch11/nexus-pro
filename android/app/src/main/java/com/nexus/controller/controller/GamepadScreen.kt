package com.nexus.controller.controller

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.controller.haptics.HapticControlEvent
import com.nexus.controller.haptics.NexusHapticEngine
import com.nexus.controller.networking.ConnectionStatus
import com.nexus.controller.networking.ConnectionTelemetry
import com.nexus.controller.profiles.ControllerProfile
import com.nexus.controller.themes.NexusPalette
import kotlin.math.roundToInt

/**
 * Clean, uncluttered Xbox Series X|S 3D controller screen.
 * - Single minimal Settings gear icon in top-right (all menus live in the vertical Settings window)
 * - Authentic center cluster: Guide/NEXUS button + 3 iconic small center buttons (View, Share, Menu)
 * - Supports live Drag-and-Drop repositioning when editLayoutMode = true!
 */
@Composable
fun GamepadScreen(
    profile: ControllerProfile,
    style: ControllerStyle,
    palette: NexusPalette,
    telemetry: ConnectionTelemetry,
    btConnected: Boolean,
    batteryPercent: Int,
    hapticEngine: NexusHapticEngine,
    editLayoutMode: Boolean = false,
    onUpdateLayout: (ControllerLayoutConfig) -> Unit = {},
    onExitEditLayout: () -> Unit = {},
    onStateChanged: (GamepadState) -> Unit,
    onOpenSettings: () -> Unit
) {
    var pressedMask by remember { mutableIntStateOf(0) }
    var lt by remember { mutableFloatStateOf(0f) }
    var rt by remember { mutableFloatStateOf(0f) }
    // Plain non-Compose axis holder so thumbstick movement NEVER recomposes the full controller UI!
    val axes = remember { FloatArray(4) } // [0]=lx, [1]=ly, [2]=rx, [3]=ry

    val layout = profile.landscapeLayout
    val placements = layout.placements

    val latestOnStateChanged by rememberUpdatedState(onStateChanged)
    DisposableEffect(Unit) {
        onDispose { latestOnStateChanged(GamepadState.NEUTRAL) }
    }

    fun emitState() {
        if (!editLayoutMode) latestOnStateChanged(GamepadState(pressedMask, axes[0], axes[1], axes[2], axes[3], lt, rt))
    }

    fun setButton(rawMask: Int, down: Boolean, haptic: HapticControlEvent) {
        if (editLayoutMode) return
        val mapped = profile.mapping.resolveMask(rawMask)
        val next = if (down) (pressedMask or mapped) else (pressedMask and mapped.inv())
        if (next != pressedMask) {
            pressedMask = next
            if (down) hapticEngine.trigger(haptic, profile.haptics)
            emitState()
        }
    }

    val bgBrush = when (style) {
        ControllerStyle.ELITE_3D -> Brush.radialGradient(listOf(palette.surface, palette.background))
        ControllerStyle.NEON_CYBER -> Brush.verticalGradient(listOf(palette.background, palette.surface, palette.background))
        ControllerStyle.MINIMAL_PRO -> Brush.verticalGradient(listOf(palette.background, palette.background))
        ControllerStyle.RACING_PRO -> Brush.horizontalGradient(listOf(palette.surface, palette.background, palette.surface))
    }

    val leftStickDp = (if (style == ControllerStyle.RACING_PRO) 156f else 136f) * layout.joystickScale
    val rightStickDp = (if (style == ControllerStyle.MINIMAL_PRO) 144f else 128f) * layout.joystickScale
    val faceBtnDp = 50f * layout.buttonScale
    val controlAlpha = layout.globalAlpha.coerceIn(0.25f, 1.0f)

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(bgBrush)
    ) {
        val density = LocalDensity.current
        val maxW = with(density) { maxWidth.toPx() }
        val maxH = with(density) { maxHeight.toPx() }

        @Composable
        fun DraggableControl(id: String, content: @Composable () -> Unit) {
            val defaultMap = ControllerLayoutConfig.defaultLandscapePlacements()
            val pos = placements[id] ?: defaultMap[id] ?: ControlPlacement(0.4f, 0.4f)
            val effectiveX = if (layout.leftHanded) (0.82f - pos.xFraction).coerceIn(0.01f, 0.88f) else pos.xFraction
            var px by remember(id, pos, layout.leftHanded, maxW) { mutableFloatStateOf(effectiveX * maxW) }
            var py by remember(id, pos, maxH) { mutableFloatStateOf(pos.yFraction * maxH) }

            Box(
                modifier = Modifier
                    .offset { IntOffset(px.roundToInt(), py.roundToInt()) }
                    .alpha(controlAlpha)
                    .then(
                        if (editLayoutMode) {
                            Modifier
                                .border(1.5.dp, palette.accent, RoundedCornerShape(14.dp))
                                .pointerInput(id) {
                                    detectDragGestures(
                                        onDragEnd = {
                                            val newMap = placements.toMutableMap()
                                            val nx = (px / maxW).coerceIn(0.01f, 0.88f)
                                            val ny = (py / maxH).coerceIn(0.01f, 0.85f)
                                            newMap[id] = pos.copy(xFraction = nx, yFraction = ny)
                                            onUpdateLayout(layout.copy(placements = newMap))
                                        }
                                    ) { change, drag ->
                                        change.consume()
                                        px = (px + drag.x).coerceIn(0f, maxW - 80f)
                                        py = (py + drag.y).coerceIn(0f, maxH - 80f)
                                    }
                                }
                                .padding(4.dp)
                        } else Modifier
                    )
            ) {
                content()
            }
        }

        // LB / LT / RT / RB
        DraggableControl("lb") {
            TactilePillButton("LB", palette, style, (pressedMask and XboxButtonMask.LB) != 0) {
                setButton(XboxButtonMask.LB, it, HapticControlEvent.BUMPER)
            }
        }
        DraggableControl("lt") {
            AnalogTriggerSlider(
                label = if (style == ControllerStyle.RACING_PRO) "BRAKE" else "LT",
                width = if (style == ControllerStyle.RACING_PRO) 124.dp else 94.dp,
                palette = palette, style = style, value = lt
            ) { raw ->
                if (!editLayoutMode) {
                    val p = AnalogMathEngine.processTrigger(raw, profile.leftTrigger)
                    if (lt == 0f && p > 0.1f) hapticEngine.trigger(HapticControlEvent.TRIGGER, profile.haptics)
                    lt = p; emitState()
                }
            }
        }
        DraggableControl("rt") {
            AnalogTriggerSlider(
                label = if (style == ControllerStyle.RACING_PRO) "GAS" else "RT",
                width = if (style == ControllerStyle.RACING_PRO) 124.dp else 94.dp,
                palette = palette, style = style, value = rt
            ) { raw ->
                if (!editLayoutMode) {
                    val p = AnalogMathEngine.processTrigger(raw, profile.rightTrigger)
                    if (rt == 0f && p > 0.1f) hapticEngine.trigger(HapticControlEvent.TRIGGER, profile.haptics)
                    rt = p; emitState()
                }
            }
        }
        DraggableControl("rb") {
            TactilePillButton("RB", palette, style, (pressedMask and XboxButtonMask.RB) != 0) {
                setButton(XboxButtonMask.RB, it, HapticControlEvent.BUMPER)
            }
        }

        // Center Xbox Series X|S Cluster: Glowing NEXUS Guide + 3 Iconic Small White/Clean Center Buttons (View, Share, Menu)
        DraggableControl("center") {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Iconic Xbox / NEXUS Guide Sphere
                TactileRoundButton(
                    label = "N",
                    size = 46.dp,
                    palette = palette,
                    style = style,
                    pressed = (pressedMask and XboxButtonMask.GUIDE) != 0,
                    accentOverride = palette.accent,
                    isCenterWhiteButton = false
                ) { setButton(XboxButtonMask.GUIDE, it, HapticControlEvent.MENU_INTERACTION) }

                // View (left) & Menu (right) small circular buttons
                Row(horizontalArrangement = Arrangement.spacedBy(34.dp), verticalAlignment = Alignment.CenterVertically) {
                    TactileRoundButton(
                        label = "⧉",
                        size = 32.dp,
                        palette = palette,
                        style = style,
                        pressed = (pressedMask and XboxButtonMask.BACK) != 0,
                        isCenterWhiteButton = true
                    ) { setButton(XboxButtonMask.BACK, it, HapticControlEvent.MENU_INTERACTION) }

                    TactileRoundButton(
                        label = "☰",
                        size = 32.dp,
                        palette = palette,
                        style = style,
                        pressed = (pressedMask and XboxButtonMask.START) != 0,
                        isCenterWhiteButton = true
                    ) { setButton(XboxButtonMask.START, it, HapticControlEvent.MENU_INTERACTION) }
                }

                // Iconic Xbox Series Share / Capture small pill button in the middle-bottom
                Box(
                    modifier = Modifier
                        .width(38.dp).height(24.dp)
                        .shadow(4.dp, RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (palette.isLight) Color(0xFFFFFFFF) else Color(0xFFEAEFF5))
                        .border(1.dp, Color(0xFFB8C2CF), RoundedCornerShape(12.dp))
                        .clickable { hapticEngine.trigger(HapticControlEvent.MENU_INTERACTION, profile.haptics) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("⬆", color = Color(0xFF1E242D), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Left Analog Stick + L3
        DraggableControl("left_stick") {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AnalogThumbstick(size = leftStickDp.dp, palette = palette, style = style, stickConfig = profile.leftStick) { x, y ->
                    if (!editLayoutMode) { axes[0] = x; axes[1] = y; emitState() }
                }
                TactileRoundButton("L3", 34.dp, palette, style, (pressedMask and XboxButtonMask.L3) != 0, isCenterWhiteButton = palette.isLight) {
                    setButton(XboxButtonMask.L3, it, HapticControlEvent.STICK_CLICK)
                }
            }
        }

        // Authentic Faceted 3D Xbox Hybrid D-Pad
        DraggableControl("dpad") {
            Box(
                modifier = Modifier
                    .size(124.dp)
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color(0xFF282D36), palette.stickDish, Color(0xFF0A0C10))))
                    .border(1.5.dp, palette.border, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DpadSegment("▲", (pressedMask and XboxButtonMask.DPAD_UP) != 0, palette.accent) { setButton(XboxButtonMask.DPAD_UP, it, HapticControlEvent.DPAD) }
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        DpadSegment("◀", (pressedMask and XboxButtonMask.DPAD_LEFT) != 0, palette.accent) { setButton(XboxButtonMask.DPAD_LEFT, it, HapticControlEvent.DPAD) }
                        DpadSegment("▶", (pressedMask and XboxButtonMask.DPAD_RIGHT) != 0, palette.accent) { setButton(XboxButtonMask.DPAD_RIGHT, it, HapticControlEvent.DPAD) }
                    }
                    DpadSegment("▼", (pressedMask and XboxButtonMask.DPAD_DOWN) != 0, palette.accent) { setButton(XboxButtonMask.DPAD_DOWN, it, HapticControlEvent.DPAD) }
                }
            }
        }

        // Right Stick + R3
        DraggableControl("right_stick") {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AnalogThumbstick(size = rightStickDp.dp, palette = palette, style = style, stickConfig = profile.rightStick) { x, y ->
                    if (!editLayoutMode) { axes[2] = x; axes[3] = y; emitState() }
                }
                TactileRoundButton("R3", 34.dp, palette, style, (pressedMask and XboxButtonMask.R3) != 0, isCenterWhiteButton = palette.isLight) {
                    setButton(XboxButtonMask.R3, it, HapticControlEvent.STICK_CLICK)
                }
            }
        }

        // Authentic Glossy Black 3D ABXY Domes with Vivid Xbox Colors
        DraggableControl("face_abxy") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TactileRoundButton("Y", faceBtnDp.dp, palette, style, (pressedMask and XboxButtonMask.Y) != 0, Color(0xFFFFC107), isXboxFace = true) {
                    setButton(XboxButtonMask.Y, it, HapticControlEvent.BUTTON_Y)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(38.dp)) {
                    TactileRoundButton("X", faceBtnDp.dp, palette, style, (pressedMask and XboxButtonMask.X) != 0, Color(0xFF2196F3), isXboxFace = true) {
                        setButton(XboxButtonMask.X, it, HapticControlEvent.BUTTON_X)
                    }
                    TactileRoundButton("B", faceBtnDp.dp, palette, style, (pressedMask and XboxButtonMask.B) != 0, Color(0xFFEF4444), isXboxFace = true) {
                        setButton(XboxButtonMask.B, it, HapticControlEvent.BUTTON_B)
                    }
                }
                TactileRoundButton("A", faceBtnDp.dp, palette, style, (pressedMask and XboxButtonMask.A) != 0, Color(0xFF22C55E), isXboxFace = true) {
                    setButton(XboxButtonMask.A, it, HapticControlEvent.BUTTON_A)
                }
            }
        }

        // Single Clean Floating Settings Gear Button + Tiny Status Dot (Zero Clutter!)
        if (!editLayoutMode) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 12.dp)
                    .shadow(6.dp, RoundedCornerShape(22.dp))
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.glassSurface)
                    .border(1.dp, palette.border, RoundedCornerShape(22.dp))
                    .clickable { onOpenSettings() }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val isLive = btConnected || telemetry.status == ConnectionStatus.CONNECTED
                Box(Modifier.size(8.dp).clip(CircleShape).background(if (isLive) Color(0xFF22C55E) else Color(0xFFEF4444)))
                Text("${batteryPercent}%", color = palette.textMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
            }
        } else {
            // Drag-and-drop edit mode bar
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
                    .shadow(10.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.surface)
                    .border(1.5.dp, palette.accent, RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Drag any stick or button to move it", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                TextButton(onClick = { onUpdateLayout(ControllerLayoutConfig()) }) { Text("Reset", color = palette.textMuted) }
                Button(onClick = onExitEditLayout, colors = ButtonDefaults.buttonColors(containerColor = palette.accent)) {
                    Text("Done", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun DpadSegment(symbol: String, pressed: Boolean, accent: Color, onPressChanged: (Boolean) -> Unit) {
    val currentOnPress by rememberUpdatedState(onPressChanged)
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (pressed) accent.copy(alpha = 0.85f) else Color.Transparent)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    currentOnPress(true)
                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) { ch.consume(); break }
                            ch.consume()
                        }
                    } finally {
                        currentOnPress(false)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, color = if (pressed) Color.Black else Color(0xFFCBD5E1), fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun AnalogThumbstick(
    size: Dp,
    palette: NexusPalette,
    style: ControllerStyle = ControllerStyle.ELITE_3D,
    stickConfig: StickConfig,
    onStickChange: (Float, Float) -> Unit
) {
    var knobX by remember { mutableFloatStateOf(0f) }
    var knobY by remember { mutableFloatStateOf(0f) }
    val currentConfig by rememberUpdatedState(stickConfig)
    val currentOnStick by rememberUpdatedState(onStickChange)

    Canvas(
        modifier = Modifier
            .size(size)
            .systemGestureExclusion()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    val radius = (this.size.width / 2f) * 0.78f

                    fun update(pos: Offset) {
                        val dx = ((pos.x - center.x) / radius).coerceIn(-1f, 1f)
                        val dy = (-(pos.y - center.y) / radius).coerceIn(-1f, 1f)
                        val (px, py) = AnalogMathEngine.processStick(dx, dy, knobX, knobY, true, currentConfig)
                        knobX = px; knobY = py
                        currentOnStick(px, py)
                    }

                    try {
                        update(down.position)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null) {
                                // Only exit if ALL pointers are up; never drop on another finger's event
                                if (event.changes.none { it.pressed }) break
                                continue
                            }
                            if (!change.pressed) { change.consume(); break }
                            change.consume()
                            update(change.position)
                        }
                    } finally {
                        knobX = 0f; knobY = 0f
                        currentOnStick(0f, 0f)
                    }
                }
            }
    ) {
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        val r = this.size.minDimension / 2f

        // Outer anti-friction ring
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF0A0D12), palette.surface, palette.border),
                center = c, radius = r
            ),
            radius = r, center = c
        )
        drawCircle(
            color = if (style == ControllerStyle.NEON_CYBER) palette.accent else palette.border,
            radius = r - 2f, center = c, style = Stroke(3.5f)
        )

        // Authentic 3D Concave Black Xbox Thumbstick
        val knobCenter = Offset(c.x + knobX * r * 0.60f, c.y - knobY * r * 0.60f)
        val knobR = r * 0.44f
        drawCircle(color = Color.Black.copy(alpha = 0.45f), radius = knobR * 1.06f, center = Offset(knobCenter.x, knobCenter.y + 6f))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF3A414D), Color(0xFF1A1E24), Color(0xFF0C0E12)),
                center = Offset(knobCenter.x - knobR * 0.2f, knobCenter.y - knobR * 0.2f),
                radius = knobR * 1.25f
            ),
            radius = knobR, center = knobCenter
        )
        // Textured concave dish ring
        drawCircle(
            color = if (style == ControllerStyle.NEON_CYBER) palette.accent else Color(0xFF475569),
            radius = knobR * 0.72f, center = knobCenter, style = Stroke(2.5f)
        )
    }
}

@Composable
fun AnalogTriggerSlider(label: String, width: Dp, palette: NexusPalette, style: ControllerStyle, value: Float, onRawChange: (Float) -> Unit) {
    val currentOnRaw by rememberUpdatedState(onRawChange)
    val brush = Brush.horizontalGradient(
        listOf(
            if (value > 0.05f) palette.accent.copy(alpha = 0.35f + value * 0.55f) else palette.surface,
            palette.glassSurface
        )
    )
    Box(
        modifier = Modifier
            .width(width).height(38.dp)
            .shadow(if (style == ControllerStyle.ELITE_3D) 5.dp else 0.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .background(brush)
            .border(1.5.dp, if (value > 0.05f) palette.accent else palette.border, RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    try {
                        currentOnRaw((down.position.x / size.width).coerceIn(0f, 1f))
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) { ch.consume(); break }
                            ch.consume()
                            currentOnRaw((ch.position.x / size.width).coerceIn(0f, 1f))
                        }
                    } finally {
                        currentOnRaw(0f)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text("$label ${(value * 100).toInt()}%", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
    }
}

@Composable
fun TactilePillButton(label: String, palette: NexusPalette, style: ControllerStyle, pressed: Boolean, onPressChanged: (Boolean) -> Unit) {
    val currentOnPress by rememberUpdatedState(onPressChanged)
    Box(
        modifier = Modifier
            .width(66.dp).height(38.dp)
            .shadow(if (style == ControllerStyle.ELITE_3D && !pressed) 5.dp else 0.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .background(if (pressed) palette.accent else palette.surface)
            .border(1.5.dp, if (pressed) palette.accent else palette.border, RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    currentOnPress(true)
                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) { ch.consume(); break }
                            ch.consume()
                        }
                    } finally {
                        currentOnPress(false)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (pressed) Color.Black else palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

@Composable
fun TactileRoundButton(
    label: String,
    size: Dp,
    palette: NexusPalette,
    style: ControllerStyle,
    pressed: Boolean,
    accentOverride: Color? = null,
    isXboxFace: Boolean = false,
    isCenterWhiteButton: Boolean = false,
    onPressChanged: (Boolean) -> Unit
) {
    val currentOnPress by rememberUpdatedState(onPressChanged)
    val activeColor = accentOverride ?: palette.accent
    val domeBrush = when {
        pressed -> Brush.radialGradient(listOf(activeColor, activeColor.copy(alpha = 0.75f)))
        isCenterWhiteButton -> Brush.radialGradient(listOf(Color(0xFFFFFFFF), Color(0xFFE5EAF0)))
        isXboxFace -> Brush.radialGradient(listOf(Color(0xFF333945), Color(0xFF15181F), Color(0xFF0A0C10)))
        else -> Brush.radialGradient(listOf(palette.surface, palette.background))
    }

    val labelColor = when {
        pressed -> Color.Black
        isCenterWhiteButton -> Color(0xFF1E242D)
        isXboxFace -> activeColor
        else -> palette.textPrimary
    }

    Box(
        modifier = Modifier
            .size(size)
            .shadow(if (!pressed) 7.dp else 0.dp, CircleShape)
            .clip(CircleShape)
            .background(domeBrush)
            .border(
                if (pressed) 2.5.dp else 1.2.dp,
                if (pressed) activeColor else if (isCenterWhiteButton) Color(0xFFB8C2CF) else palette.border,
                CircleShape
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    currentOnPress(true)
                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) { ch.consume(); break }
                            ch.consume()
                        }
                    } finally {
                        currentOnPress(false)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = labelColor, fontWeight = FontWeight.ExtraBold, fontSize = if (size < 36.dp) 12.sp else 16.sp)
    }
}
