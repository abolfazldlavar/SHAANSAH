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

The PNG atlases and XML SubTexture metadata are packaged under Android app assets. This is an asset import, not a completed renderer integration: the current Canvas renderer has not yet been changed to draw these atlases. A follow-up loader must parse TextureAtlas XML, decode atlas bitmaps, map stable sprite IDs to world entities, and render with the correct pivot, scale, depth order and camera transform.

The imported sets are not assumed to share the exact same art scale or camera projection. They must be visually checked in-game before replacing existing prototype scenery. Some assets may be illustrative or static rather than animated.

## Upstream

- https://github.com/Tiddybub/2d-assets
- https://github.com/Tiddybub/2d-assets/blob/main/README.md
- Individual original source and CC0 license notices are preserved in each pack directory.
