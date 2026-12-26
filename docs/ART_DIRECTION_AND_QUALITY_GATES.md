# SHAANSAH — Visual Quality Bar & Asset Production Standard

This document is a production gate, not a claim that the current build already meets it.

## Non-negotiable direction

SHAANSAH must not ship with the low-detail, placeholder-heavy visual standard associated with the AZHDAHAK prototype. The target is a premium, richly layered Persian historical-fantasy strategy game with a coherent pixel-art identity. More sprites or a larger APK alone do not count as quality.

## Camera and composition

- Keep the strategic readable top-down / three-quarter view; do not use flat overhead icons for major buildings.
- Buildings must show readable front and roof planes, wall thickness, entrances, windows, roof materials, cast shadows and a clear footprint.
- Large structures (palaces, keeps, gates, towers) need multi-tile silhouettes and distinctive landmarks visible at normal gameplay zoom.
- Terrain must use layered ground variation, paths, banks, cliffs, shore transitions and vegetation clusters; avoid large empty fields created only to make the map look larger.
- Use controlled object overlap and draw ordering so trees, walls, units and buildings have convincing depth.

## Pixel-art asset specification

- Produce authored sprite sheets, not circles and rectangles used as final art.
- Use a consistent logical pixel scale, palette ramps, outline policy and light direction across all assets.
- Each major building gets directional/era variants, damaged states and construction stages where relevant.
- Units need distinct silhouettes, equipment, faction palettes, idle/walk/attack/hit/death animations and readable selection states.
- Animals need species-specific silhouettes and movement; predators and prey must not share a generic placeholder sprite.
- Trees, rocks, mineral outcrops and shrubs need multiple variants and cluster composition to avoid obvious repetition.
- UI icons must be custom pixel-art assets with consistent visual weight and clear small-screen readability.

## Environment and atmosphere

- Forests, orchards, palm groves, wetlands, riverbanks, lakes, mountains and deserts must have distinct palettes and ground transitions.
- Water needs animated surface highlights and shore detail; forests need subtle wind motion; settlements need smoke, firelight and ambient activity.
- Day/night lighting, weather and biome ambience must be coordinated and restrained so gameplay remains readable.
- Natural resources must be visually distinguishable at gameplay zoom, not represented by tiny generic dots.

## Technical rendering requirements

- Separate asset data from simulation logic; use atlas metadata for frame, pivot, footprint, elevation and collision bounds.
- Render by depth/elevation and footprint, with camera culling and chunk-aware batching.
- Support graphics quality settings that scale particles, ambient animation, shadows and decorative detail without removing gameplay-critical cues.
- Avoid allocating new Paint/Rect/Bitmap objects in the per-frame hot path.
- Keep deterministic world generation and stable asset identifiers so saved worlds remain compatible.

## Acceptance gates

A feature is not visually complete until:
1. It uses final-quality authored assets rather than primitive placeholders.
2. It is readable at the default mobile zoom and at close inspection.
3. Its animation and visual states are connected to actual gameplay state.
4. It has been reviewed in screenshots or recorded gameplay on a real device or emulator.
5. It does not create unacceptable frame-time or memory regressions.
6. Its assets have documented provenance and licensing.

## Current implementation status

The current branch contains an Android Canvas renderer and procedural world features. Some scenery and deposits are currently drawn with primitive shapes. These are prototypes only and do not meet the final art bar. The existing renderer must be progressively replaced or upgraded with authored sprite atlases and depth-aware composition before claiming premium visual quality.

## Production order

1. Lock a visual target sheet: terrain tiles, one complete Persian village, one palace/keep, one wall-and-gate segment, one infantry unit and one animal.
2. Build the sprite atlas pipeline and depth/footprint renderer.
3. Replace terrain and vegetation placeholders with clustered authored assets.
4. Replace buildings and units with animated, faction/era-aware sprites.
5. Add lighting, water, weather, particles and ambient audio as performance-budgeted layers.
6. Validate on target Android devices before expanding asset count.
