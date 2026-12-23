# Feature pages

**Status: VALIDATED — index of the feature pages, in implementation order. A batch starts from its feature page.**

A feature page is the entry point of an implementation batch: it restates every requirement, default value and rule the batch needs, and links the ADRs that justify them. An agent implements from the page; it reads the ADRs only to understand why. If the page and an ADR disagree, the ADR wins and the page is fixed in the same pull request (see [`../documentation.md`](../documentation.md), "Which document wins").

The two tables and the "Next batch" pointer below are generated ([ADR-0218](../decisions/0218-generated-shared-documents-reserved-ids-and-parallel-batches.md)) from the `batch-status` block at the end of each page (an HTML comment, visible in the source of the page): edit the block of the page, then run `python3 -I scripts/generate-docs.py`; `scripts/check-docs.py` fails while a table differs from the blocks.

<!-- generated:begin feature-pages (do not edit: the sources are the batch-status blocks at the end of the feature pages; run python3 -I scripts/generate-docs.py) -->

| Phase | Page | Modules | Requirements |
|---|---|---|---|
| 0 | [`build-skeleton.md`](build-skeleton.md) | all (empty), `android/` | REQ-TECH-*, REQ-CORE-003, REQ-CORE-005, REQ-DOC-* |
| 0 | [`contract-skeleton.md`](contract-skeleton.md) | `core`, `runtime`, `resources`, `render-api`, `platform-api` (cross-module contracts of [`../architecture/interfaces.md`](../architecture/interfaces.md)) | REQ-CORE-003, REQ-CORE-004, REQ-CORE-005, REQ-TECH-006, REQ-TECH-008 |
| 1 | [`core-foundation.md`](core-foundation.md) | `core` | REQ-CORE-006, REQ-DEF-*, REQ-RT-007, REQ-DET-003 |
| 1–2 | [`game-loop.md`](game-loop.md) | `runtime` | REQ-LOOP-*, REQ-RT-001 to REQ-RT-004, REQ-RT-009, REQ-RT-010 |
| 1–2 | [`scenes.md`](scenes.md) | `runtime` | REQ-SCENE-* |
| 1 | [`resources.md`](resources.md) | `resources`, `resources-android` | REQ-RES-* |
| 1–2 | [`platform-and-rendering.md`](platform-and-rendering.md) | `platform-api`, `render-api`, `platform-awt`, `render-awt`, `test-support`; `platform-lwjgl` (batch 9); `platform-android` (batch 10); `render-opengl` (batch 11) | REQ-FE-*, REQ-PLATFORM-*, REQ-RT-008, REQ-SPRITE-010, REQ-SPRITE-014, REQ-SPRITE-015, REQ-SPRITE-018 |
| 2 | [`sprite-sheet.md`](sprite-sheet.md) | `graphics`, `graphics-imageio`, `graphics-android` | REQ-SHEET-*, REQ-SPRITE-009 |
| 2 | [`sprite.md`](sprite.md) | `graphics`, `scenery` | REQ-SPRITE-* |
| 2 | [`animated-sprite.md`](animated-sprite.md) | `graphics` | REQ-ANIM-* |
| 2 | [`display-modes.md`](display-modes.md) | `platform-api`, `platform-awt`, `render-api`, `render-awt`, `render-opengl` | REQ-DISPLAY-* |
| 2 | [`output-filtering.md`](output-filtering.md) | `render-api`, `render-awt`, `render-opengl`, `render-libretro` | REQ-FILTER-* |
| 2 | [`audio-short-and-long-sounds.md`](audio-short-and-long-sounds.md) | `audio-api`, `audio-*` | REQ-AUDIO-* |
| 3 | [`ecs.md`](ecs.md) | `ecs` | REQ-ECS-*, REQ-WORLD-001 |
| 3 | [`standard-traits.md`](standard-traits.md) | `traits`, `physics` | REQ-STD-*, REQ-PHYS-001 |
| 3 | [`tile-map.md`](tile-map.md) | `tilemap` | REQ-MAP-* |
| 3 | [`camera.md`](camera.md) | `camera` | REQ-CAM-* |
| 3 | [`composition.md`](composition.md) | `composition`; `platform-api` and the platforms for the lifecycle listener; `launcher-awt`, `launcher-lwjgl`, `launcher-android` (ADR-0487) | REQ-PLATFORM-002, REQ-PLATFORM-006, REQ-SCENE-001, REQ-CAM-004, REQ-MP-001, REQ-MAP-005, REQ-MAP-008 |
| 3–4 | [`input.md`](input.md) | `input-api`, `input-awt`, `input-sdl`, `input-android`; `input-glfw` (batch 11) | REQ-IN-* |
| 4 | [`platform-lwjgl.md`](platform-lwjgl.md) | `platform-lwjgl`, `render-opengl`, `input-glfw` | REQ-FE-001, REQ-FE-002, REQ-PLATFORM-001, REQ-PLATFORM-002, REQ-RT-008, REQ-DISPLAY-*, REQ-FILTER-002, REQ-FILTER-003, REQ-IN-002 to REQ-IN-005 on the LWJGL platform |
| 4 | [`pathfinding.md`](pathfinding.md) | `pathfinding` | REQ-PATH-001 |
| 4 | [`android-frontend.md`](android-frontend.md) | `render-opengl`, `platform-android`, `resources-android`, `graphics-android`, `input-android`, `audio-android` (with the shared `audio-mixer`), `launcher-android`, `android/examples`, `android/showcase` | REQ-FE-001 to REQ-FE-003, REQ-PLATFORM-002, REQ-RES-002, REQ-SPRITE-009, REQ-IN-002, REQ-AUDIO-001 to REQ-AUDIO-003, REQ-PERF-002 and REQ-ECS-009 on Android |
| 5 | [`network.md`](network.md) | `network` | REQ-NET-* |
| 5 | [`multiplayer.md`](multiplayer.md) | `multiplayer`, `traits` | REQ-MP-004 to REQ-MP-015, REQ-STD-011 |
| 5 | [`inventory.md`](inventory.md) | `inventory` (new) | REQ-INV-001 to REQ-INV-010, REQ-INV-016 |
| 5 | [`inventory-ui.md`](inventory-ui.md) | `inventory-ui` (new) | REQ-INV-011 to REQ-INV-015 |
| 5–6 | [`save-data.md`](save-data.md) | `core`, `resources`, `resources-android`, `composition`, `showcase` | REQ-SAVE-* |
| 5–6 | [`timing-and-tweens.md`](timing-and-tweens.md) | `core`, `camera` | REQ-TWEEN-001 to REQ-TWEEN-003 |
| 5–6 | [`text.md`](text.md) | `graphics`, `examples` | REQ-TEXT-001 to REQ-TEXT-003 |
| 5–6 | [`ui-widgets.md`](ui-widgets.md) | `ui`, `examples`, `showcase` | REQ-UI-001 to REQ-UI-008 |
| 5–6 | [`frame-capture.md`](frame-capture.md) | `render-api`, `render-awt`, `render-opengl`, `platform-lwjgl`, `platform-android`, `test-support`, `graphics`, `examples` | REQ-FE-004 |
| 5–6 | [`localization.md`](localization.md) | `core`, `resources`, `examples` | REQ-L10N-001 to REQ-L10N-003 |
| 5–6 | [`lights-and-layer-effects.md`](lights-and-layer-effects.md) | `render-api`, `render-awt`, `render-opengl`, `test-support`, `graphics`, `tilemap`, `examples` | REQ-FILTER-009, REQ-SPRITE-016, REQ-SPRITE-017 |
| 5–6 | [`collision.md`](collision.md) | `physics`, `traits`, `multiplayer`, `examples`; optional: `showcase` | REQ-PHYS-002, REQ-STD-014 to REQ-STD-017, REQ-STD-022 |
| after 5 | [`rigid-bodies.md`](rigid-bodies.md) | `physics`, `dynamics` (optional), `traits`, `multiplayer`, `examples`; optional: `showcase` | REQ-PHYS-003, REQ-DYN-* |
| 5–6 | [`particles.md`](particles.md) | `graphics`, `examples`, `showcase` | REQ-PART-001 to REQ-PART-004 |
| 5–6 | [`texture-atlas.md`](texture-atlas.md) | `graphics`, `tilemap`, `ui`, `inventory-ui`, `examples`; optional: `showcase` | REQ-ATLAS-001 to REQ-ATLAS-004 |
| 5–6 | [`audio-pan-pitch-and-filters.md`](audio-pan-pitch-and-filters.md) | `audio-api`, `audio-mixer`, `audio-javasound`, `audio-android`, `examples` | REQ-AUDIO-014 to REQ-AUDIO-016 |
| 5–6 | [`audio-codec-sc68.md`](audio-codec-sc68.md) | `audio-codec-sc68`, `audio-api`, `examples`, `android/verification` | REQ-AUDIO-002, REQ-AUDIO-006 |
| 5–6 | [`audio-codec-adplug.md`](audio-codec-adplug.md) | `audio-codec-adplug`, `examples`, `android/verification` | REQ-AUDIO-002, REQ-AUDIO-006 |
| 5–6 | [`audio-codec-adlmidi.md`](audio-codec-adlmidi.md) | `audio-codec-adlmidi`, `examples`, `android/verification` | REQ-AUDIO-002, REQ-AUDIO-006 |
| 5–6 | [`debug-overlay.md`](debug-overlay.md) | `debug` (new), `render-api`, `render-awt`, `render-opengl`, `test-support`, `examples`, `showcase` | REQ-DEBUG-001 to REQ-DEBUG-004 |
| 5–6 | [`tile-map-extensions.md`](tile-map-extensions.md) | `tilemap`, `physics`, `traits`, `examples`; optional: `showcase` | REQ-MAP-012 to REQ-MAP-019, REQ-STD-018; REQ-MAP-004 and REQ-MAP-011 (batch 10) |
| 5–6 | [`review-follow-ups.md`](review-follow-ups.md) | one per batch: `audio-mixer`, `render-opengl`, `render-awt`, `input-api`, the test fixtures, `scripts/`, `docs/`, the tests of the decoders | REQ-PERF-001, REQ-PERF-002, REQ-CORE-005, REQ-TECH-006 (no new requirement) |
| 5–6 | [`game-ai.md`](game-ai.md) | `pathfinding`, `core`, `graphics`, `traits` | REQ-PATH-002, REQ-FSM-001, REQ-ANIM-004, REQ-STD-019, REQ-STD-020, REQ-PATH-003, REQ-PATH-004, REQ-PATH-005, REQ-STD-021 |
| 5–6 | [`raster-effects.md`](raster-effects.md) | `graphics`, `scenery`, `render-api`, `render-awt`, `render-opengl`, `test-support`, `tilemap`, `examples` | REQ-RASTER-001 to REQ-RASTER-005, REQ-RASTER-008 |
| 5–6 | [`two-and-a-half-d.md`](two-and-a-half-d.md) | `camera`, `scenery`, `traits`, `composition`, `render-awt`, `examples` | REQ-DEPTH-001 to REQ-DEPTH-005 |
| 5–6 | [`perspective-floor.md`](perspective-floor.md) | `scenery`, `render-api`, `render-awt`, `render-opengl`, `test-support`, `examples` | REQ-FLOOR-001 to REQ-FLOOR-003 |
| 6 | [`real-time-strategy.md`](real-time-strategy.md) | `showcase`, `android/showcase`; from batch 6 `network`, `multiplayer` | REQ-PATH-003 to REQ-PATH-005, REQ-STD-021, REQ-MAP-016, REQ-MAP-017, REQ-UI-007, REQ-UI-008, REQ-PLATFORM-004; for batch 8 REQ-PLATFORM-005, REQ-MAP-004 and REQ-MAP-011 (by the engine batches of their pages) |
| E0–E7 | [`editor.md`](editor.md) | `level`, `edit`, `edit-live`, `edit-session`, `editor`, `editor-swing` (overview; the batches are on the page of each phase) | REQ-EDIT-001 to REQ-EDIT-012 |
| E1 | [`parameter-schemas.md`](parameter-schemas.md) | `core`, `ecs`, `traits`, `graphics`, `tilemap`, `ui`, `inventory`, `inventory-ui`, `input-api`, `dynamics`, `examples` | REQ-EDIT-002 |
| E1 | [`editor-command-line.md`](editor-command-line.md) | `editor`; batch 2 `ecs`, `graphics`, `tilemap`, `inventory`, `inventory-ui`, `input-api`; batch 3 `core`, `examples`, `showcase`, `showcase-editor`; batch 4 the `linux` job of `build.yml` | REQ-EDIT-010, REQ-EDIT-001, REQ-EDIT-012 |
| E2 | [`edit-documents.md`](edit-documents.md) | `edit`; batch 4 `editor`, `showcase-editor`; batch 5 `editor` | REQ-EDIT-007, REQ-EDIT-003, REQ-EDIT-001, REQ-EDIT-010 |
| E2 | [`in-game-editor.md`](in-game-editor.md) | `edit-live`; batch 1 `ui`; batch 2 `graphics`; batch 3 `ecs`; batches 4 and 5 `examples`; batch 6 `showcase`, `showcase-editor`; batch 7 `android/showcase`; batch 8 `graphics`, `examples` | REQ-EDIT-004, REQ-EDIT-005, REQ-EDIT-007 |
| E2 | [`background-file.md`](background-file.md) | batch 1 `scenery`, `core`, `editor`, `examples`; batch 2 `edit-live`; batch 3 `edit-live`, `examples`; batch 4 `showcase`; batch 5 `scenery`, `editor`, `examples`; batch 6 `edit-live`, `showcase` | REQ-EDIT-002, REQ-EDIT-003, REQ-EDIT-004, REQ-DEF-002, REQ-DEF-004, REQ-DEF-005 |
| E3 | [`desktop-editor.md`](desktop-editor.md) | `editor`, `editor-swing` (new, batch 4); batch 2 `edit`, `edit-live`; batches 7 and 8 `examples`; batch 8 `showcase-editor` | REQ-EDIT-006, REQ-EDIT-012 |
| E4 | [`object-editors.md`](object-editors.md) | `editor`, `editor-swing`; batch 1 `ecs`; batch 2 `debug`; batches 4, 5 and 8 `examples`; batch 8 `showcase-editor` | REQ-EDIT-012, REQ-EDIT-006, REQ-DEBUG-004 |
| E5 | [`level-format.md`](level-format.md) | new `level`; `editor`, `editor-swing`, `edit`, `edit-live`; batch 1 `tilemap`; batch 2 `ecs`; batch 5 `composition`; `examples`; batches 13 and 14 `showcase`, `showcase-editor` | REQ-EDIT-008, REQ-EDIT-003, REQ-EDIT-010, REQ-EDIT-006, REQ-EDIT-004 |
| E6 | [`editor-attachment.md`](editor-attachment.md) | new `edit-session`; `editor`, `editor-swing`; batch 1 `network`; batch 2 `edit-live`; `examples`; batches 6 and 7 `showcase`, `showcase-editor`, `android/showcase`; batch 8 `scripts`, `android/showcase` | REQ-EDIT-005, REQ-EDIT-004, REQ-EDIT-007, REQ-NET-002 |
| E7 | [`player-editor.md`](player-editor.md) | `edit-live`; `examples`; batch 4 `showcase`; batch 5 `android/showcase` | REQ-EDIT-005, REQ-EDIT-004, REQ-EDIT-007, REQ-EDIT-002 |
| E7 | [`editor-agents.md`](editor-agents.md) | `editor`; batch 3 `showcase-editor` | REQ-EDIT-010, REQ-EDIT-006 |
| E7 | [`editor-distribution.md`](editor-distribution.md) | none of the engine; `scripts`, `.github/workflows` | REQ-EDIT-011 |
| later (editor) | [`playtest-bots.md`](playtest-bots.md) | `editor`, `examples`; batch 3 `showcase`, `showcase-editor` | REQ-EDIT-013, REQ-EDIT-010 |
| 6 | [`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md) | `physics`, `tilemap`, `traits`, `level`, `examples` | REQ-MAP-021 to REQ-MAP-023, REQ-STD-023 |
| 6 | [`ropes-and-climbing-edges.md`](ropes-and-climbing-edges.md) | `traits`, `examples` | REQ-STD-024 |
| 6 | [`projectiles-checkpoints-and-exits.md`](projectiles-checkpoints-and-exits.md) | `traits`, `level`, `composition`, `examples` | REQ-STD-025, REQ-EDIT-014 |
| 6 | [`debug-tiles-and-markers.md`](debug-tiles-and-markers.md) | `debug`, `examples` | REQ-DEBUG-005 |
| 6 | [`reference-checks.md`](reference-checks.md) | `graphics`, `editor`, `examples` | REQ-FE-005, REQ-EDIT-013 (amended) |
| 6 | [`learnt-tiling-and-blocks.md`](learnt-tiling-and-blocks.md) | `tilemap`, `level`, `examples` | REQ-MAP-024, REQ-MAP-025 |
| 6, editor | [`level-editor-blocks-stage-map-and-picture-import.md`](level-editor-blocks-stage-map-and-picture-import.md) | `editor`, `editor-swing`, `edit`, `edit-live`, `examples` | REQ-EDIT-015, REQ-EDIT-016 |
| 6, E3 | [`themes.md`](themes.md) | batch 1 `scenery`, `editor`, `examples`; batch 2 `editor`, `editor-swing` | REQ-RASTER-006, REQ-RASTER-007 |
| 6 | [`level-streaming.md`](level-streaming.md) | `level`, `composition`, `examples` | REQ-SCENE-009 |

<!-- generated:end feature-pages -->

## Batch status

Where the implementation stands, batch by batch: the numbers are those of the "Batches" section of each page. A batch updates the `batch-status` block at the end of its own page (`done`, `remaining`, and `next-rank` while the page has a batch to take next) in the pull request that implements it, so the merged table always tells the next agent where to start; it never edits the tables or the pointer here. Details of a finished batch are in the "State" section of its page. A row holds only the batch numbers with their date and ADR or pull request: what a batch delivered is written once, in that "State" section, never here. The ranks are the owner's: a batch changes the `next-rank` of its own page only (it drops it when the page has nothing left to take).

<!-- generated:begin next-batch (do not edit: the sources are the batch-status blocks at the end of the feature pages; run python3 -I scripts/generate-docs.py) -->

Next batch, by rank (the pages whose `batch-status` block has a `next-rank`, with their "Remaining" cell):

- none: no page has a `next-rank`; the owner chooses the next batch.

<!-- generated:end next-batch -->

Phase 6 (the first game, [`../roadmap.md`](../roadmap.md)) is the owner's to start. Waiting, not next: the device measures run by the owner ([`review-follow-ups.md`](review-follow-ups.md) batch 2, the Android benchmark of [`ecs.md`](ecs.md)), and the runs on a Mac (`OQ-174`, `OQ-189`, `OQ-190`, postponed by the owner on 2026-12-03). The batches before 2026-12-07 are in [`../batch-history.md`](../batch-history.md).

<!-- generated:begin batch-status (do not edit: the sources are the batch-status blocks at the end of the feature pages; run python3 -I scripts/generate-docs.py) -->

| Phase | Page | Batches | Done | Remaining |
|---|---|---|---|---|
| 0 | [`build-skeleton.md`](build-skeleton.md) | items 1 to 6 | all: Maven skeleton (2026-11-24), Android/DEX job (2026-11-25, #909) | none |
| 0 | [`contract-skeleton.md`](contract-skeleton.md) | 3 | 1 to 3 (2026-11-24) | none |
| 1 | [`core-foundation.md`](core-foundation.md) | 4 | 1 to 4 (2026-11-24) | none |
| 1–2 | [`game-loop.md`](game-loop.md) | 4 | 1 to 3 (2026-11-24), 4 (2026-11-26) | none |
| 1–2 | [`scenes.md`](scenes.md) | 4 | 1 (2026-11-24), 2 (2026-11-26, #935), 3 (2026-11-26, #936), 4 (2026-11-26, #937) | none |
| 1 | [`resources.md`](resources.md) | 5 | 1 and 2 (2026-11-24), 3 (2026-11-25), 4 (2026-12-01, ADR-0116: `resources-android`; 2026-12-06, ADR-0212: `ArchiveProvider`), 5 (2026-12-01, ADR-0140) | none |
| 1–2 | [`platform-and-rendering.md`](platform-and-rendering.md) | 11 | 1 and 2 (2026-11-24), 3 (2026-11-25), 4 (2026-12-01, ADR-0139), 5 (2026-12-02, ADR-0154), 6 (2026-12-02, ADR-0156), 7 (2026-12-06, ADR-0196, blend modes), 8 (2026-12-06, ADR-0197, drawn primitives), 9 (2026-12-08, ADR-0277, the hidden system cursor), 10 (2026-12-09, ADR-0293, whether a hardware keyboard is attached), 11 (2026-12-10, ADR-0351, the zoomed world view); the engine icon by default (2026-12-05, ADR-0187); the upright entries at their own size of `render-awt` without Java2D (2026-12-09, ADR-0300); the rotated entries and the scaled entries of the other blend modes of `render-awt` without Java2D (2026-12-09, ADR-0302); the bound on the frames `RecordingBackend` keeps (2026-12-13, ADR-0396) | none |
| 2 | [`sprite-sheet.md`](sprite-sheet.md) | 5 | 1 to 4 (2026-11-25), 5 (2026-11-30, ADR-0105), `graphics-android` (2026-12-01, ADR-0116), `GifDecoder` (2026-12-01, ADR-0120), in-game editor batch 8 (2026-12-11, the live reload of a sheet) | none |
| 2 | [`sprite.md`](sprite.md) | 7 | 1 to 3 (2026-11-26), 4 (2026-11-26, #931), 5 (2026-11-30, ADR-0111), 6 (2026-12-01, ADR-0136), 7 (2026-12-01, ADR-0142) | none; `REQ-SPRITE-004` parity on OpenGL and Android done with [`android-frontend.md`](android-frontend.md) batch 5 (ADR-0144) |
| 2 | [`animated-sprite.md`](animated-sprite.md) | 3 | 1 (2026-11-26, #932), 2 (2026-11-26, #933), 3 (2026-11-26, #934) | none |
| 2 | [`display-modes.md`](display-modes.md) | 6 | 1 (2026-11-26, #938), 2 (2026-11-26, #939), 3 (2026-11-26, #940), 4 (2026-11-26, #941), 5 (2026-11-30, ADR-0102), 6 (2026-12-20, ADR-0451); Java2D pipeline on Windows (2026-12-03, ADR-0165) | none |
| 2 | [`output-filtering.md`](output-filtering.md) | 6 | 1 (2026-11-26, #942), 2 (2026-11-26, #943), 3 (2026-11-26, #944), 4 (2026-12-01: the CRT, ADR-0127; `Scale2x` on the GPU, ADR-0144; 2026-12-03: the real `HQ2X` and `HQ3X`, ADR-0169), 5 (2026-12-01, ADR-0131), 6 (2026-12-01, ADR-0135) | none |
| 2 | [`audio-short-and-long-sounds.md`](audio-short-and-long-sounds.md) | 9 | 1 (2026-11-26, #945), 2 (2026-11-26, #948), 3 (2026-11-26, #949), 4 (2026-11-26, #950), 5 (2026-11-27, #951), 6 (2026-11-27, #952), 7 (2026-11-27, #956), review (2026-11-27, #957, ADR-0072), 8 (2026-11-27, ADR-0073), 9 (2026-12-01, ADR-0126) | none |
| 3 | [`ecs.md`](ecs.md) | 9 | 1 (2026-11-27, ADR-0074), 2 (2026-11-27, ADR-0075), 3 (2026-11-27, ADR-0076), 4 (2026-11-27, ADR-0077), 5 (2026-11-27, ADR-0078), 6 (2026-11-27, ADR-0079), 7 (2026-12-01, ADR-0134), 8 (2026-12-02, ADR-0157), 9 (2026-12-11, ADR-0335) | none (the Android benchmark, ADR-0145, is run by the owner on the reference device) |
| 3 | [`standard-traits.md`](standard-traits.md) | 9 | 1 (2026-11-28, ADR-0080), 2 (2026-11-28, ADR-0081), 3 (2026-11-28, ADR-0082), 4 (2026-11-28, ADR-0083), 5 (2026-11-28, ADR-0084), 6 (2026-11-28, ADR-0085), 7 (with batches 1 to 5), 8 (2026-12-01, ADR-0137), 9 (2026-12-01, ADR-0136) | none |
| 3 | [`tile-map.md`](tile-map.md) | 9 | 1 (2026-11-28, ADR-0086), 2 (2026-11-28, ADR-0087), 3 (2026-11-28, ADR-0088), 4 (2026-11-29, ADR-0089), 5 (2026-11-29, ADR-0090), 6 (2026-12-01, ADR-0132), 7 (2026-12-01, ADR-0136), 8 (2026-12-02, ADR-0158), 9 (2026-12-05, ADR-0182) | none; orientations, animated tiles, slopes and LDtk in [`tile-map-extensions.md`](tile-map-extensions.md) (ADR-0229) |
| 3 | [`camera.md`](camera.md) | 6 | 1 (2026-11-29, ADR-0091), 2 (2026-11-29, ADR-0092), 3 (2026-11-29, ADR-0093), 4 (2026-11-30, ADR-0094), 5 (2026-11-30, ADR-0095), 6 (2026-12-02, ADR-0156); the zoomed world view drawn from the camera, without a camera change (2026-12-10, ADR-0351) | none; rotation deferred (ADR-0029) |
| 3 | [`composition.md`](composition.md) | 5 | 1 (2026-12-02, ADR-0147), 2 (2026-12-02, ADR-0149), 3 (2026-12-02, ADR-0150), 4 (2026-12-02, ADR-0151), 5 (2026-12-02, ADR-0153) | none |
| 3–4 | [`input.md`](input.md) | 12 | 1 (2026-11-30, ADR-0096), 2 (2026-11-30, ADR-0097), 3 (2026-11-30, ADR-0098), 4 (2026-11-30, ADR-0099), 5 (2026-12-01, ADR-0122), 6 (2026-11-30, ADR-0111), 7 (2026-12-01, ADR-0121), 9 (2026-12-06, ADR-0202), 10 (2026-12-06, ADR-0205), 11 (2026-12-10, ADR-0351, the mouse wheel and the zoom keys), 12 (2026-12-10, ADR-0353, the pinch gesture) | none (batch 8, the shared pointer conversion, dropped by ADR-0159) |
| 4 | [`platform-lwjgl.md`](platform-lwjgl.md) | 3 | 1 (2026-12-01, ADR-0124), 2 (2026-12-01, ADR-0127), 3 (2026-12-01, ADR-0129); the showcase on it (2026-12-01, ADR-0138, ADR-0143) | none; macOS unverified (`OQ-190`, postponed by the owner on 2026-12-03) |
| 4 | [`pathfinding.md`](pathfinding.md) | 1 | 1 (2026-12-01, ADR-0141) | none; several goal areas by [`game-ai.md`](game-ai.md) batch 8; conditional searches stay in the game |
| 4 | [`android-frontend.md`](android-frontend.md) | 6 | 1 (2026-12-01, ADR-0114), 2 (2026-12-01, ADR-0116), 3 (2026-12-01, ADR-0122), 4 (2026-12-01, ADR-0126), 5 (2026-12-01, ADR-0144), 6 (2026-12-01, ADR-0145); Grim Hollow added to `android/showcase` (2026-12-05, ADR-0184); the showcase frame scaled with `FIT` on Android (2026-12-10, ADR-0317) | none |
| 5 | [`network.md`](network.md) | 7 | 1 (2026-11-30, ADR-0100), 2 (2026-11-30, ADR-0101), 3 (2026-11-30, ADR-0103), 4 (2026-11-30, ADR-0106), 5 (2026-11-30, ADR-0108), 6 (2026-11-30, ADR-0109), 7 (2026-12-01, ADR-0110) | none |
| 5 | [`multiplayer.md`](multiplayer.md) | 7 | 1 (2026-12-01, ADR-0113), 2 (2026-12-01, ADR-0115), 3 (2026-12-01, ADR-0118), 4 (2026-12-01, ADR-0123), 5 (2026-12-01, ADR-0125), 6 (2026-12-01, ADR-0128), 7 (2026-12-01, ADR-0130) | none |
| 5 | [`inventory.md`](inventory.md) | 4 | all: 1 (2026-12-04, ADR-0172), 2 (2026-12-04, ADR-0174), 3 (2026-12-04, ADR-0175), 4 (2026-12-04, ADR-0176) | none |
| 5 | [`inventory-ui.md`](inventory-ui.md) | 3 | all: 1 (2026-12-04, ADR-0177), 2 (2026-12-04, ADR-0178), 3 (2026-12-04, ADR-0179) | none; `OQ-205` resolved by the follow-up of 2026-12-04 (ADR-0180) |
| 5–6 | [`save-data.md`](save-data.md) | 4 | all: 1 to 4 (2026-12-05, ADR-0190 to ADR-0193) | none |
| 5–6 | [`timing-and-tweens.md`](timing-and-tweens.md) | 4 | 1, 2, 3, 4 (2026-12-05 and 2026-12-06, ADR-0194) | none; batch 4 moved the one-shot countdowns of five showcase games, the signed and overshoot-carrying ones stay |
| 5–6 | [`text.md`](text.md) | 4 | 1, 2, 3, 4 (2026-12-06, ADR-0195) | none; the page is done |
| 5–6 | [`ui-widgets.md`](ui-widgets.md) | 9 | 1 (2026-12-06, ADR-0201), 2 (2026-12-06, ADR-0203), 3 (2026-12-06, ADR-0207), 4 (2026-12-06, ADR-0216), 5 (2026-12-07, ADR-0222), 6 (2026-12-07, ADR-0225), 7 (2026-12-08, ADR-0276), 8 (2026-12-08, ADR-0281), 9 (2026-12-11, ADR-0347) | none |
| 5–6 | [`frame-capture.md`](frame-capture.md) | 4 | 1, 2, 3, 4 (2026-12-06, ADR-0199) | none; the showcase key (`F12`) stays optional |
| 5–6 | [`localization.md`](localization.md) | 1 | 1 (2026-12-06, ADR-0200) | none |
| 5–6 | [`lights-and-layer-effects.md`](lights-and-layer-effects.md) | 4 | 1, 2 (2026-12-06, ADR-0209), 3 (2026-12-07, ADR-0223), 4 (2026-12-07, ADR-0226) | none |
| 5–6 | [`collision.md`](collision.md) | 7 | 1 to 5 (2026-12-06, ADR-0210), 6 (2026-12-07, ADR-0210), 7 (2026-12-10, ADR-0312) | none |
| after 5 | [`rigid-bodies.md`](rigid-bodies.md) | 6 | 1 (2026-12-07, ADR-0224), 2 (2026-12-07, ADR-0227), 3 (2026-12-07, ADR-0233), 4 (2026-12-07, ADR-0239), 5 (2026-12-07, ADR-0257), 6 (2026-12-08, ADR-0266) | none |
| 5–6 | [`particles.md`](particles.md) | 3 | 1 (2026-12-06, ADR-0211), 2 (2026-12-06, ADR-0214), 3 (2026-12-07, Star Moth and Grim Hollow) | none |
| 5–6 | [`texture-atlas.md`](texture-atlas.md) | 4 | 1 (2026-12-07, ADR-0228), 2 (2026-12-07, ADR-0237), 3 (2026-12-07, ADR-0241), 4 (2026-12-07, Grim Hollow) | none |
| 5–6 | [`audio-pan-pitch-and-filters.md`](audio-pan-pitch-and-filters.md) | 2 | 1, 2 (2026-12-06, ADR-0213) | none |
| 5–6 | [`audio-codec-sc68.md`](audio-codec-sc68.md) | 5 | 1 (2026-12-11, ADR-0358), 2 (2026-12-11, ADR-0359), 3 (2026-12-11, Android verification), 4 (2026-12-20, replay rate, issue #1401), 5 (2026-12-21, loop at the restart position, issue #1405, ADR-0453) | none |
| 5–6 | [`audio-codec-adplug.md`](audio-codec-adplug.md) | 2 | 1 (2026-12-11, ADR-0368), 2 (2026-12-12, Android verification) | none |
| 5–6 | [`audio-codec-adlmidi.md`](audio-codec-adlmidi.md) | 2 | 1 (2026-12-12, ADR-0369), 2 (2026-12-12, Android verification) | none |
| 5–6 | [`debug-overlay.md`](debug-overlay.md) | 2 | 1 (2026-12-06, ADR-0215), 2 (2026-12-07, ADR-0215) | none |
| 5–6 | [`tile-map-extensions.md`](tile-map-extensions.md) | 12 | 1 (2026-12-07, ADR-0231), 2 (2026-12-07, ADR-0236), 3 (2026-12-07, ADR-0240), 4 (2026-12-07, ADR-0263), 5 (2026-12-08, ADR-0264), 6 (2026-12-08, ADR-0267), 7 (2026-12-08, ADR-0268), 8 (2026-12-08, ADR-0275), 9 (2026-12-08, ADR-0282), 10 (2026-12-09, ADR-0295), 11 (2026-12-10, ADR-0318), 12 (2026-12-10, ADR-0319) | none |
| 5–6 | [`review-follow-ups.md`](review-follow-ups.md) | 12 | 1 (2026-12-02, ADR-0160), 2 (2026-12-02, desktop part; the device measure by the owner), 3 (2026-12-03), 4 (2026-12-02, ADR-0161), 5 (2026-12-02), 6 (2026-12-02), 7 (2026-12-03), 8 (2026-12-03), 10 (2026-12-03; its `showcase` case dropped), 11 (2026-12-08), 12 (2026-12-08); 9 dropped (already covered) | none (the device measure of batch 2 is the owner's) |
| 5–6 | [`game-ai.md`](game-ai.md) | 9 | 1 (2026-12-07, ADR-0232), 2 (2026-12-07, ADR-0235), 3 (2026-12-07, ADR-0238), 4 (2026-12-07, ADR-0255), 5 (2026-12-07, ADR-0262), 6 (2026-12-08, ADR-0265), 7 (2026-12-08, ADR-0274), 8 (2026-12-08, ADR-0278), 9 (2026-12-08, ADR-0279) | none |
| 5–6 | [`raster-effects.md`](raster-effects.md) | 4 | 1 (2026-12-07, ADR-0246), 2 (2026-12-07, ADR-0247), 3 (2026-12-07, ADR-0248), 4 (2026-12-08, ADR-0249); guard band of the line scroll (2026-12-20, ADR-0452, issue #1402) | none |
| 5–6 | [`two-and-a-half-d.md`](two-and-a-half-d.md) | 4 | 1 (2026-12-07, ADR-0251), 2 (2026-12-07, ADR-0252), 3 (2026-12-09, ADR-0253), 4 (2026-12-07, ADR-0254) | none |
| 5–6 | [`perspective-floor.md`](perspective-floor.md) | 4 | 1 (2026-12-08, ADR-0258), 2 (2026-12-08, ADR-0259), 3 (2026-12-08, ADR-0260), 4 (2026-12-08, ADR-0289) | none |
| 6 | [`real-time-strategy.md`](real-time-strategy.md) | 8 | 1 (2026-12-08, ADR-0283), 2 (2026-12-09, ADR-0284), 3 (2026-12-09, ADR-0285), 4 (2026-12-09, ADR-0286), 5 (2026-12-09, ADR-0287), 6 (2026-12-09, ADR-0288), 7 (2026-12-09, ADR-0290), 8 (2026-12-09, ADR-0296) | none |
| E0–E7 | [`editor.md`](editor.md) | phases E0 to E7 (one feature page each) | E0 (2026-12-10, ADR-0330 to ADR-0337 accepted), E1 (2026-12-10; ADR-0341 and ADR-0342 accepted on 2026-12-11), E2 (2026-12-11, pull requests #1329 and #1331; ADR-0343 to ADR-0349 and ADR-0354), E3 (2026-12-12, ADR-0360 to ADR-0367), E4 (2026-12-12, ADR-0370 to ADR-0377), E5 (2026-12-13, ADR-0379 to ADR-0392), E6 (2026-12-15, pull request #1365; ADR-0400 to ADR-0404 and ADR-0406 to ADR-0408), E7 (2026-12-16; ADR-0409 to ADR-0418) | none (playtest bots done too, [`playtest-bots.md`](playtest-bots.md)) |
| E1 | [`parameter-schemas.md`](parameter-schemas.md) | 9 | 1 (2026-12-10, ADR-0331); maps and alternatives added before batch 2 (2026-12-10, ADR-0338); 2 (2026-12-10, ADR-0331, ADR-0338); 3 (2026-12-10, ADR-0331, ADR-0338); schema constraints (2026-12-10, ADR-0339); 5 (2026-12-10, ADR-0331, nothing to migrate); 4 (2026-12-10, ADR-0331, ADR-0338, ADR-0339); 6 (2026-12-10, ADR-0331, ADR-0338, ADR-0339); 7 (2026-12-10, ADR-0331, ADR-0338, ADR-0339); unions and text lengths (2026-12-10, ADR-0340); 8 (2026-12-10, ADR-0331, ADR-0338, ADR-0340); 9 (2026-12-10, ADR-0331, ADR-0338, ADR-0339); free JSON value (2026-12-11, ADR-0346) | none; next: none (the migration is complete; a game factory may register without a schema, owner decision of 2026-12-10) |
| E1 | [`editor-command-line.md`](editor-command-line.md) | 4 | 1 (2026-12-10, ADR-0341), 2 (2026-12-10, ADR-0341), 3 (2026-12-10, ADR-0342), 4 (2026-12-10) | none |
| E2 | [`edit-documents.md`](edit-documents.md) | 5 | 1 (2026-12-11, ADR-0343), 2 (2026-12-11, ADR-0344), 3 (2026-12-11, ADR-0345), 4 (2026-12-11), 5 (2026-12-11, ADR-0348) | none |
| E2 | [`in-game-editor.md`](in-game-editor.md) | 8 | 1 (2026-12-11, ADR-0347), 2 (2026-12-11, a particle emitter given a new definition), 3 (2026-12-11, ADR-0335), 4 (2026-12-11, ADR-0349), 5 (2026-12-11, ADR-0354), 6 (2026-12-11, Fox Hop on the desktop), 7 (2026-12-11, Fox Hop on Android), 8 (2026-12-11, the live reloader of sprite sheets) | none; the device test of batch 7 runs in the CI Android job |
| E2 | [`background-file.md`](background-file.md) | 6 | 1 (2026-12-11, ADR-0355), 2 (2026-12-11, ADR-0356), 3 (2026-12-11), 4 (2026-12-11), 5 (2026-12-11, ADR-0357), 6 (2026-12-11) | none |
| E3 | [`desktop-editor.md`](desktop-editor.md) | 8 | 1 to 8 (2026-12-11 to 2026-12-12, ADR-0361, ADR-0360, ADR-0362, ADR-0363, ADR-0364, ADR-0365, ADR-0366, ADR-0367) | none; phase E4 is [`object-editors.md`](object-editors.md) |
| E4 | [`object-editors.md`](object-editors.md) | 8 | 1 to 8 (2026-12-12, ADR-0372, ADR-0370, ADR-0371, ADR-0373, ADR-0374, ADR-0375, ADR-0376, ADR-0377 (batch 2, renumbered from 0369, which the base took)) | none |
| E5 | [`level-format.md`](level-format.md) | 14 | 1 (2026-12-12, ADR-0388), 2 (2026-12-12, ADR-0379), 3 (2026-12-12, ADR-0380), 4 (2026-12-12, ADR-0381), 5 (2026-12-12, ADR-0383), 6 (2026-12-12, ADR-0384), 7 (2026-12-12, ADR-0386), 8 (2026-12-12, ADR-0382), 9 (2026-12-12, ADR-0387), 10 (2026-12-12, ADR-0389), 11 (2026-12-13, ADR-0391), 12 (2026-12-12, ADR-0385), 13 (2026-12-13, ADR-0390), 14 (2026-12-13, ADR-0392) | none |
| E6 | [`editor-attachment.md`](editor-attachment.md) | 8 | 1 (2026-12-15, ADR-0400), 2 (2026-12-15, ADR-0401), 3 (2026-12-15, ADR-0402), 4 (2026-12-15, ADR-0403), 5 (2026-12-15, ADR-0404), 6 (2026-12-15, ADR-0406), 7 (2026-12-15, ADR-0407), 8 (2026-12-15, ADR-0408) | none |
| E7 | [`player-editor.md`](player-editor.md) | 5 | 1 to 5 | none |
| E7 | [`editor-agents.md`](editor-agents.md) | 3 | 1 to 3 (2026-12-16, ADR-0414, ADR-0415, ADR-0416) | none |
| E7 | [`editor-distribution.md`](editor-distribution.md) | 2 | 1 (2026-12-16, ADR-0417), 2 (2026-12-16, ADR-0418) | none; the manual run of the workflow per system is the owner's |
| later (editor) | [`playtest-bots.md`](playtest-bots.md) | 3 | 1 to 3 | none |
| 6 | [`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md) | 1 | 1 (2026-12-17, ADR-0424), follow-up (2026-12-17: device tests, marks kept by the editor tools) | none |
| 6 | [`ropes-and-climbing-edges.md`](ropes-and-climbing-edges.md) | 2 | 1 (2026-12-17, ADR-0426), 2 (2026-12-18, ADR-0444) | none |
| 6 | [`projectiles-checkpoints-and-exits.md`](projectiles-checkpoints-and-exits.md) | 1 | 1 (2026-12-17, ADR-0428) | none |
| 6 | [`debug-tiles-and-markers.md`](debug-tiles-and-markers.md) | 1 | 1 (2026-12-17, ADR-0431) | none |
| 6 | [`reference-checks.md`](reference-checks.md) | 1 | 1 | none |
| 6 | [`learnt-tiling-and-blocks.md`](learnt-tiling-and-blocks.md) | 1 | 1 (2026-12-17, ADR-0434) | none |
| 6, editor | [`level-editor-blocks-stage-map-and-picture-import.md`](level-editor-blocks-stage-map-and-picture-import.md) | 3 | 1 (2026-12-17, ADR-0436, ADR-0437, ADR-0438), 2 (2026-12-19, ADR-0445, ADR-0446, ADR-0447), 3 (2026-12-19, ADR-0450) | none |
| 6, E3 | [`themes.md`](themes.md) | 2 | 1, 2 (2026-12-17, ADR-0439, ADR-0441) | none |
| 6 | [`level-streaming.md`](level-streaming.md) | 1 | 1 (2026-12-17, ADR-0443) | none |

<!-- generated:end batch-status -->

Every page here is summarized for readers in [`../engine-features.md`](../engine-features.md); a batch that changes a capability updates that summary too (checked by `scripts/check-docs.py` for links).

Every module has its page; [`save-data.md`](save-data.md) declares no module (it extends `core` and the `resources` modules), nor does [`text.md`](text.md) (it extends `graphics`), nor [`frame-capture.md`](frame-capture.md) (it extends the renderers and `graphics`), nor [`localization.md`](localization.md) (it extends `core` and `resources`), nor [`particles.md`](particles.md) (it extends `graphics`), nor [`lights-and-layer-effects.md`](lights-and-layer-effects.md) (it extends the renderers, `graphics` and `tilemap`), nor [`audio-pan-pitch-and-filters.md`](audio-pan-pitch-and-filters.md) (it extends the audio modules). New pages start from [`../templates/FEATURE-TEMPLATE.md`](../templates/FEATURE-TEMPLATE.md).
