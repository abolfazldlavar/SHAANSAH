# Progression, settings and localization

## Building progression
- Main palace and every building can reach levels 1 through 20.
- Normal buildings cannot exceed the current main-palace level.
- The palace cannot advance until all other owned buildings are complete and at least match its current level.
- Upgrade costs scale with the current level and consume wood, stone, iron and food.
- A successful palace level-up grants a one-time reward based on the new level: wood = 90 + 28L, stone = 70 + 24L, iron = 20 + 9L, food = 120 + 45L.
- Construction unlock milestones are distributed across the 20-level castle progression.
- Building level is already included in save/load serialization; older saves default to level 1.

## Settings
- Music and sound effect enable/volume settings are persisted in DataStore and connected to the procedural audio engine.
- Graphics presets (Low, Medium, High, Ultra) are persisted and affect anti-aliasing, particle density and dynamic torch lighting in the Canvas renderer.
- Language selection is persisted and applied through AndroidX AppCompat application locales.

## Languages
- Resource bundles are provided for Persian (default), English and Arabic.
- The Settings dialog uses localized Android resources. The broader game interface still contains Persian-only labels and gameplay messages; full translation coverage across all HUD, build, army, notifications and tutorial text remains an ongoing localization task.

## Google account
- Google Credential Manager + Firebase Authentication are integrated in the Settings dialog.
- Authentication requires the project owner to add `app/google-services.json`, enable Google as a Firebase Auth provider and replace the OAuth Web client ID placeholder. See `docs/GOOGLE_SIGN_IN_SETUP.md`.
- Google authentication does not yet synchronize local save slots to cloud storage.
