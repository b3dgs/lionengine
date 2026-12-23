# Review report: LionEngine v11 (2026-12-22)

Full review of the branch `main` asked by the owner on 2026-12-22: documentation consistency, API maturity and weaknesses, complexity and readability, expandability of the architecture, and whether each module has a reason to exist, with the refactors that are worth their cost and the two games brought to the result. Written by a cloud session working unattended, which split the reading and the changes between subagents. The review of 2026-12-01 is in [`REVIEW_REPORT.md`](REVIEW_REPORT.md); nothing it closed is repeated here.

Categories: **A** an API weakness, **B** complexity or duplication, **C** a defect, **D** expandability or a module boundary, **E** a document the code contradicts. Severity: **High** a defect, a misleading contract or an API that hurts every game; **Medium** a real cost in use or readability; **Low** polish. State: **Fixed** with its decision record, **Partly fixed** with what is left, **Open question** (a row of [`docs/open-questions.md`](docs/open-questions.md), a decision that is the owner's), **Not done** with the reason, **Noted**.

**State after the follow-up of 2026-12-23.** The owner answered the 43 questions of this report with "Apply all recommended"; section 10 describes what was done the next night. Of the 294 findings, 287 were then fixed, 4 partly fixed, 1 an open question and 2 measured and left as they are; 7 questions were open, 6 of them new. **After the third pull request (2026-12-23)** these seven are closed by ADR-0488 to ADR-0493 and two new ones are open, `OQ-333` and `OQ-334` (end of "Questions open after the follow-up", section 10), which brings the findings to 288 fixed, 4 partly fixed and 2 measured and left (section 4). **Since then** both are closed by [ADR-0494](docs/decisions/0494-three-narrow-cases-of-the-push-out-left-as-they-are.md) and [ADR-0495](docs/decisions/0495-a-save-that-tells-what-the-file-still-needs.md) (the owner's answer of the same day), and no question of the review is open; the batch of `OQ-334` filed a new one, `OQ-335`. It is closed since by [ADR-0496](docs/decisions/0496-a-save-that-tells-what-it-breaks.md) (the owner's answer of the same day). The engine has 50 Maven modules and 6 Android library modules. Sections 1 to 9 are kept as written for the first pull request, but the states of section 4 and the note at the head of section 6.

## 1. Summary

The engine was sound where the first review had looked: the module graph, the frame paths, the decoders. This review looked at what a game writes against the engine and at what a contributor reads, and found the weight there:

- **Defects: 55 of 61 fixed.** Each batch had to write, for a defect of the code, a test that fails without its fix. The ones a player or a server meets: a save whose main copy was unreadable had its only good backup overwritten at the next write; one datagram stopped a network server, and a joined client could disconnect the others; two gamepads on one input state released each other's buttons; a finger tap activated no widget unless the game knew a trick; a missing sound device made the mixing thread spin; an `Error` in a loading worker left the loading screen waiting for ever; the agent server of the editor could write its journal over any file and overwrote a file changed on the disk; the AWT platform started its loop with the size of the creation as the surface size (issue [#1408](https://github.com/b3dgs/lionengine/issues/1408)).
- **The layer between the engine and a game.** The low-level contracts are good and used. What every game rewrote was around them: the display request and the loop configuration by position, a `null` audio backend with its tests, the bindings a player cannot edit or save, the storages and slots of the standard systems passed by hand, the interpolated position, the texture offsets of a packed image, the input of a menu filled by hand. Each now has one call, and the showcase and both games lost the copies.
- **Contracts that said two things.** `Scene.exit()` and `Scene.dispose()`, two "no object" values, a font whose layer was a shared mutable field, loaders of two shapes in one module, listeners named three ways, a tile map handed to the collision by five calls of which the engine's own scene made two.
- **Modules.** Every module has a reason to exist but three: `resources-file`, `resources-memory` and `resources-archive` had no dependency, platform limit or isolation of their own and are merged into `resources` (50 Maven modules become 47). `graphics` holds more than one responsibility; splitting its scenery out is proposed, not done (`OQ-287`). Section 3.
- **Documents.** About 80 statements the repository contradicted, most of them statuses that stopped at an earlier state ("planned", "not written yet", counts of modules and games). The hand-kept list of the public types of each module, which lacked 130 types, is replaced by links to the generated signatures.

Numbers: 14 reviewers, 294 findings; 230 fixed, 26 partly fixed, 36 turned into open questions, 2 not done (section 4). 15 code batches and 15 decision records: [ADR-0457](docs/decisions/0457-provider-modules-merged-into-resources.md) to [ADR-0469](docs/decisions/0469-unsaved-work-protected-in-the-workspace-and-the-agent-server.md), accepted by the owner on 2026-12-22 in the session ("mark all ACCEPTED"), then [ADR-0470](docs/decisions/0470-public-types-of-a-module-read-from-the-generated-signatures.md) and [ADR-0471](docs/decisions/0471-shared-helpers-adopted-and-the-file-header-declared-once.md), written after his answer. The decisions they hold are listed one by one in section 5 so that each can be checked, and the 43 questions left to the owner in section 6.

The engine did not get smaller: its main sources grew by about 7,600 lines, because what the review added for games and for the safety of a server weighs more than the copies it removed (section 7).

## 2. Method and coverage

- **Reading.** Twelve read-only reviewers, one per area, each from the generated public signatures of its modules (`docs/agent-pack/api/`), then the sources, then the callers in the compiled examples: foundation; platform and rendering; graphics and camera; tile maps, levels and path finding; object model and physics; audio; input; network and multiplayer; interface, inventory, composition and debug; the edit modules; the desktop editor; and the engine seen from its users (the examples, the showcase, Lionheart Remake and Swell Window). Two more checked the documents against the POMs, the sources, the scripts and the workflows. Each finding gives its place, its evidence and a proposed change; nothing was run by the reviewers but the reproducers of the network reviewer.
- **Changing.** The findings were grouped by area into batches, each run by a subagent in its own git worktree with its own build, in three waves ordered by dependency, then a last batch that adopted the new shared helpers across the modules. A batch wrote a failing test before each defect fix, ran the whole build before its commit, and edited no document; the decision records and the documents were written by separate batches from the reports. The lead merged the batches one at a time, resolved their conflicts, built and tested the merged branch after each wave, and ran what no batch could: the platform tests under a virtual display and the Android verification build.
- **Not covered.** The native code behind the three emulator codecs and the inside of JOrbis; the mathematics of the rigid-body solver beyond its structure; a real sound device, a physical gamepad, Windows, macOS and an Android device (the CI covers the last three for what it runs); the tutorial website beyond the sentences an API change made false; the CI workflows, reviewed on 2026-12-01.

## 3. Modules

The 50 Maven modules of `origin/main` (`40e6cb0`) and the 5 Android library modules. The reason comes from the review report where one judged the module, else from `docs/architecture/modules.md`.

| Module | Reason to exist (one sentence) | Verdict |
|---|---|---|
| `core` | Common types, logging, random numbers, strict JSON and definition schemas for every other module. | Keep (lead): the base every module depends on, JDK only |
| `runtime` | The game loop, the scenes and the scene flow. | Keep (lead): the loop and the scenes on `core` alone, used by `composition`, `editor` and `test-support` |
| `resources` | Access to files by key, with the providers that need no platform, and the save store. | Keep |
| `resources-file` | Four classes for folders and writable files, with no dependency or platform limit of their own. | Merged into resources (ADR-0457) |
| `resources-archive` | One class that reads ZIP archives, with no dependency or platform limit of its own. | Merged into resources (ADR-0457) |
| `resources-memory` | One class that keeps files in memory, with no dependency or platform limit of its own. | Merged into resources (ADR-0457) |
| `render-api` | The rendering contracts, implemented by the AWT and OpenGL renderers. | Keep (lead): a contract with three implementations (AWT, OpenGL, the recording backend of the tests) |
| `platform-api` | The window, display and lifecycle contracts, implemented by each platform. | Keep (lead): a contract with four implementations (AWT, LWJGL, Android, headless) |
| `audio-api` | The audio contracts and the WAV decoder, on `core` and `resources` only. | Keep |
| `audio-mixer` | The software mixer shared by two backends in two build systems, tested without a device. | Keep |
| `graphics` | Images, sprites, texts and particles, plus the scenery of a level, which makes it more than one responsibility. | Keep; proposal: move the scenery to a module of its own (OQ-287) |
| `physics` | Shapes and stateless collision tests, without any object model. | Keep |
| `pathfinding` | Optional path searches over a grid, without a map or an object model. | Keep (lead): an optional headless leaf on `core`; its two searches were aligned (ADR-0462) |
| `inventory` | Optional inventory model on which nothing in the core depends, generic because its categories and attributes are data. | Keep |
| `inventory-ui` | Optional panels over the inventory model, today a second small interface toolkit. | Keep; proposal: build it on `ui` (OQ-296) |
| `ui` | Optional interface widgets, pages and themes. | Keep: mature behavior, now open to the widgets of a game (ADR-0467) |
| `tilemap` | Maps, tilesets, their loaders and their drawing, useful to a game without the level format. | Keep |
| `camera` | The view on the world: zoom, follow, bounds, shake and projection. | Keep: `Projection` is in the right module and the dependency of `graphics` on it has the right direction |
| `input-api` | The contracts of devices, codes, actions and bindings. | Keep (lead): a contract with four adapters (AWT, GLFW, SDL, Android) |
| `ecs` | The object model: world, traits, storages and systems. | Keep |
| `traits` | The standard traits and the kinematic movers on axis-aligned boxes. | Keep |
| `dynamics` | The rigid-body solver, joined to `traits` by one interface. | Keep |
| `debug` | The overlay and world drawings of development builds, one module being enough. | Keep; proposal: one API shape for the world drawings, in two packages (OQ-302) |
| `composition` | The wiring of a game: loop, views, levels and a ready-made scene. | Keep; proposal: sub-packages for the views and the levels (OQ-300) |
| `network` | Transports, sessions and messages, without objects. | Keep: optional, on `core` alone, polled, no thread |
| `multiplayer` | The replication of a world of objects over `network`. | Keep: optional; its dependency on `dynamics` is now optional (ADR-0466) |
| `render-opengl` | The OpenGL renderer shared by the desktop and Android. | Keep (lead): one renderer for the desktop and Android through the `Gl` seam, no GL library in it |
| `render-libretro` | A strict reader of an outside shader format that most games never load. | Keep |
| `test-support` | The headless platform and recording renderer for the tests of a game. | Keep: the right pieces, now with the assembled kit `HeadlessGame` (ADR-0459) |
| `platform-awt` | The desktop platform with the JDK alone. | Keep (lead): a real platform boundary (`java.desktop`), used without input by the editor |
| `platform-lwjgl` | The desktop platform over GLFW and OpenGL. | Keep (lead): a real platform boundary (LWJGL and its natives) |
| `render-awt` | The renderer without a graphics card, on the desktop. | Keep (lead): the renderer of the AWT platform and of the views of the editor |
| `input-awt` | Keeps `input-api` out of `platform-awt`, which other modules use without input. | Keep |
| `input-sdl` | Desktop gamepads for any desktop platform, with the native SDL library. | Keep |
| `input-glfw` | Keyboard and mouse of the LWJGL platform; the weakest case, kept for the rule of one input adapter per platform. | Keep |
| `audio-javasound` | Isolates the Java Sound API, absent on Android. | Keep |
| `audio-codec-ogg` | Isolates the JOrbis library and its LGPL license. | Keep |
| `audio-codec-sc68` | Wraps one native library, so that a game takes only the licenses and files it needs. | Keep |
| `audio-codec-adplug` | Wraps one native library, so that a game takes only the licenses and files it needs. | Keep |
| `audio-codec-adlmidi` | Wraps one native library, so that a game takes only the licenses and files it needs. | Keep |
| `graphics-imageio` | Keeps the desktop image readers of the JDK out of `graphics`. | Keep |
| `level` | The document model of the engine level format, which a game with Tiled, LDtk or coded maps does not need. | Keep |
| `edit` | The document model of the editors, without interface, level or object model. | Keep; proposal: take in the tools that edit a level document (OQ-304) |
| `edit-live` | The in-game editor of a running game, also shipped to players in a limited profile. | Keep; proposal: give the tools that edit a level document to `edit` (OQ-304) |
| `edit-session` | Keeps the network session of the desktop editor out of release builds. | Keep |
| `editor` | The editor logic, the command line and the agent server, without a window. | Keep; proposal: take in the logic of the level tab (OQ-305) |
| `editor-swing` | Isolates Swing and FlatLaf, the window of the editor. | Keep; proposal: hold components only, in packages by feature (OQ-305, OQ-307) |
| `examples` | One compiled example per capability of the engine. | Keep (lead): the compiled proof of each capability, never depended upon |
| `showcase` | Complete small games that prove the public API. | Keep (lead): complete games on the public API, never depended upon but by their editor launchers |
| `showcase-editor` | The editor launchers of the showcase games, apart because Android leaves `editor` out. | Keep |
| `resources-android` (Android) | The file providers that need the Android SDK. | Keep |
| `platform-android` (Android) | The Android platform and its OpenGL binding. | Keep (lead): a real platform boundary (the Android SDK) |
| `input-android` (Android) | Keeps `input-api` out of `platform-android`. | Keep |
| `audio-android` (Android) | Isolates the Android sound output. | Keep |
| `graphics-android` (Android) | Keeps the Android image reader out of `graphics`. | Keep |

## 4. Findings and their state

One table per area, one row per finding of its reviewer. The evidence and the reasoning of a fixed finding are in the context of the decision record its state names, those of an open one in the row of its question; a remainder with neither is described in section 6. `Fixed (no ADR)` marks a correction of documents or Javadoc that needed no decision. A finding repeated by a row of "The engine seen from its users" is counted in both areas. No finding was found wrong as a whole; where a claim inside a finding did not hold, its batch left it and said why (for example MAP-22, EDITOR-7, USE-25, GFX-8). The documents are counted by group, not by sentence.

A state that says "in the follow-up" or "the third pull request" was brought to the result of section 10 on 2026-12-23; the others are as the first pull request left them.

### Foundation (FOUND)

The definition stack, timing, logging and the loop are sound; the weak points were the `exit`/`dispose` pair of scenes, three provider modules without a real boundary, and helpers written again in many modules.

| # | Cat. | Severity | Finding | State |
|---|---|---|---|---|
| FOUND-1 | C | High | After a save was read from its backup, the next write copied the corrupt file over that only good copy. | **Fixed** (ADR-0457) |
| FOUND-2 | C | High | An `Error` thrown in a loading worker, such as out of memory, left the load pending for ever. | **Fixed** (ADR-0458) |
| FOUND-3 | A/E | High | `Scene.exit()` and `Scene.dispose()` were always called together, and their documentation made scenes leak after a failed `enter()`. | **Fixed** (ADR-0458): `dispose()` removed |
| FOUND-4 | A | Medium | Changing the update rate of `LoopConfig` meant repeating four or five default values by position. | **Fixed** (ADR-0458) |
| FOUND-5 | D | Medium | `resources-memory`, `resources-archive` and `resources-file` had no dependency or platform reason to be separate modules. | **Fixed** (ADR-0457): merged into `resources` |
| FOUND-6 | A/B | Medium | `SceneFlow` was a second scene manager that could not be used with `GameWiring`, and no game used it. | **Fixed** (ADR-0458): a flow drives the manager of the game; `GameWiring.start(Scene)` still needs a first scene |
| FOUND-7 | A/B | Medium | Reading a JSON file by its key was written 28 times, relying on a surprising size rule. | **Fixed** (ADR-0457, ADR-0471): `Resources.readJson` at every call site; `Documents.read` of `edit-live` keeps its own read, because it opens the document from the same bytes |
| FOUND-8 | B | Medium | The header of a definition file was declared in 15 schemas, with two vocabularies of error messages. | **Fixed** (ADR-0471): `Schema.header` and `FormatHeader`, one vocabulary of messages; the exported JSON Schemas did not change |
| FOUND-9 | B | Medium | A parsed JSON value could not be written back, so several modules rebuilt the same recursive writer. | **Fixed** (ADR-0458) |
| FOUND-10 | A | Medium | `test-support` had the pieces of a headless game but no assembled kit, so every game test rebuilt it. | **Fixed** (ADR-0459): `HeadlessGame`; the existing tests were not migrated |
| FOUND-11 | A | Medium | A read-only resource provider had to implement the two methods of the writing half. | **Fixed** (ADR-0457) |
| FOUND-12 | A | Medium | Every game rewrote the check that a translation keeps the placeholders of the reference text. | **Fixed** (ADR-0458): `findProblems` replaces `findMissing` |
| FOUND-13 | B | Medium | `Parameter` and `ParameterBuilder` hold the same 25 fields twice and had two read paths. | **Fixed** (ADR-0458, then ADR-0481 in the follow-up): the primitive reads share the checked path, then one declaration filled by the builder and kept by the parameter |
| FOUND-14 | A | Medium | The `SceneFlow` builder asked for `null` targets, and a misspelled trigger was silently ignored. | **Fixed** (ADR-0458) |
| FOUND-15 | A | Low | `Timer.start(double, boolean)` did not say at the call what its boolean means. | **Fixed** (ADR-0458) |
| FOUND-16 | C | Medium | `Parameter.getChoices()` returned `null` for a nested object, against its contract. | **Fixed** (ADR-0458) |
| FOUND-17 | B | Medium | The rule of a `namespace:name` identifier was implemented six times. | **Fixed** (ADR-0458, ADR-0471): `RegistryIds` of `core`, used by `network`, `multiplayer`, `level`, `render-api` and the file storage |
| FOUND-18 | A | Low | `defaultValue(null)` and `optional()` were two ways to declare the same optional parameter. | **Fixed** (ADR-0458) |
| FOUND-19 | A | Low | Drawing a random number in a range was written by hand in about 35 lines. | **Fixed** (ADR-0458): methods added; no existing expression moved, recorded seeds depend on their bits |
| FOUND-20 | C | Low | Reading a list of objects from a file cost a scan of all earlier ones, quadratic for large levels. | **Fixed** (ADR-0458) |
| FOUND-21 | E | Medium | The architecture pages and some Javadoc of `core` and `runtime` no longer described the modules. | **Fixed** (no ADR): documents by DOCS-1, Javadoc by FOUND-A |
| FOUND-22 | A | Low | Four public members of `SceneManager` and `JsonReader` had no user. | **Fixed** (ADR-0458) |
| FOUND-23 | A | Low | `ResourceKey` had no order, so each provider wrote its own comparator. | **Fixed** (ADR-0457) |
| FOUND-24 | C | Low | Colors in definition files accepted digits that are not ASCII. | **Fixed** (ADR-0458) |
| FOUND-25 | A | Low | `Log` had no text argument, so callers built strings even when the level was disabled. | **Fixed** (ADR-0458) |

### Platform and rendering (PLAT)

The contracts and their shared test suites are sound; the first frames of AWT had a wrong surface size, and the display logic was copied in every platform.

| # | Cat. | Severity | Finding | State |
|---|---|---|---|---|
| PLAT-1 | C | High | The AWT platform started its loop before it knew the size of its window, so a first scene was wrongly refused a larger frame (issue 1408). | **Fixed** (ADR-0459) |
| PLAT-2 | A | High | `DisplayRequest` had only a constructor of five positional values, and four examples lost the window size with it. | **Fixed** (ADR-0459) |
| PLAT-3 | A | Medium | A game was not told that its surface changed size when the effective display result stayed equal. | **Fixed** (ADR-0459) |
| PLAT-4 | B | Medium | The display logic was copied in the AWT, LWJGL, Android and headless platforms. | **Fixed** (ADR-0459) |
| PLAT-5 | A | Medium | `Platform` mixes four concerns, and each implementation wrote its 24 methods. | **Fixed** (ADR-0459): `AbstractPlatform` for platform authors; the split of a `Display` type was not taken |
| PLAT-6 | A | Medium | Two display requests in one frame silently lost the first, and `apply` returned its own argument. | **Fixed** (ADR-0459) |
| PLAT-7 | A | Medium | The README and the first examples show the long manual wiring, although `GameWiring` does the same in few lines. | **Fixed** in the follow-up (ADR-0487, was `OQ-311`); at the review: the README snippet only gained `DisplayRequest.of` |
| PLAT-8 | B | Medium | Twelve renderer classes computed the viewport clip by hand, half of them with an integer overflow. | **Fixed** (ADR-0460) |
| PLAT-9 | B | Medium | The filter registry, the last-lit-layer scan, pixel formulas and GL helpers were duplicated between and inside the renderers. | **Fixed** (ADR-0460) |
| PLAT-10 | A | Medium | `CommandBuffer` has a second, slower read API of 22 getters, used mostly by tests. | **Fixed** in the follow-up (ADR-0485, was `OQ-294`) |
| PLAT-11 | C | Low | An AWT platform that failed while opening left its window visible. | **Fixed** (ADR-0459) |
| PLAT-12 | C | Low | The AWT frame pacing burned a processor core when its thread was interrupted, and the pacing was written twice. | **Fixed** (ADR-0459): an interruption now stops the AWT loop |
| PLAT-13 | C | Low | A resize or foreground event refused by a full inbox was lost, leaving a wrong geometry or a paused loop. | **Fixed** (ADR-0459) |
| PLAT-14 | B | Low | `FrameScaling` and `PresentationGeometry` were the same value twice. | **Fixed** (ADR-0459): `ScalingPolicy` stays in `render-api` |
| PLAT-15 | D/A | Low | A texture too large for the GPU, or a filter the driver refuses, was discovered by the player. | **Fixed** (ADR-0460, then ADR-0479 in the follow-up, was `OQ-317`): `prepare` refuses the texture, and a filter is compiled before its request |
| PLAT-16 | A | Low | `CustomFilter` made each filter write methods that only return `null`, and accepted a filter that implements nothing. | **Fixed** (ADR-0460) |
| PLAT-17 | E | Low | Several Javadoc sentences and documents about platforms contradicted the code. | **Fixed** (no ADR): Javadoc by PLAT-A, documents by DOCS-1 |
| PLAT-18 | A | Low | Input listeners of the LWJGL and Android platforms could be added but not removed. | **Fixed** (ADR-0459) |
| PLAT-19 | D | Low | `ColorCapability` asks a question that no engine backend ever answers with `false`. | **Fixed** in the follow-up (ADR-0479, was `OQ-293`) |

### Graphics and camera (GFX)

The core of `graphics` is coherent, but it carries a second layer, the scenery of a level; the real weakness was drawing without a `Sprite`.

| # | Cat. | Severity | Finding | State |
|---|---|---|---|---|
| GFX-1 | A | High | Drawing an image region or a sheet cell by hand gave a wrong picture once the image was packed in an atlas. | **Fixed** (ADR-0461) |
| GFX-2 | C | Medium | `Theme` leaked its sky texture and images when its background could not be built. | **Fixed** (ADR-0461) |
| GFX-3 | A | High | The layer of a text was a mutable field of the shared font, saved and restored by every drawer. | **Fixed** (ADR-0461) |
| GFX-4 | A | Medium | The camera of a frame is read in three ways, and the one without allocation lacked the screen conversions. | **Fixed** (ADR-0461, then ADR-0484 in the follow-up, was `OQ-288`): conversions added, then one reader sampled once per frame |
| GFX-5 | D | Medium | `graphics` mixes images and sprites with the scenery of a level, which makes every user depend on `camera`. | **Fixed** in the follow-up (ADR-0483, was `OQ-287`) |
| GFX-6 | B | Medium | `FlashCurve` duplicated three curves of `Easing`. | **Fixed** (ADR-0461) |
| GFX-7 | A | Medium | Some loaders of the module were objects and others static methods. | **Fixed** (ADR-0461) |
| GFX-8 | B | Medium | The readers of definition files write the same helpers again: keys beside a file, group defaults, enum names. | **Partly fixed** (ADR-0461, ADR-0471): `ResourceKey.read` replaces three copies; no shared helper for enum names (two modules write them in lower case) nor for the file beside a file |
| GFX-9 | A | Medium | One white pixel had four designs, one of them asking the game for a white image. | **Fixed** (ADR-0461) |
| GFX-10 | B | Medium | The argument checks of the package live in `ImageCache` and are copied in many classes. | **Fixed** in the follow-up (ADR-0482, was `OQ-289`) |
| GFX-11 | B | Low | The trigonometry of the engine was hidden in a particle class and written again elsewhere. | **Fixed** (ADR-0461, ADR-0471): one `Angles` in `core`, whose cosine now has the bits of `StrictMath` it promised |
| GFX-12 | E | Medium | Several Javadoc blocks and architecture rows of graphics and camera said something else than the code. | **Fixed** (no ADR): Javadoc by GFX, documents by DOCS-1 |
| GFX-13 | B | Medium | `SpriteSheet` held two representations behind four constructors. | **Fixed** (ADR-0461) |
| GFX-14 | B | Low | `ImageEntry` had two modes behind seven tests. | **Fixed** (ADR-0461) |
| GFX-15 | B | Low | `DepthLayer` was a store and a renderer in one class. | **Fixed** (ADR-0461) |
| GFX-16 | A | Medium | `Theme` and `ThemeFade` had the same methods but no common type. | **Fixed** (ADR-0461) |
| GFX-17 | A | Low | `Water` had to be closed although it owned nothing. | **Fixed** (ADR-0461): it draws through shapes that its creator owns; `close()` stays |
| GFX-18 | A | Low | The default values of the water file format are those of one showcase game. | **Fixed** in the follow-up (ADR-0483, was `OQ-313`); at the review: the values are decided by ADR-0357 |
| GFX-19 | A | Medium | Names and positional parameters changed meaning inside the package: `alpha`, `advance` or `update`, `perspective` or `plane`. | **Partly fixed** (ADR-0461, ADR-0483): the names are aligned; the parallax and the perspective layers gained their getters in the follow-up; the emitter cannot take the camera reader, `graphics` no longer depends on `camera` |
| GFX-20 | B | Low | `AnimatedSprite` forwarded five members that nobody used. | **Fixed** (ADR-0461) |
| GFX-21 | B | Low | `Camera` is split where a tool counts methods, not where the concepts are. | **Fixed** in the follow-up (ADR-0484, was `OQ-288`) |
| GFX-22 | A | Low | `Projection` could not follow a camera whose frame changes. | **Fixed** in the follow-up (ADR-0481, was `OQ-322`); at the review: `setFrame` added (ADR-0461); the call that takes a `Camera`, which only its tests use, is kept until the owner chooses between an example and its removal |
| GFX-23 | D | Low | A background file could set parallax bands that code could not, and one class had two exclusive modes. | **Fixed** (ADR-0461) |
| GFX-24 | B | Low | Color arithmetic and the text of a color were written several times. | **Fixed** (ADR-0461, then ADR-0483 in the follow-up): the interpolations are kept, they round differently; `Argb` is public and the editor modules use it |
| GFX-25 | D | Low | The theme generator and the frame comparison are tools shipped inside the runtime module. | **Fixed** in the follow-up (ADR-0483, was `OQ-314`, `OQ-287`); at the review: to decide with `OQ-287` |

### Tile maps, levels and path finding (MAP)

The split of `level` and `tilemap` is justified; the wiring of a map to the collision was the weakest part of what a game writes, and the Tiled and LDtk readers trusted the sizes in their files.

| # | Cat. | Severity | Finding | State |
|---|---|---|---|---|
| MAP-1 | A/C | High | A map was given to the collision by up to five calls, and the ready-made scene made only two, so objects fell through slopes. | **Fixed** (ADR-0463): by OBJ-A, `setTiles` |
| MAP-2 | C | High | The preload of the next level read and parsed its tileset files again during a step of the game. | **Fixed** (ADR-0462) |
| MAP-3 | A | Medium | A loaded level has four result types, each with another method missing. | **Fixed** (ADR-0462, then ADR-0475 in the follow-up, was `OQ-290`): the missing methods, then one `MapLayers` for the three formats |
| MAP-4 | C | Medium | Wrong sizes in a Tiled or LDtk file allocated memory before being checked, so a small file could end the game. | **Fixed** (ADR-0462) |
| MAP-5 | B | Medium | Tile properties were modelled four times and the group checks written three times. | **Fixed** (ADR-0462): `Tileset` itself keeps its own arrays |
| MAP-6 | B/D | Medium | The row encoding of the level file was written twice because the blocks file was in the wrong module. | **Fixed** (ADR-0462) |
| MAP-7 | C | Low | The Tiled loader accepted a sheet that is not a grid, then failed with the wrong error. | **Fixed** (ADR-0462) |
| MAP-8 | E | High | The Javadoc of `TileChangedListener` said the opposite of what the map does. | **Fixed** (ADR-0462): the text was wrong, the behavior is kept |
| MAP-9 | A | Medium | `GridPathFinder.find` throws on a blocked goal cell, where `search` answers that there is no path. | **Fixed** in the follow-up (ADR-0475, was `OQ-286`) |
| MAP-10 | A/B | Medium | `GridDistances` did not have the shape of the two other path finders. | **Fixed** (ADR-0462): no common base class |
| MAP-11 | A | Medium | `Level` had no lookup, so each user walked its layers with casts to find an entry or a checkpoint. | **Fixed** (ADR-0462) |
| MAP-12 | A | Medium | The level reader was static, took `null, null` in most calls and differed from the other loaders. | **Fixed** (ADR-0462, then ADR-0475 in the follow-up): `LevelLoader` replaces it, and `LevelWriter` is an object as the two other writers |
| MAP-13 | A | Medium | `LevelMaps.getMarks` returned `null` for a layer whose tiles do have marks. | **Fixed** (ADR-0462) |
| MAP-14 | D | Medium | A map accepted one listener only, so two parties could not observe it. | **Fixed** (ADR-0462) |
| MAP-15 | E | Medium | Some texts said the orientation of a tile never changes its collision, others that it does. | **Fixed** (ADR-0462): the Javadoc |
| MAP-16 | E | Medium | The architecture pages and package texts described an older tile map module. | **Fixed** (no ADR): Javadoc by MAP, documents by DOCS-1 |
| MAP-17 | B/D | Low | `TileMapLoader` was an interface that nothing consumed. | **Fixed** (ADR-0462): removed |
| MAP-18 | A | Medium | The properties of map objects were strings each game parsed, with no place in the error. | **Fixed** (ADR-0462): typed reads |
| MAP-19 | A | Low | `LevelShape` exposed its coordinates as a list of numbers whose position gives the meaning. | **Fixed** (ADR-0462) |
| MAP-20 | B | Low | The code that paints the pixels of map chunks was written twice. | **Fixed** (ADR-0462): oriented bakes measured up to a quarter slower on a busy machine |
| MAP-21 | B | Low | The search of tile marks repeated the row scan of the other tile queries. | **Fixed** (ADR-0462) |
| MAP-22 | A | Low | Sibling classes differed in parameter order, in the answer for an unknown name and in the type of index errors. | **Fixed** (ADR-0462): `TiledObjects.level` kept, needed for a class coupling limit |
| MAP-23 | C | Low | A finished path search kept its map in memory, and closing a map on the wrong thread closed half of it. | **Fixed** (ADR-0462) |
| MAP-24 | C | Low | The preload of a level still fills a whole map in one step of the game. | **Not done** (ADR-0475 in the follow-up): measured, the longest step of a preload needs no cut |

### Object model and physics (OBJ)

`ecs` is sound and the split between `physics`, `traits` and `dynamics` is right; creating the systems was mostly ceremony, and the newer systems did not follow the first ones.

| # | Cat. | Severity | Finding | State |
|---|---|---|---|---|
| OBJ-1 | A | High | Two public constants named `NO_OBJECT` had different values, so a natural comparison was always true. | **Fixed** (ADR-0463) |
| OBJ-2 | C | High | A character could never climb some ledges because of a rounding error. | **Fixed** (ADR-0463) |
| OBJ-3 | C | High | A projectile stopped by a solid object or a rigid body might never end. | **Fixed** (ADR-0463) |
| OBJ-4 | A/E | Medium | The newer systems did not follow the first ones: excluded traits, listener names and rules, checks of values. | **Fixed** (ADR-0463) |
| OBJ-5 | A | High | Creating the standard systems meant passing each storage by position and repeating each class name and slot. | **Fixed** (ADR-0463) |
| OBJ-6 | A | High | An object created from a definition file could not be placed in the same step. | **Fixed** (ADR-0463) |
| OBJ-7 | A/B | High | `CollisionSystem` was two systems behind one type, and its map was wired by five setters. | **Fixed** (ADR-0463): `setTiles`; the marks stay apart |
| OBJ-8 | B | Medium | Growing shape buffers and the bounds of swept areas were copied in nine places. | **Fixed** (ADR-0463, ADR-0471) |
| OBJ-9 | B | Medium | The same sort, listener arrays and angle functions were rewritten in several classes. | **Fixed** (ADR-0463, ADR-0471): `Sorts`, `ListenerArrays` in `core`, dead members removed |
| OBJ-10 | B | Medium | The push-out of the collision had readable rules spread over hidden state and long parameter lists. | **Fixed** (ADR-0463, then ADR-0476 in the follow-up, was `OQ-309`): split by role, then the slopes, the sided cells and the sort of the solids |
| OBJ-11 | A | Medium | `TileSide` and `TileSides` had nearly the same name and opposite meanings. | **Fixed** (ADR-0463): the first is `MoverSide` |
| OBJ-12 | A/D | Medium | The identifiers of the standard traits were assembled only in a desktop module and copied elsewhere. | **Fixed** (ADR-0463) |
| OBJ-13 | A | Medium | Placing an object took two calls, and forgetting the second was invisible in tests. | **Fixed** (ADR-0463) |
| OBJ-14 | B | Medium | Each flock behavior of `Steering` existed twice, the slow form being the first one found. | **Fixed** (ADR-0463) |
| OBJ-15 | D | Medium | Rays never meet rigid bodies, and rigid bodies fall through one-way platform tiles and sided cells. | **Fixed** in the follow-up (ADR-0476, was `OQ-291`) |
| OBJ-16 | A | Medium | Errors named a trait by a number that depends on the registration order. | **Fixed** (ADR-0463) |
| OBJ-17 | C | Low | Rigid bodies give the same result on one machine only, although the engine has portable angle functions. | **Fixed** in the follow-up (ADR-0476, was `OQ-292`); at the review: the small point on `Coupling.isStill` is fixed (ADR-0463) |
| OBJ-18 | E | Medium | Several documents and Javadoc stopped at the first six traits. | **Fixed** (no ADR): Javadoc by OBJ-A, documents by DOCS-1 |
| OBJ-19 | B/E | Medium | The Javadoc of `CollisionSystem` repeated the exact rules of its internal classes in other words. | **Fixed** (ADR-0463) |
| OBJ-20 | A | Low | `traits` and `dynamics` use different words for the same idea: trigger or sensor, swept or bullet. | **Fixed** in the follow-up (ADR-0476, was `OQ-295`) |
| OBJ-21 | A | Low | Two adjacent booleans of `HangKind` did not say which one means move or climb. | **Fixed** (ADR-0463) |
| OBJ-22 | A | Low | Each trait type reserved the same pool size, also for a trait that one object has. | **Fixed** (ADR-0463) |

### Audio (AUDIO)

The contracts are mature and every module is justified; the weaknesses were four failure paths of the sound thread, an API that made each game carry boilerplate, and copied code.

| # | Cat. | Severity | Finding | State |
|---|---|---|---|---|
| AUDIO-1 | C | High | When a sound device disappeared, the mixing thread ran at full speed and used a whole processor core. | **Fixed** (ADR-0464): the loop keeps its pace; the device is not opened again |
| AUDIO-2 | C | High | An `Error` in a decoder made the next stop or close of a sound wait for ever. | **Fixed** (ADR-0464): the `Error` still ends the mixing thread |
| AUDIO-3 | C | Medium | The pool of end events could run out in a rare case and end all sound. | **Fixed** (ADR-0464) |
| AUDIO-4 | A | High | Every game had to test for missing audio, because the engine had no silent backend. | **Fixed** (ADR-0464) |
| AUDIO-5 | A | High | A long sound could not be stopped or paused by itself; the caller kept a second handle. | **Fixed** (ADR-0464) |
| AUDIO-6 | A | High | Fading a music out and then stopping it, a common need, was the hardest thing to write. | **Fixed** (ADR-0464) |
| AUDIO-7 | A/C | High | A streamed music that broke while playing was reported to nobody. | **Fixed** (ADR-0464) |
| AUDIO-8 | A/B | Medium | Decoders were registered twice, in two copies of the same code that failed differently. | **Fixed** (ADR-0464) |
| AUDIO-9 | B/C | Medium | The buffer that should protect the music from slow reads is filled by the thread it protects. | **Fixed** in the follow-up (ADR-0473, was `OQ-282`) |
| AUDIO-10 | B | Medium | The four codec modules copied the same decoding code. | **Fixed** (ADR-0464) |
| AUDIO-11 | A | Medium | One method name of `Audio` returned a voice in some forms and a number of voices in others. | **Fixed** (ADR-0464): the minimum, `playAll`; `VariantSet` is not split |
| AUDIO-12 | B | Medium | `AudioVoices` held twelve parallel arrays, with each loop written twice. | **Fixed** (ADR-0464) |
| AUDIO-13 | B/D | Medium | The two sound backends repeated the same delegations and the same thread life. | **Fixed** (ADR-0464) |
| AUDIO-14 | A | Medium | Preparing a music always blocks the game thread. | **Fixed** in the follow-up (ADR-0473, was `OQ-283`) |
| AUDIO-15 | C | Medium | A crafted Sonic Arranger file could hang the game, and one bad subsong refused all of them. | **Fixed** (ADR-0464) |
| AUDIO-16 | E | Medium | Nine sentences of the audio Javadoc and documents were out of date. | **Fixed** (ADR-0464 for the playlist rule): Javadoc by AUDIO, documents by DOCS-1 and DOCS-2 |
| AUDIO-17 | A | Low | The forms of `LongSoundLoader.stream` were told apart only by the number of integers. | **Fixed** (ADR-0464) |
| AUDIO-18 | A | Low-Medium | Decoder constructors took positional values whose defaults the caller had to repeat, and an extension given twice. | **Fixed** (ADR-0464, then ADR-0473 in the follow-up): a short constructor for Sonic Arranger, then `DecoderSettings` for the three emulated decoders |
| AUDIO-19 | B | Low | `SoftwareMixer` repeated blocks and kept accessors used by tests only. | **Fixed** (ADR-0464): `getStreamFailure` and the four setter blocks stay |
| AUDIO-20 | A/D | Low | The first sound example taught the interface meant for backend authors. | **Fixed** (ADR-0464): the two default `play` methods stay |

### Input (INPUT)

Reading an action from a keyboard and a gamepad is good; the awkward parts were around it: several devices on one state, rebinding, and sticks on digital actions.

| # | Cat. | Severity | Finding | State |
|---|---|---|---|---|
| INPUT-1 | C | High | Two devices attached to one input state overwrote each other's buttons and axes. | **Fixed** (ADR-0465) |
| INPUT-2 | C | High | On Android, moving a stick released a direction pad that sends keys. | **Fixed** (ADR-0465) |
| INPUT-3 | A | High | Key bindings could be read from a file but not edited, written or fully inspected. | **Fixed** (ADR-0465) |
| INPUT-4 | A/D | High | A stick or a trigger cannot drive a digital action such as a jump. | **Fixed** in the follow-up (ADR-0472, was `OQ-280`) |
| INPUT-5 | E | High | Several Javadoc sentences and contracts said the opposite of the code. | **Fixed** (no ADR): Javadoc by INPUT, documents by DOCS-1 |
| INPUT-6 | A/E | High | Key codes name positions on GLFW and layout letters on AWT, while the documents promised positions everywhere. | **Fixed** (ADR-0465, then ADR-0472 in the follow-up, was `OQ-281`): the rule is stated, and a device gives the character printed on a key |
| INPUT-7 | C | Medium | A release or a focus loss dropped by a full queue left an input stuck. | **Fixed** (ADR-0465): on Android a lost disconnection waits for the next event of that slot |
| INPUT-8 | A | Medium | Gamepad slots were numbered from 1 on the desktop and from 0 on Android. | **Fixed** (ADR-0465) |
| INPUT-9 | A | Medium | `PinchGesture` took a type of `java.util.function`, which the engine forbids in its public API. | **Fixed** (ADR-0465) |
| INPUT-10 | A | Medium | The kind of an input code could only be found by testing its name. | **Fixed** (ADR-0465) |
| INPUT-11 | D | Medium | Many ordinary keys, such as the keypad and punctuation, had no code. | **Fixed** (ADR-0465): 41 keys |
| INPUT-12 | B | Medium | Five adapter classes repeated the same six delegations. | **Fixed** (ADR-0465) |
| INPUT-13 | B | Medium | A device without pointer still had to give a pointer conversion. | **Fixed** (ADR-0465) |
| INPUT-14 | A | Medium | `bind(action, int, int)` read as two codes but took a sign. | **Fixed** (ADR-0465) |
| INPUT-15 | A | Medium | Action identifiers are numbered by hand and the list of actions is repeated. | **Fixed** (ADR-0465, then ADR-0472 in the follow-up, was `OQ-321`): two factories, then `ActionSet` numbers and lists the actions |
| INPUT-16 | D | Medium | The on-screen controls of a game could not feed an action. | **Fixed** (ADR-0465): the compiled example is item 7 of the clean-up batch |
| INPUT-17 | C | Low | Android gamepads whose triggers send keys only have no triggers in the engine. | **Fixed** (ADR-0465, then ADR-0472 in the follow-up): the limit is documented, then a gamepad without trigger axes gives its triggers from its keys |
| INPUT-18 | C | Low | Closing the desktop gamepads left a listener on the platform, and some start failures were silent. | **Fixed** (ADR-0465) |
| INPUT-19 | B | Low | `InputState` held five independent subjects in one class. | **Fixed** (ADR-0465) |

### Network and multiplayer (NET)

The model is clear and the wire code careful; the defects were one level up, in what a server does with an address or a rate that a peer controls.

| # | Cat. | Severity | Finding | State |
|---|---|---|---|---|
| NET-1 | C | High | One datagram sent from port 0 stopped the server. | **Fixed** (ADR-0466) |
| NET-2 | C | High | A server sent far more data than it received to a forged address, and forged joins filled its player slots. | **Fixed** (ADR-0466, then ADR-0474 in the follow-up, was `OQ-284`): no amplification, then a join is challenged with a cookie before it holds a slot |
| NET-3 | C | High | A joined player could disconnect every other player with a flood of name or property changes. | **Fixed** (ADR-0466) |
| NET-4 | C | Medium | Kicking a player from the listener of oversized snapshots crashed the server world. | **Fixed** (ADR-0466) |
| NET-5 | B | Medium | About ten loops copied bytes one by one because the bulk methods were not public. | **Fixed** (ADR-0466) |
| NET-6 | A | Medium | One connection callback served four events, with at least one reason always `null`. | **Fixed** (ADR-0466) |
| NET-7 | A | Medium | `Host` asked for a client configuration that had only one legal content. | **Fixed** (ADR-0466) |
| NET-8 | A | Medium | The step rate announced to clients was never compared with the real step. | **Fixed** (ADR-0466, then ADR-0474 in the follow-up, was `OQ-285`): checked on the server, then on the client (`hasStepRateMismatch`) |
| NET-9 | C | Medium | The refusals a server remembers were unbounded and all read at every update. | **Fixed** (ADR-0466) |
| NET-10 | C | Medium | Idle TCP connections held every slot, and some failures were lost or thrown. | **Fixed** (ADR-0466) |
| NET-11 | B | Medium | The server and client sessions duplicated their receive and maintenance logic. | **Fixed** (ADR-0466) |
| NET-12 | B | Low | The session classes kept an unused hook and copied helpers. | **Fixed** (ADR-0466) |
| NET-13 | B | Medium | The snapshot format is parsed by three classes, and complete snapshots are parsed again at every step. | **Not done** (ADR-0474 in the follow-up, was `OQ-318`): the parse was measured and does not show in a client step, the three readers stay |
| NET-14 | A | Medium | A malformed snapshot threw out of the client update, and a client could not leave without closing. | **Fixed** (ADR-0466): bytes that a trait codec refuses still throw |
| NET-15 | A | Medium | `NetworkTime` of `network` and `Clock` of `runtime` are the same interface. | **Fixed** in the follow-up (ADR-0485, was `OQ-319`); at the review: needs `core` and `runtime` |
| NET-16 | D | Medium | `multiplayer` depended on the rigid bodies for one constant. | **Fixed** (ADR-0466): the dependency is optional |
| NET-17 | C | Medium | One update processed incoming packets without a limit. | **Fixed** (ADR-0466) |
| NET-18 | A | Low | `NetworkConditions` took six numbers by position, copied to change one. | **Fixed** (ADR-0466) |
| NET-19 | A | Low | Some public members were used by tests only. | **Fixed** (ADR-0466) |
| NET-20 | A | Low | `ClientWorld` mixes its use with eight diagnostic counters. | **Fixed** in the follow-up (ADR-0474, was `OQ-318`): the eight counters are `ClientWorldStats` |
| NET-21 | B | Low | A listener was added and removed only to test a registration. | **Fixed** (ADR-0466) |
| NET-22 | B | Low | The check of a registry identifier and a hash are written several times. | **Fixed** (ADR-0471, then ADR-0474 in the follow-up): the identifiers, then one public `ContentHash` |
| NET-23 | C | Low | A server name with a broken Unicode character failed at the first request instead of at its setting. | **Fixed** (ADR-0466) |
| NET-24 | E | Low | Several Javadoc blocks and `network.md` no longer matched the code. | **Fixed** (no ADR): Javadoc by NET, documents by DOCS-1 |

### Interface, inventory, composition and debug (KIT)

The widgets behave well and the modules are justified; the weak side was the edge with the game: touch input, a closed set of widgets, and the ready-made scene that no game uses.

| # | Cat. | Severity | Finding | State |
|---|---|---|---|---|
| KIT-1 | C/A | High | A tap on a touch screen activated nothing unless the game knew an undocumented trick. | **Fixed** (ADR-0467) |
| KIT-2 | C | High | The ready-made scene gave the collision only two of the five tile queries, so slopes and sided cells did nothing. | **Fixed** (ADR-0463): by OBJ-A, see MAP-1 |
| KIT-3 | C/A | High | Checkpoints, exits and level markers were wrong for a level placed at an offset. | **Fixed** (ADR-0467) |
| KIT-4 | D | High | A game could not add a widget of its own. | **Fixed** (ADR-0467) |
| KIT-5 | A | Medium | Dialogs, overlays and framed panels needed workarounds. | **Fixed** (ADR-0467) |
| KIT-6 | D/B | Medium | `inventory-ui` is a second small interface toolkit beside `ui`. | **Fixed** in the follow-up (ADR-0477, was `OQ-296`) |
| KIT-7 | D | Medium | The ready-made scene cannot show a level of the engine format that has several tile layers. | **Fixed** in the follow-up (ADR-0481, was `OQ-297`) |
| KIT-8 | A | Medium | Each game rewrote the code that turns input actions into menu input. | **Fixed** (ADR-0467) |
| KIT-9 | A/C | Medium | A press on the label of a slider set it to its minimum. | **Fixed** (ADR-0467) |
| KIT-10 | C | Medium | Exchanging the held item with one of the inventory could lose the held item. | **Fixed** (ADR-0467) |
| KIT-11 | D | Medium | The texts of an item catalog could not be translated without rewriting the describer. | **Fixed** (ADR-0467) |
| KIT-12 | B/A | Medium | The position to draw between two steps was computed by hand in every renderer. | **Fixed** (ADR-0463): by OBJ-A, see USE-3 for the remaining sites |
| KIT-13 | A | Medium | The four world drawings of `debug` have four different API shapes. | **Fixed** in the follow-up (ADR-0477, was `OQ-302`) |
| KIT-14 | C | Medium | More than four shortcut keys pressed in one step crashed the game. | **Fixed** (ADR-0467): up to 8, the others are ignored |
| KIT-15 | D | Medium | Lists ignored the mouse wheel and gave no sign that they scroll. | **Fixed** (ADR-0467): the scroll bar is off by default |
| KIT-16 | A | Medium | A `Choice` widget could not hold an option whose values change while the game runs. | **Fixed** (ADR-0467) |
| KIT-17 | A | Medium | Pages could not lose widgets, and buttons are matched by a text identifier. | **Fixed** (ADR-0467, then ADR-0477 in the follow-up, was `OQ-301`): `Page.clear()`, then a button takes its action |
| KIT-18 | D | Low | Nothing saves or restores an inventory, and the recorded reason no longer holds. | **Fixed** in the follow-up (ADR-0477, was `OQ-298`) |
| KIT-19 | D | Low | The debug overlay could not show a line of the game. | **Fixed** (ADR-0467) |
| KIT-20 | C | Low | The log console kept its lock while another sink wrote, which could block the game. | **Fixed** (ADR-0467) |
| KIT-21 | A | Low | Resource keys are plain strings in the inventory modules, so a wrong key is found late. | **Fixed** in the follow-up (ADR-0477, was `OQ-299`) |
| KIT-22 | C | Low | The icons of a page were read and decoded during the drawing of a frame. | **Fixed** (ADR-0467): when the page opens; an icon set later still loads at its first drawing |
| KIT-23 | D | Low | `composition` mixes five independent groups of classes in one package. | **Fixed** in the follow-up and the third pull request (ADR-0485, was `OQ-300`; ADR-0492, was `OQ-332`): the levels have their package, then the views with `WorldScene` have theirs |
| KIT-24 | E | Low | Several sentences about these modules contradicted the code, one of them because the code was wrong. | **Fixed** (ADR-0467): code and Javadoc by KIT, documents by DOCS-1 |
| KIT-25 | A | Low | Some public members had no use, and `GameWiring` had no `stop`. | **Fixed** (ADR-0467): the harmless getters stay, as the review advised |

### Edit modules (EDIT)

The document model, the in-game editor and the session are real layers and the session is sound against hostile messages; what a game built after an edit still used the old file, and helpers missing from `core` were copied.

| # | Cat. | Severity | Finding | State |
|---|---|---|---|---|
| EDIT-1 | B | Medium | `core` could not write a parsed JSON value, so five copies of the same recursive writer existed. | **Fixed** (ADR-0458, ADR-0468, ADR-0471): `JsonValue.of` in `core`, one writer |
| EDIT-2 | A/B | Medium | `JsonPointer` could not build or follow a path, so each user did it by hand. | **Fixed** (ADR-0468) |
| EDIT-3 | D | High | A game's own reloader could not read the edited file with its loader. | **Fixed** (ADR-0468) |
| EDIT-4 | C/A | High | What a game built after an edit still used the file as shipped. | **Fixed** (ADR-0468) |
| EDIT-5 | A/C | Medium | `FieldPath.write` accepted any object and failed with a cast error against its own Javadoc. | **Fixed** (ADR-0468) |
| EDIT-6 | A | Medium | The constructors of `LiveEditor` took arguments that they never used or that had one legal value. | **Fixed** (ADR-0468) |
| EDIT-7 | A/E | Medium | The rule that replays a journal could not be applied to one group, so it was rewritten three times. | **Fixed** (ADR-0468, ADR-0471): `Workspace.replay` is the one replay rule |
| EDIT-8 | D | Medium | The bar and the pages of the in-game editor assume a frame of 640 by 360. | **Fixed** in the follow-up (ADR-0478, was `OQ-303`) |
| EDIT-9 | D | Medium | The tools that edit a level document are in the in-game editor module, so the desktop editor depends on it. | **Fixed** in the follow-up (ADR-0478, was `OQ-304`) |
| EDIT-10 | B | Medium | The list of objects kept by a reloader was written four times. | **Fixed** (ADR-0468) |
| EDIT-11 | C | Medium | The link of the desktop editor leaked a socket on a refused connection or an invalid argument. | **Fixed** (ADR-0468) |
| EDIT-12 | C/E | Low | The answers of the game may arrive before groups that it sent earlier. | **Fixed** (ADR-0468): documented, the protocol order is unchanged |
| EDIT-13 | A | Medium | The listeners of these modules did not follow the naming rule. | **Fixed** (ADR-0468, ADR-0471): the three listeners are named `onYyy` |
| EDIT-14 | A | Medium | `stepsWorld()` read like a question but changed the simulation, and the slowdown was checked in three places. | **Fixed** (ADR-0468): `beginStep()`; the slowdown stays a number, checked in one place |
| EDIT-15 | C | Medium | A listener that failed turned an applied change into a refusal. | **Fixed** (ADR-0468) |
| EDIT-16 | C | Medium | Sending the version of the project failed on a file that the game had refused or not opened. | **Fixed** (ADR-0469): by EDITOR |
| EDIT-17 | C | Low | `copy` operations could grow a document without limit before any check. | **Fixed** (ADR-0468) |
| EDIT-18 | A | Low | `GameSession` accepted an editor or a name that it could not serve. | **Fixed** (ADR-0468) |
| EDIT-19 | B | Low | `SessionHello` read its JSON by hand. | **Fixed** (ADR-0468) |
| EDIT-20 | B | Low | `MemberPath` wrapped `FieldPath` and added nothing. | **Fixed** (ADR-0468) |
| EDIT-21 | B | Low | `LevelEdits` repeats the same code and publishes labels that nobody reads. | **Fixed** (ADR-0468, then ADR-0478 in the follow-up): one repetition gone, then the edit of a mark compares its elements and the labels are package-private |
| EDIT-22 | B | Low | A long drag kept every intermediate change in one undo step. | **Fixed** (ADR-0468) |
| EDIT-23 | A | Low | Some public members had no caller. | **Fixed** (ADR-0468): two kept on purpose for games |
| EDIT-24 | E | Medium | The architecture rows and Javadoc of the edit modules were behind the code. | **Partly fixed** (no ADR): texts corrected; the unchecked acceptance boxes of the feature pages are left (section 6) |
| EDIT-25 | B/E | Low | The class Javadoc of `LiveEditor` is a long specification that repeats other classes. | **Fixed** in the follow-up (ADR-0478): the class Javadoc of `LiveEditor` is 48 lines, its rules are on the feature pages |

### Desktop editor (EDITOR)

The registry, the workspace and the agent server rest on one sound path of changes; four High defects could lose unsaved work, and the logic of the level tab is in the Swing module.

| # | Cat. | Severity | Finding | State |
|---|---|---|---|---|
| EDITOR-1 | C | High | Closing a level tab threw an exception. | **Fixed** (ADR-0469) |
| EDITOR-2 | C | High | The agent server overwrote a file changed on the disk without telling the agent. | **Fixed** (ADR-0469) |
| EDITOR-3 | C | High | An unexpected exception ended the agent server and lost the unsaved edits. | **Fixed** (ADR-0469) |
| EDITOR-4 | C | High | The `save` tool of the agent server could write its journal to any path, over any file. | **Fixed** (ADR-0469) |
| EDITOR-5 | C | Medium | The command `apply` could not replay the changes of an auto-tiling rules file. | **Fixed** (ADR-0469) |
| EDITOR-6 | C | Low | The tool `render` ignored a width given alone and had no limit of steps. | **Fixed** (ADR-0469) |
| EDITOR-7 | A | High | Each game launcher repeated tile counts that its data files already give. | **Fixed** (ADR-0469): Bog and Bone keeps its count, no tileset file names its rules |
| EDITOR-8 | A | Medium | Each game launcher repeated the same five calls. | **Fixed** (ADR-0469) |
| EDITOR-9 | B/D | High | The logic of the level tab is in the Swing module, where no other tool can use it. | **Fixed** in the follow-up (ADR-0480, was `OQ-305`) |
| EDITOR-10 | B/D | High | The tools of the level tab had no common type, so a new tool touched seven classes. | **Fixed** (ADR-0469) |
| EDITOR-11 | D | Medium | The formats with a view were listed in four places, and a game cannot add one. | **Fixed** (ADR-0469, then ADR-0480 in the follow-up, was `OQ-308`): one table, then `EditorRegistry.addPreview` for the view of a game |
| EDITOR-12 | A/B | Medium | The launcher without a window listed the command `render` but always refused it. | **Fixed** (ADR-0469): the small change, a launcher gives `new ViewPictures()` |
| EDITOR-13 | A | Medium | A value measured by a playtest was declared in one place and read by its name in another. | **Fixed** (ADR-0469) |
| EDITOR-14 | D | Medium | A project could not take a new file without being opened again. | **Fixed** (ADR-0469) |
| EDITOR-15 | B | Medium | The code that writes a JSON tree existed four times. | **Fixed** (ADR-0458, ADR-0469, then ADR-0480 in the follow-up): the copies are gone, then `JsonWriter.compact()` writes the agent messages |
| EDITOR-16 | B | Medium | The option parser of the commands was written four times. | **Fixed** (ADR-0469): copies of one small helper stay in three packages |
| EDITOR-17 | B | Medium | Each preview tab repeated the same parts and borrowed constants of its neighbours. | **Fixed** (ADR-0469, then ADR-0480 in the follow-up): the refusal line and the shortcut key are shared, then `PreviewPane` is the content of every tab with a preview |
| EDITOR-18 | B | Medium | The window is one flat package of more than 100 classes, where a contributor cannot find a tab. | **Partly fixed** (ADR-0480, then ADR-0493 in the third pull request, was `OQ-307`): the gestures of the level tab left the module and `package-info.java` maps its classes by feature; the owner chose to keep one package |
| EDITOR-19 | B/A | Medium | Two inspectors with different abilities exist for the same schemas. | **Fixed** in the follow-up (ADR-0480, was `OQ-306`) |
| EDITOR-20 | A | Medium | `EditorRegistry` mixed three styles for the level data of a game. | **Fixed** (ADR-0469): `addObjectSprite` keeps its three arguments |
| EDITOR-21 | A | Low | A registry could not tell whether an identifier is registered, so callers scanned its list. | **Fixed** (ADR-0469, ADR-0471): `Registry.has` |
| EDITOR-22 | B | Low | The image decoders of the editor were registered in three places. | **Fixed** (ADR-0469) |
| EDITOR-23 | C | Low | A playtest sees the unsaved edits of the other files, but a picture or a view does not. | **Fixed** in the follow-up (ADR-0480, was `OQ-315`) |
| EDITOR-24 | E | Medium | The documents and Javadoc of the editor were behind the code. | **Fixed** (no ADR): Javadoc by EDITOR, documents by DOCS-1 |
| EDITOR-25 | D | Low | `editor` depends on `composition` and `edit-live` for a few classes only. | **Fixed** in the follow-up (ADR-0478, was `OQ-304`) |
| EDITOR-26 | B | Low | `RowBuilder` was both a builder and the library of schema questions. | **Fixed** (ADR-0469) |

### The engine seen from its users (USE)

The low-level pieces are good and used; what is missing is the layer between them and a game: launch, settings, option menu and interpolated position, which each game rebuilt.

| # | Cat. | Severity | Finding | State |
|---|---|---|---|---|
| USE-1 | A | High | Every game repeated a display request of five values, two of them `null`. | **Fixed** (ADR-0459), see PLAT-2 |
| USE-2 | A | High | `LoopConfig` could change its frame cap but not its update rate. | **Fixed** (ADR-0458), see FOUND-4 |
| USE-3 | A | High | The engine gave no position between two steps, so every game computed it by hand. | **Fixed** (ADR-0463): `getX(alpha)` and `getY(alpha)`; no site interpolates an object by hand any more |
| USE-4 | A | Medium | The screen conversions that allocate nothing existed only as formulas in a Javadoc. | **Fixed** (ADR-0461), see GFX-4 |
| USE-5 | A/B | High | A missing sound card, gamepad library or save folder was an exception, then a `null` in the whole game. | **Fixed** (ADR-0464, then ADR-0472 and ADR-0481 in the follow-up), see AUDIO-4: `SdlGamepads.openOrNone` and `SaveStore.openOrOff` for the gamepads and the save folder |
| USE-6 | A/D | High | Every game rewrites the launch, because `GameWiring` stops short and is hard to find. | **Fixed** (ADR-0467, then ADR-0487 in the follow-up, was `OQ-311`): `afterStep()`, then a launcher per front-end with the guide and the examples |
| USE-7 | A | High | Every game filled the input of the menus by hand, with two hidden rules. | **Fixed** (ADR-0467), see KIT-8 |
| USE-8 | A | High | The shared option menu of the showcase needed three workarounds against the `ui` module. | **Fixed** (ADR-0467), see KIT-16: the menu keeps its map from widget to option |
| USE-9 | A/D | High | Two games wrote the same 200 lines around the save store for their settings. | **Fixed** in the follow-up (ADR-0481, was `OQ-310`) |
| USE-10 | A | High | The key bindings of a player could not be edited, saved or completed. | **Fixed** (ADR-0465), see INPUT-3 |
| USE-11 | A | Medium | Drawing an image or a cell took five arguments that the image already knows. | **Fixed** (ADR-0461), see GFX-1 |
| USE-12 | A | Medium | Six games ship a white image, and one engine type even asked for it. | **Fixed** (ADR-0461, then ADR-0483 in the follow-up), see GFX-9: the engine asks for none, and `Shapes.fillRectangle` returns the buffer |
| USE-13 | A | Medium | Gamepad slots counted from 1 on the desktop and from 0 on Android. | **Fixed** (ADR-0465), see INPUT-8 |
| USE-14 | A | Medium | Each game wires the rumble and the gamepad of a player, although `Player` holds the devices. | **Fixed** in the follow-up (ADR-0472, was `OQ-312`) |
| USE-15 | C | Medium | The first scene could not grow the logical size of the frame (issue 1408). | **Fixed** (ADR-0459), see PLAT-1 |
| USE-16 | A | Medium | Time lost in a long load was caught up, and the only remedy was a pause and a resume. | **Fixed** (ADR-0458) |
| USE-17 | D | Medium | Reading the animations of a sprite sheet for rules needed textures. | **Fixed** (ADR-0461) |
| USE-18 | A | Low/Medium | The flash had its own curves and five arguments for one usual call. | **Fixed** (ADR-0461), see GFX-6 |
| USE-19 | A | Medium | Each game copied the choice of a language and the loading of its texts. | **Fixed** (ADR-0457): no list of the languages, packaged files cannot be listed |
| USE-20 | A | Low/Medium | The engine could not give the frame of an animation at a given time. | **Fixed** (ADR-0461) |
| USE-21 | A | Low/Medium | Following a point with the camera needed a lookup, an array and an invented key. | **Fixed** (ADR-0461) |
| USE-22 | A | Low | Each system was added to the world with its own slot constant. | **Fixed** (ADR-0463), see OBJ-5 |
| USE-23 | A | Low/Medium | Objects created in a step could not be read in that step. | **Fixed** (ADR-0463), see OBJ-6 |
| USE-24 | A | Low | The OpenGL renderer asked for resources even without shader files. | **Fixed** (ADR-0460) |
| USE-25 | A | Low | Every desktop game needs the same small converters: icon, allocation counter, class path root, title. | **Fixed** (ADR-0457, then ADR-0487 in the follow-up, was `OQ-311`): the root beside a class, then the title and the icon in `LaunchOptions` |
| USE-26 | D | Low/Medium | Three implementations of on-screen buttons exist in the games. | **Fixed** in the follow-up (ADR-0472, was `OQ-312`); at the review: actions accept such controls since INPUT-16 |
| USE-27 | A | Low | The values of a playtest were declared, named and switched three times. | **Fixed** (ADR-0469), see EDITOR-13 |
| USE-28 | A | Low | `Scene.dispose()` was a duty that almost no scene used. | **Fixed** (ADR-0458), see FOUND-3 |

### Documents (DOCS-ARCH and DOCS-GUIDE)

The links, names of types and commands hold, but counts, plans marked "later" and lists kept by hand had fallen behind the code. The report on the architecture gives no severity; for the guides, the highest severity of the group is given.

| # | Cat. | Severity | Finding | State |
|---|---|---|---|---|
| ARCH A1-A9 | E | Not given | Counts of modules and showcase games were wrong in the README and four documents. | **Fixed** (no ADR): A1 by DOCS-2, the others by DOCS-1 |
| ARCH B1-B8 | E | Not given | The module table and diagram claimed dependencies that do not exist or forgot dependents. | **Fixed** (no ADR): by DOCS-1, with a defect of the agent pack generator |
| ARCH C1-C20 | E | Not given | Finished work was still described as planned, later or in progress. | **Fixed** (no ADR): C18, the README sentence on the status of the decision records, was corrected by the lead |
| ARCH D1-D2 | E | Not given | The hand-written list of public types lacked about 130 types. | **Fixed** (no ADR yet): the table links the generated signatures |
| ARCH E1-E9 | E | Not given | The roadmap showed finished batches as open. | **Fixed** (no ADR): by DOCS-1 |
| GUIDE 1 | E | High | The lists of checks to run before a push missed one script, and one command gave a wrong result for moved files. | **Fixed** (no ADR): by DOCS-1 |
| GUIDE 2 | E | High | The guides described an older set of CI jobs and merge conditions. | **Fixed** (no ADR): by DOCS-1 |
| GUIDE 3 | E | High | Some numbers had drifted: desktop modules, header lines, showcase files, build times. | **Fixed** (no ADR): the count of files of `AGENTS.md` and the build times of the skill `engine-batch` were measured again |
| GUIDE 4 | E | Low | One reference named a heading of the README that does not exist. | **Fixed** (no ADR): by DOCS-1 |
| GUIDE 5 | E | High | The template of a game repository described Tiled maps and a Maven version instead of the present practice. | **Fixed** (no ADR): by DOCS-1 |
| GUIDE 6 | E | Low | Six sentences still announced things that exist. | **Fixed** (no ADR): by DOCS-1 |
| GUIDE 7 | E | High | Two documents ask for a reviewer of every pull request, but the automatic merge has no review step. | **Fixed** in the follow-up (ADR-0486, was `OQ-316`); at the review: the second row of the section, on the proxy port, is corrected |

### Count by state

| Area | Fixed | Partly fixed | Open question | Not done | Total |
|---|---:|---:|---:|---:|---:|
| Foundation | 25 | 0 | 0 | 0 | 25 |
| Platform and rendering | 19 | 0 | 0 | 0 | 19 |
| Graphics and camera | 23 | 2 | 0 | 0 | 25 |
| Tile maps, levels and path finding | 23 | 0 | 0 | 1 | 24 |
| Object model and physics | 22 | 0 | 0 | 0 | 22 |
| Audio | 20 | 0 | 0 | 0 | 20 |
| Input | 19 | 0 | 0 | 0 | 19 |
| Network and multiplayer | 23 | 0 | 0 | 1 | 24 |
| Interface, inventory, composition and debug | 25 | 0 | 0 | 0 | 25 |
| Edit modules | 24 | 1 | 0 | 0 | 25 |
| Desktop editor | 25 | 1 | 0 | 0 | 26 |
| The engine seen from its users | 28 | 0 | 0 | 0 | 28 |
| Documents | 12 | 0 | 0 | 0 | 12 |
| **Total** | **288** | **4** | **0** | **2** | **294** |

## 5. Decisions to check

The owner asked for the review and allowed breaking changes; each decision below was taken by the lead or a batch. The owner accepted the thirteen decision records that hold them, ADR-0457 to ADR-0469, on 2026-12-22 in the session ("mark all ACCEPTED") from their list, not from a reading of each decision: this section is that reading, one line per decision, so that any of them can still be undone. One was confirmed by him one by one in the session: number 81, `TileMap.MAX_CELLS`. Two records were written after his answer and are not covered by it: ADR-0470 (the public types of a module are read from the generated signatures; a count the repository can give is not repeated in prose) and ADR-0471 (the shared helpers adopted by the last batch, section 4, and two fixes of the lead).

To undo a decision, revert the commit whose title is given and write a new decision record in place of the one named. The commits build on each other: a revert was not tried, one of an early commit will conflict with the later ones, and each commit holds the other decisions of its record too. The records, requirements and documents are in other commits: `docs: record the decisions of the review refactors of wave 1`, `... of wave 2`, `... of wave 3` and `docs: record the decisions of the clean-up batch of the review`.

### Decisions that supersede part of an earlier accepted ADR

1. Folder, archive and memory files are read by `resources`; the three separate modules are gone (ADR-0037 section 1, ADR-0189 decision 1, ADR-0192 decision 2, ADR-0212 for its module). ADR-0457; undo: `refactor(resources)!: merge the provider modules into resources`.
2. A write after a read that refused the save no longer touches the backup (ADR-0191 decision 4). ADR-0457; undo: `refactor(resources)!: merge the provider modules into resources`.
3. A scene has one end, `exit()`, called once for each `enter()`, even a failed one; `dispose()` is gone (ADR-0021 decision 1, ADR-0052 decision 2, ADR-0059 decisions 2, 4, 6 and 7). ADR-0458; undo: `refactor(core)!: simplify the scene, loop, schema and text contracts`.
4. A scene flow drives the scene manager of the game, has one method per kind of change and refuses an unknown trigger (ADR-0036 decisions 2, 5, 6, 8 and 9; ADR-0037 section 4 for `TransitionKind`). ADR-0458; undo: `refactor(core)!: simplify the scene, loop, schema and text contracts`.
5. The check of a translation also compares the placeholders: `findProblems` replaces `findMissing` (ADR-0200 decision 5). ADR-0458; undo: `refactor(core)!: simplify the scene, loop, schema and text contracts`.
6. `Platform.apply` returns nothing; the last request is read with `getDisplayRequest()` (ADR-0006 decision 4). ADR-0459; undo: `refactor(platform)!: resolve the display in one shared state`.
7. The scaling of the frame is computed in `platform-api`, not in `render-api` (ADR-0046 decision 4). ADR-0459; undo: `refactor(platform)!: resolve the display in one shared state`.
8. The display state holds the request and resolves by itself, for every platform (ADR-0060 decision 2, ADR-0061 decision 2, ADR-0102 decision 5, ADR-0451 decision 8). ADR-0459; undo: `refactor(platform)!: resolve the display in one shared state`.
9. Display listeners are also called when only the size of the surface or the geometry changes (ADR-0060 decision 3). ADR-0459; undo: `refactor(platform)!: resolve the display in one shared state`.
10. The headless platform handles its events as the real ones do (ADR-0154 decision 2). ADR-0459; undo: `refactor(platform)!: resolve the display in one shared state`.
11. A custom filter with no implementation is refused when it is registered (ADR-0064 decisions 1 and 2). ADR-0460; undo: `refactor(render)!: compute the viewport clip once for the renderers`.
12. Preparing a texture too large for the graphics card is an error, not a silent empty drawing (ADR-0047 decision 1). ADR-0460; undo: `refactor(render)!: compute the viewport clip once for the renderers`.
13. A font never changes; the layer, alignment, scale and tint of a text are a `TextStyle` (ADR-0111 decision 1, ADR-0195 decision 5). ADR-0461; undo: `refactor(graphics)!: draw images, texts and scenery through one shape`.
14. A flash takes a curve of `Easing` (ADR-0142 decisions 2 and 4). ADR-0461; undo: `refactor(graphics)!: draw images, texts and scenery through one shape`.
15. Every loader of `graphics` is an object, no longer a static method (ADR-0214 decision 2, ADR-0246 decision 4, ADR-0355, ADR-0357, ADR-0439). ADR-0461; undo: `refactor(graphics)!: draw images, texts and scenery through one shape`.
16. `update(seconds)` is the one verb of time of the scenery, in place of `advance` (ADR-0258 decision 9, ADR-0355, ADR-0439). ADR-0461; undo: `refactor(graphics)!: draw images, texts and scenery through one shape`.
17. A water draws without a white image of the game, and code can set the bands of a parallax layer (ADR-0355 decisions 3 and 5, ADR-0357 decisions 4 and 6, ADR-0439 decisions 1, 5 and 6). ADR-0461; undo: `refactor(graphics)!: draw images, texts and scenery through one shape`.
18. The raster of an animated sprite is set on its sprite, and the distance of a parallax layer is given at the drawing (ADR-0249 decision 4, ADR-0252 decision 11). ADR-0461; undo: `refactor(graphics)!: draw images, texts and scenery through one shape`.
19. The angle functions move from the particles to `Angles` of `core` (ADR-0211 decision 10). ADR-0461; undo: `refactor(graphics)!: draw images, texts and scenery through one shape`.
20. The interface `TileMapLoader` and its contract suite are removed (ADR-0088 decisions 1, 2 and 8). ADR-0462; undo: `refactor(tilemap)!: harden the map loaders and simplify the level API`.
21. A map has several listeners and several overviews, and the map comes first in the creation of an overview (ADR-0089 decision 5, ADR-0282 decisions 2, 4 and 7). ADR-0462; undo: `refactor(tilemap)!: harden the map loaders and simplify the level API`.
22. `GridDistances` owns its distances instead of filling an array of the caller (ADR-0141 decision 3). ADR-0462; undo: `refactor(tilemap)!: harden the map loaders and simplify the level API`.
23. `LdtkEntity.getField` is named `getProperty` (ADR-0267 decision 1). ADR-0462; undo: `refactor(tilemap)!: harden the map loaders and simplify the level API`.
24. `LevelLoader` replaces the static loading of a level and `LevelRequest`, and the preload reads each file once, on the worker (ADR-0380 decision 6, ADR-0381 decision 1, ADR-0443 decisions 1 and 2). ADR-0462; undo: `refactor(tilemap)!: harden the map loaders and simplify the level API`.
25. The marks of a layer are never `null` (ADR-0424 decision 8). ADR-0462; undo: `refactor(tilemap)!: harden the map loaders and simplify the level API`.
26. The file of tile blocks belongs to `level` (ADR-0434 decision 8). ADR-0462; undo: `refactor(tilemap)!: harden the map loaders and simplify the level API`.
27. A standard system is created from the world alone and knows its slot (ADR-0077 decision 7, ADR-0082 decisions 1, 3 and 9, ADR-0083 decision 2, ADR-0426 decisions 2 and 4). ADR-0463; undo: `refactor(traits)!: read the storages from the world and tiles whole`.
28. The tiles of a map are given to the collision in one call, and a system once created for detection only now pushes objects out (ADR-0132 decision 3, ADR-0263 decision 1, ADR-0424 decisions 4 and 6). ADR-0463; undo: `refactor(traits)!: read the storages from the world and tiles whole`.
29. The rigid bodies take their tiles and are attached by the same rule (ADR-0227 decision 5, ADR-0257 decision 1). ADR-0463; undo: `refactor(traits)!: read the storages from the world and tiles whole`.
30. The enum `TileSide` is named `MoverSide` (ADR-0136 decision 1). ADR-0463; undo: `refactor(traits)!: read the storages from the world and tiles whole`.
31. The identifiers of the standard traits are constants, registered in one call (ADR-0137 decision 1). ADR-0463; undo: `refactor(traits)!: read the storages from the world and tiles whole`.
32. A ray that hits nothing returns `World.NO_OBJECT`, `0` in place of `-1` (ADR-0210 decision 3). ADR-0463; undo: `refactor(traits)!: read the storages from the world and tiles whole`.
33. The objects of a level are created with one flush (ADR-0383 decision 5). ADR-0463; undo: `refactor(traits)!: read the storages from the world and tiles whole`.
34. A game registers the projectile system three times, so that a shot ends on what stops it (ADR-0428 decision 3). ADR-0463; undo: `refactor(traits)!: read the storages from the world and tiles whole`.
35. `Steering.pursue` and `evade` take the traits of the target, and the flock behaviors read a neighbour grid only (ADR-0255 decision 1, ADR-0262 decision 1). ADR-0463; undo: `refactor(traits)!: share the found shapes and split the push-out`.
36. Decoders are registered once, in `AudioDecoders`, for short and long sounds, and every failure names its file (ADR-0066 decision 2, ADR-0068 decision 4, ADR-0072 decision 2). ADR-0464; undo: `refactor(audio)!: harden the mixer and simplify the audio API`.
37. Playing a set into an array is `playAll` (ADR-0067 decision 7, ADR-0213 decision 3). ADR-0464; undo: `refactor(audio)!: harden the mixer and simplify the audio API`.
38. A machine without sound gets a silent backend, and a lost device no longer ends or speeds up the mixing (ADR-0070). ADR-0464; undo: `refactor(audio)!: harden the mixer and simplify the audio API`.
39. The end of a replaced fade is never reported, and the engine offers the fade-out itself (ADR-0071 decisions 6 and 7). ADR-0464; undo: `refactor(audio)!: harden the mixer and simplify the audio API`.
40. A Sonic Arranger file is checked for the asked subsong only (ADR-0358 decisions 5 and 6). ADR-0464; undo: `refactor(audio)!: harden the mixer and simplify the audio API`.
41. The constant `BLOCK_FRAMES` of the four codecs is no longer public (ADR-0073, ADR-0358, ADR-0368, ADR-0369). ADR-0464; undo: `refactor(audio)!: harden the mixer and simplify the audio API`.
42. What a dropped input event loses is caught up by the next one (ADR-0097 decision 4, ADR-0099 decision 1). ADR-0465; undo: `feat(input)!: share a state between gamepads and edit the bindings`.
43. AWT keys follow the layout of the player, and the keypad has codes (ADR-0097 decision 5, ADR-0351 decision 11). ADR-0465; undo: `feat(input)!: share a state between gamepads and edit the bindings`.
44. The sign and the dead zone of a binding have methods of their own, and the constructors of `DeviceEvents` no longer ask for a capacity (ADR-0098 decisions 2, 3 and 6). ADR-0465; undo: `feat(input)!: share a state between gamepads and edit the bindings`.
45. Gamepad slots count from 0 everywhere, behind one interface (ADR-0121 decision 4, ADR-0122 decision 6). ADR-0465; undo: `feat(input)!: share a state between gamepads and edit the bindings`.
46. `PinchGesture` takes a `PointerFilter` (ADR-0353 decision 1). ADR-0465; undo: `feat(input)!: share a state between gamepads and edit the bindings`.
47. A client becomes a player only after it answered the acceptance, and an update reads a bounded number of packets (ADR-0103 decisions 1 and 4, ADR-0108 decision 7). ADR-0466; undo: `fix(network)!: bound what a peer can make a server do`.
48. The connection listener has one method per event (ADR-0103 decision 3). ADR-0466; undo: `fix(network)!: bound what a peer can make a server do`.
49. The refusals a server remembers and the requests of a player are limited (ADR-0103, ADR-0108 decision 4). ADR-0466; undo: `fix(network)!: bound what a peer can make a server do`.
50. An invalid snapshot ends the session, not the game, and `getMaxUnreliableSize` is gone (ADR-0113 decisions 9 and 11). ADR-0466; undo: `fix(network)!: bound what a peer can make a server do`.
51. A host derives the configuration of its own client (ADR-0130 decision 5). ADR-0466; undo: `fix(network)!: bound what a peer can make a server do`.
52. The codec of rigid bodies is apart, and `dynamics` is an optional dependency of `multiplayer` (ADR-0257 decision 5). ADR-0466; undo: `fix(network)!: bound what a peer can make a server do`.
53. A new TCP connection may take the place of an idle one when the limit is reached (ADR-0400 decision 5). ADR-0466; undo: `fix(network)!: bound what a peer can make a server do`.
54. `ui` depends on `input-api`, for one adapter (ADR-0198 decision 1). ADR-0467; undo: `feat(ui)!: open the widgets to games and fix taps, offsets and exchange`.
55. A game can add its own widget (ADR-0198 decision 6). ADR-0467; undo: `feat(ui)!: open the widgets to games and fix taps, offsets and exchange`.
56. The page under an overlay is drawn too (ADR-0198 decision 8). ADR-0467; undo: `feat(ui)!: open the widgets to games and fix taps, offsets and exchange`.
57. The only page of a screen can be closed (ADR-0201 decision 4). ADR-0467; undo: `feat(ui)!: open the widgets to games and fix taps, offsets and exchange`.
58. A lifted finger is handled by the screen, even outside the frame (ADR-0203 decision 4). ADR-0467; undo: `feat(ui)!: open the widgets to games and fix taps, offsets and exchange`.
59. A `Choice` can read its values from the game, and a press on the label of a slider only focuses it (ADR-0207 decisions 1 and 7). ADR-0467; undo: `feat(ui)!: open the widgets to games and fix taps, offsets and exchange`.
60. A step takes 8 shortcuts and ignores the others, and the icons load when the page opens (ADR-0276 decisions 2, 4 and 10). ADR-0467; undo: `feat(ui)!: open the widgets to games and fix taps, offsets and exchange`.
61. A theme has no method to remove an image (ADR-0222 decision 2, ADR-0276 decision 10). ADR-0467; undo: `feat(ui)!: open the widgets to games and fix taps, offsets and exchange`.
62. The menu helpers `MenuActions` and `MenuSteps` of the showcase are replaced by types of `ui` (ADR-0225 decisions 3 and 4). ADR-0467; undo: `feat(ui)!: open the widgets to games and fix taps, offsets and exchange`.
63. An inventory exchange is one change (ADR-0180 decision 2). ADR-0467; undo: `feat(ui)!: open the widgets to games and fix taps, offsets and exchange`.
64. The debug overlay shows lines of the game, and the loop hook has a fourth method, `afterStep` (ADR-0215 decision 6, ADR-0153 decision 1). ADR-0467; undo: `feat(ui)!: open the widgets to games and fix taps, offsets and exchange`.
65. The progress and the markers of a level take its offset, and the maps are placed before the objects are built (ADR-0428 decision 8, ADR-0431 decision 3, ADR-0443 decision 4). ADR-0467; undo: `feat(ui)!: open the widgets to games and fix taps, offsets and exchange`.
66. A merged undo step holds the first tests and the last values only (ADR-0344 decision 8). ADR-0468; undo: `refactor(edit)!: build what follows an edit from the edited files`.
67. Three unused or unclear members of the edit documents and replays change or go (ADR-0344 decisions 1 and 9, ADR-0345 decision 1). ADR-0468; undo: `refactor(edit)!: build what follows an edit from the edited files`.
68. The in-game editor gives the edited files to the game, has one constructor per profile and begins a step with `beginStep()` (ADR-0349 decisions 2, 3, 9 and 10, ADR-0411 decision 1). ADR-0468; undo: `refactor(edit)!: build what follows an edit from the edited files`.
69. A field is written from a `JsonValue`, and `escape` and `MemberPath` are gone (ADR-0360 decisions 2, 3 and 5). ADR-0468; undo: `refactor(edit)!: build what follows an edit from the edited files`.
70. The methods of the edit listeners start with `on`, and a refusal keeps its exception (ADR-0401 decisions 1, 3 and 4). ADR-0468; undo: `refactor(edit)!: build what follows an edit from the edited files`.
71. The hello of an edit session no longer names a profile (ADR-0402 decisions 4 and 8). ADR-0468; undo: `refactor(edit)!: build what follows an edit from the edited files`.
72. The agent tool `save` refuses once to write over a changed file and keeps its journal in the project, `render` is limited, and the tool `reload` exists (ADR-0416 decisions 3, 4 and 5 and a rejected option). ADR-0469; undo: `refactor(editor)!: protect unsaved work and shorten the game launchers`.
73. An unexpected exception no longer ends the agent server (ADR-0415 decision 3). ADR-0469; undo: `refactor(editor)!: protect unsaved work and shorten the game launchers`.
74. The list of files of a project can be refreshed, and every save looks at the disk first (ADR-0361 decisions 4 and 7). ADR-0469; undo: `refactor(editor)!: protect unsaved work and shorten the game launchers`.
75. The command `apply` also finds the auto-tiling rules files (ADR-0348 decision 2). ADR-0469; undo: `refactor(editor)!: protect unsaved work and shorten the game launchers`.
76. The launcher registers the engine itself, and the tile counts are read from the tilesets (ADR-0342 decisions 1 and 5, ADR-0363 decision 6, ADR-0367 decisions 1 and 2). ADR-0469; undo: `refactor(editor)!: protect unsaved work and shorten the game launchers`.
77. The level data of a game is one object, `LevelData`, in place of methods of the registry and `LevelHooks` (ADR-0384 decision 5, ADR-0436 decision 5, ADR-0445 decision 1, ADR-0446 decision 1). ADR-0469; undo: `refactor(editor)!: protect unsaved work and shorten the game launchers`.
78. The views of the engine are an editor extension, and their interface also tells which formats it draws (ADR-0414 decisions 2 and 3). ADR-0469; undo: `refactor(editor)!: protect unsaved work and shorten the game launchers`.
79. A playtest run writes its values into a typed object (ADR-0420 decisions 1 and 3). ADR-0469; undo: `refactor(editor)!: protect unsaved work and shorten the game launchers`.
80. A project version sent for a file the game has not opened carries a base that matches nothing (ADR-0403 decision 4). ADR-0469; undo: `refactor(editor)!: protect unsaved work and shorten the game launchers`.

### Default values and limits chosen

81. **Confirmed by the owner in the session:** a map has at most `TileMap.MAX_CELLS` cells, 2^26, or 67,108,864; it replaces the limit of `Integer.MAX_VALUE` cells (ADR-0380 decision 4). ADR-0462; undo: `refactor(tilemap)!: harden the map loaders and simplify the level API`.
82. A Tiled tileset has at most `TileMap.MAX_TILES` tiles, and compressed layers are first checked with the largest ratio of deflate, 1,032. ADR-0462; undo: `refactor(tilemap)!: harden the map loaders and simplify the level API`.
83. An accepted client has 2 s to answer, or the timeout of the server if shorter. ADR-0466; undo: `fix(network)!: bound what a peer can make a server do`.
84. A player may send 32 name and property requests in a row, then 16 per second; a game may choose 1 to 256 and 1 to 100. ADR-0466; undo: `fix(network)!: bound what a peer can make a server do`.
85. A server remembers 256 refusals. ADR-0466; undo: `fix(network)!: bound what a peer can make a server do`.
86. An update reads at most 2,048 packets per transport, and a UDP poll drops at most 100 datagrams. ADR-0466; undo: `fix(network)!: bound what a peer can make a server do`.
87. The step of a server may differ by 1 % from the announced rate. ADR-0466; undo: `fix(network)!: bound what a peer can make a server do`.
88. A Sonic Arranger subsong may have at most 720,000 rows. ADR-0464; undo: `refactor(audio)!: harden the mixer and simplify the audio API`.
89. The silent backend announces 32 voices. ADR-0464; undo: `refactor(audio)!: harden the mixer and simplify the audio API`.
90. 41 new keys have a code, with the names given in the ADR; num lock, scroll lock and the equal key of the keypad have none. ADR-0465; undo: `feat(input)!: share a state between gamepads and edit the bindings`.
91. `DisplayRequest.of(mode)` means the current display mode, a window of the logical frame size, the policy `FIT` and no filter. ADR-0459; undo: `refactor(platform)!: resolve the display in one shared state`.
92. A viewport that ends beyond the largest `int` is refused. ADR-0460; undo: `refactor(render)!: compute the viewport clip once for the renderers`.
93. A text is drawn left aligned, at scale 1, without tint and on layer 0 unless its style says otherwise; a text box is on layer 0. ADR-0461; undo: `refactor(graphics)!: draw images, texts and scenery through one shape`.
94. `RandomSource.nextInt(min, max)` includes both bounds, unlike the JDK. ADR-0458; undo: `refactor(core)!: simplify the scene, loop, schema and text contracts`.
95. The hang system compares positions with a tolerance of 0.000001 m. ADR-0463; undo: `refactor(traits)!: read the storages from the world and tiles whole`.
96. The neighbour grid of the monsters of Grim Hollow holds 68 objects, twice the most a level keeps alive. ADR-0463; undo: `refactor(traits)!: share the found shapes and split the push-out`.
97. The frame of a page has the color of the tooltip by default. ADR-0467; undo: `feat(ui)!: open the widgets to games and fix taps, offsets and exchange`.
98. An overlay page is drawn two layers above the page under it. ADR-0467; undo: `feat(ui)!: open the widgets to games and fix taps, offsets and exchange`.
99. The scroll bar of a list is off by default, and the wheel is counted in rows. ADR-0467; undo: `feat(ui)!: open the widgets to games and fix taps, offsets and exchange`.
100. A step takes at most 8 shortcut codes. ADR-0467; undo: `feat(ui)!: open the widgets to games and fix taps, offsets and exchange`.
101. A press more than half a knob left of the track of a slider only focuses it. ADR-0467; undo: `feat(ui)!: open the widgets to games and fix taps, offsets and exchange`.
102. The copies of one group of edits are limited to 16 MiB together. ADR-0468; undo: `refactor(edit)!: build what follows an edit from the edited files`.
103. The edit session protocol is version 2: a game and an editor of different revisions refuse each other. ADR-0468; undo: `refactor(edit)!: build what follows an edit from the edited files`.
104. A picture runs at most 216,000 steps, one hour at 60 steps per second. ADR-0469; undo: `refactor(editor)!: protect unsaved work and shorten the game launchers`.

### Requirements added

Four rows were added to `docs/requirements.md`, and the text of 60 existing rows changed; each decision record lists its own under "Related requirements". The header of the requirements records them as validated by the owner on 2026-12-22 with the thirteen decision records. Undoing one means changing its row; the code is in the commit of its record.

105. `REQ-AUDIO-017` (Should): a machine without a sound device gives a game a silent backend. ADR-0464; undo: `docs: record the decisions of the review refactors of wave 1`.
106. `REQ-IN-012` (Must): several devices can feed one input state. ADR-0465; undo: `docs: record the decisions of the review refactors of wave 1`.
107. `REQ-IN-013` (Should): the keypad, the punctuation and the other added keys have codes. ADR-0465; undo: `docs: record the decisions of the review refactors of wave 1`.
108. `REQ-IN-014` (Should): a game can hold an action from its own controls. ADR-0465; undo: `docs: record the decisions of the review refactors of wave 1`.

### Public types and members removed

From the comparison of `docs/agent-pack/api/` between `origin/main` and this branch, completed by the batch reports. ADR-0460 removes nothing.

109. Three modules and their packages: `resources-file`, `resources-memory`, `resources-archive`; their four public types move to `resources`. ADR-0457; undo: `refactor(resources)!: merge the provider modules into resources`.
110. Type `TransitionKind` (now package-private); members `Scene.dispose`, `SceneManager.isSwitchPending` and `hasActive`, `SceneFlow.clear`, `update` and `render`, `SceneFlowBuilder.transition`, `StringTable.findMissing`, `Timer.start` with a boolean, `JsonReader.getMaxDepth` and `getMaxStringLength`. ADR-0458; undo: `refactor(core)!: simplify the scene, loop, schema and text contracts`.
111. Type `FrameScaling`; members `Platform.getLogSink`, and `DisplayState.resolve`, `setSurface`, `matches`, `selectScreenMode`, `selectDisplayMode` and `selectWindowSize`. ADR-0459; undo: `refactor(platform)!: resolve the display in one shared state`.
112. Type `FlashCurve`; members `BitmapFont.getLayer` and `setLayer`, `ParallaxLayer.setDepth` and `getDepth`, `advance` on `ParallaxLayer`, `PerspectiveLayer`, `Background`, `Theme` and `ThemeFade`, and on `AnimatedSprite` `getNormalMap`, `setNormalMap`, `getIndexMap`, `getLinePalette` and `setRaster`; the static `load` of the five loaders. ADR-0461; undo: `refactor(graphics)!: draw images, texts and scenery through one shape`.
113. Types `TileMapLoader` and `LevelRequest`; `TileBlocks`, `TileBlocksLoader` and `TileBlocksWriter` move to `level`; members `TileMap.setTileChangedListener`, `LdtkEntity.getField`, `LevelReader.load`, `TileBlocks.get`. ADR-0462; undo: `refactor(tilemap)!: harden the map loaders and simplify the level API`.
114. Type `TileSide` (renamed); the constructors with storages of the standard systems; on `CollisionSystem` `NO_OBJECT`, `addListener`, `removeListener` and the getters and setters of the shape, platform, slope and side queries; on `HangSystem` `addListener`, `removeListener`, `getShapeQuery` and `setShapeQuery`; on `ProjectileSystem` `NO_OBJECT`, `addListener` and `removeListener`; on `DynamicsSystem` `getShapeQuery` and `setShapeQuery`. ADR-0463; undo: `refactor(traits)!: read the storages from the world and tiles whole`.
115. The forms of `Steering.separate`, `align` and `cohere` over a reader, and those of `pursue` and `evade` with the numbers of the target. ADR-0463; undo: `refactor(traits)!: share the found shapes and split the push-out`.
116. `ShortSoundCache.setDecoder`, `LongSoundLoader.setDecoder`, the forms of `LongSoundLoader.stream` with a buffer size, the two forms of `Audio.play` with an array (now `playAll`), `BLOCK_FRAMES` of the four codecs, `WorldScene.getMusicVoice`. ADR-0464; undo: `refactor(audio)!: harden the mixer and simplify the audio API`.
117. `SdlGamepads.getSlot` and `getSlotCount`, `AndroidInput.GAMEPADS`, the forms of `BindingsBuilder.bind` with a sign or a dead zone, the constructors of `DeviceEvents` with a capacity but one. ADR-0465; undo: `feat(input)!: share a state between gamepads and edit the bindings`.
118. `ConnectionListener.onConnectionChanged`, `NetworkClient.addListener` and `removeListener` (renamed), `NetworkServer.getMaxUnreliableSize`, `getMessageTypeCount` of both configurations, `Host.LOOPBACK_ADDRESS`, `InputFrame.dequantize` and `getQuantized`, `ReplicationSchema.getTraitCount`, `getObjectTypeCount` and `isPredicted`, `StandardCodecs.RIGID_BODY` (now in `DynamicsCodecs`). ADR-0466; undo: `fix(network)!: bound what a peer can make a server do`.
119. `UiTheme.withoutImage` and `withoutTooltipImage`, `DebugOverlay.STAT_LINES`. ADR-0467; undo: `feat(ui)!: open the widgets to games and fix taps, offsets and exchange`.
120. `EditDocument.HASH_PREFIX` and `getHistoryLimit`, `EditFormat.hasSchema`, `FieldPath.escape`, `LiveEditor.isReloaded` and `stepsWorld` (now `beginStep`), `PlayerPatches.getReports`, `GameSession.getEditorName`, `SessionHello.profile`, on `SessionProtocol` `serverConfig`, `clientConfig`, `PART_SIZE`, `WINDOW`, `MAX_TEXT_SIZE` and `MAX_WRONG_CODES`; the methods of `LiveListener` and `LinkListener` without `on` (renamed). ADR-0468; undo: `refactor(edit)!: build what follows an edit from the edited files`.
121. Type `LevelHooks`; members `PlaytestRun.getValue`, and on `EditorRegistry` the methods for level properties, level objects, imports, kind sprites, mark names, start levels and level hooks (moved to `LevelData`). ADR-0469; undo: `refactor(editor)!: protect unsaved work and shorten the game launchers`.

### Decisions of the two records written after the answer of the owner

ADR-0470; undo: `docs: bring the status and process documents in line with the code` for the catalog, and the record itself.

122. The public types of a module are read from its generated file of `docs/agent-pack/api/`; section 3 of `docs/architecture/interfaces.md` keeps one row per module with a link, and a batch no longer adds its types there (ADR-0049 decision 1). The seams of section 2 stay written by hand.
123. A count or a list the repository can give (modules, games, decision records, requirement rows) is not repeated in prose.

ADR-0471; undo: `refactor(core)!: adopt the shared helpers and declare file headers once`, and for 133 and 134 the two `fix` commits named there.

124. `Schema.header(format, maxVersion)` declares the header of a definition file once; a wrong format and a wrong version have the same two messages in the 15 formats (`Unknown format x, expected y`, `Unsupported version 3, supported from 1 to 2`).
125. `JsonValue.of` in `core` makes a JSON value from a Java value; `JsonValues` of `edit` keeps `same` only (ADR-0468 decision 9).
126. `ResourceKey.read(configuration, parameter)` reads the key a member gives; no shared helper for the names of an enum nor for the file beside a file.
127. `RegistryIds` and `ListenerArrays` are public classes of `core`, in place of the copies (ADR-0463 decision 20).
128. `Angles.cos` has the bits of `StrictMath`, as its Javadoc said; `cos(45)` moves by one unit in the last place and `sin` changes at exactly 135 and 315 degrees; `Track` and `Steering` use it (ADR-0463 decision 25).
129. `Transformable.setPreviousPosition` refuses a value that is not finite.
130. `Projection.setCamera(Camera, alpha, z)` stays: the last batch removed it and the lead restored it, the choice being the owner's (`OQ-322`).
131. The edit session protocol is version 2; `AttachmentListener` names its methods `onYyy`; `GameAttachment.SKIPPED` is removed, and the window shows the reason of the journal for a group it skips (ADR-0403 decisions 2, 3, 5 and 6): a text a person sees changed.
132. `Workspace.replay(file, group)` is the one replay rule of the window.
133. An event probe of a playtest is `false` from the first state on (`fix(editor): an event of a playtest starts false in its first state`).
134. `audio-android` exposes the software mixer as an API dependency, since `AndroidAudioBackend` extends its `MixedBackend` (`fix: build and lint the Android modules after the review refactors`).

## 6. Open questions and what is left

*State after the follow-up (section 10): 41 of the 43 questions below are closed by ADR-0472 to ADR-0487. `OQ-300` is closed for its half that could be done, the other half being the new `OQ-332`; `OQ-307` stays open, rewritten. Of the remainders listed under "Left without a question", the first two lists are done but the helpers of GFX-8, the other getters of GFX-19 and the acceptance boxes of EDIT-24; `TilePushOut` has its tolerance (ADR-0476, with `OQ-328` for two neighbouring tests), `prepare` refuses an index map or a line palette the card cannot hold (ADR-0479), and a lost disconnection of an Android gamepad is posted again (ADR-0472). The text below is the state at the first pull request.*

The review filed 43 questions, each with its options and a recommendation in its row of [`docs/open-questions.md`](docs/open-questions.md) (section "Review of 2026-12-22"). None blocks the code of this pull request: each names what waits for its answer.

| Question | Subject | Needed by |
|---|---|---|
| `OQ-280` | A stick or a trigger on a digital action | Before the freeze of the bindings file for the release |
| `OQ-281` | The character printed on a key, for the key menus | Before a game ships a key menu to players of another keyboard layout |
| `OQ-282` | The thread that decodes a streamed sound | Before the release of the audio API |
| `OQ-283` | A long sound prepared on a worker | Before a game measures a stall at the start of a music |
| `OQ-284` | Spoofed join requests that hold the player slots | Before a public server on the internet |
| `OQ-285` | A client whose loop runs at another step rate than its server | Before the release of `multiplayer` |
| `OQ-286` | An impassable goal of `GridPathFinder.find` | Before the release of `pathfinding` |
| `OQ-287` | The scenery in a module of its own | Before the release: the imports of every game change |
| `OQ-288` | One reader of the camera of a frame, and the parts of `Camera` | Before the release of `camera` |
| `OQ-289` | One public class of argument checks in `core` | Before the batch of `OQ-287`, or at the next change of the messages |
| `OQ-290` | One type for a loaded level | Before the release of `tilemap` |
| `OQ-291` | Rays and tiles of the rigid bodies | Before a game mixes rigid bodies with lines of sight or platform tiles |
| `OQ-292` | Portable trigonometry in `dynamics` | Before replays or prediction over rigid bodies |
| `OQ-293` | `ColorCapability`, which no backend answers with `false` | Before the release of `render-api` |
| `OQ-294` | The second read API of `CommandBuffer` | Before the release of `render-api` |
| `OQ-295` | The words of `RigidBody` | Before the release of `dynamics` |
| `OQ-296` | `inventory-ui` built on `ui` | Before the release of `inventory-ui` |
| `OQ-297` | `WorldScene` and a level of several maps | Before the release of `composition` |
| `OQ-298` | An inventory saved and restored | The first game that saves an inventory |
| `OQ-299` | `ResourceKey` in the inventory modules | Before the release of `inventory` |
| `OQ-300` | Sub-packages of `composition` | Before the release: the imports of every game change |
| `OQ-301` | An action given to a button | Before the release of `ui` |
| `OQ-302` | One API shape for the world drawings of `debug` | Before the release of `debug` |
| `OQ-303` | The frame size the in-game editor assumes | The first game edited in a frame smaller than 640 by 360 |
| `OQ-304` | `LevelEdits` out of the in-game editor module | Before the release of `edit` |
| `OQ-305` | The logic of the level tab out of the Swing module | Before another front end or an agent needs a gesture of the level tab |
| `OQ-306` | One inspector for the object tab and the level tab | The first game that places objects with many values |
| `OQ-307` | The packages of `editor-swing` | After `OQ-305`, before the release of `editor-swing` |
| `OQ-308` | A preview a game registers for its format | The first game that asks for a view of its own format |
| `OQ-309` | What is left of the split of the push-out | A game slowed by a scene that mixes solid objects, pushables and bodies |
| `OQ-310` | A settings and save document over the save store | The next game that keeps settings |
| `OQ-311` | One launcher per front-end | Before the game template of Phase 6 |
| `OQ-312` | The gamepad of a player and the controls drawn on a touch screen | The next game played with a gamepad or by touch |
| `OQ-313` | The default values of the water format | Before a second game uses a water file |
| `OQ-314` | Tools shipped in the runtime module `graphics` | With `OQ-287` |
| `OQ-315` | The picture of a file and the edits of the other files | An agent or a person who edits a tileset and a level in one session |
| `OQ-316` | Who reviews the pull request of an agent | The next change of the merge workflows |
| `OQ-317` | A custom filter whose shader the driver refuses | A game that offers imported shader presets |
| `OQ-318` | The snapshot format read by three classes, and the counters of `ClientWorld` | A game whose client step is over its budget |
| `OQ-319` | `NetworkTime` and `Clock`, one interface twice | The next change of the loop clock or of the network time |
| `OQ-320` | The address a stream peer announces | Before a game is played over the stream transport outside a trusted network |
| `OQ-321` | The identifiers of the actions of a game | The next game, with its first list of actions |
| `OQ-322` | `Projection.setCamera(Camera, alpha, z)`: an example or its removal | Before the release of `camera` |

### Proposed order of the follow-up batches

1. **Before the release, because the imports of every game change:** `OQ-287` with `OQ-314` and `OQ-289` (the scenery module and the tools of `graphics`), `OQ-300` (sub-packages of `composition`), `OQ-290` (one type for a loaded level), `OQ-296` and `OQ-299` (the inventory panels on `ui`, `ResourceKey`), `OQ-304`, `OQ-305` and `OQ-307` (the level tools between `edit`, `edit-live`, `editor` and `editor-swing`). Each is one mechanical batch once decided; together they are the last large moves the review sees. `OQ-322` (the camera of a projection taken from a `Camera`) is one small batch either way.
2. **What a second game meets first:** `OQ-311` (`GameWiring` first in the guide, then a launcher per front-end), `OQ-310` (the settings and save document), `OQ-312` (rumble of a player, touch controls), `OQ-321` (action identifiers), `OQ-280` and `OQ-281` (a trigger on a digital action, the character of a key).
3. **Hardening for a public server:** `OQ-284` (a stateless challenge), `OQ-320` (the announced address of a stream peer), `OQ-285`.
4. **To measure before deciding:** `OQ-282`, `OQ-283`, `OQ-309`, `OQ-318`, and the preload of a level in one step (finding MAP-24).

### Left without a question

Small remainders, each named in the finding it belongs to (section 4) and cheap enough to ride with the next batch of its module:

- `Parameter` and `ParameterBuilder` hold the same 25 fields (FOUND-13); `ParallaxLayer` and `PerspectiveLayer` have few getters for their setters (GFX-19); the editor modules format colors themselves (GFX-24); `LevelWriter` is static where the two other writers are objects (MAP-12); the long positional constructors of the AdPlug and MIDI decoders (AUDIO-18); Android gamepads whose triggers send keys only (INPUT-17); the hash written in `network` and in `multiplayer`, and two checks named `isPositive` that accept zero (NET-22); the `null` element meaning "unchanged" and the 25 public labels of `LevelEdits` (EDIT-21); `AgentMessage.compact` rewrites text because `JsonWriter` has no compact mode (EDITOR-15); no common pane for the preview tabs (EDITOR-17); a missing gamepad library and a missing save folder are still an exception for the game (USE-5); `Shapes.fillRectangle` returns nothing, so no alpha can be chained (USE-12).
- The class Javadoc of `LiveEditor` is a specification of two screens (EDIT-25); the acceptance boxes of `editor.md`, `in-game-editor.md` and `player-editor.md` are unchecked although the batches are merged (EDIT-24).
- `TilePushOut.pushX` has no tolerance: an object placed one rounding error too low takes the floor for a wall (OBJ-2, the reviewer asked for a decision; the collision tests pass with the positions the systems produce).
- `prepare` does not refuse an index map or a line palette too large for the graphics card: the entry is drawn without its raster, with no message (reported by the batch of ADR-0460).
- `AndroidAudioTest` copies the backend contract suite by hand and lacks its newest case; a lost disconnection of a gamepad on Android waits for the next event of its slot (reported by the batches of ADR-0464 and ADR-0465).
- Public types added by the review that no compiled example calls, each for the author of a platform, of a renderer or of a tool and covered by its tests: `AbstractPlatform` and `FramePacer`, `FilterPass.engine`, `FilterRegistry` and `LitEntries`, `ListenerArrays`, `RegistryIds`, `Workspace.replay`, `ResourceKey.read`. `FilterPass.engine` has no caller in the engine either.
- Statements of accepted decision records that later commits of this review made false, left as they are because an accepted record is not edited: the "Validation" of ADR-0461 (the helpers of GFX-8), of ADR-0463 (`setPreviousPosition`, now refused when not finite) and of ADR-0469 (the names of `AttachmentListener`); ADR-0471 states the current rule of each.

## 7. Verification

Run by the lead in a 4-processor cloud container (Linux, JDK 21 and JDK 25, Maven 3.9, software OpenGL under Xvfb), on the branch of the pull request. Each code batch also ran the whole build with its tests in its own worktree before its commit, and wrote a test that fails without its fix for each defect it fixed, except where its report says otherwise (the last batch saw none of its own fail first).

| Check | Command | Result |
|---|---|---|
| Build and every test on JDK 21, platform tests included | `xvfb-run -a -s "-screen 0 1280x1024x24 -noreset" mvn -B -o verify -Pplatform-tests` | BUILD SUCCESS in 10 min 41 s, on the final code: 13,191 tests, 0 failures, 0 errors, 176 skipped by their tags or their own conditions. Without the platform tests (`mvn -B -o verify`, inside the Sonar check): 12,912 tests, 0 failures |
| The same on JDK 25 | the same command with JDK 25 | BUILD SUCCESS in 8 min 34 s: 13,183 tests, 0 failures, 0 errors, 176 skipped; run before the Sonar fixes, which the full build of the pull request tests on JDK 25 |
| Android: lint against API 26, unit tests of the three Android modules, DEX of debug and release, the three applications | the Gradle tasks of [`docs/android-compatibility.md`](docs/android-compatibility.md), "Android verification job" | passed after three fixes it found (below), and again on the final code; the emulator tests were not run here and are left to the CI |
| API index against the compiled classes | `python3 -I scripts/check-api-index.py`, and `--android` | OK: 1,605 names |
| Documents, modules, provenance, website | `check-docs.py`, `check-modules.py`, `check-provenance.py`, `check-website.py` | OK |
| Benchmarks with their time budgets | `mvn -B -pl lionengine-traits,lionengine-tilemap,lionengine-dynamics -am verify -Pbenchmark` | BUILD SUCCESS in 3 min 48 s: the 8 benchmarks within their budgets |
| Sonar, before the push | `python3 -I scripts/check-sonar.py` | first run: the build and its 12,904 tests pass on JDK 21 at the final code, and 141 issues that `main` does not have; fixed by two more batches (below). Last run, on the final code: 3 issues, kept on purpose (below); coverage of the new code 96.7 %, duplicated new lines 0.3 %, no new bug or vulnerability |

Maven ran offline (`-o`) against the local repository, because Maven Central answered "429 Too Many Requests" to this machine for part of the day; no skip flag was used. Not run: the tests that need a sound device or a physical gamepad, Windows, macOS and the three other architectures (the full build of the pull request runs them), the emulator.

What the checks of the lead found that no batch could see:

- **Android.** The batches could not run Gradle. The build found a call the Android lint refuses (`CharSequence.isEmpty()` on a `StringBuilder`, which Android has from API 35), an `implementation` dependency that had become part of an API (`audio-android` on the software mixer, since `AndroidAudioBackend` extends its `MixedBackend`), and a test fixture the verification build copied by a name that no longer exists.
- **A test that failed once in seven runs** (`StreamTransportTest.testSendWhenFull`): a raw test peer announced a port that a real transport of the same test could hold. Fixed in the test; the property it shows of the stream transport is `OQ-320`.
- **An event of a playtest** refused in the first state of a run when the run had not written it, against the Javadoc of `PlaytestValues`: found by the migration of Lionheart Remake, fixed with its test.
- **A removal that was not the review's to make**: the last batch removed `Projection.setCamera(Camera, alpha, z)`, which the owner had kept twice; restored, and filed as `OQ-322`.
- **Sonar.** The first analysis of the branch listed 141 new issues, 68 in main code and 73 in tests, most of them of form (46 times several calls inside one `assertThrows`). Two batches fixed 138 of them without a suppression. One was a real defect: reloading a living object from a definition without `traits` threw a `NullPointerException`; it now refuses the file with its name. The others the analysis called bugs were paths no caller can reach, which the code now states. Three public members added by this review changed for a rule: `FramePacer.getPeriod` is split into `getPeriod` and `getBackgroundPeriod`, the form of `TilesetLoader.load` that takes a definition is static, `PlaytestValues.getFlag` is `isTrue`. Three issues stay on purpose: `SceneManager` catches an `Error` of `enter()` twice, to call `exit()` and rethrow it with the failure of that `exit()` as suppressed, which is decision 1 of ADR-0458; `RulesTilesets` ignores a tileset it cannot read, because the check of that tileset reports it.
- **Sub-agents and shared machines.** One batch stopped the test processes of three others with a command by name (`pkill`); the affected runs were repeated and the rule "stop only what you started, by its id" added to the batch header. LWJGL platform tests sometimes fail to start under Xvfb without the option `-noreset` of the CI; the skill `engine-batch` now says so.

Performance, from the benchmark runs of the batches (none over its budget): the tint loops of the AWT renderer 3 to 7 % slower, a collision scene that only detects a few percent slower, the baking of a map chunk with turned tiles up to 25 % slower, once per changed chunk; the split of the push-out changed no step beyond the noise of the machine. `OQ-309` and finding MAP-24 name what is left to measure.

Size of the change: 2,173 files, 61,601 lines added and 38,093 removed. The main Java sources grew by about 7,600 lines (36,600 added, 29,100 removed): the copies removed weigh less than what the review added for games (the headless kit, the silent backend, editable bindings and 41 keys, the widgets a game can extend, the limits of a server). The showcase lost about 650 lines of copies. The tests grew by about 16,800 lines.

## 8. Games outside the repository

Both games were migrated to the API of this branch by a sub-agent each, on the branch `claude/busy-cannon-kkfcpt` of their repository, and build and pass their tests against it:

- **Swell Window**: 11 files. `Game.start` takes its log, the bindings and the picking use the new calls.
- **Lionheart Remake**: 141 files, about 500 lines fewer. The workarounds its code named as waiting for the engine are removed (the loop configuration and the display requests, the texture offsets of a packed image, the time of a load dropped from the loop, the silent audio backend, the tile map given whole to the collision and the systems created from the world, the strings loader, the read-only providers, the editor launcher, the bindings file); two stay, by choice of the game: the fallback drawing of its launcher on a surface smaller than the doubled frame, and a conversion to whole pixels that follows the original.

Their engine pin (`scripts/engine.env`, the two build files and the agent pack of each) moves to the merge commit of this pull request once it is merged, in a pull request of each repository.

## 9. Cost

39 sub-agent runs, 19.4 million tokens in total (the lead session itself is not counted): 14 reviewers 6.3 million, 15 code batches 8.8 million, 5 documentation batches 2.5 million, the two game migrations 0.7 million, the two Sonar batches 0.6 million, the compilation of the tables of this report 0.5 million. A reviewer took 4 to 8 minutes; a code batch 45 minutes to 1 hour 50 minutes, most of it building and testing. The code batches ran in three waves of up to six at once, each in its own git worktree with its own local Maven repository, and were merged one at a time by the lead; three merges needed a conflict resolved by hand.

## 10. Follow-up of 2026-12-23

The owner read the 43 questions of section 6 and the remainders listed under them, and answered on 2026-12-22: "Apply all recommended". Option A of each question is therefore his decision; where an option said "measure first", the measure was taken first. The work was done the next night by the same session, on the same branch name restarted from `main` after the merge of the first pull request ([#1412](https://github.com/b3dgs/lionengine/pull/1412), commit `d5b4755`), and is the second pull request of the review.

Sections 1 to 9 keep the review as the first pull request merged it. Three places are brought to the state after the follow-up: the states of section 4 and its count (a state that says "in the follow-up" changed here), the note at the head of section 6, and this section.

### Batches, records and what a game sees

Fifteen code batches, one at a time or in groups whose files did not meet, each in its own worktree with the whole build before its commit; eight documentation batches wrote the records from the reports. Each record gives the list `old call -> new call` a game follows, and a section "Details chosen by the batch" for what the option left open.

| Record | Questions closed | What changes |
|---|---|---|
| [ADR-0472](docs/decisions/0472-axes-on-digital-actions-touch-areas-and-player-rumble.md) | `OQ-280`, `OQ-281`, `OQ-312`, `OQ-321` | A stick or a trigger bound to a digital action with a threshold; the character printed on a key; the rumble and the gamepad of a `Player`; `TouchAreas` for controls drawn on a touch screen; `ActionSet` numbers and lists the actions; `SdlGamepads.openOrNone`. New requirement `REQ-IN-015` |
| [ADR-0473](docs/decisions/0473-streamed-sounds-decoded-on-a-thread-of-their-loader.md) | `OQ-282`, `OQ-283` | A streamed sound is decoded on a thread of its loader, so a slow read no longer interrupts every voice; `LongSound.prepareAsync`; `DecoderSettings` for the three emulated decoders |
| [ADR-0474](docs/decisions/0474-joins-challenged-with-a-cookie-and-one-address-per-stream-peer.md) | `OQ-284`, `OQ-285`, `OQ-318`, `OQ-320` | Protocol version 2: a join is challenged with a cookie before it holds a slot; a client tells that its loop runs at another step rate than its server (`hasStepRateMismatch`); the address a stream peer announces is checked; the counters of a client are `ClientWorldStats`; one public `ContentHash` |
| [ADR-0475](docs/decisions/0475-one-type-for-the-maps-of-a-loaded-level.md) | `OQ-286`, `OQ-290` | One `MapLayers` for the levels of the three formats (`TiledLevel` removed); `GridPathFinder.find` answers `false` for an impassable goal; `LevelWriter` is an object |
| [ADR-0476](docs/decisions/0476-bodies-met-by-rays-the-same-bits-everywhere-and-a-floor-that-is-no-wall.md) | `OQ-291`, `OQ-292`, `OQ-295`, `OQ-309` | A ray meets the rigid bodies and a body stands on a one-way platform; the bodies turn with `Angles`, the same bits on every platform; `setTrigger` and `setSwept` on a `RigidBody`; a floor entered by a rounding error is no longer a wall |
| [ADR-0477](docs/decisions/0477-the-inventory-interface-on-ui-a-saved-inventory-and-one-debug-drawing.md) | `OQ-296`, `OQ-298`, `OQ-299`, `OQ-301`, `OQ-302` | `inventory-ui` built on `ui`; an inventory written and read; `ResourceKey` for the icons; an action given to a button; one shape for the world drawings of `debug`. New requirement `REQ-INV-016` |
| [ADR-0478](docs/decisions/0478-level-edits-in-the-module-edit-and-an-in-game-editor-that-fits-its-frame.md) | `OQ-303`, `OQ-304` | `LevelEdits` in `edit`, so the desktop editor no longer depends on the in-game one for them; the in-game editor fits the frame it is given |
| [ADR-0479](docs/decisions/0479-tint-and-alpha-required-and-a-filter-prepared-before-its-request.md) | `OQ-293`, `OQ-317` | `ColorCapability` and `ColorEffect` removed: every backend applies a tint and an alpha; a custom filter is compiled by `RenderBackend.prepare(OutputFilter)` before it is requested |
| [ADR-0480](docs/decisions/0480-level-gestures-without-a-toolkit-one-inspector-and-views-of-the-edited-state.md) | `OQ-305`, `OQ-306`, `OQ-308`, `OQ-315` | The gestures of the level tab out of the Swing module (`editor.view.level`); one inspector for the object tab and the level tab; a game registers the view of its format; a picture reads every file as edited |
| [ADR-0481](docs/decisions/0481-a-saved-document-parameters-that-write-and-a-scene-of-a-whole-level.md) | `OQ-297`, `OQ-310`, `OQ-322` | `SavedDocument` over the save store; `Parameter.write` and `readOr`; `WorldScene.setLevel` for a level of several maps; `SaveStore.openOrOff`; an example of `Projection.setCamera` |
| [ADR-0482](docs/decisions/0482-one-public-class-of-argument-checks.md) | `OQ-289` | One public `Checks` in `core`, one form for the messages of the argument checks |
| [ADR-0483](docs/decisions/0483-the-scenery-of-a-level-in-a-module-of-its-own.md) | `OQ-287`, `OQ-313`, `OQ-314` | The scenery of a level in the new module `lionengine-scenery`; `graphics` no longer depends on `camera`; a water file states its rest line; the theme generator in the editor |
| [ADR-0484](docs/decisions/0484-one-reader-of-the-camera-per-frame-and-the-parts-of-camera.md) | `OQ-288` | One `CameraView` sampled once per frame (`ViewTransform` and `ViewRectangle` removed); the zoom, the bounds and the shake of a `Camera` as three objects |
| [ADR-0485](docs/decisions/0485-one-clock-one-read-of-an-entry-and-the-levels-in-a-package-of-composition.md) | `OQ-294`, `OQ-319`, `OQ-300` for the levels | One `Clock` in `core`; `CommandBuffer.readEntry` replaces 22 getters; the level classes of `composition` in `composition.level`; the argument checks of the last modules on `Checks` |
| [ADR-0486](docs/decisions/0486-an-agent-pull-request-is-reviewed-on-request.md) | `OQ-316` | The two documents that asked for a reviewer of every pull request say what the workflows do: a review on request |
| [ADR-0487](docs/decisions/0487-a-game-launched-on-each-front-end-from-one-set-of-options.md) | `OQ-311` | A game launched in one call on each front-end from one `LaunchOptions`: `AwtLauncher`, `LwjglLauncher` and the Android `GameActivity`. New requirement `REQ-PLATFORM-006` |

Modules: the 47 Maven modules of the first pull request become 50 (`lionengine-scenery`, `lionengine-launcher-awt`, `lionengine-launcher-lwjgl`) and the 5 Android library modules become 6 (`launcher-android`). Each has a reason of its own: the scenery is what made every user of an image depend on the camera, and a launcher is the one place that names a platform, a renderer and the devices together, which no shared module may do.

### Where the chosen option could not be applied whole

- **`OQ-307`, the packages of `editor-swing`.** A package may use itself and its ancestors only, so no class of the module could register the tabs of sibling packages. The question stayed open, rewritten with three options, until the owner chose to keep one package (ADR-0493, below).
- **`OQ-300`, the views of `composition`.** The option keeps `WorldScene` in the root package, and `WorldScene` uses the views: the same rule refused 8 uses. The levels moved; the views were the new `OQ-332`, closed since by ADR-0492 (below).
- **Measured and left as they are:** the three readers of a snapshot (NET-13: the parse does not show in a client step) and the step of a level preload (MAP-24).
- **Not possible any more:** the overload of `ParticleEmitter.render` that takes the camera reader, since `graphics` no longer depends on `camera`.

### Questions open after the follow-up

Seven, each with its options in [`docs/open-questions.md`](docs/open-questions.md); none blocks a game.

| Question | Subject | Recommended |
|---|---|---|
| `OQ-307` | The packages of `editor-swing` | Keep one package with its class map |
| `OQ-327` | A fast path in `Angles` for an angle already in one turn | Add it, the bits checked and the pile measured again |
| `OQ-328` | Two tests of the push-out still without tolerance (a wall entered sideways, the top of a one-way platform) | The same tolerance of 1e-6 m, each with a test that fails first |
| `OQ-329` | The text of the driver when a filter is refused | Yes or no for the game, the text in the log |
| `OQ-330` | Four readers of the editor that still read the other files from the disk | The provider of the edited state for the four |
| `OQ-331` | The shader files of a game launched by a launcher | The launch options take the resources of the shaders |
| `OQ-332` | The views of `composition` | `composition.view` also takes `WorldScene`, `WorldSceneBuilder` and `SceneMaps` |

**State after the third pull request (2026-12-23).** The owner answered "Apply all recommended" to these seven questions, and all seven are closed: `OQ-307` by [ADR-0493](docs/decisions/0493-the-swing-editor-keeps-one-package-with-a-map-of-its-classes.md) (`editor-swing` keeps one package, with the map of its classes; no code changes), so finding EDITOR-18 ends without the split it asked for; `OQ-327` by [ADR-0488](docs/decisions/0488-an-angle-already-in-one-turn-returned-at-once.md) (the fast path, the same bits; the pile of bodies gains about 3 % with the sleeping off, and no gain is shown with it on); `OQ-328` by [ADR-0489](docs/decisions/0489-the-last-two-tests-of-the-push-out-given-their-tolerance.md) (the tolerance in the two tests, three narrower cases left as `OQ-333`); `OQ-329` and `OQ-331` by [ADR-0490](docs/decisions/0490-the-driver-text-of-a-refused-filter-in-the-log-and-the-shaders-of-a-launch.md) (the text of the driver in the log; `LaunchOptions.withShaders`); `OQ-330` by [ADR-0491](docs/decisions/0491-a-change-checked-against-the-other-files-as-edited.md) (the four readers take the edited state; the save of a file before one it needs is left as `OQ-334`); `OQ-332` by [ADR-0492](docs/decisions/0492-the-views-and-the-ready-made-scene-in-a-package-of-composition.md) (the views and `WorldScene` in `composition.view`), which completes finding KIT-23. Two questions of the review are open, both new and neither blocking a game: `OQ-333`, three narrow cases of a mover at most 1e-6 m inside a shape (recommended: leave them until a game meets one), and `OQ-334`, a save while a file it needs is not saved, and what the agent tool `validate` reads (recommended: keep the save as it is, tell the author at once, and let `validate` read every file as edited). **Since then** both are closed by [ADR-0494](docs/decisions/0494-three-narrow-cases-of-the-push-out-left-as-they-are.md) and [ADR-0495](docs/decisions/0495-a-save-that-tells-what-the-file-still-needs.md) (the owner's answer of the same day), and no question of the review is open; the batch of `OQ-334` filed a new one, `OQ-335`. It is closed since by [ADR-0496](docs/decisions/0496-a-save-that-tells-what-it-breaks.md) (the owner's answer of the same day). The rest of this report keeps the state after the follow-up, the states of section 4 included.

### Details to check first

The details a batch chose are listed in each record. Those that change what a running game does:

- A client and a server of different protocol versions refuse each other (version 2).
- A water file without `line` is refused, and its effects are off unless the file turns them on.
- A `CameraView` read before its first sample throws; a sample of a view that overflows `double` is refused and keeps the previous values, where the reads gave infinity or NaN (ADR-0156 decisions 5 to 7, superseded).
- `RenderCommand.getViewportX()` includes the guard band, which the removed getter did not; nothing changes at the default guard of 0.
- `LongSoundLoader.setStreamBuffer` refuses fewer than 2 chunks.
- `GameWiring.start(Scene)` throws when another scene is pending.
- `TileCollisionDrawing.FLOORS` no longer draws the tops of one-way cells, which have the family `PLATFORMS`.
- A shape that enters the top or the bottom of a mover by at most 1e-6 m is no wall: positions recorded by a game may move by that much.
- The threads of the engine are named `lionengine-audio-decoder`, `lionengine-audio-javasound` and `lionengine-audio-android`.

### Verification of the follow-up

Run by the lead in the same 4-processor container. The first row and the Sonar row are of the final commit of the code; the other builds ran before the Sonar fixes (37 files, no public signature changed, no file under `android/`), which the full build of the pull request covers:

| Check | Command | Result |
|---|---|---|
| Build and every test on JDK 21, platform tests included | `xvfb-run -a -s "-screen 0 1280x1024x24 -noreset" mvn -B -o install -Pplatform-tests` | BUILD SUCCESS in 7 min 45 s on the final commit: 13,504 tests, 0 failures, 0 errors, 180 skipped by their tags or their own conditions (13,502 before the Sonar fixes, which added two tests) |
| The same on JDK 25 | the same with `verify` and JDK 25 | BUILD SUCCESS in 11 min 3 s, before the Sonar fixes: 13,502 tests, 0 failures, 0 errors, 180 skipped |
| Benchmarks with their time budgets | `mvn -B -o -pl lionengine-traits,lionengine-tilemap,lionengine-dynamics,lionengine-multiplayer,lionengine-scenery -am verify -Pbenchmark` | BUILD SUCCESS in 4 min 37 s, before the Sonar fixes: the 8 benchmark classes within their budgets |
| Android: lint against API 26, unit tests of the three Android modules, the launcher, DEX of debug and release, the three applications and their device tests compiled | the Gradle tasks of [`docs/android-compatibility.md`](docs/android-compatibility.md), "Android verification job", with `:launcher-android:lintDebug` and `:launcher-android:assembleDebug` | passed, before the Sonar fixes |
| Device tests on the local emulator (API 26, software emulation) | `:verification:connectedDebugAndroidTest :showcase:connectedDebugAndroidTest` on a wiped device | showcase: 12 tests, 0 failures, through `ShowcaseActivity`, which extends the activity of `launcher-android`: the Android launcher ran on a device; verification: 355 tests, 2 failures. `AndroidPlatformTest.testLifecycleOrder` fails on this emulator for `main` too. `AndroidInputTest.testTouches` failed once while two other builds ran, and its class then passed three times in a row on the quiet device: both depend on the speed of the emulator, and the emulator job of the pull request decides |
| Sonar, before the push | `python3 -I scripts/check-sonar.py` | three runs: 39 issues that `main` does not have, then 2, then none (below) |
| API index against the compiled classes | `python3 -I scripts/check-api-index.py`, and `--android` | OK: 1,688 names |
| Documents, modules, provenance, website, script tests | `check-docs.py`, `check-modules.py`, `check-provenance.py`, `check-website.py`, `test-ci.py` | OK |

Each code batch also ran the whole build with its tests in its own worktree before its commit. Not run: the tests that need a sound device or a physical gamepad, Windows, macOS and the three other architectures, which the full build of the pull request runs.

What the checks of the lead found that no batch could see:

- **The machine.** The container restarted once, most likely out of memory, with seven agents, an emulator, Gradle and Maven at work: files survived, processes did not, and the agents were resumed. From then on at most five builds ran at once and none beside an emulator.
- **Device tests that compare messages.** Six expected messages of `CameraTest` under `android/verification` were stale after the argument checks took one form: only the emulator showed it, since no JVM build compiles these tests against JUnit 4 on a device. They are fixed, and the traps of the local emulator (a run that ends green with zero tests when the application is already installed, time-dependent tests under software emulation) are written in the Android pitfalls of the `engine-batch` skill.
- **A launcher that needed the Android SDK for nothing.** `GameLaunch` opened its storage through a call that pulled `resources-android` into the Android launcher; it now takes the log too, and each launcher passes its own opener.
- **Thread names.** The decoder thread and the two mixing threads did not follow the naming rule of ADR-0155; renamed.
- **Sonar.** The pre-check of the branch listed 39 issues that `main` does not have. One was a defect of this branch: an inspector kept after its file was closed threw a `NullPointerException` where its contract says `IllegalStateException`; fixed with two tests that fail without the fix. The 38 others were form and are fixed without a suppression, two of them after a second run (an example that asked the input state for its touch areas at each read, and a release after a failure that the analysis read as a missing try-with-resources). The third run, on the final commit of the code, reports no issue beyond those of `main`, after its own build of the whole reactor (13,220 tests, 0 failures).

### Games outside the repository

Both games were brought to the final API by a sub-agent each, and build and pass their tests against it. Their engine pin moves to the merge commit of the second pull request once it is merged.

- **Lionheart Remake**: 104 files; 1,579 tests pass, and the screen and shader tests under a virtual display. No expected value of a test moved: the routes, the recorded positions and the pixel tests keep their values. The scenery dependency is added, the camera is read through sampled views, the playtest writes only the events that happened. Its launch stays its own, since it has a menu and options the launchers do not give. Its documents were reviewed against its code and the final engine (about 115 corrections).
- **Swell Window**: another session of the owner was writing the game on its own branch, 84 commits ahead of `main`, so that branch is the one migrated, in one step across both rounds: 25 files; 831 tests pass and the screen tests under a virtual display. Its documents were not reviewed, at the owner's request.

### Cost of the follow-up

32 sub-agent runs for the follow-up, 14.3 million tokens (the lead session is not counted): 15 code batches 7.0 million, 8 documentation batches 3.3 million, the 6 reviewers of the final documentation review 3.3 million (5 for the engine, 1 for Lionheart Remake), the two game migrations 0.5 million, the Sonar fix batch 0.2 million. With the 19.4 million of section 9, the review cost 33.7 million tokens of sub-agents in 71 runs.
