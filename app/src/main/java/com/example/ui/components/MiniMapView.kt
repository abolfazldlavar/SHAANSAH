package com.example.ui.components

import android.graphics.Color as AndroidColor
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.game.engine.GameSimulation
import com.example.game.model.Faction
import com.example.game.model.TileType
import com.example.ui.theme.BronzeBorder
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.PersianGold

@Composable
fun MiniMapView(
    simulation: GameSimulation,
    hudTick: Int,
    sizeDp: Dp = 104.dp,
    onJumpCamera: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val fillPaint = remember { Paint().apply { style = Paint.Style.FILL; isAntiAlias = false } }
    val strokePaint = remember { Paint().apply { style = Paint.Style.STROKE; strokeWidth = 2.5f } }

    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianPanel)
            .border(1.5.dp, PersianGold.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
    ) {
        Canvas(
            modifier = Modifier
                .size(sizeDp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val wx = (offset.x / size.width) * simulation.world.width
                        val wy = (offset.y / size.height) * simulation.world.height
                        onJumpCamera(wx, wy)
                    }
                }
        ) {
            // Tie redraw to lightweight HUD tick
            @Suppress("UNUSED_EXPRESSION") hudTick
            val world = simulation.world
            val cellW = size.width / world.width
            val cellH = size.height / world.height

            drawIntoCanvas { canvas ->
                val c = canvas.nativeCanvas
                c.drawColor(AndroidColor.rgb(16, 13, 12))

                // Sample every 2 tiles for blazing fast mini-map drawing
                val step = 2
                for (y in 0 until world.height step step) {
                    for (x in 0 until world.width step step) {
                        val fog = world.fogAt(x, y)
                        if (fog == 0) continue
                        val t = world.tileAt(x, y)
                        fillPaint.color = when (t) {
                            TileType.WATER, TileType.DEEP_WATER -> AndroidColor.rgb(42, 130, 172)
                            TileType.MOUNTAIN -> AndroidColor.rgb(112, 96, 84)
                            TileType.DESERT, TileType.SAND_DUNE -> AndroidColor.rgb(212, 172, 108)
                            TileType.FOREST_GROUND -> AndroidColor.rgb(65, 108, 52)
                            TileType.OASIS_GRASS -> AndroidColor.rgb(74, 152, 82)
                            TileType.ROAD -> AndroidColor.rgb(168, 145, 118)
                            TileType.GRASS -> AndroidColor.rgb(104, 142, 76)
                            else -> AndroidColor.rgb(180, 158, 106)
                        }
                        if (fog == 1) fillPaint.alpha = 150 else fillPaint.alpha = 255
                        c.drawRect(
                            x * cellW,
                            y * cellH,
                            (x + step) * cellW + 0.5f,
                            (y + step) * cellH + 0.5f,
                            fillPaint
                        )
                    }
                }
                fillPaint.alpha = 255

                // Neutral villages
                for (v in world.villages) {
                    fillPaint.color = when (v.owner) {
                        Faction.PLAYER -> AndroidColor.rgb(246, 214, 123)
                        Faction.ENEMY -> AndroidColor.rgb(220, 70, 65)
                        Faction.NEUTRAL -> AndroidColor.rgb(220, 225, 235)
                    }
                    c.drawCircle(v.tileX * cellW, v.tileY * cellH, 3.8f, fillPaint)
                }

                // Buildings
                for (b in world.buildings) {
                    if (b.faction == Faction.ENEMY && world.fogAt(b.tileX, b.tileY) == 0) continue
                    fillPaint.color = if (b.faction == Faction.PLAYER) AndroidColor.rgb(76, 215, 200)
                    else AndroidColor.rgb(225, 65, 60)
                    val s = (b.type.footprint * cellW).coerceAtLeast(3.5f)
                    c.drawRect(b.tileX * cellW, b.tileY * cellH, b.tileX * cellW + s, b.tileY * cellH + s, fillPaint)
                }

                // Units
                for (u in world.units) {
                    if (u.faction == Faction.ENEMY && world.fogAt(u.x.toInt(), u.y.toInt()) < 2) continue
                    fillPaint.color = if (u.faction == Faction.PLAYER) AndroidColor.rgb(246, 214, 123)
                    else AndroidColor.rgb(255, 85, 85)
                    c.drawRect(u.x * cellW - 1.5f, u.y * cellH - 1.5f, u.x * cellW + 1.5f, u.y * cellH + 1.5f, fillPaint)
                }

                // Camera viewport box
                val viewTilesW = (18f / simulation.zoom).coerceAtLeast(6f)
                val viewTilesH = (24f / simulation.zoom).coerceAtLeast(8f)
                strokePaint.color = AndroidColor.rgb(250, 230, 140)
                c.drawRect(
                    (simulation.cameraX - viewTilesW / 2f) * cellW,
                    (simulation.cameraY - viewTilesH / 2f) * cellH,
                    (simulation.cameraX + viewTilesW / 2f) * cellW,
                    (simulation.cameraY + viewTilesH / 2f) * cellH,
                    strokePaint
                )
            }
        }
    }
}
