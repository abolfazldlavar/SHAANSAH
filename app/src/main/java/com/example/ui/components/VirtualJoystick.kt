package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.CrimsonBanner
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ParchmentText
import com.example.ui.theme.PersianGold
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun VirtualJoystick(
    onVelocityChange: (Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val maxRadiusPx = with(LocalDensity.current) { 30.dp.toPx() }
    var knob by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(92.dp)
            .clip(CircleShape)
            .background(ObsidianPanel.copy(alpha = 0.65f))
            .border(1.5.dp, PersianGold.copy(alpha = 0.65f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knob = Offset.Zero
                        onVelocityChange(Offset.Zero)
                    },
                    onDragCancel = {
                        knob = Offset.Zero
                        onVelocityChange(Offset.Zero)
                    }
                ) { change, dragAmount ->
                    change.consume()
                    val next = knob + dragAmount
                    val dist = hypot(next.x, next.y)
                    val clamped = if (dist > maxRadiusPx) {
                        Offset(next.x / dist * maxRadiusPx, next.y / dist * maxRadiusPx)
                    } else next
                    knob = clamped
                    onVelocityChange(Offset(clamped.x / maxRadiusPx, clamped.y / maxRadiusPx))
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knob.x.roundToInt(), knob.y.roundToInt()) }
                .size(34.dp)
                .clip(CircleShape)
                .background(PersianGold.copy(alpha = 0.82f))
                .border(1.5.dp, ObsidianPanel, CircleShape)
        )
    }
}

@Composable
fun CameraQuickControls(
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onGoPalace: () -> Unit,
    onGoEnemy: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianPanel.copy(alpha = 0.78f))
            .border(1.dp, BronzeBorder, RoundedCornerShape(12.dp)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IconButton(onClick = onZoomIn, modifier = Modifier.testTag("zoom_in_btn")) {
            Icon(Icons.Rounded.Add, contentDescription = "بزرگ‌نمایی", tint = ParchmentText, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onZoomOut, modifier = Modifier.testTag("zoom_out_btn")) {
            Icon(Icons.Rounded.Remove, contentDescription = "کوچک‌نمایی", tint = ParchmentText, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(2.dp))
        IconButton(onClick = onGoPalace, modifier = Modifier.testTag("jump_palace_btn")) {
            Icon(Icons.Rounded.Home, contentDescription = "کاخ شاهنشاهی", tint = PersianGold, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onGoEnemy, modifier = Modifier.testTag("jump_enemy_btn")) {
            Icon(Icons.Rounded.Flag, contentDescription = "قلعه دشمن", tint = CrimsonBanner, modifier = Modifier.size(18.dp))
        }
    }
}
