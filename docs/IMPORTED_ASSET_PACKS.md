# Imported third-party art assets

Curated initial import from [Tiddybub/2d-assets](https://github.com/Tiddybub/2d-assets), a public collection of 1,102 CC0 asset packs (repository snapshot checked 2026-12-26).

The full 1.09 GB collection is intentionally not copied into this Android project. Most packs are unrelated to SHAANSAH and would inflate the repository and APK. Three targeted Kenney packs were selected.

## Imported packs

| Pack | Imported content | Intended use | License |
|---|---|---|---|
| Medieval RTS | 2x sprite atlas and XML TextureAtlas metadata | Medieval structures, props and RTS visual reference | CC0-1.0 |
| Foliage Pack | Default sprite atlas and XML TextureAtlas metadata | Trees and vegetation | CC0-1.0 |
| Animal Pack Remastered | Square sprite atlas and XML TextureAtlas metadata | Animal sprite source | CC0-1.0 |

Each pack folder contains its own LICENSE.txt and SOURCE.md.

## Important integration status

The PNG atlases and XML SubTexture metadata are packaged under Android app assets. `ThirdPartyAtlasBank` now decodes all three atlases once, parses the XML regions, and exposes cached source-rectangle drawing methods. The world renderer uses the imported foliage atlas for oak, cedar and date-palm feature sprites; maps all 15 current `BuildingType` values to distinct Medieval RTS structure regions; and uses Animal Pack sprites for moose, boar/pig, goat, horse, cow, bear, dog, chicken, rabbit, buffalo and duck. Existing gazelle/camel sprites remain the fallback for species not present in the imported animal atlas. Missing atlas regions fall back to the original in-game sprite bank.

The imported sets are not assumed to share the exact same art scale or camera projection. The foliage sprites are scaled to the current world tile size and bottom-aligned in the current renderer; their final visual quality and overlap must still be checked in-game. The animal atlas is static artwork and does not provide species movement animation by itself. Wildlife now spawns in greater variety with biome-aware selection. Selected soldiers can be ordered to hunt visible wild animals; wounded prey flee, successful hunts add food, and hunters receive a target-specific order. Selected workers can tame nearby livestock for 15 food; owned animals periodically generate food and are saved with ownership and health. Wolves and lions spawn rarely in mountain/forest biomes and attack nearby player units; bears retaliate at close range. Prey flee from nearby soldiers. These systems currently use lightweight simulation behavior rather than species-specific animation sets. Building atlas sprites are aspect-ratio-fitted into the existing building footprints; final scale, art-direction consistency, and overlap still require visual review on a device.

## Upstream

- https://github.com/Tiddybub/2d-assets
- https://github.com/Tiddybub/2d-assets/blob/main/README.md
- Individual original source and CC0 license notices are preserved in each pack directory.


Tamed player dogs act as guards against nearby wolves, lions and bears; dogs do not generate livestock food.
