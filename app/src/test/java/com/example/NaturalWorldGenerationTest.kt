package com.example

import com.example.game.model.DepositType
import com.example.game.model.HistoricalEra
import com.example.game.model.NaturalFeatureType
import com.example.game.model.BuildingType
import com.example.game.world.WorldGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NaturalWorldGenerationTest {
    @Test
    fun seededWorldContainsNaturalSceneryAndMineralLandmarks() {
        val world = WorldGenerator.generate(HistoricalEra.ACHAEMENID, 441122L)

        assertTrue("Expected visible natural scenery to be generated", world.naturalFeatures.isNotEmpty())
        assertTrue("Expected finite mineral deposits to be generated", world.mineralDeposits.isNotEmpty())
        assertTrue(world.naturalFeatures.any {
            it.type == NaturalFeatureType.TREE_OAK || it.type == NaturalFeatureType.TREE_CEDAR ||
                it.type == NaturalFeatureType.DATE_PALM
        })
        assertTrue(world.mineralDeposits.any { it.type == DepositType.GOLD_ORE })
        assertTrue(world.mineralDeposits.any { it.type == DepositType.NATURAL_BITUMEN })
        assertTrue("Expected varied wildlife populations", world.animals.size >= 20)
        assertTrue("Expected multiple animal atlas species", world.animals.map { it.kind }.distinct().size >= 4)
        assertEquals("All building types have atlas mapping coverage", 15, BuildingType.entries.size)
    }

    @Test
    fun sameSeedRecreatesSameNaturalWorld() {
        val first = WorldGenerator.generate(HistoricalEra.SASSANID, 998877L)
        val second = WorldGenerator.generate(HistoricalEra.SASSANID, 998877L)

        assertEquals(first.naturalFeatures, second.naturalFeatures)
        assertEquals(first.mineralDeposits, second.mineralDeposits)
        assertEquals(first.animals, second.animals)
    }
}
