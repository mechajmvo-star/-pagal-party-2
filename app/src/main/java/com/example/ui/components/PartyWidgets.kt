package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import kotlin.math.hypot

/** Chunky 3D glossy cartoon button inspired by Fall Guys / Stumble Guys UI */
@Composable
fun PartyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    topColor: Color = PartyYellow,
    bottomColor: Color = PartyOrange,
    borderColor: Color = Color.White,
    textColor: Color = PartyNavy,
    icon: ImageVector? = null,
    height: Dp = 52.dp,
    tag: String = "party_button",
    enabled: Boolean = true
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, spring(stiffness = 600f), label = "btnScale")

    Box(
        modifier = modifier
            .scale(scale)
            .heightIn(min = 48.dp)
            .height(height)
            .shadow(if (pressed) 2.dp else 7.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (enabled) Brush.verticalGradient(listOf(topColor, bottomColor))
                else Brush.verticalGradient(listOf(Color.Gray, Color.DarkGray))
            )
            .border(2.5.dp, borderColor.copy(alpha = if (enabled) 0.9f else 0.4f), RoundedCornerShape(18.dp))
            .clickable(interactionSource = src, indication = ripple(), enabled = enabled, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        // Subtle glossy top highlight
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.45f)
                .align(Alignment.TopCenter)
                .padding(horizontal = 6.dp, vertical = 3.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.25f))
        )
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(7.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleLarge,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    color: Color = SurfaceGlassDark,
    borderColor: Color = SurfaceGlassBorder,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(color)
            .border(2.dp, borderColor, RoundedCornerShape(22.dp)),
        content = content
    )
}

@Composable
fun CurrencyBadge(
    value: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(PartyNavy.copy(alpha = 0.82f))
            .border(1.8.dp, tint.copy(alpha = 0.8f), RoundedCornerShape(50))
            .padding(horizontal = 11.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(5.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1)
    }
}

/** Responsive multi-touch Virtual Joystick */
@Composable
fun VirtualJoystick(
    modifier: Modifier = Modifier,
    size: Dp = 132.dp,
    onMove: (x: Float, y: Float) -> Unit
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(size)
            .testTag("virtual_joystick")
            .pointerInput(size) {
                val maxR = size.toPx() * 0.34f
                detectDragGestures(
                    onDragStart = { offset ->
                        val center = Offset(size.toPx() * 0.5f, size.toPx() * 0.5f)
                        val delta = offset - center
                        val len = hypot(delta.x, delta.y).coerceAtLeast(0.01f)
                        val clamped = if (len > maxR) delta * (maxR / len) else delta
                        knobOffset = clamped
                        onMove(clamped.x / maxR, -clamped.y / maxR)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val next = knobOffset + dragAmount
                        val len = hypot(next.x, next.y).coerceAtLeast(0.01f)
                        val clamped = if (len > maxR) next * (maxR / len) else next
                        knobOffset = clamped
                        onMove(clamped.x / maxR, -clamped.y / maxR)
                    },
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
            val r = this.size.minDimension * 0.46f
            drawCircle(Color(0x551A1446), radius = r, center = c)
            drawCircle(Color.White.copy(alpha = 0.55f), radius = r, center = c, style = Stroke(width = 4.dp.toPx()))
            // Directional arrows
            val aR = r * 0.72f
            listOf(Offset(0f, -aR), Offset(0f, aR), Offset(-aR, 0f), Offset(aR, 0f)).forEach { off ->
                drawCircle(Color.White.copy(alpha = 0.35f), radius = 3.5.dp.toPx(), center = c + off)
            }
            // Inner draggable knob
            val knobCenter = c + knobOffset
            drawCircle(
                brush = Brush.radialGradient(listOf(Color.White, PartyCyan), center = knobCenter - Offset(6f, 6f)),
                radius = r * 0.40f,
                center = knobCenter
            )
            drawCircle(Color.White, radius = r * 0.40f, center = knobCenter, style = Stroke(width = 3.dp.toPx()))
        }
    }
}

/** Round tactile action button for JUMP, DIVE, GRAB */
@Composable
fun ActionRoundButton(
    label: String,
    icon: ImageVector,
    topColor: Color,
    bottomColor: Color,
    size: Dp,
    tag: String,
    onPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.88f else 1f, spring(stiffness = 700f), label = "actScale")

    Box(
        modifier = modifier
            .scale(scale)
            .size(size)
            .shadow(if (pressed) 2.dp else 8.dp, CircleShape)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .border(3.dp, Color.White.copy(alpha = 0.9f), CircleShape)
            .clickable(interactionSource = src, indication = ripple(), onClick = onPress)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(size * 0.40f))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 10.sp),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ModalScreenShell(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    trailing: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xDD1A1446), Color(0xCC241C5C), Color(0xDD120E36))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(PartyPink)
                        .border(2.dp, Color.White, CircleShape)
                        .testTag("modal_back_button")
                ) {
                    Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.headlineMedium, color = PartyYellow, maxLines = 1)
                    if (!subtitle.isNullOrBlank()) {
                        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f), maxLines = 1)
                    }
                }
                trailing()
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}
