# Feature pages

**Status: VALIDATED — index of the feature pages.**

A feature page holds the rules in force of one feature: behaviors, default values, limits, refusals, API, tests and what is not done. An agent implements from the page and opens a decision record, by its number, only to know why ([`../documentation.md`](../documentation.md), "A feature page"). Its shape is that of [`../templates/FEATURE-TEMPLATE.md`](../templates/FEATURE-TEMPLATE.md), and [`camera.md`](camera.md) is an example.

The table and the list below are generated from the head and the `batch-status` block of each page: edit the page, then run `python3 -I scripts/generate-docs.py`. A state says *In progress* when a part of the page is not built; the page names it.

<!-- generated:begin feature-pages (do not edit: the sources are the head and the batch-status block of each feature page; run python3 -I scripts/generate-docs.py) -->

| Page | State | Modules | Requirements |
|---|---|---|---|
| [`build-skeleton.md`](build-skeleton.md) | Available | all, `android/` | `REQ-TECH-001`, `REQ-TECH-002`, `REQ-TECH-006`, `REQ-TECH-007`, `REQ-CORE-003`, `REQ-CORE-005`, `REQ-DOC-001`, `REQ-DOC-004` to `REQ-DOC-007`, `REQ-SUPPORT-001` |
| [`contract-skeleton.md`](contract-skeleton.md) | Available | `core`, `runtime`, `resources`, `render-api`, `platform-api` | `REQ-CORE-003`, `REQ-CORE-004`, `REQ-CORE-005`, `REQ-TECH-006`, `REQ-TECH-008` |
| [`core-foundation.md`](core-foundation.md) | Available | `core` | `REQ-CORE-006`, `REQ-CORE-007`, `REQ-DEF-001` to `REQ-DEF-003`, `REQ-RT-007`, `REQ-DET-003` |
| [`game-loop.md`](game-loop.md) | Available | `runtime`, `core` | `REQ-LOOP-001` to `REQ-LOOP-013`, `REQ-RT-001` to `REQ-RT-004`, `REQ-RT-009`, `REQ-RT-010`, `REQ-TEST-001` |
| [`scenes.md`](scenes.md) | Available | `runtime`, `examples` | `REQ-SCENE-001` to `REQ-SCENE-008` |
| [`resources.md`](resources.md) | Available | `resources`, `resources-android`, `examples` | `REQ-RES-001` to `REQ-RES-007`, `REQ-RT-003`, `REQ-RT-005` |
| [`platform-and-rendering.md`](platform-and-rendering.md) | Available | `platform-api`, `render-api`, `platform-awt`, `render-awt`, `test-support`, with `render-opengl`, `platform-lwjgl` and `platform-android` that implement the same contracts | `REQ-FE-001` to `REQ-FE-003`, `REQ-PLATFORM-001` to `REQ-PLATFORM-005`, `REQ-PLATFORM-007`, `REQ-RT-001`, `REQ-RT-008`, `REQ-SPRITE-010`, `REQ-SPRITE-014`, `REQ-SPRITE-015`, `REQ-SPRITE-018`, `REQ-SPRITE-019`, `REQ-SPRITE-025`, `REQ-TEST-001`, `REQ-CORE-006` |
| [`sprite-sheet.md`](sprite-sheet.md) | Available | `graphics`, `graphics-imageio` (desktop), `graphics-android`, `examples` | `REQ-SHEET-001` to `REQ-SHEET-003`, `REQ-SPRITE-002`, `REQ-SPRITE-009`, `REQ-SPRITE-024`, `REQ-SPRITE-025`, `REQ-RES-004`, `REQ-RES-005`, `REQ-DEF-001`, `REQ-DEF-002` |
| [`sprite.md`](sprite.md) | Available | `graphics`, `scenery` (`ParallaxLayer`), `render-api`, `examples` | `REQ-SPRITE-001` to `REQ-SPRITE-013`, `REQ-SPR-001` |
| [`animated-sprite.md`](animated-sprite.md) | Available | `graphics` | `REQ-ANIM-001` to `REQ-ANIM-003`, `REQ-SPR-002` |
| [`skeleton.md`](skeleton.md) | Available | `graphics` (package `graphics.skeleton`), `examples` | `REQ-SKEL-001` to `REQ-SKEL-007` |
| [`materials-and-meshes.md`](materials-and-meshes.md) | Available | `render-api`, `render-awt`, `render-opengl`, `graphics`, `test-support`, `examples` | `REQ-SPRITE-020`, `REQ-SPRITE-021`, `REQ-SPRITE-022`; with a raster, `REQ-RASTER-001` |
| [`display-modes.md`](display-modes.md) | Available | `platform-api`, `render-api`, `platform-awt`, `platform-lwjgl`, `platform-android` | `REQ-DISPLAY-001` to `REQ-DISPLAY-013`, `REQ-PLATFORM-001`, `REQ-PLATFORM-002` |
| [`output-filtering.md`](output-filtering.md) | Available | `render-api`, `render-awt`, `render-opengl`, `render-libretro`, `render-hqx` (optional), with `platform-api` (chain of a display request) | `REQ-FILTER-001` to `REQ-FILTER-008`, `REQ-DISPLAY-004`, `REQ-DISPLAY-005`, `REQ-DISPLAY-008` |
| [`audio-short-and-long-sounds.md`](audio-short-and-long-sounds.md) | Available | `audio-api`, `audio-mixer`, `audio-javasound`, `audio-android`, `audio-codec-ogg`, `audio-codec-mp3` | `REQ-AUDIO-001` to `REQ-AUDIO-013`, `REQ-AUDIO-017`, `REQ-RES-004`, `REQ-RES-005` |
| [`ecs.md`](ecs.md) | Available | `ecs` | `REQ-ECS-001` to `REQ-ECS-013`, `REQ-WORLD-001`, `REQ-OBJ-001`, `REQ-OBJ-002`, `REQ-DET-001`, `REQ-DET-003`, `REQ-RT-007`, `REQ-DEF-001`, `REQ-DEF-002`, `REQ-EDIT-004`, `REQ-EDIT-008`, `REQ-EDIT-012` |
| [`standard-traits.md`](standard-traits.md) | Available | `traits`, `physics` | `REQ-STD-001` to `REQ-STD-008`, `REQ-STD-010` to `REQ-STD-013`, `REQ-PHYS-001`, `REQ-TRAIT-001`, `REQ-TRAIT-002`, `REQ-RT-007`, `REQ-DEF-002` |
| [`tile-map.md`](tile-map.md) | Available | `tilemap` | `REQ-MAP-001` to `REQ-MAP-011`, `REQ-MAP-020` |
| [`camera.md`](camera.md) | Available | `camera` | `REQ-CAM-001` to `REQ-CAM-012` |
| [`composition.md`](composition.md) | Available | `composition`, `launcher-awt`, `launcher-lwjgl`, `launcher-desktop`, `launcher-android` | `REQ-PLATFORM-002`, `REQ-PLATFORM-003`, `REQ-PLATFORM-006`, `REQ-SCENE-001`, `REQ-CAM-004`, `REQ-CAM-009`, `REQ-MP-001`, `REQ-RT-001`, `REQ-RT-002`, `REQ-RT-006`, `REQ-AUDIO-011`, `REQ-MAP-005`, `REQ-MAP-008`, `REQ-EDIT-008` |
| [`input.md`](input.md) | Available | `input-api`, `input-awt`, `input-glfw`, `input-sdl`, `input-android` | `REQ-IN-001` to `REQ-IN-021`, `REQ-MP-001`, `REQ-DET-001` |
| [`replay.md`](replay.md) | Available | `input-api` (`com.b3dgs.lionengine.input.replay`), `core` (`StateHash`) | `REQ-DET-004`, `REQ-DET-001`, `REQ-DET-002` |
| [`platform-lwjgl.md`](platform-lwjgl.md) | Available | `platform-lwjgl`, `input-glfw`, with `render-opengl`, `launcher-lwjgl` and `launcher-desktop` | `REQ-FE-001`, `REQ-FE-002`, `REQ-PLATFORM-002` to `REQ-PLATFORM-004`, `REQ-RT-008`, `REQ-DISPLAY-001` to `REQ-DISPLAY-008`, `REQ-FILTER-001` to `REQ-FILTER-004`, `REQ-IN-002` to `REQ-IN-005` |
| [`pathfinding.md`](pathfinding.md) | Available | `pathfinding` | `REQ-PATH-001` |
| [`android-frontend.md`](android-frontend.md) | Available | `platform-android`, `resources-android`, `graphics-android`, `input-android`, `audio-android`, `launcher-android`, with the shared `render-opengl`, `audio-mixer`, `audio-codec-ogg` and `audio-codec-mp3`; the applications `android/examples`, `android/showcase`, `android/verification` | `REQ-FE-001` to `REQ-FE-003`, `REQ-PLATFORM-002`, `REQ-PLATFORM-005`, `REQ-PLATFORM-006`, `REQ-PLATFORM-007`, `REQ-RT-008`, `REQ-RT-010`, `REQ-SPRITE-004`, `REQ-SPRITE-009`, `REQ-SPRITE-010`, `REQ-FILTER-002`, `REQ-FILTER-003`, `REQ-DISPLAY-001` to `REQ-DISPLAY-008`, `REQ-RES-002`, `REQ-IN-002`, `REQ-IN-007`, `REQ-AUDIO-001` to `REQ-AUDIO-003`, `REQ-NET-013`, `REQ-SAVE-004`, `REQ-PERF-002` and `REQ-ECS-009` on Android |
| [`ios-frontend.md`](ios-frontend.md) | Available | `platform-ios`, `input-ios`, `audio-ios`, `graphics-ios`, `launcher-ios`, with the shared `render-opengl`, `audio-mixer`, `audio-codec-ogg` and `audio-codec-mp3`; the applications `ios/examples`, `ios/verification` | `REQ-PLATFORM-008`, `REQ-FE-001` to `REQ-FE-003`, `REQ-PLATFORM-002`, `REQ-PLATFORM-005` to `REQ-PLATFORM-007`, `REQ-SPRITE-009`, `REQ-IN-002`, `REQ-IN-004`, `REQ-IN-005`, `REQ-IN-008`, `REQ-AUDIO-001` to `REQ-AUDIO-003` |
| [`web-frontend.md`](web-frontend.md) | Available | `platform-web`, `input-web`, `audio-web`, `graphics-web`, `resources-web`, `launcher-web`, `network-web` ([`web-requests.md`](web-requests.md)), `classlib-web`, with the shared `render-opengl`, `audio-mixer`, `audio-codec-ogg` and `audio-codec-mp3`; the applications `web/examples`, `web/showcase`, `web/verification` | `REQ-PLATFORM-009`, `REQ-FE-001` to `REQ-FE-003`, `REQ-PLATFORM-002` to `REQ-PLATFORM-004`, `REQ-PLATFORM-006`, `REQ-SPRITE-009`, `REQ-IN-002`, `REQ-IN-004`, `REQ-IN-005`, `REQ-IN-008`, `REQ-AUDIO-001` to `REQ-AUDIO-003`, `REQ-RES-001` |
| [`network.md`](network.md) | Available | `network`, `platform-api` and `platform-android` (the multicast lock) | `REQ-NET-001` to `REQ-NET-018`, `REQ-NET-021`, `REQ-NET-022` |
| [`web-requests.md`](web-requests.md) | Available | `network` (`com.b3dgs.lionengine.network.http`, `com.b3dgs.lionengine.network.websocket`), `network-web` | `REQ-NET-019`, `REQ-NET-020` |
| [`multiplayer.md`](multiplayer.md) | Available | `multiplayer`, `traits` (the exclusion of the proxies) | `REQ-MP-002`, `REQ-MP-004` to `REQ-MP-015`, `REQ-MP-018`, `REQ-MP-019`, `REQ-STD-011`, `REQ-DET-001`, `REQ-DET-002` |
| [`lockstep.md`](lockstep.md) | Available | `multiplayer` (`com.b3dgs.lionengine.multiplayer.lockstep`) | `REQ-MP-016`, `REQ-MP-017`, `REQ-DET-001`, `REQ-DET-002` |
| [`inventory.md`](inventory.md) | Available | `inventory` | `REQ-INV-001` to `REQ-INV-010`, `REQ-INV-016` |
| [`inventory-ui.md`](inventory-ui.md) | Available | `inventory-ui` | `REQ-INV-011` to `REQ-INV-015`, `REQ-UI-011` |
| [`save-data.md`](save-data.md) | Available | `core` (JSON writer, parameters that write), `resources`, `resources-android`, `composition`, `showcase` | `REQ-SAVE-001` to `REQ-SAVE-008` |
| [`timing-and-tweens.md`](timing-and-tweens.md) | Available | `core` | `REQ-TWEEN-001` to `REQ-TWEEN-004` |
| [`text.md`](text.md) | Available | `graphics`, `core` (the order of a text) | `REQ-TEXT-001` to `REQ-TEXT-009`, `REQ-SPRITE-011` |
| [`ui-widgets.md`](ui-widgets.md) | Available | `ui`; the package `ui.file` in [`interface-pages.md`](interface-pages.md) | `REQ-UI-001` to `REQ-UI-009`, `REQ-UI-011` |
| [`interface-pages.md`](interface-pages.md) | Available | `ui` (package `ui.file`), `edit` (changes, package `edit.page`), `edit-live` (in the running game), `editor` (view), `editor-swing` (tab) | `REQ-UI-010`, `REQ-EDIT-017`, `REQ-EDIT-018`, `REQ-EDIT-006`, `REQ-EDIT-012` |
| [`frame-capture.md`](frame-capture.md) | Available | `render-api`, `render-awt`, `render-opengl`, `graphics` | `REQ-FE-004`, `REQ-FE-003`, `REQ-DISPLAY-006`, `REQ-DISPLAY-010`, `REQ-SAVE-002`, `REQ-PERF-001` |
| [`take-recording.md`](take-recording.md) | Available | `test-support` | `REQ-TEST-001` |
| [`localization.md`](localization.md) | Available | `core` (the table, the plural rules), `resources` (the loader) | `REQ-L10N-001` to `REQ-L10N-003` |
| [`lights-and-layer-effects.md`](lights-and-layer-effects.md) | Available | `render-api`, `render-awt`, `render-opengl`, `graphics` and `tilemap` (the helpers, the shadows of the walls), `test-support` (the recording) | `REQ-FILTER-009`, `REQ-SPRITE-016`, `REQ-SPRITE-017`, `REQ-SPRITE-023` |
| [`collision.md`](collision.md) | Available | `physics`, `traits`, `multiplayer` | `REQ-PHYS-001`, `REQ-PHYS-002`, `REQ-STD-005`, `REQ-STD-009` to `REQ-STD-012`, `REQ-STD-014` to `REQ-STD-017`, `REQ-STD-022`, `REQ-MAP-008`, `REQ-MAP-009`, `REQ-DET-001`, `REQ-PERF-001` |
| [`rigid-bodies.md`](rigid-bodies.md) | Available | `physics` (shapes, mass, manifolds), `dynamics` (optional), `traits`, `multiplayer` (the codec), `examples`; `showcase` (Fox Hop, Windfall Ridge) | `REQ-PHYS-003`, `REQ-PHYS-004`, `REQ-DYN-001` to `REQ-DYN-007` |
| [`particles.md`](particles.md) | Available | `graphics`, `scenery` | `REQ-PART-001` to `REQ-PART-015` |
| [`texture-atlas.md`](texture-atlas.md) | Available | `graphics`; the command `pack` in `editor`; its drawers in `tilemap`, `scenery`, `ui`, `inventory-ui` | `REQ-ATLAS-001` to `REQ-ATLAS-006` |
| [`audio-pan-pitch-and-filters.md`](audio-pan-pitch-and-filters.md) | Available | `audio-api`, `audio-mixer`, `audio-javasound`, `audio-android` | `REQ-AUDIO-009`, `REQ-AUDIO-012`, `REQ-AUDIO-014` to `REQ-AUDIO-016`, `REQ-AUDIO-018` |
| [`audio-codec-sc68.md`](audio-codec-sc68.md) | Available | `audio-codec-sc68` | `REQ-AUDIO-002`, `REQ-AUDIO-006`, `REQ-AUDIO-009`, `REQ-AUDIO-011` |
| [`audio-codec-adplug.md`](audio-codec-adplug.md) | Available | `audio-codec-adplug` | `REQ-AUDIO-002`, `REQ-AUDIO-006`, `REQ-AUDIO-009` |
| [`audio-codec-adlmidi.md`](audio-codec-adlmidi.md) | Available | `audio-codec-adlmidi` | `REQ-AUDIO-002`, `REQ-AUDIO-006`, `REQ-AUDIO-009` |
| [`debug-overlay.md`](debug-overlay.md) | Available | `debug`, `render-api`, `ecs` | `REQ-DEBUG-001` to `REQ-DEBUG-004`, `REQ-DEBUG-006`, `REQ-PERF-001`, `REQ-SPRITE-015`, `REQ-CORE-006` |
| [`tile-map-extensions.md`](tile-map-extensions.md) | Available | `tilemap`, `physics`, `traits` | `REQ-MAP-012` to `REQ-MAP-019`, `REQ-STD-018`, `REQ-MAP-004`, `REQ-MAP-011` |
| [`map-shapes.md`](map-shapes.md) | Available | none of its own; extends `tilemap`, `pathfinding`, `level`, `composition`, `edit`, `edit-live`, `editor`, `editor-swing` | `REQ-MAP-026` to `REQ-MAP-030`, `REQ-PATH-006`, `REQ-SPRITE-023` |
| [`review-follow-ups.md`](review-follow-ups.md) | Available | `audio-mixer`, `input-api`, `render-awt`, `render-opengl`, `core` (its test JAR), the structural scripts | `REQ-PERF-001`, `REQ-PERF-002`, `REQ-CORE-005`, `REQ-TECH-006` |
| [`game-ai.md`](game-ai.md) | Available | `pathfinding`, `core`, `graphics`, `traits` | `REQ-PATH-002` to `REQ-PATH-005`, `REQ-FSM-001`, `REQ-FSM-002`, `REQ-ANIM-004`, `REQ-STD-019` to `REQ-STD-021` |
| [`raster-effects.md`](raster-effects.md) | Available | `graphics`, `scenery` (the line scroll, the raster of the layers), `render-api`, `render-awt`, `render-opengl`, `test-support`, `tilemap`, `examples` | `REQ-RASTER-001` to `REQ-RASTER-005`, `REQ-RASTER-008`, `REQ-RASTER-010` |
| [`two-and-a-half-d.md`](two-and-a-half-d.md) | Available | `camera`, `scenery`, `traits`, `composition` | `REQ-DEPTH-001` to `REQ-DEPTH-006` |
| [`perspective-floor.md`](perspective-floor.md) | Available | `scenery`, `render-api`, `render-awt`, `render-opengl`, `test-support` | `REQ-FLOOR-001` to `REQ-FLOOR-004`, `REQ-RASTER-002` |
| [`real-time-strategy.md`](real-time-strategy.md) | Available | `showcase` (package `bog`), `android/showcase`; the game uses `network` and `multiplayer` | `REQ-PATH-003` to `REQ-PATH-005`, `REQ-STD-021`, `REQ-MAP-004`, `REQ-MAP-011`, `REQ-MAP-016`, `REQ-MAP-017`, `REQ-UI-007`, `REQ-UI-008`, `REQ-UI-009`, `REQ-UI-010`, `REQ-PLATFORM-004`, `REQ-PLATFORM-005` |
| [`editor.md`](editor.md) | Available | `level`, `edit`, `edit-live`, `edit-session`, `editor`, `editor-swing`, `showcase-editor` | `REQ-EDIT-001` to `REQ-EDIT-018` |
| [`parameter-schemas.md`](parameter-schemas.md) | Available | `core`, with the schemas of `ecs`, `traits`, `dynamics`, `graphics`, `tilemap`, `scenery`, `level`, `inventory`, `inventory-ui`, `input-api`, `edit` | `REQ-EDIT-002`, `REQ-DEF-001`, `REQ-DEF-002`, `REQ-DEF-003`, `REQ-RT-007` |
| [`editor-command-line.md`](editor-command-line.md) | Available | `editor`, `showcase-editor`, `examples`; the format readers of the engine modules publish their schema | `REQ-EDIT-010`, `REQ-EDIT-001`, `REQ-EDIT-012` |
| [`edit-documents.md`](edit-documents.md) | Available | `edit`; the round trip and the command `apply` in `editor`, `showcase-editor` | `REQ-EDIT-007`, `REQ-EDIT-003`, `REQ-EDIT-001`, `REQ-EDIT-010` |
| [`in-game-editor.md`](in-game-editor.md) | Available | `edit-live`; its engine parts in `ui`, `graphics`, `ecs`, `scenery`, `level`; Fox Hop in `showcase`, `showcase-editor`, `android/showcase` | `REQ-EDIT-004`, `REQ-EDIT-005`, `REQ-EDIT-007`, `REQ-EDIT-018` |
| [`background-file.md`](background-file.md) | Available | `scenery`, `edit-live`, `editor` | `REQ-DEF-001`, `REQ-DEF-002`, `REQ-DEF-004`, `REQ-DEF-005`, `REQ-EDIT-002` to `REQ-EDIT-005`, `REQ-EDIT-007` |
| [`desktop-editor.md`](desktop-editor.md) | Available | `editor` (workspace, inspector model, views, without a window), `editor-swing` (Swing components, launcher); used by `examples` and `showcase-editor` | `REQ-EDIT-012`, `REQ-EDIT-006`, `REQ-EDIT-001`, `REQ-EDIT-003`, `REQ-EDIT-007`, `REQ-EDIT-010` |
| [`object-editors.md`](object-editors.md) | Available | `editor` (previews), `editor-swing` (tabs), with `ecs` (registry over another world) and `debug` (drawing of the shapes) | `REQ-EDIT-012`, `REQ-EDIT-006`, `REQ-DEBUG-004` |
| [`level-format.md`](level-format.md) | Available | `level` (the format), `tilemap` (the tileset file), `ecs` (the values over an object file), `composition` (the objects of a level), `edit` (the operations), `edit-live` (the running game), `editor` and `editor-swing` (the level tab, the importers) | `REQ-EDIT-003`, `REQ-EDIT-004`, `REQ-EDIT-006`, `REQ-EDIT-008`, `REQ-EDIT-010`, `REQ-EDIT-012`, `REQ-MAP-020` |
| [`editor-attachment.md`](editor-attachment.md) | Available | `edit-session`, `editor`, `editor-swing`; its transport in `network`, the groups told in `edit-live`; used by `showcase`, `showcase-editor` and `android/showcase` | `REQ-EDIT-005`, `REQ-EDIT-004`, `REQ-EDIT-007`, `REQ-NET-002`, `REQ-NET-018` |
| [`player-editor.md`](player-editor.md) | Available | `edit-live` | `REQ-EDIT-005`, `REQ-EDIT-004`, `REQ-EDIT-007`, `REQ-EDIT-002`, `REQ-SAVE-005` |
| [`editor-agents.md`](editor-agents.md) | Available | `editor`; the launchers of `showcase-editor` and `examples` | `REQ-EDIT-010`, `REQ-EDIT-006`, `REQ-EDIT-001`, `REQ-EDIT-007` |
| [`editor-distribution.md`](editor-distribution.md) | Available | none of the engine; `scripts/package-editor.sh`, `.github/workflows/editor-desktop.yml` | `REQ-EDIT-011` |
| [`playtest-bots.md`](playtest-bots.md) | Available | `editor`, `examples`; `showcase`, `showcase-editor` (the scripts of Fox Hop) | `REQ-EDIT-013`, `REQ-EDIT-010` |
| [`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md) | Available | `physics`, `tilemap`, `traits`, `level` | `REQ-MAP-021` to `REQ-MAP-023`, `REQ-STD-023` |
| [`ropes-and-climbing-edges.md`](ropes-and-climbing-edges.md) | Available | `traits`, `examples` | `REQ-STD-024` |
| [`projectiles-checkpoints-and-exits.md`](projectiles-checkpoints-and-exits.md) | Available | `traits`, `level`, `composition`, `examples` | `REQ-STD-025`, `REQ-EDIT-014` |
| [`debug-tiles-and-markers.md`](debug-tiles-and-markers.md) | Available | `debug` | `REQ-DEBUG-005`, `REQ-DEBUG-004`, `REQ-RT-006` |
| [`reference-checks.md`](reference-checks.md) | Available | `graphics`, `examples` | `REQ-FE-005`, `REQ-EDIT-013` (the rate of a playtest) |
| [`learnt-tiling-and-blocks.md`](learnt-tiling-and-blocks.md) | Available | `tilemap`, `level` (the blocks file) | `REQ-MAP-024`, `REQ-MAP-025` |
| [`level-editor-blocks-stage-map-and-picture-import.md`](level-editor-blocks-stage-map-and-picture-import.md) | Available | `editor` (the logic, headless), `editor-swing` (the components), `edit` (the operations of a level document), `edit-live` (the live reloader) | `REQ-EDIT-015`, `REQ-EDIT-016` |
| [`themes.md`](themes.md) | Available | `scenery`, `editor`, `editor-swing` | `REQ-RASTER-006`, `REQ-RASTER-007`, `REQ-RASTER-009`, `REQ-RASTER-011` |
| [`level-streaming.md`](level-streaming.md) | Available | `level` (the preload), `composition` (the change) | `REQ-SCENE-009` |

<!-- generated:end feature-pages -->

## What remains

The pages that are not *Available*, those the owner ranked first.

<!-- generated:begin remaining-work (do not edit: the sources are the head and the batch-status block of each feature page; run python3 -I scripts/generate-docs.py) -->

None: every page is *Available*.

<!-- generated:end remaining-work -->

No phase is left ([`../roadmap.md`](../roadmap.md)). Waiting for the owner: the device measures ([`review-follow-ups.md`](review-follow-ups.md), the Android benchmark of [`ecs.md`](ecs.md)) and the images of the editor for Windows and macOS ([`editor-distribution.md`](editor-distribution.md)).

Every page here is summarized for readers in [`../engine-features.md`](../engine-features.md); a batch that changes a capability updates that summary too (checked by `scripts/check-docs.py` for links).

Every module has its page, and a page that extends modules of other pages names them in its head. New pages start from [`../templates/FEATURE-TEMPLATE.md`](../templates/FEATURE-TEMPLATE.md).
