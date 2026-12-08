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

*This summary is the state of 2026-12-01. On 2026-12-08 (details in the status update below): the follow-up batches are done but batch 9, dropped, and the device measure of batch 2, the owner's; batches 11 and 12, added that day, are done; both decision packets are decided and applied; the five open questions are resolved; every rank of the gap analysis is done but rank 17 (packaging, with Phase 6) and ranks 21 and 22 (outside the vision).*

## Status update (2026-12-08)

What has happened since the report of 2026-12-01, read from the merged history of `rewrite/v11`, the batch status of [`docs/features/README.md`](docs/features/README.md) and the state of [`docs/features/review-follow-ups.md`](docs/features/review-follow-ups.md). The tables below carry the same marks in their "State" column, written **Done** (after the report), **In progress** or **Open**.

- **Follow-up batches**: batches 1 (ADR-0160), 2 (desktop part), 3, 4 (ADR-0161), 5, 6, 7, 8 and 10 (its `showcase` case dropped) done; batch 9 dropped (the allocation tests already existed: finding P12 was wrong). A re-check on 2026-12-08 found five noted findings still open and added two batches to the page at the owner's request, both done the same day in one pull request: batch 11, the documentation the review left (D13, D15, D16, D18 with A4; D16 by removing the placeholders, nothing relying on the `master` branch but the rule that agents must not), and batch 12, malformed-input tests of the decoders' internals (Q12). Every finding of the report is now done, decided or noted. Open, the owner's: the frame time of batch 2 on the reference phone (ADR-0145).
- **Decisions taken**: packet P1 by [ADR-0152](docs/decisions/0152-benchmark-after-the-merge-and-blocking-desktop-jobs.md) (benchmark after the merge only, Windows and macOS jobs blocking); packet P2 by [ADR-0154](docs/decisions/0154-shared-platform-support-types-in-platform-api.md) and [ADR-0159](docs/decisions/0159-pointer-conversion-adapters-stay-in-the-input-adapters.md); `OQ-196` to `OQ-200` all resolved ([ADR-0155](docs/decisions/0155-conventions-closing-listeners-since-module-names-and-threads.md), [ADR-0156](docs/decisions/0156-read-path-of-the-command-buffer-and-primitive-camera-reads.md), [ADR-0157](docs/decisions/0157-trait-reader-over-a-query.md), [ADR-0158](docs/decisions/0158-cached-tile-map-chunks-baked-into-textures.md), [ADR-0163](docs/decisions/0163-whole-file-reads-bindings-loader-and-review-dependency-answers.md), [ADR-0164](docs/decisions/0164-lwjgl-test-settings-first-thread-jvm-and-mac-run-checklist.md)). The read paths of P4, P6, P7 and P9 are implemented (command buffer read path and camera reads, trait reader, cached tile map chunks). The parent POM was reduced to what the engine uses on 2026-12-07 ([ADR-0234](docs/decisions/0234-parent-pom-reduced-to-what-the-engine-uses.md), A10).
- **Gap analysis (section 2.4)**: every rank proposed for the engine before the first game is done. Rank 1 (save data, ADR-0189 to ADR-0193); rank 2 (blend modes, ADR-0196; drawn primitives, ADR-0197); rank 3 (particles, 3 batches, ADR-0211, ADR-0214); rank 4 (proportional text, 4 batches, ADR-0195); rank 5 (tweens, timers and easing, 4 batches, ADR-0194); rank 6 (interface widgets, 6 batches, ADR-0198, ADR-0201, ADR-0203, ADR-0207, ADR-0216, ADR-0222, ADR-0225: the five showcase games on `ui` since 2026-12-07); rank 7 (`composition`, 5 batches, ADR-0147 to ADR-0153); rank 8 (texture atlas and Aseprite import, 4 batches, ADR-0228, ADR-0237, ADR-0241); rank 9 (tile maps: several layers, ADR-0182; orientations, animated tiles, slopes and LDtk, 7 batches, ADR-0229, ADR-0231, ADR-0236, ADR-0240, ADR-0263, ADR-0264, ADR-0267, ADR-0268, the last on 2026-12-08); rank 10 (kinematic collision, 6 batches, ADR-0210; rigid bodies in the optional module `dynamics`, 6 batches, ADR-0221, ADR-0224, ADR-0227, ADR-0233, ADR-0239, ADR-0257, ADR-0266, the last on 2026-12-08); rank 11 (debug overlay, 2 batches, ADR-0215); rank 12 (audio pan, pitch, positional sounds and a low-pass, ADR-0213); rank 13 (typed text, ADR-0205; the Android on-screen keyboard, input method composition and a text field widget left out); rank 14 (rumble and vibration, ADR-0202); rank 15 (localization, ADR-0200, the showcase games in six languages, ADR-0204); rank 16 (A*, state machines, animation states, steering, flocking and avoidance, the showcase on them, 6 batches, ADR-0230, ADR-0232, ADR-0235, ADR-0238, ADR-0255, ADR-0262, ADR-0265); rank 18 (ZIP archive provider, ADR-0212); rank 19 (lights, normal maps and effects per layer, 4 batches, ADR-0209, ADR-0223, ADR-0226); rank 20 (frame capture and the PNG encoder, 4 batches, ADR-0199). Not started: rank 17 (packaging, with Phase 6); ranks 21 and 22 stay outside the vision. Also done: the HQ2X and HQ3X scalers (ADR-0168, ADR-0169); Android minimum API 26 (ADR-0162).
- **In progress, outside the review**: three areas the owner added after it, raster effects (batch 4 left), depth in 2.5D (batch 3 left) and the perspective floor (batch 4 left). Open questions: `OQ-239`, `OQ-241` and `OQ-242` resolved by the owner (ADR-0271, 2026-12-08); `OQ-170` postponed by the owner until local agents are used. Waiting on the owner: the device measures (batch 2 above, the Android benchmark of `ecs.md`), the Mac runs (`OQ-174`, `OQ-189`, `OQ-190`, postponed), Phase 6.
- **Stale statuses found by the re-check of 2026-12-08** and fixed with it: the area "Tweens, timers and easing" of [`docs/engine-features.md`](docs/engine-features.md) was still *In progress* with its batch 3 "not done" (all four batches merged on 2026-12-06, now *Available*); the `batch-status` blocks of [`rigid-bodies.md`](docs/features/rigid-bodies.md) and [`tile-map-extensions.md`](docs/features/tile-map-extensions.md) gave a count instead of the batch numbers with their dates and ADRs, and that of [`debug-overlay.md`](docs/features/debug-overlay.md) lacked batch 1.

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
| C7 | Medium | The benchmark job runs on the pull request and again after the merge (2.4 min each); nothing reads the first one before the merge. ADR-0079 (decision 7) fixes both | **Done** ([ADR-0152](docs/decisions/0152-benchmark-after-the-merge-and-blocking-desktop-jobs.md)): after the merge only; in a workflow of its own since [ADR-0269](docs/decisions/0269-ci-the-benchmark-trend-job-in-a-workflow-of-its-own.md), so no pull request lists it as skipped |
| C8 | Low | A pull request that edits only `.claude/` or `local-agents/` started the full build, Android included | Fixed ([#1046](https://github.com/b3dgs/lionengine/pull/1046)): same rule as `docs/` |
| C9 | Low | A documentation-only pull request that edits `docs/api-index.md` is merged without `check-api-index.py` (it needs compiled classes); the next code pull request then fails | Decided: unchanged, the author runs the check (OQ-196, ADR-0163) |
| C10 | Low | The `desktop` jobs (Windows, macOS) are "non-blocking until green" (REQ-SUPPORT-001, ADR-0031) and have been green on the last 25 runs: the owner can now claim both platforms and make the jobs blocking, or keep them as they are | **Done** ([ADR-0152](docs/decisions/0152-benchmark-after-the-merge-and-blocking-desktop-jobs.md)): both blocking |
| C11 | Low | `claude-packet.yml` starts on every issue or pull request comment (the Sonar bot included): 111 skipped runs of the 600; they cost nothing but hide the real runs | **Done** ([ADR-0270](docs/decisions/0270-ci-decision-packets-started-by-a-label.md): started by the labels `claude-plan` and `claude-apply` on an issue, 2026-12-08) |
| C12 | Low | The `android` artifact lacked the reports of `audio-android` | Fixed ([#1046](https://github.com/b3dgs/lionengine/pull/1046)) |
| C13 | Low | The documentation check at merge time runs on the merge result computed when the pull request was pushed, not on the branch as it is at the merge: two open pull requests taking the same ADR number are caught only by the conflict of their index lines. The earlier text of `change-process.md` claimed more | Fixed in the text ([#1046](https://github.com/b3dgs/lionengine/pull/1046)); the gap is **Done** as mitigated (2026-12-08): ADR and question numbers are reserved per batch and the generated regions are merged by their sources ([ADR-0218](docs/decisions/0218-generated-shared-documents-reserved-ids-and-parallel-batches.md)), and after each merge every agent pull request is updated from the base and built again ([ADR-0219](docs/decisions/0219-ci-branch-update-of-agent-pull-requests-without-a-stored-token.md)) |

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
| D12 | Medium | `composition` and `resources-archive` hold no code, but nineteen seam rows of `interfaces.md`, `contracts.md` and the glossary name `composition` in the present tense | Section 3 Fixed ([#1047](https://github.com/b3dgs/lionengine/pull/1047)); the seam rows **Done** by the code itself: both modules hold code since ADR-0147 and ADR-0212 |
| D13 | Low | `Jump`, `Movement`, `Collision`, `Gravity` and `Lifetime` are written as type names in `contracts.md`, the glossary, `testing.md` and the API index; the classes are `JumpSystem` and so on | **Done** (batch 11, 2026-12-08) |
| D14 | Low | `conventions.md` and `vision.md`: "the engine starts no thread by itself", true of the shared modules only | **Done** (OQ-199, ADR-0155) |
| D15 | Low | The glossary lacks the terms of recent decisions (one-way platform, parallax layer, tile contact, contact side, screen flash, distance map, world epoch) | **Done** (batch 11, 2026-12-08: 22 rows, with the terms of the capabilities done since) |
| D16 | Low | Two placeholders "filled when the v11 API exists" remain (`api-index.md`, `game-development-guide.md`) although the API exists | **Done** (batch 11, 2026-12-08: both removed at the owner's answer, nothing relying on `master` but the rule that agents must not) |
| D17 | Low | `engine-features.md` keeps each area's "Works now" as one paragraph of up to 8 KB: every batch rewrites a whole line, and the page costs 13,000 tokens to read | Reduced ([#1048](https://github.com/b3dgs/lionengine/pull/1048): agents read the table and one section); splitting the paragraphs into one bullet per example is Noted (2026-12-08: the page is 109 KB, its longest paragraph 6.8 KB; several areas use bullets already) |
| D18 | Low | `testing.md` says the `audio-device-tests` profile runs the benchmarks without asserting; `gamepad-device-tests` does the same without the documents saying so, and the two profiles cannot be combined | **Done** (batch 11, 2026-12-08) |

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
| P13 | Low | To measure: `UdpTransport.poll` (an address object per datagram inside the JDK), `AwtTextures.getImage` (an image Java2D cannot accelerate), `Math.floor` on API 21 | Noted (`Math.floor` on API 21 no longer applies: the minimum is API 26 since ADR-0162; the other two stay to measure, `UdpTransport.poll` on an Android device, `AwtTextures.getImage` on a desktop with a graphics card) |

#### Architecture, modules and build

| # | Severity | Finding | State |
|---|---|---|---|
| A1 | Medium | `check-modules.py` reads the Maven POMs only: the five Android library modules are outside REQ-CORE-005, and `input-android` tests against the `runtime` test JAR outside its main closure (ADR-0045, rule 4). The script also accepts a shared module depending on a desktop-only one | **Done** (batch 7) |
| A2 | Medium | `android-compatibility.md` says shared code avoids `Map.putIfAbsent` and `Math.floorDiv` (API 24), but `tilemap`, `render-opengl` and `graphics` use `putIfAbsent`, `getOrDefault`, `Collection.stream().toList()`, `Math.floorDiv`, `Double.hashCode` and `Integer.toUnsignedString`. They pass on the API 21 emulator through D8 and the desugared library, but none is in the verified list | **Done** (batch 8: probes and checklist) |
| A3 | Medium | The three platforms repeat the same code: the inbox event class (identical in AWT and Android, one line apart in LWJGL), the worker pool, the pointer conversion, the listener lists (three different techniques), parts of the display state: 500 to 700 lines | **Done** ([ADR-0154](docs/decisions/0154-shared-platform-support-types-in-platform-api.md), platform-and-rendering batch 5; pointer conversion kept per adapter, ADR-0159) |
| A4 | Low | The profiles `audio-device-tests` and `gamepad-device-tests` each exclude only the other device tag: both also run the benchmarks without asserting them (documented in `testing.md` for the audio one only), and the two cannot be combined | **Done** (batch 11, D18) |
| A5 | Low | The LWJGL JVM arguments are copied in five POMs and the macOS first-thread profile exists in two of the three modules that open GLFW windows in tests: `-Pplatform-tests` would fail in `examples` on a Mac | **Done** for the LWJGL settings (ADR-0164); macOS `OQ-189`, `OQ-190` postponed (**Open**) |
| A6 | Low | `camera` and `resources` declare a compile dependency on `core` that neither their code nor their tests use; `render-api`, `physics` and `pathfinding` use it in tests only; `test-support` declares `runtime` without using it in main code | Fixed for `camera` and `resources`; the others kept by ADR-0045 (OQ-198 point 1, ADR-0163) |
| A7 | Low | Closing and listeners follow three styles: `AutoCloseable` or a plain `close()`, `addXxxListener`/`removeXxxListener` or a single `setXxxListener` | **Done** (ADR-0155) |
| A8 | Low | Module names mix three logics (`input-glfw` beside `platform-lwjgl` and `input-sdl`; `render-libretro` among the render backends; `graphics` and `resources` without `-api` while the `-api` modules hold concrete logic) | **Done** (ADR-0155: names kept) |
| A9 | Low | The Android module list is kept by hand in five places; `check-provenance.py` ignores `.vert` and `.frag` shader files (two in `examples`) | **Done** (batch 7); shader extensions Fixed ([#1054](https://github.com/b3dgs/lionengine/pull/1054)) |
| A10 | Low | The parent POM is a snapshot (accepted by ADR-0051): the same commit can fail later; its `jdk25` profile would compile the shared modules at Java 25 | **Done** in part ([ADR-0234](docs/decisions/0234-parent-pom-reduced-to-what-the-engine-uses.md): the parent reduced to what the engine uses, its `jdk25` profile removed, a newer snapshot fetched at each build); the snapshot itself kept by the owner |
| A11 | Info | `composition` (11 dependencies) and `resources-archive` hold only a package description (both hold code since ADR-0147 and ADR-0212); large classes (`Audio` 1,150 lines, `TileMap`, `World`, `NetworkServer`, `Camera` with 39 public methods) are mostly Javadoc and none is a god class | **Done** (no longer applies: both modules hold code; the large classes need no change, 2026-12-08) |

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
| Q12 | Low | The decoders' internals (`PngChunks`, `WavInput`, `OggPackets`, `TiledLayer`, `LibretroPreset` and others) are tested only through their public entry: direct malformed-input tests would serve the hostile-file goal | **Done** (batch 12, 2026-12-08: `PngChunksTest`, `WavInputTest`, `OggPacketsTest`, `TiledLayerTest`, `LibretroPresetTest`) |

### 2.4 Gap analysis against a modern 2D engine

Compared with what LibGDX, MonoGame/FNA, Godot (2D), LÖVE and Phaser give a 2D game out of the box. Ranked by value for the first game (Phase 6 of `docs/roadmap.md`) over effort; "Area" is the section of `docs/engine-features.md` the capability would extend. None of these is in the roadmap today unless stated; each one needs an owner decision (a requirement and an ADR) before a batch, so they are proposals, not batches.

| Rank | Missing capability | Value | Effort | Area of `engine-features.md` | Notes |
|---|---|---|---|---|---|
| 1 | Save data: a writable store (settings, save slots, bindings) per platform | High: every released game needs it | S–M | Resources and data files | **Done** (ADR-0189 to ADR-0193). Resources were read-only; the showcase games cannot keep their settings. Desktop folder and Android files directory behind one contract |
| 2 | Blend modes (additive, multiply) and drawn primitives (line, rectangle, circle) in the render commands | High: glow, light, particles, debug drawing | M | Window, display and rendering | **Done** (ADR-0196, ADR-0197). `CommandBuffer` drew tinted textures only; no blend state in `render-api`. State (2026-12-06): blend modes done (`NORMAL`, `ADDITIVE`, `MULTIPLY`, [ADR-0196](docs/decisions/0196-blend-modes-of-render-command-entries.md), platform-and-rendering batch 7); drawn primitives done (`Shapes`, [ADR-0197](docs/decisions/0197-drawn-primitives-shapes-of-a-white-pixel.md), platform-and-rendering batch 8): rank 2 done |
| 3 | Particles (emitters, pooled, data-driven) | High | M | Images, sprites and animations | **Done** ([ADR-0211](docs/decisions/0211-particle-emitters-in-graphics.md), [`features/particles.md`](docs/features/particles.md)). Needs rank 2 for additive blending; zero-allocation pool fits the engine rules. State (2026-12-07): decided (owner answers to `OQ-217`); batch 1 (the emitter and its definition in code, `ParticleExample`), batch 2 (definition files, [ADR-0214](docs/decisions/0214-particle-definition-files.md)) and batch 3 (Star Moth and Grim Hollow use particles: sparks, blood, smoke, embers, rain, dust) done |
| 4 | Text: proportional bitmap fonts (BMFont/AngelCode), line wrapping, alignment in a box | High | M | Images, sprites and animations | **Done** (text batches 1 to 4, ADR-0195). `BitmapFont` was monospaced, one line |
| 5 | Tweens, timers and easing shared by all modules | High | S | Game loop and timing | **Done** (ADR-0194: `Easing`, `Tween`, `Timer`; `ZoomCurve` removed) |
| 6 | Interface widgets: focus navigation, buttons, lists, sliders for menus, with gamepad and touch | High | L | Scenes and navigation | **Done**: [`docs/features/ui-widgets.md`](docs/features/ui-widgets.md), 6 batches, decided on 2026-12-06 ([ADR-0198](docs/decisions/0198-interface-widgets-in-a-ui-module.md), `OQ-211`); batches 1 to 5 (ADR-0201, ADR-0203, ADR-0207, ADR-0216, ADR-0222: the list, nine-slice images and the menu demonstrator) and batch 6 (the five showcase games on `ui`, Neon Rally last, 2026-12-07, ADR-0225) done |
| 7 | Scene composition and split screen (`composition`, already Phase 3, no feature page) | Medium–high | M | Multiplayer and network (local) | **Done** (five batches, ADR-0147 to ADR-0153) |
| 8 | Texture atlas (packing at load, sub-rectangles) and Aseprite sheet import | Medium–high on Android | M–L | Images, sprites and animations | **Done** (batches 1 to 4, ADR-0228, ADR-0237, ADR-0241): [`docs/features/texture-atlas.md`](docs/features/texture-atlas.md), 4 batches, decided on 2026-12-07 ([ADR-0228](docs/decisions/0228-texture-atlas-packed-in-the-image-cache-frame-sheets-and-aseprite-import.md)); batch 1 (packing at load in the image cache), batch 2 (frame sheets, [ADR-0237](docs/decisions/0237-texture-atlas-batch-2-frame-sheet-signatures-and-details.md)) and batch 3 (the Aseprite import, [ADR-0241](docs/decisions/0241-texture-atlas-batch-3-aseprite-loader-signatures-and-details.md)) and batch 4 (Grim Hollow packs its images: 9 texture changes instead of 57 in a hunt) done. Was: one texture per image, one draw call per texture change (review finding P5) |
| 9 | Tile maps: several layers, flipped and rotated tiles, animated tiles, slopes (ADR-0034 defers them), LDtk import | Medium–high | M each | Tile maps | **Done** (all 7 batches of the extensions, the last on 2026-12-08): several layers done ([ADR-0182](docs/decisions/0182-several-tile-layers-of-a-tiled-map.md), one tile map per Tiled layer, 2026-12-05); the rest specified and decided on 2026-12-07 ([`docs/features/tile-map-extensions.md`](docs/features/tile-map-extensions.md), 7 batches, [ADR-0229](docs/decisions/0229-tile-map-orientations-animated-tiles-slopes-and-ldtk.md), owner answers to `OQ-226`): eight orientations per cell, an animation per tile in game time, floor slopes from edge heights followed by the standard collision, LDtk levels in `tilemap`; flipped and rotated tiles done (batch 1, [ADR-0231](docs/decisions/0231-tile-map-extensions-batch-1-orientation-signatures-and-details.md), 2026-12-07), animated tiles done (batch 2, [ADR-0236](docs/decisions/0236-tile-map-extensions-batch-2-animated-tile-signatures-clock-and-chunks.md), 2026-12-07), slope tiles and their query done (batch 3, [ADR-0240](docs/decisions/0240-tile-map-extensions-batch-3-slope-value-query-and-tiled-heights.md), 2026-12-07), the collision on slopes done (batch 4, [ADR-0263](docs/decisions/0263-tile-map-extensions-batch-4-collision-on-slopes.md), 2026-12-07), the LDtk tile layers and tilesets done (batch 5, [ADR-0264](docs/decisions/0264-tile-map-extensions-batch-5-ldtk-tile-layers-and-tilesets.md), 2026-12-08), the LDtk entities, their fields and the slopes of LDtk tilesets done (batch 6, [ADR-0267](docs/decisions/0267-tile-map-extensions-batch-6-ldtk-entities-fields-and-slopes.md), 2026-12-08), the showcase done (batch 7, optional, [ADR-0268](docs/decisions/0268-tile-map-extensions-batch-7-showcase-shimmer-hills-and-flips.md), 2026-12-08: Fox Hop's hill of slope tiles, Grim Hollow's animated water). Was: the Tiled loader refused these with a message |
| 10 | Collision: circles, ray casts, swept test for fast objects, solid objects pushing each other, moving platforms | Medium–high | M–L | Objects and behaviors | **Done** for kinematic collision ([`docs/features/collision.md`](docs/features/collision.md), 6 batches, decided on 2026-12-06, all done (circles, rays and sweeps in `physics`; circle objects and the ray cast of objects; swept objects; solid objects and moving platforms; pushable objects; the showcase, 2026-12-07: a moving plank, a lift and a crate in Fox Hop, the swept bolts of Star Moth, the arrows of Grim Hollow cast as rays), [ADR-0210](docs/decisions/0210-kinematic-collision-circles-rays-swept-and-solid-objects.md), `OQ-216`): the line is now kinematic collision, still no mass, rotation, friction, bounce or joints; rigid bodies in an optional module `dynamics` are decided ([`docs/features/rigid-bodies.md`](docs/features/rigid-bodies.md), 6 batches, [ADR-0221](docs/decisions/0221-rigid-body-dynamics-module.md), owner answers to `OQ-222` of 2026-12-07; all 6 batches done: shapes, mass and manifolds in `physics`, ADR-0224; dynamic bodies and the solver, ADR-0227; sleeping, sensors, bullets and contact events, ADR-0233; joints, ADR-0239; the coexistence with kinematic collision, ADR-0257; the toppling stretch of Fox Hop, 2026-12-08, ADR-0266). Was: detection plus tile push-out only |
| 11 | Debug overlay: frame time, draw calls, allocation, collision boxes, a log console | Medium | S–M | Window, display and rendering | **Done** ([`docs/features/debug-overlay.md`](docs/features/debug-overlay.md) batch 1, [ADR-0215](docs/decisions/0215-debug-overlay-module.md), `OQ-219`): the optional module `debug` with `FrameStats`, `LogConsole`, `CollisionBoxes` and `DebugOverlay`, `RenderBackend.getDrawCalls()` counted by `render-awt` and `render-opengl`, the heap and an optional allocation counter; example `DebugOverlayExample`. The overlay in a showcase game stays optional |
| 12 | Audio: stereo pan and positional attenuation, pitch, a low-pass or duck on pause | Medium | S–M | Audio | **Done** ([`docs/features/audio-pan-pitch-and-filters.md`](docs/features/audio-pan-pitch-and-filters.md), [ADR-0213](docs/decisions/0213-audio-pan-pitch-positional-sounds-and-low-pass.md), `OQ-218`): a balance pan and a pitch per voice in the shared mixer, `SoundEmitter` with the listener and a linear range, a one-pole low-pass per mixer group, example `SpatialSoundExample` |
| 13 | Text input (typed characters, IME on Android) | Medium | M | Input | **Done** ([`docs/features/input.md`](docs/features/input.md) batch 10, [ADR-0205](docs/decisions/0205-typed-text-stream.md), `REQ-IN-008`): `TypedText` per step on AWT, GLFW and the Android hardware keyboard, repeats included, example `NameEntryExample`. Not done: the Android on-screen keyboard and the composition of an input method, a text field widget |
| 14 | Gamepad rumble and Android vibration | Medium | S | Input | **Done** ([`docs/features/input.md`](docs/features/input.md) batch 9, [ADR-0202](docs/decisions/0202-gamepad-rumble-and-android-vibration.md), `OQ-214`): `canRumble`, `rumble` and `stopRumble` on `InputDevice`, SDL rumble on the desktop, gamepad vibrators and the phone on Android, rumble in Fox Hop and Star Moth, Fox Hop played with a gamepad |
| 15 | Localization: string tables by language, plural forms | Medium | S | Resources and data files | **Done** ([`docs/features/localization.md`](docs/features/localization.md), [ADR-0200](docs/decisions/0200-localization-string-tables-and-plural-rules.md), `OQ-213`): `StringTable` and CLDR plural rules in `core`, `StringTableLoader` in `resources` |
| 16 | A* with costs and diagonal moves, steering helpers, a state machine for AI and animation | Medium | M | Objects and behaviors | **Done**: [`docs/features/game-ai.md`](docs/features/game-ai.md), 6 batches, decided on 2026-12-07 ([ADR-0230](docs/decisions/0230-game-ai-a-star-steering-and-state-machines.md), `OQ-227`): A* in `pathfinding`, a shared state machine in `core` with animation states in `graphics`, steering with flocking and obstacle avoidance in `traits`, a new area of `engine-features.md`; batch 1 (A*, `GridPathFinder`, ADR-0232), batch 2 (state machine, `StateMachine`, ADR-0235), batch 3 (animation states, `AnimationStates`, ADR-0238), batch 4 (steering, `Steering`, ADR-0255) batch 5 (flocking and obstacle avoidance, `Steering.separate`, `align`, `cohere`, `avoid`, ADR-0262) done on 2026-12-07, and batch 6 (Grim Hollow's monsters and Pearl Puff's jellies on `StateMachine`, the monsters walking by `Steering.arrive` and `separate`, ADR-0265) on 2026-12-08. Was: `pathfinding` had the distance map only (ADR-0141 left the rest to a game need) |
| 17 | Packaging: a game project template (Maven archetype), `jpackage` and Android bundle recipes, releases on Maven Central (ADR-0042) | Medium, high at release | M | Platforms | Not started (2026-12-08): Phase 6, the owner's, creates the first game repository; the template shortens it |
| 18 | ZIP archive provider (`resources-archive`, reserved for the local agents) | Low–medium | S | Resources and data files | **Done** (resources batch 4, 2026-12-06, by a cloud agent at the owner's request, [ADR-0212](docs/decisions/0212-zip-archive-resource-provider.md)): `ArchiveProvider`, example `ArchiveExample` |
| 19 | Lights and normal maps, screen-space effects per layer | Low–medium | L | Window, display and rendering | **Done**: [`docs/features/lights-and-layer-effects.md`](docs/features/lights-and-layer-effects.md), 4 batches, decided on 2026-12-06 ([ADR-0209](docs/decisions/0209-lights-normal-maps-and-effects-after-a-layer.md), `OQ-215`, option A of each point): effects after a layer (batch 1, 2026-12-06), point lights with an ambient color (batch 2, 2026-12-06), normal maps (batch 3, 2026-12-07, [ADR-0223](docs/decisions/0223-normal-maps-batch-3-signatures-light-height-and-backend-details.md)), then the helpers and the lights example (batch 4, 2026-12-07, ADR-0226). After rank 2 (done); the filter chain covered the whole frame only |
| 20 | Frame capture (screenshot) for the game and for tests | Low–medium | S | Window, display and rendering | **Done**: specified in [`docs/features/frame-capture.md`](docs/features/frame-capture.md), 4 batches, decided on 2026-12-06 ([ADR-0199](docs/decisions/0199-frame-capture-and-png-encoder.md), `OQ-212`), all 4 batches done (2026-12-06): `capture(FrameSource, int[])`, parity tests on it, `PngEncoder`, `ScreenshotExample`. The parity test read frames with private helpers |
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
| [#1056](https://github.com/b3dgs/lionengine/pull/1056) | The report and the follow-up page brought up to date with android-frontend batch 6, merged by another session during the review | documentation path | `check-docs.py` |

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

State on 2026-12-08: batches 1 to 8 and 10 done, batch 9 dropped; the device measure of batch 2 is left, with the owner. Batches 11 and 12 were added on 2026-12-08 from the noted findings still open (rows 11 and 12 below) and done the same day. Rows 1 to 10 are the original plan.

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
| 11 | Documentation left by the review (D13, D15, D16, D18 with A4) | `docs/` | Sonnet | `medium` | nothing; the owner's answer on D16 |
| 12 | Malformed-input tests of the decoders' internals (Q12) | `graphics`, `audio-api`, `audio-codec-ogg`, `tilemap`, `render-libretro` tests (one pull request each) | Sonnet (`test-writer`) | `medium` | nothing |

Already in the batch status before the review: android-frontend batch 6 (done meanwhile by another session, ADR-0145), output-filtering batch 4 (the real `HQ2X`, after its license record), resources batch 4 (`resources-archive`, reserved for the local agents); each now lists its files to read.

A Fable row was added to the routing table: the integrated review before a phase and unattended runs over several topics, or an investigation an Opus `xhigh` session could not close. Not for single batches.

### Batch prompts of 2026-12-08

The prompts of the two batches added on 2026-12-08, kept as they were run (both done the same day, in one pull request at the owner's request; the owner answered the D16 point by removing the placeholders). No batch of this review is left: the next batch is chosen from [`docs/features/README.md`](docs/features/README.md).

```text
Model: Sonnet. Effort: medium (documentation only, but each glossary definition is read from its ADR, docs/agent-workflow.md "Cloud model routing").

Implement review-follow-ups batch 11 (documentation left by the review: findings D13, D15, D16, D18 with A4; no requirement) of docs/features/review-follow-ups.md and open a PR against rewrite/v11. Follow the engine-batch skill (.claude/skills/engine-batch/SKILL.md) for everything not stated here.

Depends on: nothing. Not in parallel with batch 12 (both edit the batch-status block of review-follow-ups.md).

Files you may edit (declared set, docs/agent-workflow.md "Running batches in parallel"; sources only):
• docs/glossary.md
• docs/architecture/contracts.md#objects-and-traits-adr-0011-adr-0021-adr-0030-adr-0034
• docs/testing.md#rules, docs/testing.md#measured-budgets
• docs/api-index/070-ecs-and-traits.txt, docs/api-index/120-standard-traits.txt
• docs/api-index.md#removed-or-renamed-apis, docs/game-development-guide.md
• docs/open-questions.md#open-questions
• docs/features/review-follow-ups.md (its State section and batch-status block)
• REVIEW_REPORT.md (the State cells of D13, D15, D16, D18 and A4, and the status update)

Reserved IDs: none.

Files to read (exact; nothing else up front):
• docs/features/review-follow-ups.md: batch 11
• REVIEW_REPORT.md: section 2.2 (D13, D15 to D18) and A4 of section 2.3
• docs/glossary.md; the "Decision" section of each ADR named by batch 11 for a glossary term
• pom.xml: the profiles platform-tests, audio-device-tests, gamepad-device-tests and benchmark
• for D16, only if the owner chooses to fill the table: the public types of the previous engine line on master (git show origin/master:<path>, git ls-tree -r origin/master), never from memory

Context:
• Batches 1 to 10 of the page are done or dropped (2026-12-02 to 2026-12-03); batch 11 was added on 2026-12-08 from the findings the report noted and that were still open on that day.
• The standard systems are the classes JumpSystem (1000), GravitySystem (2000), MovementSystem (3000), CollisionSystem (4000) and LifetimeSystem (5000) of lionengine-traits; Gravity and Lifetime are also trait names, which stay where the trait is meant.
• docs/api-index.md and docs/open-questions.md have generated regions: edit only the declared sections and the api-index sources, then run python3 -I scripts/generate-docs.py.

Points to ask me first, in one round (each with the recommended option first):
• D16: fill "Removed or renamed APIs" of api-index.md from master, one row per concept an agent would reach for, and point item 6 of game-development-guide.md to it (recommended: it is the stated purpose of both placeholders); or remove both placeholders.

Scope:
• D13, D15, D16 (as answered), D18 and the open-questions header, as batch 11 lists them; an editorial fix of VALIDATED documents, no meaning changed, no ACCEPTED ADR body edited.
• New ADR: none.

Tests:
• none (documentation only).

Acceptance (checked before the report):
• No standard system written as `Jump`, `Movement` or `Collision` followed by its slot in the declared files (grep shown in the PR).
• Every term of batch 11 has its glossary row with its ADR, or the PR names the row that already defines it.
• check-docs.py and check-api-index.py print OK; dispatch-check.py --changed on this prompt lists nothing outside the set.

Docs beyond the skill's standard list:
• REVIEW_REPORT.md: the State cells of the findings closed.
```

```text
Model: Sonnet. Effort: medium (tests on existing code, one module per pull request, docs/agent-workflow.md "Cloud model routing"); the test-writer subagent fits each module.

Implement review-follow-ups batch 12 (malformed-input tests of the decoders' internals: finding Q12; the defined errors of existing requirements such as REQ-MAP-004, no new requirement) of docs/features/review-follow-ups.md and open one PR per module against rewrite/v11. Follow the engine-batch skill (.claude/skills/engine-batch/SKILL.md) for everything not stated here.

Depends on: nothing. Not in parallel with batch 11 (both edit the batch-status block of review-follow-ups.md).

Files you may edit (declared set, docs/agent-workflow.md "Running batches in parallel"; sources only):
• lionengine-graphics/src/test/**, lionengine-audio-api/src/test/**, lionengine-audio-codec-ogg/src/test/**
• lionengine-tilemap/src/test/**, lionengine-render-libretro/src/test/**
• docs/features/review-follow-ups.md (its State section and batch-status block)
• REVIEW_REPORT.md (the State cell of Q12 and the status update)

Reserved IDs: none.

Files to read (exact; nothing else up front):
• docs/features/review-follow-ups.md: batch 12
• docs/testing.md: "Rules"
• lionengine-graphics/src/main/java/**/PngChunks.java and PngDecoderTest; lionengine-audio-api/src/main/java/**/WavInput.java and WavDecoderTest
• lionengine-audio-codec-ogg/src/main/java/**/OggPackets.java, OggVorbisDecoderTest and the test helpers OggPages, OggFiles
• lionengine-tilemap/src/main/java/**/TiledLayer.java, TiledMapLoaderTest, TiledLayersTest and the helper TiledJson
• lionengine-render-libretro/src/main/java/**/LibretroPreset.java and LibretroShadersTest

Context:
• The five classes are package-private and tested only through the public entry of their decoder or loader, which rejects many malformed inputs before they reach the class's own checks.
• Each class names its errors in constants or messages (ImageDecodingException, EOFException, AudioDecodingException, DefinitionException with its location, LibretroException with its line).

Points to ask me first, in one round (each with the recommended option first):
• none expected. Stop and report if a malformed input is accepted against what the class's Javadoc says: the fix is a main-code change outside this batch.

Scope:
• One package-private test class per internal type (PngChunksTest, WavInputTest, OggPacketsTest, TiledLayerTest, LibretroPresetTest), one malformed input per check the class makes, asserting the exception type and its message; no main code changed, no public type, no new dependency.
• New ADR: none.

Tests:
• The five classes above; the existing suites pass unchanged.

Acceptance (checked before the report):
• mvn -B -pl lionengine-<module> -am verify passes for each of the five modules; check-sonar.py is clean.
• One case per class shown failing when its check is removed from the main code (stated in each PR, the change reverted).
• api-index.md needs no edit (check-api-index.py prints OK).

Docs beyond the skill's standard list:
• REVIEW_REPORT.md: the State cell of Q12.
```

## 6. Decision packets, open questions and decisions made on the owner's behalf

### Decision packets (GitHub issues, applied with `@claude plan` then `@claude apply`; with the labels `claude-plan` and `claude-apply` since ADR-0270)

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

Items 1 to 4 were confirmed by the owner on 2026-12-08. Items 5 to 14 were checked against the repository the same day, each marked as still in force or settled; the owner has not reviewed them one by one.

1. *Confirmed by the owner on 2026-12-08.* **The build workflow now merges.** `build.yml` has a job with write permission (`merge`, through `merge-agent-pr.yml`), where only the auto-merge workflow had one. The allow-list of authors and branch prefixes is the same as before and is now written in two files. To undo: remove the `merge` job and restore the previous `auto-merge-agent-prs.yml` (one revert of #1046).
2. *Confirmed by the owner on 2026-12-08.* **The Android job installs the modules with `-T 1C -Dcheckstyle.skip=true -Dmaven.javadoc.skip=true`.** The implementation guide forbids skip flags "to make a change pass"; this step only feeds Gradle and the `linux` job of the same run runs checkstyle and the Javadoc on the same commit, so the sentence of the guide that already allowed `-DskipTests` there was extended. If you prefer the plain install, the cost is about 45 seconds per run.
3. *Confirmed by the owner on 2026-12-08.* **`.claude/` and `local-agents/` count as documentation for the CI.** A pull request that edits only those folders is merged after `check-docs.py`, which does not read them: no check at all, as before for nothing in the build read them either, but without the full build as a side effect.
4. *Confirmed by the owner on 2026-12-08.* **Merges are serialized by the merge job only.** The earlier group covered the whole run, with the stated aim that "each check runs on the result of the previous merge". It did not achieve that (a waiting run still checks out the merge commit computed at its push), so nothing was lost; `change-process.md` now says what is and is not caught.
5. *In force on 2026-12-08: section 1 of `AGENTS.md` still reads so.* **`AGENTS.md` asks for less reading**: the state table and one section of `engine-features.md` instead of the whole page, and the files a batch prompt lists. The rules themselves are untouched.
6. *In force on 2026-12-08: `agent-workflow.md` points to the batch status and the git history.* **The hand-off history of `agent-workflow.md` was deleted** (12 KB that repeated the feature pages; the git history keeps it), and the batch status rows were cut down to numbers, dates and ADRs. Check that nothing you relied on lived only there: I verified that each feature page has its "State" section, not every sentence.
7. *In force on 2026-12-08.* **A Fable row in the model routing table**, as you allowed; it recommends Fable for reviews and unattended multi-topic runs only.
8. *In force on 2026-12-08.* **"Objects and behaviors" is now *Available*** in `engine-features.md`, by the page's own rule (every batch merged with its example); the Android measure it still waits for is the owner's run on the reference phone (ADR-0145).
9. *In force on 2026-12-08 (the catalog is now [`docs/architecture/interfaces.md`](docs/architecture/interfaces.md)).* **`interfaces.md` section 3 was completed from the code** (seven module rows, eleven types) and `PacketProtection` marked as planned. `interfaces.md` is a `VALIDATED` catalog: I treated the additions as recording merged, reviewed APIs, not as changing a contract.
10. *Settled: both packets decided and applied (ADR-0152, ADR-0154); packets are GitHub issues started by a label since ADR-0270.* **Two decision packets were filed as GitHub issues** (#1051, #1052), the place the mobile flow of `change-process.md` reads them from, rather than as files.
11. *Settled: the owner validated the page on 2026-12-03 (`VALIDATED`, complete).* **The follow-up page is `PROPOSED`** and its ten batches are listed in the batch status with "none done": remove the row if you do not want proposed work there.
12. *In force on 2026-12-08: documentation-only pull requests are merged after `check-docs.py` alone (item 3).* **Documentation-only pull requests were pushed without `check-sonar.py` and without a Maven build** (nothing they change is compiled or analyzed); the two pull requests with workflow or Java changes ran the full pre-push sequence.
13. *Still the case on 2026-12-08.* **A public constant of an example was left in place**: `PlayersExample.KEYBOARD_INDEX` is unused, but public, so I did not remove it.
14. *Settled: the three fixes were follow-up batches 1 to 3 (the device measure of batch 2 left with the owner); `A4`/`D18` done by batch 11 on 2026-12-08.* **Not done, on purpose**: the per-frame fixes that are more than a few lines (mixer lock, OpenGL buffers, AWT tint) are batches, not night-time edits, because each needs a measure on a device or a threading review; `A4`/`D18` (benchmarks under the device-test profiles) was left alone because `testing.md` documents it for the audio profile.
