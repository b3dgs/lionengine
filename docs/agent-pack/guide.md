# Guide: how the engine works, then building a game

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

# How the engine works

**Status: VALIDATED — plain-language summary of the architecture. When it seems to disagree with an ADR or `requirements.md`, the ADR and the requirement win.**

LionEngine is a Java library for 2D games. A game uses it to run a loop, show images, play sounds, move objects and read the player's input, on desktop and on Android, with the same game code.

## 1. The big picture

The game talks only to engine contracts. Platform modules plug in underneath and can be swapped: they implement the engine's contracts, the engine never depends on them.

```mermaid
flowchart TB
  game["Your game"]
  subgraph engine["Engine (same code on every platform)"]
    runtime["Runtime: loop, scenes, events"]
    world["World: objects, traits, physics, camera, tile maps"]
    media["Media: images, sprites, sounds"]
    core["Core: units, data files, logging"]
  end
  subgraph platform["Platform (one per target)"]
    desktop["Desktop: window, renderer, keyboard, mouse, gamepads, Java Sound"]
    android["Android: surface, touch, gamepad, AudioTrack"]
    headless["Headless: for tests, no window"]
  end
  game --> engine
  runtime --> core
  world --> core
  media --> core
  platform -. "implements the contracts of" .-> engine
```

## 2. One turn of the loop

The simulation always advances in fixed steps (60 per second by default), whatever the speed of the machine. Drawing happens once per turn and blends the last two steps so motion stays smooth.

```mermaid
flowchart TD
  start(["Start of a turn"]) --> events["Deliver what arrived since last turn: input, window events, finished loads"]
  events --> time["Add the real time that passed to a time bank"]
  time --> enough{"Enough time in the bank for one step?"}
  enough -- yes --> step["Run one simulation step (1/60 s)"]
  step --> spend["Take one step out of the bank"]
  spend --> enough
  enough -- no --> draw["Draw once, blending the last two steps"]
  draw --> start
```

- A slow machine runs several steps before drawing once (it skips drawings, never steps).
- If the machine falls far behind (more than 0.25 s), the extra time is dropped so the game slows down instead of freezing.
- Pause stops the time bank; slow motion makes it fill more slowly.

## 3. Inside one simulation step

Objects are just IDs. Their data ("traits", such as position or speed) is processed by "systems" in a fixed order.

```mermaid
flowchart TB
  subgraph systems["Systems, in order"]
    direction LR
    jump["Jump"] --> gravity["Gravity"] --> move["Movement"] --> collide["Collision"] --> life["Lifetime"]
  end
  systems --> flush["Apply the creations and removals asked for during the step"]
  flush --> camera["Cameras follow their targets"]
```

- Game systems can be inserted anywhere in this order.
- Objects created or removed during a step appear or disappear only at the end of it, so nothing breaks while systems are running.

## 4. From the world to the screen

The world is measured in meters with Y going up. The screen is measured in pixels with Y going down. Only the camera converts between them.

```mermaid
flowchart TB
  w["World positions in meters"] --> cam["Camera: position, zoom, shake"]
  cam --> frame["Logical frame in pixels, for example 320 x 180"]
  frame --> scale["Scaling to the window: FIT, INTEGER or STRETCH"]
  scale --> filter["Output filters: none, smooth, HQ2X, HQ3X, CRT"]
  filter --> screen["Screen"]
```

The game draws by writing commands (which image, where, how big, which layer); the platform renderer executes them.

## 5. Threads: who does what

One thread, the runtime thread, owns the whole game state. Other threads never touch it: they drop messages in an inbox.

```mermaid
sequenceDiagram
  participant P as Platform thread (window, touch, audio)
  participant W as Loading worker
  participant I as Inbox
  participant R as Runtime thread (owns the game)
  P->>I: key pressed, window resized, music ended
  W->>I: image decoded
  R->>I: start of a turn: take everything
  I-->>R: messages, in arrival order
  R->>R: run steps, then draw
```

## 6. Loading and releasing files

Every file has a key such as `sprites/hero.png`. The engine looks for it in an ordered list of places (folder, archive, Android assets), decodes it once and counts who uses it.

```mermaid
flowchart TB
  ask["Scene asks for sprites/hero.png"] --> find["Search the places in order; first one wins"]
  find --> decode["Decode once"]
  decode --> cache["Cache: users = 1, 2, ..."]
  cache --> use["Draw it many times"]
  use --> release["Scene releases it on exit: users - 1"]
  release --> free["At 0 users the memory is freed"]
```

Data files (sprite sheets, maps, object definitions) are JSON. A mistake in a data file is reported with the file, the line and the field.

## 7. Scenes

A scene is one part of the game: a menu, a level, a loading screen. Exactly one is active; switching happens between two turns, never in the middle of a step.

```mermaid
stateDiagram-v2
  [*] --> Entered: enter
  Entered --> Running: update and render each turn
  Running --> Exited: switch requested, applied between turns
  Exited --> Disposed: dispose, resources released
  Disposed --> [*]
```

A pause menu can be shown over a level: the level stays drawn but stops updating.

The links between scenes are declared once, in a **scene flow**: "when the intro says *finished*, go to the menu", "when the menu says *start* and a save slot is chosen, go to the level". Scenes only say what happened; the flow decides where to go.

```mermaid
flowchart LR
  intro["Introduction"] -- finished --> menu["Menu"]
  menu -- "start (if a slot is chosen)" --> level["Level"]
  menu -- credits --> credits["Credits"]
  level -- pause --> pause["Pause (over the level)"]
  pause -- resume --> level
  level -- "won (if last level)" --> credits
  credits -- finished --> menu
```

## 8. Input

The game reads actions such as "jump" or "move left", not keys. A table binds keys, buttons, sticks or touch to actions, so players can rebind them and the same code works with a keyboard or a gamepad (on desktop, gamepads are read through SDL3). A quick tap is always seen by exactly one step, and losing the window focus releases everything held.

## 9. Playing over the network

One machine is the **server**: it runs the real game. The others are **clients**: they send what their player does and show what the server tells them. The server can also be a player's own machine (the *host*).

```mermaid
flowchart LR
  subgraph hostpc["Host machine"]
    server["Server: the real game"]
    local["Host's player (an ordinary client)"]
    local <-->|in memory| server
  end
  c1["Client 2"] <-->|UDP| server
  c2["Client 3"] <-->|UDP| server
```

```mermaid
sequenceDiagram
  participant C as Client
  participant S as Server (the reference)
  C->>S: my buttons for steps 50 to 53 (repeated until received)
  S->>S: step 51: apply everyone's buttons, move everything
  S-->>C: real positions of step 51 (only what changed)
  C->>C: my character: was my guess right? if not, fix it and redo my last steps
  C->>C: other objects: shown smoothly, 0.1 s in the past
```

- Clients never decide anything that matters (hits, scores): the server does, so the game cannot drift apart between machines.
- Your own character moves at once (the client guesses, then checks against the server); everything else is shown slightly in the past so that it moves smoothly.
- Joining takes an IP address, a port and a player name. Everybody sees the same player list and can chat.

## 10. Units everybody uses

| Quantity | Unit |
|---|---|
| Position, size, distance | meters |
| Time, durations | seconds |
| Speed | meters per second |
| Acceleration, gravity | meters per second² (gravity is negative: down) |
| Angles | degrees, counter-clockwise, 0° pointing right |
| Images, screen, tiles on screen | pixels |
| Speed on the screen (the drift of a background layer) | pixels per second |
| Tile coordinates in a map | whole numbers, origin at the bottom-left |

## Where to go next

- What a game can do, area by area: `engine-features.md`.
- Network play in detail: `features/network.md` and `features/multiplayer.md`.

- Rules for contributors and agents: `../AGENTS.md`.
- Every contract in detail: `architecture/contracts.md`; modules: `architecture/modules.md`.
- What must be built: `requirements.md`; why: `decisions/`.
- Implementing the engine, batch by batch: `features/`.
- Building a game: `game-development-guide.md` and `api-index.md`.

# Guide: building a game with LionEngine

**Status: VALIDATED — outline. Each section is filled only when the matching engine feature and its compiled example exist; until then a section has no code. Do not fill it from memory of other engines or earlier LionEngine versions.**

Audience: a developer or an AI agent writing a game on top of the engine, who has never seen this API.

## Rules for this guide

- Every code snippet is **included from a compiled example** in the `examples` module (REQ-DOC-001). No snippet is written by hand here: a hand-written snippet drifts and misleads agents.
- Keep it short: a path from "nothing" to "a small game", not a reference. The reference is the Javadoc; the lookup table is `api-index.md`.
- Each section names the example it comes from and the requirements it illustrates.

## Outline

1. **Prerequisites** — Java/Maven versions (Java 21 for the game, a Java 21 or later runtime, JDK 21 or later and Maven 3.9 to build, ADR-0001, ADR-0393), how to depend on the engine: pinned Maven version with sources and Javadoc JARs (ADR-0023). A desktop game with gamepads (`input-sdl`, which ships the LWJGL and SDL3 natives) or on the LWJGL platform (`platform-lwjgl`, which ships the LWJGL, GLFW and OpenGL binding natives, and its keyboard and mouse `input-glfw`) needs no JVM option for them on a Java 21 runtime, where LWJGL calls its natives through JNI, without a warning; on a later runtime (JDK 25 is tested), `-Djdk.util.jar.version=21` keeps the JNI bindings of LWJGL, which allocate nothing, and `--enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow` silence the JDK warnings (a JDK 21 refuses the last option and does not start) (ADR-0393; the packaging script of the showcase games chooses them from the runtime it links); on macOS a game on the LWJGL platform needs `-XstartOnFirstThread`, without which GLFW refuses to start, and creates and starts the platform from `main` itself (ADR-0124); a game on the AWT platform is never started with `-XstartOnFirstThread`, where AWT deadlocks, so a game offering both platforms passes the option for LWJGL only (ADR-0167). The LWJGL platform and physical gamepads are unverified on macOS (`OQ-190`, `OQ-189`, postponed by the owner on 2026-12-03): a game that ships them there is checked on a Mac first. On Windows the AWT platform presents with the GDI pipeline of Java2D: `AwtPlatform` sets `sun.java2d.d3d=false` when its class initializes, unless the game set a value; a game that uses AWT before it creates the platform (a splash window, `GraphicsEnvironment`) passes `-Dsun.java2d.d3d=false` in the Java options of its launcher, and `-Dsun.java2d.d3d=true` brings back a black window after leaving full screen (ADR-0165).
2. **Hello engine** — the smallest headless application: start, update, stop. *Example: `GameLoopExample` (runtime), `HeadlessGameTest` (a game without a window); see `api-index.md`.*
3. **Concepts, in order of use** — start with `how-the-engine-works.md`; then runtime and game loop, scenes, resources and definition files, graphics (sprite, animation), world and objects (ECS, ADR-0021), tilemap, camera, input, audio.
4. **Recipes** — one short, tested recipe per common task:
   - load images once and share them between scenes (example `ImageCacheExample`); pack the images of a scene into a few textures so that its sprites draw in one batch (example `AtlasExample`); cut an image into a sprite sheet and group sheets (example `SpriteSheetExample`); draw the frames of a trimmed or packed image (example `FrameSheetExample`); load a sheet exported by Aseprite with its tags as animations (example `AsepriteExample`); load a sheet from its definition file (example `SheetLoaderExample`); load in the background behind a loading screen (example `LoadingScreenExample`);
   - display a sprite, an image or a frame of a sheet, moved, scaled and rotated about its pivot (example `SpriteExample`); share one image between many sprites and scenes, and draw a modified copy (example `SpriteSharingExample`); tint, fade, flash or gray a sprite (example `ColorTransformExample`); show color variants of one sprite, such as team colors, from the templates of its sheet definition (example `TeamColorExample`); define its animations in code or in the sheet definition (example `AnimationDefinitionExample`), then play them with an animator from the update step (example `AnimatorExample`), or draw an animated sprite in the game loop (example `AnimatedSpriteExample`) (ADR-0003);
   - load a map (example `TileMapLoadExample`) and scroll the camera (example `CameraFollowExample`; camera contract: `features/camera.md`, ADR-0010);
   - make a small platformer with the ready-made scene of `composition` (example `PlatformGameExample`, test `PlatformGameExampleTest`; ADR-0151): create a `GameWiring` over the platform and the render backend, read the level with `TiledMapLoader.loadLevel` and the images and sounds yourself (you own and release them), build the world with the standard traits and a control system before the jump system, a camera following the hero through `WorldFollowLookup`, then `WorldScene.builder(...)` with the tile map and the collision system, the background layers, the music, the step hook and the drawing of your objects; `start` the wiring with the scene;
   - read player input; play with gamepads on desktop (example `GamepadDesktop`, ADR-0121): before `platform.start`, create `new SdlGamepads(platform, loop.getInbox())` beside the `AwtInput`, attach its slots (`getSlot(1)` to `getSlot(getSlotCount())`) to the player states, read the plug and unplug edges with `wasConnected(index)` and `wasDisconnected(index)`, and `close()` it once the loop stopped; test with the `VirtualGamepad` of the `input-sdl` test JAR;
   - detect a collision (example `CollisionExample`);
   - play a sound: short sound (example `ShortSoundExample`), variant set (example `VariantSetExample`), long sound and playlist (example `LongSoundExample`), volume, looping and pause (example `AudioControlsExample`) (ADR-0004, ADR-0069); on the desktop speakers (example `JavaSoundExample`), OGG Vorbis (example `OggVorbisExample`), one scene with sound on desktop and Android (examples `SoundCheckDesktop` and `SoundCheckAndroid`, ADR-0126);
   - run the game headless in a test (test `HeadlessGameTest`);
   - show the game in a desktop window drawn with OpenGL (example `MovingRectangleLwjgl`, the scene of `MovingRectangleDesktop` unchanged; ADR-0124): on the main thread, create a `LwjglPlatform` with the logical frame size, the display request and the log sink, attach a `GlRenderBackend` (`render-opengl`), wire the scenes and the loop as with `AwtPlatform`, and call `start` on the same thread: it runs the loop there and returns when the window is closed, then clear the scenes. A custom filter shader is written in the subset that `#version 100` and `#version 120` both accept (no `#version`, no precision qualifier). The screen modes, display modes and window size are requested as on AWT (examples `ScreenModeExample`, `DisplayModeExample`, `WindowSizeExample`): `FULL_SCREEN` is exclusive on the primary monitor at the chosen mode, and the desktop mode comes back when the game leaves it or closes (ADR-0127). The keyboard and mouse come from `input-glfw` (example `InputLwjgl`, the game of `InputDesktop` unchanged; ADR-0129): before `start`, on the same thread, create `new GlfwInput(platform, loop.getInbox())` where the AWT game creates its `AwtInput`, and attach it to the player state; the same bindings play it (keys by position, left and right modifiers apart, mouse buttons 1 to 3, the mouse as pointer `0` in logical-frame pixels, everything released when the window loses the focus), the cursor is the system one and typed text is not read. Gamepads play beside it as beside AWT (example `GamepadLwjgl`); one LWJGL platform per process;
   - show the game through a libretro shader or preset (example `LibretroExample`, desktop window `LibretroLwjgl`; ADR-0135): put the `.glslp` preset and its `.glsl` files in the game resources, keeping their relative paths, with a provenance entry naming their source and license, since the engine ships none (`check-provenance.py` counts `.glsl` and `.glslp` files as assets; ADR-0023); load it with `LibretroShaders.loadPreset(resources, preset, new OutputFilter("game:name", FilterKind.SCALING))` (or `loadShader` for one file) and register the returned filter on the render backend, created with the same resources, before the request naming it; tune its `#pragma parameter` values with `RenderBackend.setParameter`. A GPU backend runs it; the CPU renderer replaces it with `NONE` and reports it. A file that asks for what the engine lacks (previous frames, other passes than the previous one, lookup textures, floating-point targets, a repeating wrap mode, the slang format) is refused with a `LibretroException` naming the file and the line;
   - run the game on Android (example `MovingRectangleAndroid`, the scene of `MovingRectangleDesktop` unchanged; ADR-0114): in the activity's `onCreate`, create an `AndroidPlatform` with an `AndroidLogSink`, attach a `GlRenderBackend` (`render-opengl`), wire the scenes and the loop as on the desktop, and call `start`, which returns at once; the loop runs on the GL thread. Declare `android:configChanges` in the manifest so that a rotation resizes the surface, and clear the scenes in `onDestroy` after `super.onDestroy()`;
   - read the game files and the JPEG, BMP or WebP images on Android (example `DesertRunAndroid`, the scene and the files of `DesertRunDesktop` unchanged; ADR-0116): put the files in the assets of the application under a folder, read them through `new Resources(new AssetProvider(getAssets(), "folder"))`, and register a `BitmapFactoryDecoder` on the image cache for each extension other than `png` and `gif`, which the built-in decoders read on every platform (`cache.setDecoder("jpg", decoder)`, ADR-0120), as `ImageIoDecoder` on the desktop. Scenes acquire their content in `enter()` and release it in `exit()`; clearing the scenes in `onDestroy`, after the platform ended its GL thread, releases it (ADR-0119);
   - play by touch, keys and gamepads on Android (example `TouchTargetsAndroid`, the scene of `TouchTargetsDesktop` unchanged; ADR-0122): in `onCreate`, after the loop exists and before `start`, create `new AndroidInput(platform, loop.getInbox())` and attach it to the game's `InputState`, and attach the gamepad slots the game waits on (`input.getGamepad(0).attach(state)`); touches are pointers 0 to 9 in logical-frame pixels, pointer 0 also `PointerButton.LEFT`, inside while a finger touches the presented frame; bind `KEY_BACK` to play the back key as a key (the game then stops the loop itself to quit), or leave it unbound so that it closes the game;
   - play sounds and music on Android (example `SoundCheckAndroid`, the scene and the sounds of `SoundCheckDesktop` unchanged; ADR-0126): in `onCreate`, after the loop exists, create an `AndroidAudioBackend` with the activity and `loop.getInbox()` and give it to `new Audio(backend)`; register `OggVorbisDecoder` for `ogg` as on the desktop; call `setVolumeControlStream(AudioManager.STREAM_MUSIC)`; pause the audio in the background with `BackgroundAudioPause.attach(platform, audio)` of `composition` (ADR-0146: told on the GL thread before `onPause` returns, the audio resumed on return unless the game paused it itself), with no `onPause` or `onResume` code; close the backend in `onDestroy` after clearing the scenes;
   - run the standard traits together in their order, with game systems between them, and drive the world from the game loop (example `PipelineExample`, test `PipelineExampleTest` with `ControllableClock`; REQ-STD-008, ADR-0085);
   - **Recipe: data-driven objects** (example `HeroDefinitionExample`, world `DefinedHero`; test `HeroDefinitionExampleTest`; REQ-RT-007, REQ-DEF-002, ADR-0134, ADR-0137). Describe an object in a `lionengine.object` file instead of code:
     1. register the trait types in the world as for hand-built objects, then create a `TraitFactoryRegistry` for the world and register each trait the files may name with its storage and factory: the standard ones are the `FACTORY` constants of the traits (`Transformable.FACTORY` for `lionengine:transformable`, then `lionengine:movable`, `lionengine:gravity`, `lionengine:jumpable`, `lionengine:collidable`, `lionengine:lifetime`, `lionengine:steerer`), a game trait of its own namespace (`game:patrol`) adds its own `TraitFactory`;
     2. write the file: `"format": "lionengine.object"`, `"version": 1` and `"traits"` mapping each id to its parameters, named as the fields in lower camel case and in world units (meters, meters per second, seconds); omit a parameter to take its default, give the required ones (the gravity acceleration, the jump impulse, the collision box size, the lifetime duration); `"comment"` is allowed;
     3. read the file once (the caller opens it through `resources`, parses it with `JsonReader` and passes it to `ObjectDefinition.read`), keep the definition, and call `create()` for each object: it returns the pending object ID, whose traits appear at the next flush, and allocates nothing;
     4. state the systems own is not a parameter (the previous position, `grounded`, the jump held flag): a file naming it, a typo or an invalid value is a `DefinitionException` with the file, line, path, id and parameter;
     5. a trait of the game follows the recipe below and gets its own factory the same way (`ObjectDefinitionExample`, a factory reading its parameters once and an initializer setting the fields).
   - **Recipe: a game-defined trait and system** (example `PatrolExample`: `Patrol`, `PatrolSystem`, world `Patrolling`; test `PatrolExampleTest`; REQ-STD-007, ADR-0085). Write it as the standard traits of `traits` are written:
     1. the trait is a data-only class: private fields with accessors in world units (meters, meters per second, seconds; Y up), each setter refusing an invalid value with an `IllegalArgumentException`, and its step logic in a package-private method that the system calls (`Patrol.walk`, as `Gravity.accelerate`);
     2. it has a public `TraitType` constant `TYPE` whose `create` returns an instance in its reset state and whose `reset` brings an instance back to it; the reset state is documented, since the world pools and reuses instances;
     3. each world registers it once with `world.register(Patrol.TYPE)`, as the standard types, and gives it to objects with the returned storage; an instance is never kept after its removal;
     4. the system implements `GameSystem`, is created with the world and the storages `register` returned, plus an optional array of excluded trait types (`REQ-STD-011`), creates its one query at construction and exposes it with `getQuery()`, creates one `TraitReader` per trait type of the query with `storage.createReader(query)`, and reads `reader.get(i)` in its loop over the positions of the query (`query.getId(i)` when it needs the ID);
     5. its public `SLOT` constant is taken in the game ranges of ADR-0034 (input and intent below 1000, decisions that set velocities between 1000 and 2000, reactions to collisions between 4000 and 5000, late bookkeeping after 5000), and the game adds it with `world.addSystem(system, SLOT)`;
     6. it allocates nothing per step, checked by an allocation test with the per-thread allocation counter (1 KiB over 1,000 steps after a warm-up), and the bytes per instance of the trait are measured the same way and written in its Javadoc;
     7. the trait names no system, the traits form no cycle, and the system names no other system: it communicates only through the trait data, read and written in slot order; runtime thread only.
   - **Recipe: an inventory screen** (example `InventoryDesktop`, scene `InventoryScene`; test `InventoryDesktopTest`; the steps alone: `InventoryPanelExample`, `InventoryUiExample`; REQ-INV-011 to REQ-INV-015, ADR-0171, ADR-0177 to ADR-0179; screen capture). Show the inventories of `inventory` and let the player handle them with the pointer:
     1. describe the items in a `lionengine.items` catalog file (`ItemCatalogLoader(resources).load(key)`), and each panel in a `lionengine.panel` file: its size, an optional background image, its grid areas (a cell size, an optional cell image), its slot areas (named as the equipment slots) and its button areas, in pixels of the frame; load it with `PanelLayoutLoader(resources).load(key)`;
     2. in the scene's `enter`, on the runtime thread: create a `SheetGroup` over the game's `ImageCache`, a `BitmapFont` from it and a `UiStyle(font)` (colors, padding and scale have defaults); create each `InventoryPanel(layout, style, catalog.getDefinitions(), cache)`, which acquires its images and the icons of the definitions, place it with `setPosition(x, y)`, `bind(gridId, inventory)` each grid and `bind(equipment)` the slots; a heads-up display is a panel with a button area and no grid;
     3. create the screen `new InventoryUi(style, catalog, listener)` and `add(panel)` each panel, the last added on top; the listener decides what the buttons do (`onButtonPressed`: open a panel with `setVisible(true)`, `inventory.sort()`), what a used item does (`onItemUsed`: open a pouch by binding `item.getContent()` to a pouch panel), and whether an item pressed outside the panels is taken (`onItemOffered`: return `true` to throw it away);
     4. each update step, after `InputState.advance()`, call `ui.update(input.getPointerX(0), input.getPointerY(0), input.isPointerInside(0), input.wasPressed(primary), input.wasPressed(secondary), input.isDown(split))` with the game's own actions, and ignore the press for the world when it returns `true`; a shortcut action toggles a panel's visibility, and `ui.cancel()` puts the held item back before a panel closes;
     5. each frame, call `ui.render(commands, frameWidth, frameHeight, layer)` with layers above the game's: panel `i` on `layer + i`, the highlight, the held item and the description of the item under the pointer on `layer + n`; give your own `ItemDescriber` with `setDescriber` for other lines, and switch `setInspect(true)` on a touch screen, where a tap shows the description instead of picking the item;
     6. in `exit`, `close()` each panel and release the sheet group; on the desktop, wire the scene with the platform, the renderer and `AwtInput` as `TouchTargetsDesktop` does.
   - **Recipe: menus** (example `MenuDesktop`, scene `MenuDemoScene`; test `MenuDesktopTest`; the steps alone: `MenuExample`, `ValueWidgetsExample`, `ListExample`; REQ-UI-001 to REQ-UI-006, ADR-0198, ADR-0201, ADR-0203, ADR-0207, ADR-0216, ADR-0222; screen capture). Build title menus, option pages, lists and dialogs with the widgets of `ui`, played with the keys, a gamepad, the mouse or a finger:
     1. bind the actions of the menus in the game's `Bindings`: the four directions to the arrows and the D-pad, `confirm` to enter, space and the gamepad button A, `back` to escape, `Key.BACK` (the Android back key) and the gamepad buttons B and start, the pointer to the left mouse button; on the desktop, attach `AwtInput` (and the gamepads) to the `InputState` as for any game;
     2. describe the look in a `UiTheme(font)` and its `with` methods: the scale, the padding, the text and fill colors of each state, the value markers, and a frame image per state with `withImage(state, new NineSlice(key, left, top, right, bottom))`, the borders in pixels of the image; the corners stay sharp, the edges and the center stretch, and a state without image (here `DISABLED`) draws the normal frame under its fill;
     3. in the scene's `enter`, on the runtime thread, create `new UiScreen(theme, cache, textures)` (it loads the images of the theme from the `ImageCache`, refusing a missing one), set its listener with `setListener`, create each page with `new Page(screen)`, `add` its widgets (`Label`, `Button`, with its target page for a button that opens one, `Toggle`, `Choice`, `Slider`, `ListBox`) and place them in pixels of the frame with `column` (or `row`), and `open` the first page; a dialog drawn over the game is a second screen whose page is opened at each pause;
     4. each update step, after `InputState.advance()`, fill one reusable `UiInput` from the actions (`setHeld(direction, isDown || wasPressed)` for each direction, `setConfirmPressed` and `setBackPressed` from their press edges, `setPointer(x, y, inside, hover)` from the pointer `0` with `hover` for a mouse and not for a finger, `setPrimary(pressed, down, released)` from the pointer action), then call `screen.update(ui, stepSeconds)`: it returns `true` when the pointer is over the menu, so the game ignores that press for its world;
     5. act in the listener: `onActivated` for a button (open a page with its target, play, quit), `onChanged` to apply a setting at once (a volume, the fullscreen), `onBack` on the first page (leave the menu or resume), `closePage()` for a return button; read a list's choice with `getSelected()`;
     6. each frame, call `screen.render(commands, layer)` above the game's layers, the dialog screen above the menus; in `exit`, `close()` each screen, which releases its images and its shapes; on the desktop, wire the scene with the platform, the renderer and `AwtInput` as `MenuDesktop` does (`setQuit(loop::stop)` for the quit button).
   - **Recipe: a scene in depth (2.5D)** (examples `DepthSceneDesktop`, `DepthCorridorDesktop` and `DepthFlightDesktop`, each with its OpenGL twin `...Lwjgl`; tests `DepthSceneExampleTest`, `DepthCorridorExampleTest`, `DepthFlightExampleTest`; REQ-DEPTH-001 to REQ-DEPTH-004, ADR-0250, ADR-0251, ADR-0252, ADR-0254; screen captures: the corridor, the flight; a larger scene built the same way, the demo `colonnade.MoonlitColonnade` of `lionengine-showcase`, ADR-0304: a frame). Place ordinary sprites and background layers in a world with a third coordinate, and let one projection give each its place, its size and its order ("sprite scaling"); the game computes none of it:
     1. think in meters: X to the right, Y up, Z away from the viewer (a larger `z` is farther), the floor at `y = 0`. Create `Projection projection = new Projection(320, 180, 20.0)` with the logical frame in pixels and the width of world, in meters, that crosses the frame at the reference depth: here 16 pixels per meter, the scale to draw the art at (a game that thinks in pixels gives its frame width as the view width). The defaults look right: the vanishing point at the center of the frame, the reference depth equal to the view width (a sprite 20 m away has its authored size, twice at 10 m), nothing drawn nearer than a sixteenth of the view width or beyond 64 times it (1.25 m and 1,280 m here); `setReferenceDepth` changes the field of view and leaves these limits where they are, `setVanishingPoint` the horizon, `setRange` the limits;
     2. create `DepthLayer scene = new DepthLayer(projection, capacity)` and add each object once, `int handle = scene.add(sprite, x, y, z)`: the middle of the bottom edge of the sprite stands on that point (`scene.setAnchor(handle, 0.5, 0.5)` for its center), and objects that show the same picture may share one `Sprite`;
     3. give each far background its distance instead of a factor: `mountains.setDepth(400.0)` on its `ParallaxLayer`;
     4. each frame, in the render callback: `projection.setCamera(x, y, z)` with the position of the camera (between its place at the start and at the end of the last step, with `alpha`, when it moves; `setCamera(camera, alpha, z)` follows the 2D `Camera` of the game with its shake and its zoom), `mountains.render(commands, projection)`, then `scene.render(commands)`. That is the whole scene: walking forward makes each sprite grow and pass behind the camera, walking sideways moves the near ones more than the far ones, and the nearer is drawn over the farther;
     5. move the camera or the objects, never a scale: a `Tween` on the depth of the camera walks through a corridor (`DepthCorridorExample`), `scene.setPosition(handle, x, y, z)` moves an object. Do not clamp a scale or fit a law per object: the projection is exact, and an object that must not look larger must not come nearer;
     6. for the objects of a world, register `Depth.TYPE` beside `Transformable.TYPE` and add `new DepthCaptureSystem(world, depths)` at `DepthCaptureSystem.SLOT` beside `TransformCaptureSystem`; give each object a `Depth` (`setZ` and `setPreviousZ` when placing it, as `setPosition` and `setPreviousPosition` on its `Transformable`, so that no frame slides it from the origin; `setAnchor(0.5, 1.0)` for an object placed by its feet: its default is the center, as the position of a `Transformable`); create `DepthObjects objects = new DepthObjects(world, transformables, depths, scene)` and call `objects.attach(id, sprite)` where the object is created; each frame call `objects.update(alpha)` before `scene.render(commands)`. A system of the game moves the depth (`depth.setZ(depth.getZ() - speed * stepSeconds)`, as in `DepthFlightExample`), and an object removed from the world leaves the picture by itself;
     7. dress the picture through the layer: `setDepthCue(start, end, tint, alpha)` fades the far objects, so that none appears at once at the far limit; `setScaleStep(1.0 / 16.0)` rounds the scale of pixel art; `scene.setScale(handle, x, y)`, `setTint` and `setAlpha` change one object (for an object of a world, through the handle `attach` returned, good as long as the object is attached: ask `objects.getHandle(id)` again rather than keep it, the layer gives it to another object once this one left); `setLayer` puts the scene between the other layers of the frame;
     8. keep in mind: objects that must hide each other belong to one depth layer, two layers being drawn one after the other; the camera always looks along +Z; an object passing the near limit disappears, it is never drawn huge; nothing is allocated per frame and no image is resized; an object of a world leaves the layer through its feed (`objects.detach(id)`, never `scene.remove(handle)`), `objects.clear()` comes before `scene.clear()`. Test a scene headless from its render commands, as `DepthCorridorExampleTest` does (the feet of a row of pillars on one line through the vanishing point).
   - **Recipe: raster effects** (examples `RasterEffectsDesktop` and its OpenGL twin `RasterEffectsLwjgl`, scene `RasterEffectsExample` with `RasterTiles` and `RasterHero`; tests `RasterEffectsExampleTest`, `RasterEffectsLwjglTest`; REQ-RASTER-001 to REQ-RASTER-005, ADR-0245, ADR-0249; screen captures of one step: the AWT renderer, the OpenGL renderer, the same pixels). Change the colors of sprites and tiles line by line of the screen, and shift the lines of the picture, as the games of the Amiga did with their Copper: a sky gradient, a water surface, a wave. The art is drawn once, with few colors; no image is baked per color variant:
     1. draw a palette image for each art that changes color: a PNG file whose first row holds the colors of the art to replace (its source colors, at most 255, in any order) and each next row one set of colors that replaces them (a band of the sky, the colors under water); load it with `RasterPaletteLoader.load(resources, key)`;
     2. once, for each image drawn with it: `IndexMap map = cache.bakeIndexMap(image, palette)` (one byte per pixel, shared by everything drawn from the image) and `LinePalette colors = new LinePalette(textures, palette, frameHeight)` with the texture store of the render backend; then `sprite.setRaster(map, colors)` or `tileMap.setRaster(map, colors)` (the cached chunks of a `TileMapChunks` follow). Give each kind of object its own line palette: the gradient of the tiles then leaves the hero alone;
     3. each frame, before the present, write a `LineProgram` of the height of the frame and resolve it: `clear()`, then segments, each overriding the ones before on its lines: `bands(startLine, bandHeight, firstRow, rowCount)` for a gradient, `split(line, row)` for everything from a line down, `none` and `fill` for the rest; `colors.resolve(program)`. After `program.setCameraY(cameraLine)` the lines given are world lines, so a gradient stays on the level when the camera moves; a water line is `waterLevel - cameraLine` (or the world line itself after `setCameraY`). A frame whose lines did not change costs one comparison per line;
     4. for the lines of the picture: one `LineScroll` of the height of the frame; each frame `clear()`, `wave(fromLine, toLine, amplitude, wavelength, phase, linesPerStep)` (or `steps`, `mirror`, `rows`), then `scroll.render(commands, layer)`: the stage runs after the entries of that layer, on everything drawn so far. Draw the heads-up display at a higher layer: it is neither shifted nor recolored;
     5. when the scene ends, `close()` each line palette and `release()` each index map, as the images; nothing is allocated per frame, and the same frame is drawn by the AWT renderer and by the OpenGL renderer. Test a scene headless from its render commands and its programs, as `RasterEffectsExampleTest` does. In a game: the class `Raster` of the showcase game Fox Hop does steps 2 to 4 for the map of a level loaded from Tiled, with a tint and a wave under the surface of a water, and gives the same raster to the cells of the tileset its view draws outside the map (`commands.raster(indexMap.getHandle(), linePalette.getHandle())` after the entry is added).
   - **Recipe: a floor in perspective** (examples `PerspectiveFloorDesktop` and `PerspectiveFloorLwjgl`; test `PerspectiveFloorExampleTest`; REQ-FLOOR-001 to REQ-FLOOR-003, ADR-0256, ADR-0289; screen captures of one step: the AWT renderer, the OpenGL renderer, the same pixels). Show a floor, or a ceiling of clouds, that goes away to the horizon and loops forever, from one image drawn in perspective, without a copy of a row, a seam or a jump:
     1. draw the image in perspective: its row `0` is the far edge of the plane and its last row the near edge, one image row per screen row (the example uses 256 by 96 pixels for a plane 640 pixels wide); anything that repeats along a row repeats every image width, whatever the scale. Load it as any image (`cache.load(key)`) and keep it loaded: the layer refers to it;
     2. create `PerspectiveLayer floor = new PerspectiveLayer(image)`, then `setOffset(0, top)` (the screen row of its far edge), `setLayer(layer)` and the three values that tune the view: `setScale(scaleTop, scaleBottom)`, how many frame pixels a texel covers at the far edge and at the near edge (their ratio is the depth of the view: `1` is flat, larger is deeper), and `setFactor(nearFactor, 0)`, the speed of the near edge relative to the scroll (every other row follows from its scale, so that the far rows are slower, as in a real view). Start from `0.5`, `2` and `1` and tune by eye, as the example does with its keys;
     3. for a ceiling, make a second layer over an image of clouds with `setOrientation(PerspectiveLayer.Orientation.CEILING)` (the same plane upside down: the wide rows at the top) and, for clouds that move by themselves, `setDrift(pixelsPerSecond)` with `ceiling.advance(stepSeconds)` in each update step; an ordinary `ParallaxLayer` fits between them;
     4. each frame, render each layer once: `floor.render(commands, scrollX, scrollY, width, height)` with the position of the view (between its place at the start and at the end of the last step, with `alpha`). A layer has one table of rows that the commands refer to: a split screen takes one layer per view over the same image;
     5. keep in mind: the phase of a plane is computed from the absolute scroll at each frame, never accumulated, so changing `scaleBottom` or `nearFactor` at a scroll other than `0` moves the whole plane at once, the farther the scroll the more. A game that changes them during play gives with the change the scroll the last frame showed, as the example does in its `update`: `floor.setScale(scaleTop, scaleBottom, scrollX)` and `floor.setFactor(nearFactor, 0, scrollX)` keep the plane where it is at that scroll, its drift included. A scene that draws between two steps (step 4) gives the scroll at the start of the step, where the frames before and after the change meet; the plane is then placed from that change on, and no longer from the scroll alone. `scaleTop` does not move the plane. Texels of an image that are only transparent or opaque look the same on every renderer; the pixels of a plane are identical on AWT and OpenGL. To put an object on the plane, read `getRowScale(row)` of the row under its feet. In a game: the class `Backdrop` of the showcase game Fox Hop places a plain and a ceiling of clouds between its parallax layers, scrolled by the pixel position of its camera;
     6. nothing is allocated per frame, positions are whole pixels, and a plane of 96 rows at 640 by 360 pixels costs about a tenth of a millisecond on the CPU renderer. Test a scene headless as `PerspectiveFloorExampleTest` does: the line tables of the entries on the recording backend (`RecordedCommand.getLineTable()`), then the pixels through the AWT renderer on a `HeadlessPlatform`.
   - **Recipe: keep the settings and the keys between runs** (example `SaveOnBackgroundExample`, test `SaveOnBackgroundExampleTest`; the showcase games do it with `SettingsFile`; REQ-SAVE-006, REQ-SAVE-007, ADR-0189, ADR-0193):
     1. build one `SaveStore` over a writable provider: `new SaveStore(FileStorageProvider.forUserData("my-game"))` on the desktop (the per-user data folder of the game id), `new SaveStore(ApplicationStorage.forFilesFolder(context))` on Android (example `SaveStoreAndroid`); catch the `IllegalArgumentException` of a folder that cannot be used and play without saving;
     2. write the settings as one JSON object with `JsonWriter`: `"format"` (your own text, such as `"mygame.settings"`), `"version"` (an `int` from 1), then one member per option in lower camel case, an enum by its name and the keys as an array of `KEY_*` names by slot, never by code; read it once at the start, before the first menu, with `Configuration` and `checkFormat`, and give every option that is missing, of the wrong kind, out of range or no longer offered (a screen size the monitor lacks) its default with a logged warning: the game never stops on a damaged or newer file (`SaveStore.read` already falls back to the backup copy and tells you with `isLastReadFromBackup`);
     3. save at checkpoints, never during play: when the player leaves an options page, and from a `LifecycleListener` registered by a static factory (`platform.addLifecycleListener`) on the background event, where Android waits at most 200 ms; encode the whole document first and write it only when its bytes differ from the last document read or written, so that a visit to a page without a change costs nothing; a failed write is logged and tried again at the next checkpoint;
     4. in a test, give the game a `SaveStore` over a `MemoryProvider`, change an option, start the game again over the same provider and check that the option came back; count the writes on the provider to check that nothing is written during play (the showcase `SettingsSaveTest` classes do this).
   - **Recipe: extending the editor for a game** (example `BombEditor`, test `BombEditorTest`; the window and its views: `ParticlePreviewExample`; REQ-EDIT-012, REQ-DOC-001, ADR-0334, ADR-0367; `features/desktop-editor.md`). The desktop editor opens the data folder of a game in a window and shows its own types through their schemas, with no editor code in the game:
     1. in a launcher module (a desktop module that depends on `editor-swing`, never in the game itself), write an `EditorExtension` of the game: `register(EditorRegistry)` calls the registration code the game already uses for its trait factories (`BombEditor` calls `ObjectDefinitionExample.register` with the trait storages of `registry.getWorld()`), declares the actions of the game with `registry.addAction`, gives the resource root of its data with `registry.addRoot` and the tile count of an auto-tiling rules file with `registry.addTileCount` when the files name them, and, for the object tab, its scale and the sprites of its object files (below);
     1b. the scale and the sprites (ADR-0370, ADR-0376; `features/object-editors.md`, decisions 8 and 10): the object tab draws the meters of an object file, its collision shapes, in the pixels of the game's frame. Give the scale of the game's camera at zoom 1, the logical pixels per meter, which is the logical frame width divided by the view width in meters you give `Camera` (`registry.setPixelsPerMeter(Game.WIDTH / VIEW_WIDTH)`; 16 when the game gives none, a game whose unit is the pixel gives 1; a scale that is not positive and finite is refused). Give, for each object file the game draws with a sprite, the sheet file and the animation it draws it with: `registry.addObjectSprite(new ResourceKey("objects/hero.json"), new ResourceKey("hero.json"), "walk")`, keys as they are read in the resources of the game (`BombEditor` pairs the hero of the editor examples with its walk; `ObjectPreviewExample` shows the preview). A file the game gives no sprite for shows its shapes alone, and the tab lets the user choose a sheet and an animation, kept in the editor's own state file, never in a game file. The sheet is not checked by the registry: the tab reports a sheet or an animation it cannot load. The six launchers of `showcase-editor` give their scale, computed from their camera (`ShowcaseGameDataTest`); none gives a sprite, no showcase game having both an object file and its sheet file;
     2. make the `main` of the launcher one line: `SwingLauncher.run(args, new EngineExtension(), new GameEditor())`; with no argument or only the folders of a project and a display, it opens the window on them; given a command (`schema`, `validate`, `apply`, `help`) or without a display it runs the command line and exits with its code, so `GameEditor validate <folder>` checks the files as the engine reads them;
     3. a trait or a value type whose generated components do not suit is bound to an inspector of the game: register its name (`registry.addInspector(schema, name)` for a schema, `registry.addInspector(type, name)` for a parameter type) and give the Swing component to the launcher by that name, `SwingLauncher.run(args, Map.of(name, component), extensions...)`; the component is a `CustomInspector` that posts its changes through the `InspectorModel` only, so every change is a checked group, undone as one (`BombEditor` binds a label to its bindings file);
     4. a particle file opens with its emitter running beside the inspector, a sprite sheet file with its cells and its animations (`SheetPreviewExample`), an object definition file with its traits, its sprite and its collision shapes (`ObjectPreviewExample`); the other formats open as their inspector alone. Check the launcher headless: its command line over the data of the game (`validate` reports the same problems as the window), and the `ShowcaseDataTest` shape for every data file of a game; the window itself is a platform test (`xvfb-run -a mvn -B verify -Pplatform-tests`).
     5. the levels of the game (ADR-0392, `REQ-EDIT-004`; `features/level-format.md`, batches 8 to 14): give the registry the data of the levels the game reads, in the same `register`: the schema of the level properties, `registry.setLevelProperties(schema)`; the object kinds of the game by registry id, `registry.setLevelObjects(kinds)` (a `Registry<LevelObjectKind>`, `BombEditor.getLevelObjects`); the objects of a Tiled or LDtk map by type, property and value, `registry.addImport(new LevelImport(type, property, value, file, id))` (`BombEditor` imports its `Player` and `Coin` objects); and the resource roots of the level, tileset and object files. Give the scale that meets the tiles: the pixels per meter of the launcher is the width in pixels of one tile cell of the tileset divided by its width in meters, so the grid of the level tab falls on the tiles the game draws (`FoxHopEditor` gives 32 for the 32-pixel cells of the meadow; a project has one scale for the object tab and the level tab, so files drawn at another scale keep their own tests, as the meadow files of the examples do against the 16 of `BombEditor`). Then `validate` checks every level and tileset file as the game reads it, `import` brings a Tiled or LDtk map in once, and the window opens a level in its tab, built as the game builds it, with its objects drawn by the sprites the launcher gives and as markers otherwise. In the game itself, its in-game editor follows a level: register a `LevelReloader` (a `LiveReloader` made from the key of the level, the level the game holds, its `LevelObjects` builder, its properties, the world and a `LevelGame` that sets a cell, builds the objects and swaps the level), give `LiveObjects.setLevel(key, definitions)` the definitions to place before the interface is opened, and the in-game `LevelMode` selects, drags, places and removes objects, every gesture one group of `LevelEdits` in the journal (example `LevelEditExample`; Fox Hop does it in its package-private `LiveLevel`, its monsters listed and moved, its cells painted, the level of its file given back when the play scene ends; test `LiveLevelTest`).
   - **Recipe: load a level of the engine's format in a game** (examples `LevelFileExample` and `LevelSceneExample`, test of each; the showcase game Fox Hop, class `Level`; REQ-EDIT-008, REQ-EDIT-004, REQ-DOC-001, ADR-0333, ADR-0392; `features/level-format.md`). A level is one JSON file written by the editor: tile layers (one line of text per row of cells), object layers, shapes and values, read into an immutable model, never into the game's own structures:
     1. read it once at load, with its schema of properties and the check of its objects: `Level level = LevelReader.load(resources, key, properties, check)` where `check` is `LevelObjects.check(resources, traits, kinds)`, so a wrong value of an object is refused here, at its file, line and path, and not when the object is built; a level that does not read is a startup error, never a half-loaded scene;
     2. build its tile maps: `LevelMaps maps = LevelMaps.create(level, group, resources)` gives one tile map per tile layer over the tileset files the level names, each loaded once, the maps named and owned by the game (give them to the tile collision, the renderer and the camera as the game gave the single map before);
     3. build its objects in the world of the game: `new LevelObjects(resources, traits, kinds, world).build(level)` builds each object of the object layers at its position, from its definition file or its registry id (`Registry<LevelObjectKind>.register(id, schema, factory)` for the kinds the game builds itself, such as the monsters of Fox Hop), the values of the object laid over its definition, and returns the IDs it built, which the game keeps to remove them when it builds the level again;
     4. read the shapes (triggers, patrols, coins) from the model with `Level` getters and keep the level as the game's single source of the layout: the game never writes it, only the editors do, and a game that follows the editor in a development build does it through `LevelReloader` (the recipe above, step 5);
     5. test it headless: read the level of the game's own file, build its objects in a world on the headless platform and check their count and positions, as `LevelSceneExample` does and as the `Level` tests of the showcase game do; the round trip of the file through the editor is checked by the build (`ShowcaseGameDataTest`).
   - **Recipe: attaching the editor to a running game** (examples `EditSessionExample` and `GameAttachmentExample`, test of each; the showcase game Fox Hop, classes `EditorAttach` and `DesktopAttach`, and `EditorSessions` of its Android application; REQ-EDIT-005, ADR-0402 to ADR-0408; `features/editor-attachment.md`). In a development build, the desktop editor attaches to the game while it runs: a value changed in the window is followed by the game at its next step, and a change made in the in-game editor comes back to the window.
     1. in the game, keep the session out of the shared code: a small interface of the game (Fox Hop's `EditorAttach`: `start(LiveEditor)`, `update()`, `close()`) is called by the code that holds the in-game editor, and its implementation, in a class created for a development build only, holds a `GameSession` of `edit-session` over the `LiveEditor` with a `SessionConfig` (the game id, its version, the name the search shows); start it with the transports of `SessionWay` when the in-game editor is created, `update()` it once per step on the runtime thread, `close()` it before the editor; a port in use is a `NetworkException`: log it and play on;
     2. the ways: on the desktop, UDP on `127.0.0.1` (`SessionWay.UDP.openGame(SessionWay.LOOPBACK, SessionProtocol.DEFAULT_PORT)`, port 19890); on a device, UDP on every interface (`SessionWay.EVERY_INTERFACE`), which a computer of the same network finds with `Game` > `Search games...`, and TCP on the device's `127.0.0.1` (`SessionWay.TCP`), which a computer reaches over USB after `adb forward tcp:19890 tcp:19890`, then attaches to `127.0.0.1`, port 19890, way TCP;
     3. the code: the session draws a pairing code of six digits, shown in the notice line of the in-game editor (`Attach: <code> (port 19890)`) and logged at the level `INFO` (read it on the device's screen: the log of Android hides that level by default); the window asks it in `Game` > `Attach...`, and the notice shows `Attached: <editor>` while the window is attached;
     4. attached, the window replays the game's journal on its documents and lists those that differ from the project, to send with `Game` > `Send project version` or to leave; `Game` pauses, resumes, steps and slows the world of the game; a group the game refuses shows in the problems panel;
     5. keep it out of a release: a packaged desktop game never creates the session (Fox Hop creates it with `--debug` and not packaged), its image holds no class of `com/b3dgs/lionengine/edit/session/` (`scripts/package-showcase.sh` leaves the JAR out and checks the image); on Android, put the class that starts the session in a source folder added with the development property only, with a class of the same name that starts none in the other, and link `edit-session` with the property only (the task `check<Variant>EditSession` of `android/showcase` fails otherwise); no engine module depends on `edit-session` (`scripts/check-modules.py`);
     6. test it headless over a `LoopbackNetwork`: an `EditorLink` joins the session with the code of the notice line, sends a group and sees the game follow at its next step, as `AttachTest` of the showcase does; on a device, `AttachDeviceTest` does the same over UDP and TCP.
   - **Recipe: letting players change a game** (examples `PlayerScopeExample`, `PlayerPatchExample` and `PlayerEditExample`, test of each; the showcase game Fox Hop, classes `MyMeadow` and `PlayerEditing`, test `PlayerMeadowTest`, device test `PlayerDeviceTest`; REQ-EDIT-005, ADR-0409 to ADR-0413; `features/player-editor.md`). A released game may let its players change what it allows, with the in-game editor of a player, their changes kept in their own storage, never in the files of the game:
     1. the scope: build a `PlayerScope` on the runtime thread, before the patches and the editor; allow the files whose `player-editable` parameters a player may change with `allowFile`, the levels with `allowLevel(level, definitions, operations, kinds)` (the objects a player may place, each a definition file or a registry id, the `LevelOperation`s among `PLACE`, `MOVE`, `REMOVE` and `VALUES`, and the registry of the kinds whose schema gives the values), a level of the player built from a shipped one with `addPlayerLevel(key, template)`, then `close()` it (`PlayerScopeExample`);
     2. the patches: create `PlayerPatches` over the save store of the game, the shipped `Resources`, the edit formats and the closed scope, and read the game files through `new Resources(patches.getProvider(), shipped)`: the provider placed first serves each patched document as the shipped one with the groups of the player replayed, so every reader of the engine loads it unchanged; a group that no longer applies after an update of the game is skipped and reported by `getReport(key)`, dropped at the next save; `reset(key)` brings the shipped document back (`PlayerPatchExample`);
     3. the editor: create the in-game editor of a player, `new LiveEditor(inbox, resources, formats, patches, strings, log)`: every group is checked by the scope, the inspector shows the `player-editable` parameters only, the level mode the declared operations and definitions only, and its controls bar undo, redo and close, labelled by the strings `edit.undo`, `edit.redo`, `edit.close`, `edit.refused`, `edit.remove`, `edit.place` and `edit.object.<name>` of the game, in each of its languages; closing it saves the patch (`PlayerEditExample`);
     4. in the game: give the player entries of the menu to play, edit and reset their level, and show the count of the lost changes (Fox Hop: "Play my meadow", "Edit my meadow", "Reset my meadow" after `OPTIONS`, the plural string `edit.skipped` under the ready message); the player editor is in every build, so a release links `edit-live` and never `edit-session` (ADR-0408); on Android the same code runs by touch, its patch in the application storage;
     5. test it headless as `PlayerMeadowTest` does (edit, place, close, a new game reads the change, a reset, a report after a changed template), and on a device as `PlayerDeviceTest` does (a crate placed by taps, the activity recreated, the crate in the level).
5. **Pitfalls**
   - World units are meters and seconds; pixels exist only at presentation (ADR-0001).
   - An extrapolated state is never reused as simulation input.
   - Closing and ownership of resources (REQ-RES-003); modules handling resources follow one convention for keys and release: normalized logical path keys, idempotent release (REQ-RES-004, REQ-RES-005, ADR-0007).
   - Caches, sheet groups and their handles belong to the runtime thread, the thread of their first operation: use them from scenes and inbox events, never from a loading worker or a platform callback, which get an `IllegalStateException` (ADR-0018, ADR-0055).
   - Audio completion callbacks (playlist advance) must not mutate simulation state from the audio thread (ADR-0004).
   - Not every capability exists on every platform; look it up on the platform object before using it (ADR-0020).
   - Objects created or removed during a step exist or vanish only at the end of the step (the flush, ADR-0030).
   - A game system runs at its slot only: a system that writes what a standard system reads (a velocity, the jump held flag) must take a slot before it, and one that reacts to its result (the collision events, `grounded`) a slot after it; do not keep a reference to a pooled trait instance across steps (ADR-0034, ADR-0085).
   - Read input through actions; a press is seen by exactly one step (ADR-0035).
   - Every data file is strict JSON with `format` and `version`; an unknown field is an error (ADR-0032).
   - Simulation randomness comes from the world's seeded generator, never `Math.random` or `java.util.Random` (ADR-0031).
   - Animation time advances in the update step only; a sprite emits render commands and never draws directly (ADR-0003).
   - Screen mode, display mode and filter requests are best-effort: read the effective result, delivered at the frame boundary, instead of assuming it (ADR-0002, ADR-0006).
   - Android compatibility of any added dependency or Java API (`android-compatibility.md`).
   - On Android the loop runs on the GL thread, not on the main thread: an Android callback of the game (a view listener, a broadcast) posts to the inbox instead of touching the game, and the game never blocks a frame waiting for the main thread (ADR-0018, ADR-0114).
6. **Earlier LionEngine versions** — nothing of their API is carried over, and no table maps it to this one: never reuse it from memory, and never read the tag `v10.0.0`, the previous engine line, to write code for this one. Use only the classes of this version's code, Javadoc and `api-index.md`.
7. **Where to look next** — `api-index.md`, Javadoc, `examples`, and complete small games built the same way in `lionengine-showcase`: Neon Rally (ADR-0104), Pearl Puff (ADR-0112), Fox Hop (ADR-0133), Star Moth (ADR-0148), Grim Hollow (ADR-0183, ADR-0188) and Bog and Bone (ADR-0272, ADR-0283). Each has its desktop launcher (`NeonRally`, `PearlPuff`, `FoxHop`, `StarMoth`, `GrimHollow`, `BogAndBone`, through the shared `DesktopLauncher`, which runs the game on the AWT platform or, with the launch argument `--lwjgl`, on the LWJGL platform, ADR-0138), its Android activity in `android/showcase` over the shared `ShowcaseActivity`, the same game played by touch (Bog and Bone from its batch 7; ADR-0145; Grim Hollow with a pad of virtual buttons, a finger that aims and the inventory screen by touch, ADR-0184), its platform-independent `Game` over the shared `ShowcaseGame`, holding what its scenes share, rules without devices or drawing, and a headless test of the whole game (`GameTest`). Pearl Puff shows a game on the object model: game traits and systems beside the standard position and collision traits, a game system reading the queries of the world, a tile map, the camera shake, and the thread rule of the image cache when the loop runs on its own thread (load everything the cache checks before the start). Fox Hop shows a side-scrolling platform game on the standard jump, gravity, movement, collision and lifetime traits: a level drawn in Tiled (a tile layer with one-way planks and an object layer of spawns) loaded with its objects, the block hits from the tile contacts and the stomps from the contact side, a background of parallax layers and of two planes in perspective, a tile map drawn with a palette per line and a water that tints and waves the bottom of its level (ADR-0301), game systems for the player and the monsters in their slots, the rules reading the collision pairs, a moving plank over a pit, a lift and a crate as objects of the collision roles of ADR-0210 (platform, solid and pushable: the fox rides them and pushes the crate, with no game code for the carrying or the pushing), the camera following the fox inside the level bounds, and a test proving the level can be played to its end. Star Moth shows a shooter where every object, shots included, is an object of the world: collision layers and masks instead of tiles, lifetimes for the shots, swept so that a shot meets a foe it crosses between two steps (ADR-0210), waves drawn by the seeded random generator of the world, sprite sheets with their named animations and a color template read from definition files, variants and hit silhouettes baked by the image cache, the rotation of the render commands, the time scale of the loop for a slow motion, a camera zoom towards a point, and analog actions read from the keys, a gamepad stick or a drag of the pointer. Grim Hollow shows a game with an inventory: a catalog file of items with their sizes, categories and attributes, a backpack, a belt that takes flasks only and an equipment of slots (`Bag`), the rules reading the attributes of what is worn (the damage and the effort of the weapon, the armor), the drops of the monsters and the pick up as plain `Item` objects carried by a game trait, the inventory screen of the engine drawn over the running world with panels from layout files, its listener turning a button, a used item and an item put outside the panels into actions of the rules, and the pointer press shared between the screen and the world, or, played by touch, the taps, long presses and carries of a finger turned into the presses of the screen, with its inspect mode for the descriptions; and a map seen from above: three tile layers of one Tiled map (`loadLayers`), the fighters sorted by depth between two of them, a distance field of `pathfinding` leading every monster to the player, and sheet animations chosen by pose and side. Its update (ADR-0188) shows a level built in code as the same three layers and objects (`Wilds`, with a flood fill that leaves no place out of reach, drawn in tile maps created with the assets because the loop of a platform runs on another thread than the loader), the point objects of a Tiled map used as scenery with their own collision boxes beside the solid tiles (`Field`, a `ShapeQuery`), a pool of projectiles whose way of each step is a ray cast against the walls, the barrels and the monsters (`ShotPath`: `RayCaster` over a `ShapeQuery` of the walls, `Ray.circle` for the rest, ADR-0210), a character drawn as layers of sheets sharing their cells (`Puppet`), a weather drawn on its own layer, and option pages with a key capture. Bog and Bone (its batch 1) shows a real-time strategy game moving many units: four tile layers of one Tiled map auto-tiled at load and a random map written into layers created with the assets, a passability grid that is both the `CostGrid` of the searches and the `ShapeQuery` of the collision, the orders of the player checked by the rules at the next step, the destinations of a group from a `CostField`, a queue of path searches sharing a budget of cells a step (`GridPathFinder` `search` and `resume`), each unit steered along its path and kept apart from the others through a `NeighbourGrid`, the minds of the units on one `StateMachine`, a selection by click, box and groups, a camera scrolled by the keys and the edges of the frame, and its own cursor drawn over the world, the system cursor hidden (`SystemCursor`).
