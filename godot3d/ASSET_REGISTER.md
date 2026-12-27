# 3D Asset Register

Asset packs are pinned to immutable upstream commits. KayKit character models and animation clips are CC0; retain the upstream license files and asset credits.

| Category | Source | Status |
|---|---|---|
| Medieval buildings (castle, homes, lumbermill, market, windmill, barracks, blacksmith, archery range) | [KayKit Medieval Hexagon Pack](https://github.com/KayKit-Game-Assets/KayKit-Medieval-Hexagon-Pack-1.0) | Connected as pinned submodule; referenced by the 3D scene |
| Walls, gates, bridges, modular medieval environment | KayKit Medieval Hexagon Pack | Connected; not all pieces placed in gameplay yet |
| Trees and nature | KayKit Medieval Hexagon Pack | Connected; current scene still uses some procedural trees |
| Rigged medieval characters | [KayKit Adventurers](https://github.com/KayKit-Game-Assets/KayKit-Character-Pack-Adventures-1.0) | Pinned submodule; Knight, Barbarian and Rogue GLBs used for defenders, raiders and archers; shared Rig_Medium skeleton |
| Rigged character animation libraries | Kay Lousberg (KayKit), Character Animations 1.1, CC0; mirrored source: `GeorgeQLe/assets-kaykit-3d-characters` | Five GLB libraries included: melee combat, ranged combat, general actions, basic movement and advanced movement. Clips are attached to the shared Rig_Medium AnimationPlayer at runtime |
| Wildlife (fox, cat, owl) | Vuena CC0 Mega Starter | Connected; three GLB models placed in the scene |
| Farm animals (cow, sheep, pig, horse) | [Quaternius Farm Animal Pack](https://quaternius.com/packs/farmanimal.html), CC0 | Four rigged FBX characters with embedded animation clips (idle / walk / run / jump / death set); loaded as imported scenes and switched between idle and locomotion at runtime. Sheep, cow, pig and horse use skeletal assets; chicken remains procedural pending a compatible rigged bird asset |
| Ships and boats | Original procedural low-poly dock and sailboat in `scripts/farm_and_harbor.gd` | Visible dock and bobbing boat integrated; no sailing/navigation controls yet. Ship capacity/boarding counters remain prototype gameplay state |
| Mounted cavalry | Quaternius rigged Horse FBX mount + KayKit Knight rider | Cavalry now instantiates the skeletal horse asset and selects its embedded locomotion/idle clips when available; the rider retains the shared KayKit rig and combat animation library. Runtime track compatibility still requires Godot import validation |
| Sound effects and music | — | Not yet integrated |

## Gameplay systems currently present
- Resource counters for wood, food, stone and gold.
- Periodic food production from farms, sheep and cows.
- Build-farm and buy-sheep actions with resource costs.
- Market trading: exchange 20 wood or 20 food for 5 gold through the mobile HUD.
- Ship construction, passenger capacity, boarding/disembarking state.
- JSON save/load data under `user://shahanshah_settlement.json`.
- Five visible farm-animal types (cow, sheep, pig, chicken, horse); cow, sheep, pig and horse use Quaternius rigged FBX assets (CC0), while chicken remains a procedural placeholder until a matching rigged bird asset is integrated. A timber dock and sailboat use original procedural meshes.

These are an initial gameplay foundation, not a complete economy, livestock simulation, naval movement system or finished save-game implementation.

## Exact pinned revisions
- KayKit: `84fa4e91af6a88989be7c99e0891cede11f2ca38`
- Vuena: `a03dbe1dcfce15e6f1d704661989de087d5aa8c8`

The parent repository stores Git submodule pointers, not duplicated copies of the upstream binary assets. A recursive clone fetches the actual models and their license files.
