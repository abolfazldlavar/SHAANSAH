package com.example.game.model

data class Building(
    val id: Int,
    val type: BuildingType,
    val faction: Faction,
    val tileX: Int,
    val tileY: Int,
    val hp: Float,
    val maxHp: Float,
    val level: Int = 1,
    val buildProgress: Float = 1f, // 0..1 (<1 = under construction)
    val attackTimer: Float = 0f,
    val productionTimer: Float = 0f,
    val era: HistoricalEra = HistoricalEra.ACHAEMENID
) {
    val isConstructed: Boolean get() = buildProgress >= 1f
    val centerX: Float get() = tileX + type.footprint / 2f
    val centerY: Float get() = tileY + type.footprint / 2f
    val canUpgrade: Boolean get() = isConstructed && level < 20
}

data class Unit(
    val id: Int,
    val type: UnitType,
    val faction: Faction,
    val x: Float,
    val y: Float,
    val hp: Float,
    val maxHp: Float,
    val era: HistoricalEra = HistoricalEra.ACHAEMENID,
    val order: OrderType = OrderType.IDLE,
    val targetX: Float = x,
    val targetY: Float = y,
    val targetUnitId: Int = -1,
    val targetBuildingId: Int = -1,
    val guardBuildingId: Int = -1,
    val facingLeft: Boolean = false,
    val animPhase: Float = 0f,
    val attackTimer: Float = 0f,
    // Worker economy fields
    val workerState: WorkerState = WorkerState.IDLE,
    val targetNodeId: Int = -1,
    val carryType: ResourceType? = null,
    val carryAmount: Int = 0,
    val harvestTimer: Float = 0f,
    val isSelected: Boolean = false,
    val appearanceId: Int = -1,
    val targetAnimalId: Int = -1
)

data class ResourceNode(
    val id: Int,
    val type: ResourceType,
    val tileX: Int,
    val tileY: Int,
    val amount: Int,
    val maxAmount: Int,
    val variant: Int = 0
)

data class NeutralVillage(
    val id: Int,
    val nameFa: String,
    val tileX: Int,
    val tileY: Int,
    val owner: Faction = Faction.NEUTRAL,
    val captureProgress: Float = 0f, // 0..1
    val tributeTimer: Float = 0f
)

data class WildAnimal(
    val id: Int,
    val kind: Int, // 0 = gazelle, 1 = camel
    val x: Float,
    val y: Float,
    val targetX: Float,
    val targetY: Float,
    val waitTimer: Float = 0f,
    val facingLeft: Boolean = false,
    val animPhase: Float = 0f,
    val hp: Float = 36f,
    val maxHp: Float = 36f,
    val isTamed: Boolean = false,
    val ownerFaction: Faction = Faction.NEUTRAL,
    val attackTimer: Float = 0f,
    val yieldTimer: Float = 0f
)

data class Projectile(
    val id: Int,
    val x: Float,
    val y: Float,
    val startX: Float,
    val startY: Float,
    val targetX: Float,
    val targetY: Float,
    val progress: Float = 0f,
    val speed: Float = 2.6f,
    val damage: Float,
    val faction: Faction,
    val targetUnitId: Int = -1,
    val targetBuildingId: Int = -1
)

enum class ParticleKind {
    SPARK,
    BLOOD,
    SMOKE,
    FIRE,
    DUST,
    RUBBLE,
    GOLD_PLUS
}

data class Particle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val life: Float,
    val maxLife: Float,
    val size: Float,
    val colorInt: Int,
    val kind: ParticleKind
)

data class FloatingText(
    val x: Float,
    val y: Float,
    val text: String,
    val colorInt: Int,
    val life: Float,
    val maxLife: Float
)

data class WorldChunk(
    val cx: Int,
    val cy: Int,
    val size: Int
)

/**
 * Lightweight immutable UI snapshot pushed to Compose HUD at ~10 Hz (while Canvas renders at 60 fps).
 */
data class GameHudState(
    val era: HistoricalEra = HistoricalEra.ACHAEMENID,
    val resources: ResourcePool = ResourcePool(280, 180, 60, 220),
    val goldCoins: Int = 500,
    val weaponTier: Int = 0,
    val population: Int = 5,
    val popCap: Int = 10,
    val workerCount: Int = 3,
    val armyCount: Int = 2,
    val enemyUnitCount: Int = 0,
    val enemyBuildingCount: Int = 0,
    val dayNumber: Int = 1,
    val timeOfDay: Float = 0.25f, // 0=midnight, 0.25=dawn, 0.5=noon, 0.78=sunset
    val isPaused: Boolean = false,
    val placementBuilding: BuildingType? = null,
    val placementCityBuilding: CityBuildingType? = null,
    val activeOrderMode: OrderType? = null,
    val selectedBuilding: Building? = null,
    val selectedUnits: List<Unit> = emptyList(),
    val capturedVillages: Int = 0,
    val totalVillages: Int = 3,
    val exploredPercent: Int = 0,
    val statusMessageFa: String? = null,
    val outcome: GameOutcome = GameOutcome.ONGOING,
    val nextRaidSeconds: Int = 90,
    val hasBlacksmith: Boolean = false,
    val fpsEstimate: Int = 60,
    val speedMultiplier: Int = 1,
    val activeAlertFa: String? = null,
    val palaceLevel: Int = 1,
    val hasMainPalace: Boolean = false,
    val selectedBuildingCanUpgrade: Boolean = false,
    val castleUpgradeBlockedBuildings: Int = 0
)
