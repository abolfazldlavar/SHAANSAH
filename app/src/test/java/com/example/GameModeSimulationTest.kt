package com.example

import com.example.data.GameStateSerializer
import com.example.game.engine.GameSimulation
import com.example.game.model.BuildingType
import com.example.game.model.CharacterStyle
import com.example.game.model.Faction
import com.example.game.model.GameMode
import com.example.game.model.HistoricalEra
import com.example.game.model.UnitType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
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
}
