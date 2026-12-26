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

The PNG atlases and XML SubTexture metadata are packaged under Android app assets. `ThirdPartyAtlasBank` now decodes all three atlases once, parses the XML regions, and exposes cached source-rectangle drawing methods. The world renderer currently uses the imported foliage atlas for oak, cedar and date-palm feature sprites, while retaining the existing procedural fallback if a region is missing. Medieval structure and animal atlases are loaded and available through the bank but are not yet mapped to live building/animal entities; that requires an art-to-gameplay mapping pass.

The imported sets are not assumed to share the exact same art scale or camera projection. The foliage sprites are scaled to the current world tile size and bottom-aligned in the current renderer; their final visual quality and overlap must still be checked in-game. The animal atlas is static artwork and does not provide species movement animation by itself.

## Upstream

- https://github.com/Tiddybub/2d-assets
- https://github.com/Tiddybub/2d-assets/blob/main/README.md
- Individual original source and CC0 license notices are preserved in each pack directory.
