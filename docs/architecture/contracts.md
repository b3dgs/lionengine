# Cross-cutting contracts

**Status: VALIDATED — the contracts that cross modules (ADR-0001 to ADR-0049): who calls whom, in which order, on which thread, and who owns and releases a resource. The rules, default values, limits and refusals of one feature are on its page of [`../features/`](../features/README.md), named at the end of each section. Java signatures follow [`../conventions.md`](../conventions.md); the per-module list of types and seams is [`interfaces.md`](interfaces.md).**

Each public contract must specify: responsibility, invariants, lifecycle, calling thread, units, errors, data ownership, behavior when a capability is absent, and compatibility (including Android/DEX). A plain-language summary with diagrams is in [`../how-the-engine-works.md`](../how-the-engine-works.md).

## Threads and events (ADR-0018, ADR-0031, ADR-0040)

- One **runtime thread** owns the loop, the update phase, the world, cameras, animations, caches and, by default, the render phase. Every public type documents its thread; the default is "not thread-safe, owned by the runtime thread". The platform runs the loop on the thread it requires (AWT: a dedicated thread with active rendering; LWJGL: the main thread that starts it; Android: the GL thread).
- The shared modules start one thread only, the decoder of the streamed sounds, while one plays (ADR-0473). A platform, an audio backend and an input adapter start only the threads their Javadoc documents (the workers, the mixing thread, the gamepad thread of SDL): these never touch the state of the game (ADR-0155).
- Thread-safe entry points only enqueue: the platform **inbox**, pause, resume, stop, time-scale and lag-drop requests, asynchronous-load completion, audio callbacks.
- **Inbox:** FIFO and bounded, delivered on the runtime thread at the start of an iteration, before the update steps. Posting never blocks beyond a short lock; an overflowing event is rejected, counted and reported, and its producer decides what to do about it: the platform posts a refused resize, background or foreground again, an input device releases what it holds, a loading worker tries again. The control requests are atomic fields, not inbox entries. The loop closes its inbox when it stops or fails, and `GameWiring.close()` does when the loop had no last iteration: the inbox then refuses every event, and each accepted event that waits is discarded once (`InboxEvent.discard`), on the thread that closes; an accepted event ends by its delivery or by its discard, never both (ADR-0533).
- **Where they live (ADR-0040):** `Inbox`, `InboxEvent` (implemented by the producer), `AsyncHandle<T>`, `LoadGroup`, `WorkerPool`, `LoopControl` and `LoopDriver` (one iteration on the calling thread) are `core` contracts. `GameLoop` (`runtime`) implements `LoopDriver` and owns the inbox; the platform runs the `LoopDriver` and provides the `WorkerPool`. The application or `composition` hands the inbox and the worker pool to the producers and wires the loop callbacks: per step, advance the input states then update the scenes; per iteration, render the scenes then present the command buffer.
- **Internal events** (ECS, tile changed, collision) are synchronous in the update phase. Listeners run on the runtime thread; registration during a dispatch takes effect after it; no allocation per event; a listener exception follows fail-fast.

Details: [`features/game-loop.md`](../features/game-loop.md).

## Frontend, platform and rendering

### Platform lifecycle (ADR-0031, ADR-0040)

- The application, or a launcher for it, creates the platform object, configures it (logical frame size, initial display request), registers its modules explicitly (ADR-0020), attaches the render backend (ADR-0046) and starts it with the loop's `LoopDriver` and inbox (ADR-0040).
- Surface resize, focus change, background and foreground, close request, context loss and recovery are inbox events, told to their listeners on the runtime thread. Background pauses the loop and foreground resumes it before their listeners are told; a close request stops the loop unless a close listener vetoes it; a resize never changes the logical frame; context loss is recovered by the render backend, from the pixels it keeps (ADR-0019, ADR-0047).
- Capabilities are found by a typed lookup on the platform object, `null` when unsupported (ADR-0020, ADR-0037). They are also the seams between a platform and the modules that need its surface:

| Platform | Loop | Given to the renderer | Given to the input adapter |
|---|---|---|---|
| `platform-awt` (JDK AWT only, desktop, ADR-0008) | thread of its own | `AwtSurface`, for `render-awt` | `AwtSurface`, for `input-awt` |
| `platform-lwjgl` (GLFW and OpenGL 2.1, desktop, ADR-0124) | main thread, the context current on it | `GlContext`, for `render-opengl` | `LwjglInputListener`, for `input-glfw`, called on the loop thread (ADR-0129) |
| `platform-android` (OpenGL ES 2.0, observes the activity of the game, ADR-0114) | GL thread | `GlContext`, for `render-opengl` | `AndroidInputListener`, for `input-android` |
| `platform-ios` (OpenGL ES 2.0 in a view, ADR-0543) | main thread | `GlContext`, for `render-opengl` | `IosInputListener`, for `input-ios` |
| `platform-web` (WebGL in a canvas, ADR-0545) | thread that starts it, which waits for each frame of the browser | `GlContext`, for `render-opengl` | `WebInputListener`, for `input-web` |

- `GlContext` gives the GL binding and the generation of the context: the renderer makes its GL objects again when the generation changes. No Android, iOS, browser or GL library type appears in `render-opengl`.
- What no window toolkit changes is shared by every platform: `AbstractPlatform`, `DisplayState`, `PlatformEvents` and `FramePacer` of `platform-api`, for the authors of a platform (ADR-0459).

Details: [`features/platform-and-rendering.md`](../features/platform-and-rendering.md), [`features/platform-lwjgl.md`](../features/platform-lwjgl.md), [`features/android-frontend.md`](../features/android-frontend.md).

### Coordinate spaces (ADR-0013, ADR-0014)

| Space | Unit | Origin and axes | Owner |
|---|---|---|---|
| World | meters (`double`) | `(0, 0)`, X right, Y up | simulation (`ecs`, `traits`, `physics`, tile collision) |
| Tile | `int` tile indices | bottom-left cell, Y up (loaders flip top-down files) | `tilemap` |
| Logical frame (screen) | pixels | top-left, Y down | rendering, sprites, tile rendering, pointer input |
| Output surface | device pixels | top-left, Y down | platform (presentation geometry, ADR-0046) and render backend, after scaling and filters |

The camera alone converts world to logical-frame pixels, by the view transform of [`features/camera.md`](../features/camera.md) (ADR-0034). The scaling policy alone maps the logical frame to the output surface (ADR-0006); the platform publishes the result as the presentation geometry, which render backends present with and input adapters invert (ADR-0046). `float` appears only at the render boundary.

### Render commands (ADR-0026, ADR-0033)

- Rendering code never draws directly: it writes entries into a preallocated command buffer of `render-api`, which the render backend reads in `present`, by ascending layer then submission order, and never changes. No allocation per frame.
- A scene with several views sets one **viewport** per view, which clips, offsets, zooms and turns the commands after it (ADR-0031, ADR-0557); a backend draws an entry and a light at the placed position and rotation that `RenderCommand` and `RenderStage` give. Every backend clips an entry or a stage by the four bounds `RenderCommand` and `RenderStage` give for the size of the target drawn on (ADR-0460), and applies the per-frame tint and alpha of an entry (ADR-0479); other color effects are baked on the CPU and cached by `graphics` (ADR-0056).
- Textures are created through the `render-api` texture contract from packed `int` ARGB pixels with straight alpha, the array shared read-only: the backend may keep it as its context-loss copy, and the `graphics` cache releases the texture with its source (ADR-0047).
- GPU upload happens on the render thread, at first use or at an explicit prepare call, never on a worker (ADR-0026).

Details: [`features/platform-and-rendering.md`](../features/platform-and-rendering.md), [`features/sprite.md`](../features/sprite.md).

### Display modes, resolution and output filtering (ADR-0002, ADR-0006, ADR-0025, ADR-0033)

Capability-based best-effort negotiation: the game requests, the platform applies what it can and reports what it actually applied, so game code is identical everywhere. A missing capability never throws.

- **Ownership (ADR-0046):** the platform owns the display state. Its configuration and display request carry the `render-api` scaling policy and filter chain (`platform-api` depends on `render-api`); the attached render backend tells which filters it implements; one effective result reports every field. At the frame boundary of each change the platform recomputes the presentation geometry: the surface rectangle, in device pixels, where the logical frame is presented, and the scale on each axis.
- **Order:** a request never blocks and applies at the next frame boundary; its result is then readable as the current state and told to the `DisplayListener`s through the inbox (ADR-0060). A change never alters the simulation state nor the world units.
- **Filters:** the chain runs from the logical frame to the output surface only. A filter of the game is registered on the render backend, by the rules every backend shares in `FilterRegistry` (ADR-0460); its shaders are read through `resources` (`render-api` depends on `resources`, ADR-0047). The backend skips what it cannot run and the platform reports it.
- No AWT, OpenGL or Android type in these contracts. Settings persistence is the game's job. The default monitor is used and sizes are in device pixels; the contracts assume neither one monitor nor scale 1.0 (ADR-0043).

Details, with the fallback orders, the reasons, the scaling policies and each filter: [`features/display-modes.md`](../features/display-modes.md), [`features/output-filtering.md`](../features/output-filtering.md).

## Unit conventions

The world uses `(x, y)` in meters, `double`. Durations are in seconds. Speeds are in `m/s`, accelerations in `m/s²`. Angles are degrees, counter-clockwise positive, `0°` along `+X`; absolute angles in `[0, 360)`, signed differences in `(-180, 180]`, normalized only by explicit helpers (ADR-0013, ADR-0014, ADR-0016). Any API that converts to pixels belongs to the presentation boundary and states the conversion factor.

A time value is never expressed sometimes in milliseconds and sometimes in seconds; parameter names carry the unit when the Java type does not.

## Game loop (ADR-0017, ADR-0031)

- The step is fixed and never changes; the time scale multiplies the elapsed time only. A machine that is too slow draws fewer frames, never fewer updates below the lag cap.
- The render receives `alpha`, in `[0, 1)`, and the unscaled real delta, for presentation-only state. Interpolation is the default presentation, extrapolation is opt-in; both are presentation-only and never fed back into the simulation.
- **One iteration:** read control requests → deliver the inbox (input, platform events, load completions) → run zero or more fixed steps (each: the active scene's update, which runs the world — systems by slot, then the flush — and then its cameras, which sample their targets) → render once with `alpha` and the unscaled delta.
- Fail-fast: an exception in update or render stops the loop in a failed state and reaches the owner. Stop is honored at a frame boundary and is idempotent.

Details, with the rates, the lag cap, the snapping, the pause and the time scale: [`features/game-loop.md`](../features/game-loop.md).

## Scenes (ADR-0021, ADR-0031, ADR-0036)

- A scene is a lifecycle contract in `runtime`: `enter`, `update`, `render`, `exit`; `exit` is called exactly once for each `enter`, also when that `enter` threw, and releases what was acquired (ADR-0458). It knows nothing of world, camera, graphics or audio; the game, or the optional `composition` module (`WorldScene`, `GameWiring`, ADR-0151), composes its content.
- The scene manager receives scene instances and changes its stack at a frame boundary only, the previous scene exited before the next is entered. Only the top scene updates, every stacked scene renders bottom to top (ADR-0059). A scene flow drives the scene manager of the game, given to it at the start (ADR-0458).
- **Launch (ADR-0487).** A launcher creates the platform and its renderer, the `GameWiring`, the built-in device, the saves, the gamepads (none when the options refuse them, ADR-0536) and the audio backend, in this order on the desktop, then calls the `GameFactory` of the game on the same thread and starts the platform with the scene it returns; on Android, on iOS and in a browser the gamepads come with the device. The game owns what it loads, the launcher what it created.
- **Close (ADR-0487),** also after a failure of the factory or of the loop: every scene is left, the short sounds of `GameContext.getAudio()` stop, the tasks of `GameContext.onClose` run, the last added first, then the launcher closes the audio backend, which ends the long sounds, and the gamepads. On Android this runs at each `onDestroy`, the loop ended by the platform.

Details: [`features/scenes.md`](../features/scenes.md) (the stack, the flow, its triggers and its refusals), [`features/composition.md`](../features/composition.md) (the launch options, the wiring, the ready-made scene).

## Resources (ADR-0005, ADR-0007, ADR-0019, ADR-0032)

- A resource is identified by a normalized logical key, whatever its origin, and never assumed to be a `File`. The application configures the ordered **providers** of `resources` (`resources-android` for the Android assets); they are thread-safe for reading. An opened stream belongs to the caller, who closes it.
- Errors: missing or inaccessible content raises the one unchecked resource exception of `resources`, with the key and its reason; invalid format and corruption are decoding errors of the consuming module.
- **Writing:** only a provider declared writable writes, lists and deletes, a content replaced whole when its stream is closed. `SaveStore` works in bytes over one of them and `SavedDocument` (`composition`) holds a file as a value; every write runs on the runtime thread.
- **Consuming modules** (`graphics`, audio, `tilemap`, render backends for shaders) keep their own decoded caches; `resources` is media-agnostic. A cache keys on (resource key, module discriminator), counts its references and evicts nothing by itself; decoded data is immutable. Release is owned by the consuming module and idempotent. The thread of the first operation owns a cache, another thread is refused (`ThreadConfinement`, ADR-0055).
- **Loading:** synchronous by default. An opt-in asynchronous request returns a handle completed through the inbox: the workers only read and decode, the cache is changed on the runtime thread at the delivery. The result of a cancelled load goes to the `AsyncDiscard` of the request, which frees what is not Java memory (ADR-0473), and so does a result not delivered when the loop ends: no completion starts after the close of the inbox, and a worker that ends later discards its result itself (ADR-0533). Reloading only for context loss and as an explicit development reload at a frame boundary.

Details: [`features/resources.md`](../features/resources.md) (keys, providers, caches), [`features/save-data.md`](../features/save-data.md) (writable providers, saves), [`features/game-loop.md`](../features/game-loop.md) (asynchronous loads).

## Definition files and registry (ADR-0020, ADR-0028, ADR-0032)

- Every definition file is standard JSON read by the strict reader of `core`, declares `"format"` and `"version"`, and uses lower camel case field names, colors as `"#RRGGBB"` or `"#AARRGGBB"`, durations in seconds, angles in degrees and image positions in pixels. An unread field is an error except `"comment"`. Errors carry the key, line, column and JSON path.
- An engine file is read strictly; only a file of the player is read leniently, member by member (ADR-0481).
- Data-driven types are created through an explicit registry instance of ids `namespace:name` (engine namespace `lionengine`) and factories registered at startup; factories read a typed configuration. No reflection, `ServiceLoader` or class scanning.

Details: [`features/core-foundation.md`](../features/core-foundation.md) (the reader and its limits, the registry), [`features/parameter-schemas.md`](../features/parameter-schemas.md) (the schemas, the lenient reading, the writing).

## Audio (ADR-0004, ADR-0022, ADR-0027, ADR-0033)

- **Layers:** `Audio` and the handles of `audio-api` own the choices (voices and priorities, groups, variants, playlists); a backend per output library or platform (`audio-javasound`, `audio-android`) behind the `AudioBackend` SPI knows `int` voices and their effective gain only, and mixes with the shared `audio-mixer` (ADR-0126); a codec library is only in its `audio-codec-*` module, given by the game as an `AudioStreamDecoder` of the one `AudioDecoders` shared by the short-sound cache and the long-sound loader (ADR-0464). No platform or audio library type in `audio-api`; durations and positions in seconds, sample rate in Hz.
- **Threads:** the game calls `Audio` and its handles on the runtime thread. The backend mixes on a thread of its own and pulls the streams from it; the decoder thread of the loader fills their buffers, and `PcmStream.read` never waits for it (ADR-0473). A stream is never read once `stop`, `pause`, `pauseOutput` or `close` returns (ADR-0160).
- **Ends:** the end of a voice, of a fade and the failure of a stream are posted to the inbox and told on the runtime thread, where a playlist then advances. A stream that throws ends its voice, never the mixing (ADR-0072).
- **Ownership:** short sounds are shared by a reference-counted cache, long sounds are not shared; each handle is released by the code that asked for it, never by a variant set, a playlist or a group. A stream buffer closes its `PcmSource`, a decoder never closes the stream it is given. The launcher closes the backend.
- **Background:** the master pause holds the output independently of the pause of each voice; `BackgroundAudioPause` (`composition`) sets it from the platform lifecycle.
- A machine without a sound device gets a `SilentAudioBackend`, never `null` (ADR-0464).

Details: [`features/audio-short-and-long-sounds.md`](../features/audio-short-and-long-sounds.md), [`features/audio-pan-pitch-and-filters.md`](../features/audio-pan-pitch-and-filters.md), [`features/audio-codec-sc68.md`](../features/audio-codec-sc68.md), [`features/audio-codec-adplug.md`](../features/audio-codec-adplug.md), [`features/audio-codec-adlmidi.md`](../features/audio-codec-adlmidi.md).

## Images, sprites and animations (ADR-0003, ADR-0026, ADR-0033)

- A shared immutable **source** (image and region, held by the reference-counted cache of `graphics`) is separate from a lightweight mutable **sprite instance**, changed in the update phase only. A sprite owns no image and never bakes; a position computed for the frame is given to its render, which never changes it.
- An image releases its texture with its last handle. A sheet group is reference-counted through its handles, each released by its acquirer (normally the scene, and the tile map for its tileset), the last release freeing every image together. Context loss is recovered by the texture store from the pixel arrays it keeps, without the cache (ADR-0047), or from the file of an image whose pixels the game asked to drop (ADR-0641).
- The PNG and GIF decoders are pure Java and registered by default; other formats come from optional decoder modules (`graphics-imageio`, `graphics-android`) registered explicitly.
- The tint and the alpha of a color transform are applied per frame by every render backend (ADR-0479), its other parts are baked once by the cache into a shared variant (ADR-0056).
- Animation time advances with the simulation step only; rendering only reads (REQ-LOOP-006).
- The scenery of a level (backgrounds, parallax, perspective and depth layers, line scroll, waters, themes) is in the optional module `scenery`, over `graphics`, which does not know the camera; a layer in depth takes the `Projection` of `camera`, never a `Camera` (ADR-0483).

Details: [`features/sprite-sheet.md`](../features/sprite-sheet.md), [`features/sprite.md`](../features/sprite.md), [`features/animated-sprite.md`](../features/animated-sprite.md), [`features/background-file.md`](../features/background-file.md).

## Tile map (ADR-0009, ADR-0028, ADR-0032, ADR-0086, ADR-0087, ADR-0088, ADR-0089, ADR-0090, ADR-0462)

- A `TileMap` is one layer of cells over a `Tileset` it owns, and holds its own handle on the sheet group of its images; the scene that loaded or created a map closes it, which releases the handle. The maps of a level and the names of their layers are a `MapLayers`, the same type for a Tiled level, an LDtk level and a level file (ADR-0475).
- The loaders have no common interface: LDtk needs the name of a level, a level file its model (ADR-0462). Each checks the whole content, and decodes every new image, before a sheet enters the group of the caller: a failed load leaves the group unchanged, but for a `LevelPreload`, which makes one sheet per step (ADR-0499).
- **Rendering** reads the map through a rectangle in pixels of the map, given by the reader of the camera, and writes commands positioned relative to the viewport of the buffer.
- **Changes** happen in the update phase, are followed at once by the drawing and the collision, and are told synchronously to the `TileChangedListener`s, which cannot change the map.
- **Collision:** `TileMap` implements `TileShapes` of `physics` (solid shapes, platforms, slopes and sided cells in one contract, ADR-0463), with a placement in the world in meters. `CollisionSystem` of `traits` reads the tiles through this contract only: `tilemap` depends on neither `ecs` nor `traits`.
- A `Level` (`level`) is immutable, so that a worker reads and checks it; its maps are created, used and closed on the runtime thread. A level may be placed at a `LevelOffset` of the world: the maps, the objects, the progress and the debug drawing take the same one (ADR-0467).

Details: [`features/tile-map.md`](../features/tile-map.md), [`features/tile-map-extensions.md`](../features/tile-map-extensions.md), [`features/tile-sides-and-steep-slopes.md`](../features/tile-sides-and-steep-slopes.md), [`features/level-format.md`](../features/level-format.md), [`features/level-streaming.md`](../features/level-streaming.md).

## Camera (ADR-0010, ADR-0029, ADR-0034)

- Headless `camera` module on `core` only; no singleton, one camera per view; its state changes in the update phase only.
- **Order of a step:** `Camera.capture()`, the update of the world with its flush, then `Camera.update(stepSeconds)`, which samples the followed target (ADR-0091, ADR-0092).
- **Reading a frame:** the code that draws keeps a `CameraView` and samples it once at the start of the frame; its values stay those of the sample until the next one, so who receives it reads it during the call and does not keep it. Rendering receives this reader or its pixel rectangle, never a `Camera` (ADR-0484).
- **Follow:** the camera knows no world. `FollowLookup`, keyed by a primitive `long` (the ECS object ID), writes the center of the object into the array of the camera, or tells it is absent, which stops the follow safely; the adapter over a world is `WorldFollowLookup` of `composition` (ADR-0150).
- The shake is drawn only: the position never includes it, nor do the picking conversions.

Details, with the zoom, the follow, the bounds and the shake: [`features/camera.md`](../features/camera.md).

## Objects and traits (ADR-0011, ADR-0021, ADR-0030, ADR-0034)

The ECS is the single object model: a `World` (module `ecs`) owns objects, traits, queries, systems, the flush and a seeded random source. Traits attach to ECS objects only. Collision shapes, overlap tests, the shape-query contracts and the broad phase live in `physics`, without any ECS type. Several worlds may coexist; none is a singleton.

- **Object:** a packed `long` ID; `0` (`World.NO_OBJECT`) is the one value for "no object" in every module (ADR-0463). An ID is never reused; the liveness check never throws.
- **Trait:** data only, pooled by the world: an instance is reset at its removal, so a reference to it is not kept.
- **Structural changes** are recorded and applied at one flush per step, at the end, after all systems and before rendering; an explicit flush is allowed outside the loop. The queries change at the flush only.
- **Events** are synchronous: created, destroyed, trait added and removed during the flush, by the world; the collisions by `CollisionSystem`, whose listeners are registered on it, as `ecs` cannot name them (ADR-0082). A listener must not change the world during the flush.
- **Systems** run by ascending slot, ties by registration order, with the constant step in seconds; an exception propagates and the world then refuses every later change.
- **Random source:** the world owns one seeded generator (REQ-DET-003), never global, never shared between worlds. Systems and listeners may draw, rendering must not.
- **Standard traits** (`traits`): a standard system is created from the world alone, whose traits the game registered first, and knows its slot (ADR-0463). Each one, and `DynamicsSystem` of `dynamics`, accepts extra excluded trait types when created, for example `NetProxy` of `multiplayer` (ADR-0038). `CollisionSystem.setTiles` takes the tiles through the contracts of `physics`. `traits` knows no input: the game writes the state of the jump action into `Jumpable`.
- **Dependencies:** no trait names a system, no system names another system, the traits form no cycle, and their signatures name types of `java.lang`, `core`, `ecs`, `physics` and `traits` only; the traits and systems of a game follow the same conventions.
- **Performance:** the budget of a step is REQ-ECS-009, its measures are in [`../testing.md`](../testing.md).
- **Not allowed:** a platform type in `ecs` or `traits`, a singleton world, an allocation per step in the query, system and flush paths, an ECS dependency of `core` or of an `*-api` module.

Details: [`features/ecs.md`](../features/ecs.md), [`features/standard-traits.md`](../features/standard-traits.md) (each trait, its system and its slot), [`features/collision.md`](../features/collision.md) (roles, swept objects, tracks).

## Input (ADR-0035)

- An adapter maps the codes of its platform to the engine-defined `int` codes of `input-api`; no platform code leaves it. Game logic reads **actions** bound to codes by a binding table, never a device.
- **Path of an event:** the adapter posts it from the thread of its platform through `DeviceEvents`, a ring of reused inbox events; the delivery changes the `InputState` the device is attached to; the update callback calls `advance()` once per step, before the scenes. An edge is seen by exactly one step, and a tap within one step is never lost.
- Pointer positions are posted in device pixels and converted at the delivery with the presentation geometry of the platform (ADR-0046); the camera gives the world position.
- The platform tells the focus changes, by the listener of its adapter or by `FocusListener` (ADR-0121); on a loss the adapter releases everything its devices hold, and stops their rumble.
- A device is attached to one state at a time; a `Player` owns a state and the devices assigned to it. The states of a step can be recorded into an `ActionFrame` and replayed: `multiplayer` drives the remote players this way, and a whole run goes to a file ([`features/replay.md`](../features/replay.md)).

Details, with the codes, the bindings, the axes, the typed text, the touch controls, the gestures, the rumble and each adapter: [`features/input.md`](../features/input.md).

## Interface widgets (ADR-0198, ADR-0467)

- A `UiScreen` is driven by one `UiInput` per step, filled by the game or by a `UiActions` from an advanced `InputState`; it reads no device. The game gives the pointer as it is.
- The screen owns the images it acquires, those of its theme and of its icons, until its `close()`, called by the scene that created it.

Details: [`features/ui-widgets.md`](../features/ui-widgets.md), [`features/inventory.md`](../features/inventory.md), [`features/inventory-ui.md`](../features/inventory-ui.md).

## Edit documents and editors (ADR-0332, ADR-0335, ADR-0468, ADR-0469, ADR-0471, ADR-0480)

- A change is a group of operations on an `EditDocument`, checked by the engine reader before it is taken; a refused group changes nothing. Every front-end changes a file this way only: the in-game editor, the desktop editor, the attachment and the agent server.
- Groups reach a running game through the inbox, between two steps. The document changes first, then the live reloaders of its format update what was built before, then the listeners are told. What is built after an edit reads the edited file: the game places `LiveEditor.getProvider()` first in its resources.
- An exception of a listener never turns an applied change into a refusal: the other listeners are told, then the loop gets the exception.
- Over a session, the game is the server and orders the changes; each side applies the groups of the other by the replay rule of the journal.
- The desktop editor and the agent server write a file only when asked. The files are read as edited by the views and the checks, from the disk by an opening and a reload. A view created by a game is closed by the editor (ADR-0480).

Details: [`features/edit-documents.md`](../features/edit-documents.md), [`features/in-game-editor.md`](../features/in-game-editor.md), [`features/editor-attachment.md`](../features/editor-attachment.md), [`features/desktop-editor.md`](../features/desktop-editor.md), [`features/editor-agents.md`](../features/editor-agents.md), [`features/playtest-bots.md`](../features/playtest-bots.md).

## Logging (ADR-0031)

`core` provides the facade every shared module logs through, an object given to who needs it; the platform or the application installs its sink. Details: [`features/core-foundation.md`](../features/core-foundation.md), "Log".

## Multiplayer and network (ADR-0021, ADR-0022, ADR-0035, ADR-0038, ADR-0039)

- **Local:** several local players and split-screen are several views in one scene and per-player device sets; no module needed.
- **Layers:** `network`, on `core` only, carries sessions, players, chat and typed messages; `multiplayer` replicates the objects of a `World` over it. A game may use `network` alone.
- **Model:** client-server; the server is the only authority on replicated objects (creation, removal, outcomes). Clients send input frames every tick and commands (reliable game messages); they never send object state. A host runs the server and an ordinary loopback client in one process; a dedicated server runs on the headless platform. No peer-to-peer, no host migration.
- **Lockstep:** an optional mode for a deterministic world: the server gathers the inputs of a step and sends them to all, every machine runs the world, and their hashes are compared (ADR-0562, [`features/lockstep.md`](../features/lockstep.md)).
- **Lag compensation:** a system of the server reads a replicated trait as a player saw it, from the captures of the snapshots; the world never goes back (ADR-0563).
- **Web servers:** `network` also sends HTTP requests on a worker and keeps WebSocket connections polled by the game (ADR-0561, [`features/web-requests.md`](../features/web-requests.md)).
- **Objects of a client:** the replicated objects are created and removed by the snapshots only. They are proxies, marked by `NetProxy` and excluded from the simulation systems, but those of predicted types owned by the local player, which the systems simulate and a correction replays. The traits and the objects of the client alone are free in its world.
- **Inputs:** the systems read an `InputState` per player with the same code in local and network play: on the server `ServerWorld.inputOf(playerId)`, on the client `ClientWorld.getInput()`, driven by the decoded frames of the device state the game gives as its source (ADR-0118).
- **Schema:** object types, replicated traits and codecs, predicted types, input layout and game message types are registered in the same order on both sides; a content hash is checked at join.
- **Threads and time:** runtime thread only, no thread started, non-blocking sockets polled by the update of the session; network timing from the monotonic `Clock` of `core`, which may be the one of the loop (ADR-0485); simulation counts ticks. A networked session runs at time scale 1.0; a paused server loop stalls it.
- **Platform:** a device that hosts holds the `MulticastLock` capability of `platform-api`, `null` where none is needed (ADR-0110).
- **Security:** a game may wrap its transports to encrypt and authenticate a session, below an unchanged protocol, and tells itself which host to trust by the fingerprint of its key (ADR-0613). Without them the packets are in the clear, but over `wss://` (ADR-0580). The join carries opaque authentication data for the game (ADR-0039).

Details: [`features/network.md`](../features/network.md) (transports, protocol, sessions, limits), [`features/multiplayer.md`](../features/multiplayer.md) (snapshots, interpolation, prediction, alignment of the ticks).
