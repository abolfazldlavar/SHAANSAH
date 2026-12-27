# SHAANSAH — Open World & Survival Campaign

## World identity
The playable land is the Crownfall Reach: a single island-continent around the Valley of Kings. Its fixed seed is 14052026 so terrain, resource regions and points of interest remain consistent between saves.

## Regions
- Valley of Kings: meadow basin, river crossings, settlement and ancient royal ruins; safe start and prologue.
- King's Wildwood: mixed forest, caves, mushrooms, medicinal plants and predators.
- Ice Crown: high mountain ridges, snow caps, cliffs and ore caves; cold exposure and warm-cloak requirement.
- Heart of Fire: volcanic cone, crater, lava flow and ash fields; extreme heat and ember-core story clue.
- Silent Marsh: wet lowland, reed beds and poisonous pools; herbs, antidote and disease hazard.
- Far Uplands: rolling hills, open grassland and rocky escarpments; grazing and rival patrol routes.
- Red Desert: dry red-earth flats, wind-shaped dunes and cactus stands; exposed travel and scarce resources.
- Southern Shores: beaches, coves, reefs and offshore islands; fishing, shipbuilding, naval travel and trade.

## Added foundations
- Seeded heightfield and matching physics heightmap.
- Biome query API shared by AI, gathering, survival and story progression.
- River valley, waterfall, ocean shelf, mountain ranges, volcanic landmark, caves and ancient ruins.
- Instanced forest and rock fields to avoid one scene node per tree.
- Named and labeled points of interest, resource deposits, enemy camps, roads, a bridge and a final guardian encounter.
- Dynamic weather states: rain, fog, snow and volcanic ash.
- Terrain-aware A* route planning across the heightfield, bridge-aware river crossings and local unit-separation steering.
- Optional external Quaternius meshes for tents, bonfires, logs, rocks, trees and survival props; procedural fallbacks remain available.
- Expedition needs: health, hunger, thirst, stamina and warmth; climate and swamp hazards.
- Resource gathering, fishing, mining, recipes, field medicine, deployable camps, water storage and warm clothing.
- Craftable bows, arrows, spears, iron weapons and armor now affect combat damage, range and protection.
- Six linked story chapters from the first royal ruins to the final oath.

## Remaining production content before final validation
The generator establishes the landform and gameplay hooks; it does not claim that every final art asset is finished. Continue adding shoreline cliffs, beaches, reefs, island chains, detailed cave interiors, mine tunnels, crystal chambers, tree species, fallen logs, roots, ferns, reeds, flowers, mushrooms, snow drifts, volcanic debris, fish, birds, nests, dens, settlements, enemy camps, forts, shrines, roads, bridges, weather, storms, fog, snowfall, ash fall, dialogue, companions, faction quest chains, boss encounters, endings, crafting stations, inventory UI, harvesting animations and sound feedback.

## External references reviewed
- [MIT heightmap generator](https://github.com/m-w-marker/heightmap-level-generator) — export formats and terrain-layer concepts; not copied into runtime.
- [CC0 Godot 4 terrain generator](https://github.com/EmberNoGlow/Procedural-Terrain-Generator-for-Godot) — public-domain reference implementation.
- [Poly Haven](https://polyhaven.com/) — CC0 PBR texture source for a later material pass.
- [Quaternius](https://quaternius.com/) — CC0 stylized environment, wildlife and prop packs; verify each pack manifest on import.
