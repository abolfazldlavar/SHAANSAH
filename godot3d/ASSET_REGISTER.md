# 3D Asset Register

All asset dependencies below are pinned to immutable upstream commits. Both sources are CC0 and permit commercial use; retain their attribution/license files in the checked-out submodules.

| Category | Source | Status |
|---|---|---|
| Medieval buildings (castle, homes, lumbermill, market, windmill, barracks, blacksmith, archery range) | [KayKit Medieval Hexagon Pack](https://github.com/KayKit-Game-Assets/KayKit-Medieval-Hexagon-Pack-1.0) | Connected as pinned submodule; referenced by the 3D scene |
| Walls, gates, bridges, modular medieval environment | KayKit Medieval Hexagon Pack | Connected; not all pieces placed in gameplay yet |
| Trees and nature | KayKit Medieval Hexagon Pack | Connected; current scene still uses some procedural trees |
| Knight character starter model | [Vuena CC0 Mega Starter](https://github.com/Vuena/free-game-assets-mega-starter-cc0) | Connected; knight path referenced by the scene |
| Farm animals (cow, sheep, pig, chicken, horse) | — | Not yet integrated |
| Ships and boats | — | Not yet integrated |
| Character locomotion/combat animation sets | — | Not yet integrated |
| Sound effects and music | — | Not yet integrated |

## Exact pinned revisions
- KayKit: `84fa4e91af6a88989be7c99e0891cede11f2ca38`
- Vuena: `a03dbe1dcfce15e6f1d704661989de087d5aa8c8`

The parent repository stores Git submodule pointers, not duplicated copies of the upstream binary assets. A recursive clone fetches the actual models and their license files.
