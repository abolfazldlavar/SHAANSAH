package com.example.game.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import com.example.R
import com.example.game.model.BuildingType
import com.example.game.model.Faction
import com.example.game.model.HistoricalEra
import com.example.game.model.ResourceType
import com.example.game.model.TileType
import com.example.game.model.UnitType

/**
 * Procedural 16-bit pixel art SpriteSheetBank.
 * Generates and caches crisp low-res offscreen Bitmaps rendered with nearest-neighbor scaling
 * for retro Stronghold-Crusader-meets-ancient-Persia visuals and high FPS on mid-range phones.
 */
class SpriteSheetBank(private val context: Context) {
    private val tileSprites = HashMap<Int, Bitmap>()
    private val buildingSprites = HashMap<Int, Bitmap>()
    private val unitSprites = HashMap<Int, Bitmap>()
    private val unitArtFrames = HashMap<UnitType, List<Bitmap>>()
    private val resourceSprites = HashMap<Int, Bitmap>()
    private val animalSprites = HashMap<Int, Bitmap>()
    private val villageSprite: Bitmap

    init {
        // Generate tiles (16x16 crisp pixel tiles)
        TileType.entries.forEach { t ->
            for (v in 0..2) {
                tileSprites[t.ordinal * 4 + v] = createTileBitmap(t, v)
            }
        }
        // Generate resource nodes
        ResourceType.entries.forEach { r ->
            for (v in 0..6) {
                resourceSprites[r.ordinal * 8 + v] = createResourceBitmap(r, v)
            }
        }
        // High-quality CC0 environment sprites, kept at native pixel density.
        val importedTrees = intArrayOf(
            R.drawable.asset_tree_oak, R.drawable.asset_tree_palm, R.drawable.asset_tree_pine,
            R.drawable.asset_tree_autumn, R.drawable.asset_tree_willow, R.drawable.asset_tree_cherry,
            R.drawable.asset_tree_dead
        )
        importedTrees.forEachIndexed { index, resId ->
            resourceSprites[ResourceType.WOOD.ordinal * 8 + index] =
                BitmapFactory.decodeResource(context.resources, resId)
        }

        // Generate wild animals
        // Six cached wildlife silhouettes.
        for (kind in 0..5) animalSprites[kind] = createAnimalBitmap(kind)
        // Village sprite
        villageSprite = createVillageBitmap()

        // Generate all 15 buildings for both eras and factions
        BuildingType.entries.forEach { b ->
            HistoricalEra.entries.forEach { era ->
                buildingSprites[buildingKey(b, era, Faction.PLAYER)] = createBuildingBitmap(b, era, Faction.PLAYER)
                buildingSprites[buildingKey(b, era, Faction.ENEMY)] = createBuildingBitmap(b, era, Faction.ENEMY)
            }
        }
        // Generate all 8 unit types for player & enemy, both eras
        UnitType.entries.forEach { u ->
            HistoricalEra.entries.forEach { era ->
                unitSprites[unitKey(u, era, Faction.PLAYER)] = createUnitBitmap(u, era, Faction.PLAYER)
                unitSprites[unitKey(u, era, Faction.ENEMY)] = createUnitBitmap(u, era, Faction.ENEMY)
            }
        }

        // Re-skin palaces and shipyards with larger, detailed CC0 architecture.
        HistoricalEra.entries.forEach { era ->
            val castleId = when (era) {
                HistoricalEra.ACHAEMENID, HistoricalEra.ELAMITE -> R.drawable.asset_castle_desert
                HistoricalEra.SASSANID -> R.drawable.asset_castle_royal
                HistoricalEra.PARTHIAN, HistoricalEra.MEDIAN -> R.drawable.asset_castle_dark
            }
            buildingSprites[buildingKey(BuildingType.PALACE, era, Faction.PLAYER)] =
                BitmapFactory.decodeResource(context.resources, castleId)
            buildingSprites[buildingKey(BuildingType.PALACE, era, Faction.ENEMY)] =
                BitmapFactory.decodeResource(context.resources, R.drawable.asset_castle_dark)
            val harbor = BitmapFactory.decodeResource(context.resources, R.drawable.asset_inn_harbor)
            buildingSprites[buildingKey(BuildingType.SHIPYARD, era, Faction.PLAYER)] = harbor
            buildingSprites[buildingKey(BuildingType.SHIPYARD, era, Faction.ENEMY)] = harbor
        }

        // Character sheets use 32px cells; cache a short directional idle/walk strip for live units.
        unitArtFrames[UnitType.WORKER] = loadCharacterFrames(R.drawable.asset_npc_farmer)
        unitArtFrames[UnitType.SWORDSMAN] = loadCharacterFrames(R.drawable.asset_npc_gladiator)
        unitArtFrames[UnitType.SPEARMAN] = loadCharacterFrames(R.drawable.asset_npc_knight_guard)
        unitArtFrames[UnitType.ARMORED] = loadCharacterFrames(R.drawable.asset_npc_knight_guard)
        unitArtFrames[UnitType.ARCHER] = loadCharacterFrames(R.drawable.asset_npc_ranger)
    }

    private fun buildingKey(b: BuildingType, era: HistoricalEra, f: Faction) =
        b.ordinal * 100 + era.ordinal * 10 + f.ordinal

    private fun unitKey(u: UnitType, era: HistoricalEra, f: Faction) =
        u.ordinal * 100 + era.ordinal * 10 + f.ordinal

    fun getTile(type: TileType, variant: Int): Bitmap =
        tileSprites[type.ordinal * 4 + (variant % 3)] ?: tileSprites.values.first()

    fun getResource(type: ResourceType, variant: Int): Bitmap {
        val count = if (type == ResourceType.WOOD) 7 else 4
        return resourceSprites[type.ordinal * 8 + (variant % count)] ?: resourceSprites.values.first()
    }

    fun getBuilding(type: BuildingType, era: HistoricalEra, faction: Faction): Bitmap =
        buildingSprites[buildingKey(type, era, if (faction == Faction.ENEMY) Faction.ENEMY else Faction.PLAYER)]!!

    fun getUnit(type: UnitType, era: HistoricalEra, faction: Faction, frame: Int = 0): Bitmap {
        val frames = unitArtFrames[type]
        if (!frames.isNullOrEmpty()) return frames[frame.mod(frames.size)]
        return unitSprites[unitKey(type, era, if (faction == Faction.ENEMY) Faction.ENEMY else Faction.PLAYER)]!!
    }

    fun getUnitFrameCount(type: UnitType): Int = unitArtFrames[type]?.size?.coerceAtLeast(1) ?: 1

    private fun loadCharacterFrames(resourceId: Int): List<Bitmap> {
        val sheet = BitmapFactory.decodeResource(context.resources, resourceId) ?: return emptyList()
        val frameSize = 32
        if (sheet.width < frameSize || sheet.height < frameSize) return emptyList()
        val count = (sheet.width / frameSize).coerceIn(1, 6)
        val frames = (0 until count).map { index ->
            Bitmap.createBitmap(sheet, index * frameSize, 0, frameSize, frameSize)
        }
        sheet.recycle()
        return frames
    }

    fun getAnimal(kind: Int): Bitmap = animalSprites[kind] ?: animalSprites[0]!!

    fun getVillage(): Bitmap = villageSprite

    private fun newPixelBitmap(w: Int, h: Int): Pair<Bitmap, Canvas> {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        return bmp to c
    }

    private fun px(c: Canvas, p: Paint, x: Int, y: Int, w: Int, h: Int, hex: Int) {
        p.color = hex
        c.drawRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), p)
    }

    private fun dot(c: Canvas, p: Paint, x: Int, y: Int, hex: Int) = px(c, p, x, y, 1, 1, hex)

    private fun createTileBitmap(type: TileType, variant: Int): Bitmap {
        val (bmp, c) = newPixelBitmap(16, 16)
        val p = Paint().apply { isAntiAlias = false }
        when (type) {
            TileType.GRASS -> {
                px(c, p, 0, 0, 16, 16, 0xFF6B8E4E.toInt())
                dot(c, p, 2 + variant * 2, 3, 0xFF7FA35B.toInt())
                dot(c, p, 10, 5 + variant, 0xFF5A7A3F.toInt())
                dot(c, p, 5, 11, 0xFF7FA35B.toInt())
                dot(c, p, 12, 12 - variant, 0xFF55733B.toInt())
                if (variant == 2) dot(c, p, 7, 8, 0xFFE6C85A.toInt()) // tiny wildflower
            }
            TileType.PLAINS -> {
                px(c, p, 0, 0, 16, 16, 0xFFB8A36A.toInt())
                px(c, p, 2 + variant, 4, 2, 1, 0xFFC5B178.toInt())
                px(c, p, 9, 10 + (variant % 2), 2, 1, 0xFFA28E56.toInt())
                dot(c, p, 4, 13, 0xFF8C7B47.toInt())
                dot(c, p, 13, 2, 0xFFCCB982.toInt())
            }
            TileType.DESERT -> {
                px(c, p, 0, 0, 16, 16, 0xFFDAB676.toInt())
                px(c, p, 0, 4 + variant * 2, 16, 1, 0xFFE6C88C.toInt())
                px(c, p, 3, 9 + (variant % 3), 5, 1, 0xFFC59F60.toInt())
                dot(c, p, 12, 13, 0xFFC29B5C.toInt())
            }
            TileType.SAND_DUNE -> {
                px(c, p, 0, 0, 16, 16, 0xFFD1A45E.toInt())
                px(c, p, 1, 3, 14, 2, 0xFFE5BF7E.toInt())
                px(c, p, 3, 5, 10, 1, 0xFFF0CF92.toInt())
                px(c, p, 0, 11 + variant, 16, 2, 0xFFBC8E4C.toInt())
            }
            TileType.OASIS_GRASS -> {
                px(c, p, 0, 0, 16, 16, 0xFF4F9B58.toInt())
                dot(c, p, 3, 4, 0xFF6BB56D.toInt())
                dot(c, p, 11, 9, 0xFF3E8347.toInt())
                dot(c, p, 6 + variant, 12, 0xFF7CD17E.toInt())
            }
            TileType.FOREST_GROUND -> {
                px(c, p, 0, 0, 16, 16, 0xFF4C6E3B.toInt())
                dot(c, p, 4, 6, 0xFF3C592E.toInt())
                dot(c, p, 10, 3 + variant, 0xFF5E824A.toInt())
                dot(c, p, 13, 12, 0xFF3C592E.toInt())
            }
            TileType.ROAD -> {
                px(c, p, 0, 0, 16, 16, 0xFF9C8971.toInt())
                // Cobblestone royal road pattern
                px(c, p, 1, 1, 6, 6, 0xFFB39E84.toInt())
                px(c, p, 8, 1, 7, 6, 0xFFA8947A.toInt())
                px(c, p, 1, 8, 4, 7, 0xFFA8947A.toInt())
                px(c, p, 6, 8, 8, 7, 0xFFB8A389.toInt())
                dot(c, p, 2 + variant * 3, 2, 0xFFCBB69C.toInt())
            }
            TileType.WATER -> {
                px(c, p, 0, 0, 16, 16, 0xFF287FA8.toInt())
                px(c, p, 2 + variant * 2, 4, 5, 1, 0xFF55B6D9.toInt())
                px(c, p, 7 - variant, 11, 6, 1, 0xFF3FA0C7.toInt())
            }
            TileType.DEEP_WATER -> {
                px(c, p, 0, 0, 16, 16, 0xFF19567A.toInt())
                px(c, p, 3 + variant, 6, 4, 1, 0xFF2A79A3.toInt())
                px(c, p, 9, 12, 4, 1, 0xFF23698F.toInt())
            }
            TileType.MOUNTAIN -> {
                px(c, p, 0, 0, 16, 16, 0xFF6B5D52.toInt())
                px(c, p, 4, 1, 8, 14, 0xFF8C7B6E.toInt())
                px(c, p, 6, 0, 4, 5, 0xFFD9CFC5.toInt()) // snow/sun crest
                px(c, p, 2, 7, 12, 8, 0xFF78685C.toInt())
                px(c, p, 1, 11, 14, 5, 0xFF5A4C42.toInt())
                px(c, p, 5, 4, 2, 8, 0xFFA69586.toInt())
            }
            TileType.RUINS -> {
                px(c, p, 0, 0, 16, 16, 0xFFA89674.toInt())
                px(c, p, 2, 3, 5, 4, 0xFFC7B89B.toInt())
                px(c, p, 9, 8, 5, 5, 0xFFB8A688.toInt())
                px(c, p, 3, 10, 4, 3, 0xFF807058.toInt())
            }
        }
        return bmp
    }

    private fun createResourceBitmap(type: ResourceType, variant: Int): Bitmap {
        val (bmp, c) = newPixelBitmap(18, 22)
        val p = Paint().apply { isAntiAlias = false }
        when (type) {
            ResourceType.WOOD -> {
                // Shadow
                px(c, p, 4, 18, 10, 3, 0x55000000)
                when (variant) {
                    0 -> {
                        px(c,p,8,15,2,5,0xFF5C3A21.toInt()); px(c,p,5,11,8,5,0xFF23522C.toInt())
                        px(c,p,6,6,6,6,0xFF2D6B37.toInt()); px(c,p,7,2,4,5,0xFF3E8744.toInt())
                        dot(c,p,8,1,0xFF55A858.toInt()); dot(c,p,6,8,0xFF4B9C4D.toInt())
                    }
                    1 -> {
                        px(c,p,8,9,2,11,0xFF7A5230.toInt()); px(c,p,2,6,14,3,0xFF357A38.toInt())
                        px(c,p,4,4,10,3,0xFF4B9C44.toInt()); px(c,p,1,8,5,2,0xFF2B632E.toInt())
                        px(c,p,12,8,5,2,0xFF2B632E.toInt()); dot(c,p,7,9,0xFFC77D2C.toInt())
                        dot(c,p,10,9,0xFFC77D2C.toInt())
                    }
                    2 -> {
                        px(c,p,8,13,3,7,0xFF674326.toInt()); px(c,p,3,6,12,9,0xFF315F32.toInt())
                        px(c,p,5,3,9,8,0xFF477E3D.toInt()); px(c,p,7,1,6,5,0xFF5D9348.toInt())
                        dot(c,p,5,7,0xFF79A85B.toInt()); dot(c,p,12,5,0xFF86B75F.toInt())
                    }
                    else -> {
                        px(c,p,8,13,3,7,0xFF704426.toInt()); px(c,p,3,7,12,8,0xFF9A5A2D.toInt())
                        px(c,p,5,3,9,8,0xFFC17A32.toInt()); px(c,p,7,1,6,5,0xFFE0A344.toInt())
                        dot(c,p,5,7,0xFFF0C15A.toInt()); dot(c,p,12,5,0xFF8F4728.toInt())
                    }
                }
            }
            ResourceType.STONE -> {
                px(c, p, 2, 15, 14, 4, 0x55000000)
                px(c, p, 2, 9, 14, 8, 0xFF7A756E.toInt())
                px(c, p, 4, 6, 10, 6, 0xFF9C968D.toInt())
                px(c, p, 6, 4, 6, 4, 0xFFBDB7AD.toInt())
                px(c, p, 3, 13, 12, 4, 0xFF615C56.toInt())
                dot(c, p, 7, 5, 0xFFDCD6CC.toInt())
            }
            ResourceType.IRON -> {
                px(c, p, 2, 15, 14, 4, 0x55000000)
                px(c, p, 2, 9, 14, 8, 0xFF4A4E59.toInt())
                px(c, p, 4, 6, 10, 6, 0xFF636A78.toInt())
                // Gleaming iron veins
                px(c, p, 5, 7, 3, 2, 0xFFB4C5DB.toInt())
                px(c, p, 10, 10, 3, 2, 0xFF9FB4CC.toInt())
                dot(c, p, 6, 7, 0xFFE6F0FA.toInt())
                px(c, p, 3, 14, 12, 3, 0xFF343842.toInt())
            }
            ResourceType.FOOD -> {
                // Wild wheat patch
                px(c, p, 2, 12, 14, 6, 0xFF8C7A2D.toInt())
                for (i in 0..4) {
                    val bx = 3 + i * 3
                    px(c, p, bx, 6 + (i % 2) * 2, 2, 8, 0xFFE6C247.toInt())
                    dot(c, p, bx, 5 + (i % 2) * 2, 0xFFFFE57F.toInt())
                }
            }
        }
        return bmp
    }

    private fun createAnimalBitmap(kind: Int): Bitmap {
        val (bmp, c) = newPixelBitmap(22, 18)
        val p = Paint().apply { isAntiAlias = false }
        px(c,p,4,15,14,2,0x44000000)
        when (kind) {
            0 -> { // Persian gazelle
                px(c,p,5,7,9,5,0xFFC79B63.toInt()); px(c,p,12,5,4,5,0xFFD9AE73.toInt())
                px(c,p,15,4,4,3,0xFFE6C99B.toInt()); px(c,p,7,11,1,5,0xFF6E4E2E.toInt())
                px(c,p,12,11,1,5,0xFF6E4E2E.toInt()); px(c,p,17,2,1,3,0xFF47321C.toInt())
                px(c,p,19,1,1,3,0xFF47321C.toInt()); dot(c,p,18,4,0xFF20170F.toInt())
            }
            1 -> { // Bactrian camel
                px(c,p,4,8,12,6,0xFFD1A05E.toInt()); px(c,p,6,5,4,4,0xFFBA8A4A.toInt())
                px(c,p,12,5,4,4,0xFFBA8A4A.toInt()); px(c,p,15,4,2,7,0xFFD1A05E.toInt())
                px(c,p,17,2,4,3,0xFFE0B475.toInt()); px(c,p,6,13,2,4,0xFF7D5930.toInt())
                px(c,p,14,13,2,4,0xFF7D5930.toInt()); dot(c,p,20,3,0xFF21170E.toInt())
            }
            2 -> { // Horse
                px(c,p,3,8,13,6,0xFF8A5732.toInt()); px(c,p,13,5,4,6,0xFF9B6840.toInt())
                px(c,p,16,3,4,4,0xFFB98554.toInt()); px(c,p,17,2,1,2,0xFF3B2517.toInt())
                px(c,p,5,13,2,4,0xFF4A2D1A.toInt()); px(c,p,13,13,2,4,0xFF4A2D1A.toInt())
                px(c,p,14,5,3,1,0xFF38251A.toInt()); px(c,p,2,8,2,2,0xFF38251A.toInt()); dot(c,p,19,4,0xFF1D1712.toInt())
            }
            3 -> { // Wolf
                px(c,p,4,8,13,6,0xFF737C82.toInt()); px(c,p,15,6,5,5,0xFF8D969A.toInt())
                px(c,p,16,4,2,3,0xFF535D63.toInt()); px(c,p,19,4,2,3,0xFF535D63.toInt())
                px(c,p,6,13,2,4,0xFF42494D.toInt()); px(c,p,14,13,2,4,0xFF42494D.toInt())
                px(c,p,19,9,3,2,0xFFB7BFC0.toInt()); dot(c,p,19,7,0xFF161A1C.toInt())
            }
            4 -> { // Wild boar
                px(c,p,4,8,14,7,0xFF594334.toInt()); px(c,p,15,6,5,6,0xFF6E5140.toInt())
                px(c,p,18,8,4,3,0xFFB68A68.toInt()); px(c,p,6,14,2,3,0xFF33251E.toInt())
                px(c,p,14,14,2,3,0xFF33251E.toInt()); px(c,p,8,6,8,2,0xFF33251E.toInt())
                dot(c,p,19,7,0xFF15110E.toInt()); dot(c,p,20,10,0xFFF0E1C6.toInt())
            }
            else -> { // Sheep
                px(c,p,4,7,13,8,0xFFE5DDC8.toInt()); px(c,p,6,5,4,3,0xFFF4EBDD.toInt())
                px(c,p,11,5,4,3,0xFFF4EBDD.toInt()); px(c,p,16,8,4,5,0xFF6B5140.toInt())
                px(c,p,6,14,2,3,0xFF55463A.toInt()); px(c,p,14,14,2,3,0xFF55463A.toInt()); dot(c,p,19,9,0xFF17120F.toInt())
            }
        }
        return bmp
    }
    private fun createVillageBitmap(): Bitmap {
        val (bmp, c) = newPixelBitmap(32, 32)
        val p = Paint().apply { isAntiAlias = false }
        px(c, p, 2, 24, 28, 6, 0x55000000)
        // Two adobe huts + central turquoise dome shrine
        px(c, p, 3, 14, 10, 12, 0xFFD6B588.toInt())
        px(c, p, 2, 12, 12, 3, 0xFFA87B4F.toInt())
        px(c, p, 7, 20, 3, 6, 0xFF4A2E1B.toInt())

        px(c, p, 19, 15, 10, 11, 0xFFCFB084.toInt())
        px(c, p, 18, 13, 12, 3, 0xFF9C7046.toInt())
        px(c, p, 23, 20, 3, 6, 0xFF4A2E1B.toInt())

        // Central turquoise shrine dome
        px(c, p, 11, 11, 10, 15, 0xFFE3C89E.toInt())
        px(c, p, 12, 7, 8, 5, 0xFF1D9A9E.toInt())
        px(c, p, 14, 5, 4, 2, 0xFF4CC6C8.toInt())
        dot(c, p, 15, 3, 0xFFE6B33E.toInt())
        dot(c, p, 16, 3, 0xFFE6B33E.toInt())
        px(c, p, 14, 18, 4, 8, 0xFF3A2416.toInt())
        return bmp
    }

    private fun createBuildingBitmap(
        type: BuildingType,
        era: HistoricalEra,
        faction: Faction
    ): Bitmap {
        val size = when (type.footprint) {
            3 -> 48
            2 -> 32
            else -> 20
        }
        val (bmp, c) = newPixelBitmap(size, size)
        val p = Paint().apply { isAntiAlias = false }

        val bannerColor = if (faction == Faction.PLAYER) {
            when (era) {
                HistoricalEra.ACHAEMENID -> 0xFFB83232.toInt()
                HistoricalEra.SASSANID -> 0xFF1D9A9E.toInt()
                HistoricalEra.PARTHIAN -> 0xFF9E2A2B.toInt()
                HistoricalEra.MEDIAN -> 0xFF1F7A53.toInt()
                HistoricalEra.ELAMITE -> 0xFF265399.toInt()
            }
        } else {
            0xFF3B2447.toInt() // Dark rival faction purple-crimson
        }
        val accentGold = if (faction == Faction.PLAYER) 0xFFE6B33E.toInt() else 0xFFD9534F.toInt()
        val stoneBase = when (era) {
            HistoricalEra.ACHAEMENID -> 0xFFD9BF93.toInt()
            HistoricalEra.SASSANID -> 0xFFC2B7A3.toInt()
            HistoricalEra.PARTHIAN -> 0xFFC9A18A.toInt()
            HistoricalEra.MEDIAN -> 0xFFB8C6A0.toInt()
            HistoricalEra.ELAMITE -> 0xFFD5B47A.toInt()
        }
        val stoneDark = when (era) {
            HistoricalEra.ACHAEMENID -> 0xFFA68B5F.toInt()
            HistoricalEra.SASSANID -> 0xFF8C8270.toInt()
            HistoricalEra.PARTHIAN -> 0xFF80584B.toInt()
            HistoricalEra.MEDIAN -> 0xFF64785C.toInt()
            HistoricalEra.ELAMITE -> 0xFF89652F.toInt()
        }
        val stoneLight = when (era) {
            HistoricalEra.ACHAEMENID -> 0xFFEDD9B4.toInt()
            HistoricalEra.SASSANID -> 0xFFDED5C3.toInt()
            HistoricalEra.PARTHIAN -> 0xFFE8C5AD.toInt()
            HistoricalEra.MEDIAN -> 0xFFDDE7CB.toInt()
            HistoricalEra.ELAMITE -> 0xFFF1D9A4.toInt()
        }
        val woodDark = 0xFF633E22.toInt()
        val woodMid = 0xFF8C5B32.toInt()
        val domeColor = when (era) {
            HistoricalEra.ACHAEMENID -> 0xFFB83232.toInt()
            HistoricalEra.SASSANID -> 0xFF1D9A9E.toInt()
            HistoricalEra.PARTHIAN -> 0xFF9E2A2B.toInt()
            HistoricalEra.MEDIAN -> 0xFF1F7A53.toInt()
            HistoricalEra.ELAMITE -> 0xFF265399.toInt()
        }
        val outline = 0xFF2B2018.toInt()

        // Ground shadow
        px(c, p, 2, size - 6, size - 4, 5, 0x55000000)

        when (type) {
            BuildingType.HOUSE -> {
                px(c, p, 2, 7, 16, 11, stoneBase)
                px(c, p, 2, 16, 16, 2, stoneDark)
                px(c, p, 1, 5, 18, 3, woodDark)
                px(c, p, 2, 4, 16, 2, woodMid)
                px(c, p, 8, 12, 4, 6, woodDark) // door
                px(c, p, 4, 9, 3, 3, 0xFF362A22.toInt()) // window
                px(c, p, 13, 9, 3, 3, 0xFF362A22.toInt())
                // Small banner/carpet trim
                px(c, p, 7, 6, 6, 2, bannerColor)
            }
            BuildingType.WAREHOUSE -> {
                px(c, p, 2, 10, 28, 18, stoneBase)
                px(c, p, 2, 25, 28, 3, stoneDark)
                px(c, p, 1, 7, 30, 4, woodDark)
                px(c, p, 3, 5, 26, 3, woodMid)
                // Big arched storage doorway
                px(c, p, 11, 16, 10, 12, woodDark)
                px(c, p, 12, 14, 8, 3, woodDark)
                // Crates & grain sacks outside
                px(c, p, 4, 21, 5, 5, 0xFFC78F4A.toInt())
                px(c, p, 23, 21, 5, 5, 0xFFE6C247.toInt())
                px(c, p, 13, 8, 6, 3, bannerColor)
            }
            BuildingType.FARM -> {
                // Irrigated golden wheat rows
                px(c, p, 2, 2, 28, 28, 0xFF7D5A34.toInt())
                for (row in 0..4) {
                    val ry = 4 + row * 5
                    px(c, p, 4, ry, 24, 3, 0xFFE6C247.toInt())
                    px(c, p, 5, ry, 22, 1, 0xFFFFE57F.toInt())
                }
                // Irrigation channel
                px(c, p, 14, 2, 3, 28, 0xFF3A9EC7.toInt())
                // Tiny farmer hut corner
                px(c, p, 2, 2, 9, 8, stoneBase)
                px(c, p, 1, 1, 11, 2, woodDark)
            }
            BuildingType.MILL -> {
                px(c, p, 9, 10, 14, 18, stoneBase)
                px(c, p, 8, 8, 16, 3, domeColor)
                px(c, p, 10, 5, 12, 3, domeColor)
                px(c, p, 13, 21, 6, 7, woodDark)
                // Windmill sails (iconic Persian بادگیر / windmill)
                px(c, p, 15, 2, 2, 24, 0xFFE8DCC5.toInt())
                px(c, p, 4, 12, 24, 2, 0xFFE8DCC5.toInt())
                px(c, p, 14, 11, 4, 4, accentGold)
                px(c, p, 5, 6, 5, 4, 0xFFF2E8D5.toInt())
                px(c, p, 22, 16, 5, 4, 0xFFF2E8D5.toInt())
            }
            BuildingType.BAKERY -> {
                px(c, p, 2, 7, 16, 11, stoneBase)
                px(c, p, 3, 5, 14, 3, domeColor)
                // Glowing brick bread oven
                px(c, p, 6, 11, 8, 7, 0xFF8C3B24.toInt())
                px(c, p, 8, 13, 4, 4, 0xFFFF9800.toInt())
                px(c, p, 9, 14, 2, 2, 0xFFFFEB3B.toInt())
                // Chimney
                px(c, p, 13, 2, 3, 5, stoneDark)
            }
            BuildingType.WOODCUTTER -> {
                px(c, p, 2, 7, 14, 11, woodMid)
                px(c, p, 1, 5, 16, 3, woodDark)
                px(c, p, 6, 12, 4, 6, 0xFF3A2416.toInt())
                // Stacked timber logs
                px(c, p, 13, 13, 6, 2, 0xFF8C5B32.toInt())
                px(c, p, 14, 11, 5, 2, 0xFFA36E3E.toInt())
                px(c, p, 13, 15, 6, 2, 0xFF633E22.toInt())
            }
            BuildingType.STONE_MINE -> {
                px(c, p, 3, 8, 26, 20, stoneDark)
                px(c, p, 6, 4, 20, 12, stoneBase)
                // Dark mine tunnel entrance
                px(c, p, 11, 16, 10, 12, 0xFF211C18.toInt())
                px(c, p, 10, 14, 12, 3, woodDark)
                // Carved stone blocks
                px(c, p, 3, 22, 6, 5, stoneLight)
                px(c, p, 23, 22, 6, 5, stoneLight)
            }
            BuildingType.IRON_MINE -> {
                px(c, p, 3, 8, 26, 20, 0xFF4A4E59.toInt())
                px(c, p, 6, 4, 20, 10, 0xFF666C7A.toInt())
                // Gleaming iron ore veins
                px(c, p, 8, 7, 4, 2, 0xFFB4C5DB.toInt())
                px(c, p, 20, 9, 4, 2, 0xFFB4C5DB.toInt())
                // Mine tunnel with timber frame
                px(c, p, 11, 16, 10, 12, 0xFF1A1C24.toInt())
                px(c, p, 10, 14, 12, 3, woodDark)
                px(c, p, 10, 16, 2, 12, woodMid)
                px(c, p, 20, 16, 2, 12, woodMid)
                // Iron ingots cart
                px(c, p, 3, 23, 6, 4, 0xFF9FB4CC.toInt())
            }
            BuildingType.BLACKSMITH -> {
                px(c, p, 2, 11, 28, 17, stoneDark)
                px(c, p, 3, 9, 26, 4, woodDark)
                // Blazing forge hearth
                px(c, p, 6, 16, 9, 10, 0xFF332622.toInt())
                px(c, p, 8, 19, 5, 6, 0xFFFF6D00.toInt())
                px(c, p, 9, 21, 3, 3, 0xFFFFEB3B.toInt())
                // Anvil + chimney
                px(c, p, 20, 21, 7, 4, 0xFF2B303A.toInt())
                px(c, p, 21, 19, 5, 2, 0xFF6B7485.toInt())
                px(c, p, 22, 2, 5, 9, stoneDark)
                px(c, p, 21, 2, 7, 2, outline)
            }
            BuildingType.BARRACKS -> {
                // Stronghold military barracks with crenellations & banners
                px(c, p, 2, 9, 28, 19, stoneBase)
                px(c, p, 2, 25, 28, 3, stoneDark)
                // Battlements
                for (i in 0..4) {
                    px(c, p, 2 + i * 6, 5, 4, 4, stoneLight)
                }
                // Arched gate
                px(c, p, 12, 17, 8, 11, woodDark)
                px(c, p, 13, 15, 6, 2, outline)
                // Banners
                px(c, p, 4, 10, 5, 9, bannerColor)
                px(c, p, 23, 10, 5, 9, bannerColor)
                dot(c, p, 6, 13, accentGold)
                dot(c, p, 25, 13, accentGold)
                // Crossed swords emblem above gate
                px(c, p, 13, 9, 6, 2, accentGold)
                px(c, p, 15, 7, 2, 6, 0xFFD9E2EC.toInt())
            }
            BuildingType.STABLE -> {
                px(c, p, 2, 11, 28, 17, woodMid)
                px(c, p, 1, 7, 30, 5, woodDark)
                px(c, p, 3, 5, 26, 3, bannerColor)
                // Open stalls
                px(c, p, 5, 16, 8, 12, 0xFF2B1C12.toInt())
                px(c, p, 19, 16, 8, 12, 0xFF2B1C12.toInt())
                // Hay bales
                px(c, p, 14, 21, 4, 6, 0xFFE6C247.toInt())
                px(c, p, 14, 12, 4, 3, accentGold) // royal horse emblem
            }
            BuildingType.WATCHTOWER -> {
                px(c, p, 5, 6, 10, 13, stoneBase)
                px(c, p, 4, 16, 12, 3, stoneDark)
                // Top parapet
                px(c, p, 3, 3, 14, 4, stoneLight)
                px(c, p, 3, 1, 3, 2, stoneLight)
                px(c, p, 8, 1, 4, 2, stoneLight)
                px(c, p, 14, 1, 3, 2, stoneLight)
                // Arrow slit & brazier fire glow
                px(c, p, 9, 9, 2, 4, outline)
                px(c, p, 5, 6, 10, 2, bannerColor)
                if (era != HistoricalEra.ACHAEMENID) {
                    px(c, p, 6, 13, 8, 2, domeColor) // era-specific colored tile trim
                }
            }
            BuildingType.WALL -> {
                px(c, p, 0, 5, 20, 13, stoneBase)
                px(c, p, 0, 15, 20, 3, stoneDark)
                px(c, p, 0, 2, 5, 4, stoneLight)
                px(c, p, 8, 2, 4, 4, stoneLight)
                px(c, p, 15, 2, 5, 4, stoneLight)
                px(c, p, 2, 10, 6, 1, stoneDark)
                px(c, p, 11, 13, 7, 1, stoneDark)
            }
            BuildingType.GATE -> {
                px(c, p, 0, 4, 20, 14, stoneBase)
                px(c, p, 0, 1, 5, 4, stoneLight)
                px(c, p, 15, 1, 5, 4, stoneLight)
                // Heavy iron/wooden gate arch
                px(c, p, 5, 8, 10, 10, woodDark)
                px(c, p, 6, 7, 8, 2, accentGold)
                px(c, p, 8, 8, 1, 10, outline)
                px(c, p, 11, 8, 1, 10, outline)
                px(c, p, 6, 12, 8, 1, 0xFF8C99AD.toInt())
            }
            BuildingType.SHIPYARD -> {
                // Coastal shipwright yard with timber slipway, gantry and moored hull.
                px(c,p,2,18,28,12,0xFF6D5134.toInt()); px(c,p,4,15,24,4,woodDark)
                px(c,p,7,9,17,7,stoneBase); px(c,p,9,6,13,4,woodMid)
                px(c,p,12,2,2,14,woodDark); px(c,p,18,3,2,12,woodDark)
                px(c,p,13,3,8,2,bannerColor); px(c,p,10,21,17,5,0xFF8A5732.toInt())
                px(c,p,12,20,13,2,accentGold); px(c,p,16,16,2,7,0xFF4A2E1B.toInt())
            }
            BuildingType.PALACE -> {
                // Monumental 48x48 Imperial Palace!
                if (era == HistoricalEra.ACHAEMENID) {
                    // Persepolis (تخت جمشید) — grand terrace, tall carved columns, golden lamassu & blazing braziers
                    px(c, p, 2, 26, 44, 18, stoneDark)
                    px(c, p, 4, 24, 40, 4, stoneLight)
                    // Staircase
                    px(c, p, 16, 32, 16, 12, stoneBase)
                    px(c, p, 18, 35, 12, 2, stoneDark)
                    px(c, p, 18, 39, 12, 2, stoneDark)
                    // Grand Apadana pillared hall
                    px(c, p, 6, 10, 36, 16, 0xFF2E2219.toInt())
                    for (col in 0..5) {
                        val cx = 8 + col * 6
                        px(c, p, cx, 10, 3, 15, stoneLight)
                        px(c, p, cx - 1, 9, 5, 2, accentGold)
                    }
                    // Massive roof frieze with royal crimson & gold
                    px(c, p, 4, 4, 40, 6, stoneBase)
                    px(c, p, 4, 4, 40, 2, accentGold)
                    px(c, p, 6, 6, 36, 2, bannerColor)
                    // Golden winged sun emblem (Faravahar-inspired crown)
                    px(c, p, 19, 1, 10, 3, accentGold)
                    px(c, p, 22, 0, 4, 4, 0xFFFFE57F.toInt())
                    // Corner blazing fire braziers
                    px(c, p, 5, 22, 4, 4, accentGold)
                    px(c, p, 6, 19, 2, 3, 0xFFFF6D00.toInt())
                    px(c, p, 39, 22, 4, 4, accentGold)
                    px(c, p, 40, 19, 2, 3, 0xFFFF6D00.toInt())
                    // Tall royal banners
                    px(c, p, 2, 14, 4, 10, bannerColor)
                    px(c, p, 42, 14, 4, 10, bannerColor)
                } else {
                    // Sassanid Imperial Citadel (کاخ ساسانی / تیسفون) — towering arched iwan & turquoise dome
                    px(c, p, 2, 16, 44, 28, stoneBase)
                    px(c, p, 2, 40, 44, 4, stoneDark)
                    // Side round towers
                    px(c, p, 2, 10, 9, 32, stoneLight)
                    px(c, p, 37, 10, 9, 32, stoneLight)
                    px(c, p, 2, 8, 9, 3, 0xFF1D9A9E.toInt())
                    px(c, p, 37, 8, 9, 3, 0xFF1D9A9E.toInt())
                    // Grand turquoise dome
                    px(c, p, 14, 6, 20, 12, domeColor)
                    px(c, p, 16, 3, 16, 5, 0xFF28B5B8.toInt())
                    px(c, p, 20, 1, 8, 3, 0xFF4CC6C8.toInt())
                    px(c, p, 23, 0, 2, 3, accentGold)
                    // Central Taq Kasra arched Iwan
                    px(c, p, 14, 16, 20, 28, stoneLight)
                    px(c, p, 15, 16, 18, 2, 0xFF1D9A9E.toInt())
                    px(c, p, 17, 21, 14, 23, 0xFF1E1714.toInt())
                    px(c, p, 19, 19, 10, 3, 0xFF1E1714.toInt())
                    // Gold trim & royal banners
                    px(c, p, 11, 20, 3, 12, bannerColor)
                    px(c, p, 34, 20, 3, 12, bannerColor)
                    px(c, p, 11, 22, 3, 2, accentGold)
                    px(c, p, 34, 22, 3, 2, accentGold)
                }
            }
        }
        return bmp
    }

    private fun createUnitBitmap(
        type: UnitType,
        era: HistoricalEra,
        faction: Faction
    ): Bitmap {
        val isLarge = type == UnitType.WAR_ELEPHANT || type == UnitType.CHARIOT || type == UnitType.CAVALRY
        val size = when (type) {
            UnitType.WAR_ELEPHANT -> 28
            UnitType.CHARIOT -> 24
            UnitType.CAVALRY -> 28
            UnitType.TRANSPORT_SHIP -> 28
            else -> 16
        }
        val (bmp, c) = newPixelBitmap(size, size)
        val p = Paint().apply { isAntiAlias = false }

        val mainColor = if (faction == Faction.PLAYER) {
            when (era) {
                HistoricalEra.ACHAEMENID -> 0xFFC63939.toInt()
                HistoricalEra.SASSANID -> 0xFF1B8A91.toInt()
                HistoricalEra.PARTHIAN -> 0xFF9E2A2B.toInt()
                HistoricalEra.MEDIAN -> 0xFF1F7A53.toInt()
                HistoricalEra.ELAMITE -> 0xFF265399.toInt()
            }
        } else {
            0xFF5A2A66.toInt()
        }
        val trimGold = if (faction == Faction.PLAYER) 0xFFE6B33E.toInt() else 0xFFFF7043.toInt()
        val skin = 0xFFD9A679.toInt()
        val steel = 0xFFD2DCE8.toInt()
        val brown = 0xFF6E4728.toInt()
        val shadow = 0x55000000

        // Contact shadow
        px(c, p, size / 4, size - 3, size / 2, 2, shadow)

        when (type) {
            UnitType.WORKER -> {
                px(c, p, 6, 3, 4, 3, skin) // head
                px(c, p, 5, 2, 6, 2, 0xFFE8DCC5.toInt()) // headscarf
                px(c, p, 5, 6, 6, 6, 0xFF8C7355.toInt()) // tunic
                px(c, p, 6, 12, 2, 3, brown)
                px(c, p, 9, 12, 2, 3, brown)
                // Tool / pickaxe
                px(c, p, 11, 5, 1, 7, brown)
                px(c, p, 10, 4, 3, 2, steel)
            }
            UnitType.SWORDSMAN -> {
                px(c, p, 6, 3, 4, 3, skin)
                px(c, p, 5, 2, 6, 2, trimGold) // helmet
                px(c, p, 5, 6, 6, 6, mainColor)
                px(c, p, 6, 12, 2, 3, brown)
                px(c, p, 9, 12, 2, 3, brown)
                // Round shield
                px(c, p, 2, 7, 4, 5, trimGold)
                px(c, p, 3, 8, 2, 3, mainColor)
                // Scimitar
                px(c, p, 11, 4, 2, 6, steel)
                px(c, p, 12, 3, 2, 2, steel)
            }
            UnitType.SPEARMAN -> {
                px(c, p, 6, 3, 4, 3, skin)
                px(c, p, 5, 2, 6, 2, mainColor)
                px(c, p, 5, 6, 6, 6, mainColor)
                px(c, p, 6, 12, 2, 3, brown)
                px(c, p, 9, 12, 2, 3, brown)
                // Shield
                px(c, p, 3, 7, 3, 5, brown)
                // Long Persian spear
                px(c, p, 12, 1, 1, 14, brown)
                px(c, p, 11, 0, 3, 3, steel)
            }
            UnitType.ARCHER -> {
                px(c, p, 6, 3, 4, 3, skin)
                px(c, p, 5, 1, 6, 2, if (era == HistoricalEra.ACHAEMENID) 0xFF2B6CB0.toInt() else mainColor)
                px(c, p, 5, 6, 6, 6, mainColor)
                px(c, p, 6, 12, 2, 3, brown)
                px(c, p, 9, 12, 2, 3, brown)
                // Recurve bow
                px(c, p, 11, 4, 2, 1, brown)
                px(c, p, 12, 5, 1, 5, brown)
                px(c, p, 11, 10, 2, 1, brown)
                px(c, p, 11, 5, 1, 5, 0xFFE8DCC5.toInt())
            }
            UnitType.ARMORED -> {
                // Immortal (جاویدان) or Sassanid Heavy Soldier
                px(c, p, 6, 3, 4, 3, skin)
                px(c, p, 4, 1, 8, 3, trimGold) // ornate golden tiara / helmet
                px(c, p, 4, 6, 8, 7, 0xFF9FB0C4.toInt()) // scale armor
                px(c, p, 5, 6, 6, 2, mainColor) // sash
                px(c, p, 5, 9, 6, 2, trimGold)
                px(c, p, 6, 13, 2, 2, brown)
                px(c, p, 9, 13, 2, 2, brown)
                // Ornate Persian shield
                px(c, p, 1, 6, 4, 7, trimGold)
                px(c, p, 2, 7, 2, 5, mainColor)
                // Heavy spear
                px(c, p, 13, 1, 1, 14, trimGold)
                px(c, p, 12, 0, 3, 3, steel)
            }
            UnitType.CAVALRY -> {
                // Complete horse silhouette: chest, neck, muzzle, ears, mane, saddle and four legs.
                px(c,p,4,15,17,7,brown); px(c,p,17,10,4,9,0xFF8C5B32.toInt())
                px(c,p,19,7,5,5,0xFFB98554.toInt()); px(c,p,22,6,2,2,0xFF4B2D1A.toInt())
                px(c,p,23,10,3,2,0xFF6A3F25.toInt())
                px(c,p,5,20,2,6,0xFF472B17.toInt()); px(c,p,10,20,2,6,0xFF472B17.toInt())
                px(c,p,17,20,2,6,0xFF472B17.toInt()); px(c,p,21,19,2,7,0xFF472B17.toInt())
                px(c,p,17,9,3,5,0xFF38251A.toInt()); px(c,p,7,14,8,3,trimGold)
                px(c,p,8,13,7,4,mainColor)
                // Rider torso, neck and unmistakable face/head under a helmet.
                px(c,p,10,7,6,7,mainColor); px(c,p,12,5,3,3,skin)
                px(c,p,10,3,7,3,trimGold); px(c,p,11,2,5,2,steel)
                px(c,p,12,4,3,1,0xFF33251D.toInt())
                // Upright lance.
                px(c,p,8,0,1,12,steel); px(c,p,7,0,3,2,trimGold)
            }
            UnitType.CHARIOT -> {
                // Two pulling horses
                px(c, p, 14, 13, 7, 5, brown)
                px(c, p, 19, 10, 3, 5, 0xFF8C5B32.toInt())
                px(c, p, 15, 18, 2, 4, 0xFF472B17.toInt())
                px(c, p, 19, 18, 2, 4, 0xFF472B17.toInt())
                // Chariot golden body & spoked wheel
                px(c, p, 3, 11, 11, 6, trimGold)
                px(c, p, 4, 12, 9, 4, mainColor)
                px(c, p, 4, 16, 7, 6, 0xFF4A2E1B.toInt())
                px(c, p, 6, 18, 3, 2, trimGold)
                // Armored driver
                px(c, p, 6, 5, 4, 3, skin)
                px(c, p, 5, 3, 6, 2, trimGold)
                px(c, p, 5, 8, 6, 4, mainColor)
                // Spear/banner
                px(c, p, 3, 2, 1, 10, trimGold)
                px(c, p, 1, 2, 3, 4, mainColor)
            }
            UnitType.TRANSPORT_SHIP -> {
                // Broad wooden hull, raised prow, mast, cream sail and Persian pennant.
                px(c,p,3,16,22,6,0xFF56351F.toInt()); px(c,p,5,21,18,2,0xFF2E2119.toInt())
                px(c,p,5,13,18,4,0xFF9A6336.toInt()); px(c,p,8,14,12,2,0xFFC28B4F.toInt())
                px(c,p,14,2,2,13,0xFF4A3020.toInt()); px(c,p,16,4,8,9,0xFFE8D9B7.toInt())
                px(c,p,17,5,6,7,0xFFD8C39A.toInt()); px(c,p,14,1,2,3,trimGold)
                px(c,p,16,3,7,2,mainColor); px(c,p,23,4,3,3,trimGold)
                px(c,p,2,15,3,3,0xFF6B4428.toInt())
            }
            UnitType.WAR_ELEPHANT -> {
                // Majestic War Elephant with ornate golden howdah!
                px(c, p, 4, 11, 17, 10, 0xFF6B7078.toInt()) // body
                px(c, p, 18, 9, 6, 9, 0xFF7B808A.toInt()) // head
                px(c, p, 22, 13, 3, 8, 0xFF6B7078.toInt()) // trunk
                px(c, p, 20, 17, 5, 2, 0xFFF4EBD8.toInt()) // ivory tusk!
                // Thick legs
                px(c, p, 5, 21, 4, 5, 0xFF52565E.toInt())
                px(c, p, 14, 21, 4, 5, 0xFF52565E.toInt())
                // Royal blanket
                px(c, p, 7, 11, 10, 6, mainColor)
                px(c, p, 7, 16, 10, 2, trimGold)
                // Golden Howdah turret on back
                px(c, p, 6, 4, 12, 7, trimGold)
                px(c, p, 8, 6, 8, 4, mainColor)
                // Rider inside howdah
                px(c, p, 10, 2, 4, 3, skin)
                px(c, p, 9, 0, 6, 2, trimGold)
                // Banner flag
                px(c, p, 4, 1, 1, 9, trimGold)
                px(c, p, 1, 1, 3, 4, mainColor)
            }
        }
        // Fine silhouette accents for human NPCs: face, eyes, belt, sleeve and boot highlights.
        if (type == UnitType.WORKER || type == UnitType.SWORDSMAN || type == UnitType.SPEARMAN ||
            type == UnitType.ARCHER || type == UnitType.ARMORED) {
            px(c,p,6,5,4,1,0xFF3B2A20.toInt())
            dot(c,p,7,4,0xFF211914.toInt()); dot(c,p,9,4,0xFF211914.toInt())
            px(c,p,6,11,5,1,trimGold)
            px(c,p,5,13,2,2,0xFF35251B.toInt()); px(c,p,9,13,2,2,0xFF35251B.toInt())
            px(c,p,5,7,1,3,0xFFE2C9A6.toInt()); px(c,p,10,7,1,3,0xFFE2C9A6.toInt())
        }
        return bmp
    }
}
