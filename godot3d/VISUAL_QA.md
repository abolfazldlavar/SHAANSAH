# One-shot visual and gameplay QA

The Android workflow is intentionally manual-only. Do not trigger it on every push while the feature bundle is being developed.

## Automated final pass

The single comprehensive workflow run downloads the configured CC0 environment/survival packs and audio packs, imports the Godot project, validates scripts and simulation systems, converts source models into isometric pixel sprites, validates the sprite library, captures a rendered preview, and exports an Android debug APK.

The integration validator covers:
- NPC role presence, home/work routines, and activity pauses.
- A* route generation and rejection of disconnected ocean destinations.
- Friendly soldier selection, select-all, and castle patrol waypoint assignment.
- Wildlife hunting, loot, carcass cleanup, and respawn.
- Combat resolution, economy, fleet construction, and ship travel.
- Weather and audio system integration.

## Visual and touch review

The CI preview is a rendered 1280x720 frame using Godot's Compatibility renderer under Xvfb. It is not a substitute for checking touch interaction on a physical Android device.

On-device review should confirm:
1. Tap a friendly soldier; the gold selection ring appears.
2. Use **همه سربازها**; every living friendly soldier is selected.
3. Use **فرمان حرکت**, then tap reachable land; the selected group moves to spaced positions.
4. Attempting to order movement to disconnected water should be rejected with a clear message.
5. Use the army command **گشت پیرامون قلعه**; guards move between staggered perimeter posts and pause at each post.
6. Workers commute between their home approach point and assigned workplace, then pause to perform their work animation instead of continuously circling the keep.

A successful CI run and APK export still require a physical-device check for touch feel, performance, and visual readability.
