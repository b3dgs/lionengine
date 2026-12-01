# Review report: LionEngine v11 (night run of 2026-12-01)

Full review of the branch `rewrite/v11` asked by the owner on 2026-12-01: CI, documentation consistency, architecture and code, gap analysis, process and README. Written by a cloud agent working unattended; every decision it took alone is listed in section 6 so that the owner can check it.

Severity: **High** misleads an implementer, breaks a stated rule or hides a failure; **Medium** costs time or performance, or is a stale status; **Low** is wording or tidiness. State: **Fixed** (pull request named), **Batch** (a batch of [`docs/features/review-follow-ups.md`](docs/features/review-follow-ups.md)), **Decision** (an open question or a decision packet, section 6), **Noted** (no action proposed).

## 1. Summary

The engine is in good shape where it matters most: the module boundaries hold (no frontend type in any shared module, no cycle, the documented graph equal to the real one), the per-frame paths of the loop, the object model, collision, sprites and the network allocate nothing, the decoders check what they read, and every identifier and link of the documentation resolves. The review found no defect that makes a game wrong.

What it found, in order of weight:

- **CI.** Each code pull request was built twice and merges queued behind each other's builds. Fixed: one build, merged by the build itself, about 15 % fewer runner-minutes per pull request and no more queueing or cancelled merges (section 4). The three merge paths were each exercised by a real pull request tonight.
- **Documentation.** The contracts were consistent; the status documents were not: the README, the feature summary, the roadmap and the type catalog described the project of a week ago. Fixed in two pull requests; what needs wording from an ADR is listed for a `docs-checker` task.
- **Performance on Android, unmeasured.** Two real costs on the frame path: trigonometry for every unrotated quad (fixed) and a mixer lock held while decoding (batch 1). Four more need a public method to remove and wait for the device measure of android-frontend batch 6 (`OQ-197`).
- **Tests that can pass without checking.** About 30 platform tests skip when the display is missing, and one window test still reads the screen: batches 5 and 6.
- **Process.** An agent read about 80 KB of instructions and status before a batch, most of it repeated history; it now reads about 43 KB, with checklists and exact file lists (section 6, items 5 and 6, to double-check).
- **Gaps against other 2D engines.** Save data, blend modes and primitives, particles, proportional text, tweens and interface widgets come first (section 2.4); none is in the roadmap yet.

Six pull requests, all merged by the CI; ten follow-up batches proposed; two decision packets and five open questions for the owner (section 6).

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
| C7 | Medium | The benchmark job runs on the pull request and again after the merge (2.4 min each); nothing reads the first one before the merge. ADR-0079 (decision 7) fixes both | Decision (packet P1, [#1051](https://github.com/b3dgs/lionengine/issues/1051)) |
| C8 | Low | A pull request that edits only `.claude/` or `local-agents/` started the full build, Android included | Fixed ([#1046](https://github.com/b3dgs/lionengine/pull/1046)): same rule as `docs/` |
| C9 | Low | A documentation-only pull request that edits `docs/api-index.md` is merged without `check-api-index.py` (it needs compiled classes); the next code pull request then fails | Noted (OQ-196) |
| C10 | Low | The `desktop` jobs (Windows, macOS) are "non-blocking until green" (REQ-SUPPORT-001, ADR-0031) and have been green on the last 25 runs: the owner can now claim both platforms and make the jobs blocking, or keep them as they are | Decision (packet P1, [#1051](https://github.com/b3dgs/lionengine/issues/1051)) |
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
| D14 | Low | `conventions.md` and `vision.md`: "the engine starts no thread by itself", true of the shared modules only | Decision (OQ-199) |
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
| P2 | High | `SoftwareMixer.mix` (`audio-mixer`, the desktop and Android mixer) holds its lock for a whole buffer, stream decoding included; `play`, `stop`, `setGain` and `isPlaying` of the game thread wait on it, against implementation-guide section 7 | Batch 1 |
| P3 | Medium | `GlSprites` and `GlQuads` overwrite one vertex buffer at offset 0 before every draw of a frame (a stall or a copy on tile-based mobile GPUs), with the tint as four floats per vertex; `GlTextures` uploads one pixel per buffer write (to measure on a device) | Batch 2 |
| P4 | Medium | Every getter of `CommandBuffer` checks its entry index: about 22 checked calls per quad in both renderers | Decision (OQ-197: a bulk read path is a public API of `render-api`) |
| P5 | Medium | No texture atlas: each image is its own texture, so sprites of several sheets in one layer cost a draw call per texture change | Decision (gap analysis, rank 8) |
| P6 | Medium | `TileMap.render` adds one command per visible tile per frame (about 8,000 per layer at 1080p with 16-pixel tiles) | Decision (OQ-197: cached chunks need a render command for them) |
| P7 | Medium | A system pays a full liveness check plus an `ArrayList` read per object and per trait (`TraitStorage.get` through `World.checkAlive`); traits are objects, not arrays of fields. Fine at 1,000 objects on the desktop (30 µs per step), unmeasured on a phone | Decision (OQ-197: an iteration API validated once per query; measure first with android-frontend batch 6) |
| P8 | Medium | `AwtFrame` allocates raster children and a `RescaleOp` for tinted entries, against its own Javadoc; `AwtCrt` recomputes row terms per pixel; `AwtCpuChain` copies the frame twice | Batch 3 |
| P9 | Low | `Camera.getViewTransform` and `getViewRectangle` allocate a record per call (documented in `camera.md`; ART has no escape analysis) | Decision (OQ-197) |
| P10 | Low | Every pointer move goes through the inbox ring of 1,024 events: a 1,000 Hz mouse in a slow frame can push out a button event | Batch 4 |
| P11 | Low | `BroadPhase.cell` divides and calls `Math.floor` four times per box; `SpriteSheet.getCellX/Y` divide per tile; the command sort is a merge sort where a counting sort by layer would do | Noted (measure before touching) |
| P12 | Medium | No allocation test covers `CommandBuffer`, `GlSprites.draw`, `AwtFrame.draw`, `Sprite.render`, `BitmapFont.draw`, `TileMap.render`, `SoftwareMixer.mix` or `InputState.advance`, although each claims no allocation | Batches 1, 2, 3 and 9 |
| P13 | Low | To measure: `UdpTransport.poll` (an address object per datagram inside the JDK), `AwtTextures.getImage` (an image Java2D cannot accelerate), `Math.floor` on API 21 | Noted |

#### Architecture, modules and build

| # | Severity | Finding | State |
|---|---|---|---|
| A1 | Medium | `check-modules.py` reads the Maven POMs only: the five Android library modules are outside REQ-CORE-005, and `input-android` tests against the `runtime` test JAR outside its main closure (ADR-0045, rule 4). The script also accepts a shared module depending on a desktop-only one | Batch 7 |
| A2 | Medium | `android-compatibility.md` says shared code avoids `Map.putIfAbsent` and `Math.floorDiv` (API 24), but `tilemap`, `render-opengl` and `graphics` use `putIfAbsent`, `getOrDefault`, `Collection.stream().toList()`, `Math.floorDiv`, `Double.hashCode` and `Integer.toUnsignedString`. They pass on the API 21 emulator through D8 and the desugared library, but none is in the verified list | Batch 8 |
| A3 | Medium | The three platforms repeat the same code: the inbox event class (identical in AWT and Android, one line apart in LWJGL), the worker pool, the pointer conversion, the listener lists (three different techniques), parts of the display state: 500 to 700 lines | Decision (packet P2, [#1052](https://github.com/b3dgs/lionengine/issues/1052)) |
| A4 | Low | The profiles `audio-device-tests` and `gamepad-device-tests` each exclude only the other device tag: both also run the benchmarks without asserting them (documented in `testing.md` for the audio one only), and the two cannot be combined | Noted (D18) |
| A5 | Low | The LWJGL JVM arguments are copied in five POMs and the macOS first-thread profile exists in two of the three modules that open GLFW windows in tests: `-Pplatform-tests` would fail in `examples` on a Mac | Decision (OQ-198, with the macOS questions `OQ-189` and `OQ-190`) |
| A6 | Low | `camera` and `resources` declare a compile dependency on `core` that neither their code nor their tests use; `render-api`, `physics` and `pathfinding` use it in tests only; `test-support` declares `runtime` without using it in main code | Decision (OQ-198: `modules.md` lists these edges) |
| A7 | Low | Closing and listeners follow three styles: `AutoCloseable` or a plain `close()`, `addXxxListener`/`removeXxxListener` or a single `setXxxListener` | Decision (OQ-199: a convention before 11.0.0) |
| A8 | Low | Module names mix three logics (`input-glfw` beside `platform-lwjgl` and `input-sdl`; `render-libretro` among the render backends; `graphics` and `resources` without `-api` while the `-api` modules hold concrete logic) | Decision (OQ-199) |
| A9 | Low | The Android module list is kept by hand in five places; `check-provenance.py` ignores `.vert` and `.frag` shader files (two in `examples`) | Batch 7; shader extensions Fixed ([#1054](https://github.com/b3dgs/lionengine/pull/1054)) |
| A10 | Low | The parent POM is a snapshot (accepted by ADR-0051): the same commit can fail later; its `jdk25` profile would compile the shared modules at Java 25 | Noted |
| A11 | Info | `composition` (11 dependencies) and `resources-archive` hold only a package description; large classes (`Audio` 1,150 lines, `TileMap`, `World`, `NetworkServer`, `Camera` with 39 public methods) are mostly Javadoc and none is a god class | Noted |

#### Code quality and tests

| # | Severity | Finding | State |
|---|---|---|---|
| Q1 | High | `AwtRenderBackendWindowTest` reads its result from the screen with a `Robot`, the failure mode under Xvfb that `DesktopRendererParityTest` documents and left: a likely source of the intermittent CI failures | Batch 6 |
| Q2 | High | About 30 platform tests skip (`assumeTrue`) when the display is missing: under `-Pplatform-tests` a broken Xvfb leaves the `linux` job green | Batch 5 |
| Q3 | Medium | `DesktopRendererParityTest` fails without a message when its capture conditions are never met | Fixed ([#1054](https://github.com/b3dgs/lionengine/pull/1054)) |
| Q4 | Medium | `LibretroText.read` and `GlFilters.read` load a whole file without a size limit, unlike `SheetLoader` and the Tiled loader; no document states the limit | Decision (OQ-200) |
| Q5 | Medium | Helpers copied across modules: five stream-to-bytes readers, the key extension and the cache budget check of the image and sound caches | Decision (OQ-200: `Resources.readBytes(key, limit)` and `ResourceKey.getExtension()` are public API) |
| Q6 | Low | Dead code: `LibretroPreset.getShaderLine` (package-private) and `PlayersExample.KEYBOARD_INDEX` (a public constant of an example) | The first Fixed ([#1054](https://github.com/b3dgs/lionengine/pull/1054)); the second kept, being public |
| Q7 | Low | `AudioDecodingException` declares a `serialVersionUID`, against the rule the five other exceptions follow | Fixed ([#1054](https://github.com/b3dgs/lionengine/pull/1054)) |
| Q8 | Low | Four Javadoc comments announce as "later" something that exists (`World`, `WorldConfig`, `Collidable`, `AudioStreamDecoder`) | Fixed ([#1054](https://github.com/b3dgs/lionengine/pull/1054)) |
| Q9 | Low | Test code repeated inside a module (showcase launch tests, `runtime` scenes, `network` measures) and array growth written eight times in `multiplayer` | Batch 10 |
| Q10 | Low | 40 public fixtures of the test JARs have no `@since` | Decision (OQ-199: does the rule cover test JARs?) |
| Q11 | Low | `GamepadRig.await` measures its timeout with the wall clock | Fixed ([#1054](https://github.com/b3dgs/lionengine/pull/1054)) |
| Q12 | Low | The decoders' internals (`PngChunks`, `WavInput`, `OggPackets`, `TiledLayer`, `LibretroPreset` and others) are tested only through their public entry: direct malformed-input tests would serve the hostile-file goal | Noted |

### 2.4 Gap analysis against a modern 2D engine

Compared with what LibGDX, MonoGame/FNA, Godot (2D), LÖVE and Phaser give a 2D game out of the box. Ranked by value for the first game (Phase 6 of `docs/roadmap.md`) over effort; "Area" is the section of `docs/engine-features.md` the capability would extend. None of these is in the roadmap today unless stated; each one needs an owner decision (a requirement and an ADR) before a batch, so they are proposals, not batches.

| Rank | Missing capability | Value | Effort | Area of `engine-features.md` | Notes |
|---|---|---|---|---|---|
| 1 | Save data: a writable store (settings, save slots, bindings) per platform | High: every released game needs it | S–M | Resources and data files | Resources are read-only today; the showcase games cannot keep their settings. Desktop folder and Android files directory behind one contract |
| 2 | Blend modes (additive, multiply) and drawn primitives (line, rectangle, circle) in the render commands | High: glow, light, particles, debug drawing | M | Window, display and rendering | `CommandBuffer` draws tinted textures only; no blend state in `render-api` |
| 3 | Particles (emitters, pooled, data-driven) | High | M | Images, sprites and animations | Needs rank 2 for additive blending; zero-allocation pool fits the engine rules |
| 4 | Text: proportional bitmap fonts (BMFont/AngelCode), line wrapping, alignment in a box | High | M | Images, sprites and animations | `BitmapFont` is monospaced, one line |
| 5 | Tweens, timers and easing shared by all modules | High | S | Game loop and timing | `ZoomCurve` of `camera` is the only easing; every game rewrites its timers |
| 6 | Interface widgets: focus navigation, buttons, lists, sliders for menus, with gamepad and touch | High | L | Scenes and navigation | The three showcase games each hand-write their menus |
| 7 | Scene composition and split screen (`composition`, already Phase 3, no feature page) | Medium–high | M | Multiplayer and network (local) | Declared module without code; `OQ-191` waits for it too |
| 8 | Texture atlas (packing at load, sub-rectangles) and Aseprite sheet import | Medium–high on Android | M–L | Images, sprites and animations | One texture per image today: one draw call per texture change (review finding P5) |
| 9 | Tile maps: several layers, flipped and rotated tiles, animated tiles, slopes (ADR-0034 defers them), LDtk import | Medium–high | M each | Tile maps | The Tiled loader refuses these with a message today |
| 10 | Collision: circles, ray casts, swept test for fast objects, solid objects pushing each other, moving platforms | Medium–high | M–L | Objects and behaviors | Detection plus tile push-out only (a stated non-goal beyond that: confirm the line) |
| 11 | Debug overlay: frame time, draw calls, allocation, collision boxes, a log console | Medium | S–M | Window, display and rendering | Needs rank 2 for the boxes and rank 4 for text |
| 12 | Audio: stereo pan and positional attenuation, pitch, a low-pass or duck on pause | Medium | S–M | Audio | The software mixer already owns every sample |
| 13 | Text input (typed characters, IME on Android) | Medium | M | Input | Stated as not read yet on both desktop platforms |
| 14 | Gamepad rumble and Android vibration | Medium | S | Input | SDL3 exposes rumble; none in `input-api` |
| 15 | Localization: string tables by language, plural forms | Medium | S | Resources and data files | JSON definition reader already exists |
| 16 | A* with costs and diagonal moves, steering helpers, a state machine for AI and animation | Medium | M | Objects and behaviors | `pathfinding` has the distance map only (ADR-0141 leaves the rest to a game need) |
| 17 | Packaging: a game project template (Maven archetype), `jpackage` and Android bundle recipes, releases on Maven Central (ADR-0042) | Medium, high at release | M | Platforms | Phase 6 creates the first game repository: the template shortens it |
| 18 | ZIP archive provider (`resources-archive`, reserved for the local agents) | Low–medium | S | Resources and data files | Already a batch (resources batch 4) |
| 19 | Lights and normal maps, screen-space effects per layer | Low–medium | L | Window, display and rendering | After rank 2; the filter chain covers the whole frame only |
| 20 | Frame capture (screenshot) for the game and for tests | Low–medium | S | Window, display and rendering | The parity test reads frames with private helpers |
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
| this one | Review report, follow-up batches, five open questions | documentation path | `check-docs.py` |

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

| Order | Batch | Module | Model | Effort | Depends on |
|---|---|---|---|---|---|
| 1 | Audio mixer without a lock held while mixing (P2) | `audio-mixer` | Opus | `xhigh` (threading) | nothing |
| 2 | OpenGL batch path: buffer streaming, packed colors, bulk texture upload (P3) | `render-opengl` | Opus | `high` (measured on a device) | android-frontend batch 6 for the device measure |
| 3 | AWT renderer per-frame costs (P8) | `render-awt` | Sonnet | `medium` | nothing |
| 4 | Pointer moves coalesced (P10) | `input-api` | Sonnet | `medium` | nothing |
| 5 | Platform tests that fail instead of skipping (Q2) | aggregator POM, desktop test fixtures | Sonnet | `medium` | nothing |
| 6 | Window test of `render-awt` read where it is drawn (Q1) | `render-awt` tests | Sonnet | `medium` | nothing |
| 7 | Module check over the Android modules (A1, A9) | `scripts/`, `android/input-android` | Sonnet | `medium` | nothing |
| 8 | Android checklist: what desugaring already carries (A2) | `docs/`, `android/verification` | Sonnet | `medium` | nothing |
| 9 | Allocation tests of the frame path (P12) | `render-api`, `graphics`, `tilemap`, `input-api` (one pull request each) | Sonnet (`test-writer`) | `medium` | nothing |
| 10 | Test helpers shared inside a module (Q9) | `showcase`, `runtime`, `network`, `multiplayer` (one pull request each) | Sonnet (`test-writer`) | `low` | nothing |

Already in the batch status before the review and unchanged: android-frontend batch 6 (next), output-filtering batch 4 (the real `HQ2X`, after its license record), resources batch 4 (`resources-archive`, reserved for the local agents); each now lists its files to read.

A Fable row was added to the routing table: the integrated review before a phase and unattended runs over several topics, or an investigation an Opus `xhigh` session could not close. Not for single batches.

### Next batch prompt

The next batch of the status table is android-frontend batch 6, as before the review:

```text
Model: Opus. Effort: xhigh (a new Android application module, a device benchmark and open points on the touch controls, docs/agent-workflow.md "Cloud model routing").

Implement android-frontend batch 6 (the showcase games on Android and the Android measurements; REQ-PERF-002 and REQ-ECS-009 on Android) of docs/features/android-frontend.md and open a PR against rewrite/v11. Follow the engine-batch skill (.claude/skills/engine-batch/SKILL.md) for everything not stated here.

Depends on: nothing (batches 1 to 5 are merged: ADR-0114, ADR-0116, ADR-0122, ADR-0126, ADR-0144).

Files to read (exact; nothing else up front):
• docs/features/android-frontend.md: "Showcase on Android (batch 6, proposed)", "State", "Tests", "Acceptance criteria"
• docs/decisions/0117-*.md: decision 4 (the Android benchmark device and the instrumentation test); docs/decisions/0138-*.md and 0143-*.md (the showcase launcher, gamepad seats and CRT settings); docs/decisions/0144-*.md (the Android screen modes)
• lionengine-showcase/src/main/java/com/b3dgs/lionengine/showcase/DesktopLauncher.java, AwtDesktop.java, LwjglDesktop.java, and the Game.create of each game (rally, reef, meadow)
• android/examples/build.gradle.kts (the tasks sharedExamples and sharedAssets) and android/examples/src/main/java/com/b3dgs/lionengine/examples/android/DisplayModesAndroid.java
• lionengine-traits/src/test/java/**/StepBenchmarkTest.java and the StepHarness of the ecs test JAR (the benchmark to port)
• docs/testing.md: "Measured budgets" (the Android row); .claude/skills/engine-batch/pitfalls-android.md

Context:
• The three showcase games run on the AWT and LWJGL platforms through DesktopLauncher, with keyboard, mouse and gamepads; their menus assume a keyboard or a mouse.
• AndroidPlatform, AssetProvider, BitmapFactoryDecoder, AndroidInput and AndroidAudioBackend exist; android/examples shares scenes and assets with lionengine-examples through two Gradle tasks.
• The batch is PROPOSED on its page: its content is validated by the answers to the points below.

Points to ask me first, in one round (each with the recommended option first):
• Touch controls of the three games: on-screen buttons drawn by each game (recommended: no engine API, the games bind pointers to their actions) or a shared touch-pad helper in the showcase module.
• The application: one android/showcase application with a game chooser (recommended) or one activity per game.
• Sharing the game code: the showcase module compiled for Android through a shared-sources task like sharedExamples (recommended), or lionengine-showcase made a shared module (it is at Java 25 today).
• The device measure: I run it on my phone and give you the numbers (ADR-0117), or the batch records the emulator numbers as indicative only.

Scope:
• android/showcase with the three games playable by touch and gamepad, audio paused in the background by the game, assets from the application; the step benchmark of REQ-ECS-009 as an instrumentation test in android/verification, outside the CI run.
• Left out: composition, the monitor selection, any change to the games' rules.
• New ADR: the next free number (check it right before writing).

Tests:
• Device tests launching each game and playing a few steps by injected touches; the benchmark test printing its report; DexContent and the API index check --android covering the new module.

Acceptance (checked before the report):
• ./gradlew :showcase:assembleDebug and the device tests pass on the API 21 emulator of the android job.
• docs/testing.md holds the Android row of "Measured budgets" (device numbers, or marked as waiting for the owner's run).
• docs/features/README.md: android-frontend 6 done, the Android track closed.

Docs beyond the skill's standard list:
• docs/android-compatibility.md ("Commands" line and the workflow, for the new module), README.md (playing the games on Android).
```

The first follow-up batch, once the owner validates the page:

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

| Packet | Subject | Recommendation |
|---|---|---|
| P1, [#1051](https://github.com/b3dgs/lionengine/issues/1051) | When the benchmark and the desktop jobs of the CI run (C7, C10) | Benchmark after the merge only (a new ADR superseding decision 7 of ADR-0079); Windows and macOS jobs blocking, both platforms claimed (REQ-SUPPORT-001) |
| P2, [#1052](https://github.com/b3dgs/lionengine/issues/1052) | Shared platform support types in `platform-api` (A3) | One worker pool, one platform event and one listener list in `platform-api`, the pointer conversion in `input-api`, in two batches |

### Open questions added to `docs/open-questions.md`

| ID | Subject | Recommendation in the row |
|---|---|---|
| `OQ-196` | API index check of a documentation-only pull request (C9) | Leave it; the author runs the check |
| `OQ-197` | Read paths of the per-frame loops: command buffer, tile map chunks, trait iteration, camera values (P4, P6, P7, P9) | Measure on the Android device first, then one ADR for the paths over budget |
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
8. **"Objects and behaviors" is now *Available*** in `engine-features.md`, by the page's own rule (every batch merged with its example); the Android measure it still waits for is noted with android-frontend batch 6.
9. **`interfaces.md` section 3 was completed from the code** (seven module rows, eleven types) and `PacketProtection` marked as planned. `interfaces.md` is a `VALIDATED` catalog: I treated the additions as recording merged, reviewed APIs, not as changing a contract.
10. **Two decision packets were filed as GitHub issues** (#1051, #1052), the place the mobile flow of `change-process.md` reads them from, rather than as files.
11. **The follow-up page is `PROPOSED`** and its ten batches are listed in the batch status with "none done": remove the row if you do not want proposed work there.
12. **Documentation-only pull requests were pushed without `check-sonar.py` and without a Maven build** (nothing they change is compiled or analyzed); the two pull requests with workflow or Java changes ran the full pre-push sequence.
13. **A public constant of an example was left in place**: `PlayersExample.KEYBOARD_INDEX` is unused, but public, so I did not remove it.
14. **Not done, on purpose**: the per-frame fixes that are more than a few lines (mixer lock, OpenGL buffers, AWT tint) are batches, not night-time edits, because each needs a measure on a device or a threading review; `A4`/`D18` (benchmarks under the device-test profiles) was left alone because `testing.md` documents it for the audio profile.
