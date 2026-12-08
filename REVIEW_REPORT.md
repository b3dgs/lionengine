# Review report: LionEngine v11 (night run of 2026-12-01)

Full review of the branch `rewrite/v11` asked by the owner on 2026-12-01: CI, documentation consistency, architecture and code, gap analysis, process and README. Written by a cloud agent working unattended; every decision it took alone is listed in section 6 so that the owner can check it.

Severity: **High** misleads an implementer, breaks a stated rule or hides a failure; **Medium** costs time or performance, or is a stale status; **Low** is wording or tidiness. State: **Fixed** (pull request named), **Batch** (a batch of [`docs/features/review-follow-ups.md`](docs/features/review-follow-ups.md)), **Decision** (an open question or a decision packet, section 6), **Noted** (no action proposed).

## 1. Summary

The engine is in good shape where it matters most: the module boundaries hold (no frontend type in any shared module, no cycle, the documented graph equal to the real one), the per-frame paths of the loop, the object model, collision, sprites and the network allocate nothing, the decoders check what they read, and every identifier and link of the documentation resolves. The review found no defect that makes a game wrong.

What it found, in order of weight:

- **CI.** Each code pull request was built twice and merges queued behind each other's builds. Fixed: one build, merged by the build itself, about 15 % fewer runner-minutes per pull request and no more queueing or cancelled merges (section 4). The three merge paths were each exercised by a real pull request tonight.
- **Documentation.** The contracts were consistent; the status documents were not: the README, the feature summary, the roadmap and the type catalog described the project of a week ago. Fixed in two pull requests; what needs wording from an ADR is listed for a `docs-checker` task.
- **Performance on Android, unmeasured.** Two real costs on the frame path: trigonometry for every unrotated quad (fixed) and a mixer lock held while decoding (batch 1). Four more need a public method to remove and wait for the owner's run of the Android benchmark on the reference phone (`OQ-197`).
- **Tests that can pass without checking.** About 30 platform tests skip when the display is missing, and one window test still reads the screen: batches 5 and 6.
- **Process.** An agent read about 80 KB of instructions and status before a batch, most of it repeated history; it now reads about 43 KB, with checklists and exact file lists (section 6, items 5 and 6, to double-check).
- **Gaps against other 2D engines.** Save data, blend modes and primitives, particles, proportional text, tweens and interface widgets come first (section 2.4); none is in the roadmap yet.

Seven pull requests, all merged by the CI; ten follow-up batches proposed; two decision packets and five open questions for the owner (section 6).

## Status update (2026-12-06)

What has happened since the report of 2026-12-01, read from the merged history of `rewrite/v11`, the batch status of [`docs/features/README.md`](docs/features/README.md) and the state of [`docs/features/review-follow-ups.md`](docs/features/review-follow-ups.md). The tables below carry the same marks in their "State" column, written **Done** (after the report), **In progress** or **Open**.

- **Follow-up batches**: the page is `VALIDATED` and complete since 2026-12-03. Done: batches 1 (ADR-0160), 2 (desktop part), 3, 4 (ADR-0161), 5, 6, 7, 8 and 10 (its `showcase` case dropped). Batch 9 dropped: the allocation tests already existed (finding P12 was wrong). Open, owner's: the frame time of batch 2 on the reference phone (ADR-0145).
- **Decisions taken**: packet P1 by [ADR-0152](docs/decisions/0152-benchmark-after-the-merge-and-blocking-desktop-jobs.md) (benchmark after the merge only, Windows and macOS jobs blocking); packet P2 by [ADR-0154](docs/decisions/0154-shared-platform-support-types-in-platform-api.md) and [ADR-0159](docs/decisions/0159-pointer-conversion-adapters-stay-in-the-input-adapters.md); `OQ-196` to `OQ-200` all resolved ([ADR-0155](docs/decisions/0155-conventions-closing-listeners-since-module-names-and-threads.md), [ADR-0156](docs/decisions/0156-read-path-of-the-command-buffer-and-primitive-camera-reads.md), [ADR-0157](docs/decisions/0157-trait-reader-over-a-query.md), [ADR-0158](docs/decisions/0158-cached-tile-map-chunks-baked-into-textures.md), [ADR-0163](docs/decisions/0163-whole-file-reads-bindings-loader-and-review-dependency-answers.md), [ADR-0164](docs/decisions/0164-lwjgl-test-settings-first-thread-jvm-and-mac-run-checklist.md)). The read paths of P4, P6, P7 and P9 are implemented (command buffer read path and camera reads, trait reader, cached tile map chunks).
- **Gap analysis (section 2.4)**: rank 1 (save data) done, ADR-0189 to ADR-0193; rank 2 done (blend modes, ADR-0196; drawn primitives, ADR-0197, platform-and-rendering batch 8); rank 5 (tweens, timers, easing) done, ADR-0194; rank 4 (proportional text) done by text batches 1 to 4 (glyph metrics and kerning, the BMFont loader, text boxes, the showcase and the inventory demonstrator on a proportional font, ADR-0195); rank 3 (particles) done in its 3 batches (the emitter, definition files ADR-0214, and Star Moth and Grim Hollow throwing particles, ADR-0211); rank 6 (interface widgets) nearly done, `ui` batches 1 to 5 done (ADR-0201, ADR-0203, ADR-0207, ADR-0216, ADR-0222), batch 6 (the showcase games on `ui`, optional, ADR-0225) in progress with four of five games moved (Star Moth, Pearl Puff, Fox Hop, Grim Hollow; Neon Rally left), ADR-0198; rank 15 (localization) done, ADR-0200, with the showcase games in six languages, ADR-0204; rank 20 (frame capture and the PNG encoder) done, ADR-0199; rank 10 (kinematic collision: circles, rays, swept objects, solid and pushable objects, moving platforms) done, ADR-0210, all 6 batches (circles, rays and sweeps in `physics`; circle objects and the ray cast of objects; swept objects; solid objects and moving platforms; pushable objects; the showcase, 2026-12-07: Fox Hop's moving plank, lift and crate, Star Moth's swept bolts, Grim Hollow's arrows cast as rays); rigid bodies in an optional module `dynamics` decided on 2026-12-07 (ADR-0221, `OQ-222`), batch 1 of 6 done (ADR-0224: oriented boxes, convex polygons, mass properties and contact manifolds in `physics`); rank 19 (lights, normal maps, effects per layer) done in its 4 batches (ADR-0209, ADR-0223, ADR-0226); rank 7 (`composition`) done, five batches, ADR-0147 to ADR-0153; rank 14 (gamepad rumble and Android vibration) done, ADR-0202; rank 12 (audio pan, pitch, positional sounds and a low-pass per group) done, ADR-0213; rank 13 (typed text) done, ADR-0205 (the Android on-screen keyboard and input method composition left out); rank 11 (debug overlay) done, ADR-0215 (the module `debug`, the draw calls of the backends); rank 16 (A*, steering, state machines for AI and animation) done, decided on 2026-12-07 (ADR-0230, `OQ-227`), 6 batches, batches 1 (A*, ADR-0232), 2 (state machine, ADR-0235), 3 (animation states, ADR-0238), 4 (steering, ADR-0255), 5 (flocking and obstacle avoidance, ADR-0262) and 6 (the showcase on the state machine and the steering, ADR-0265, 2026-12-08) done; the HQ2X and HQ3X scalers are done (ADR-0168, ADR-0169). Android minimum API is now 26 (ADR-0162).
- **In progress**: rank 9 (tile maps), specified and decided on 2026-12-07 ([`docs/features/tile-map-extensions.md`](docs/features/tile-map-extensions.md), ADR-0229), batch 1 (flipped and rotated tiles) next; `ui-widgets` batch 6 (Neon Rally is the last game to move onto `ui`, optional); rigid bodies batch 2 onward ([`docs/features/rigid-bodies.md`](docs/features/rigid-bodies.md)); the session's own task list is empty. Optional: timing-and-tweens batch 4. Waiting on the owner: the device measures, the Mac runs (`OQ-174`, `OQ-189`, `OQ-190`, postponed), Phase 6.

## 2. Findings by area

### 2.1 CI

Measured on the 600 workflow runs of 2026-11-27 to 2026-12-01 (job medians over the last 25 successful runs of each kind).

| # | Severity | Finding | State |
|---|---|---|---|
| C1 | High | A code pull request was built twice on the same merge commit: the `linux` job of `build.yml` and the `verify` job of the auto-merge workflow (3.9 min, a subset of `linux`) | Fixed ([#1046](https://github.com/b3dgs/lionengine/pull/1046)) |
| C2 | High | The concurrency group of the auto-merge workflow covered the whole run (about 8 min per pull request): merges of parallel sessions queued behind each other's builds, and a third waiting run cancelled the second one, leaving its pull request unmerged (4 cancelled runs and 12 merges by hand in the window) | Fixed ([#1046](https://github.com/b3dgs/lionengine/pull/1046)): the group covers the merge job only |
| C3 | Medium | The `merge` job kept a runner for the whole wait, polling the two checks every 30 s | Fixed ([#1046](https://github.com/b3dgs/lionengine/pull/1046)): `needs: [linux, android]` in the same run |
| C4 | Medium | `android` job: the install of the modules was serial and ran checkstyle and the Javadoc again (126 s median, 169 s in the last run before the change) | Fixed ([#1046](https://github.com/b3dgs/lionengine/pull/1046)): 78 s, 92 s and 93 s in the first three runs after it |
| C5 | Medium | The JDK and Maven setup (9 steps with the retries) was copied in five jobs, about 250 lines | Fixed ([#1046](https://github.com/b3dgs/lionengine/pull/1046)): one local action |
| C6 | Medium | A failed `gh pr diff` in the change detection counted as "documentation only": a code pull request could be merged after the documentation check alone | Fixed ([#1046](https://github.com/b3dgs/lionengine/pull/1046)) |
| C7 | Medium | The benchmark job runs on the pull request and again after the merge (2.4 min each); nothing reads the first one before the merge. ADR-0079 (decision 7) fixes both | **Done** ([ADR-0152](docs/decisions/0152-benchmark-after-the-merge-and-blocking-desktop-jobs.md)): after the merge only |
| C8 | Low | A pull request that edits only `.claude/` or `local-agents/` started the full build, Android included | Fixed ([#1046](https://github.com/b3dgs/lionengine/pull/1046)): same rule as `docs/` |
| C9 | Low | A documentation-only pull request that edits `docs/api-index.md` is merged without `check-api-index.py` (it needs compiled classes); the next code pull request then fails | Decided: unchanged, the author runs the check (OQ-196, ADR-0163) |
| C10 | Low | The `desktop` jobs (Windows, macOS) are "non-blocking until green" (REQ-SUPPORT-001, ADR-0031) and have been green on the last 25 runs: the owner can now claim both platforms and make the jobs blocking, or keep them as they are | **Done** ([ADR-0152](docs/decisions/0152-benchmark-after-the-merge-and-blocking-desktop-jobs.md)): both blocking |
| C11 | Low | `claude-packet.yml` starts on every issue or pull request comment (the Sonar bot included): 111 skipped runs of the 600; they cost nothing but hide the real runs | Noted |
| C12 | Low | The `android` artifact lacked the reports of `audio-android` | Fixed ([#1046](https://github.com/b3dgs/lionengine/pull/1046)) |
| C13 | Low | The documentation check at merge time runs on the merge result computed when the pull request was pushed, not on the branch as it is at the merge: two open pull requests taking the same ADR number are caught only by the conflict of their index lines. The earlier text of `change-process.md` claimed more | Fixed in the text ([#1046](https://github.com/b3dgs/lionengine/pull/1046)); the gap itself is Noted |

### 2.2 Documentation consistency

Checked by script: 144 ADR files numbered 0001 to 0144 without gap or duplicate, each title matching its file and each `ACCEPTED`; 221 requirement rows without duplicate; 144 open-question rows without duplicate; no reference anywhere (Markdown, Java, Gradle, workflows, scripts) to an undefined `REQ-*`, `OQ-*` or `ADR-*`; every Javadoc `{@link}`, ADR, requirement and document path cited in the Java sources resolves. The gaps in the `OQ` numbers come from the first numbering by blocks; the header of `open-questions.md` explains only `OQ-097` to `OQ-099`.

Read by two sweep agents over every Markdown file outside the ADR bodies, against the POMs, the Gradle files, the sources and the batch status table.

| # | Severity | Finding | State |
|---|---|---|---|
| D1 | High | `README.md` described the project of 2026-11-25: 24 modules (35 today), ADR-0001 to ADR-0052 (144 today), "the other batches come next", a hand-off section as the place to look | Fixed ([#1049](https://github.com/b3dgs/lionengine/pull/1049)) |
| D2 | High | `engine-features.md` contradicted itself: optional image decoders both delivered and "not written yet", six ECS batches for seven, "every other area is Specified" with no such area, "Objects and behaviors" in progress with every batch done | Fixed ([#1047](https://github.com/b3dgs/lionengine/pull/1047)) |
| D3 | High | `interfaces.md` and `contracts.md` listed `PacketProtection` as a public type of `network`; no such type exists (planned by ADR-0039) | Fixed ([#1047](https://github.com/b3dgs/lionengine/pull/1047)): marked as planned |
| D4 | High | `implementation-guide.md` said "seven desktop-only modules" two paragraphs after listing eight; ten modules compile at Java 25 (`examples` and `showcase` too) | Fixed ([#1047](https://github.com/b3dgs/lionengine/pull/1047)) |
| D5 | High | The engine-batch skill gave two opposite fixes for the same Sonar issue (an `int` sum as a `float` position) | Fixed ([#1048](https://github.com/b3dgs/lionengine/pull/1048)) |
| D6 | High | `android-compatibility.md`: "platform decoders not written yet" beside the row recording `BitmapFactoryDecoder`; a table row with four cells for three columns; `AndroidFilterTest` missing from the device tests | Fixed ([#1047](https://github.com/b3dgs/lionengine/pull/1047)) |
| D7 | Medium | `roadmap.md` missed twelve finished batches (sprite 5 to 7, sprite sheet 5, display modes 5, standard traits 7 and 9, tile map 6 and 7, input 6, resources 5, the showcase) and said no question was open (six were) | Fixed ([#1047](https://github.com/b3dgs/lionengine/pull/1047)) |
| D8 | Medium | `interfaces.md` section 3 had no row for seven modules (`audio-mixer`, `audio-android`, `graphics-imageio`, `graphics-android`, `input-awt`, `input-android`, `resources-android`) and missed eleven public types; it said the mixer was package-private in `audio-javasound` (it is public in `audio-mixer` since ADR-0126) | Fixed ([#1047](https://github.com/b3dgs/lionengine/pull/1047)) |
| D9 | Medium | The Gradle task list of the Android verification existed in seven variants (workflow, `AGENTS.md`, `README.md`, the skill, two guides, one ADR), three of them incomplete; the last Android batch had to edit five files for one new task | Fixed ([#1048](https://github.com/b3dgs/lionengine/pull/1048)): one line owns it |
| D10 | Medium | The supersession map of `decisions/README.md` lacked ADR-0143 and ADR-0144 | Fixed ([#1047](https://github.com/b3dgs/lionengine/pull/1047)) |
| D11 | Medium | Smaller stale facts: module lists of `dependencies.md`, `resources` counted with four batches for five, two unchecked or outdated lines in feature pages, the "Open now" sentence of `open-questions.md`, the feature template without the "State" section every page has, `local-agents/README.md` naming four checks for two | Fixed ([#1047](https://github.com/b3dgs/lionengine/pull/1047), [#1048](https://github.com/b3dgs/lionengine/pull/1048)) |
| D12 | Medium | `composition` and `resources-archive` hold no code, but nineteen seam rows of `interfaces.md`, `contracts.md` and the glossary name `composition` in the present tense | Section 3 Fixed ([#1047](https://github.com/b3dgs/lionengine/pull/1047)); the seam rows Noted (they describe the contract, and `modules.md` says which modules are empty) |
| D13 | Low | `Jump`, `Movement`, `Collision`, `Gravity` and `Lifetime` are written as type names in `contracts.md`, the glossary, `testing.md` and the API index; the classes are `JumpSystem` and so on | Noted (a `docs-checker` task) |
| D14 | Low | `conventions.md` and `vision.md`: "the engine starts no thread by itself", true of the shared modules only | **Done** (OQ-199, ADR-0155) |
| D15 | Low | The glossary lacks the terms of recent decisions (one-way platform, parallax layer, tile contact, contact side, screen flash, distance map, world epoch) | Noted (each definition comes from its ADR: a `docs-checker` task) |
| D16 | Low | Two placeholders "filled when the v11 API exists" remain (`api-index.md`, `game-development-guide.md`) although the API exists | Noted |
| D17 | Low | `engine-features.md` keeps each area's "Works now" as one paragraph of up to 8 KB: every batch rewrites a whole line, and the page costs 13,000 tokens to read | Reduced ([#1048](https://github.com/b3dgs/lionengine/pull/1048): agents read the table and one section); splitting the paragraphs into one bullet per example is Noted |
| D18 | Low | `testing.md` says the `audio-device-tests` profile runs the benchmarks without asserting; `gamepad-device-tests` does the same without the documents saying so, and the two profiles cannot be combined | Noted |

### 2.3 Architecture and code

Read by three review agents on the main sources of the 35 Maven modules and the Android modules; each finding below was read in the code, not guessed. Suspicions that need a measure are marked "to measure".

**What is sound.** No shared module imports a frontend type (`java.awt`, `javax.*`, `org.lwjgl`, `android.*`) and no frontend type appears in a shared API; the module graph has no cycle and matches `modules.md`; no public mutable field and no mutable static; one exception type per module; platform threads reach the game through the inbox only; the game loop, the scene manager, the input state, the command buffer storage, the sprite, text and parallax drawing, the queries and the flush of the object model, the broad phase, the trait systems, the voice mixing, the path search and the snapshot encoding allocate nothing per frame; the decoders (PNG, GIF, WAV, Tiled) check every index read from a file; the shared sources use no Java API or language feature outside the verified Android list except those of A2.

#### Performance of the per-frame paths

| # | Severity | Finding | State |
|---|---|---|---|
| P1 | High | `GlQuads.place` (`render-opengl`) calls `Math.toRadians`, `Math.cos` and `Math.sin` for every quad, rotated or not: two native calls per tile and sprite on Android API 21 | Fixed ([#1054](https://github.com/b3dgs/lionengine/pull/1054)): no trigonometry at rotation 0, same vertices |
| P2 | High | `SoftwareMixer.mix` (`audio-mixer`, the desktop and Android mixer) holds its lock for a whole buffer, stream decoding included; `play`, `stop`, `setGain` and `isPlaying` of the game thread wait on it, against implementation-guide section 7 | **Done** (batch 1, [ADR-0160](docs/decisions/0160-mixer-lock-released-while-a-voice-is-read.md)) |
| P3 | Medium | `GlSprites` and `GlQuads` overwrite one vertex buffer at offset 0 before every draw of a frame (a stall or a copy on tile-based mobile GPUs), with the tint as four floats per vertex; `GlTextures` uploads one pixel per buffer write (to measure on a device) | **Done** on the desktop (batch 2); the phone measure is the owner's |
| P4 | Medium | Every getter of `CommandBuffer` checks its entry index: about 22 checked calls per quad in both renderers | Decision (OQ-197: a bulk read path is a public API of `render-api`) → **Done** ([ADR-0156](docs/decisions/0156-read-path-of-the-command-buffer-and-primitive-camera-reads.md)) |
| P5 | Medium | No texture atlas: each image is its own texture, so sprites of several sheets in one layer cost a draw call per texture change | Decision (gap analysis, rank 8: OQ-225) → **Done** for packing (texture-atlas batch 1, [ADR-0228](docs/decisions/0228-texture-atlas-packed-in-the-image-cache-frame-sheets-and-aseprite-import.md): `ImageCache.pack`, eight texture changes become one in `AtlasExample`) |
| P6 | Medium | `TileMap.render` adds one command per visible tile per frame (about 8,000 per layer at 1080p with 16-pixel tiles) | Decision (OQ-197: cached chunks need a render command for them) → **Done** ([ADR-0158](docs/decisions/0158-cached-tile-map-chunks-baked-into-textures.md), tile-map batch 8) |
| P7 | Medium | A system pays a full liveness check plus an `ArrayList` read per object and per trait (`TraitStorage.get` through `World.checkAlive`); traits are objects, not arrays of fields. Fine at 1,000 objects on the desktop (30 µs per step), unmeasured on a phone | Decision (OQ-197: an iteration API validated once per query; measure first on the reference phone, ADR-0145) → **Done** ([ADR-0157](docs/decisions/0157-trait-reader-over-a-query.md), ecs batch 8: step 31.9 to 24.3 µs); the phone run stays the owner's |
| P8 | Medium | `AwtFrame` allocates raster children and a `RescaleOp` for tinted entries, against its own Javadoc; `AwtCrt` recomputes row terms per pixel; `AwtCpuChain` copies the frame twice | **Done** (batch 3: CRT frame 36.8 to 24.3 ms at 1080p) |
| P9 | Low | `Camera.getViewTransform` and `getViewRectangle` allocate a record per call (documented in `camera.md`; ART has no escape analysis) | **Done** (camera batch 6, ADR-0156) |
| P10 | Low | Every pointer move goes through the inbox ring of 1,024 events: a 1,000 Hz mouse in a slow frame can push out a button event | **Done** (batch 4, [ADR-0161](docs/decisions/0161-pointer-moves-merged-into-one-event-per-pointer.md)) |
| P11 | Low | `BroadPhase.cell` divides and calls `Math.floor` four times per box; `SpriteSheet.getCellX/Y` divide per tile; the command sort is a merge sort where a counting sort by layer would do | Noted (measure before touching) |
| P12 | Medium | No allocation test covers `CommandBuffer`, `GlSprites.draw`, `AwtFrame.draw`, `Sprite.render`, `BitmapFont.draw`, `TileMap.render`, `SoftwareMixer.mix` or `InputState.advance`, although each claims no allocation | **Dropped**: the tests exist inside each class's test (finding wrong); `AwtFrame` added by batch 3 |
| P13 | Low | To measure: `UdpTransport.poll` (an address object per datagram inside the JDK), `AwtTextures.getImage` (an image Java2D cannot accelerate), `Math.floor` on API 21 | Noted |

#### Architecture, modules and build

| # | Severity | Finding | State |
|---|---|---|---|
| A1 | Medium | `check-modules.py` reads the Maven POMs only: the five Android library modules are outside REQ-CORE-005, and `input-android` tests against the `runtime` test JAR outside its main closure (ADR-0045, rule 4). The script also accepts a shared module depending on a desktop-only one | **Done** (batch 7) |
| A2 | Medium | `android-compatibility.md` says shared code avoids `Map.putIfAbsent` and `Math.floorDiv` (API 24), but `tilemap`, `render-opengl` and `graphics` use `putIfAbsent`, `getOrDefault`, `Collection.stream().toList()`, `Math.floorDiv`, `Double.hashCode` and `Integer.toUnsignedString`. They pass on the API 21 emulator through D8 and the desugared library, but none is in the verified list | **Done** (batch 8: probes and checklist) |
| A3 | Medium | The three platforms repeat the same code: the inbox event class (identical in AWT and Android, one line apart in LWJGL), the worker pool, the pointer conversion, the listener lists (three different techniques), parts of the display state: 500 to 700 lines | **Done** ([ADR-0154](docs/decisions/0154-shared-platform-support-types-in-platform-api.md), platform-and-rendering batch 5; pointer conversion kept per adapter, ADR-0159) |
| A4 | Low | The profiles `audio-device-tests` and `gamepad-device-tests` each exclude only the other device tag: both also run the benchmarks without asserting them (documented in `testing.md` for the audio one only), and the two cannot be combined | Noted (D18) |
| A5 | Low | The LWJGL JVM arguments are copied in five POMs and the macOS first-thread profile exists in two of the three modules that open GLFW windows in tests: `-Pplatform-tests` would fail in `examples` on a Mac | **Done** for the LWJGL settings (ADR-0164); macOS `OQ-189`, `OQ-190` postponed (**Open**) |
| A6 | Low | `camera` and `resources` declare a compile dependency on `core` that neither their code nor their tests use; `render-api`, `physics` and `pathfinding` use it in tests only; `test-support` declares `runtime` without using it in main code | Fixed for `camera` and `resources`; the others kept by ADR-0045 (OQ-198 point 1, ADR-0163) |
| A7 | Low | Closing and listeners follow three styles: `AutoCloseable` or a plain `close()`, `addXxxListener`/`removeXxxListener` or a single `setXxxListener` | **Done** (ADR-0155) |
| A8 | Low | Module names mix three logics (`input-glfw` beside `platform-lwjgl` and `input-sdl`; `render-libretro` among the render backends; `graphics` and `resources` without `-api` while the `-api` modules hold concrete logic) | **Done** (ADR-0155: names kept) |
| A9 | Low | The Android module list is kept by hand in five places; `check-provenance.py` ignores `.vert` and `.frag` shader files (two in `examples`) | **Done** (batch 7); shader extensions Fixed ([#1054](https://github.com/b3dgs/lionengine/pull/1054)) |
| A10 | Low | The parent POM is a snapshot (accepted by ADR-0051): the same commit can fail later; its `jdk25` profile would compile the shared modules at Java 25 | Noted |
| A11 | Info | `composition` (11 dependencies) and `resources-archive` hold only a package description; large classes (`Audio` 1,150 lines, `TileMap`, `World`, `NetworkServer`, `Camera` with 39 public methods) are mostly Javadoc and none is a god class | Noted |

#### Code quality and tests

| # | Severity | Finding | State |
|---|---|---|---|
| Q1 | High | `AwtRenderBackendWindowTest` reads its result from the screen with a `Robot`, the failure mode under Xvfb that `DesktopRendererParityTest` documents and left: a likely source of the intermittent CI failures | **Done** (batch 6) |
| Q2 | High | About 30 platform tests skip (`assumeTrue`) when the display is missing: under `-Pplatform-tests` a broken Xvfb leaves the `linux` job green | **Done** (batch 5, `PlatformRequirement`) |
| Q3 | Medium | `DesktopRendererParityTest` fails without a message when its capture conditions are never met | Fixed ([#1054](https://github.com/b3dgs/lionengine/pull/1054)) |
| Q4 | Medium | `LibretroText.read` and `GlFilters.read` load a whole file without a size limit, unlike `SheetLoader` and the Tiled loader; no document states the limit | Fixed: 1 MiB through `Resources.readBytes` (OQ-200, ADR-0163) |
| Q5 | Medium | Helpers copied across modules: five stream-to-bytes readers, the key extension and the cache budget check of the image and sound caches | Fixed: `Resources.readBytes(key, limit)` and `ResourceKey.getExtension()`; the budget checks kept (OQ-200, ADR-0163) |
| Q6 | Low | Dead code: `LibretroPreset.getShaderLine` (package-private) and `PlayersExample.KEYBOARD_INDEX` (a public constant of an example) | The first Fixed ([#1054](https://github.com/b3dgs/lionengine/pull/1054)); the second kept, being public |
| Q7 | Low | `AudioDecodingException` declares a `serialVersionUID`, against the rule the five other exceptions follow | Fixed ([#1054](https://github.com/b3dgs/lionengine/pull/1054)) |
| Q8 | Low | Four Javadoc comments announce as "later" something that exists (`World`, `WorldConfig`, `Collidable`, `AudioStreamDecoder`) | Fixed ([#1054](https://github.com/b3dgs/lionengine/pull/1054)) |
| Q9 | Low | Test code repeated inside a module (showcase launch tests, `runtime` scenes, `network` measures) and array growth written eight times in `multiplayer` | **Done** (batch 10; `showcase` case dropped) |
| Q10 | Low | 40 public fixtures of the test JARs have no `@since` | **Done** (ADR-0155) |
| Q11 | Low | `GamepadRig.await` measures its timeout with the wall clock | Fixed ([#1054](https://github.com/b3dgs/lionengine/pull/1054)) |
| Q12 | Low | The decoders' internals (`PngChunks`, `WavInput`, `OggPackets`, `TiledLayer`, `LibretroPreset` and others) are tested only through their public entry: direct malformed-input tests would serve the hostile-file goal | Noted |

### 2.4 Gap analysis against a modern 2D engine

Compared with what LibGDX, MonoGame/FNA, Godot (2D), LÖVE and Phaser give a 2D game out of the box. Ranked by value for the first game (Phase 6 of `docs/roadmap.md`) over effort; "Area" is the section of `docs/engine-features.md` the capability would extend. None of these is in the roadmap today unless stated; each one needs an owner decision (a requirement and an ADR) before a batch, so they are proposals, not batches.

| Rank | Missing capability | Value | Effort | Area of `engine-features.md` | Notes |
|---|---|---|---|---|---|
| 1 | Save data: a writable store (settings, save slots, bindings) per platform | High: every released game needs it | S–M | Resources and data files | **Done** (ADR-0189 to ADR-0193). Resources were read-only; the showcase games cannot keep their settings. Desktop folder and Android files directory behind one contract |
| 2 | Blend modes (additive, multiply) and drawn primitives (line, rectangle, circle) in the render commands | High: glow, light, particles, debug drawing | M | Window, display and rendering | **Done** (ADR-0196, ADR-0197). `CommandBuffer` drew tinted textures only; no blend state in `render-api`. State (2026-12-06): blend modes done (`NORMAL`, `ADDITIVE`, `MULTIPLY`, [ADR-0196](docs/decisions/0196-blend-modes-of-render-command-entries.md), platform-and-rendering batch 7); drawn primitives done (`Shapes`, [ADR-0197](docs/decisions/0197-drawn-primitives-shapes-of-a-white-pixel.md), platform-and-rendering batch 8): rank 2 done |
| 3 | Particles (emitters, pooled, data-driven) | High | M | Images, sprites and animations | **Done** ([ADR-0211](docs/decisions/0211-particle-emitters-in-graphics.md), [`features/particles.md`](docs/features/particles.md)). Needs rank 2 for additive blending; zero-allocation pool fits the engine rules. State (2026-12-07): decided (owner answers to `OQ-217`); batch 1 (the emitter and its definition in code, `ParticleExample`), batch 2 (definition files, [ADR-0214](docs/decisions/0214-particle-definition-files.md)) and batch 3 (Star Moth and Grim Hollow use particles: sparks, blood, smoke, embers, rain, dust) done |
| 4 | Text: proportional bitmap fonts (BMFont/AngelCode), line wrapping, alignment in a box | High | M | Images, sprites and animations | **Done** (text batches 1 to 4, ADR-0195). `BitmapFont` was monospaced, one line |
| 5 | Tweens, timers and easing shared by all modules | High | S | Game loop and timing | **Done** (ADR-0194: `Easing`, `Tween`, `Timer`; `ZoomCurve` removed) |
| 6 | Interface widgets: focus navigation, buttons, lists, sliders for menus, with gamepad and touch | High | L | Scenes and navigation | **In progress**: [`docs/features/ui-widgets.md`](docs/features/ui-widgets.md), 6 batches, decided on 2026-12-06 ([ADR-0198](docs/decisions/0198-interface-widgets-in-a-ui-module.md), `OQ-211`); batches 1 to 5 done (ADR-0201, ADR-0203, ADR-0207, ADR-0216, ADR-0222: the list, nine-slice images and the menu demonstrator); batch 6 (the showcase games on `ui`, optional, ADR-0225) in progress, four of five games moved (Neon Rally left) |
| 7 | Scene composition and split screen (`composition`, already Phase 3, no feature page) | Medium–high | M | Multiplayer and network (local) | **Done** (five batches, ADR-0147 to ADR-0153) |
| 8 | Texture atlas (packing at load, sub-rectangles) and Aseprite sheet import | Medium–high on Android | M–L | Images, sprites and animations | **Done** (batches 1 to 4, ADR-0228, ADR-0237, ADR-0241): [`docs/features/texture-atlas.md`](docs/features/texture-atlas.md), 4 batches, decided on 2026-12-07 ([ADR-0228](docs/decisions/0228-texture-atlas-packed-in-the-image-cache-frame-sheets-and-aseprite-import.md)); batch 1 (packing at load in the image cache), batch 2 (frame sheets, [ADR-0237](docs/decisions/0237-texture-atlas-batch-2-frame-sheet-signatures-and-details.md)) and batch 3 (the Aseprite import, [ADR-0241](docs/decisions/0241-texture-atlas-batch-3-aseprite-loader-signatures-and-details.md)) and batch 4 (Grim Hollow packs its images: 9 texture changes instead of 57 in a hunt) done. Was: one texture per image, one draw call per texture change (review finding P5) |
| 9 | Tile maps: several layers, flipped and rotated tiles, animated tiles, slopes (ADR-0034 defers them), LDtk import | Medium–high | M each | Tile maps | **Done** (the showcase, batch 7, optional): several layers done ([ADR-0182](docs/decisions/0182-several-tile-layers-of-a-tiled-map.md), one tile map per Tiled layer, 2026-12-05); the rest specified and decided on 2026-12-07 ([`docs/features/tile-map-extensions.md`](docs/features/tile-map-extensions.md), 7 batches, [ADR-0229](docs/decisions/0229-tile-map-orientations-animated-tiles-slopes-and-ldtk.md), owner answers to `OQ-226`): eight orientations per cell, an animation per tile in game time, floor slopes from edge heights followed by the standard collision, LDtk levels in `tilemap`; flipped and rotated tiles done (batch 1, [ADR-0231](docs/decisions/0231-tile-map-extensions-batch-1-orientation-signatures-and-details.md), 2026-12-07), animated tiles done (batch 2, [ADR-0236](docs/decisions/0236-tile-map-extensions-batch-2-animated-tile-signatures-clock-and-chunks.md), 2026-12-07), slope tiles and their query done (batch 3, [ADR-0240](docs/decisions/0240-tile-map-extensions-batch-3-slope-value-query-and-tiled-heights.md), 2026-12-07), the collision on slopes done (batch 4, [ADR-0263](docs/decisions/0263-tile-map-extensions-batch-4-collision-on-slopes.md), 2026-12-07), the LDtk tile layers and tilesets done (batch 5, [ADR-0264](docs/decisions/0264-tile-map-extensions-batch-5-ldtk-tile-layers-and-tilesets.md), 2026-12-08), the LDtk entities, their fields and the slopes of LDtk tilesets done (batch 6, [ADR-0267](docs/decisions/0267-tile-map-extensions-batch-6-ldtk-entities-fields-and-slopes.md), 2026-12-08). Was: the Tiled loader refused these with a message |
| 10 | Collision: circles, ray casts, swept test for fast objects, solid objects pushing each other, moving platforms | Medium–high | M–L | Objects and behaviors | **Done** for kinematic collision ([`docs/features/collision.md`](docs/features/collision.md), 6 batches, decided on 2026-12-06, all done (circles, rays and sweeps in `physics`; circle objects and the ray cast of objects; swept objects; solid objects and moving platforms; pushable objects; the showcase, 2026-12-07: a moving plank, a lift and a crate in Fox Hop, the swept bolts of Star Moth, the arrows of Grim Hollow cast as rays), [ADR-0210](docs/decisions/0210-kinematic-collision-circles-rays-swept-and-solid-objects.md), `OQ-216`): the line is now kinematic collision, still no mass, rotation, friction, bounce or joints; rigid bodies in an optional module `dynamics` are decided ([`docs/features/rigid-bodies.md`](docs/features/rigid-bodies.md), 6 batches, [ADR-0221](docs/decisions/0221-rigid-body-dynamics-module.md), owner answers to `OQ-222` of 2026-12-07; batch 1 done on 2026-12-07, ADR-0224: oriented boxes, convex polygons, mass properties and contact manifolds in `physics`). Was: detection plus tile push-out only |
| 11 | Debug overlay: frame time, draw calls, allocation, collision boxes, a log console | Medium | S–M | Window, display and rendering | **Done** ([`docs/features/debug-overlay.md`](docs/features/debug-overlay.md) batch 1, [ADR-0215](docs/decisions/0215-debug-overlay-module.md), `OQ-219`): the optional module `debug` with `FrameStats`, `LogConsole`, `CollisionBoxes` and `DebugOverlay`, `RenderBackend.getDrawCalls()` counted by `render-awt` and `render-opengl`, the heap and an optional allocation counter; example `DebugOverlayExample`. The overlay in a showcase game stays optional |
| 12 | Audio: stereo pan and positional attenuation, pitch, a low-pass or duck on pause | Medium | S–M | Audio | **Done** ([`docs/features/audio-pan-pitch-and-filters.md`](docs/features/audio-pan-pitch-and-filters.md), [ADR-0213](docs/decisions/0213-audio-pan-pitch-positional-sounds-and-low-pass.md), `OQ-218`): a balance pan and a pitch per voice in the shared mixer, `SoundEmitter` with the listener and a linear range, a one-pole low-pass per mixer group, example `SpatialSoundExample` |
| 13 | Text input (typed characters, IME on Android) | Medium | M | Input | **Done** ([`docs/features/input.md`](docs/features/input.md) batch 10, [ADR-0205](docs/decisions/0205-typed-text-stream.md), `REQ-IN-008`): `TypedText` per step on AWT, GLFW and the Android hardware keyboard, repeats included, example `NameEntryExample`. Not done: the Android on-screen keyboard and the composition of an input method, a text field widget |
| 14 | Gamepad rumble and Android vibration | Medium | S | Input | **Done** ([`docs/features/input.md`](docs/features/input.md) batch 9, [ADR-0202](docs/decisions/0202-gamepad-rumble-and-android-vibration.md), `OQ-214`): `canRumble`, `rumble` and `stopRumble` on `InputDevice`, SDL rumble on the desktop, gamepad vibrators and the phone on Android, rumble in Fox Hop and Star Moth, Fox Hop played with a gamepad |
| 15 | Localization: string tables by language, plural forms | Medium | S | Resources and data files | **Done** ([`docs/features/localization.md`](docs/features/localization.md), [ADR-0200](docs/decisions/0200-localization-string-tables-and-plural-rules.md), `OQ-213`): `StringTable` and CLDR plural rules in `core`, `StringTableLoader` in `resources` |
| 16 | A* with costs and diagonal moves, steering helpers, a state machine for AI and animation | Medium | M | Objects and behaviors | **Done**: [`docs/features/game-ai.md`](docs/features/game-ai.md), 6 batches, decided on 2026-12-07 ([ADR-0230](docs/decisions/0230-game-ai-a-star-steering-and-state-machines.md), `OQ-227`): A* in `pathfinding`, a shared state machine in `core` with animation states in `graphics`, steering with flocking and obstacle avoidance in `traits`, a new area of `engine-features.md`; batch 1 (A*, `GridPathFinder`, ADR-0232), batch 2 (state machine, `StateMachine`, ADR-0235), batch 3 (animation states, `AnimationStates`, ADR-0238), batch 4 (steering, `Steering`, ADR-0255) batch 5 (flocking and obstacle avoidance, `Steering.separate`, `align`, `cohere`, `avoid`, ADR-0262) done on 2026-12-07, and batch 6 (Grim Hollow's monsters and Pearl Puff's jellies on `StateMachine`, the monsters walking by `Steering.arrive` and `separate`, ADR-0265) on 2026-12-08. Was: `pathfinding` had the distance map only (ADR-0141 left the rest to a game need) |
| 17 | Packaging: a game project template (Maven archetype), `jpackage` and Android bundle recipes, releases on Maven Central (ADR-0042) | Medium, high at release | M | Platforms | Phase 6 creates the first game repository: the template shortens it |
| 18 | ZIP archive provider (`resources-archive`, reserved for the local agents) | Low–medium | S | Resources and data files | **Done** (resources batch 4, 2026-12-06, by a cloud agent at the owner's request, [ADR-0212](docs/decisions/0212-zip-archive-resource-provider.md)): `ArchiveProvider`, example `ArchiveExample` |
| 19 | Lights and normal maps, screen-space effects per layer | Low–medium | L | Window, display and rendering | **Done**: [`docs/features/lights-and-layer-effects.md`](docs/features/lights-and-layer-effects.md), 4 batches, decided on 2026-12-06 ([ADR-0209](docs/decisions/0209-lights-normal-maps-and-effects-after-a-layer.md), `OQ-215`, option A of each point): effects after a layer (batch 1, 2026-12-06), point lights with an ambient color (batch 2, 2026-12-06), normal maps (batch 3, 2026-12-07, [ADR-0223](docs/decisions/0223-normal-maps-batch-3-signatures-light-height-and-backend-details.md)), then the helpers and the lights example (batch 4, 2026-12-07, ADR-0226). After rank 2 (done); the filter chain covered the whole frame only |
| 20 | Frame capture (screenshot) for the game and for tests | Low–medium | S | Window, display and rendering | **In progress**: specified in [`docs/features/frame-capture.md`](docs/features/frame-capture.md), 4 batches, decided on 2026-12-06 ([ADR-0199](docs/decisions/0199-frame-capture-and-png-encoder.md), `OQ-212`), all 4 batches done (2026-12-06): `capture(FrameSource, int[])`, parity tests on it, `PngEncoder`, `ScreenshotExample`. **Done**. The parity test reads frames with private helpers |
| 21 | Web target (TeaVM) and iOS | Low now | XL | Platforms | No reflection and no hidden thread help; out of the vision's scope today |
| 22 | Video playback, a scripting language, an editor | Low | L–XL | — | Non-goals of `docs/vision.md` |

Suggested order for the owner: 1, 2, 5 and 4 before the first game starts (each is small and every game needs it), 3 and 11 right after rank 2, 7 as the open Phase 3 item, then 6 and 8 driven by the first game's needs (an engine change request each, ADR-0023).

## 3. Pull requests

All against `rewrite/v11`, all merged by the CI itself (none by hand, none closed unmerged).

| Pull request | Topic | Merged by | Checks before the push |
|---|---|---|---|
| [#1046](https://github.com/b3dgs/lionengine/pull/1046) | CI: one build per pull request, merged by the build itself; shared setup action | the new `merge` job of `build.yml` (code path) | `mvn -B verify`, the four structural checks, `check-sonar.py` (clean), self-review (3 findings: 2 fixed, 1 accepted, section 6) |
| [#1047](https://github.com/b3dgs/lionengine/pull/1047) | Documentation consistency | `auto-merge-agent-prs.yml` (documentation path) | `check-docs.py` |
| [#1048](https://github.com/b3dgs/lionengine/pull/1048) | Process: checklists, exact files to read, one place per fact | documentation path | `check-docs.py` |
| [#1049](https://github.com/b3dgs/lionengine/pull/1049) | README, showcase screenshots, four logo proposals | documentation path | `check-docs.py`, the SVG files rendered and looked at |
| [#1054](https://github.com/b3dgs/lionengine/pull/1054) | Small code fixes of the review (one module each, no public API) | code path | `mvn -B verify`, the structural checks, `check-sonar.py` |
| [#1055](https://github.com/b3dgs/lionengine/pull/1055) | Review report, follow-up batches, five open questions | documentation path | `check-docs.py` |
| this one | The report and the follow-up page brought up to date with android-frontend batch 6, merged by another session during the review | documentation path | `check-docs.py` |

The third merge path, a draft made ready, was exercised by another session's pull request ([#1050](https://github.com/b3dgs/lionengine/pull/1050)) twenty minutes after the CI change: build of the merge result, wait for the two checks, merge.

Fixed in #1054, each inside one module: no trigonometry for an unrotated quad in `GlQuads` (P1, with two tests); `LibretroPreset.getShaderLine` removed (Q6); `AudioDecodingException` without `serialVersionUID` (Q7); four stale Javadoc sentences (Q8); `GamepadRig.await` on `System.nanoTime()` (Q11); a diagnosis message on the two capture assertions of `DesktopRendererParityTest` (Q3); `.vert` and `.frag` counted as assets by `check-provenance.py` (A9, the two shader files of the examples were already covered by their folder's provenance file).

## 4. CI metrics before and after

Before: medians of the last 25 successful runs of each kind before the change (runs of 2026-11-30 and 2026-12-01). After: the first three code pull requests built with the new workflows (#1046, #1050 and #1054) and the first three documentation ones; three runs are a small sample, and the times of an unchanged job vary by a minute between runs (`linux`: 6.0 min median before, 7.6, 6.8 and 6.6 after, with the same commands plus a 2-second check).

| Per merged code pull request | Before | After |
|---|---|---|
| Maven builds of the merge result before the merge | 2 (`linux`, and `verify` of the auto-merge workflow) | 1 (`linux`) |
| `auto-merge-agent-prs` run | 5.7 runner-minutes (`verify` 3.9, `merge` 1.8 of polling) | 0.15 (`verify`: documentation check and change detection) |
| Merge job | inside the 1.8 above | 0.2 (`merge` of `build.yml`) |
| `android` job | 5.9 min (install step 126 s) | 5.3, 5.4 and 5.8 min (install step 78 s, 92 s and 93 s) |
| Other jobs (`linux`, two `desktop`, `benchmark`, and `linux` plus `benchmark` after the merge) | 26.3 runner-minutes | unchanged |
| Total, with the medians of the unchanged jobs | about 38 runner-minutes | about 32 runner-minutes (minus 15 %) |
| Time from the push to the merge, one pull request alone | 7 to 8 min | 7.8 min for #1046 and 6.9 min for #1054 (set by `linux`) |
| Time to the merge with several pull requests open | each waited for the whole auto-merge run of the one before (about 8 min each); a third one waiting cancelled the second (4 cancelled runs, and 12 builds started by a push to `rewrite/v11`, that is merges made by hand, in four days) | the merge job alone is serialized (10 s); no waiting on another pull request's build |
| Workflow YAML | 798 lines in 4 files, the JDK and Maven setup written five times | 764 lines in 5 files and one action, the setup written once |

A documentation-only pull request is merged in 60 to 90 seconds by two small jobs (unchanged); pull requests that edit only `.claude/` or `local-agents/` now take that path instead of the 24 runner-minutes of a full build with the Android job.

Not done, with the gain each would bring (decision packet P1, [#1051](https://github.com/b3dgs/lionengine/issues/1051)): the benchmark job once per change instead of twice (2.4 runner-minutes); the `desktop` jobs made blocking now that they are green (no time gain, a quality gain).

## 5. Batches

The deferred work is written as ten batches in [`docs/features/review-follow-ups.md`](docs/features/review-follow-ups.md) (`PROPOSED`: the owner validates the page, drops or reorders batches), with their files to read and acceptance results, and a row in the batch status of [`docs/features/README.md`](docs/features/README.md). Model and effort follow [`docs/agent-workflow.md`](docs/agent-workflow.md), "Cloud model routing".

State on 2026-12-06: batches 1 to 8 and 10 done, batch 9 dropped; only the device measure of batch 2 is left, with the owner. The table below is the original plan.

| Order | Batch | Module | Model | Effort | Depends on |
|---|---|---|---|---|---|
| 1 | Audio mixer without a lock held while mixing (P2) | `audio-mixer` | Opus | `xhigh` (threading) | nothing |
| 2 | OpenGL batch path: buffer streaming, packed colors, bulk texture upload (P3) | `render-opengl` | Opus | `high` (measured on a device) | the owner's run of `AndroidStepBenchmarkTest` on the reference phone (ADR-0145) for the device measure |
| 3 | AWT renderer per-frame costs (P8) | `render-awt` | Sonnet | `medium` | nothing |
| 4 | Pointer moves coalesced (P10) | `input-api` | Sonnet | `medium` | nothing |
| 5 | Platform tests that fail instead of skipping (Q2) | aggregator POM, desktop test fixtures | Sonnet | `medium` | nothing |
| 6 | Window test of `render-awt` read where it is drawn (Q1) | `render-awt` tests | Sonnet | `medium` | nothing |
| 7 | Module check over the Android modules (A1, A9) | `scripts/`, `android/input-android` | Sonnet | `medium` | nothing |
| 8 | Android checklist: what desugaring already carries (A2) | `docs/`, `android/verification` | Sonnet | `medium` | nothing |
| 9 | Allocation tests of the frame path (P12) | `render-api`, `graphics`, `tilemap`, `input-api` (one pull request each) | Sonnet (`test-writer`) | `medium` | nothing |
| 10 | Test helpers shared inside a module (Q9) | `showcase`, `runtime`, `network`, `multiplayer` (one pull request each) | Sonnet (`test-writer`) | `low` | nothing |

Already in the batch status before the review: android-frontend batch 6 (done meanwhile by another session, ADR-0145), output-filtering batch 4 (the real `HQ2X`, after its license record), resources batch 4 (`resources-archive`, reserved for the local agents); each now lists its files to read.

A Fable row was added to the routing table: the integrated review before a phase and unattended runs over several topics, or an investigation an Opus `xhigh` session could not close. Not for single batches.

### Next batch prompt

While the review ran, another session finished android-frontend batch 6 (the showcase games on Android, ADR-0145, [#1053](https://github.com/b3dgs/lionengine/pull/1053)): the next batch of the status table is now the feature page of `composition`, written and asked to the owner before any code, which that session's report covers. The prompt below is the first batch this review adds, ready to run once the owner validates the follow-up page:

```text
Model: Opus. Effort: xhigh (threading between the game thread and the mixing thread, docs/agent-workflow.md "Cloud model routing").

Implement review-follow-ups batch 1 (audio mixer without a lock held while mixing; REQ-PERF-001, review finding P2) of docs/features/review-follow-ups.md and open a PR against rewrite/v11. Follow the engine-batch skill (.claude/skills/engine-batch/SKILL.md) for everything not stated here.

Depends on: nothing.

Files to read (exact; nothing else up front):
• docs/features/review-follow-ups.md: batch 1, "Expected behavior", "Acceptance criteria"
• docs/features/audio-short-and-long-sounds.md: "Expected behavior" (voices, stop, isPlaying), "Lifecycle and concurrency"
• docs/decisions/0070-*.md and 0126-*.md (the mixing thread and the shared mixer); docs/implementation-guide.md section 7
• lionengine-audio-mixer/src/main/java/**/SoftwareMixer.java, MixVoice.java, MixLoop.java, MixOutput.java and their tests; lionengine-audio-api/src/main/java/**/StreamBuffer.java
• lionengine-audio-api test JAR: AudioBackendContract (must pass unchanged); android/audio-android/src/test (its JVM tests)

Context:
• SoftwareMixer.mix holds one lock for a whole buffer, the decoding of a stream chunk included; play, stop, setGain and isPlaying of the runtime thread take the same lock.
• The mixer is shared by JavaSoundBackend and AndroidAudioBackend (ADR-0126).

Points to ask me first, in one round (each with the recommended option first):
• none expected: no public signature changes. Stop and ask if the documented meaning of stop ("at once") or isPlaying cannot be kept.

Scope:
• The requests of the runtime thread reach the mixing thread without a lock held during the mix; package-private code only.
• New ADR: none unless a thread rule of ADR-0070 or ADR-0126 must change (then stop and ask).

Tests:
• A mixing thread stalled inside a slow stream decoder while the test thread calls play, stop, setGain and isPlaying within a bound; SoftwareMixerAllocationTest on mix with AllocationMeasure.steadyState.

Acceptance (checked before the report):
• AudioBackendContract passes unchanged on the JVM backends; the new stall test fails on the code before the change and passes after.
• api-index.md needs no edit (check-api-index.py prints OK).
• The mix time of 32 voices before and after, in docs/testing.md.

Docs beyond the skill's standard list:
• none.
```

## 6. Decision packets, open questions and decisions made on the owner's behalf

### Decision packets (GitHub issues, applied with `@claude plan` then `@claude apply`)

All decided and applied (2026-12-02): P1 by ADR-0152, P2 by ADR-0154. The five open questions below are all **resolved** (ADR-0155, ADR-0156 to ADR-0158, ADR-0163, ADR-0164); `OQ-189`, `OQ-190` and `OQ-174` stay postponed by the owner.

| Packet | Subject | Recommendation |
|---|---|---|
| P1, [#1051](https://github.com/b3dgs/lionengine/issues/1051) | When the benchmark and the desktop jobs of the CI run (C7, C10) | Benchmark after the merge only (a new ADR superseding decision 7 of ADR-0079); Windows and macOS jobs blocking, both platforms claimed (REQ-SUPPORT-001) |
| P2, [#1052](https://github.com/b3dgs/lionengine/issues/1052) | Shared platform support types in `platform-api` (A3) | One worker pool, one platform event and one listener list in `platform-api`, the pointer conversion in `input-api`, in two batches |

### Open questions added to `docs/open-questions.md`

| ID | Subject | Recommendation in the row |
|---|---|---|
| `OQ-196` | API index check of a documentation-only pull request (C9) | Leave it; the author runs the check |
| `OQ-197` | Read paths of the per-frame loops: command buffer, tile map chunks, trait iteration, camera values (P4, P6, P7, P9) | Measure on the reference phone first (the benchmark tests of ADR-0145 exist, the run is the owner's), then one ADR for the paths over budget |
| `OQ-198` | Unused `core` dependencies; LWJGL test settings of five modules and the missing macOS profile in `examples` (A5, A6) | Clean the POMs; centralize in the aggregator with the run on a Mac |
| `OQ-199` | Conventions before the 11.0.0 API is frozen: closing, listeners, `@since` on test JARs, module names, the wording of the thread rule (A7, A8, Q10, D14) | One packet for the rules; keep the module names |
| `OQ-200` | Size limit and shared helper for whole-file reads (Q4, Q5) | `Resources.readBytes(key, limit)` and `ResourceKey.getExtension()`, 1 MiB for shader files |

### Decisions made on the owner's behalf, to double-check

1. **The build workflow now merges.** `build.yml` has a job with write permission (`merge`, through `merge-agent-pr.yml`), where only the auto-merge workflow had one. The allow-list of authors and branch prefixes is the same as before and is now written in two files. To undo: remove the `merge` job and restore the previous `auto-merge-agent-prs.yml` (one revert of #1046).
2. **The Android job installs the modules with `-T 1C -Dcheckstyle.skip=true -Dmaven.javadoc.skip=true`.** The implementation guide forbids skip flags "to make a change pass"; this step only feeds Gradle and the `linux` job of the same run runs checkstyle and the Javadoc on the same commit, so the sentence of the guide that already allowed `-DskipTests` there was extended. If you prefer the plain install, the cost is about 45 seconds per run.
3. **`.claude/` and `local-agents/` count as documentation for the CI.** A pull request that edits only those folders is merged after `check-docs.py`, which does not read them: no check at all, as before for nothing in the build read them either, but without the full build as a side effect.
4. **Merges are serialized by the merge job only.** The earlier group covered the whole run, with the stated aim that "each check runs on the result of the previous merge". It did not achieve that (a waiting run still checks out the merge commit computed at its push), so nothing was lost; `change-process.md` now says what is and is not caught.
5. **`AGENTS.md` asks for less reading**: the state table and one section of `engine-features.md` instead of the whole page, and the files a batch prompt lists. The rules themselves are untouched.
6. **The hand-off history of `agent-workflow.md` was deleted** (12 KB that repeated the feature pages; the git history keeps it), and the batch status rows were cut down to numbers, dates and ADRs. Check that nothing you relied on lived only there: I verified that each feature page has its "State" section, not every sentence.
7. **A Fable row in the model routing table**, as you allowed; it recommends Fable for reviews and unattended multi-topic runs only.
8. **"Objects and behaviors" is now *Available*** in `engine-features.md`, by the page's own rule (every batch merged with its example); the Android measure it still waits for is the owner's run on the reference phone (ADR-0145).
9. **`interfaces.md` section 3 was completed from the code** (seven module rows, eleven types) and `PacketProtection` marked as planned. `interfaces.md` is a `VALIDATED` catalog: I treated the additions as recording merged, reviewed APIs, not as changing a contract.
10. **Two decision packets were filed as GitHub issues** (#1051, #1052), the place the mobile flow of `change-process.md` reads them from, rather than as files.
11. **The follow-up page is `PROPOSED`** and its ten batches are listed in the batch status with "none done": remove the row if you do not want proposed work there.
12. **Documentation-only pull requests were pushed without `check-sonar.py` and without a Maven build** (nothing they change is compiled or analyzed); the two pull requests with workflow or Java changes ran the full pre-push sequence.
13. **A public constant of an example was left in place**: `PlayersExample.KEYBOARD_INDEX` is unused, but public, so I did not remove it.
14. **Not done, on purpose**: the per-frame fixes that are more than a few lines (mixer lock, OpenGL buffers, AWT tint) are batches, not night-time edits, because each needs a measure on a device or a threading review; `A4`/`D18` (benchmarks under the device-test profiles) was left alone because `testing.md` documents it for the audio profile.
