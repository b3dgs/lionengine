# Conceptual module breakdown

**Status: VALIDATED — module list, responsibilities and allowed dependencies (ADR-0002 to ADR-0049). Each module becomes one artifact `lionengine-<module>` (ADR-0012); its declaration and package tree are done at the build skeleton (ADR-0042) or, for a later module, by its first batch (`audio-codec-ogg`, ADR-0073; `audio-codec-sc68`, ADR-0358; `audio-codec-adplug`, ADR-0368; `audio-codec-adlmidi`, ADR-0369; `network`, ADR-0100; `multiplayer`, ADR-0113; `input-sdl`, ADR-0121; `platform-lwjgl`, ADR-0124; `input-glfw`, ADR-0129; `render-opengl`, ADR-0114; `audio-mixer`, ADR-0126; `render-libretro`, ADR-0135; `pathfinding`, ADR-0141; `inventory`, ADR-0170; `inventory-ui`, ADR-0171; `ui`, ADR-0198; `debug`, ADR-0215; `dynamics`, ADR-0227; `showcase`, ADR-0104; `editor`, ADR-0341; `showcase-editor`, ADR-0342; `edit`, ADR-0343; `edit-live`, ADR-0349; `editor-swing`, ADR-0363), its cross-module contracts at the contract skeleton (ADR-0049, [`interfaces.md`](interfaces.md)).**

| Domain | Responsibility | Allowed dependencies |
|---|---|---|
| `core` | Common types, lifecycle, errors, events and listener rules, thread hand-off contracts (inbox and inbox events, asynchronous handles and load groups, worker pool, loop control and driver), logging facade, seeded random generator, strict JSON reader, definition exception, registry and typed configuration, string tables by language with their plural rules, the state machine shared by the objects of a kind (ADR-0020, ADR-0028, ADR-0031, ADR-0032, ADR-0040, ADR-0200, ADR-0235) | JDK only; no frontend dependency |
| `runtime` | Game loop (implements the `core` loop driver and owns its inbox), clock, scene lifecycle contract, scene manager and scene flow (ADR-0017, ADR-0018, ADR-0021, ADR-0031, ADR-0036, ADR-0040) | `core` |
| `platform-api` | Window and surface contracts, platform object and capability lookup, lifecycle events, running the loop through the `core` loop driver, worker pool provision, screen modes and display-mode selection; owner of the display state (screen mode, display mode, scaling policy, filter chain, effective result) and of the presentation geometry; render backend attached by the application (ADR-0002, ADR-0020, ADR-0031, ADR-0040, ADR-0046) | `core`, `render-api` |
| `render-api` | Rendering contracts: texture contract over primitive ARGB data and texture handles, command buffer, viewport, color-transform capability, scaling policy type and scaling function, output filtering and custom filter contract with shader resource keys (ADR-0002, ADR-0006, ADR-0026, ADR-0033, ADR-0047) | `core`, `resources` |
| `platform-awt` | Desktop implementation of `platform-api` with the JDK AWT: window and surface lifecycle, screen modes, display modes, effective-result report, `AwtSurface` capability; no rendering, input, audio or resources (ADR-0008, ADR-0033) | `platform-api`, `core`; JDK `java.desktop` only; excluded from Android builds |
| `render-awt` | AWT renderer (desktop only); CPU filters `NONE`, bilinear, `HQ2X` and `HQ3X` (with `Hqx` of `render-api`), CRT; reaches the surface through `AwtSurface` (ADR-0022, ADR-0033) | `render-api`, `platform-api`, `platform-awt` |
| `render-opengl` | OpenGL ES 2.0 and desktop OpenGL 2.1 renderer, shared code over the GL binding `Gl` that the platform gives through its `GlContext` capability, with the shading language version of its context (no GL library in the module; `platform-android` gives the OpenGL ES binding, `platform-lwjgl` the desktop one); GPU filters and shaders loaded through `resources` (ADR-0025, ADR-0114, ADR-0124) | `render-api`, `platform-api`, `resources` |
| `render-libretro` | Loader of libretro GLSL shader files and `.glslp` presets as custom output filters of passes (`LibretroShaders`, `LibretroException`): the preset keys of passes, scales, sampling, frame-count modulo, alias and parameter values, the `#pragma parameter` lines as filter parameters, every refusal naming the file and line; own parser, no GL and no library; ships no shader (ADR-0131, ADR-0135) | `render-api`, `resources` |
| `platform-lwjgl` | Desktop platform object `LwjglPlatform` over GLFW and OpenGL 2.1 through LWJGL: a window on the primary monitor with its OpenGL context, the loop on the main thread that starts it, platform events, display state, worker pool, and the `GlContext` capability with the desktop GL binding of `render-opengl`; no rendering of its own, no input of its own (the keys, mouse and focus of its window go to the input listeners, `LwjglInputListener`, read by `input-glfw`, ADR-0129), audio or resources; one platform per process (ADR-0124) | `platform-api`, `render-opengl`; LWJGL (`lwjgl`, `lwjgl-glfw`, `lwjgl-opengl` and their natives); desktop only, excluded from Android builds |
| `platform-android` | Android platform object `AndroidPlatform`: the lifecycle of the game's activity, a `GLSurfaceView` with the loop on its GL thread and the GL binding of the `GlContext` capability, platform events, display state, worker pool, log sink, the Wi-Fi multicast lock capability, and the input listener hook `AndroidInputListener` through which an input adapter receives the events of the surface (Android library module of the Gradle build under `android/`, ADR-0037; the multicast lock since network batch 7, ADR-0110; the platform object since Android batch 1, ADR-0114; the input hook since Android batch 3, ADR-0122). The Gradle projects `android/api-lint` (lint `NewApi` on the shared sources), `android/examples` (the Android examples) and `android/verification` (the DEX job) are not engine modules | `platform-api` and the `*-api` modules it implements; `platform-android` also `render-opengl` (the `GlContext` capability type, ADR-0114) |
| `resources` | Keys, provider list, opening, metadata and lifecycle of resources; media-agnostic, no decoded cache; resource exception; the loader of a strings file (ADR-0005, ADR-0007, ADR-0032, ADR-0200) | `core` |
| `resources-*` | Providers: `resources-file` (filesystem), `resources-archive` (ZIP), `resources-memory` (memory and temporary storage), `resources-android` (Android assets, `AssetProvider`, an Android library module of the Gradle build under `android/` since Android batch 2, ADR-0116); the application-stream provider (`StreamProvider`) and the class-path provider (`ClassPathProvider`, the files packaged with the classes) are in `resources` (ADR-0037, ADR-0140); `resources-android` also gives the application storage, the `FileStorageProvider` of `resources-file` over the private files folder (`ApplicationStorage`, ADR-0189, ADR-0192) | `resources`; `resources-android` also `resources-file` (the application storage, ADR-0192) |
| `audio-api` | Backend-independent audio contracts: short and long sounds, variant sets, playlists, voices, mixer groups, fades (ADR-0004, ADR-0027, ADR-0033) | `core`, `resources` |
| `audio-*` | Audio backends per output library or platform (`audio-javasound`, `audio-android`, later `audio-openal`), the software mixer they share (`audio-mixer`) and decoder modules per third-party codec (`audio-codec-ogg`; `audio-codec-sc68`, Atari ST and Amiga music on the sc68 emulator, ADR-0358; `audio-codec-adplug`, AdLib music on AdPlug, ADR-0368; `audio-codec-adlmidi`, MIDI music on an emulated OPL3 chip, ADR-0369); they own the decoded caches (ADR-0022, ADR-0033). `audio-mixer` mixes the voices of the backend SPI into one 16-bit stereo output, shared code depending on `audio-api` alone (ADR-0126). `audio-javasound` mixes with it into one Java Sound line, is desktop only and the only module using `javax.sound.sampled` (ADR-0070); `audio-android`, a Gradle module, mixes with it into one `AudioTrack` (ADR-0126). `audio-codec-ogg` decodes OGG Vorbis on desktop and Android with JOrbis, shared code, the only module using JOrbis, and depends on `audio-api` and JOrbis alone (ADR-0073, ADR-0126) | `audio-api`, `resources`; `audio-javasound` also `audio-mixer`; `audio-android` also `audio-mixer` |
| `graphics` | Pixel buffer, PNG and GIF decoders, image cache, sprites, sprite sheets, animations, color transforms (ADR-0003, ADR-0026, ADR-0033); particle emitters (ADR-0211); texture atlas pages packed by the image cache (ADR-0228); depth layers of sprites and the parallax by depth, placed by the `Projection` of `camera`, a value holder, never a `Camera` (ADR-0250, ADR-0252) | `core`, `resources`, `render-api`, `camera` |
| `graphics-*` | Optional image decoders (`graphics-imageio` on desktop, `graphics-android`) registered explicitly (ADR-0026, ADR-0033). `graphics-imageio` decodes every format of the JDK ImageIO readers with `ImageIoDecoder`, is desktop only, the only module using `javax.imageio`, and depends on `graphics` alone (ADR-0105). `graphics-android` decodes the formats of the platform `BitmapFactory` with `BitmapFactoryDecoder`, is an Android library module of the Gradle build under `android/`, and depends on `graphics` alone (ADR-0116) | `graphics` |
| `tilemap` | Tile maps: grid, tileset reference, loader contract and Tiled JSON loader, viewport rendering, auto-tiling, tile collision through the `physics` shape-query contract (ADR-0009, ADR-0028) | `core`, `resources`, `graphics`, `render-api`, `physics` |
| `camera` | Camera: view rectangle, view transform, zoom, translation, follow through a `long`-keyed lookup, smoothing, bounds, dead zone, shake (ADR-0010, ADR-0029, ADR-0034) | `core` |
| `input-api` | Devices, input codes, actions and bindings, per-step edges, players, the loader of a bindings definition file through the resources (ADR-0035, ADR-0163) | `core`, `resources` |
| `input-*` | Input adapters: `input-awt` (keyboard, mouse; desktop only), `input-glfw` (keyboard, mouse of the LWJGL platform, over its input listener hook, `GlfwInput`, desktop only, using the GLFW key tokens of `lwjgl-glfw` as compile-time constants, ADR-0129), `input-sdl` (desktop gamepads), `input-android` (touch, keys, gamepads, `AndroidInput`, an Android library module of the Gradle build under `android/`, ADR-0122) (ADR-0033, ADR-0035). `input-sdl` reads the gamepads with SDL3 through the LWJGL bindings on a thread of its own, without a window, is desktop only, uses LWJGL as `platform-lwjgl` does, and depends on `input-api`, `platform-api` (its focus listener) and LWJGL alone (ADR-0121) | `input-api`, `platform-api`; `input-awt` also `platform-awt`; `input-android` also `platform-android` (the input listener hook, ADR-0122); `input-glfw` also `platform-lwjgl` (the input listener hook, ADR-0129) |
| `ecs` | The object model: `World`, object IDs, trait registry and storage, cached queries, command buffer and flush, events, system ordering (ADR-0011, ADR-0021, ADR-0030, ADR-0034) | `core` |
| `physics` | Headless collision contracts: shapes (axis-aligned box, circle, oriented box, convex polygon of 3 to 8 vertices, the last two sharing the type `ConvexShape`), overlap tests, ray casts and sweeps, mass properties and contact manifolds, shape-query contract and a ray caster over it, uniform-grid broad phase; no rigid bodies, which are `dynamics` (ADR-0021, ADR-0028, ADR-0210, ADR-0224, ADR-0227) | `core` |
| `pathfinding` | Optional headless searches over a rectangular grid given by a passability predicate (`PathGrid`): the allocation-free breadth-first distance map (`GridDistances`) and the cheapest path of an A* search over the costs of a `CostGrid`, with four or eight moves (`GridPathFinder`, `GridPath`); owns no grid, map or object model (ADR-0141, ADR-0230) | `core` |
| `inventory` | Optional headless grid inventory: immutable item definitions, items with a count, the grid of cells with placement, automatic add and stacks (batch 1, ADR-0172); the item catalog read from its definition file through `resources`, and the colored descriptions (batch 2, ADR-0174); the sort and the listeners (batch 3, ADR-0175); pockets and equipment slots (batch 4, ADR-0176); plain data a game owns, no dependency on `ecs`; nothing in the core graph depends on it (ADR-0170) | `core`, `resources` |
| `inventory-ui` | Optional inventory interface: the layout of a panel built in code or read from its definition file, the style, and the panel that draws the background, the cells, the icons, the counts and the equipped items of an inventory and an equipment as render commands (batch 1, ADR-0177); the screen of several panels with pick and place driven by the pointer the game hands it, and its listener (batch 2, ADR-0178); the tooltip of the item under the pointer and the inspect mode (batch 3, ADR-0179); no dependency on `input-api` nor `ecs` (ADR-0171) | `inventory`, `graphics`, `render-api`, `resources`, `core` |
| `ui` | Optional interface widgets: pages of widgets driven by the `UiInput` the game fills each update, focus navigation along the axis of a page with wrap, links and the repeat of a held direction, the page stack with `back`, the listener, the theme and the drawing of the top page as render commands (batch 1, ADR-0201); no dependency on `input-api`, `ecs`, `inventory-ui` nor a platform (ADR-0198) | `graphics`, `render-api`, `resources`, `core` |
| `debug` | Optional debug overlay for the development builds of a game: frame statistics, a log console sink, the outlines of the collision shapes of the standard traits and of the rigid bodies through a camera view (ADR-0377), an optional allocation counter of the game, and the overlay that draws them with the draw calls of the backend and the heap in use as render commands on the logical frame (ADR-0215); no engine module depends on it | `core`, `render-api`, `graphics`, `ecs`, `traits`, `camera`, `dynamics` |
| `dynamics` | Optional headless rigid bodies: the `RigidBody` trait (static, kinematic or dynamic; a circle, an oriented box or a convex polygon; mass and inertia from a density, rotation, damping, friction, restitution, layer and mask), the `DynamicsSystem` at slot 3500 and its `DynamicsSettings`: integration, broad and narrow phase, sequential impulses with friction, restitution and warm starting, split position correction, the solid tiles of a `ShapeQuery` as static boxes; no core module depends on it (ADR-0221, ADR-0227) | `traits`, `ecs`, `physics`, `core` |
| `traits` | Standard traits and systems: `Transformable`, `Movable`, `Gravity`, `Jumpable`, `Collidable`, `Lifetime` (ADR-0011, ADR-0030, ADR-0034) | `ecs`, `physics`, `core` |
| `composition` | Optional ready-made scene composition: world, views (`View` = camera + viewport), tile map and its collision hand-over, background, music; camera follow adapter over the world; loop wiring of ADR-0040; nothing depends on it (ADR-0031, ADR-0048) | `runtime`, `ecs`, `traits`, `physics`, `camera`, `graphics`, `tilemap`, `audio-api`, `input-api`, `platform-api`, `render-api` |
| `network` | Optional, Phase 5: UDP, loopback and simulated-conditions transports, packet protocol, reliable-ordered and unreliable channels, server and client sessions (join by IP and name, player list and properties, kick), chat, game messages, statistics, LAN discovery; no objects; polled on the runtime thread, no thread; nothing but `multiplayer` (and `examples` and `showcase`, ADR-0272) depends on it; declared by its first batch (ADR-0038, ADR-0039, ADR-0100) | `core` |
| `multiplayer` | Optional, Phase 5: server-authoritative replication of an ECS world: schema and content hash, delta-compressed snapshots, proxies and interpolation, input frames and commands, tick alignment, prediction with replay, standard trait codecs, host helper holding the `MulticastLock` capability of the platform while it serves (ADR-0117, ADR-0130); only `examples` and `showcase` (ADR-0272) depend on it; declared by its first batch (ADR-0022, ADR-0038, ADR-0113) | `network`, `ecs`, `traits`, `dynamics` (the codec of `RigidBody`, ADR-0257), `input-api`, `platform-api`, `core` |
| `test-support` | Headless application kit: headless platform, recording render backend, manually driven loop (REQ-TEST-001, ADR-0045). Fakes and contract suites of each module are in that module's test JAR (ADR-0045) | `core`, `runtime`, `platform-api`, `render-api`, and the test JARs of `core` and `runtime`; used in `test` scope only, by modules it does not depend on |
| `edit` | Optional, headless, shared (Java 21, built by the Android verification job): edit documents over the definition files, opened from their bytes with their key, format and version, a revision and the SHA-256 hash of the canonical bytes the `JsonWriter` of `core` writes; JSON Pointers (RFC 6901) and the JSON Patch operations (RFC 6902) applied by groups with the subset of the edit documents, a refused group changing nothing; later the checks of a format, undo and redo, the journal (phase E2) and the levels (phase E5); no object model, no rendering; only `edit-live` and the editor modules depend on it (ADR-0330 decision 7, ADR-0332, ADR-0343) | `core`, `resources` |
| `edit-live` | Optional, shared (Java 21, built by the Android verification job): the in-game editor of a running game, created by the game only, in the profile it chooses: edit documents changed by groups posted to the inbox of the loop and applied at the start of a turn, never during a step, the live reloaders of the formats (particles, object definitions), the pause, one step and slow time of the simulation, the journal of the run kept in the writable storage of the game; later the selection, the inspector drawn with `ui` (phase E2), the levels (phase E5), the session of the desktop editor (phase E6) and the player profile (phase E7); no engine module depends on it (ADR-0330 decision 7, ADR-0335, ADR-0349) | `edit`, `runtime`, `ecs`, `traits`, `camera`, `graphics`, `render-api`, `ui`, `level`, `network`, `core`, `resources` (phase E2 uses `edit`, `ecs`, `camera`, `graphics`, `render-api`, `ui`, `core` and `resources`; `level` comes with phase E5, `network` with phase E6) |
| `editor` | Desktop only, headless (Java 25, excluded from the Android build): the editor registry filled by the `EditorExtension`s of a launcher (formats with their reader and schema, trait factories, resource roots, actions and tile counts of the game), and the command line `schema` (the JSON Schemas of the formats and traits) and `validate` (every data file checked by the engine reader of its format); the workspace, the inspector model, the views of the engine and the particle preview of the desktop editor (ADR-0361 to ADR-0366), the sheet preview (ADR-0371) and the object preview (ADR-0373); later the document types and the agent server; no engine module depends on it (ADR-0330, ADR-0334, ADR-0337, ADR-0341) | `core`, `resources`, `resources-file`, `edit` (the edit formats of the registry and the journal format, edit-documents batch 4), `ecs`, `traits`, `dynamics`, `graphics`, `inventory`, `inventory-ui`, `input-api`, `tilemap`, `render-api`, `graphics-imageio` (the engine modules whose formats and traits it registers, the last two to read the images of the sprite sheets headless, ADR-0342; a later batch adds the public engine APIs it uses), `runtime` (the loop of a view of the engine, ADR-0364), `edit-live` (the `ParticleReloader` of the particle preview, ADR-0366), `camera` (the camera of the object preview, ADR-0373), `debug` (the debug drawing of the shapes of the object preview, ADR-0373); no user interface toolkit |
| `editor-swing` | Desktop only (Java 25, excluded from the Android build): the Swing and FlatLaf application of the desktop editor over the headless logic of `editor`, its components only: the window (the file tree, the tabs of the documents, the problems, the menus and keys, the light and dark themes of FlatLaf, the editor's own state in a per-user folder) and its launcher, which runs a command of the command line when given one and opens the window otherwise, and takes the Swing components of the inspectors a game registers (ADR-0334, ADR-0363, ADR-0367); the views of the engine: a platform giving the `AwtSurface` of `platform-awt` over a canvas never shown, the view component and the timer of the views on the Swing event thread (ADR-0364); the inspector components generated from the schemas (ADR-0365); the particle tab, a view running an emitter beside its inspector (ADR-0366); later the specialized editors of phase E4; no engine module depends on it, `examples` and `showcase-editor` use it for the window launchers of games | `editor`, `platform-awt`, `render-awt`, `input-awt`, `audio-javasound` (the views of the engine, desktop-editor batch 5 on), FlatLaf (`com.formdev:flatlaf`, [`../dependencies.md`](../dependencies.md)); no docking library (ADR-0363) |
| `examples` | Minimal and demonstration applications (desktop only), headless first, compiled and run by the build (REQ-DOC-001) | Public APIs only; never depended upon |
| `showcase` | Complete small games built on the public APIs, compiled, tested headless and playable on the desktop: Neon Rally (ADR-0104), Pearl Puff (ADR-0112), Fox Hop (ADR-0133), Star Moth (ADR-0148), Grim Hollow (ADR-0183) and Bog and Bone (ADR-0272), with the helpers they share in the root package; on the AWT platform by default or, by the launch argument `--lwjgl`, on the LWJGL platform with gamepads (ADR-0138), the CRT setting on both (ADR-0143); never depended upon but by `showcase-editor` (ADR-0342) | `core`, `runtime`, `resources`, `render-api`, `platform-api`, `graphics`, `input-api`, `audio-api`, `ecs`, `traits`, `camera`, `tilemap`, `dynamics` (the rigid bodies of the toppling stretch of Fox Hop, ADR-0266), `pathfinding`, `inventory`, `inventory-ui` (ADR-0183), `ui` (the menus of the six games, ADR-0225), `composition` (ADR-0153), `platform-awt`, `render-awt`, `input-awt`, `audio-javasound`, `audio-codec-ogg`, `platform-lwjgl`, `render-opengl`, `input-glfw`, `input-sdl` (ADR-0138), `resources-file` (the per-user storage of the settings, ADR-0193), `debug` (the overlay of the Fox Hop development build, a desktop source the Android build leaves out, ADR-0215), `edit-live` (the in-game editor of the Fox Hop development build, desktop sources the Android build leaves out until batch 7 of [`../features/in-game-editor.md`](../features/in-game-editor.md), ADR-0335), `network` and `multiplayer` (the network play of Bog and Bone, ADR-0272, ADR-0288); it also holds the depth demo Moonlit Colonnade, one scene on `composition`, `camera`, `graphics`, `ecs` and `traits` (ADR-0304) |
| `showcase-editor` | Desktop only (Java 25, excluded from the Android build): the editor launchers of the six showcase games, one `EditorExtension` and `main` per game giving the editor its resource root, its actions and the tile counts of its auto-tiling rules, the `main` opening the desktop editor window on the data of the game or running a command of the command line (`SwingLauncher`), and the tests, headless, that validate every data file of `showcase` with them; the only module that depends on `showcase`, nothing depends on it (ADR-0342, ADR-0367) | `showcase`, `editor`, `editor-swing`, `edit`, `core`, `resources`, `render-api`, `input-api` |

## Root packages

Each module has one root package under `com.b3dgs.lionengine` (`core` is the root itself; an implementation module is a child of its API, for example `platform-awt` → `com.b3dgs.lionengine.platform.awt`). The full table is in section 3 of [`interfaces.md`](interfaces.md) (which completes the one of [ADR-0037](../decisions/0037-package-tree-per-module-callbacks-and-canonical-names.md)); `network` uses `com.b3dgs.lionengine.network` ([ADR-0038](../decisions/0038-network-model-server-authority-snapshots-prediction.md)). The public types and cross-module contracts of each module are listed in [`interfaces.md`](interfaces.md). `radial-encapsulation-maven-plugin` runs per module with `basePackage` set to that root; dependencies between modules are governed by the table above and enforced by the Maven dependency graph.

## Dependency direction

```mermaid
flowchart BT
  core[core]
  runtime[runtime] --> core
  res[resources] --> core
  rapi[render-api] --> res
  libretro[render-libretro] --> rapi
  papi[platform-api] --> rapi
  iapi[input-api] --> core
  iapi --> res
  ecs[ecs] --> core
  physics[physics] --> core
  pathfinding[pathfinding] --> core
  inventory["inventory (optional)"] --> core
  inventory --> res
  inventoryui["inventory-ui (optional)"] --> inventory
  inventoryui --> graphics
  ui["ui (optional)"] --> graphics
  debug["debug (optional)"] --> graphics
  debug --> traits
  debug --> camera
  debug --> dynamics
  dynamics["dynamics (optional)"] --> traits
  dynamics --> ecs
  dynamics --> physics
  camera[camera] --> core
  aapi[audio-api] --> res
  graphics[graphics] --> res
  graphics --> rapi
  graphics --> camera
  tilemap[tilemap] --> graphics
  tilemap --> physics
  tilemap --> res
  tilemap --> rapi
  traits[traits] --> ecs
  traits --> physics
  composition["composition (optional)"] --> runtime
  composition --> ecs
  composition --> camera
  composition --> tilemap
  composition --> aapi
  composition --> graphics
  composition --> traits
  composition --> iapi
  composition --> papi
  network["network (optional)"] --> core
  multiplayer["multiplayer (optional)"] --> network
  multiplayer --> traits
  multiplayer --> ecs
  multiplayer --> iapi
  multiplayer --> papi
  multiplayer --> dynamics
  edit["edit (optional)"] --> res
  editlive["edit-live (optional)"] --> edit
  editlive --> ui
  editlive --> ecs
  editor["editor (desktop)"] --> inventoryui
  editor --> dynamics
  editor --> edit
  editor --> graphics
  editor --> editlive
  editorswing["editor-swing (desktop)"] --> editor
```

Implementation modules point to the API they implement: `platform-awt`, `platform-lwjgl` and `platform-android` → `platform-api`; `render-awt` and `render-opengl` → `render-api` (and `render-awt` → `platform-awt`; `platform-android` and `platform-lwjgl` → `render-opengl`, whose capability they implement, ADR-0114, ADR-0124; `platform-lwjgl` → LWJGL); `audio-*` → `audio-api` (and `audio-javasound`, `audio-android` → `audio-mixer`, ADR-0126); `resources-*` → `resources` (and `resources-android` → `resources-file`, whose writable provider its application storage gives, ADR-0189, ADR-0192); `input-*` → `input-api` and `platform-api` (and `input-awt` → `platform-awt`; `input-android` → `platform-android`, whose surface hook it uses, ADR-0122; `input-glfw` → `platform-lwjgl`, whose input listener hook it uses, and `lwjgl-glfw` for its key tokens, ADR-0129; `input-sdl` → LWJGL, ADR-0121); `graphics-*` → `graphics`; `render-libretro` → `render-api` and `resources`, a loader beside the backends, used by the game with any of them (ADR-0135). `network` → `core`; `multiplayer` → `network`, `ecs`, `traits`, `dynamics` (the codec of `RigidBody`, ADR-0257), `input-api` and `platform-api` (the `MulticastLock` capability of `Host`, ADR-0117, ADR-0130). `dynamics` → `traits`, `ecs`, `physics` and `core` (ADR-0221). `examples` may use every public API; `test-support` is test scope only.

Test scope follows the same direction (ADR-0045): a module depends in test scope only on the test JARs of modules it already depends on, and on `test-support` when `test-support` does not depend on it.

The diagram shows the direct dependencies between the domain modules of the table; for readability it leaves out the edges to `core` that another arrow already implies, the edges of `editor` to `resources-file`, `inventory`, `traits`, `ecs`, `runtime`, `camera` and `debug` (its row lists them), the edges of `edit-live` to `camera`, `graphics`, `render-api` and `resources` (its row lists them), `render-libretro` → `resources`, and `composition` → `physics` and `render-api`. Producers on other threads (platform, input, audio, loaders, workers) reach the runtime thread through the `core` inbox and loop contracts, never through `runtime` (ADR-0040).

Arrows always point from the dependent module to its dependency. A cycle, or an arrow from `core` or an `*-api` module to an implementation module, is a violation (REQ-CORE-005). No module depends on `examples` or `showcase` but `showcase-editor`, which holds the editor launchers of the showcase games and on which nothing depends ([ADR-0342](../decisions/0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md)), only `examples` and `showcase` depend on `composition` (ADR-0153), only `examples` and `showcase` (the network play of Bog and Bone, [ADR-0272](../decisions/0272-bog-and-bone-the-real-time-strategy-showcase-and-its-engine-changes.md)) depend on `multiplayer`, and only `multiplayer`, `showcase` and, from phase E6, `edit-live` ([ADR-0330](../decisions/0330-engine-editor-scope-and-organization.md) decision 7) (besides `examples`, which may use every module) depend on `network`. No engine module depends on `edit-live`, `editor` or `editor-swing`, and only `edit-live` and the editor modules (besides `examples`) depend on `edit` (see "Planned modules of the editor" below).

## Planned modules of the editor

Accepted by [ADR-0330](../decisions/0330-engine-editor-scope-and-organization.md) decision 7 (owner, 2026-12-10). `editor` exists: its first batch ([`../features/editor-command-line.md`](../features/editor-command-line.md), [ADR-0341](../decisions/0341-command-line-of-the-editor-schema-export-and-validate.md)) declared it and moved its row into the table above, and `edit` exists too: batch 1 of [`../features/edit-documents.md`](../features/edit-documents.md) ([ADR-0343](../decisions/0343-edit-module-json-pointers-operations-and-the-edit-document.md)) declared it the same way, and batch 4 of [`../features/in-game-editor.md`](../features/in-game-editor.md) ([ADR-0349](../decisions/0349-edit-live-module-and-changes-between-steps.md)) declared `edit-live`, and batch 4 of [`../features/desktop-editor.md`](../features/desktop-editor.md) ([ADR-0363](../decisions/0363-editor-swing-module-and-the-shell-of-the-desktop-editor.md)) declared `editor-swing`. `level` is not declared yet: no POM, no folder, no row in the table above. Each is declared by its first batch through flow B of [`../change-process.md`](../change-process.md), which moves its row into the table above (so that `scripts/check-modules.py` checks it) and adds it to the diagram. Phases: [`../roadmap.md`](../roadmap.md), "Editor phases E0 to E7"; feature pages: [`../features/editor.md`](../features/editor.md).

| Planned module | Kind | Responsibility | Allowed dependencies |
|---|---|---|---|
| `level` | shared, optional | The engine-native level format `lionengine.level`: its model, loader and writer; gives tile maps and data records of its objects, creates no object ([ADR-0333](../decisions/0333-engine-native-level-format.md)) | `core`, `resources`, `tilemap` |

Rules that hold for `editor`, `editor-swing`, `edit` and `edit-live` now and for `level` once it is declared (ADR-0330 decisions 7 and 9): no engine module depends on `edit-live`, `editor` or `editor-swing`; only `edit-live` and the editor modules depend on `edit`; `edit-live` joins `multiplayer` as a dependent of `network`; the editor modules use only public engine APIs, which `scripts/check-modules.py` checks. `level`, `edit` and `edit-live` are shared code at the Java 21 level and pass the Android verification job; `editor` and `editor-swing` may use Java 25 and are excluded from the Android build ([ADR-0044](../decisions/0044-java-21-shared-level-and-api-21-constraints.md)). The diagram above shows only declared modules; planned edges (`editor`, `edit` and `edit-live` declared, the planned edges to them drawn):

```mermaid
flowchart BT
  level["level (planned)"] --> tilemap[tilemap]
  edit["edit"] --> res[resources]
  editlive["edit-live"] --> edit
  editlive --> level
  editlive --> ui[ui]
  editlive --> traits[traits]
  editlive --> network[network]
  editor["editor (desktop)"] --> editlive
  editorswing["editor-swing (desktop)"] --> editor
  editorswing --> renderawt[render-awt]
```

The `editor` → `edit-live` edge is the `ParticleReloader` of the particle preview ([ADR-0366](../decisions/0366-particle-editor-of-the-desktop-editor.md)); the other edges of `edit-live` (`runtime`, `ecs`, `camera`, `graphics`, `render-api`, `core`, `resources`) and of `editor-swing` (`platform-awt`, `input-awt`, `audio-javasound`, FlatLaf) are left out for readability, as are the edges of `examples` and `showcase-editor` to `editor-swing`, their window launchers ([ADR-0367](../decisions/0367-game-launchers-open-the-desktop-editor-window.md)).

## Splitting principles

- A module must have a coherent responsibility and a limited public API.
- Do not automatically create one module per class or per tiny feature.
- Separate API and implementation when several plausible implementations exist or when there is a real platform boundary.
- Do not artificially split a concept if it adds complexity without isolation or testing benefit.
- Adding, renaming, splitting or merging a module follows flow B of [`../change-process.md`](../change-process.md) and needs an ADR.

## Open points

None. The build-skeleton batch declares these modules with their root packages, profiles and commands ([`../features/build-skeleton.md`](../features/build-skeleton.md), ADR-0042) and runs the Android verification job (ADR-0044); the contract-skeleton batch then declares the cross-module contracts listed in [`interfaces.md`](interfaces.md) ([`../features/contract-skeleton.md`](../features/contract-skeleton.md), ADR-0049).

## Declared modules without code yet

Declared by the build skeleton and part of the validated module list, but holding only their `package-info.java`, no class and no test (state on 2026-12-01). A reader or a review must not take them for implemented:

| Module | Planned content | Where it is scheduled |
|---|---|---|
| composition | `View`, camera follow adapter, ready-made scene content, audio pause on background and foreground (ADR-0031, ADR-0048, ADR-0117, ADR-0146) | Phase 3, [`../features/composition.md`](../features/composition.md) |

Update this table in the pull request that adds the first class of a module.

