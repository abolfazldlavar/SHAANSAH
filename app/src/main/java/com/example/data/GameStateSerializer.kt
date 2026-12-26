package com.example.data

import com.example.game.engine.GameSimulation
import com.example.game.model.Building
import com.example.game.model.CityBuildingType
import com.example.game.model.CityCitizen
import com.example.game.model.CityStructure
import com.example.game.model.CitizenKind
import com.example.game.model.CivilianProfession
import com.example.game.model.CityIncident
import com.example.game.model.CityIncidentType
import com.example.game.model.CityWaterState
import com.example.game.model.BuildingType
import com.example.game.model.Faction
import com.example.game.model.GameOutcome
import com.example.game.model.GameMode
import com.example.game.model.CharacterStyle
import com.example.game.model.HistoricalEra
import com.example.game.model.NeutralVillage
import com.example.game.model.OrderType
import com.example.game.model.ResourceNode
import com.example.game.model.ResourcePool
import com.example.game.model.ResourceType
import com.example.game.model.Unit
import com.example.game.model.UnitType
import com.example.game.model.WorkerState
import com.example.game.world.WorldGenerator
import org.json.JSONArray
import org.json.JSONObject

/**
 * Compact, reflection-free org.json serializer for full offline RTS world state.
 * Stores map seed, fog-of-war, resources, buildings, units, resource nodes, villages, camera, and AI timers.
 */
object GameStateSerializer {

    fun serialize(sim: GameSimulation): String {
        val root = JSONObject()
        root.put("v", 1)
        root.put("era", sim.era.id)
        root.put("mode", sim.gameMode.name)
        root.put("style", sim.characterStyle.name)
        root.put("stage", sim.campaignStage)
        root.put("seed", sim.world.seed)
        root.put("camX", sim.cameraX.toDouble())
        root.put("camY", sim.cameraY.toDouble())
        root.put("zoom", sim.zoom.toDouble())
        root.put("day", sim.dayNumber)
        root.put("tod", sim.timeOfDay.toDouble())
        root.put("nextId", sim.nextEntityId)
        root.put("nextRaid", sim.nextRaidTimer.toDouble())
        root.put("lordSpawned", sim.enemyLordSpawned)
        root.put("outcome", sim.outcome.name)
        root.put("gold", sim.goldCoins)
        root.put("weaponTier", sim.weaponTier)
        root.put("storePurchaseIds", JSONArray().apply { sim.appliedStorePurchaseIds.forEach { put(it) } })

        // Resources
        root.put("res", JSONObject().apply {
            put("w", sim.resources.wood)
            put("s", sim.resources.stone)
            put("i", sim.resources.iron)
            put("f", sim.resources.food)
        })
        root.put("eres", JSONObject().apply {
            put("w", sim.enemyResources.wood)
            put("s", sim.enemyResources.stone)
            put("i", sim.enemyResources.iron)
            put("f", sim.enemyResources.food)
        })

        // Fog of war packed into hex string (each byte 0/1/2)
        val fogChars = CharArray(sim.world.fog.size) { idx ->
            when (sim.world.fog[idx].toInt()) {
                2 -> '2'
                1 -> '1'
                else -> '0'
            }
        }
        root.put("fog", String(fogChars))

        // Buildings
        val bArr = JSONArray()
        sim.world.buildings.forEach { b ->
            bArr.put(JSONObject().apply {
                put("id", b.id)
                put("t", b.type.id)
                put("f", b.faction.name)
                put("x", b.tileX)
                put("y", b.tileY)
                put("hp", b.hp.toDouble())
                put("mhp", b.maxHp.toDouble())
                put("lv", b.level)
                put("bp", b.buildProgress.toDouble())
                put("era", b.era.id)
            })
        }
        root.put("buildings", bArr)

        // Units
        val uArr = JSONArray()
        sim.world.units.forEach { u ->
            uArr.put(JSONObject().apply {
                put("id", u.id)
                put("t", u.type.id)
                put("f", u.faction.name)
                put("x", u.x.toDouble())
                put("y", u.y.toDouble())
                put("hp", u.hp.toDouble())
                put("mhp", u.maxHp.toDouble())
                put("era", u.era.id)
                put("ord", u.order.name)
                put("tx", u.targetX.toDouble())
                put("ty", u.targetY.toDouble())
                put("ws", u.workerState.name)
                put("ct", u.carryType?.name ?: "")
                put("ca", u.carryAmount)
                put("tn", u.targetNodeId)
                put("gb", u.guardBuildingId)
                put("appearance", u.appearanceId)
                put("animalTarget", u.targetAnimalId)
            })
        }
        root.put("units", uArr)

        // Resource nodes
        val nArr = JSONArray()
        sim.world.resourceNodes.forEach { n ->
            nArr.put(JSONObject().apply {
                put("id", n.id)
                put("t", n.type.name)
                put("x", n.tileX)
                put("y", n.tileY)
                put("a", n.amount)
                put("ma", n.maxAmount)
                put("v", n.variant)
            })
        }
        root.put("nodes", nArr)

        // Villages
        val vArr = JSONArray()
        sim.world.villages.forEach { v ->
            vArr.put(JSONObject().apply {
                put("id", v.id)
                put("n", v.nameFa)
                put("x", v.tileX)
                put("y", v.tileY)
                put("o", v.owner.name)
                put("p", v.captureProgress.toDouble())
            })
        }
        root.put("villages", vArr)

        // Wildlife state, including health, taming ownership and food-production timers.
        val aArr = JSONArray()
        sim.world.animals.forEach { a ->
            aArr.put(JSONObject().apply {
                put("id", a.id); put("kind", a.kind)
                put("x", a.x.toDouble()); put("y", a.y.toDouble())
                put("tx", a.targetX.toDouble()); put("ty", a.targetY.toDouble())
                put("wait", a.waitTimer.toDouble()); put("left", a.facingLeft)
                put("phase", a.animPhase.toDouble()); put("hp", a.hp.toDouble())
                put("mhp", a.maxHp.toDouble()); put("tamed", a.isTamed)
                put("owner", a.ownerFaction.name); put("atk", a.attackTimer.toDouble())
                put("yield", a.yieldTimer.toDouble())
            })
        }

        root.put("animals", aArr)

        val csArr = JSONArray()
        sim.world.cityStructures.forEach { s ->
            csArr.put(JSONObject().apply {
                put("id", s.id); put("type", s.type.name); put("x", s.tileX); put("y", s.tileY)
                put("level", s.level); put("staff", s.staff); put("capacity", s.capacity)
            })
        }
        root.put("cityStructures", csArr)

        val citizensArr = JSONArray()
        sim.world.cityCitizens.forEach { citizen ->
            citizensArr.put(JSONObject().apply {
                put("id", citizen.id); put("kind", citizen.kind.name); put("profession", citizen.profession.name)
                put("x", citizen.x.toDouble()); put("y", citizen.y.toDouble())
                put("tx", citizen.targetX.toDouble()); put("ty", citizen.targetY.toDouble())
                put("health", citizen.health); put("happiness", citizen.happiness)
                put("home", citizen.homeBuildingId); put("work", citizen.workplaceBuildingId)
                put("inside", citizen.isInsideBuilding); put("move", citizen.moveTimer.toDouble())
                put("theft", citizen.theftCooldown.toDouble()); put("detained", citizen.isDetained)
            })
        }
        root.put("cityCitizens", citizensArr)

        val incidentsArr = JSONArray()
        sim.world.cityIncidents.forEach { incident ->
            incidentsArr.put(JSONObject().apply {
                put("id", incident.id); put("type", incident.type.name)
                put("x", incident.x.toDouble()); put("y", incident.y.toDouble())
                put("severity", incident.severity); put("target", incident.targetCitizenId)
                put("resolved", incident.isResolved); put("day", incident.createdAtDay)
            })
        }
        root.put("cityIncidents", incidentsArr)
        root.put("cityWater", JSONObject().apply {
            put("stored", sim.world.cityWater.storedWater); put("demand", sim.world.cityWater.dailyDemand)
            put("output", sim.world.cityWater.wellOutputPerDay); put("capacity", sim.world.cityWater.cisternCapacity)
        })

        return root.toString()
    }

    fun deserializeInto(json: String, sim: GameSimulation): Boolean {
        return runCatching {
            val root = JSONObject(json)
            val era = HistoricalEra.fromId(root.getString("era"))
            val seed = root.getLong("seed")
            val world = WorldGenerator.generate(era, seed)

            // Restore fog
            val fogStr = root.optString("fog", "")
            if (fogStr.length == world.fog.size) {
                for (i in fogStr.indices) {
                    world.fog[i] = when (fogStr[i]) {
                        '2' -> 2.toByte()
                        '1' -> 1.toByte()
                        else -> 0.toByte()
                    }
                }
            }

            // Restore buildings
            world.buildings.clear()
            val bArr = root.getJSONArray("buildings")
            for (i in 0 until bArr.length()) {
                val o = bArr.getJSONObject(i)
                world.buildings.add(
                    Building(
                        id = o.getInt("id"),
                        type = BuildingType.fromId(o.getString("t")),
                        faction = Faction.valueOf(o.getString("f")),
                        tileX = o.getInt("x"),
                        tileY = o.getInt("y"),
                        hp = o.getDouble("hp").toFloat(),
                        maxHp = o.getDouble("mhp").toFloat(),
                        level = o.optInt("lv", 1),
                        buildProgress = o.optDouble("bp", 1.0).toFloat(),
                        era = HistoricalEra.fromId(o.optString("era", era.id))
                    )
                )
            }

            // Restore units
            world.units.clear()
            val uArr = root.getJSONArray("units")
            for (i in 0 until uArr.length()) {
                val o = uArr.getJSONObject(i)
                val ctStr = o.optString("ct", "")
                world.units.add(
                    Unit(
                        id = o.getInt("id"),
                        type = UnitType.fromId(o.getString("t")),
                        faction = Faction.valueOf(o.getString("f")),
                        x = o.getDouble("x").toFloat(),
                        y = o.getDouble("y").toFloat(),
                        hp = o.getDouble("hp").toFloat(),
                        maxHp = o.getDouble("mhp").toFloat(),
                        era = HistoricalEra.fromId(o.optString("era", era.id)),
                        order = runCatching { OrderType.valueOf(o.optString("ord", "IDLE")) }.getOrDefault(OrderType.IDLE),
                        targetX = o.optDouble("tx", o.getDouble("x")).toFloat(),
                        targetY = o.optDouble("ty", o.getDouble("y")).toFloat(),
                        workerState = runCatching { WorkerState.valueOf(o.optString("ws", "IDLE")) }.getOrDefault(WorkerState.IDLE),
                        carryType = if (ctStr.isNotEmpty()) runCatching { ResourceType.valueOf(ctStr) }.getOrNull() else null,
                        carryAmount = o.optInt("ca", 0),
                        targetNodeId = o.optInt("tn", -1),
                        guardBuildingId = o.optInt("gb", -1),
                        appearanceId = o.optInt("appearance", -1),
                        targetAnimalId = o.optInt("animalTarget", -1)
                    )
                )
            }

            // Restore nodes
            world.resourceNodes.clear()
            val nArr = root.getJSONArray("nodes")
            for (i in 0 until nArr.length()) {
                val o = nArr.getJSONObject(i)
                world.resourceNodes.add(
                    ResourceNode(
                        id = o.getInt("id"),
                        type = ResourceType.valueOf(o.getString("t")),
                        tileX = o.getInt("x"),
                        tileY = o.getInt("y"),
                        amount = o.getInt("a"),
                        maxAmount = o.getInt("ma"),
                        variant = o.optInt("v", 0)
                    )
                )
            }

            // Restore wildlife; older saves without this array keep their generated wildlife.
            val aArr = root.optJSONArray("animals")
            if (aArr != null) {
                world.animals.clear()
                for (i in 0 until aArr.length()) {
                    val o = aArr.getJSONObject(i)
                    world.animals.add(com.example.game.model.WildAnimal(
                        id = o.getInt("id"), kind = o.getInt("kind"),
                        x = o.getDouble("x").toFloat(), y = o.getDouble("y").toFloat(),
                        targetX = o.optDouble("tx", o.getDouble("x")).toFloat(),
                        targetY = o.optDouble("ty", o.getDouble("y")).toFloat(),
                        waitTimer = o.optDouble("wait", 0.0).toFloat(),
                        facingLeft = o.optBoolean("left", false),
                        animPhase = o.optDouble("phase", 0.0).toFloat(),
                        hp = o.optDouble("hp", 36.0).toFloat(),
                        maxHp = o.optDouble("mhp", 36.0).toFloat(),
                        isTamed = o.optBoolean("tamed", false),
                        ownerFaction = runCatching { Faction.valueOf(o.optString("owner", "NEUTRAL")) }.getOrDefault(Faction.NEUTRAL),
                        attackTimer = o.optDouble("atk", 0.0).toFloat(),
                        yieldTimer = o.optDouble("yield", 0.0).toFloat()
                    ))
                }
            }

            // Restore civic quarter state; old saves retain seed-generated defaults.
            root.optJSONArray("cityStructures")?.let { arr ->
                world.cityStructures.clear()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    world.cityStructures.add(CityStructure(
                        id = o.getInt("id"),
                        type = CityBuildingType.valueOf(o.getString("type")),
                        tileX = o.getInt("x"), tileY = o.getInt("y"),
                        level = o.optInt("level", 1), staff = o.optInt("staff", 1),
                        capacity = o.optInt("capacity", 12)
                    ))
                }
            }
            root.optJSONArray("cityCitizens")?.let { arr ->
                world.cityCitizens.clear()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val x = o.getDouble("x").toFloat()
                    val y = o.getDouble("y").toFloat()
                    world.cityCitizens.add(CityCitizen(
                        id = o.getInt("id"),
                        kind = CitizenKind.valueOf(o.getString("kind")),
                        profession = CivilianProfession.valueOf(o.getString("profession")),
                        x = x, y = y, targetX = o.optDouble("tx", x.toDouble()).toFloat(),
                        targetY = o.optDouble("ty", y.toDouble()).toFloat(),
                        health = o.optInt("health", 100), happiness = o.optInt("happiness", 50),
                        homeBuildingId = o.optInt("home", -1), workplaceBuildingId = o.optInt("work", -1),
                        isInsideBuilding = o.optBoolean("inside", false),
                        moveTimer = o.optDouble("move", 0.0).toFloat(),
                        theftCooldown = o.optDouble("theft", 0.0).toFloat(),
                        isDetained = o.optBoolean("detained", false)
                    ))
                }
            }
            root.optJSONArray("cityIncidents")?.let { arr ->
                world.cityIncidents.clear()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    world.cityIncidents.add(CityIncident(
                        id = o.getInt("id"), type = CityIncidentType.valueOf(o.getString("type")),
                        x = o.getDouble("x").toFloat(), y = o.getDouble("y").toFloat(),
                        severity = o.optInt("severity", 1), targetCitizenId = o.optInt("target", -1),
                        isResolved = o.optBoolean("resolved", false), createdAtDay = o.optInt("day", 1)
                    ))
                }
            }
            root.optJSONObject("cityWater")?.let { o ->
                world.cityWater = CityWaterState(
                    storedWater = o.optInt("stored", 0), dailyDemand = o.optInt("demand", world.cityCitizens.size * 2),
                    wellOutputPerDay = o.optInt("output", 0), cisternCapacity = o.optInt("capacity", 0)
                )
            }

            // Restore villages
            world.villages.clear()
            val vArr = root.getJSONArray("villages")
            for (i in 0 until vArr.length()) {
                val o = vArr.getJSONObject(i)
                world.villages.add(
                    NeutralVillage(
                        id = o.getInt("id"),
                        nameFa = o.getString("n"),
                        tileX = o.getInt("x"),
                        tileY = o.getInt("y"),
                        owner = Faction.valueOf(o.getString("o")),
                        captureProgress = o.optDouble("p", 0.0).toFloat()
                    )
                )
            }

            val resObj = root.getJSONObject("res")
            val eresObj = root.getJSONObject("eres")
            sim.restoreFromWorld(
                loadedEra = era,
                loadedWorld = world,
                camX = root.optDouble("camX", 20.0).toFloat(),
                camY = root.optDouble("camY", 74.0).toFloat(),
                loadedZoom = root.optDouble("zoom", 1.05).toFloat(),
                loadedResources = ResourcePool(resObj.getInt("w"), resObj.getInt("s"), resObj.getInt("i"), resObj.getInt("f")),
                loadedEnemyResources = ResourcePool(eresObj.getInt("w"), eresObj.getInt("s"), eresObj.getInt("i"), eresObj.getInt("f")),
                loadedDay = root.optInt("day", 1),
                loadedTimeOfDay = root.optDouble("tod", 0.3).toFloat(),
                loadedNextRaid = root.optDouble("nextRaid", 85.0).toFloat(),
                loadedRaidWave = 0,
                loadedNextEntityId = root.optInt("nextId", 1000),
                loadedEnemyLordSpawned = root.optBoolean("lordSpawned", world.units.any { it.guardBuildingId == GameSimulation.ENEMY_LORD_MARKER }),
                loadedGameMode = runCatching { GameMode.valueOf(root.optString("mode", "CONQUEST")) }.getOrDefault(GameMode.CONQUEST),
                loadedCharacterStyle = runCatching { CharacterStyle.valueOf(root.optString("style", "PERSIAN_RED")) }.getOrDefault(CharacterStyle.PERSIAN_RED),
                loadedCampaignStage = root.optInt("stage", 1),
                loadedOutcome = runCatching { GameOutcome.valueOf(root.optString("outcome", "ONGOING")) }.getOrDefault(GameOutcome.ONGOING),
                loadedGoldCoins = root.optInt("gold", 650),
                loadedWeaponTier = root.optInt("weaponTier", 0),
                loadedPurchaseIds = root.optJSONArray("storePurchaseIds")?.let { arr ->
                    (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }.toSet()
                } ?: emptySet()
            )
            true
        }.getOrDefault(false)
    }
}
