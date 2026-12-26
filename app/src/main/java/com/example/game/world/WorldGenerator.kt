package com.example.game.world

import com.example.game.model.Building
import com.example.game.model.CityBuildingType
import com.example.game.model.CityCitizen
import com.example.game.model.CityStructure
import com.example.game.model.CitizenKind
import com.example.game.model.CivilianProfession
import com.example.game.model.CityIncident
import com.example.game.model.CityWaterState
import com.example.game.model.BuildingType
import com.example.game.model.Faction
import com.example.game.model.HistoricalEra
import com.example.game.model.NeutralVillage
import com.example.game.model.NaturalFeature
import com.example.game.model.NaturalFeatureType
import com.example.game.model.MineralDeposit
import com.example.game.model.DepositType
import com.example.game.model.OrderType
import com.example.game.model.ResourceNode
import com.example.game.model.ResourceType
import com.example.game.model.TileType
import com.example.game.model.Unit
import com.example.game.model.UnitType
import com.example.game.model.WildAnimal
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class GeneratedWorld(
    val width: Int,
    val height: Int,
    val chunkSize: Int,
    val seed: Long,
    val tiles: Array<TileType>,
    val variants: ByteArray,
    val fog: ByteArray, // 0 = unexplored, 1 = explored, 2 = visible
    val resourceNodes: MutableList<ResourceNode>,
    val buildings: MutableList<Building>,
    val units: MutableList<Unit>,
    val villages: MutableList<NeutralVillage>,
    val animals: MutableList<WildAnimal>,
    val naturalFeatures: MutableList<NaturalFeature>,
    val mineralDeposits: MutableList<MineralDeposit>,
    val cityStructures: MutableList<CityStructure>,
    val cityCitizens: MutableList<CityCitizen>,
    val cityIncidents: MutableList<CityIncident>,
    var cityWater: CityWaterState
) {
    fun tileAt(x: Int, y: Int): TileType {
        if (x < 0 || y < 0 || x >= width || y >= height) return TileType.MOUNTAIN
        return tiles[y * width + x]
    }

    fun variantAt(x: Int, y: Int): Int {
        if (x < 0 || y < 0 || x >= width || y >= height) return 0
        return variants[y * width + x].toInt() and 0xFF
    }

    fun fogAt(x: Int, y: Int): Int {
        if (x < 0 || y < 0 || x >= width || y >= height) return 0
        return fog[y * width + x].toInt()
    }
}

object WorldGenerator {
    const val WORLD_SIZE = 96
    const val CHUNK_SIZE = 16 // 6x6 = 36 chunks

    fun generate(era: HistoricalEra, seed: Long = System.currentTimeMillis()): GeneratedWorld {
        val rng = Random(seed)
        val tiles = Array(WORLD_SIZE * WORLD_SIZE) { TileType.PLAINS }
        val variants = ByteArray(WORLD_SIZE * WORLD_SIZE) { rng.nextInt(3).toByte() }
        val fog = ByteArray(WORLD_SIZE * WORLD_SIZE) { 0 }

        // 1. Base biomes across ancient Persia map
        // SW corner = fertile player plains, NE corner = enemy fortress highlands,
        // Center = winding Persian river + oasis, NW = Zagros mountains, SE = golden desert
        for (y in 0 until WORLD_SIZE) {
            for (x in 0 until WORLD_SIZE) {
                val nx = x.toFloat() / WORLD_SIZE
                val ny = y.toFloat() / WORLD_SIZE
                val n1 = sin(x * 0.09 + seed * 0.001) * cos(y * 0.08 + seed * 0.002)
                val n2 = sin((x + y) * 0.06) * 0.5 + cos((x - y) * 0.11) * 0.5

                val idx = y * WORLD_SIZE + x
                tiles[idx] = when {
                    // Map border mountains
                    x <= 1 || y <= 1 || x >= WORLD_SIZE - 2 || y >= WORLD_SIZE - 2 -> TileType.MOUNTAIN
                    // NW Zagros Mountain range
                    nx < 0.34f && ny < 0.36f && n1 + n2 > 0.25 -> TileType.MOUNTAIN
                    // Central eastern small rocky hills
                    hypot(x - 68f, y - 54f) < 6f + n1 * 2 -> TileType.MOUNTAIN
                    // SE desert & sand dunes
                    nx > 0.52f && ny > 0.56f -> if (n2 > 0.2) TileType.SAND_DUNE else TileType.DESERT
                    // Fertile green player valley (SW)
                    hypot(x - 20f, y - 74f) < 22f -> TileType.GRASS
                    // Enemy highland plains (NE)
                    hypot(x - 76f, y - 20f) < 18f -> TileType.PLAINS
                    // Lush forests
                    n1 > 0.25 && n2 > -0.15 -> TileType.FOREST_GROUND
                    n1 > -0.15 -> TileType.GRASS
                    else -> TileType.PLAINS
                }
            }
        }

        // 2. Carve winding Persian river from north-west to south-east with shallow ford crossings
        for (y in 2 until WORLD_SIZE - 2) {
            val cx = (WORLD_SIZE * 0.5 + sin(y * 0.085) * 11.0 + cos(y * 0.04) * 4.0).toInt()
            val isFord = (y in 24..28) || (y in 47..52) || (y in 70..75)
            val halfW = if (isFord) 0 else 2
            for (dx in -halfW..halfW) {
                val tx = (cx + dx).coerceIn(2, WORLD_SIZE - 3)
                if (!isFord) {
                    tiles[y * WORLD_SIZE + tx] = if (abs(dx) == 0) TileType.DEEP_WATER else TileType.WATER
                }
                // Lush banks
                for (bx in listOf(-halfW - 1, -halfW - 2, halfW + 1, halfW + 2)) {
                    val rx = tx + bx
                    if (rx in 2 until WORLD_SIZE - 2) {
                        val rIdx = y * WORLD_SIZE + rx
                        if (tiles[rIdx] != TileType.WATER && tiles[rIdx] != TileType.DEEP_WATER) {
                            tiles[rIdx] = TileType.GRASS
                        }
                    }
                }
            }
        }

        // 3. Desert Oasis lake in SE
        val ox = 69
        val oy = 74
        for (y in oy - 6..oy + 6) {
            for (x in ox - 7..ox + 7) {
                val d = hypot((x - ox).toFloat(), (y - oy).toFloat())
                if (d < 3.0f) {
                    tiles[y * WORLD_SIZE + x] = TileType.WATER
                } else if (d < 6.2f) {
                    tiles[y * WORLD_SIZE + x] = TileType.OASIS_GRASS
                }
            }
        }

        // 4. Carve Royal Road (جاده شاهی) linking player estate, center ford, and enemy fort
        val roadPoints = listOf(22 to 73, 35 to 60, 48 to 50, 62 to 36, 75 to 22)
        for (i in 0 until roadPoints.size - 1) {
            var x = roadPoints[i].first
            var y = roadPoints[i].second
            val tx = roadPoints[i + 1].first
            val ty = roadPoints[i + 1].second
            while (x != tx || y != ty) {
                if (x in 2 until WORLD_SIZE - 2 && y in 2 until WORLD_SIZE - 2) {
                    val idx = y * WORLD_SIZE + x
                    if (tiles[idx] != TileType.WATER && tiles[idx] != TileType.DEEP_WATER) {
                        tiles[idx] = TileType.ROAD
                    }
                }
                if (abs(tx - x) > abs(ty - y)) x += if (tx > x) 1 else -1
                else y += if (ty > y) 1 else -1
            }
        }

        // Clear flat buildable area around player start (18, 72) and enemy fort (74, 18)
        clearFlatArea(tiles, 20, 74, 11, TileType.GRASS)
        clearFlatArea(tiles, 76, 20, 11, TileType.PLAINS)

        val nodes = mutableListOf<ResourceNode>()
        var nodeId = 1

        // 5. Place guaranteed starter resources close to player base so economy kicks off fast
        val starterWood = listOf(11 to 68, 12 to 69, 13 to 68, 11 to 71, 12 to 72, 10 to 74, 12 to 78, 13 to 79)
        starterWood.forEach { (x, y) ->
            nodes.add(ResourceNode(nodeId++, ResourceType.WOOD, x, y, 220, 220, rng.nextInt(2)))
        }
        val starterStone = listOf(27 to 81, 28 to 81, 29 to 80, 28 to 82)
        starterStone.forEach { (x, y) ->
            nodes.add(ResourceNode(nodeId++, ResourceType.STONE, x, y, 360, 360, 0))
        }
        val starterIron = listOf(13 to 83, 14 to 83, 15 to 84)
        starterIron.forEach { (x, y) ->
            nodes.add(ResourceNode(nodeId++, ResourceType.IRON, x, y, 300, 300, 0))
        }
        val starterFood = listOf(26 to 69, 27 to 69, 26 to 70)
        starterFood.forEach { (x, y) ->
            nodes.add(ResourceNode(nodeId++, ResourceType.FOOD, x, y, 240, 240, 0))
        }

        // Scatter open world forests, stone & iron mines, palm oases
        val occupied = nodes.map { it.tileX to it.tileY }.toMutableSet()
        for (y in 4 until WORLD_SIZE - 4) {
            for (x in 4 until WORLD_SIZE - 4) {
                if (hypot(x - 20f, y - 74f) < 11f || hypot(x - 76f, y - 20f) < 11f) continue
                val t = tiles[y * WORLD_SIZE + x]
                if ((x to y) in occupied) continue
                when (t) {
                    TileType.FOREST_GROUND -> if (rng.nextFloat() < 0.34f) {
                        nodes.add(ResourceNode(nodeId++, ResourceType.WOOD, x, y, 200, 200, 0))
                        occupied.add(x to y)
                    }
                    TileType.OASIS_GRASS -> if (rng.nextFloat() < 0.25f) {
                        nodes.add(ResourceNode(nodeId++, ResourceType.WOOD, x, y, 180, 180, 1))
                        occupied.add(x to y)
                    }
                    TileType.PLAINS -> {
                        val r = rng.nextFloat()
                        if (r < 0.012f) {
                            nodes.add(ResourceNode(nodeId++, ResourceType.STONE, x, y, 340, 340, 0))
                            occupied.add(x to y)
                        } else if (r < 0.020f) {
                            nodes.add(ResourceNode(nodeId++, ResourceType.IRON, x, y, 280, 280, 0))
                            occupied.add(x to y)
                        }
                    }
                    else -> {}
                }
            }
        }

        // 5b. Living natural scenery and finite mineral deposits.
        // Generated from the map seed, so old saves can rebuild the same static world.
        val naturalFeatures = mutableListOf<NaturalFeature>()
        var featureId = 1
        for (y in 4 until WORLD_SIZE - 4) {
            for (x in 4 until WORLD_SIZE - 4) {
                val tile = tiles[y * WORLD_SIZE + x]
                val roll = rng.nextFloat()
                val feature = when {
                    tile == TileType.FOREST_GROUND && roll < 0.19f ->
                        if (rng.nextBoolean()) NaturalFeatureType.TREE_OAK else NaturalFeatureType.TREE_CEDAR
                    tile == TileType.OASIS_GRASS && roll < 0.24f -> NaturalFeatureType.DATE_PALM
                    tile == TileType.GRASS && roll < 0.035f -> NaturalFeatureType.FRUIT_BUSH
                    tile == TileType.PLAINS && roll < 0.018f -> NaturalFeatureType.BERRY_BUSH
                    tile == TileType.WATER && roll < 0.10f -> NaturalFeatureType.LAKE_REEDS
                    tile == TileType.DESERT && roll < 0.012f -> NaturalFeatureType.WILD_FLOWERS
                    tile == TileType.MOUNTAIN && roll < 0.10f -> NaturalFeatureType.ROCK_CLUSTER
                    else -> null
                }
                if (feature != null && (x to y) !in occupied) {
                    naturalFeatures.add(NaturalFeature(featureId++, feature, x, y, rng.nextInt(3),
                        harvestAmount = if (feature == NaturalFeatureType.FRUIT_BUSH || feature == NaturalFeatureType.BERRY_BUSH) 18 else 0,
                        regrowthDays = if (feature == NaturalFeatureType.FRUIT_BUSH || feature == NaturalFeatureType.BERRY_BUSH) 2 else 0))
                }
            }
        }

        val mineralDeposits = mutableListOf<MineralDeposit>()
        var depositId = 1
        // Guaranteed strategic deposits make gold and bitumen discoverable in every generated map.
        mineralDeposits.add(MineralDeposit(depositId++, DepositType.GOLD_ORE, 84, 84, 1500, 1500, 3))
        mineralDeposits.add(MineralDeposit(depositId++, DepositType.NATURAL_BITUMEN, 58, 88, 1250, 1250, 2))
        val depositCandidates = (4 until WORLD_SIZE - 4).flatMap { y ->
            (4 until WORLD_SIZE - 4).map { x -> x to y }
        }.shuffled(rng)
        for ((x, y) in depositCandidates) {
            if (mineralDeposits.size >= 34) break
            if (nodes.any { hypot((it.tileX - x).toFloat(), (it.tileY - y).toFloat()) < 2.5f }) continue
            if (naturalFeatures.any { it.tileX == x && it.tileY == y }) continue
            val tile = tiles[y * WORLD_SIZE + x]
            val type = when {
                tile == TileType.MOUNTAIN && rng.nextFloat() < 0.32f -> DepositType.STONE_QUARRY
                tile == TileType.MOUNTAIN && rng.nextFloat() < 0.28f -> DepositType.IRON_ORE
                tile == TileType.DESERT && rng.nextFloat() < 0.10f -> DepositType.NATURAL_BITUMEN
                tile == TileType.SAND_DUNE && rng.nextFloat() < 0.07f -> DepositType.GOLD_ORE
                tile == TileType.PLAINS && rng.nextFloat() < 0.025f -> DepositType.SALT
                tile == TileType.GRASS && rng.nextFloat() < 0.018f -> DepositType.CLAY
                else -> null
            }
            if (type != null) mineralDeposits.add(MineralDeposit(depositId++, type, x, y,
                remainingYield = 700 + rng.nextInt(900), maxYield = 1600, quality = 1 + rng.nextInt(3)))
        }

        // 6. Ancient neutral villages across open world (capturable!)
        val villages = mutableListOf(
            NeutralVillage(1, "شوش باستان", 32, 34, Faction.NEUTRAL),
            NeutralVillage(2, "واحه ری", 67, 70, Faction.NEUTRAL),
            NeutralVillage(3, "دهکده اکباتان", 56, 56, Faction.NEUTRAL)
        )
        villages.forEach { v ->
            clearFlatArea(tiles, v.tileX + 1, v.tileY + 1, 3, TileType.PLAINS)
            nodes.removeAll { hypot((it.tileX - v.tileX).toFloat(), (it.tileY - v.tileY).toFloat()) < 3.5f }
        }

        // 7. Player starting royal estate
        val buildings = mutableListOf<Building>()
        var bid = 1
        buildings.add(Building(bid++, BuildingType.PALACE, Faction.PLAYER, 18, 72, BuildingType.PALACE.maxHp.toFloat(), BuildingType.PALACE.maxHp.toFloat(), 1, 1f, era = era))
        buildings.add(Building(bid++, BuildingType.WAREHOUSE, Faction.PLAYER, 15, 73, BuildingType.WAREHOUSE.maxHp.toFloat(), BuildingType.WAREHOUSE.maxHp.toFloat(), 1, 1f, era = era))
        buildings.add(Building(bid++, BuildingType.HOUSE, Faction.PLAYER, 22, 75, BuildingType.HOUSE.maxHp.toFloat(), BuildingType.HOUSE.maxHp.toFloat(), 1, 1f, era = era))
        buildings.add(Building(bid++, BuildingType.FARM, Faction.PLAYER, 22, 71, BuildingType.FARM.maxHp.toFloat(), BuildingType.FARM.maxHp.toFloat(), 1, 1f, era = era))
        buildings.add(Building(bid++, BuildingType.WATCHTOWER, Faction.PLAYER, 24, 68, BuildingType.WATCHTOWER.maxHp.toFloat(), BuildingType.WATCHTOWER.maxHp.toFloat(), 1, 1f, era = era))

        // 8. Enemy rival citadel (opposite era style for visual contrast!)
        val enemyEra = if (era == HistoricalEra.ACHAEMENID) HistoricalEra.SASSANID else HistoricalEra.ACHAEMENID
        buildings.add(Building(bid++, BuildingType.PALACE, Faction.ENEMY, 75, 17, 1300f, 1300f, 1, 1f, era = enemyEra))
        buildings.add(Building(bid++, BuildingType.BARRACKS, Faction.ENEMY, 71, 20, 440f, 440f, 1, 1f, era = enemyEra))
        buildings.add(Building(bid++, BuildingType.WATCHTOWER, Faction.ENEMY, 69, 24, 400f, 400f, 1, 1f, era = enemyEra))
        buildings.add(Building(bid++, BuildingType.WATCHTOWER, Faction.ENEMY, 78, 25, 400f, 400f, 1, 1f, era = enemyEra))
        // Enemy forward camp guarding the mid-map road
        buildings.add(Building(bid++, BuildingType.WATCHTOWER, Faction.ENEMY, 58, 36, 360f, 360f, 1, 1f, era = enemyEra))

        // 9. Starting units
        val units = mutableListOf<Unit>()
        var uid = 1
        // 3 Player workers ready to auto-gather
        units.add(Unit(uid++, UnitType.WORKER, Faction.PLAYER, 16.5f, 71.5f, 55f, 55f, era = era))
        units.add(Unit(uid++, UnitType.WORKER, Faction.PLAYER, 17.5f, 76.5f, 55f, 55f, era = era))
        units.add(Unit(uid++, UnitType.WORKER, Faction.PLAYER, 21.5f, 77.2f, 55f, 55f, era = era))
        // Starting royal guard squad (with era flair!)
        units.add(Unit(uid++, UnitType.SPEARMAN, Faction.PLAYER, 23.5f, 69.8f, 95f, 95f, era = era, order = OrderType.DEFEND, targetX = 23.5f, targetY = 69.8f))
        units.add(Unit(uid++, UnitType.ARCHER, Faction.PLAYER, 22.2f, 69.2f, 75f, 75f, era = era, order = OrderType.DEFEND, targetX = 22.2f, targetY = 69.2f))
        units.add(Unit(uid++, UnitType.ARMORED, Faction.PLAYER, 24.5f, 70.6f, 230f, 230f, era = era, order = OrderType.DEFEND, targetX = 24.5f, targetY = 70.6f))

        // Enemy defenders
        units.add(Unit(uid++, UnitType.SWORDSMAN, Faction.ENEMY, 72.5f, 23.5f, 105f, 105f, era = enemyEra, order = OrderType.DEFEND, targetX = 72.5f, targetY = 23.5f))
        units.add(Unit(uid++, UnitType.SPEARMAN, Faction.ENEMY, 74.0f, 24.5f, 95f, 95f, era = enemyEra, order = OrderType.DEFEND, targetX = 74.0f, targetY = 24.5f))
        units.add(Unit(uid++, UnitType.ARCHER, Faction.ENEMY, 70.5f, 23.0f, 75f, 75f, era = enemyEra, order = OrderType.DEFEND, targetX = 70.5f, targetY = 23.0f))
        units.add(Unit(uid++, UnitType.SWORDSMAN, Faction.ENEMY, 59.0f, 38.0f, 100f, 100f, era = enemyEra, order = OrderType.DEFEND, targetX = 59.0f, targetY = 38.0f))
        units.add(Unit(uid++, UnitType.ARCHER, Faction.ENEMY, 57.5f, 37.5f, 70f, 70f, era = enemyEra, order = OrderType.DEFEND, targetX = 57.5f, targetY = 37.5f))

        // 10. Biome-aware wildlife. Kinds 0/1 preserve the original gazelle/camel sprites;
        // kinds 2..12 map to the imported Kenney animal atlas.
        val animals = mutableListOf<WildAnimal>()
        var animalId = 1
        var attempts = 0
        while (animals.size < 30 && attempts < 180) {
            attempts++
            val ax = rng.nextInt(8, WORLD_SIZE - 8).toFloat()
            val ay = rng.nextInt(8, WORLD_SIZE - 8).toFloat()
            val tile = tiles[ay.toInt() * WORLD_SIZE + ax.toInt()]
            if (!tile.walkable || animals.any { hypot(it.x - ax, it.y - ay) < 2.8f }) continue
            val nearWater = (ay.toInt() - 2..ay.toInt() + 2).any { y ->
                (ax.toInt() - 2..ax.toInt() + 2).any { x ->
                    x in 0 until WORLD_SIZE && y in 0 until WORLD_SIZE &&
                        (tiles[y * WORLD_SIZE + x] == TileType.WATER || tiles[y * WORLD_SIZE + x] == TileType.DEEP_WATER)
                }
            }
            val kind = when (tile) {
                TileType.DESERT, TileType.SAND_DUNE -> if (rng.nextFloat() < 0.78f) 1 else 0
                TileType.MOUNTAIN -> when {
                    rng.nextFloat() < 0.045f -> 14 // rare lion territory
                    rng.nextFloat() < 0.12f -> 13 // wolf pack
                    rng.nextFloat() < 0.72f -> 4
                    else -> 2
                }
                TileType.FOREST_GROUND -> when {
                    rng.nextFloat() < 0.075f -> 13
                    else -> listOf(2, 3, 7, 10, 8).random(rng)
                }
                TileType.GRASS -> if (nearWater && rng.nextFloat() < 0.22f) 12 else listOf(0, 3, 5, 6, 9, 10).random(rng)
                else -> if (nearWater && rng.nextFloat() < 0.18f) 12 else listOf(0, 5, 6, 11).random(rng)
            }
            animals.add(WildAnimal(
                animalId++, kind, ax, ay, ax, ay, rng.nextFloat() * 2f
            ))
        }
        // Guarantee that every generated world has at least one wolf pack and one lion territory.
        for (predatorKind in listOf(13, 14)) {
            if (animals.none { it.kind == predatorKind }) {
                val candidates = (8 until WORLD_SIZE - 8).flatMap { y ->
                    (8 until WORLD_SIZE - 8).mapNotNull { x ->
                        val tile = tiles[y * WORLD_SIZE + x]
                        val suitable = tile.walkable && if (predatorKind == 13) {
                            tile == TileType.FOREST_GROUND || tile == TileType.GRASS
                        } else {
                            tile == TileType.DESERT || tile == TileType.SAND_DUNE || tile == TileType.PLAINS
                        }
                        if (suitable && animals.none { hypot(it.x - x, it.y - y) < 3f }) x to y else null
                    }
                }
                if (candidates.isNotEmpty()) {
                    val (px, py) = candidates[rng.nextInt(candidates.size)]
                    animals.add(WildAnimal(
                        animalId++, predatorKind, px.toFloat(), py.toFloat(),
                        px.toFloat(), py.toFloat(), rng.nextFloat() * 2f
                    ))
                }
            }
        }

        // 11. A living civic quarter around the royal estate.
        // Structures and citizens are generated from the world seed for reproducible saves.
        val cityStructures = mutableListOf(
            CityStructure(1, CityBuildingType.ROYAL_OFFICE, 26, 72, staff = 2, capacity = 8),
            CityStructure(2, CityBuildingType.PRISON, 29, 72, staff = 2, capacity = 10),
            CityStructure(3, CityBuildingType.AMUSEMENT_GARDEN, 33, 72, staff = 2, capacity = 24),
            CityStructure(4, CityBuildingType.CIRCUS, 36, 72, staff = 3, capacity = 30),
            CityStructure(5, CityBuildingType.HOSPITAL, 26, 77, staff = 3, capacity = 16),
            CityStructure(6, CityBuildingType.PHARMACY, 29, 77, staff = 2, capacity = 10),
            CityStructure(7, CityBuildingType.FIRE_STATION, 32, 77, staff = 3, capacity = 8),
            CityStructure(8, CityBuildingType.WELL, 35, 77, staff = 1, capacity = 30),
            CityStructure(9, CityBuildingType.WATER_CISTERN, 38, 77, staff = 1, capacity = 50),
            CityStructure(10, CityBuildingType.MOSQUE, 31, 67, staff = 2, capacity = 35)
        )
        val cityCitizens = mutableListOf<CityCitizen>()
        val citizenKinds = listOf(
            CitizenKind.MAN, CitizenKind.WOMAN, CitizenKind.CHILD, CitizenKind.ELDER
        )
        val professions = listOf(
            CivilianProfession.FARMER, CivilianProfession.MERCHANT,
            CivilianProfession.CRAFTSMAN, CivilianProfession.PHYSICIAN,
            CivilianProfession.PHARMACIST, CivilianProfession.OFFICIAL,
            CivilianProfession.FIREFIGHTER, CivilianProfession.PERFORMER,
            CivilianProfession.CLERIC, CivilianProfession.THIEF,
            CivilianProfession.GUARD
        )
        repeat(28) { index ->
            val px = 25.5f + rng.nextFloat() * 13f
            val py = 68.5f + rng.nextFloat() * 12f
            val kind = citizenKinds[index % citizenKinds.size]
            val profession = when {
                kind == CitizenKind.CHILD -> CivilianProfession.STUDENT
                index == 9 || index == 21 -> CivilianProfession.THIEF
                index % 13 == 0 -> CivilianProfession.OFFICIAL
                else -> professions[index % professions.size]
            }
            cityCitizens.add(CityCitizen(
                id = 1_000 + index, kind = kind, profession = profession,
                x = px, y = py, targetX = px, targetY = py,
                health = 75 + rng.nextInt(26), happiness = 45 + rng.nextInt(36),
                moveTimer = rng.nextFloat() * 3f,
                theftCooldown = if (profession == CivilianProfession.THIEF) 35f + rng.nextFloat() * 30f else 0f
            ))
        }
        val cityIncidents = mutableListOf<CityIncident>()
        val cityWater = CityWaterState(storedWater = 35, dailyDemand = cityCitizens.size * 2,
            wellOutputPerDay = 60, cisternCapacity = 50)

        // Remove any resource nodes overlapping initial buildings
        nodes.removeAll { n ->
            buildings.any { b ->
                n.tileX in b.tileX until (b.tileX + b.type.footprint) &&
                    n.tileY in b.tileY until (b.tileY + b.type.footprint)
            } || cityStructures.any { s ->
                n.tileX in s.tileX until (s.tileX + 2) &&
                    n.tileY in s.tileY until (s.tileY + 2)
            }
        }

        return GeneratedWorld(
            width = WORLD_SIZE,
            height = WORLD_SIZE,
            chunkSize = CHUNK_SIZE,
            seed = seed,
            tiles = tiles,
            variants = variants,
            fog = fog,
            resourceNodes = nodes,
            buildings = buildings,
            units = units,
            villages = villages,
            animals = animals,
            naturalFeatures = naturalFeatures,
            mineralDeposits = mineralDeposits,
            cityStructures = cityStructures,
            cityCitizens = cityCitizens,
            cityIncidents = cityIncidents,
            cityWater = cityWater
        )
    }

    private fun clearFlatArea(tiles: Array<TileType>, cx: Int, cy: Int, r: Int, fill: TileType) {
        for (y in (cy - r)..(cy + r)) {
            for (x in (cx - r)..(cx + r)) {
                if (x in 2 until WORLD_SIZE - 2 && y in 2 until WORLD_SIZE - 2) {
                    val t = tiles[y * WORLD_SIZE + x]
                    if (t != TileType.ROAD) {
                        tiles[y * WORLD_SIZE + x] = fill
                    }
                }
            }
        }
    }
}
