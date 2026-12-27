package com.example.game.engine

import android.graphics.Color
import com.example.game.model.Building
import com.example.game.model.BuildingType
import com.example.game.model.Faction
import com.example.game.model.FloatingText
import com.example.game.model.GameHudState
import com.example.game.model.GameOutcome
import com.example.game.model.HistoricalEra
import com.example.game.model.NeutralVillage
import com.example.game.model.OrderType
import com.example.game.model.Particle
import com.example.game.model.ParticleKind
import com.example.game.model.Projectile
import com.example.game.model.ResourceCost
import com.example.game.model.ResourceNode
import com.example.game.model.ResourcePool
import com.example.game.model.ResourceType
import com.example.game.model.TileType
import com.example.game.model.Unit
import com.example.game.model.UnitType
import com.example.game.model.WildAnimal
import com.example.game.model.WorkerState
import com.example.game.world.GeneratedWorld
import com.example.game.world.WorldGenerator
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

enum class SoundEvent {
    BUILD_START,
    BUILD_DONE,
    SWORD_HIT,
    BOW_SHOT,
    HORSE_TRAIN,
    ELEPHANT_TRUMPET,
    BUILDING_DESTROY,
    VILLAGE_CAPTURE,
    RAID_HORN,
    VICTORY,
    DEFEAT,
    UI_CLICK,
    ERROR
}

class GameSimulation(
    initialEra: HistoricalEra = HistoricalEra.ACHAEMENID,
    var onSoundEvent: ((SoundEvent) -> kotlin.Unit)? = null
) {
    companion object {
        const val MAX_PLAYER_UNITS = 65
        const val MAX_ENEMY_UNITS = 40
        const val MAX_PARTICLES = 180
        const val DAY_DURATION_SEC = 160f
    }

    var era: HistoricalEra = initialEra
        private set
    var world: GeneratedWorld = WorldGenerator.generate(initialEra)
        private set

    // Camera state (world tile coordinates)
    var cameraX: Float = 20f
    var cameraY: Float = 74f
    var zoom: Float = 1.05f

    // Economy & Time
    var resources: ResourcePool = ResourcePool(wood = 300, stone = 200, iron = 80, food = 260)
    var enemyResources: ResourcePool = ResourcePool(wood = 200, stone = 150, iron = 80, food = 200)
    var dayNumber: Int = 1
    var timeOfDay: Float = 0.30f // pleasant morning start
    var isPaused: Boolean = false
    var speedMultiplier: Int = 1
    var outcome: GameOutcome = GameOutcome.ONGOING

    // UI selection & modes
    var placementBuilding: BuildingType? = null
    var activeOrderMode: OrderType? = null
    var selectedBuildingId: Int = -1

    // Runtime transient FX
    val projectiles = mutableListOf<Projectile>()
    val particles = mutableListOf<Particle>()
    val floatingTexts = mutableListOf<FloatingText>()

    // Internal timers & IDs
    var nextEntityId: Int = 1000
    private var fogTimer: Float = 0f
    private var upkeepTimer: Float = 0f
    private var smokeTimer: Float = 0f
    private var enemyTrainTimer: Float = 14f
    var nextRaidTimer: Float = 85f
    private var raidWave: Int = 0
    private var statusMessageFa: String? = null
    private var statusTimer: Float = 0f
    private var alertFa: String? = null
    private var alertTimer: Float = 0f
    private var exploredPercentCache: Int = 0
    private val rng = Random(42)

    init {
        resetNewGame(initialEra)
    }

    fun resetNewGame(newEra: HistoricalEra, seed: Long = System.currentTimeMillis()) {
        era = newEra
        world = WorldGenerator.generate(newEra, seed)
        cameraX = 20f
        cameraY = 74f
        zoom = 1.05f
        resources = if (newEra == HistoricalEra.ACHAEMENID) {
            ResourcePool(wood = 320, stone = 210, iron = 90, food = 280)
        } else {
            ResourcePool(wood = 280, stone = 250, iron = 110, food = 250)
        }
        enemyResources = ResourcePool(wood = 220, stone = 160, iron = 90, food = 220)
        dayNumber = 1
        timeOfDay = 0.30f
        isPaused = false
        speedMultiplier = 1
        outcome = GameOutcome.ONGOING
        placementBuilding = null
        activeOrderMode = null
        selectedBuildingId = -1
        projectiles.clear()
        particles.clear()
        floatingTexts.clear()
        nextEntityId = 1000
        enemyTrainTimer = 15f
        nextRaidTimer = 85f
        raidWave = 0
        upkeepTimer = 0f
        fogTimer = 0f
        statusMessageFa = "به قلمرو ${newEra.titleFa} خوش آمدید! کاخ را بسازید و ارتش بیارایید."
        statusTimer = 5f
        alertFa = null
        alertTimer = 0f
        updateFogOfWar()
    }

    fun restoreFromWorld(
        loadedEra: HistoricalEra,
        loadedWorld: GeneratedWorld,
        camX: Float,
        camY: Float,
        loadedZoom: Float,
        loadedResources: ResourcePool,
        loadedEnemyResources: ResourcePool,
        loadedDay: Int,
        loadedTimeOfDay: Float,
        loadedNextRaid: Float,
        loadedRaidWave: Int,
        loadedNextEntityId: Int,
        loadedOutcome: GameOutcome
    ) {
        era = loadedEra
        world = loadedWorld
        cameraX = camX
        cameraY = camY
        zoom = loadedZoom.coerceIn(0.45f, 2.2f)
        resources = loadedResources
        enemyResources = loadedEnemyResources
        dayNumber = loadedDay
        timeOfDay = loadedTimeOfDay
        nextRaidTimer = loadedNextRaid
        raidWave = loadedRaidWave
        nextEntityId = loadedNextEntityId
        outcome = loadedOutcome
        placementBuilding = null
        activeOrderMode = null
        selectedBuildingId = -1
        projectiles.clear()
        particles.clear()
        floatingTexts.clear()
        isPaused = false
        showStatus("بازی با موفقیت بارگذاری شد.")
        updateFogOfWar()
    }

    fun showStatus(msg: String, duration: Float = 3.2f) {
        statusMessageFa = msg
        statusTimer = duration
    }

    fun showAlert(msg: String, duration: Float = 5f) {
        alertFa = msg
        alertTimer = duration
    }

    fun getPopCap(): Int {
        val base = 4
        return base + world.buildings
            .filter { it.faction == Faction.PLAYER && it.isConstructed }
            .sumOf { it.type.popBonus * it.level }
    }

    fun getPlayerPopulation(): Int = world.units.count { it.faction == Faction.PLAYER }

    fun hasConstructedBuilding(type: BuildingType, faction: Faction = Faction.PLAYER): Boolean =
        world.buildings.any { it.faction == faction && it.type == type && it.isConstructed }

    fun canPlaceBuilding(type: BuildingType, tileX: Int, tileY: Int): Boolean {
        val fp = type.footprint
        if (tileX < 2 || tileY < 2 || tileX + fp >= world.width - 2 || tileY + fp >= world.height - 2) return false
        for (y in tileY until tileY + fp) {
            for (x in tileX until tileX + fp) {
                val t = world.tileAt(x, y)
                if (!t.buildable) return false
                if (world.fogAt(x, y) == 0) return false
            }
        }
        if (type == BuildingType.SHIPYARD) {
            var coastal = false
            for (y in tileY - 1..tileY + fp) for (x in tileX - 1..tileX + fp) {
                val t = world.tileAt(x, y)
                if (t == TileType.WATER || t == TileType.DEEP_WATER) coastal = true
            }
            if (!coastal) return false
        }
        // No overlap with other buildings
        val overlapsBuilding = world.buildings.any { b ->
            val bfp = b.type.footprint
            !(tileX + fp <= b.tileX || tileX >= b.tileX + bfp || tileY + fp <= b.tileY || tileY >= b.tileY + bfp)
        }
        if (overlapsBuilding) return false

        // No overlap with resource nodes unless it's a mine
        if (type != BuildingType.STONE_MINE && type != BuildingType.IRON_MINE && type != BuildingType.WOODCUTTER) {
            val overlapsNode = world.resourceNodes.any { n ->
                n.tileX in tileX until tileX + fp && n.tileY in tileY until tileY + fp
            }
            if (overlapsNode) return false
        }
        return true
    }

    fun placeBuilding(type: BuildingType, tileX: Int, tileY: Int): Boolean {
        if (!resources.let { type.cost.canAfford(it) }) {
            showStatus("منابع کافی برای ساخت ${type.eraDisplayLabel(era)} ندارید!")
            onSoundEvent?.invoke(SoundEvent.ERROR)
            return false
        }
        if (!canPlaceBuilding(type, tileX, tileY)) {
            showStatus("این مکان برای ساخت‌وساز مناسب نیست.")
            onSoundEvent?.invoke(SoundEvent.ERROR)
            return false
        }
        resources -= type.cost
        val b = Building(
            id = nextEntityId++,
            type = type,
            faction = Faction.PLAYER,
            tileX = tileX,
            tileY = tileY,
            hp = type.maxHp * 0.25f,
            maxHp = type.maxHp.toFloat(),
            level = 1,
            buildProgress = 0.08f,
            era = era
        )
        world.buildings.add(b)
        // Clear any overlapping node beneath mine/woodcutter so it looks clean
        world.resourceNodes.removeAll { n ->
            n.tileX in tileX until tileX + type.footprint && n.tileY in tileY until tileY + type.footprint
        }
        selectedBuildingId = b.id
        // Keep wall placement sticky for easy wall building!
        if (type != BuildingType.WALL) {
            placementBuilding = null
        }
        spawnParticles(b.centerX, b.centerY, 8, ParticleKind.DUST, Color.rgb(218, 198, 160))
        showStatus("ساخت ${type.eraDisplayLabel(era)} آغاز شد.")
        onSoundEvent?.invoke(SoundEvent.BUILD_START)
        return true
    }

    fun upgradeSelectedBuilding(): Boolean {
        val idx = world.buildings.indexOfFirst { it.id == selectedBuildingId && it.faction == Faction.PLAYER }
        if (idx < 0) return false
        val b = world.buildings[idx]
        if (!b.canUpgrade) {
            showStatus("این ساختمان به حداکثر سطح ارتقا رسیده است.")
            return false
        }
        val cost = b.type.upgradeCost(b.level)
        if (!cost.canAfford(resources)) {
            showStatus("منابع کافی برای ارتقای ساختمان ندارید!")
            onSoundEvent?.invoke(SoundEvent.ERROR)
            return false
        }
        resources -= cost
        val newLevel = b.level + 1
        val newMaxHp = b.type.maxHp * (1f + 0.45f * (newLevel - 1))
        world.buildings[idx] = b.copy(
            level = newLevel,
            maxHp = newMaxHp,
            hp = newMaxHp
        )
        spawnFloatingText(b.centerX, b.centerY - 0.8f, "سطح $newLevel!", Color.rgb(246, 214, 123))
        spawnParticles(b.centerX, b.centerY, 12, ParticleKind.GOLD_PLUS, Color.rgb(230, 179, 62))
        onSoundEvent?.invoke(SoundEvent.BUILD_DONE)
        showStatus("${b.type.eraDisplayLabel(era)} به سطح $newLevel ارتقا یافت!")
        return true
    }

    fun repairSelectedBuilding(): Boolean {
        val idx = world.buildings.indexOfFirst { it.id == selectedBuildingId && it.faction == Faction.PLAYER }
        if (idx < 0) return false
        val b = world.buildings[idx]
        if (b.hp >= b.maxHp - 1f) return false
        val repairCost = ResourceCost(wood = 15, stone = 15)
        if (!repairCost.canAfford(resources)) {
            showStatus("چوب یا سنگ کافی برای تعمیر ندارید.")
            onSoundEvent?.invoke(SoundEvent.ERROR)
            return false
        }
        resources -= repairCost
        world.buildings[idx] = b.copy(hp = b.maxHp)
        spawnFloatingText(b.centerX, b.centerY - 0.6f, "تعمیر شد", Color.rgb(120, 230, 140))
        onSoundEvent?.invoke(SoundEvent.BUILD_DONE)
        return true
    }

    fun demolishSelectedBuilding(): Boolean {
        val b = world.buildings.firstOrNull { it.id == selectedBuildingId && it.faction == Faction.PLAYER } ?: return false
        if (b.type == BuildingType.PALACE && world.buildings.count { it.faction == Faction.PLAYER && it.type == BuildingType.PALACE } <= 1) {
            showStatus("نمی‌توان آخرین کاخ شاهنشاهی را تخریب کرد!")
            return false
        }
        resources += ResourcePool(
            wood = b.type.cost.wood / 2,
            stone = b.type.cost.stone / 2,
            iron = b.type.cost.iron / 2
        )
        world.buildings.removeAll { it.id == b.id }
        selectedBuildingId = -1
        spawnParticles(b.centerX, b.centerY, 16, ParticleKind.RUBBLE, Color.rgb(160, 130, 100))
        onSoundEvent?.invoke(SoundEvent.BUILDING_DESTROY)
        showStatus("ساختمان تخریب شد و نیمی از منابع بازگشت.")
        return true
    }

    fun trainUnit(type: UnitType): Boolean {
        if (!type.isAvailableIn(era)) {
            showStatus("این نیرو مخصوص دوره تاریخی دیگری است.")
            return false
        }
        val pop = getPlayerPopulation()
        val cap = getPopCap()
        if (pop >= cap) {
            showStatus("سقف جمعیت پر است! خانه روستایی بسازید.")
            onSoundEvent?.invoke(SoundEvent.ERROR)
            return false
        }
        if (pop >= MAX_PLAYER_UNITS) {
            showStatus("حداکثر تعداد نیروهای فعال پر شده است.")
            return false
        }
        val reqBuilding = type.trainedAt
        if (reqBuilding != null && !hasConstructedBuilding(reqBuilding)) {
            showStatus("ابتدا ${reqBuilding.eraDisplayLabel(era)} بسازید!")
            onSoundEvent?.invoke(SoundEvent.ERROR)
            return false
        }
        if (type == UnitType.ARMORED && !hasConstructedBuilding(BuildingType.BLACKSMITH)) {
            showStatus("برای ساخت ${type.eraLabelFa(era)} ابتدا آهنگری بسازید!")
            onSoundEvent?.invoke(SoundEvent.ERROR)
            return false
        }
        if (!type.cost.canAfford(resources)) {
            showStatus("منابع کافی برای آموزش ${type.eraLabelFa(era)} ندارید!")
            onSoundEvent?.invoke(SoundEvent.ERROR)
            return false
        }
        val spawner = world.buildings.firstOrNull {
            it.faction == Faction.PLAYER && it.type == reqBuilding && it.isConstructed
        } ?: world.buildings.firstOrNull { it.faction == Faction.PLAYER && it.type == BuildingType.PALACE }
        ?: return false

        resources -= type.cost
        val spawnAngle = rng.nextFloat() * 6.28f
        val landX = (spawner.centerX + cos(spawnAngle) * (spawner.type.footprint * 0.65f + 0.8f)).coerceIn(3f, world.width - 4f)
        val landY = (spawner.centerY + sin(spawnAngle) * (spawner.type.footprint * 0.65f + 0.8f)).coerceIn(3f, world.height - 4f)
        val waterSpawn = if (type == UnitType.TRANSPORT_SHIP) {
            (1..6).flatMap { r ->
                (-r..r).flatMap { dy -> (-r..r).map { dx -> (spawner.centerX.toInt() + dx) to (spawner.centerY.toInt() + dy) } }
            }.firstOrNull { (x,y) -> world.tileAt(x,y) == TileType.WATER || world.tileAt(x,y) == TileType.DEEP_WATER }
        } else null
        if (type == UnitType.TRANSPORT_SHIP && waterSpawn == null) {
            showStatus("در اطراف کارگاه کشتی‌سازی آب کافی برای به‌آب‌اندازی کشتی نیست.")
            return false
        }
        val sx = waterSpawn?.first?.plus(0.5f) ?: landX
        val sy = waterSpawn?.second?.plus(0.5f) ?: landY
        val u = Unit(
            id = nextEntityId++,
            type = type,
            faction = Faction.PLAYER,
            x = sx,
            y = sy,
            hp = type.maxHp.toFloat(),
            maxHp = type.maxHp.toFloat(),
            era = era,
            order = if (type == UnitType.WORKER) OrderType.IDLE else OrderType.DEFEND,
            targetX = sx,
            targetY = sy
        )
        world.units.add(u)
        spawnFloatingText(sx, sy - 0.6f, "+${type.eraLabelFa(era)}", Color.rgb(120, 235, 220))
        when (type) {
            UnitType.WAR_ELEPHANT -> onSoundEvent?.invoke(SoundEvent.ELEPHANT_TRUMPET)
            UnitType.CAVALRY, UnitType.CHARIOT -> onSoundEvent?.invoke(SoundEvent.HORSE_TRAIN)
            else -> onSoundEvent?.invoke(SoundEvent.UI_CLICK)
        }
        return true
    }

    fun selectAllArmy() {
        var count = 0
        for (i in world.units.indices) {
            val u = world.units[i]
            val shouldSelect = u.faction == Faction.PLAYER && u.type != UnitType.WORKER && u.embarkedOnShipId < 0
            world.units[i] = u.copy(isSelected = shouldSelect)
            if (shouldSelect) count++
        }
        selectedBuildingId = -1
        if (count > 0) {
            showStatus("$count سرباز انتخاب شدند.")
            onSoundEvent?.invoke(SoundEvent.UI_CLICK)
        } else {
            showStatus("هنوز سربازی ندارید! از سربازخانه نیرو بسازید.")
        }
    }

    fun clearSelection() {
        selectedBuildingId = -1
        placementBuilding = null
        activeOrderMode = null
        for (i in world.units.indices) {
            if (world.units[i].isSelected) {
                world.units[i] = world.units[i].copy(isSelected = false)
            }
        }
    }

    fun centerOnPalace() {
        val palace = world.buildings.firstOrNull { it.faction == Faction.PLAYER && it.type == BuildingType.PALACE }
        if (palace != null) {
            cameraX = palace.centerX
            cameraY = palace.centerY
        }
    }

    fun centerOnEnemy() {
        val enemy = world.buildings.firstOrNull { it.faction == Faction.ENEMY && it.type == BuildingType.PALACE }
            ?: world.buildings.firstOrNull { it.faction == Faction.ENEMY }
        if (enemy != null) {
            cameraX = enemy.centerX
            cameraY = enemy.centerY
        }
    }

    fun issueOrderAt(worldX: Float, worldY: Float, orderOverride: OrderType? = null) {
        val selectedIndices = world.units.indices.filter {
            world.units[it].faction == Faction.PLAYER && world.units[it].isSelected
        }
        if (selectedIndices.isEmpty()) return

        // A selected transport ship unloads its passengers at the tapped shore.
        val selectedShips = selectedIndices.map { world.units[it] }.filter { it.type == UnitType.TRANSPORT_SHIP }
        if (selectedShips.isNotEmpty()) {
            val ship = selectedShips.first()
            val passengers = world.units.indices.filter { world.units[it].embarkedOnShipId == ship.id }
            if (passengers.isEmpty()) {
                showStatus("این کشتی مسافری ندارد.", 2.5f)
                return
            }
            val shore = (0..5).flatMap { r ->
                (-r..r).flatMap { dy -> (-r..r).map { dx -> (worldX.toInt() + dx) to (worldY.toInt() + dy) } }
            }.firstOrNull { (tx, ty) ->
                val tile = world.tileAt(tx, ty)
                tile.walkable && tile != TileType.WATER && tile != TileType.DEEP_WATER &&
                    isTilePassableFor(tx + 0.5f, ty + 0.5f, ship.faction, UnitType.SWORDSMAN)
            }
            if (shore == null) {
                showStatus("برای پیاده‌کردن نیروها، ساحل امنی در این نقطه پیدا نشد.")
                return
            }
            passengers.forEachIndexed { index, unitIndex ->
                val p = world.units[unitIndex]
                val angle = index * 2.3999f
                val offset = if (passengers.size <= 1) 0f else 0.65f
                world.units[unitIndex] = p.copy(
                    x = shore.first + 0.5f + cos(angle) * offset,
                    y = shore.second + 0.5f + sin(angle) * offset,
                    targetX = worldX.coerceIn(2f, world.width - 3f),
                    targetY = worldY.coerceIn(2f, world.height - 3f),
                    boardingShipId = -1, embarkedOnShipId = -1,
                    order = OrderType.MOVE, isSelected = false
                )
            }
            val shipIndex = world.units.indexOfFirst { it.id == ship.id }
            if (shipIndex >= 0) world.units[shipIndex] = ship.copy(isSelected = true)
            showStatus("\${passengers.size} نیرو در ساحل پیاده شدند.", 3f)
            spawnParticles(shore.first + 0.5f, shore.second + 0.5f, 10, ParticleKind.DUST, Color.rgb(205, 185, 145))
            onSoundEvent?.invoke(SoundEvent.UI_CLICK)
            return
        }

        // Check tapped enemy unit or building
        val targetEnemyUnit = world.units.firstOrNull {
            it.faction == Faction.ENEMY && hypot(it.x - worldX, it.y - worldY) < 1.25f
        }
        val targetEnemyBuilding = world.buildings.firstOrNull {
            it.faction == Faction.ENEMY && worldX >= it.tileX - 0.3f && worldX <= it.tileX + it.type.footprint + 0.3f &&
                worldY >= it.tileY - 0.3f && worldY <= it.tileY + it.type.footprint + 0.3f
        }
        val targetFriendlyBuilding = world.buildings.firstOrNull {
            it.faction == Faction.PLAYER && worldX >= it.tileX - 0.2f && worldX <= it.tileX + it.type.footprint + 0.2f &&
                worldY >= it.tileY - 0.2f && worldY <= it.tileY + it.type.footprint + 0.2f
        }
        val targetNode = world.resourceNodes.firstOrNull {
            hypot(it.tileX + 0.5f - worldX, it.tileY + 0.5f - worldY) < 1.1f
        }
        // Workers can hunt nearby wild animals for emergency food supplies.
        val targetAnimalIndex = world.animals.indexOfFirst {
            hypot(it.x - worldX, it.y - worldY) < 1.35f
        }
        val selectedWorkers = selectedIndices.filter { world.units[it].type == UnitType.WORKER }
        if (targetAnimalIndex >= 0 && selectedWorkers.isNotEmpty()) {
            val animal = world.animals[targetAnimalIndex]
            if (animal.isTamed && animal.ownerFaction == Faction.PLAYER) {
                showStatus("این حیوان اهلی است و در گله شما نگهداری می‌شود.", 2.5f)
            } else if (animal.kind == 1 || animal.kind == 2 || animal.kind == 5) {
                val tameCost = if (animal.kind == 5) 12 else 22
                if (resources.food < tameCost) {
                    showStatus("برای اهلی‌کردن این حیوان به $tameCost واحد غذا نیاز دارید.")
                    onSoundEvent?.invoke(SoundEvent.ERROR)
                } else {
                    resources = resources.copy(food = resources.food - tameCost)
                    world.animals[targetAnimalIndex] = animal.copy(isTamed = true, ownerFaction = Faction.PLAYER,
                        targetX = animal.x, targetY = animal.y, waitTimer = 0f, productionTimer = 0f)
                    val animalName = when (animal.kind) { 1 -> "شتر"; 2 -> "اسب"; else -> "گوسفند" }
                    spawnFloatingText(animal.x, animal.y - 0.7f, "اهلی شد!", Color.rgb(135, 225, 145))
                    spawnParticles(animal.x, animal.y, 9, ParticleKind.GOLD_PLUS, Color.rgb(135, 225, 145))
                    showStatus("$animalName اهلی شد! برای تولید غذا آن را نزدیک مزرعه نگه دارید.", 4f)
                    onSoundEvent?.invoke(SoundEvent.VILLAGE_CAPTURE)
                }
            } else {
                val hunted = world.animals.removeAt(targetAnimalIndex)
                val meat = if (hunted.kind == 4) 48 else 35
                resources = resources.addResource(ResourceType.FOOD, meat)
                spawnFloatingText(hunted.x, hunted.y - 0.7f, "+$meat غذا", Color.rgb(245, 190, 90))
                spawnParticles(hunted.x, hunted.y, 7, ParticleKind.GOLD_PLUS, Color.rgb(245, 190, 90))
                showStatus("شکار انجام شد؛ $meat واحد غذا به انبار افزوده شد.", 3f)
                onSoundEvent?.invoke(SoundEvent.UI_CLICK)
            }
            activeOrderMode = null
            return
        }

        val resolvedOrder = orderOverride ?: when {
            targetEnemyUnit != null || targetEnemyBuilding != null -> OrderType.ATTACK
            targetNode != null && selectedIndices.any { world.units[it].type == UnitType.WORKER } -> OrderType.GATHER
            else -> OrderType.MOVE
        }

        val spreadRadius = (selectedIndices.size * 0.22f).coerceIn(0.4f, 2.2f)
        selectedIndices.forEachIndexed { idx, listIndex ->
            val u = world.units[listIndex]
            val ang = (idx * 2.3999f) // golden angle spread
            val r = if (selectedIndices.size == 1) 0f else (idx.toFloat() / selectedIndices.size) * spreadRadius
            val ox = (worldX + cos(ang) * r).coerceIn(2f, world.width - 3f)
            val oy = (worldY + sin(ang) * r).coerceIn(2f, world.height - 3f)

            if (u.type == UnitType.WORKER && resolvedOrder == OrderType.GATHER && targetNode != null) {
                world.units[listIndex] = u.copy(
                    order = OrderType.GATHER,
                    workerState = WorkerState.MOVING_TO_RESOURCE,
                    targetNodeId = targetNode.id,
                    targetX = targetNode.tileX + 0.5f,
                    targetY = targetNode.tileY + 0.5f
                )
            } else if (resolvedOrder == OrderType.GUARD && targetFriendlyBuilding != null) {
                world.units[listIndex] = u.copy(
                    order = OrderType.GUARD,
                    guardBuildingId = targetFriendlyBuilding.id,
                    targetX = targetFriendlyBuilding.centerX + cos(ang) * 2.2f,
                    targetY = targetFriendlyBuilding.centerY + sin(ang) * 2.2f,
                    targetUnitId = -1,
                    targetBuildingId = -1
                )
            } else {
                world.units[listIndex] = u.copy(
                    order = resolvedOrder,
                    targetX = ox,
                    targetY = oy,
                    targetUnitId = targetEnemyUnit?.id ?: -1,
                    targetBuildingId = targetEnemyBuilding?.id ?: -1,
                    workerState = if (u.type == UnitType.WORKER) WorkerState.IDLE else u.workerState
                )
            }
        }
        activeOrderMode = null
        spawnParticles(worldX, worldY, 5, ParticleKind.GOLD_PLUS,
            if (resolvedOrder == OrderType.ATTACK || resolvedOrder == OrderType.CHASE) Color.rgb(235, 80, 70)
            else Color.rgb(76, 198, 200)
        )
        showStatus("فرمان «${resolvedOrder.labelFa}» صادر شد.", 2f)
        onSoundEvent?.invoke(SoundEvent.UI_CLICK)
    }

    fun handleWorldTap(worldX: Float, worldY: Float) {
        if (outcome != GameOutcome.ONGOING) return

        // 1. Building placement mode
        val placing = placementBuilding
        if (placing != null) {
            val tx = (worldX - placing.footprint / 2f).toInt()
            val ty = (worldY - placing.footprint / 2f).toInt()
            placeBuilding(placing, tx, ty)
            return
        }

        // 2. Explicit tactical order mode
        val orderMode = activeOrderMode
        if (orderMode != null) {
            issueOrderAt(worldX, worldY, orderMode)
            return
        }

        // 3. Check if tapping a player unit
        val clickedPlayerUnit = world.units.firstOrNull {
            it.faction == Faction.PLAYER && hypot(it.x - worldX, it.y - worldY) < 0.95f
        }
        if (clickedPlayerUnit != null) {
            val selectedLandUnits = world.units.filter {
                it.faction == Faction.PLAYER && it.isSelected && it.type != UnitType.TRANSPORT_SHIP &&
                    it.embarkedOnShipId < 0
            }
            if (clickedPlayerUnit.type == UnitType.TRANSPORT_SHIP && selectedLandUnits.isNotEmpty()) {
                val aboard = world.units.count { it.embarkedOnShipId == clickedPlayerUnit.id }
                val available = (8 - aboard).coerceAtLeast(0)
                val toBoard = selectedLandUnits.take(available)
                if (toBoard.isEmpty()) {
                    showStatus("ظرفیت این کشتی تکمیل است؛ ظرفیت هر کشتی ۸ نفر است.")
                } else {
                    toBoard.forEach { passenger ->
                        val idx = world.units.indexOfFirst { it.id == passenger.id }
                        if (idx >= 0) world.units[idx] = world.units[idx].copy(
                            boardingShipId = clickedPlayerUnit.id,
                            targetX = clickedPlayerUnit.x, targetY = clickedPlayerUnit.y,
                            order = OrderType.MOVE, isSelected = false
                        )
                    }
                    val rejected = selectedLandUnits.size - toBoard.size
                    showStatus("\${toBoard.size} نیرو به‌سمت کشتی حرکت کردند.\${if (rejected > 0) " ظرفیت باقی‌مانده کافی نیست." else ""}", 3f)
                }
                selectedBuildingId = -1
                return
            }
            selectedBuildingId = -1
            for (i in world.units.indices) {
                val u = world.units[i]
                world.units[i] = u.copy(isSelected = u.id == clickedPlayerUnit.id)
            }
            onSoundEvent?.invoke(SoundEvent.UI_CLICK)
            return
        }

        // 4. If player has units selected and taps enemy / resource / open terrain -> issue smart command!
        val hasSelectedUnits = world.units.any { it.faction == Faction.PLAYER && it.isSelected }
        val clickedEnemy = world.units.any { it.faction == Faction.ENEMY && hypot(it.x - worldX, it.y - worldY) < 1.3f } ||
            world.buildings.any {
                it.faction == Faction.ENEMY && worldX >= it.tileX && worldX <= it.tileX + it.type.footprint &&
                    worldY >= it.tileY && worldY <= it.tileY + it.type.footprint
            }
        val clickedNode = world.resourceNodes.any { hypot(it.tileX + 0.5f - worldX, it.tileY + 0.5f - worldY) < 1.0f }
        val clickedAnimal = world.animals.any { hypot(it.x - worldX, it.y - worldY) < 1.35f }

        if (hasSelectedUnits && (clickedEnemy || clickedNode || clickedAnimal)) {
            issueOrderAt(worldX, worldY)
            return
        }

        // 5. Check tapping a player building
        val clickedPlayerBuilding = world.buildings.firstOrNull {
            it.faction == Faction.PLAYER && worldX >= it.tileX && worldX <= it.tileX + it.type.footprint &&
                worldY >= it.tileY && worldY <= it.tileY + it.type.footprint
        }
        if (clickedPlayerBuilding != null) {
            clearSelection()
            selectedBuildingId = clickedPlayerBuilding.id
            onSoundEvent?.invoke(SoundEvent.UI_CLICK)
            return
        }

        // 6. Otherwise move selected units to tapped tile, or deselect
        if (hasSelectedUnits) {
            issueOrderAt(worldX, worldY, OrderType.MOVE)
        } else {
            clearSelection()
        }
    }

    fun step(rawDt: Float) {
        if (isPaused || outcome != GameOutcome.ONGOING) return
        val dt = (rawDt * speedMultiplier).coerceAtMost(0.08f)

        // Timers
        if (statusTimer > 0f) {
            statusTimer -= rawDt
            if (statusTimer <= 0f) statusMessageFa = null
        }
        if (alertTimer > 0f) {
            alertTimer -= rawDt
            if (alertTimer <= 0f) alertFa = null
        }

        // Day/night progression
        timeOfDay += dt / DAY_DURATION_SEC
        if (timeOfDay >= 1f) {
            timeOfDay -= 1f
            dayNumber++
            showStatus("طلوع روز $dayNumber شاهنشاهی")
        }

        updateBuildings(dt)
        updateUnits(dt)
        updateProjectiles(dt)
        updateVillages(dt)
        updateAnimals(dt)
        updateEnemyAI(dt)
        updateParticlesAndText(dt)

        // Food upkeep (gentle consumption)
        upkeepTimer += dt
        if (upkeepTimer >= 18f) {
            upkeepTimer = 0f
            val pop = getPlayerPopulation()
            val consumed = (pop / 3).coerceAtLeast(1)
            resources = resources.copy(food = (resources.food - consumed).coerceAtLeast(0))
        }

        // Damage smoke & palace fire braziers
        smokeTimer += dt
        if (smokeTimer >= 0.35f) {
            smokeTimer = 0f
            world.buildings.forEach { b ->
                if (b.isConstructed && b.hp < b.maxHp * 0.6f) {
                    spawnParticles(b.centerX + (rng.nextFloat() - 0.5f) * 0.8f, b.centerY - 0.5f, 1, ParticleKind.SMOKE, Color.rgb(65, 62, 58))
                    if (b.hp < b.maxHp * 0.35f) {
                        spawnParticles(b.centerX + (rng.nextFloat() - 0.5f) * 0.5f, b.centerY - 0.3f, 1, ParticleKind.FIRE, Color.rgb(255, 140, 20))
                    }
                } else if (b.isConstructed && b.type == BuildingType.PALACE && b.era == HistoricalEra.ACHAEMENID) {
                    // Royal blazing fire brazier embers!
                    spawnParticles(b.tileX + 0.5f, b.tileY + 1.2f, 1, ParticleKind.FIRE, Color.rgb(255, 165, 30))
                }
            }
        }

        // Fog of War periodic update
        fogTimer += dt
        if (fogTimer >= 0.35f) {
            fogTimer = 0f
            updateFogOfWar()
        }

        // Check victory / defeat
        val playerPalaces = world.buildings.count { it.faction == Faction.PLAYER && it.type == BuildingType.PALACE }
        val enemyPalaces = world.buildings.count { it.faction == Faction.ENEMY && it.type == BuildingType.PALACE }
        if (enemyPalaces == 0) {
            outcome = GameOutcome.VICTORY
            onSoundEvent?.invoke(SoundEvent.VICTORY)
        } else if (playerPalaces == 0) {
            outcome = GameOutcome.DEFEAT
            onSoundEvent?.invoke(SoundEvent.DEFEAT)
        }
    }

    private fun updateBuildings(dt: Float) {
        val mills = world.buildings.filter { it.faction == Faction.PLAYER && it.type == BuildingType.MILL && it.isConstructed }
        for (i in world.buildings.indices) {
            var b = world.buildings[i]
            if (!b.isConstructed) {
                // Nearby friendly workers speed up construction!
                val workerBoost = world.units.count {
                    it.faction == b.faction && it.type == UnitType.WORKER &&
                        hypot(it.x - b.centerX, it.y - b.centerY) < 4.5f
                }
                val rate = (1f / b.type.buildTimeSec) * (1f + workerBoost * 0.45f)
                val newProg = (b.buildProgress + dt * rate).coerceAtMost(1f)
                val newHp = (b.hp + (b.maxHp * 0.75f) * dt * rate).coerceAtMost(b.maxHp)
                b = b.copy(buildProgress = newProg, hp = newHp)
                if (newProg >= 1f) {
                    spawnFloatingText(b.centerX, b.centerY - 0.8f, "آماده شد!", Color.rgb(130, 235, 140))
                    spawnParticles(b.centerX, b.centerY, 10, ParticleKind.GOLD_PLUS, Color.rgb(230, 179, 62))
                    if (b.faction == Faction.PLAYER) onSoundEvent?.invoke(SoundEvent.BUILD_DONE)
                }
                world.buildings[i] = b
                continue
            }

            // Passive economic production
            if (b.faction == Faction.PLAYER) {
                val lvlMul = 1f + 0.45f * (b.level - 1)
                var prodTimer = b.productionTimer + dt
                when (b.type) {
                    BuildingType.FARM -> if (prodTimer >= 4.5f) {
                        prodTimer = 0f
                        val nearMill = mills.any { hypot(it.centerX - b.centerX, it.centerY - b.centerY) < 9f }
                        val gain = (4f * lvlMul * if (nearMill) 1.4f else 1f).toInt()
                        resources = resources.addResource(ResourceType.FOOD, gain)
                        spawnFloatingText(b.centerX, b.centerY - 0.6f, "+$gain غذا", Color.rgb(235, 200, 85))
                    }
                    BuildingType.BAKERY -> if (prodTimer >= 5.0f) {
                        prodTimer = 0f
                        val gain = (6f * lvlMul).toInt()
                        resources = resources.addResource(ResourceType.FOOD, gain)
                        spawnFloatingText(b.centerX, b.centerY - 0.6f, "+$gain نان", Color.rgb(255, 210, 105))
                    }
                    BuildingType.WOODCUTTER -> if (prodTimer >= 5.2f) {
                        prodTimer = 0f
                        val gain = (4f * lvlMul).toInt()
                        resources = resources.addResource(ResourceType.WOOD, gain)
                        spawnFloatingText(b.centerX, b.centerY - 0.6f, "+$gain چوب", Color.rgb(196, 135, 76))
                    }
                    BuildingType.STONE_MINE -> if (prodTimer >= 4.8f) {
                        prodTimer = 0f
                        val gain = (5f * lvlMul).toInt()
                        resources = resources.addResource(ResourceType.STONE, gain)
                        spawnFloatingText(b.centerX, b.centerY - 0.6f, "+$gain سنگ", Color.rgb(205, 200, 190))
                    }
                    BuildingType.IRON_MINE -> if (prodTimer >= 5.2f) {
                        prodTimer = 0f
                        val gain = (4f * lvlMul).toInt()
                        resources = resources.addResource(ResourceType.IRON, gain)
                        spawnFloatingText(b.centerX, b.centerY - 0.6f, "+$gain آهن", Color.rgb(165, 190, 215))
                    }
                    else -> {}
                }
                b = b.copy(productionTimer = prodTimer)
            }

            // Watchtower auto-defense arrow fire
            if (b.type == BuildingType.WATCHTOWER) {
                var atkTimer = (b.attackTimer - dt).coerceAtLeast(0f)
                if (atkTimer <= 0f) {
                    val range = 8.5f + b.level * 1.1f
                    val target = world.units.firstOrNull {
                        it.faction != b.faction && it.faction != Faction.NEUTRAL &&
                            hypot(it.x - b.centerX, it.y - b.centerY) <= range
                    }
                    if (target != null) {
                        atkTimer = 1.15f
                        val dmg = 16f * (1f + 0.4f * (b.level - 1))
                        spawnProjectile(b.centerX, b.centerY - 0.5f, target.x, target.y, dmg, b.faction, target.id, -1)
                        onSoundEvent?.invoke(SoundEvent.BOW_SHOT)
                    }
                }
                b = b.copy(attackTimer = atkTimer)
            }

            world.buildings[i] = b
        }
    }

    private fun updateUnits(dt: Float) {
        val playerBlacksmith = hasConstructedBuilding(BuildingType.BLACKSMITH, Faction.PLAYER)
        val deadUnitIds = HashSet<Int>()
        val deadBuildingIds = HashSet<Int>()

        for (i in world.units.indices) {
            var u = world.units[i]
            if (u.embarkedOnShipId >= 0) {
                val carrier = world.units.firstOrNull { it.id == u.embarkedOnShipId && it.type == UnitType.TRANSPORT_SHIP }
                if (carrier == null) world.units[i] = u.copy(embarkedOnShipId = -1, boardingShipId = -1)
                continue
            }
            if (u.boardingShipId >= 0) {
                val carrier = world.units.firstOrNull {
                    it.id == u.boardingShipId && it.type == UnitType.TRANSPORT_SHIP && it.faction == u.faction
                }
                if (carrier == null) {
                    u = u.copy(boardingShipId = -1, order = OrderType.DEFEND)
                } else {
                    val aboardCount = world.units.count { it.embarkedOnShipId == carrier.id }
                    val distance = hypot(carrier.x - u.x, carrier.y - u.y)
                    if (distance <= 2.1f && aboardCount < 8) {
                        world.units[i] = u.copy(
                            x = carrier.x, y = carrier.y,
                            boardingShipId = -1, embarkedOnShipId = carrier.id,
                            isSelected = false, targetUnitId = -1, targetBuildingId = -1
                        )
                        continue
                    } else if (aboardCount >= 8) {
                        u = u.copy(boardingShipId = -1, order = OrderType.DEFEND)
                    } else {
                        u = moveToward(u, carrier.x, carrier.y, dt)
                        world.units[i] = u
                        continue
                    }
                }
            }
            if (u.hp <= 0f) {
                deadUnitIds.add(u.id)
                continue
            }
            var attackTimer = (u.attackTimer - dt).coerceAtLeast(0f)
            var animPhase = u.animPhase + dt * 6f

            if (u.type == UnitType.WORKER && u.faction == Faction.PLAYER && u.order != OrderType.MOVE) {
                u = stepWorkerEconomy(u, dt)
                world.units[i] = u.copy(animPhase = animPhase, attackTimer = attackTimer)
                continue
            }

            // Resolve active target for combat units
            val atkMul = if (u.faction == Faction.PLAYER && playerBlacksmith) 1.22f else 1.0f
            var targetUnit = if (u.targetUnitId >= 0) world.units.firstOrNull { it.id == u.targetUnitId && it.hp > 0f } else null
            var targetBldg = if (u.targetBuildingId >= 0) world.buildings.firstOrNull { it.id == u.targetBuildingId && it.hp > 0f } else null

            // Auto-acquire nearby enemies for Defend, Chase, Guard, Idle
            if (targetUnit == null && targetBldg == null &&
                (u.order == OrderType.DEFEND || u.order == OrderType.CHASE || u.order == OrderType.GUARD || u.order == OrderType.IDLE || u.order == OrderType.ATTACK)
            ) {
                val aggroRange = when (u.order) {
                    OrderType.CHASE -> 16f
                    OrderType.ATTACK -> 12f
                    OrderType.GUARD -> 7.5f
                    else -> 6.8f
                }
                targetUnit = findNearestEnemyUnit(u, aggroRange)
                if (targetUnit == null && (u.order == OrderType.ATTACK || u.order == OrderType.CHASE)) {
                    targetBldg = findNearestEnemyBuilding(u, 11f)
                }
            }

            if (targetUnit != null) {
                val dist = hypot(targetUnit.x - u.x, targetUnit.y - u.y)
                if (dist <= u.type.range) {
                    u = u.copy(facingLeft = targetUnit.x < u.x)
                    if (attackTimer <= 0f) {
                        attackTimer = u.type.attackCooldown
                        val dmg = u.type.attack * atkMul
                        if (u.type.isRanged) {
                            spawnProjectile(u.x, u.y - 0.3f, targetUnit.x, targetUnit.y, dmg, u.faction, targetUnit.id, -1)
                            onSoundEvent?.invoke(SoundEvent.BOW_SHOT)
                        } else {
                            applyDamageToUnit(targetUnit.id, dmg, deadUnitIds)
                            // Splash damage for War Elephants & Chariots!
                            if (u.type == UnitType.WAR_ELEPHANT || u.type == UnitType.CHARIOT) {
                                world.units.filter {
                                    it.faction != u.faction && it.id != targetUnit.id &&
                                        hypot(it.x - targetUnit.x, it.y - targetUnit.y) < 1.8f
                                }.forEach { splash ->
                                    applyDamageToUnit(splash.id, dmg * 0.45f, deadUnitIds)
                                }
                                spawnParticles(targetUnit.x, targetUnit.y, 4, ParticleKind.DUST, Color.rgb(190, 165, 120))
                            } else {
                                spawnParticles(targetUnit.x, targetUnit.y, 3, ParticleKind.SPARK, Color.rgb(255, 225, 120))
                            }
                            if (isNearCamera(u.x, u.y)) onSoundEvent?.invoke(SoundEvent.SWORD_HIT)
                        }
                    }
                } else {
                    u = moveToward(u, targetUnit.x, targetUnit.y, dt)
                }
            } else if (targetBldg != null) {
                val dist = hypot(targetBldg.centerX - u.x, targetBldg.centerY - u.y) - targetBldg.type.footprint * 0.45f
                if (dist <= u.type.range + 0.3f) {
                    u = u.copy(facingLeft = targetBldg.centerX < u.x)
                    if (attackTimer <= 0f) {
                        attackTimer = u.type.attackCooldown
                        val dmg = u.type.attack * atkMul * if (u.type == UnitType.WAR_ELEPHANT) 1.6f else 1.0f
                        if (u.type.isRanged) {
                            spawnProjectile(u.x, u.y - 0.3f, targetBldg.centerX, targetBldg.centerY, dmg, u.faction, -1, targetBldg.id)
                            onSoundEvent?.invoke(SoundEvent.BOW_SHOT)
                        } else {
                            applyDamageToBuilding(targetBldg.id, dmg, deadBuildingIds)
                            spawnParticles(targetBldg.centerX, targetBldg.centerY, 3, ParticleKind.RUBBLE, Color.rgb(185, 160, 130))
                            if (isNearCamera(u.x, u.y)) onSoundEvent?.invoke(SoundEvent.SWORD_HIT)
                        }
                    }
                } else {
                    u = moveToward(u, targetBldg.centerX, targetBldg.centerY, dt)
                }
            } else {
                // Move to ordered position
                val distToTarget = hypot(u.targetX - u.x, u.targetY - u.y)
                if (distToTarget > 0.35f) {
                    u = moveToward(u, u.targetX, u.targetY, dt)
                } else if (u.order == OrderType.MOVE) {
                    u = u.copy(order = OrderType.DEFEND)
                }
            }

            // Gentle unit separation so armies look crisp instead of overlapping
            val sep = computeSeparation(i, u)
            val nx = (u.x + sep.first * dt).coerceIn(2.2f, world.width - 2.2f)
            val ny = (u.y + sep.second * dt).coerceIn(2.2f, world.height - 2.2f)
            if (isTilePassableFor(nx, ny, u.faction, u.type)) {
                u = u.copy(x = nx, y = ny)
            }

            world.units[i] = u.copy(animPhase = animPhase, attackTimer = attackTimer)
        }

        if (deadUnitIds.isNotEmpty()) {
            world.units.removeAll { it.id in deadUnitIds }
        }
        if (deadBuildingIds.isNotEmpty()) {
            val destroyed = world.buildings.filter { it.id in deadBuildingIds }
            destroyed.forEach { b ->
                spawnParticles(b.centerX, b.centerY, 18, ParticleKind.RUBBLE, Color.rgb(150, 125, 95))
                spawnParticles(b.centerX, b.centerY, 10, ParticleKind.SMOKE, Color.rgb(70, 65, 60))
                if (b.id == selectedBuildingId) selectedBuildingId = -1
                if (b.faction == Faction.ENEMY) {
                    resources += ResourcePool(wood = 60, stone = 45, iron = 25)
                    spawnFloatingText(b.centerX, b.centerY - 0.6f, "+غنیمت!", Color.rgb(246, 214, 123))
                }
            }
            world.buildings.removeAll { it.id in deadBuildingIds }
            onSoundEvent?.invoke(SoundEvent.BUILDING_DESTROY)
        }
    }

    private fun stepWorkerEconomy(u: Unit, dt: Float): Unit {
        var unit = u
        when (unit.workerState) {
            WorkerState.IDLE, WorkerState.SEEK_RESOURCE -> {
                val node = findBestResourceNode(unit.x, unit.y)
                if (node != null) {
                    unit = unit.copy(
                        workerState = WorkerState.MOVING_TO_RESOURCE,
                        targetNodeId = node.id,
                        targetX = node.tileX + 0.5f,
                        targetY = node.tileY + 0.5f,
                        order = OrderType.GATHER
                    )
                }
            }
            WorkerState.MOVING_TO_RESOURCE -> {
                val node = world.resourceNodes.firstOrNull { it.id == unit.targetNodeId }
                if (node == null) {
                    return unit.copy(workerState = WorkerState.SEEK_RESOURCE, targetNodeId = -1)
                }
                val d = hypot(node.tileX + 0.5f - unit.x, node.tileY + 0.5f - unit.y)
                if (d < 1.15f) {
                    return unit.copy(workerState = WorkerState.HARVESTING, harvestTimer = 0f, facingLeft = node.tileX + 0.5f < unit.x)
                }
                unit = moveToward(unit, node.tileX + 0.5f, node.tileY + 0.5f, dt)
            }
            WorkerState.HARVESTING -> {
                val nodeIdx = world.resourceNodes.indexOfFirst { it.id == unit.targetNodeId }
                if (nodeIdx < 0) {
                    return unit.copy(workerState = WorkerState.SEEK_RESOURCE, targetNodeId = -1)
                }
                val node = world.resourceNodes[nodeIdx]
                val t = unit.harvestTimer + dt
                if (t >= 1.6f) {
                    val hasWoodcutter = node.type == ResourceType.WOOD && world.buildings.any {
                        it.faction == Faction.PLAYER && it.type == BuildingType.WOODCUTTER && it.isConstructed &&
                            hypot(it.centerX - node.tileX, it.centerY - node.tileY) < 9f
                    }
                    val harvestAmt = (if (hasWoodcutter) 18 else 12).coerceAtMost(node.amount)
                    val remaining = node.amount - harvestAmt
                    if (remaining <= 0) {
                        world.resourceNodes.removeAt(nodeIdx)
                    } else {
                        world.resourceNodes[nodeIdx] = node.copy(amount = remaining)
                    }
                    spawnParticles(node.tileX + 0.5f, node.tileY + 0.5f, 3, ParticleKind.DUST, Color.rgb(190, 155, 100))
                    return unit.copy(
                        workerState = WorkerState.RETURNING_TO_STORAGE,
                        carryType = node.type,
                        carryAmount = harvestAmt,
                        harvestTimer = 0f,
                        order = OrderType.RETURN_RESOURCE
                    )
                }
                return unit.copy(harvestTimer = t)
            }
            WorkerState.RETURNING_TO_STORAGE -> {
                val storage = world.buildings
                    .filter { it.faction == Faction.PLAYER && it.isConstructed && it.type.isDropOff }
                    .minByOrNull { hypot(it.centerX - unit.x, it.centerY - unit.y) }
                    ?: return unit.copy(workerState = WorkerState.IDLE)

                val d = hypot(storage.centerX - unit.x, storage.centerY - unit.y)
                if (d < storage.type.footprint * 0.65f + 0.8f) {
                    val type = unit.carryType
                    if (type != null && unit.carryAmount > 0) {
                        resources = resources.addResource(type, unit.carryAmount)
                        spawnFloatingText(storage.centerX, storage.centerY - 0.8f, "+${unit.carryAmount} ${type.labelFa}", Color.rgb(246, 214, 123))
                    }
                    return unit.copy(
                        workerState = WorkerState.MOVING_TO_RESOURCE,
                        carryType = null,
                        carryAmount = 0,
                        order = OrderType.GATHER
                    )
                }
                unit = moveToward(unit, storage.centerX, storage.centerY, dt)
            }
        }
        return unit
    }

    private fun findBestResourceNode(x: Float, y: Float): ResourceNode? {
        // Lightly favor lowest resource so economy stays balanced
        val lowest = listOf(
            ResourceType.WOOD to resources.wood,
            ResourceType.STONE to resources.stone,
            ResourceType.IRON to resources.iron,
            ResourceType.FOOD to resources.food
        ).minByOrNull { it.second }?.first

        val nearNodes = world.resourceNodes
            .filter { hypot(it.tileX - x, it.tileY - y) < 28f }
        if (nearNodes.isEmpty()) return world.resourceNodes.minByOrNull { hypot(it.tileX - x, it.tileY - y) }
        return nearNodes.minByOrNull { n ->
            val d = hypot(n.tileX - x, n.tileY - y)
            if (n.type == lowest) d * 0.65f else d
        }
    }

    private fun moveToward(u: Unit, tx: Float, ty: Float, dt: Float): Unit {
        val dx = tx - u.x
        val dy = ty - u.y
        val d = hypot(dx, dy)
        if (d < 0.05f) return u
        val step = (u.type.speed * dt).coerceAtMost(d)
        var nx = (u.x + (dx / d) * step).coerceIn(2.2f, world.width - 2.2f)
        var ny = (u.y + (dy / d) * step).coerceIn(2.2f, world.height - 2.2f)
        if (!isTilePassableFor(nx, ny, u.faction, u.type)) {
            // Simple slide avoidance along X or Y axis
            if (isTilePassableFor(nx, u.y, u.faction, u.type)) ny = u.y
            else if (isTilePassableFor(u.x, ny, u.faction, u.type)) nx = u.x
            else return u.copy(facingLeft = dx < 0)
        }
        // Dust puff behind cavalry & elephants
        if ((u.type == UnitType.CAVALRY || u.type == UnitType.CHARIOT || u.type == UnitType.WAR_ELEPHANT) && rng.nextFloat() < 0.14f) {
            spawnParticles(u.x, u.y + 0.2f, 1, ParticleKind.DUST, Color.rgb(205, 185, 145))
        }
        return u.copy(x = nx, y = ny, facingLeft = dx < 0)
    }

    private fun isTilePassableFor(x: Float, y: Float, faction: Faction, unitType: UnitType): Boolean {
        val tx = x.toInt()
        val ty = y.toInt()
        val tile = world.tileAt(tx, ty)
        if (unitType == UnitType.TRANSPORT_SHIP) {
            return tile == TileType.WATER || tile == TileType.DEEP_WATER
        }
        if (tile == TileType.WATER || tile == TileType.DEEP_WATER) return false
        if (!tile.walkable) return false
        // Check blocking walls & enemy gates
        for (b in world.buildings) {
            if (b.type == BuildingType.WALL && tx == b.tileX && ty == b.tileY) return false
            if (b.type == BuildingType.GATE && b.faction != faction && tx == b.tileX && ty == b.tileY) return false
        }
        return true
    }
    private fun computeSeparation(selfIdx: Int, u: Unit): Pair<Float, Float> {
        var sx = 0f
        var sy = 0f
        var neighbors = 0
        for (j in world.units.indices) {
            if (j == selfIdx) continue
            val o = world.units[j]
            val dx = u.x - o.x
            val dy = u.y - o.y
            if (abs(dx) > 1.0f || abs(dy) > 1.0f) continue
            val d = hypot(dx, dy)
            if (d in 0.01f..0.72f) {
                val force = (0.72f - d) * 2.1f
                sx += (dx / d) * force
                sy += (dy / d) * force
                neighbors++
                if (neighbors >= 5) break
            }
        }
        return sx to sy
    }

    private fun findNearestEnemyUnit(u: Unit, maxRange: Float): Unit? {
        var best: Unit? = null
        var bestD = maxRange
        for (o in world.units) {
            if (o.faction == u.faction || o.faction == Faction.NEUTRAL || o.hp <= 0f) continue
            val d = hypot(o.x - u.x, o.y - u.y)
            if (d < bestD) {
                bestD = d
                best = o
            }
        }
        return best
    }

    private fun findNearestEnemyBuilding(u: Unit, maxRange: Float): Building? {
        var best: Building? = null
        var bestD = maxRange
        for (b in world.buildings) {
            if (b.faction == u.faction || b.faction == Faction.NEUTRAL || b.hp <= 0f) continue
            val d = hypot(b.centerX - u.x, b.centerY - u.y)
            if (d < bestD) {
                bestD = d
                best = b
            }
        }
        return best
    }

    private fun applyDamageToUnit(unitId: Int, dmg: Float, deadSet: MutableSet<Int>) {
        val idx = world.units.indexOfFirst { it.id == unitId }
        if (idx < 0) return
        val target = world.units[idx]
        val newHp = target.hp - dmg
        world.units[idx] = target.copy(hp = newHp)
        spawnParticles(target.x, target.y, 2, ParticleKind.BLOOD, Color.rgb(190, 35, 35))
        if (newHp <= 0f) deadSet.add(target.id)
    }

    private fun applyDamageToBuilding(bldgId: Int, dmg: Float, deadSet: MutableSet<Int>) {
        val idx = world.buildings.indexOfFirst { it.id == bldgId }
        if (idx < 0) return
        val target = world.buildings[idx]
        val newHp = target.hp - dmg
        world.buildings[idx] = target.copy(hp = newHp)
        if (newHp <= 0f) deadSet.add(target.id)
    }

    private fun spawnProjectile(
        sx: Float,
        sy: Float,
        tx: Float,
        ty: Float,
        damage: Float,
        faction: Faction,
        targetUnitId: Int,
        targetBuildingId: Int
    ) {
        if (projectiles.size > 60) return
        projectiles.add(
            Projectile(
                id = nextEntityId++,
                x = sx,
                y = sy,
                startX = sx,
                startY = sy,
                targetX = tx,
                targetY = ty,
                speed = 2.8f,
                damage = damage,
                faction = faction,
                targetUnitId = targetUnitId,
                targetBuildingId = targetBuildingId
            )
        )
    }

    private fun updateProjectiles(dt: Float) {
        val deadUnitIds = HashSet<Int>()
        val deadBldgIds = HashSet<Int>()
        val iter = projectiles.iterator()
        while (iter.hasNext()) {
            val pr = iter.next()
            val np = pr.progress + pr.speed * dt
            if (np >= 1f) {
                if (pr.targetUnitId >= 0) applyDamageToUnit(pr.targetUnitId, pr.damage, deadUnitIds)
                if (pr.targetBuildingId >= 0) applyDamageToBuilding(pr.targetBuildingId, pr.damage, deadBldgIds)
                spawnParticles(pr.targetX, pr.targetY, 2, ParticleKind.SPARK, Color.rgb(245, 220, 140))
                iter.remove()
            } else {
                val arc = sin(np * Math.PI).toFloat() * 1.1f
                val nx = pr.startX + (pr.targetX - pr.startX) * np
                val ny = pr.startY + (pr.targetY - pr.startY) * np - arc
                val idx = projectiles.indexOf(pr)
                if (idx >= 0) {
                    projectiles[idx] = pr.copy(x = nx, y = ny, progress = np)
                }
            }
        }
        if (deadUnitIds.isNotEmpty()) world.units.removeAll { it.id in deadUnitIds }
        if (deadBldgIds.isNotEmpty()) world.buildings.removeAll { it.id in deadBldgIds }
    }

    private fun updateVillages(dt: Float) {
        for (i in world.villages.indices) {
            var v = world.villages[i]
            val nearPlayer = world.units.count {
                it.faction == Faction.PLAYER && it.type != UnitType.WORKER &&
                    hypot(it.x - v.tileX - 1f, it.y - v.tileY - 1f) < 5f
            }
            val nearEnemy = world.units.count {
                it.faction == Faction.ENEMY && hypot(it.x - v.tileX - 1f, it.y - v.tileY - 1f) < 5f
            }
            if (v.owner != Faction.PLAYER && nearPlayer > 0 && nearEnemy == 0) {
                val p = (v.captureProgress + dt * 0.25f * nearPlayer).coerceAtMost(1f)
                v = v.copy(captureProgress = p)
                if (p >= 1f) {
                    v = v.copy(owner = Faction.PLAYER, tributeTimer = 0f)
                    resources += ResourcePool(wood = 110, stone = 80, iron = 45, food = 110)
                    showAlert("«${v.nameFa}» فتح شد! منابع و خراج دریافت کردید.")
                    spawnFloatingText(v.tileX + 1f, v.tileY.toFloat(), "فتح شد!", Color.rgb(246, 214, 123))
                    onSoundEvent?.invoke(SoundEvent.VILLAGE_CAPTURE)
                }
            } else if (v.owner == Faction.PLAYER) {
                val tt = v.tributeTimer + dt
                if (tt >= 11f) {
                    v = v.copy(tributeTimer = 0f)
                    resources += ResourcePool(wood = 12, stone = 8, iron = 4, food = 15)
                    spawnFloatingText(v.tileX + 1f, v.tileY.toFloat(), "+خراج", Color.rgb(246, 214, 123))
                } else {
                    v = v.copy(tributeTimer = tt)
                }
            }
            world.villages[i] = v
        }
    }

    private fun updateAnimals(dt: Float) {
        val initialAnimalCount = world.animals.size
        for (i in 0 until initialAnimalCount) {
            var a = world.animals[i]
            if (a.isTamed) {
                val nearbyFarm = world.buildings.any {
                    it.faction == a.ownerFaction && it.type == BuildingType.FARM && it.isConstructed &&
                        hypot(it.centerX - a.x, it.centerY - a.y) <= 12f
                }
                var timer = a.productionTimer
                var breeding = a.breedingTimer
                if (a.ownerFaction == Faction.PLAYER && nearbyFarm) {
                    timer += dt
                    if (timer >= 20f) {
                        timer -= 20f
                        val foodGain = if (a.kind == 5) 4 else 2
                        resources = resources.addResource(ResourceType.FOOD, foodGain)
                        spawnFloatingText(a.x, a.y - 0.7f, "+$foodGain غذا", Color.rgb(145, 220, 135))
                    }

                    // A settled pair of the same species can produce a new animal.
                    // Only the lower-ID parent starts the pair timer, preventing duplicate births.
                    val mate = world.animals.firstOrNull { other ->
                        other.id > a.id && other.isTamed && other.kind == a.kind &&
                            other.ownerFaction == a.ownerFaction &&
                            hypot(other.x - a.x, other.y - a.y) <= 4.5f &&
                            world.buildings.any { farm ->
                                farm.faction == a.ownerFaction && farm.type == BuildingType.FARM &&
                                    farm.isConstructed && hypot(farm.centerX - other.x, farm.centerY - other.y) <= 12f
                            }
                    }
                    if (mate != null && world.animals.count { it.isTamed && it.ownerFaction == a.ownerFaction } < 30) {
                        breeding = (breeding + dt).coerceAtMost(90f)
                        if (breeding >= 90f) {
                            val bx = (a.x + (rng.nextFloat() - 0.5f) * 2.4f).coerceIn(3f, world.width - 3f)
                            val by = (a.y + (rng.nextFloat() - 0.5f) * 2.4f).coerceIn(3f, world.height - 3f)
                            val safeX = if (world.tileAt(bx.toInt(), by.toInt()).walkable) bx else a.x
                            val safeY = if (world.tileAt(bx.toInt(), by.toInt()).walkable) by else a.y
                            world.animals.add(WildAnimal(
                                id = nextEntityId++, kind = a.kind,
                                x = safeX, y = safeY, targetX = safeX, targetY = safeY,
                                isTamed = true, ownerFaction = a.ownerFaction
                            ))
                            breeding = 0f
                            spawnFloatingText(a.x, a.y - 1.1f, "تولد دام جدید", Color.rgb(175, 235, 155))
                            spawnParticles(safeX, safeY, 8, ParticleKind.SPARK, Color.rgb(150, 225, 125))
                        }
                    } else {
                        breeding = 0f
                    }
                } else {
                    breeding = 0f
                }
                world.animals[i] = a.copy(
                    productionTimer = timer,
                    breedingTimer = breeding,
                    animPhase = a.animPhase + dt * 2.2f
                )
                continue
            }
            // Wildlife reacts to nearby people instead of wandering through the settlement.
            var nearbyThreat: Unit? = null
            var nearestThreatDistance = 4.2f
            for (candidate in world.units) {
                if (candidate.faction != Faction.PLAYER) continue
                val threatDistance = hypot(candidate.x - a.x, candidate.y - a.y)
                if (threatDistance < nearestThreatDistance) {
                    nearestThreatDistance = threatDistance
                    nearbyThreat = candidate
                }
            }
            val threat = nearbyThreat
            if (threat != null && a.kind != 3) {
                val awayX = a.x - threat.x
                val awayY = a.y - threat.y
                val length = hypot(awayX, awayY).coerceAtLeast(0.1f)
                a = a.copy(targetX = (a.x + awayX / length * 7f).coerceIn(3f, world.width - 3f),
                    targetY = (a.y + awayY / length * 7f).coerceIn(3f, world.height - 3f), waitTimer = 0f)
            }
            if (a.waitTimer > 0f) {
                world.animals[i] = a.copy(waitTimer = (a.waitTimer - dt).coerceAtLeast(0f))
                continue
            }
            val dx = a.targetX - a.x
            val dy = a.targetY - a.y
            val d = hypot(dx, dy)
            if (d < 0.3f) {
                val tx = (a.x + (rng.nextFloat() - 0.5f) * 10f).coerceIn(4f, world.width - 4f)
                val ty = (a.y + (rng.nextFloat() - 0.5f) * 10f).coerceIn(4f, world.height - 4f)
                world.animals[i] = a.copy(
                    targetX = if (world.tileAt(tx.toInt(), ty.toInt()).walkable) tx else a.x,
                    targetY = if (world.tileAt(tx.toInt(), ty.toInt()).walkable) ty else a.y,
                    waitTimer = 1.5f + rng.nextFloat() * 3f
                )
            } else {
                val animalSpeed = when (a.kind) { 3 -> 1.15f; 5 -> 0.52f; 2 -> 0.95f; else -> 0.78f }
                val step = animalSpeed * dt
                world.animals[i] = a.copy(
                    x = a.x + (dx / d) * step,
                    y = a.y + (dy / d) * step,
                    facingLeft = dx < 0,
                    animPhase = a.animPhase + dt * (if (a.kind == 3 || a.kind == 2) 6.2f else 3.8f)
                )
            }
        }
    }

    private fun updateEnemyAI(dt: Float) {
        val enemyPalace = world.buildings.firstOrNull { it.faction == Faction.ENEMY && it.type == BuildingType.PALACE }
            ?: return
        val enemyEra = enemyPalace.era

        // Independent enemy economy trickle
        enemyResources += ResourcePool(wood = 0, stone = 0, iron = 0, food = 0)
        enemyTrainTimer -= dt
        val enemyCount = world.units.count { it.faction == Faction.ENEMY }
        if (enemyTrainTimer <= 0f && enemyCount < MAX_ENEMY_UNITS) {
            enemyTrainTimer = (20f - raidWave * 1.2f).coerceAtLeast(10f)
            val roll = rng.nextFloat()
            val ut = when {
                raidWave >= 2 && roll < 0.14f -> when (enemyEra) {
                    HistoricalEra.SASSANID -> UnitType.WAR_ELEPHANT
                    HistoricalEra.ACHAEMENID -> UnitType.CHARIOT
                    else -> UnitType.CAVALRY
                }
                raidWave >= 1 && roll < 0.34f -> UnitType.ARMORED
                roll < 0.55f -> UnitType.ARCHER
                roll < 0.78f -> UnitType.SWORDSMAN
                else -> UnitType.SPEARMAN
            }
            val bar = world.buildings.firstOrNull { it.faction == Faction.ENEMY && it.type == BuildingType.BARRACKS } ?: enemyPalace
            val sx = (bar.centerX + (rng.nextFloat() - 0.5f) * 3f).coerceIn(3f, world.width - 4f)
            val sy = (bar.centerY + 2.2f).coerceIn(3f, world.height - 4f)
            world.units.add(
                Unit(
                    id = nextEntityId++,
                    type = ut,
                    faction = Faction.ENEMY,
                    x = sx,
                    y = sy,
                    hp = ut.maxHp * 0.9f,
                    maxHp = ut.maxHp * 0.9f,
                    era = enemyEra,
                    order = OrderType.DEFEND,
                    targetX = sx,
                    targetY = sy
                )
            )
        }

        // Timed raid wave against player estate
        nextRaidTimer -= dt
        if (nextRaidTimer <= 0f) {
            raidWave++
            nextRaidTimer = 95f
            val playerTarget = world.buildings.firstOrNull { it.faction == Faction.PLAYER && it.type == BuildingType.PALACE }
                ?: world.buildings.firstOrNull { it.faction == Faction.PLAYER }
                ?: return

            val defenders = world.units.indices.filter { world.units[it].faction == Faction.ENEMY }
            val sendCount = (2 + raidWave).coerceAtMost((defenders.size - 2).coerceAtLeast(1))
            defenders.take(sendCount).forEach { idx ->
                val u = world.units[idx]
                world.units[idx] = u.copy(
                    order = OrderType.ATTACK,
                    targetX = playerTarget.centerX + (rng.nextFloat() - 0.5f) * 3f,
                    targetY = playerTarget.centerY + (rng.nextFloat() - 0.5f) * 3f,
                    targetBuildingId = playerTarget.id
                )
            }
            showAlert("هشدار! سپاه دشمن (موج $raidWave) به سوی قلمرو شما حرکت کرد!")
            onSoundEvent?.invoke(SoundEvent.RAID_HORN)
        }
    }

    private fun updateFogOfWar() {
        // Demote visible (2) -> explored (1)
        val fog = world.fog
        for (i in fog.indices) {
            if (fog[i].toInt() == 2) fog[i] = 1
        }
        // Reveal around player buildings
        for (b in world.buildings) {
            if (b.faction == Faction.PLAYER) revealCircle(b.centerX, b.centerY, b.type.visionRange)
        }
        // Reveal around player units
        for (u in world.units) {
            if (u.faction == Faction.PLAYER) revealCircle(u.x, u.y, u.type.visionRange)
        }
        // Reveal captured villages
        for (v in world.villages) {
            if (v.owner == Faction.PLAYER) revealCircle(v.tileX + 1f, v.tileY + 1f, 9f)
        }
        var explored = 0
        for (i in fog.indices) {
            if (fog[i].toInt() > 0) explored++
        }
        exploredPercentCache = (explored * 100) / fog.size
    }

    private fun revealCircle(cx: Float, cy: Float, radius: Float) {
        val r2 = radius * radius
        val minX = (cx - radius).toInt().coerceAtLeast(0)
        val maxX = (cx + radius).toInt().coerceAtMost(world.width - 1)
        val minY = (cy - radius).toInt().coerceAtLeast(0)
        val maxY = (cy + radius).toInt().coerceAtMost(world.height - 1)
        for (y in minY..maxY) {
            val dy = y - cy
            val row = y * world.width
            for (x in minX..maxX) {
                val dx = x - cx
                if (dx * dx + dy * dy <= r2) {
                    world.fog[row + x] = 2
                }
            }
        }
    }

    private fun spawnParticles(x: Float, y: Float, count: Int, kind: ParticleKind, colorInt: Int) {
        repeat(count) {
            if (particles.size >= MAX_PARTICLES) return
            val ang = rng.nextFloat() * 6.28f
            val spd = 0.6f + rng.nextFloat() * 1.8f
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = cos(ang) * spd * 0.5f,
                    vy = if (kind == ParticleKind.SMOKE || kind == ParticleKind.FIRE || kind == ParticleKind.GOLD_PLUS) -0.9f - rng.nextFloat() * 0.7f else sin(ang) * spd * 0.5f,
                    life = 0.6f + rng.nextFloat() * 0.6f,
                    maxLife = 1.1f,
                    size = if (kind == ParticleKind.SMOKE) 6f else 3.5f,
                    colorInt = colorInt,
                    kind = kind
                )
            )
        }
    }

    private fun spawnFloatingText(x: Float, y: Float, text: String, colorInt: Int) {
        if (floatingTexts.size > 28) floatingTexts.removeAt(0)
        floatingTexts.add(FloatingText(x, y, text, colorInt, 1.4f, 1.4f))
    }

    private fun updateParticlesAndText(dt: Float) {
        val pIter = projectiles
        val partIter = particles.iterator()
        while (partIter.hasNext()) {
            val p = partIter.next()
            val nl = p.life - dt
            if (nl <= 0f) {
                partIter.remove()
            } else {
                val idx = particles.indexOf(p)
                if (idx >= 0) {
                    particles[idx] = p.copy(x = p.x + p.vx * dt, y = p.y + p.vy * dt, life = nl)
                }
            }
        }
        val tIter = floatingTexts.iterator()
        while (tIter.hasNext()) {
            val t = tIter.next()
            val nl = t.life - dt
            if (nl <= 0f) {
                tIter.remove()
            } else {
                val idx = floatingTexts.indexOf(t)
                if (idx >= 0) {
                    floatingTexts[idx] = t.copy(y = t.y - dt * 0.7f, life = nl)
                }
            }
        }
    }

    private fun isNearCamera(x: Float, y: Float): Boolean =
        hypot(x - cameraX, y - cameraY) < 22f

    fun buildHudSnapshot(fps: Int = 60): GameHudState {
        val selectedB = world.buildings.firstOrNull { it.id == selectedBuildingId }
        val selectedU = world.units.filter { it.faction == Faction.PLAYER && it.isSelected }
        val workers = world.units.count { it.faction == Faction.PLAYER && it.type == UnitType.WORKER }
        val army = world.units.count { it.faction == Faction.PLAYER && it.type != UnitType.WORKER }
        val enemies = world.units.count { it.faction == Faction.ENEMY }
        val enemyB = world.buildings.count { it.faction == Faction.ENEMY }
        val capturedV = world.villages.count { it.owner == Faction.PLAYER }

        return GameHudState(
            era = era,
            resources = resources,
            population = workers + army,
            popCap = getPopCap(),
            workerCount = workers,
            armyCount = army,
            enemyUnitCount = enemies,
            enemyBuildingCount = enemyB,
            dayNumber = dayNumber,
            timeOfDay = timeOfDay,
            isPaused = isPaused,
            placementBuilding = placementBuilding,
            activeOrderMode = activeOrderMode,
            selectedBuilding = selectedB,
            selectedUnits = selectedU,
            capturedVillages = capturedV,
            totalVillages = world.villages.size,
            exploredPercent = exploredPercentCache,
            statusMessageFa = statusMessageFa,
            outcome = outcome,
            nextRaidSeconds = nextRaidTimer.toInt().coerceAtLeast(0),
            hasBlacksmith = hasConstructedBuilding(BuildingType.BLACKSMITH),
            fpsEstimate = fps,
            speedMultiplier = speedMultiplier,
            activeAlertFa = alertFa
        )
    }
}
