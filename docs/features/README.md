# Feature pages

**Status: VALIDATED — index of the feature pages, in implementation order. A batch starts from its feature page.**

A feature page is the entry point of an implementation batch: it restates every requirement, default value and rule the batch needs, and links the ADRs that justify them. An agent implements from the page; it reads the ADRs only to understand why. If the page and an ADR disagree, the ADR wins and the page is fixed in the same pull request (see [`../documentation.md`](../documentation.md), "Which document wins").

| Phase | Page | Modules | Requirements |
|---|---|---|---|
| 0 | [`build-skeleton.md`](build-skeleton.md) | all (empty), `android/` | REQ-TECH-*, REQ-CORE-003, REQ-CORE-005, REQ-DOC-* |
| 0 | [`contract-skeleton.md`](contract-skeleton.md) | `core`, `runtime`, `resources`, `render-api`, `platform-api` (cross-module contracts of [`../architecture/interfaces.md`](../architecture/interfaces.md)) | REQ-CORE-003, REQ-CORE-004, REQ-CORE-005, REQ-TECH-006, REQ-TECH-008 |
| 1 | [`core-foundation.md`](core-foundation.md) | `core` | REQ-CORE-006, REQ-DEF-*, REQ-RT-007, REQ-DET-003 |
| 1–2 | [`game-loop.md`](game-loop.md) | `runtime` | REQ-LOOP-*, REQ-RT-001 to REQ-RT-004, REQ-RT-009, REQ-RT-010 |
| 1–2 | [`scenes.md`](scenes.md) | `runtime` | REQ-SCENE-* |
| 1 | [`resources.md`](resources.md) | `resources`, `resources-*` | REQ-RES-* |
| 1–2 | [`platform-and-rendering.md`](platform-and-rendering.md) | `platform-api`, `render-api`, `platform-awt`, `render-awt`, `test-support` | REQ-FE-*, REQ-PLATFORM-*, REQ-RT-008, REQ-SPRITE-010, REQ-SPRITE-014 |
| 2 | [`sprite-sheet.md`](sprite-sheet.md) | `graphics` | REQ-SHEET-*, REQ-SPRITE-009 |
| 2 | [`sprite.md`](sprite.md) | `graphics` | REQ-SPRITE-* |
| 2 | [`animated-sprite.md`](animated-sprite.md) | `graphics` | REQ-ANIM-* |
| 2 | [`display-modes.md`](display-modes.md) | `platform-api`, `platform-awt`, `render-api` | REQ-DISPLAY-* |
| 2 | [`output-filtering.md`](output-filtering.md) | `render-api`, `render-awt`, `render-opengl` | REQ-FILTER-* |
| 2 | [`audio-short-and-long-sounds.md`](audio-short-and-long-sounds.md) | `audio-api`, `audio-*` | REQ-AUDIO-* |
| 3 | [`ecs.md`](ecs.md) | `ecs` | REQ-ECS-*, REQ-WORLD-001 |
| 3 | [`standard-traits.md`](standard-traits.md) | `traits`, `physics` | REQ-STD-*, REQ-PHYS-001 |
| 3 | [`tile-map.md`](tile-map.md) | `tilemap` | REQ-MAP-* |
| 3 | [`camera.md`](camera.md) | `camera` | REQ-CAM-* |
| 3 | [`composition.md`](composition.md) | `composition`; `platform-api` and the platforms for the lifecycle listener | REQ-PLATFORM-002, REQ-SCENE-001, REQ-CAM-004, REQ-MP-001, REQ-MAP-005, REQ-MAP-008 |
| 3–4 | [`input.md`](input.md) | `input-api`, `input-awt`, `input-sdl`, `input-android` | REQ-IN-* |
| 4 | [`platform-lwjgl.md`](platform-lwjgl.md) | `platform-lwjgl`, `render-opengl`, `input-glfw` | REQ-FE-001, REQ-FE-002, REQ-PLATFORM-001, REQ-PLATFORM-002, REQ-RT-008, REQ-DISPLAY-*, REQ-FILTER-002, REQ-FILTER-003, REQ-IN-002 to REQ-IN-005 on the LWJGL platform |
| 4 | [`pathfinding.md`](pathfinding.md) | `pathfinding` | REQ-PATH-001 |
| 4 | [`android-frontend.md`](android-frontend.md) | `render-opengl`, `platform-android`, `resources-android`, `graphics-android`, `input-android`, `audio-android` (with the shared `audio-mixer`), `android/examples`, `android/showcase` | REQ-FE-001 to REQ-FE-003, REQ-PLATFORM-002, REQ-RES-002, REQ-SPRITE-009, REQ-IN-002, REQ-AUDIO-001 to REQ-AUDIO-003, REQ-PERF-002 and REQ-ECS-009 on Android |
| 5 | [`network.md`](network.md) | `network` | REQ-NET-* |
| 5 | [`multiplayer.md`](multiplayer.md) | `multiplayer`, `traits` | REQ-MP-004 to REQ-MP-015, REQ-STD-011 |
| 5 | [`inventory.md`](inventory.md) | `inventory` (new) | REQ-INV-001 to REQ-INV-010 |
| 5 | [`inventory-ui.md`](inventory-ui.md) | `inventory-ui` (new) | REQ-INV-011 to REQ-INV-015 |
| 5–6 | [`save-data.md`](save-data.md) | `core`, `resources`, `resources-memory`, `resources-file`, `resources-android`, `showcase` | REQ-SAVE-* |
| 5–6 | [`timing-and-tweens.md`](timing-and-tweens.md) | `core` (proposed), `camera` | REQ-TWEEN-001 to REQ-TWEEN-003 |
| 5–6 | [`text.md`](text.md) | `graphics`, `examples` | REQ-TEXT-001 to REQ-TEXT-003 |
| 5–6 | [`ui-widgets.md`](ui-widgets.md) (PROPOSED) | `ui` (new, proposed), `examples`, `showcase` | REQ-UI-* (to be written) |
| 5–6 | [`frame-capture.md`](frame-capture.md) (PROPOSED) | `render-api`, `render-awt`, `render-opengl`, `platform-lwjgl`, `platform-android`, `test-support`, `graphics`, `examples` | REQ-FE-* (one to be written) |
| 5–6 | [`review-follow-ups.md`](review-follow-ups.md) | one per batch: `audio-mixer`, `render-opengl`, `render-awt`, `input-api`, the test fixtures, `scripts/` | REQ-PERF-001, REQ-PERF-002, REQ-CORE-005, REQ-TECH-006 (no new requirement) |

## Batch status

Where the implementation stands, batch by batch: the numbers are those of the "Batches" section of each page. Every batch updates its row in the pull request that implements it, so the merged table always tells the next agent where to start. Details of a finished batch are in the "State" section of its page. A row holds only the batch numbers with their date and ADR or pull request: what a batch delivered is written once, in that "State" section, never here.

Next batch: [`text.md`](text.md) batch 2, the BMFont file loader ([ADR-0195](../decisions/0195-proportional-text-bmfont-files-and-text-boxes.md)); or [`platform-and-rendering.md`](platform-and-rendering.md) batch 8, drawn primitives (the second half of rank 2 of the gap analysis), which starts with its questions to the owner; [`timing-and-tweens.md`](timing-and-tweens.md) batch 4 stays optional; [`ui-widgets.md`](ui-widgets.md) batch 1 waits for the owner's answers to `OQ-211`; [`frame-capture.md`](frame-capture.md) batch 1 waits for the owner's answers to `OQ-212`. The last change done: the frame capture proposal (rank 20 of the gap analysis), on 2026-12-06 (`OQ-212`, open); before it, the interface widgets proposal (rank 6), on 2026-12-06 (`OQ-211`, open); before it, [`text.md`](text.md) batch 1, glyph metrics and kerning in `BitmapFont`, on 2026-12-06; before it, [`platform-and-rendering.md`](platform-and-rendering.md) batch 7, the blend modes `NORMAL`, `ADDITIVE` and `MULTIPLY` of the render commands, on 2026-12-06 (`OQ-210`, [ADR-0196](../decisions/0196-blend-modes-of-render-command-entries.md)); before it, the text proposal, decided on 2026-12-06 (`OQ-209`, [ADR-0195](../decisions/0195-proportional-text-bmfont-files-and-text-boxes.md)); before it, [`timing-and-tweens.md`](timing-and-tweens.md) batches 1 to 3, on 2026-12-05 and 2026-12-06 ([ADR-0194](../decisions/0194-tweens-timers-and-easing-in-core.md)); before it, [`save-data.md`](save-data.md) batch 4, the showcase games keeping their settings, on 2026-12-05 ([`ADR-0193`](../decisions/0193-save-data-batch-4-showcase-games-keep-their-settings.md)), which closes the page; before it, [`save-data.md`](save-data.md) batch 3, the Android application storage, on 2026-12-05 ([ADR-0192](../decisions/0192-save-data-batch-3-android-application-storage.md)); before it, [`save-data.md`](save-data.md) batch 2, the writable provider contract, the save store and the desktop storage, on 2026-12-05 ([ADR-0191](../decisions/0191-save-data-batch-2-writable-contract-file-storage-and-save-store.md)); before it, [`save-data.md`](save-data.md) batch 1, the JSON writer of `core`, on 2026-12-05 ([ADR-0190](../decisions/0190-save-data-batch-1-json-writer.md)); before it, the update of Grim Hollow (option pages, a share of the loot, a random hollow, axes, a bow and a crossbow, a troll, a soldier drawn with what it wears, weather, trees, barrels, lakes, shadows and fires), on 2026-12-05 ([ADR-0188](../decisions/0188-grim-hollow-options-ranged-weapons-random-hollow-and-living-scenery.md)); before it, the engine icon by default on every window and Android application, and an icon and a window title (the name of the game) for each showcase game, on 2026-12-05 ([ADR-0187](../decisions/0187-engine-icon-by-default-and-showcase-game-icons.md)); before it, the split of a stack by touch in Grim Hollow, on 2026-12-05 ([ADR-0186](../decisions/0186-grim-hollow-split-of-a-stack-by-touch.md)); before it, Grim Hollow on Android, its touch play and its activity, on 2026-12-05 ([ADR-0184](../decisions/0184-grim-hollow-on-android-touch-play.md), `OQ-206`); before it, [`tile-map.md`](tile-map.md) batch 9, the several tile layers of a Tiled map, on 2026-12-05 ([ADR-0182](../decisions/0182-several-tile-layers-of-a-tiled-map.md)), with Grim Hollow, the hack and slash of the showcase played with an inventory ([ADR-0183](../decisions/0183-grim-hollow-the-hack-and-slash-showcase.md)); before it, the follow-up of `OQ-205` of [`inventory.md`](inventory.md) and [`inventory-ui.md`](inventory-ui.md), the query of the filter of an inventory and the exchange refused beforehand, on 2026-12-04 ([ADR-0180](../decisions/0180-inventory-filter-query-and-refused-exchange.md)), after [`inventory-ui.md`](inventory-ui.md) batch 3 ([ADR-0179](../decisions/0179-inventory-ui-batch-3-tooltip-and-demonstrator-details.md)). Phase 6 (the first game, [`../roadmap.md`](../roadmap.md)) is the owner's to start. Waiting, not next: [`resources.md`](resources.md) batch 4 (`resources-archive`, reserved for the local agents, [`../local-agents.md`](../local-agents.md)), the device measures run by the owner ([`review-follow-ups.md`](review-follow-ups.md) batch 2, the Android benchmark of [`ecs.md`](ecs.md)), and the runs on a Mac (`OQ-174`, `OQ-189`, `OQ-190`, postponed by the owner on 2026-12-03).

| Phase | Page | Batches | Done | Remaining |
|---|---|---|---|---|
| 0 | [`build-skeleton.md`](build-skeleton.md) | items 1 to 6 | all: Maven skeleton (2026-11-24), Android/DEX job (2026-11-25, #909) | none |
| 0 | [`contract-skeleton.md`](contract-skeleton.md) | 3 | 1 to 3 (2026-11-24) | none |
| 1 | [`core-foundation.md`](core-foundation.md) | 4 | 1 to 4 (2026-11-24) | none |
| 1–2 | [`game-loop.md`](game-loop.md) | 4 | 1 to 3 (2026-11-24), 4 (2026-11-26) | none |
| 1–2 | [`scenes.md`](scenes.md) | 4 | 1 (2026-11-24), 2 (2026-11-26, #935), 3 (2026-11-26, #936), 4 (2026-11-26, #937) | none |
| 1 | [`resources.md`](resources.md) | 5 | 1 and 2 (2026-11-24), 3 (2026-11-25), 4 in part (2026-12-01, ADR-0116: `resources-android`), 5 (2026-12-01, ADR-0140) | 4 (`resources-archive`) |
| 1–2 | [`platform-and-rendering.md`](platform-and-rendering.md) | 8 | 1 and 2 (2026-11-24), 3 (2026-11-25), 4 (2026-12-01, ADR-0139), 5 (2026-12-02, ADR-0154), 6 (2026-12-02, ADR-0156), 7 (2026-12-06, ADR-0196, blend modes); the engine icon by default (2026-12-05, ADR-0187) | 8 (drawn primitives, its questions to the owner first) |
| 2 | [`sprite-sheet.md`](sprite-sheet.md) | 5 | 1 to 4 (2026-11-25), 5 (2026-11-30, ADR-0105), `graphics-android` (2026-12-01, ADR-0116), `GifDecoder` (2026-12-01, ADR-0120) | none |
| 2 | [`sprite.md`](sprite.md) | 7 | 1 to 3 (2026-11-26), 4 (2026-11-26, #931), 5 (2026-11-30, ADR-0111), 6 (2026-12-01, ADR-0136), 7 (2026-12-01, ADR-0142) | none; `REQ-SPRITE-004` parity on OpenGL and Android done with [`android-frontend.md`](android-frontend.md) batch 5 (ADR-0144) |
| 2 | [`animated-sprite.md`](animated-sprite.md) | 3 | 1 (2026-11-26, #932), 2 (2026-11-26, #933), 3 (2026-11-26, #934) | none |
| 2 | [`display-modes.md`](display-modes.md) | 5 | 1 (2026-11-26, #938), 2 (2026-11-26, #939), 3 (2026-11-26, #940), 4 (2026-11-26, #941), 5 (2026-11-30, ADR-0102); Java2D pipeline on Windows (2026-12-03, ADR-0165) | none |
| 2 | [`output-filtering.md`](output-filtering.md) | 6 | 1 (2026-11-26, #942), 2 (2026-11-26, #943), 3 (2026-11-26, #944), 4 (2026-12-01: the CRT, ADR-0127; `Scale2x` on the GPU, ADR-0144; 2026-12-03: the real `HQ2X` and `HQ3X`, ADR-0169), 5 (2026-12-01, ADR-0131), 6 (2026-12-01, ADR-0135) | none |
| 2 | [`audio-short-and-long-sounds.md`](audio-short-and-long-sounds.md) | 9 | 1 (2026-11-26, #945), 2 (2026-11-26, #948), 3 (2026-11-26, #949), 4 (2026-11-26, #950), 5 (2026-11-27, #951), 6 (2026-11-27, #952), 7 (2026-11-27, #956), review (2026-11-27, #957, ADR-0072), 8 (2026-11-27, ADR-0073), 9 (2026-12-01, ADR-0126) | none |
| 3 | [`ecs.md`](ecs.md) | 8 | 1 (2026-11-27, ADR-0074), 2 (2026-11-27, ADR-0075), 3 (2026-11-27, ADR-0076), 4 (2026-11-27, ADR-0077), 5 (2026-11-27, ADR-0078), 6 (2026-11-27, ADR-0079), 7 (2026-12-01, ADR-0134), 8 (2026-12-02, ADR-0157) | none (the Android benchmark, ADR-0145, is run by the owner on the reference device) |
| 3 | [`standard-traits.md`](standard-traits.md) | 9 | 1 (2026-11-28, ADR-0080), 2 (2026-11-28, ADR-0081), 3 (2026-11-28, ADR-0082), 4 (2026-11-28, ADR-0083), 5 (2026-11-28, ADR-0084), 6 (2026-11-28, ADR-0085), 7 (with batches 1 to 5), 8 (2026-12-01, ADR-0137), 9 (2026-12-01, ADR-0136) | none |
| 3 | [`tile-map.md`](tile-map.md) | 9 | 1 (2026-11-28, ADR-0086), 2 (2026-11-28, ADR-0087), 3 (2026-11-28, ADR-0088), 4 (2026-11-29, ADR-0089), 5 (2026-11-29, ADR-0090), 6 (2026-12-01, ADR-0132), 7 (2026-12-01, ADR-0136), 8 (2026-12-02, ADR-0158), 9 (2026-12-05, ADR-0182) | none; slopes wait for a game need (ADR-0034) |
| 3 | [`composition.md`](composition.md) | 5 | 1 (2026-12-02, ADR-0147), 2 (2026-12-02, ADR-0149), 3 (2026-12-02, ADR-0150), 4 (2026-12-02, ADR-0151), 5 (2026-12-02, ADR-0153) | none |
| 3 | [`camera.md`](camera.md) | 6 | 1 (2026-11-29, ADR-0091), 2 (2026-11-29, ADR-0092), 3 (2026-11-29, ADR-0093), 4 (2026-11-30, ADR-0094), 5 (2026-11-30, ADR-0095), 6 (2026-12-02, ADR-0156) | none; rotation deferred (ADR-0029) |
| 3–4 | [`input.md`](input.md) | 8 | 1 (2026-11-30, ADR-0096), 2 (2026-11-30, ADR-0097), 3 (2026-11-30, ADR-0098), 4 (2026-11-30, ADR-0099), 5 (2026-12-01, ADR-0122), 6 (2026-11-30, ADR-0111), 7 (2026-12-01, ADR-0121) | none (batch 8, the shared pointer conversion, dropped by ADR-0159) |
| 4 | [`pathfinding.md`](pathfinding.md) | 1 | 1 (2026-12-01, ADR-0141) | none; multi-source and conditional searches stay in the game |
| 4 | [`android-frontend.md`](android-frontend.md) | 6 | 1 (2026-12-01, ADR-0114), 2 (2026-12-01, ADR-0116), 3 (2026-12-01, ADR-0122), 4 (2026-12-01, ADR-0126), 5 (2026-12-01, ADR-0144), 6 (2026-12-01, ADR-0145); Grim Hollow added to `android/showcase` (2026-12-05, ADR-0184) | none |
| 4 | [`platform-lwjgl.md`](platform-lwjgl.md) | 3 | 1 (2026-12-01, ADR-0124), 2 (2026-12-01, ADR-0127), 3 (2026-12-01, ADR-0129); the showcase on it (2026-12-01, ADR-0138, ADR-0143) | none; macOS unverified (`OQ-190`, postponed by the owner on 2026-12-03) |
| 5 | [`network.md`](network.md) | 7 | 1 (2026-11-30, ADR-0100), 2 (2026-11-30, ADR-0101), 3 (2026-11-30, ADR-0103), 4 (2026-11-30, ADR-0106), 5 (2026-11-30, ADR-0108), 6 (2026-11-30, ADR-0109), 7 (2026-12-01, ADR-0110) | none |
| 5 | [`multiplayer.md`](multiplayer.md) | 7 | 1 (2026-12-01, ADR-0113), 2 (2026-12-01, ADR-0115), 3 (2026-12-01, ADR-0118), 4 (2026-12-01, ADR-0123), 5 (2026-12-01, ADR-0125), 6 (2026-12-01, ADR-0128), 7 (2026-12-01, ADR-0130) | none |
| 5 | [`inventory.md`](inventory.md) | 4 | all: 1 (2026-12-04, ADR-0172), 2 (2026-12-04, ADR-0174), 3 (2026-12-04, ADR-0175), 4 (2026-12-04, ADR-0176) | none |
| 5 | [`inventory-ui.md`](inventory-ui.md) | 3 | all: 1 (2026-12-04, ADR-0177), 2 (2026-12-04, ADR-0178), 3 (2026-12-04, ADR-0179) | none; `OQ-205` resolved by the follow-up of 2026-12-04 (ADR-0180) |
| 5–6 | [`save-data.md`](save-data.md) | 4 | all: 1 to 4 (2026-12-05, ADR-0190 to ADR-0193) | none |
| 5–6 | [`review-follow-ups.md`](review-follow-ups.md) | 10 | 1 (2026-12-02, ADR-0160), 2 (2026-12-02, desktop part; the device measure by the owner), 3 (2026-12-03), 4 (2026-12-02, ADR-0161), 5 (2026-12-02), 6 (2026-12-02), 7 (2026-12-03), 8 (2026-12-03), 10 (2026-12-03; its `showcase` case dropped); 9 dropped (already covered) | none left, independent |
| 5–6 | [`timing-and-tweens.md`](timing-and-tweens.md) | 4 | 1, 2, 3, 4 (2026-12-05 and 2026-12-06, ADR-0194) | none; batch 4 moved the one-shot countdowns of five showcase games, the signed and overshoot-carrying ones stay |
| 5–6 | [`text.md`](text.md) | 4 | 1 (2026-12-06, ADR-0195) | none; next: batch 2 (the BMFont file loader); batch 4 optional |
| 5–6 | [`ui-widgets.md`](ui-widgets.md) | 6 | none (waiting for `OQ-211`) | `OQ-211` |
| 5–6 | [`frame-capture.md`](frame-capture.md) | 4 | none (waiting for `OQ-212`) | `OQ-212` |

Every page here is summarized for readers in [`../engine-features.md`](../engine-features.md); a batch that changes a capability updates that summary too (checked by `scripts/check-docs.py` for links).

Every module has its page; [`save-data.md`](save-data.md) declares no module (it extends `core` and the `resources` modules), nor does [`text.md`](text.md) (it extends `graphics`), nor [`frame-capture.md`](frame-capture.md) (it extends the renderers and `graphics`). New pages start from [`../templates/FEATURE-TEMPLATE.md`](../templates/FEATURE-TEMPLATE.md).
