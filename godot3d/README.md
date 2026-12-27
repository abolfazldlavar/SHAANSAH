# SHAHANSHAH 3D — Godot Android build

## Project
- Engine: Godot 4.3
- Renderer: Compatibility (mobile-friendly)
- Art direction: professional low-poly, isometric camera
- Android target: arm64-v8a debug APK
- Main branch remains the existing Kotlin build; this project is isolated on `migration/godot-3d`.

## Assets
The KayKit Medieval Hexagon and Vuena CC0 packs are pinned Git submodules. Always clone with:

```bash
git clone --recurse-submodules https://github.com/abolfazldlavar/SHAANSAH.git
cd SHAANSAH
git checkout migration/godot-3d
git submodule update --init --recursive
```

See [ASSET_REGISTER.md](ASSET_REGISTER.md) for asset provenance and what is not integrated yet.

## Build
GitHub Actions workflow: `.github/workflows/godot-android-apk.yml`.

It installs Godot 4.3 and matching export templates, Android SDK + Java 17, imports the project, runs a headless smoke test, exports an arm64 debug APK, and uploads it as an Actions artifact. Trigger it from **Actions → Godot Android APK → Run workflow**, or push a change to this branch.

The workflow creates a **debug APK only**. A Play Store / Myket release needs a private release keystore and signed release preset; never commit signing keys or passwords to this repository.

## Current limitations
This is an early 3D migration prototype, not yet a full port of the existing Kotlin game's systems. The current scene demonstrates an isometric 3D settlement, imported medieval buildings, camera controls, and sample knight units. Core prototype systems now include resource storage limits, seasonal progression, livestock upkeep, basic crafting chains, settlement food needs, raid-resolution rules, player hunting and loot, equipment crafting, faction diplomacy, sea expeditions, discovered regions, and claimable progression quests. Visual job schedules, full pathfinding, real-time combat, ship navigation, audio, rigged farm-animal FBX models and animation switching have now been added for cow, sheep, pig and horse; chicken remains a procedural model. These imported assets, animation clips and device-level performance still need in-engine verification.


## Kingdom gameplay systems
The player-facing adventure ledger is available from the **ماجراجویی** tab. It includes hunting rewards (meat and leather), workshop-gated equipment crafting, faction relations and diplomacy actions, ship-gated expeditions that unlock regions, and claimable progression quests. These systems are persisted in a separate version-tolerant user save file alongside the settlement save. The hunting ledger currently resolves a hunting action through the gameplay model; it is not yet a click-to-target wildlife combat/loot interaction in the 3D scene.


## Army orders and field hunting
The management panel now issues line, defensive-ring, regroup and patrol orders to recruited soldiers. The adventure panel includes a proximity-based field hunt for the fox wildlife instance: move the map camera within 18 world units, issue the hunt, receive the standard hunting-model rewards, and the animal respawns after a short cooldown. This is an initial interaction layer, not yet full aiming, projectile physics, carcass simulation or multiplayer combat.


## Rigged wildlife ecosystem
The scene now instantiates eight imported, skeletal wildlife species (fox, deer, hare, wild boar, marmot, dingo, lion and tiger) from the pinned wildlife asset pack. Animals roam within local territories, prey flee when predators approach, predators pursue nearby prey, and the scene uses the imported idle/walk/run/attack/death clips. Player hunting plays a death clip before hiding the animal and scheduling its respawn. The asset-validation workflow now checks the spawned wildlife actors for skeletons and animation players. Predator-prey behavior is a lightweight local simulation, not a full ecological or navigation-mesh system.


## Unified wildlife, herd motion and carcasses
The main scene is the sole owner of the eight huntable wildlife species; the farm/harbor controller only creates livestock, ambient birds and harbor visuals, preventing duplicate predator/prey populations and duplicate AI updates. Prey use lightweight cohesion and separation steering to move in loose groups. Successful player hunts and predator kills leave a short-lived low-poly carcass visual at the location, while the existing hunting model remains responsible for granting meat and hide. The carcass is a visual remnant, not a separate inventory pickup interaction.


## Unified end-to-end gameplay pass
The harbor now exposes three visible island destinations and a navigable ship route. Successful expeditions reveal the matching island and send the fleet vessel across the sea; fishing ships add provisions to active trade-route cycles, and warships strengthen raid defense. Wildlife actors expose direct tap/click interaction areas as well as the proximity hunt command. The integrated CI suite exercises hunting rewards, carcass/respawn lifecycle, army orders, fleet construction, island travel, and the economy/quest systems together. This remains a single-player prototype: island discovery and travel are represented in the current shared world scene, not a seamless procedural open-world streaming system.
