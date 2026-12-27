# 3D Asset Register

All asset dependencies below are pinned to immutable upstream commits. Both sources are CC0 and permit commercial use; retain their attribution/license files in the checked-out submodules.

| Category | Source | Status |
|---|---|---|
| Medieval buildings (castle, homes, lumbermill, market, windmill, barracks, blacksmith, archery range) | [KayKit Medieval Hexagon Pack](https://github.com/KayKit-Game-Assets/KayKit-Medieval-Hexagon-Pack-1.0) | Connected as pinned submodule; referenced by the 3D scene |
| Walls, gates, bridges, modular medieval environment | KayKit Medieval Hexagon Pack | Connected; not all pieces placed in gameplay yet |
| Trees and nature | KayKit Medieval Hexagon Pack | Connected; current scene still uses some procedural trees |
| Knight character starter model | [Vuena CC0 Mega Starter](https://github.com/Vuena/free-game-assets-mega-starter-cc0) | Connected; knight model referenced by the scene |
| Raiders, archers, cavalry and commander visuals | Original procedural 3D meshes in `scripts/main.gd` | Detailed layered raider armor, shield/sword, archer bow/quiver, mounted cavalry silhouette and commander regalia; combat range/damage are role-specific. Procedural prototypes, not imported rigged production characters |
| Wildlife (fox, cat, owl) | Vuena CC0 Mega Starter | Connected; three GLB models placed in the scene |
| Farm animals (cow, sheep, pig, chicken, horse) | Original procedural low-poly meshes in `scripts/farm_and_harbor.gd` | Integrated as visible scene models with simple idle bob/turn animation; not yet animated locomotion or breeding AI |
| Ships and boats | Original procedural low-poly dock and sailboat in `scripts/farm_and_harbor.gd` | Visible dock and bobbing boat integrated; no sailing/navigation controls yet. Ship capacity/boarding counters remain prototype gameplay state |
| Character locomotion/combat animation sets | — | Not yet integrated; current procedural animals and boat only have simple idle motion |
| Sound effects and music | — | Not yet integrated |

## Gameplay systems currently present
- Resource counters for wood, food, stone and gold.
- Periodic food production from farms, sheep and cows.
- Build-farm and buy-sheep actions with resource costs.
- Market trading: exchange 20 wood or 20 food for 5 gold through the mobile HUD.
- Ship construction, passenger capacity, boarding/disembarking state.
- JSON save/load data under `user://shahanshah_settlement.json`.
- Five visible farm-animal types (cow, sheep, pig, chicken, horse), a timber dock and a sailboat with lightweight idle motion. These are original procedural meshes, not imported commercial assets.

These are an initial gameplay foundation, not a complete economy, livestock simulation, naval movement system or finished save-game implementation.

## Exact pinned revisions
- KayKit: `84fa4e91af6a88989be7c99e0891cede11f2ca38`
- Vuena: `a03dbe1dcfce15e6f1d704661989de087d5aa8c8`

The parent repository stores Git submodule pointers, not duplicated copies of the upstream binary assets. A recursive clone fetches the actual models and their license files.
