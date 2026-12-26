package com.example

import com.example.data.GameStateSerializer
import com.example.game.engine.GameSimulation
import com.example.game.model.Building
import com.example.game.model.BuildingType
import com.example.game.model.CharacterStyle
import com.example.game.model.CityBuildingType
import com.example.game.model.CityIncident
import com.example.game.model.CityIncidentType
import com.example.game.model.CivilianProfession
import com.example.game.model.Faction
import com.example.game.model.GameMode
import com.example.game.model.HistoricalEra
import com.example.game.model.ResourcePool
import com.example.game.model.StoreGrant
import com.example.game.model.UnitType
import com.example.game.model.WildAnimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GameModeSimulationTest {

    @Test
    fun sandboxRemovesEnemyAndKeepsStyledPlayerRuler() {
        val simulation = GameSimulation()
        simulation.resetNewGame(
            HistoricalEra.ACHAEMENID,
            seed = 1234L,
            mode = GameMode.SANDBOX,
            style = CharacterStyle.EMERALD
        )

        assertFalse(simulation.world.buildings.any { it.faction == Faction.ENEMY })
        assertFalse(simulation.world.units.any { it.faction == Faction.ENEMY })
        val ruler = simulation.world.units.first { it.guardBuildingId == GameSimulation.PLAYER_LORD_MARKER }
        assertEquals(CharacterStyle.EMERALD.ordinal, ruler.appearanceId)
        assertEquals(UnitType.ARMORED, ruler.type)
    }

    @Test
    fun conquestSpawnsEnemyLord() {
        val simulation = GameSimulation()
        simulation.resetNewGame(HistoricalEra.SASSANID, seed = 5678L, mode = GameMode.CONQUEST)
        simulation.step(0.05f)

        assertTrue(simulation.world.buildings.any {
            it.faction == Faction.ENEMY && it.type == BuildingType.PALACE
        })
        assertTrue(simulation.world.units.any {
            it.guardBuildingId == GameSimulation.ENEMY_LORD_MARKER
        })
    }

    @Test
    fun selectedWorkerCanTameNearbyLivestockAndSaveIt() {
        val simulation = GameSimulation()
        val workerIndex = simulation.world.units.indexOfFirst { it.faction == Faction.PLAYER && it.type == UnitType.WORKER }
        val animalIndex = 0
        assertTrue(workerIndex >= 0 && simulation.world.animals.isNotEmpty())
        val worker = simulation.world.units[workerIndex]
        val animal = simulation.world.animals[animalIndex].copy(kind = 1)
        simulation.world.animals[animalIndex] = animal
        simulation.world.units[workerIndex] = worker.copy(x = animal.x - 1f, y = animal.y, isSelected = true)
        simulation.resources = simulation.resources.copy(food = 100)
        simulation.handleWorldTap(animal.x, animal.y)
        assertTrue(simulation.world.animals.first { it.id == animal.id }.isTamed)
        assertEquals(Faction.PLAYER, simulation.world.animals.first { it.id == animal.id }.ownerFaction)
        assertEquals(85, simulation.resources.food)

        val restored = GameSimulation()
        assertTrue(GameStateSerializer.deserializeInto(GameStateSerializer.serialize(simulation), restored))
        assertTrue(restored.world.animals.first { it.id == animal.id }.isTamed)
    }

    @Test
    fun selectedSoldierReceivesHuntTargetAndPredatorCanDamageUnits() {
        val simulation = GameSimulation()
        val soldierIndex = simulation.world.units.indexOfFirst { it.faction == Faction.PLAYER && it.type == UnitType.ARMORED }
        assertTrue(soldierIndex >= 0)
        val prey = simulation.world.animals.first { !it.isTamed }
        val soldier = simulation.world.units[soldierIndex]
        simulation.world.units[soldierIndex] = soldier.copy(x = prey.x - 1f, y = prey.y, isSelected = true)
        simulation.handleWorldTap(prey.x, prey.y)
        assertEquals(prey.id, simulation.world.units.first { it.id == soldier.id }.targetAnimalId)

        val victimIndex = simulation.world.units.indexOfFirst { it.faction == Faction.PLAYER && it.type == UnitType.WORKER }
        val victim = simulation.world.units[victimIndex]
        simulation.world.units[victimIndex] = victim.copy(x = 40f, y = 40f, hp = 55f)
        simulation.world.animals.add(WildAnimal(
            id = 99001, kind = 13, x = 40.2f, y = 40f, targetX = 40.2f, targetY = 40f
        ))
        repeat(30) { simulation.step(0.08f) }
        assertTrue(simulation.world.units.first { it.id == victim.id }.hp < 55f)
    }

    @Test
    fun tamedDogGuardsAgainstNearbyPredatorsWithoutProducingFood() {
        val simulation = GameSimulation()
        val dogIndex = simulation.world.animals.indexOfFirst { it.kind == 8 }
        assertTrue(dogIndex >= 0)
        val dog = simulation.world.animals[dogIndex].copy(
            x = 40f, y = 40f, isTamed = true, ownerFaction = Faction.PLAYER,
            hp = 36f, maxHp = 36f, yieldTimer = 23.9f
        )
        simulation.world.animals[dogIndex] = dog
        simulation.world.animals.add(WildAnimal(
            id = 99002, kind = 13, x = 41.1f, y = 40f, targetX = 41.1f, targetY = 40f,
            hp = 30f, maxHp = 30f
        ))
        val foodBefore = simulation.resources.food
        repeat(30) { simulation.step(0.08f) }
        assertTrue(simulation.resources.food == foodBefore)
        assertTrue(simulation.world.animals.none { it.id == 99002 } ||
            simulation.world.animals.first { it.id == 99002 }.hp < 30f)
    }

    @Test
    fun advancedBuildingsStayLockedUntilRequiredCastleTier() {
        val simulation = GameSimulation()
        assertEquals(1, simulation.playerPalaceLevel())
        assertFalse(simulation.isBuildingUnlocked(BuildingType.MILL))
        assertFalse(simulation.isBuildingUnlocked(BuildingType.BLACKSMITH))
        val resourcesBefore = simulation.resources
        assertFalse(simulation.placeBuilding(BuildingType.MILL, 12, 12))
        assertFalse(simulation.placeBuilding(BuildingType.PALACE, 12, 12))
        assertEquals(resourcesBefore, simulation.resources)

        val palaceIndex = simulation.world.buildings.indexOfFirst {
            it.faction == Faction.PLAYER && it.type == BuildingType.PALACE
        }
        assertTrue(palaceIndex >= 0)
        simulation.world.buildings[palaceIndex] = simulation.world.buildings[palaceIndex].copy(level = 2)
        assertTrue(simulation.isBuildingUnlocked(BuildingType.MILL))
        assertFalse(simulation.isBuildingUnlocked(BuildingType.BLACKSMITH))
        simulation.world.buildings[palaceIndex] = simulation.world.buildings[palaceIndex].copy(level = 7)
        assertFalse(simulation.isBuildingUnlocked(BuildingType.BLACKSMITH))
        simulation.world.buildings[palaceIndex] = simulation.world.buildings[palaceIndex].copy(level = 8)
        assertTrue(simulation.isBuildingUnlocked(BuildingType.BLACKSMITH))
    }

    @Test
    fun palaceCannotAdvanceUntilEveryOwnedBuildingMatchesItsCurrentLevel() {
        val simulation = GameSimulation()
        simulation.resources = ResourcePool(wood = 10000, stone = 10000, iron = 10000, food = 10000)
        simulation.world.buildings.removeAll { it.faction == Faction.PLAYER && it.type != BuildingType.PALACE }
        simulation.world.buildings.add(
            Building(
                id = 91000,
                type = BuildingType.HOUSE,
                faction = Faction.PLAYER,
                tileX = 12,
                tileY = 12,
                hp = BuildingType.HOUSE.maxHp.toFloat(),
                maxHp = BuildingType.HOUSE.maxHp.toFloat(),
                level = 1,
                buildProgress = 1f
            )
        )
        val palace = simulation.playerPalace() ?: throw AssertionError("Player palace missing")
        val resourcesBeforePalaceUpgrade = simulation.resources
        val palaceCost = BuildingType.PALACE.upgradeCost(1)
        val palaceGoldCost = BuildingType.PALACE.goldUpgradeCost(1)
        val goldBeforePalaceUpgrade = simulation.goldCoins
        val palaceReward = simulation.castleUpgradeReward(2)
        simulation.selectedBuildingId = palace.id
        assertTrue(simulation.upgradeSelectedBuilding())
        assertEquals(resourcesBeforePalaceUpgrade.wood - palaceCost.wood + palaceReward.wood, simulation.resources.wood)
        assertEquals(resourcesBeforePalaceUpgrade.stone - palaceCost.stone + palaceReward.stone, simulation.resources.stone)
        assertEquals(resourcesBeforePalaceUpgrade.iron - palaceCost.iron + palaceReward.iron, simulation.resources.iron)
        assertEquals(resourcesBeforePalaceUpgrade.food - palaceCost.food + palaceReward.food, simulation.resources.food)
        assertEquals(goldBeforePalaceUpgrade - palaceGoldCost + 300, simulation.goldCoins)
        assertEquals(2, simulation.playerPalaceLevel())
        assertEquals(1, simulation.castleUpgradeBlockedBuildings())

        simulation.selectedBuildingId = palace.id
        assertFalse(simulation.upgradeSelectedBuilding())
        simulation.selectedBuildingId = 91000
        assertTrue(simulation.upgradeSelectedBuilding())
        assertEquals(0, simulation.castleUpgradeBlockedBuildings())

        simulation.selectedBuildingId = palace.id
        assertTrue(simulation.upgradeSelectedBuilding())
        assertEquals(3, simulation.playerPalaceLevel())
        val restored = GameSimulation()
        assertTrue(GameStateSerializer.deserializeInto(GameStateSerializer.serialize(simulation), restored))
        assertEquals(3, restored.playerPalaceLevel())
        assertEquals(2, restored.world.buildings.first { it.id == 91000 }.level)
    }

    @Test
    fun buildingProgressionSupportsTwentyLevelsAndScalingCostsAndRewards() {
        val levelNineteen = Building(
            id = 92001, type = BuildingType.HOUSE, faction = Faction.PLAYER,
            tileX = 8, tileY = 8, hp = 100f, maxHp = 100f, level = 19
        )
        val levelTwenty = levelNineteen.copy(level = 20)
        assertTrue(levelNineteen.canUpgrade)
        assertFalse(levelTwenty.canUpgrade)
        val earlyCost = BuildingType.HOUSE.upgradeCost(1)
        val lateCost = BuildingType.HOUSE.upgradeCost(19)
        assertTrue(lateCost.wood > earlyCost.wood)
        assertTrue(lateCost.food > earlyCost.food)

        val simulation = GameSimulation()
        val reward = simulation.castleUpgradeReward(20)
        assertEquals(650, reward.wood)
        assertEquals(550, reward.stone)
        assertEquals(200, reward.iron)
        assertEquals(1020, reward.food)

        simulation.world.buildings.add(levelTwenty)
        val restored = GameSimulation()
        assertTrue(GameStateSerializer.deserializeInto(GameStateSerializer.serialize(simulation), restored))
        assertEquals(20, restored.world.buildings.first { it.id == 92001 }.level)
    }

    @Test
    fun castleUpgradeRequiresGoldInAdditionToResources() {
        val simulation = GameSimulation()
        simulation.resources = ResourcePool(wood = 100000, stone = 100000, iron = 100000, food = 100000)
        simulation.world.buildings.removeAll { it.faction == Faction.PLAYER && it.type != BuildingType.PALACE }
        val palaceIndex = simulation.world.buildings.indexOfFirst { it.faction == Faction.PLAYER && it.type == BuildingType.PALACE }
        val palace = simulation.world.buildings[palaceIndex].copy(level = 19)
        simulation.world.buildings[palaceIndex] = palace
        simulation.selectedBuildingId = palace.id
        val coinsBefore = simulation.goldCoins
        assertFalse(simulation.upgradeSelectedBuilding())
        assertEquals(coinsBefore, simulation.goldCoins)
        assertEquals(19, simulation.playerPalaceLevel())
    }

    @Test
    fun goldIsEarnedDailyAndVerifiedStorePurchasesAreIdempotentAcrossSaves() {
        val simulation = GameSimulation()
        val goldAtStart = simulation.goldCoins
        simulation.timeOfDay = 0.9999f
        simulation.step(0.08f)
        assertTrue(simulation.goldCoins > goldAtStart)

        val grant = StoreGrant(
            purchaseId = "verified-order-001",
            gold = 1200, wood = 500, stone = 400, iron = 180, food = 600,
            swordsmen = 3, archers = 2, weaponLevels = 1
        )
        val before = simulation.goldCoins
        assertTrue(simulation.applyVerifiedStoreGrant(grant))
        assertEquals(before + 1200, simulation.goldCoins)
        assertEquals(1, simulation.weaponTier)
        assertFalse(simulation.applyVerifiedStoreGrant(grant))
        assertEquals(before + 1200, simulation.goldCoins)
        val restored = GameSimulation()
        assertTrue(GameStateSerializer.deserializeInto(GameStateSerializer.serialize(simulation), restored))
        assertEquals(simulation.goldCoins, restored.goldCoins)
        assertEquals(1, restored.weaponTier)
        assertFalse(restored.applyVerifiedStoreGrant(grant))
    }


    @Test
    fun civicQuarterGeneratesResidentsAndServicesAndPersistsTheirState() {
        val simulation = GameSimulation()
        assertEquals(10, simulation.world.cityStructures.size)
        assertTrue(simulation.world.cityCitizens.size >= 24)
        assertTrue(simulation.world.cityCitizens.any { it.profession == CivilianProfession.THIEF })
        assertTrue(simulation.world.cityCitizens.any { it.kind.name == "WOMAN" })
        assertTrue(simulation.world.cityCitizens.any { it.kind.name == "CHILD" })

        val thief = simulation.world.cityCitizens.first { it.profession == CivilianProfession.THIEF }
        simulation.world.cityIncidents.add(CityIncident(
            id = 88001, type = CityIncidentType.THEFT, x = thief.x, y = thief.y,
            targetCitizenId = thief.id
        ))
        simulation.world.cityIncidents.add(CityIncident(
            id = 88002, type = CityIncidentType.FIRE, x = 30f, y = 74f
        ))
        simulation.step(0.08f)

        assertTrue(simulation.world.cityIncidents.first { it.id == 88001 }.isResolved)
        assertTrue(simulation.world.cityIncidents.first { it.id == 88002 }.isResolved)
        assertTrue(simulation.world.cityCitizens.first { it.id == thief.id }.isDetained)

        val restored = GameSimulation()
        assertTrue(GameStateSerializer.deserializeInto(GameStateSerializer.serialize(simulation), restored))
        assertEquals(simulation.world.cityStructures.size, restored.world.cityStructures.size)
        assertEquals(simulation.world.cityCitizens.size, restored.world.cityCitizens.size)
        assertEquals(simulation.world.cityIncidents.size, restored.world.cityIncidents.size)
        assertEquals(simulation.world.cityWater, restored.world.cityWater)
    }


    @Test
    fun civicBuildingsRequireResourcesAndGoldAndAreSaved() {
        val simulation = GameSimulation()
        simulation.resources = ResourcePool(wood = 5000, stone = 5000, iron = 5000, food = 5000)
        val beforeGold = simulation.goldCoins
        simulation.world.fog.fill(2)
        val site = (5 until 90).flatMap { y -> (5 until 90).map { x -> x to y } }
            .first { (x, y) ->
                (y until y + 2).all { ty -> (x until x + 2).all { tx -> simulation.world.tileAt(tx, ty).buildable } } &&
                    simulation.world.cityStructures.none { x < it.tileX + 2 && x + 2 > it.tileX && y < it.tileY + 2 && y + 2 > it.tileY } &&
                    simulation.world.buildings.none { x < it.tileX + it.type.footprint && x + 2 > it.tileX && y < it.tileY + it.type.footprint && y + 2 > it.tileY } &&
                    simulation.world.resourceNodes.none { it.tileX in x until x + 2 && it.tileY in y until y + 2 }
            }
        assertTrue(simulation.buildCityStructure(CityBuildingType.WATER_CISTERN, site.first, site.second))
        assertEquals(beforeGold - 20, simulation.goldCoins)
        assertTrue(simulation.world.cityStructures.any {
            it.type == CityBuildingType.WATER_CISTERN && it.tileX == site.first && it.tileY == site.second
        })
        assertFalse(simulation.buildCityStructure(CityBuildingType.WATER_CISTERN, site.first, site.second))

        val restored = GameSimulation()
        assertTrue(GameStateSerializer.deserializeInto(GameStateSerializer.serialize(simulation), restored))
        assertTrue(restored.world.cityStructures.any {
            it.type == CityBuildingType.WATER_CISTERN && it.tileX == site.first && it.tileY == site.second
        })
    }

    @Test
    fun campaignStageChangesRaidPressureAndSurvivesSaveLoad() {
        val simulation = GameSimulation()
        simulation.resetNewGame(
            HistoricalEra.ACHAEMENID,
            seed = 9012L,
            mode = GameMode.CAMPAIGN,
            style = CharacterStyle.ROYAL_BLUE,
            stage = 5
        )
        assertTrue(simulation.nextRaidTimer < 85f)

        val saved = GameStateSerializer.serialize(simulation)
        val restored = GameSimulation()
        assertTrue(GameStateSerializer.deserializeInto(saved, restored))
        assertEquals(GameMode.CAMPAIGN, restored.gameMode)
        assertEquals(CharacterStyle.ROYAL_BLUE, restored.characterStyle)
        assertEquals(5, restored.campaignStage)
    }

    @Test
    fun earnedGoldMarketDeductsCoinsGrantsItemsAndPersistsReceipt() {
        val simulation = GameSimulation()
        simulation.resetNewGame(HistoricalEra.ACHAEMENID, seed = 12345L)
        val beforeGold = simulation.goldCoins
        val beforeWood = simulation.resources.wood
        val beforeFood = simulation.resources.food

        assertTrue(simulation.purchaseInGameStore(
            goldCost = 350,
            grant = StoreGrant(wood = 180, food = 220),
            transactionId = "test-earned-market-1"
        ))
        assertEquals(beforeGold - 350, simulation.goldCoins)
        assertEquals(beforeWood + 180, simulation.resources.wood)
        assertEquals(beforeFood + 220, simulation.resources.food)
        assertFalse(simulation.purchaseInGameStore(
            goldCost = 350,
            grant = StoreGrant(wood = 180, food = 220),
            transactionId = "test-earned-market-1"
        ))

        val restored = GameSimulation()
        assertTrue(GameStateSerializer.deserializeInto(GameStateSerializer.serialize(simulation), restored))
        assertEquals(simulation.goldCoins, restored.goldCoins)
        assertFalse(restored.purchaseInGameStore(
            goldCost = 350,
            grant = StoreGrant(wood = 180, food = 220),
            transactionId = "test-earned-market-1"
        ))
    }

}
