# External asset sources and licenses

All external content listed here is used under the source pack's stated license. The workflow downloads the packs into the build workspace, converts the Survival Pack FBX/OBJ models to GLB, and imports the resulting assets into Godot before packaging.

## Quaternius — Ultimate Stylized Nature Pack
- Source: https://quaternius.com/packs/ultimatestylizednature.html
- Public download folder: https://drive.google.com/drive/folders/1IV3bXHzkNvuNWFHPi4KPx-G4ghuxIuT-?usp=sharing
- Contents: 60+ stylized nature models, including trees, rocks, flowers, grass and bushes.
- License: CC0 1.0; commercial use permitted.

## Quaternius — Survival Pack
- Source: https://quaternius.com/packs/survival.html
- Public download folder: https://drive.google.com/drive/folders/1NKfC95GMWWJquy6rRzwFVkVDoZ_QP7K_?usp=sharing
- Contents: 50+ survival props, including tents, torches, water containers, axes, logs, first-aid items, campfire props and backpacks.
- License: CC0 1.0; commercial use permitted.

## Existing wildlife source
- Source manifest: https://gobkit.com/api/free
- Downloaded rigged animals: fox, dingo, lion, wild boar, hare, deer, tiger and marmot.
- License recorded by the project asset manifest: CC0 1.0.

## Project-created assets
- `biome_atlas.svg` is original pixel-style terrain artwork created for SHAANSAH.
- `world_generator.gd` creates the heightfield, biome placement, river, waterfall, volcano, caves, ruins, islands, camps and resource deposits procedurally.
- `survival_campaign.gd` and `weather_controller.gd` are original game systems.

## Build behavior
The external packs are intentionally not committed as a very large binary archive. The Android workflow downloads the public CC0 source packs, converts the survival props, imports the assets, and the world generator discovers matching models by filename. If a pack download is unavailable, the world generator retains its original procedural fallbacks.


## Audio
- [Kenney UI Audio](https://kenney.nl/assets/ui-audio), [Interface Sounds](https://kenney.nl/assets/interface-sounds), [Impact Sounds](https://kenney.nl/assets/impact-sounds), [RPG Audio](https://kenney.nl/assets/rpg-audio) and [Music Jingles](https://kenney.nl/assets/music-jingles) are downloaded from the official Kenney pages. Their packs state CC0; the downloaded license files are retained.
- [Random Mind](https://www.youtube.com/@randommynd) — "Medieval: Exploration" is published as CC0; credits are appreciated but not required.
- [SFXMint](https://sfxmint.com/sounds/battlefield-ambience-02) — "Medieval Battlefield Ambience 02" is CC0 1.0 and used as the optional battle ambience loop.
