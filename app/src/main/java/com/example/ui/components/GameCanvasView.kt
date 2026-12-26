package com.example.ui.components

import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.example.game.engine.GameSimulation
import com.example.game.engine.SpriteSheetBank
import com.example.game.engine.ThirdPartyAtlasBank
import com.example.game.model.BuildingType
import com.example.game.model.CityBuildingType
import com.example.game.model.Faction
import com.example.game.model.NaturalFeatureType
import com.example.game.model.DepositType
import com.example.game.model.ParticleKind
import com.example.game.model.TileType
import com.example.game.model.UnitType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GameCanvasView(
    simulation: GameSimulation,
    sprites: SpriteSheetBank,
    joystickVelocity: Offset,
    cameraSpeedMultiplier: Float,
    graphicsQuality: String = "high",
    onHudRefresh: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var frameTick by remember { mutableLongStateOf(0L) }
    val appContext = LocalContext.current.applicationContext
    val thirdPartySprites = remember(appContext) { ThirdPartyAtlasBank(appContext) }
    val citizenSpriteNames = remember { (1..24).map { "medievalUnit_${it.toString().padStart(2, '0')}.png" } }
    var viewSize by remember { mutableStateOf(IntSize(1080, 1920)) }
    var ghostTile by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    val qualityLevel = when (graphicsQuality) { "low" -> 1; "medium" -> 2; "ultra" -> 4; else -> 3 }
    val paintBitmap = remember { Paint().apply { isFilterBitmap = false; isAntiAlias = false } }
    val paintFill = remember(qualityLevel) { Paint().apply { style = Paint.Style.FILL; isAntiAlias = qualityLevel >= 3 } }
    val paintStroke = remember(qualityLevel) { Paint().apply { style = Paint.Style.STROKE; strokeWidth = 3f; isAntiAlias = qualityLevel >= 3 } }
    val paintText = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            textSize = 26f
            isFakeBoldText = true
        }
    }
    val dstRect = remember { RectF() }
    val srcRect = remember { Rect() }

    // Dedicated smooth 60fps simulation & render loop
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        var hudAccum = 0f
        var frameCount = 0
        var fpsAccum = 0f
        var currentFps = 60
        while (true) {
            withFrameNanos { now ->
                if (lastNanos == 0L) lastNanos = now
                val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = now

                // Virtual joystick camera pan
                if (joystickVelocity.x != 0f || joystickVelocity.y != 0f) {
                    val panSpeed = (16f / simulation.zoom.coerceAtLeast(0.5f)) * cameraSpeedMultiplier
                    simulation.cameraX = (simulation.cameraX + joystickVelocity.x * panSpeed * dt)
                        .coerceIn(3f, simulation.world.width - 3f)
                    simulation.cameraY = (simulation.cameraY + joystickVelocity.y * panSpeed * dt)
                        .coerceIn(3f, simulation.world.height - 3f)
                }

                simulation.step(dt)
                frameTick++

                frameCount++
                fpsAccum += dt
                if (fpsAccum >= 0.5f) {
                    currentFps = (frameCount / fpsAccum).toInt().coerceIn(1, 120)
                    frameCount = 0
                    fpsAccum = 0f
                }

                hudAccum += dt
                if (hudAccum >= 0.12f) {
                    hudAccum = 0f
                    onHudRefresh(currentFps)
                }
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { viewSize = it }
            .pointerInput(cameraSpeedMultiplier) {
                detectTransformGestures { _, pan, zoomChange, _ ->
                    val tilePx = 42f * simulation.zoom
                    if (zoomChange != 1f) {
                        simulation.zoom = (simulation.zoom * zoomChange).coerceIn(0.42f, 2.25f)
                    }
                    // Inverted drag pan feels like sliding the map smoothly
                    simulation.cameraX = (simulation.cameraX - (pan.x / tilePx) * cameraSpeedMultiplier)
                        .coerceIn(3f, simulation.world.width - 3f)
                    simulation.cameraY = (simulation.cameraY - (pan.y / tilePx) * cameraSpeedMultiplier)
                        .coerceIn(3f, simulation.world.height - 3f)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val tilePx = 42f * simulation.zoom
                    val wx = simulation.cameraX + (offset.x - viewSize.width / 2f) / tilePx
                    val wy = simulation.cameraY + (offset.y - viewSize.height / 2f) / tilePx
                    ghostTile = wx.toInt() to wy.toInt()
                    simulation.handleWorldTap(wx, wy)
                    onHudRefresh(60)
                }
            }
    ) {
        // Read frameTick so Canvas redraws smoothly every frame without recomposing Compose HUD
        val animTime = frameTick * 0.016f
        val tilePx = 42f * simulation.zoom
        val halfW = size.width / 2f
        val halfH = size.height / 2f
        val camX = simulation.cameraX
        val camY = simulation.cameraY

        val world = simulation.world
        val minTileX = (camX - halfW / tilePx - 2f).toInt().coerceAtLeast(0)
        val maxTileX = (camX + halfW / tilePx + 2f).toInt().coerceAtMost(world.width - 1)
        val minTileY = (camY - halfH / tilePx - 2f).toInt().coerceAtLeast(0)
        val maxTileY = (camY + halfH / tilePx + 2f).toInt().coerceAtMost(world.height - 1)

        fun worldToScreenX(wx: Float): Float = halfW + (wx - camX) * tilePx
        fun worldToScreenY(wy: Float): Float = halfH + (wy - camY) * tilePx

        drawIntoCanvas { composeCanvas ->
            val c: AndroidCanvas = composeCanvas.nativeCanvas

            // Background parchment obsidian for out-of-bounds
            c.drawColor(AndroidColor.rgb(20, 17, 14))

            // 1. Draw visible terrain chunks/tiles with frustum culling
            val waterPhase = ((animTime * 2.2f).toInt()) % 3
            for (ty in minTileY..maxTileY) {
                val sy = worldToScreenY(ty.toFloat())
                for (tx in minTileX..maxTileX) {
                    val fogVal = world.fogAt(tx, ty)
                    val sx = worldToScreenX(tx.toFloat())
                    dstRect.set(sx, sy, sx + tilePx + 0.8f, sy + tilePx + 0.8f)

                    if (fogVal == 0) {
                        paintFill.color = AndroidColor.rgb(24, 21, 18)
                        c.drawRect(dstRect, paintFill)
                        continue
                    }

                    val t = world.tileAt(tx, ty)
                    val variant = if (t == TileType.WATER || t == TileType.DEEP_WATER) {
                        (world.variantAt(tx, ty) + waterPhase) % 3
                    } else world.variantAt(tx, ty)

                    val bmp = sprites.getTile(t, variant)
                    srcRect.set(0, 0, bmp.width, bmp.height)
                    c.drawBitmap(bmp, srcRect, dstRect, paintBitmap)

                    // Subtle chunk grid accent on royal roads or explored dim fog
                    if (fogVal == 1) {
                        paintFill.color = AndroidColor.argb(120, 18, 16, 22)
                        c.drawRect(dstRect, paintFill)
                    }
                }
            }

            // 2. Resource nodes (trees, stone boulders, iron veins, wheat patches)
            for (node in world.resourceNodes) {
                if (node.tileX < minTileX - 1 || node.tileX > maxTileX + 1 ||
                    node.tileY < minTileY - 1 || node.tileY > maxTileY + 1
                ) continue
                val fogVal = world.fogAt(node.tileX, node.tileY)
                if (fogVal == 0) continue

                val bmp = sprites.getResource(node.type, node.variant)
                val sx = worldToScreenX(node.tileX.toFloat())
                val sy = worldToScreenY(node.tileY.toFloat()) - tilePx * 0.28f
                dstRect.set(sx - tilePx * 0.08f, sy, sx + tilePx * 1.08f, sy + tilePx * 1.30f)
                paintBitmap.alpha = if (fogVal == 1) 140 else 255
                c.drawBitmap(bmp, null, dstRect, paintBitmap)
            }
            paintBitmap.alpha = 255

            // 2b. Natural scenery: distinct pixel silhouettes layered over terrain.
            for (feature in world.naturalFeatures) {
                if (feature.tileX !in minTileX - 2..maxTileX + 2 ||
                    feature.tileY !in minTileY - 2..maxTileY + 2) continue
                val fogVal = world.fogAt(feature.tileX, feature.tileY)
                if (fogVal == 0) continue
                val fx = worldToScreenX(feature.tileX.toFloat() + 0.5f)
                val fy = worldToScreenY(feature.tileY.toFloat() + 0.5f)
                val s = tilePx.coerceIn(12f, 90f)
                paintFill.alpha = if (fogVal == 1) 115 else 255
                when (feature.type) {
                    NaturalFeatureType.TREE_OAK, NaturalFeatureType.TREE_CEDAR, NaturalFeatureType.DATE_PALM -> {
                        val spriteNames = when (feature.type) {
                            NaturalFeatureType.TREE_OAK -> listOf("foliagePack_004.png", "foliagePack_005.png", "foliagePack_006.png", "foliagePack_007.png", "foliagePack_008.png", "foliagePack_009.png")
                            NaturalFeatureType.TREE_CEDAR -> listOf("foliagePack_010.png", "foliagePack_011.png", "foliagePack_012.png", "foliagePack_013.png")
                            else -> listOf("foliagePack_014.png", "foliagePack_015.png", "foliagePack_016.png", "foliagePack_017.png")
                        }
                        val spriteName = spriteNames[Math.floorMod(feature.variant, spriteNames.size)]
                        val rendered = thirdPartySprites.drawFoliage(
                            spriteName, c, fx, fy + s * 0.42f, s * 1.65f, paintBitmap,
                            if (fogVal == 1) 115 else 255
                        )
                        if (!rendered) {

                        val palm = feature.type == NaturalFeatureType.DATE_PALM
                        val trunk = if (palm) AndroidColor.rgb(125, 82, 43) else AndroidColor.rgb(91, 61, 35)
                        val leaves = when (feature.type) {
                            NaturalFeatureType.TREE_OAK -> AndroidColor.rgb(47, 105, 49)
                            NaturalFeatureType.TREE_CEDAR -> AndroidColor.rgb(31, 82, 48)
                            else -> AndroidColor.rgb(49, 126, 62)
                        }
                        paintFill.color = trunk
                        c.drawRect(fx - s * 0.07f, fy - s * 0.10f, fx + s * 0.07f, fy + s * 0.40f, paintFill)
                        paintFill.color = leaves
                        if (palm) {
                            c.drawCircle(fx, fy - s * 0.28f, s * 0.22f, paintFill)
                            for (k in 0..4) {
                                val a = k * (Math.PI / 2.5)
                                c.drawLine(fx, fy - s * 0.28f, fx + kotlin.math.cos(a).toFloat() * s * 0.38f,
                                    fy - s * 0.28f + kotlin.math.sin(a).toFloat() * s * 0.20f, paintStroke.apply { color = leaves; strokeWidth = s * 0.07f })
                            }
                        } else {
                            c.drawCircle(fx, fy - s * 0.20f, s * (if (feature.type == NaturalFeatureType.TREE_CEDAR) 0.34f else 0.31f), paintFill)
                            c.drawCircle(fx - s * 0.16f, fy - s * 0.08f, s * 0.22f, paintFill)
                            c.drawCircle(fx + s * 0.16f, fy - s * 0.08f, s * 0.22f, paintFill)
                        }
                        }
                    }
                    NaturalFeatureType.FRUIT_BUSH, NaturalFeatureType.BERRY_BUSH -> {
                        paintFill.color = AndroidColor.rgb(45, 104, 45)
                        c.drawCircle(fx, fy, s * 0.22f, paintFill)
                        paintFill.color = if (feature.type == NaturalFeatureType.FRUIT_BUSH) AndroidColor.rgb(222, 90, 43) else AndroidColor.rgb(103, 55, 142)
                        c.drawCircle(fx - s * 0.10f, fy - s * 0.05f, s * 0.055f, paintFill)
                        c.drawCircle(fx + s * 0.08f, fy - s * 0.10f, s * 0.055f, paintFill)
                    }
                    NaturalFeatureType.REED_BED, NaturalFeatureType.LAKE_REEDS -> {
                        paintStroke.color = AndroidColor.rgb(102, 139, 66)
                        paintStroke.strokeWidth = s * 0.045f
                        for (k in -2..2) c.drawLine(fx + k * s * 0.07f, fy + s * 0.18f,
                            fx + k * s * 0.09f, fy - s * 0.20f, paintStroke)
                    }
                    NaturalFeatureType.WILD_FLOWERS -> {
                        paintFill.color = AndroidColor.rgb(238, 202, 105)
                        for (k in -1..1) c.drawCircle(fx + k * s * 0.12f, fy - s * 0.08f, s * 0.045f, paintFill)
                    }
                    NaturalFeatureType.ROCK_CLUSTER -> {
                        paintFill.color = AndroidColor.rgb(112, 111, 105)
                        c.drawRect(fx - s * 0.22f, fy - s * 0.12f, fx + s * 0.18f, fy + s * 0.16f, paintFill)
                        c.drawRect(fx - s * 0.08f, fy - s * 0.25f, fx + s * 0.12f, fy + s * 0.04f, paintFill)
                    }
                }
                paintFill.alpha = 255
            }

            // Mineral seams are visible landmarks; extraction/building rules are added in the economy pass.
            for (deposit in world.mineralDeposits) {
                if (deposit.tileX !in minTileX..maxTileX || deposit.tileY !in minTileY..maxTileY) continue
                if (world.fogAt(deposit.tileX, deposit.tileY) == 0) continue
                val dx = worldToScreenX(deposit.tileX.toFloat() + 0.5f)
                val dy = worldToScreenY(deposit.tileY.toFloat() + 0.5f)
                val r = tilePx * 0.13f
                paintFill.color = when (deposit.type) {
                    DepositType.STONE_QUARRY -> AndroidColor.rgb(154, 151, 142)
                    DepositType.IRON_ORE -> AndroidColor.rgb(116, 87, 75)
                    DepositType.GOLD_ORE -> AndroidColor.rgb(238, 190, 48)
                    DepositType.NATURAL_BITUMEN -> AndroidColor.rgb(45, 39, 34)
                    DepositType.SALT -> AndroidColor.rgb(221, 225, 218)
                    DepositType.CLAY -> AndroidColor.rgb(164, 103, 70)
                }
                c.drawCircle(dx, dy, r, paintFill)
                c.drawRect(dx - r * 0.7f, dy - r * 0.2f, dx + r * 0.7f, dy + r * 0.45f, paintFill)
                paintStroke.color = AndroidColor.rgb(54, 45, 35)
                paintStroke.strokeWidth = 1.5f
                c.drawCircle(dx, dy, r, paintStroke)
            }
            paintFill.alpha = 255

            // 3. Ancient neutral villages
            for (v in world.villages) {
                if (v.tileX < minTileX - 3 || v.tileX > maxTileX + 3 ||
                    v.tileY < minTileY - 3 || v.tileY > maxTileY + 3
                ) continue
                val fogVal = world.fogAt(v.tileX, v.tileY)
                if (fogVal == 0) continue

                val sx = worldToScreenX(v.tileX.toFloat())
                val sy = worldToScreenY(v.tileY.toFloat())
                dstRect.set(sx, sy - tilePx * 0.3f, sx + tilePx * 2.2f, sy + tilePx * 2.0f)
                c.drawBitmap(sprites.getVillage(), null, dstRect, paintBitmap)

                // Ownership badge ring
                paintStroke.color = when (v.owner) {
                    Faction.PLAYER -> AndroidColor.rgb(230, 179, 62)
                    Faction.ENEMY -> AndroidColor.rgb(200, 60, 60)
                    Faction.NEUTRAL -> AndroidColor.rgb(180, 190, 200)
                }
                paintStroke.strokeWidth = 3f
                c.drawCircle(sx + tilePx * 1.1f, sy + tilePx * 1.0f, tilePx * 1.35f, paintStroke)

                // Village Persian name
                paintText.color = AndroidColor.rgb(246, 235, 210)
                paintText.textSize = (18f * simulation.zoom).coerceIn(13f, 26f)
                c.drawText(v.nameFa, sx + tilePx * 1.1f, sy - tilePx * 0.35f, paintText)

                // Capture progress bar
                if (v.captureProgress > 0f && v.owner != Faction.PLAYER) {
                    val bx = sx + tilePx * 0.2f
                    val by = sy + tilePx * 2.05f
                    paintFill.color = AndroidColor.rgb(30, 24, 20)
                    c.drawRect(bx, by, bx + tilePx * 1.8f, by + 8f, paintFill)
                    paintFill.color = AndroidColor.rgb(230, 179, 62)
                    c.drawRect(bx, by, bx + tilePx * 1.8f * v.captureProgress, by + 8f, paintFill)
                }
            }

            // 4. Wild animals: use the imported animal atlas where a matching species exists.
            for (a in world.animals) {
                val tx = a.x.toInt()
                val ty = a.y.toInt()
                if (tx < minTileX || tx > maxTileX || ty < minTileY || ty > maxTileY) continue
                if (world.fogAt(tx, ty) < 2) continue
                val sx = worldToScreenX(a.x)
                val sy = worldToScreenY(a.y)
                val halfS = tilePx * 0.42f
                val bob = abs(sin(a.animPhase)) * 3f
                val spriteName = when (a.kind) {
                    2 -> "moose.png"
                    3 -> "pig.png"
                    4 -> "goat.png"
                    5 -> "horse.png"
                    6 -> "cow.png"
                    7 -> "bear.png"
                    8 -> "dog.png"
                    9 -> "chicken.png"
                    10 -> "rabbit.png"
                    11 -> "buffalo.png"
                    12 -> "duck.png"
                    else -> null // Original gazelle and camel sprites remain the fallback.
                }
                c.save()
                if (a.facingLeft) c.scale(-1f, 1f, sx, sy)
                val rendered = spriteName?.let {
                    thirdPartySprites.drawAnimalFitted(
                        it, c, sx, sy + halfS * 0.48f - bob,
                        halfS * 2.15f, halfS * 1.95f, paintBitmap
                    )
                } ?: false
                if (!rendered) {
                    val bmp = sprites.getAnimal(a.kind)
                    dstRect.set(sx - halfS, sy - halfS - bob, sx + halfS, sy + halfS - bob)
                    c.drawBitmap(bmp, null, dstRect, paintBitmap)
                }
                c.restore()
                if (a.isTamed && a.ownerFaction == Faction.PLAYER) {
                    paintFill.color = AndroidColor.rgb(110, 220, 130)
                    c.drawCircle(sx, sy + halfS * 0.55f, (3.5f * simulation.zoom).coerceIn(2f, 6f), paintFill)
                } else if (a.kind == 13 || a.kind == 14) {
                    paintFill.color = AndroidColor.argb(190, 220, 65, 50)
                    c.drawCircle(sx, sy - halfS * 0.45f, (3.5f * simulation.zoom).coerceIn(2f, 6f), paintFill)
                }
            }

            // 5. Buildings (depth-sorted by Y)
            val visibleBuildings = world.buildings
                .filter { b ->
                    b.tileX + b.type.footprint >= minTileX - 1 && b.tileX <= maxTileX + 1 &&
                        b.tileY + b.type.footprint >= minTileY - 1 && b.tileY <= maxTileY + 1 &&
                        world.fogAt(b.centerX.toInt(), b.centerY.toInt()) > 0
                }
                .sortedBy { it.tileY + it.type.footprint }

            for (b in visibleBuildings) {
                val sx = worldToScreenX(b.tileX.toFloat())
                val sy = worldToScreenY(b.tileY.toFloat())
                val w = b.type.footprint * tilePx
                val h = b.type.footprint * tilePx

                // Selection glow
                if (b.id == simulation.selectedBuildingId) {
                    paintStroke.color = AndroidColor.rgb(246, 214, 123)
                    paintStroke.strokeWidth = 4f
                    c.drawRect(sx - 4f, sy - 4f, sx + w + 4f, sy + h + 4f, paintStroke)
                }

                // Prefer the imported RTS structure art; retain the era/faction sprite as fallback.
                val medievalSprite = when (b.type) {
                    BuildingType.HOUSE -> "medievalStructure_01.png"
                    BuildingType.WAREHOUSE -> "medievalStructure_02.png"
                    BuildingType.FARM -> "medievalStructure_03.png"
                    BuildingType.MILL -> "medievalStructure_04.png"
                    BuildingType.BAKERY -> "medievalStructure_05.png"
                    BuildingType.WOODCUTTER -> "medievalStructure_06.png"
                    BuildingType.STONE_MINE -> "medievalStructure_07.png"
                    BuildingType.IRON_MINE -> "medievalStructure_08.png"
                    BuildingType.BLACKSMITH -> "medievalStructure_09.png"
                    BuildingType.BARRACKS -> "medievalStructure_10.png"
                    BuildingType.STABLE -> "medievalStructure_11.png"
                    BuildingType.WATCHTOWER -> "medievalStructure_12.png"
                    BuildingType.WALL -> "medievalStructure_13.png"
                    BuildingType.GATE -> "medievalStructure_14.png"
                    BuildingType.PALACE -> "medievalStructure_15.png"
                }
                paintBitmap.alpha = if (b.isConstructed) 255 else 155
                val rendered = thirdPartySprites.drawMedievalFitted(
                    medievalSprite, c, sx + w / 2f, sy + h,
                    w * 1.18f, h * 1.22f, paintBitmap,
                    if (b.isConstructed) 255 else 155
                )
                if (!rendered) {
                    val bmp = sprites.getBuilding(b.type, b.era, b.faction)
                    dstRect.set(sx, sy - h * 0.14f, sx + w, sy + h)
                    c.drawBitmap(bmp, null, dstRect, paintBitmap)
                }
                paintBitmap.alpha = 255

                // Construction scaffolding bar
                if (!b.isConstructed) {
                    paintStroke.color = AndroidColor.rgb(176, 130, 72)
                    paintStroke.strokeWidth = 2.5f
                    c.drawRect(sx + 2f, sy + 2f, sx + w - 2f, sy + h - 2f, paintStroke)
                    paintFill.color = AndroidColor.rgb(30, 24, 20)
                    c.drawRect(sx + 4f, sy - 10f, sx + w - 4f, sy - 2f, paintFill)
                    paintFill.color = AndroidColor.rgb(230, 179, 62)
                    c.drawRect(sx + 4f, sy - 10f, sx + 4f + (w - 8f) * b.buildProgress, sy - 2f, paintFill)
                } else if (b.hp < b.maxHp * 0.99f || b.id == simulation.selectedBuildingId) {
                    val ratio = (b.hp / b.maxHp).coerceIn(0f, 1f)
                    paintFill.color = AndroidColor.rgb(25, 20, 16)
                    c.drawRect(sx + 4f, sy - 10f, sx + w - 4f, sy - 3f, paintFill)
                    paintFill.color = if (b.faction == Faction.PLAYER) {
                        if (ratio > 0.5f) AndroidColor.rgb(76, 198, 120) else AndroidColor.rgb(245, 166, 35)
                    } else AndroidColor.rgb(220, 75, 70)
                    c.drawRect(sx + 4f, sy - 10f, sx + 4f + (w - 8f) * ratio, sy - 3f, paintFill)
                }

                // Level stars badge
                if (b.isConstructed && b.level > 1) {
                    paintText.color = AndroidColor.rgb(246, 214, 123)
                    paintText.textSize = (15f * simulation.zoom).coerceIn(11f, 22f)
                    c.drawText("★".repeat(b.level), sx + w / 2f, sy - 14f, paintText)
                }
            }

            // 5b. Civic quarter: use the imported medieval structure atlas and readable service labels.
            for (structure in world.cityStructures) {
                if (structure.tileX !in minTileX - 2..maxTileX + 2 ||
                    structure.tileY !in minTileY - 2..maxTileY + 2 ||
                    world.fogAt(structure.tileX, structure.tileY) == 0) continue
                val sx = worldToScreenX(structure.tileX.toFloat())
                val sy = worldToScreenY(structure.tileY.toFloat())
                val w = tilePx * 1.65f
                val h = tilePx * 1.55f
                val sprite = when (structure.type) {
                    CityBuildingType.ROYAL_OFFICE -> "medievalStructure_06.png"
                    CityBuildingType.PRISON -> "medievalStructure_13.png"
                    CityBuildingType.AMUSEMENT_GARDEN -> "medievalStructure_03.png"
                    CityBuildingType.CIRCUS -> "medievalStructure_11.png"
                    CityBuildingType.HOSPITAL -> "medievalStructure_02.png"
                    CityBuildingType.PHARMACY -> "medievalStructure_04.png"
                    CityBuildingType.FIRE_STATION -> "medievalStructure_08.png"
                    CityBuildingType.WELL -> "medievalStructure_01.png"
                    CityBuildingType.WATER_CISTERN -> "medievalStructure_07.png"
                    CityBuildingType.MOSQUE -> "medievalStructure_15.png"
                }
                val rendered = sprite?.let {
                    thirdPartySprites.drawMedievalFitted(it, c, sx + w / 2f, sy + h,
                        w, h, paintBitmap, if (world.fogAt(structure.tileX, structure.tileY) == 1) 130 else 255)
                } ?: false
                if (!rendered) {
                    paintFill.color = AndroidColor.rgb(126, 91, 61)
                    c.drawRect(sx + tilePx * 0.18f, sy + tilePx * 0.45f,
                        sx + tilePx * 1.45f, sy + tilePx * 1.45f, paintFill)
                    paintFill.color = AndroidColor.rgb(93, 52, 38)
                    c.drawRect(sx + tilePx * 0.10f, sy + tilePx * 0.35f,
                        sx + tilePx * 1.55f, sy + tilePx * 0.60f, paintFill)
                }
                if (simulation.zoom >= 0.72f) {
                    paintText.color = AndroidColor.rgb(250, 235, 202)
                    paintText.textSize = (12f * simulation.zoom).coerceIn(9f, 16f)
                    c.drawText(structure.type.labelFa, sx + w / 2f, sy - 3f, paintText)
                }
            }

            // Civilians are non-combatants: children are smaller and never selected as military units.
            for (citizen in world.cityCitizens) {
                val tx = citizen.x.toInt()
                val ty = citizen.y.toInt()
                if (tx !in minTileX..maxTileX || ty !in minTileY..maxTileY || world.fogAt(tx, ty) < 2) continue
                val sx = worldToScreenX(citizen.x)
                val sy = worldToScreenY(citizen.y)
                val child = citizen.kind.name == "CHILD"
                val spriteScale = tilePx * if (child) 0.72f else 1.02f
                val spriteIndex = Math.floorMod(citizen.id, citizenSpriteNames.size)
                val spriteName = citizenSpriteNames[spriteIndex]
                paintFill.color = AndroidColor.argb(90, 20, 15, 12)
                c.drawOval(sx - spriteScale * 0.34f, sy - spriteScale * 0.02f,
                    sx + spriteScale * 0.34f, sy + spriteScale * 0.18f, paintFill)
                val renderedCitizen = thirdPartySprites.drawMedievalFitted(
                    spriteName, c, sx, sy + spriteScale * 0.10f,
                    spriteScale * 0.82f, spriteScale * 1.10f, paintBitmap
                )
                if (!renderedCitizen) {
                    val coat = when (citizen.profession.name) {
                        "OFFICIAL" -> AndroidColor.rgb(190, 145, 55)
                        "THIEF" -> AndroidColor.rgb(85, 66, 94)
                        "FIREFIGHTER" -> AndroidColor.rgb(165, 65, 48)
                        "PHYSICIAN", "PHARMACIST" -> AndroidColor.rgb(75, 135, 125)
                        else -> AndroidColor.rgb(128, 95, 65)
                    }
                    paintFill.color = coat
                    c.drawRect(sx - spriteScale * 0.22f, sy - spriteScale * 0.35f,
                        sx + spriteScale * 0.22f, sy + spriteScale * 0.18f, paintFill)
                    paintFill.color = AndroidColor.rgb(215, 174, 132)
                    c.drawCircle(sx, sy - spriteScale * 0.52f, spriteScale * 0.16f, paintFill)
                }
                if (citizen.isDetained) {
                    paintText.color = AndroidColor.rgb(245, 100, 80)
                    paintText.textSize = (10f * simulation.zoom).coerceIn(8f, 13f)
                    c.drawText("بازداشت", sx, sy - spriteScale, paintText)
                }
            }

            // 6. Units (depth-sorted by Y, visible in live fog only for enemies!)
            val visibleUnits = world.units
                .filter { u ->
                    val tx = u.x.toInt()
                    val ty = u.y.toInt()
                    tx in minTileX - 1..maxTileX + 1 && ty in minTileY - 1..maxTileY + 1 &&
                        (u.faction == Faction.PLAYER || world.fogAt(tx, ty) == 2)
                }
                .sortedBy { it.y }

            for (u in visibleUnits) {
                val sx = worldToScreenX(u.x)
                val sy = worldToScreenY(u.y)
                val uScale = when (u.type) {
                    UnitType.WAR_ELEPHANT -> 1.45f
                    UnitType.CHARIOT -> 1.25f
                    UnitType.CAVALRY -> 1.05f
                    else -> 0.85f
                }
                val halfS = tilePx * uScale * 0.55f
                val bob = abs(sin(u.animPhase)) * (if (u.type == UnitType.WAR_ELEPHANT) 2.5f else 4f)

                // Selection ring
                if (u.isSelected) {
                    paintStroke.color = AndroidColor.rgb(76, 224, 196)
                    paintStroke.strokeWidth = 3f
                    c.drawOval(sx - halfS * 0.85f, sy - halfS * 0.25f, sx + halfS * 0.85f, sy + halfS * 0.55f, paintStroke)
                }

                val visualStyle = if (u.appearanceId >= 0) u.appearanceId else (kotlin.math.abs(u.id) % 5)
                val bmp = sprites.getUnit(u.type, u.era, u.faction, visualStyle)
                c.save()
                if (u.facingLeft) c.scale(-1f, 1f, sx, sy)
                dstRect.set(sx - halfS, sy - halfS * 1.15f - bob, sx + halfS, sy + halfS * 0.45f - bob)
                c.drawBitmap(bmp, null, dstRect, paintBitmap)
                c.restore()

                // Gold pixel crown makes the enemy lord readable at normal RTS zoom.
                if (u.guardBuildingId == GameSimulation.ENEMY_LORD_MARKER || u.guardBuildingId == GameSimulation.PLAYER_LORD_MARKER) {
                    val crownY = sy - halfS * 1.48f - bob
                    val crownW = halfS * 0.95f
                    paintFill.color = AndroidColor.rgb(255, 202, 62)
                    c.drawRect(sx - crownW, crownY + 5f, sx + crownW, crownY + 10f, paintFill)
                    c.drawRect(sx - crownW, crownY + 2f, sx - crownW * 0.55f, crownY + 7f, paintFill)
                    c.drawRect(sx - crownW * 0.18f, crownY - 1f, sx + crownW * 0.18f, crownY + 7f, paintFill)
                    c.drawRect(sx + crownW * 0.55f, crownY + 2f, sx + crownW, crownY + 7f, paintFill)
                    paintStroke.color = AndroidColor.rgb(111, 65, 20)
                    paintStroke.strokeWidth = 1.5f
                    c.drawRect(sx - crownW, crownY + 5f, sx + crownW, crownY + 10f, paintStroke)
                    paintText.color = AndroidColor.rgb(255, 226, 145)
                    paintText.textSize = (14f * simulation.zoom).coerceIn(9f, 18f)
                    c.drawText(if (u.guardBuildingId == GameSimulation.PLAYER_LORD_MARKER) "شاه شما" else "شاه", sx, crownY - 5f, paintText)
                }

                // Carry resource sack badge above workers
                if (u.type == UnitType.WORKER && u.carryAmount > 0 && u.carryType != null) {
                    paintFill.color = when (u.carryType) {
                        com.example.game.model.ResourceType.WOOD -> AndroidColor.rgb(196, 135, 76)
                        com.example.game.model.ResourceType.STONE -> AndroidColor.rgb(195, 190, 180)
                        com.example.game.model.ResourceType.IRON -> AndroidColor.rgb(160, 185, 215)
                        com.example.game.model.ResourceType.FOOD -> AndroidColor.rgb(240, 200, 75)
                    }
                    c.drawCircle(sx, sy - halfS * 1.25f - bob, 5.5f * simulation.zoom.coerceIn(0.7f, 1.3f), paintFill)
                }

                // Health bar when selected or wounded
                if (u.isSelected || u.hp < u.maxHp * 0.99f) {
                    val bw = halfS * 1.4f
                    val ratio = (u.hp / u.maxHp).coerceIn(0f, 1f)
                    val bx = sx - bw / 2f
                    val by = sy - halfS * 1.35f - bob
                    paintFill.color = AndroidColor.rgb(20, 16, 14)
                    c.drawRect(bx, by, bx + bw, by + 5f, paintFill)
                    paintFill.color = if (u.faction == Faction.PLAYER) AndroidColor.rgb(76, 205, 120) else AndroidColor.rgb(230, 75, 70)
                    c.drawRect(bx, by, bx + bw * ratio, by + 5f, paintFill)
                }
            }

            // 7. Projectiles (arrows)
            paintStroke.color = AndroidColor.rgb(246, 226, 160)
            paintStroke.strokeWidth = 3f
            for (pr in simulation.projectiles) {
                val sx = worldToScreenX(pr.x)
                val sy = worldToScreenY(pr.y)
                val dx = pr.targetX - pr.startX
                val dy = pr.targetY - pr.startY
                val len = kotlin.math.hypot(dx, dy).coerceAtLeast(0.1f)
                val ax = (dx / len) * 14f
                val ay = (dy / len) * 14f
                c.drawLine(sx - ax * 0.5f, sy - ay * 0.5f, sx + ax * 0.5f, sy + ay * 0.5f, paintStroke)
            }

            // 8. Particles (fire, smoke, sparks, dust, rubble)
            if (qualityLevel >= 2) for ((particleIndex, pt) in simulation.particles.withIndex()) {
                if (qualityLevel == 2 && particleIndex % 2 != 0) continue
                if (qualityLevel == 3 && particleIndex % 6 == 0) continue
                val sx = worldToScreenX(pt.x)
                val sy = worldToScreenY(pt.y)
                val alpha = ((pt.life / pt.maxLife).coerceIn(0f, 1f) * 235).toInt()
                paintFill.color = pt.colorInt
                paintFill.alpha = alpha
                val sz = pt.size * simulation.zoom * if (pt.kind == ParticleKind.SMOKE) 1.5f else 1f
                c.drawRect(sx - sz, sy - sz, sx + sz, sy + sz, paintFill)
            }
            paintFill.alpha = 255

            // 9. Floating economy / status texts
            for (ft in simulation.floatingTexts) {
                val sx = worldToScreenX(ft.x)
                val sy = worldToScreenY(ft.y)
                val alpha = ((ft.life / ft.maxLife).coerceIn(0f, 1f) * 255).toInt()
                paintText.color = AndroidColor.argb(alpha, 20, 15, 10)
                paintText.textSize = (20f * simulation.zoom).coerceIn(14f, 26f)
                c.drawText(ft.text, sx + 1.5f, sy + 1.5f, paintText)
                paintText.color = ft.colorInt
                paintText.alpha = alpha
                c.drawText(ft.text, sx, sy, paintText)
            }
            paintText.alpha = 255

            // 10. Day/Night atmospheric overlay + glowing golden torchlight at dusk/night!
            val tod = simulation.timeOfDay
            val nightAmount = when {
                tod in 0.25f..0.70f -> 0f
                tod in 0.70f..0.85f -> (tod - 0.70f) / 0.15f
                tod in 0.10f..0.25f -> (0.25f - tod) / 0.15f
                else -> 1f
            }.coerceIn(0f, 1f)

            if (nightAmount > 0.01f) {
                val sunsetTint = if (tod in 0.68f..0.82f) 1f - abs(tod - 0.75f) / 0.07f else 0f
                if (sunsetTint > 0f) {
                    paintFill.color = AndroidColor.argb((sunsetTint * 65).toInt(), 210, 105, 40)
                    c.drawRect(0f, 0f, size.width, size.height, paintFill)
                }
                paintFill.color = AndroidColor.argb((nightAmount * 115).toInt(), 14, 24, 54)
                c.drawRect(0f, 0f, size.width, size.height, paintFill)

                // Warm torch halos around player palaces & watchtowers
                if (qualityLevel >= 3) for (b in visibleBuildings) {
                    if (b.type == BuildingType.PALACE || b.type == BuildingType.WATCHTOWER || b.type == BuildingType.BLACKSMITH || b.type == BuildingType.BAKERY) {
                        val bx = worldToScreenX(b.centerX)
                        val by = worldToScreenY(b.centerY)
                        paintFill.color = AndroidColor.argb((nightAmount * 48).toInt(), 255, 190, 80)
                        c.drawCircle(bx, by, tilePx * (if (b.type == BuildingType.PALACE) 3.2f else 2.0f), paintFill)
                    }
                }
            }

            // 11. Placement preview banner hint
            val placing = simulation.placementBuilding
            if (placing != null) {
                val gx = (camX - placing.footprint / 2f).toInt()
                val gy = (camY - placing.footprint / 2f).toInt()
                val target = ghostTile ?: (gx to gy)
                val valid = simulation.canPlaceBuilding(placing, target.first, target.second)
                val sx = worldToScreenX(target.first.toFloat())
                val sy = worldToScreenY(target.second.toFloat())
                val w = placing.footprint * tilePx
                paintFill.color = if (valid) AndroidColor.argb(95, 76, 200, 100) else AndroidColor.argb(95, 230, 70, 65)
                c.drawRect(sx, sy, sx + w, sy + w, paintFill)
                paintStroke.color = if (valid) AndroidColor.rgb(120, 240, 140) else AndroidColor.rgb(255, 100, 90)
                paintStroke.strokeWidth = 3f
                c.drawRect(sx, sy, sx + w, sy + w, paintStroke)
            }
        }
    }
}
