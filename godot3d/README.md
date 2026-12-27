# SHAHANSHAH 3D — Asset Integration

This folder is the separate Godot 4 low-poly isometric prototype. The original Kotlin Android game remains on the main branch.

## Included external asset sources

The project pins these repositories as Git submodules so their original files, directory structure, attribution and licenses remain intact:

- **KayKit Medieval Hexagon Pack** — 200+ optimized medieval buildings, walls, bridges, hex terrain and nature props. CC0 1.0; free commercial use, no attribution required.
  - Source: https://github.com/KayKit-Game-Assets/KayKit-Medieval-Hexagon-Pack-1.0
  - Used by the prototype: green castle, homes, lumbermill, market, windmill, barracks, blacksmith and archery range.
- **Vuena Free Game Assets Mega Starter** — CC0 GLB collection including rigged knight/hero characters, animals and props.
  - Source: https://github.com/Vuena/free-game-assets-mega-starter-cc0
  - Used by the prototype: rigged knight GLB; additional assets remain available for future wildlife and props.

Both sources are CC0 according to their upstream repository licenses/readmes. Their original license files are preserved inside each submodule. The external repositories are pinned to specific commit IDs in the parent Git tree.

## Get the complete project including asset files

When cloning locally, initialize the pinned asset repositories:

```bash
git clone --recurse-submodules https://github.com/abolfazldlavar/SHAANSAH.git
cd SHAANSAH
git checkout migration/godot-3d
git submodule update --init --recursive
```

If the repository was already cloned:

```bash
git submodule update --init --recursive
```

Then import `godot3d/project.godot` with Godot 4.x. The prototype loads actual glTF/GLB assets from the pinned submodules and uses procedural fallback meshes if import fails.

## Current status

- Real CC0 medieval building models are referenced by the prototype.
- A rigged knight GLB is referenced by the prototype.
- The full source asset packs are linked as submodules, not duplicated into the parent repository.
- Animal models in the starter pack are available, but a dedicated farm-animal pack (horse, sheep, cow, pig) and production-ready animation/state integration are still required.
- This is not yet a complete game or verified Android APK.
