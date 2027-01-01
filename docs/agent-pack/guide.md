# Guide: how the engine works, then building a game

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

# How the engine works

**Status: VALIDATED — plain-language summary of the architecture. The rules are in the feature pages and the contracts; when this page disagrees with them, correct it (`documentation.md`, "When documents disagree").**

LionEngine is a Java library for 2D games. A game uses it to run a loop, show images, play sounds, move objects and read the player's input, on desktop, on Android, on iOS and in a web page, with the same game code.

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
    ios["iOS: view, touch, gamepad, audio queue"]
    web["Web: canvas, keyboard, mouse, touch, gamepad, Web Audio"]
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

The shared modules start one thread by themselves: it decodes the streamed music while some plays, and never touches the game state.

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
  Running --> Exited: exit, resources released, applied between turns
  Exited --> Entered: may come back
  Exited --> [*]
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

The game reads actions such as "jump" or "move left", not keys. A table binds keys, buttons, sticks or touch to actions, so players can rebind them and the same code works with a keyboard or a gamepad (on desktop, gamepads are read through SDL3). A quick tap is always seen by exactly one step, and losing the window focus releases everything held. Several gamepads can play for the same player: a button stays held as long as one of them holds it.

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
- Network play in detail: `features/network.md` and `features/multiplayer.md`; a match in lockstep: `features/lockstep.md`; web servers: `features/web-requests.md`.
- Rules for contributors and agents: `../AGENTS.md`.
- Every contract in detail: `architecture/contracts.md`; modules: `architecture/modules.md`.
- What must be verifiable: `requirements.md`; why: `decisions/`.
- The rules of each feature, and what is not done: `features/`.
- Building a game: `game-development-guide.md` and `api-index.md`.

# Guide: building a game with LionEngine

**Status: VALIDATED. It holds no code; each recipe names its compiled example. Do not complete it from memory of other engines or earlier LionEngine versions.**

Audience: a developer or an AI agent writing a game on top of the engine, who has never seen this API.

## Rules for this guide

- The code is in the compiled examples of the `examples` module (REQ-DOC-001). No snippet is written by hand here: a hand-written snippet drifts and misleads agents.
- Keep it short: a path from "nothing" to "a small game", not a reference. The reference is the Javadoc; the lookup table is `api-index.md`.
- Each section names the example it comes from. Outside the numbered recipes, what the row of the index says is not repeated here.

## Starting a game in its own repository

A game is a repository of its own that uses the public API of the engine only (ADR-0540).

1. Copy the template repository `b3dgs/sample-project`, then name the game: `python3 -I scripts/rename-project.py stellar-rush com.example.stellar "Stellar Rush"`, with `--repository OWNER/REPO` once the repository is known. Describe the first scene in its `docs/game.md`.
2. Install the engine at the pinned revision, `bash scripts/install-engine.sh`, then build: `mvn clean verify`. The pin is `ENGINE_REF` of `scripts/engine.env`, a commit of the engine.
3. Write the rules and the scenes in the module `game`. The modules `desktop` and `editor` hold the desktop launcher of the game and the launcher of its data editor, which is never shipped; the Gradle builds `android/`, `ios/` and `web/` compile the sources of `game` with their own launcher.
4. Take the engine versions from `lionengine-bom`, imported once in each build, and name each engine module without a version:
   - Maven: in `dependencyManagement`, the artifact `lionengine-bom` of the group `com.b3dgs.lionengine`, `<type>pom</type>` and `<scope>import</scope>`;
   - Gradle: `implementation(platform("com.b3dgs.lionengine:lionengine-bom:<version>"))`. The Android, iOS and web frontends (`launcher-android`, `launcher-ios`, `launcher-web` and those they bring) are source modules of the engine checkout, outside the list.
5. Launch the desktop game with `DesktopLauncher` of `lionengine-launcher-desktop`, the Android one with `GameActivity`, the iOS one with `GameApplication` and the web page with `WebLauncher` (recipe "launch the game" below).
6. Read the engine in the agent pack of the pinned revision, the skill `lionengine` of the repository, never in an engine checkout. The pack is copied by `python3 -I scripts/engine-pack.py`, never edited; the build fails while the pack and the pin disagree.
7. At the start of each task, compare the pin with the head of the engine, `git ls-remote https://github.com/b3dgs/lionengine refs/heads/main`. When the engine is ahead, move the pin in a commit of its own (`scripts/engine.env`, `install-engine.sh`, `engine-pack.py`), build and follow the API changes, then do the task.
8. A capability the engine lacks is an issue of the engine repository, template "Engine change request": the need, the code that shows it, the pinned revision. The game does not work around it first.

The rules of code, of tests and of merge of such a repository are in its `AGENTS.md`. Lionheart Remake (`b3dgs/lionheart-remake`) and Swell Window (`b3dgs/swell-window`) are two games with this shape.

## Outline

1. **Prerequisites** — JDK 21 or later and Maven 3.9 to build, Java 21 for the code of the game, a Java 21 or later runtime (ADR-0393); the engine at the revision the game pins ("Starting a game in its own repository" above). What a launcher script or a package must know:
   - LWJGL (the OpenGL window, and the gamepads of every desktop window) needs no JVM option on a Java 21 runtime. On a later one, `-Djdk.util.jar.version=21` keeps its bindings that allocate nothing, and `--enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow` silence the JDK warnings; a JDK 21 refuses the last option and does not start.
   - On macOS the OpenGL window needs `-XstartOnFirstThread` and launches from `main` itself; the AWT window deadlocks with that option, so a game that offers both passes it for OpenGL only. A game in the OpenGL window never calls `java.awt` there, not even for the size of the screen: it reads `platform.getEffectiveResult().effective().displayMode()` in its factory, then calls `setLogicalSize`. A graphics card and a physical gamepad were never tried on a Mac.
   - On Windows the AWT window needs `sun.java2d.d3d=false`, which `AwtPlatform` sets by itself; a game that uses AWT before it creates the platform (a splash window) passes `-Dsun.java2d.d3d=false`, without which the window turns black after leaving full screen.
2. **Hello engine** — the shortest game: its options, `LaunchOptions.of(title, width, height)`, and a factory that creates its first scene from the `GameContext` it receives, both given to the launcher of a front-end, which opens the window, runs the loop and releases everything. *Example: `MovingRectangleDesktop`, region `hello-launcher`, which `MovingRectangleLwjgl` launches with OpenGL.* A game that must create its platform itself wires it with `GameWiring` of `composition` (example `DesertRunDesktop`, region `hello-wiring`); the loop wired by hand is `GameLoopExample`.
3. **Concepts, in order of use** — start with `how-the-engine-works.md`; then runtime and game loop, scenes, resources and definition files, graphics (sprite, animation), the scenery of a level (backgrounds, parallax, floors in perspective, depth layers, waters, themes: the optional module `lionengine-scenery`), world and objects (ECS), tilemap, camera, input, audio.
4. **Recipes** — one short, tested recipe per common task. A line that names an example only is explained by its row in `api-index.md`: search the name of the example there for the calls, the units and the pitfalls.
   - **Launch the game** on every front-end with the same options and the same factory (example `LaunchExample`, test `LaunchExampleTest`):
     1. depend on `launcher-desktop`, which opens the OpenGL window where the machine gives it and the AWT one elsewhere (or `launcher-awt` or `launcher-lwjgl` alone), `launcher-android`, `launcher-ios` or `launcher-web`: each brings the platform, the renderer, the input, the gamepads, the sound output and the saves of its front-end;
     2. write the options once: `LaunchOptions.of(title, width, height)`, then `withIcon` (`WindowIconExample`), `withDisplay`, `withUpdateRate`, `withStorage("my-game")` to keep its saves, `withLog`, and what the row "Launch a game in a desktop window" lists;
     3. write the factory `Scene create(GameContext context)`: `context.addInput(state)` plays an input state with every device and advances it at each step (a scene that calls `advance()` itself attaches the devices itself instead), `context.getAudio()`, `context.getSaves()`; a scene draws with `context.getRenderer().getTextureStore()` and `context.getWiring().getCommands()`; `context.onClose(task)` releases what the scenes share. Return the first scene, or start a scene flow on `context.getWiring()` and return `null`;
     4. launch: `DesktopLauncher.launch(options, factory, args)` from `main`, on the main thread, where `--awt` forces the AWT window; it returns once the window is closed;
     5. test the whole game headless: a `GameLaunch` on a `HeadlessPlatform`, a `RecordingBackend` and a `ControllableClock`, started with the same factory;
     6. to draw over every scene from one place (a debug view, a fade), set a `LoopHook` on `context.getWiring()`: its `beforePresent` adds its commands on a layer above theirs (`FrameBarExample`);
     7. a game in the AWT window alone that reads no gamepad leaves LWJGL and its natives, about 12 MB, out of its package: `withGamepads(false)` in its options, and an exclusion of the group `org.lwjgl` (artifact `*`) on its dependency on `launcher-awt`.
   - **On each other front-end**, the scenes of the desktop are unchanged:
     - Android (`MovingRectangleAndroid`): extend `GameActivity`, `createOptions()` (a display request in `FULL_WINDOW`, a `Log` on an `AndroidLogSink`) and `create(context)`; the title and the icon come from the manifest, which declares `android:configChanges`. Files: the assets of the application, `new Resources(new AssetProvider(getAssets(), "folder"))`, with a `BitmapFactoryDecoder` for each image extension other than `png` and `gif` (`DesertRunAndroid`). Touches are pointers, and the back key closes the game unless `KEY_BACK` is bound (`TouchTargetsAndroid`); keep the touch controls clear of the gestures of the system (`SafeAreaExample`); sound with `context.getAudio()` (`SoundCheckAndroid`);
     - iOS (`IosExamples`): extend `GameApplication`, `createOptions()` and `create(context)`; read the files with `ClassPathProvider`, a JPEG with `CoreGraphicsDecoder`. `iosCheck` runs on any system, the application itself needs macOS with Xcode (`features/ios-frontend.md`, "Building an application");
     - the web (`WebExamples`): `WebLauncher.launch(options, factory)` in `main`; open the files beside the page with `WebFiles.open("assets")`, load them all with `preload(WebLauncher::showProgress)`, and give the result to `new Resources(files)`; a JPEG needs `cache.setDecoder("jpg", new BrowserImageDecoder())`. Never catch a `NullPointerException`, an `ArrayIndexOutOfBoundsException` or a `ClassCastException`: the JavaScript build does not throw them. The Java library of TeaVM has defects that the tests of the JVM do not see: play the game in its page too (`features/web-frontend.md`, "Building an application").
   - **Images**: share them between scenes (`ImageCacheExample`, `SpriteSharingExample`), pack those of a scene into a few textures (`AtlasExample`), or when the game is built (`PackedAtlasExample`), cut a sheet (`SpriteSheetExample`) or load it from its definition file (`SheetLoaderExample`) or from Aseprite (`AsepriteExample`), load behind a loading screen (`LoadingScreenExample`).
   - **Sprites**: display one (`SpriteExample`), tint, fade or flash it (`ColorTransformExample`), team colors (`TeamColorExample`), animations (`AnimationDefinitionExample`, `AnimatorExample`, `AnimatedSpriteExample`), a figure made of parts that move by their joints (`SkeletonExample`, `features/skeleton.md`).
   - **Particles** (`features/particles.md`): one emitter per effect from its file (`ParticleLoaderExample`), or all those of a scene in a `ParticleBank` (`ParticleBankExample`); a ground they bounce or stay on (`ParticleGroundExample`), the floors of a level (`ParticleFloorExample`), the wind (`ParticleWindExample`), a rain or a snow over the view (`PrecipitationExample`).
   - **A map and a camera**: load a map (`TileMapLoadExample`), scroll (`CameraFollowExample`; keep one `CameraView` and sample it once at the start of each frame), keep several points in view (`CameraFramingExample`; `features/camera.md`).
   - **A small platformer** with the ready-made scene of `composition` (`PlatformGameExample`, test `PlatformGameExampleTest`): take `context.getWiring()`, read the level with `TiledMapLoader.loadLayers`, and the images and sounds yourself (you own and release them); build the world with the standard traits and a control system before the jump system, a camera following the hero through `WorldFollowLookup`, then `WorldScene.builder(...)` with the tile map and the collision system, the background layers, the music, the step hook and the drawing of your objects.
   - **The standard systems** (`PipelineExample`, test `PipelineExampleTest` with a `ControllableClock`): register the trait types **first**, `world.register(Transformable.TYPE)` and the others, then create the systems from the world and add each one, `world.addSystem(new MovementSystem(world))`: a system reads its storages when it is created, so a required type registered later is an error and an optional one (`Jumpable`, `Gravity` or `Lifetime` for some systems) is not seen. Place an object with `transformable.place(x, y)` when it is created or teleported, and draw it at `getX(alpha)`, `getY(alpha)`. A system that creates an object from a definition places it at once through `transformables.getStaged(id)`.
   - **Collisions**: overlapping objects (`CollisionExample`), stand on a map with `collision.setTiles(map)` (`TileSidesExample`, `LandingExample`), shots (`ProjectileExample`: a `ProjectileSystem` is registered to the collision three times, `addCollisionListener`, `addSolidContactListener` and `addTileContactListener`).
   - **Text**: a font (`BitmapFontExample`) and a box of text (`TextBoxExample`); the font is shared and never changes, each drawer keeps its `TextStyle`.
   - **Sound**: a short sound (`ShortSoundExample`), its variants (`VariantSetExample`), a music and a playlist (`LongSoundExample`), volume and pause (`AudioControlsExample`), OGG Vorbis or MP3 (`OggVorbisExample`, `Mp3Example`). Keep the `LongSound` of a music, prepare it at the entry of the scene, and stop or release it before the backend is closed. The game runs the same code on a machine without sound.
   - **Input**: actions and bindings (`InputDesktop`, `InputLwjgl`), gamepads (`GamepadDesktop`, `GamepadLwjgl`), several players, touch. A launcher gives the devices.
   - **Display**: screen modes, display modes and window size (`ScreenModeExample`, `DisplayModeExample`, `WindowSizeExample`), a filter with a shader of the game (`CrtLwjgl`), a libretro shader or preset (`LibretroExample`, `LibretroLwjgl`): give the shader files with `LaunchOptions.withShaders(resources)`, register the filter on `context.getRenderer()` in the factory, and offer it in a menu only when `backend.prepare(filter)` answers `true`. The engine ships no libretro shader: a game brings its files with their source and license.
   - **Run the game headless in a test** (test `HeadlessGameTest`): `new HeadlessGame(width, height, scenes, scenes)` of `test-support`, `start()`, then `run(n)` for exactly `n` steps.
   - **Recipe: data-driven objects** (example `HeroDefinitionExample`, world `DefinedHero`; test `HeroDefinitionExampleTest`). Describe an object in a `lionengine.object` file instead of code:
     1. register the trait types in the world as for hand-built objects, then create a `TraitFactoryRegistry` for the world: `StandardTraits.register(registry)` registers all the standard ones (`lionengine:transformable`, `lionengine:movable`...); a game trait of its own namespace (`game:patrol`) adds its own `TraitFactory` (`ObjectDefinitionExample`);
     2. write the file: `"format": "lionengine.object"`, `"version": 1` and `"traits"` mapping each id to its parameters, named as the fields in lower camel case and in world units; omit a parameter to take its default, give the required ones (the gravity acceleration, the jump impulse, the collision box size, the lifetime duration); `"comment"` is allowed;
     3. read the file once (open it through `resources`, parse it with `JsonReader`, pass it to `ObjectDefinition.read`), keep the definition, and call `create()` for each object: it returns the pending object ID, whose traits appear at the next flush;
     4. state the systems own is not a parameter (the previous position, `grounded`, the jump held flag): a file naming it, a typo or an invalid value is a `DefinitionException` with the file, line, path, id and parameter.
   - **Recipe: a game-defined trait and system** (example `PatrolExample`: `Patrol`, `PatrolSystem`, world `Patrolling`; test `PatrolExampleTest`). Write it as the standard traits of `traits` are written:
     1. the trait is a data-only class: private fields with accessors in world units, each setter refusing an invalid value with an `IllegalArgumentException`, and its step logic in a package-private method that the system calls (`Patrol.walk`);
     2. it has a public `TraitType` constant `TYPE` whose `create` returns an instance in its reset state and whose `reset` brings an instance back to it, since the world pools and reuses instances; an instance is never kept after its removal;
     3. each world registers it once with `world.register(Patrol.TYPE)`, as the standard types, and gives it to objects with the returned storage;
     4. the system implements `SlottedSystem`, is created with the world, from which it reads its storages (`world.getStorage(Patrol.TYPE)`), creates its one query at construction and one `TraitReader` per trait type with `storage.createReader(query)`, and reads `reader.get(i)` in its loop over the positions of the query (`query.getId(i)` when it needs the ID);
     5. its public `SLOT` constant, returned by `getSlot()`, is taken in the ranges of a game: input and intent below 1000, decisions that set velocities between 1000 and 2000, reactions to collisions between 4000 and 5000, bookkeeping after 5000;
     6. it allocates nothing per step, names no other system, and communicates only through the trait data, read and written in slot order.
   - **Recipe: an inventory screen** (example `InventoryDesktop`, scene `InventoryScene`; test `InventoryDesktopTest`; the steps alone: `InventoryPanelExample`, `InventoryUiExample`; screen capture). Show the inventories of `inventory` and let the player handle them with the pointer:
     1. describe the items in a `lionengine.items` catalog file (`ItemCatalogLoader(resources).load(key)`), and each panel in a `lionengine.panel` file: its size, an optional background image, its grid areas, its slot areas (named as the equipment slots) and its button areas, in pixels of the frame; load it with `PanelLayoutLoader(resources).load(key)`;
     2. in the `enter` of the scene, create a `SheetGroup`, a `BitmapFont` from it and an `InventoryStyle(new UiTheme(font))`; create each `InventoryPanel(layout, style, catalog.getDefinitions(), cache)`, place it with `setPosition(x, y)`, `bind(gridId, inventory)` each grid and `bind(equipment)` the slots; a heads-up display is a panel with a button area and no grid;
     3. create the screen `new InventoryUi(style, catalog, listener, cache, textures)` and `add(panel)` each panel, the last added on top; the listener decides what the buttons do (`onButtonPressed`: open a panel with `setVisible(true)`, `inventory.sort()`), what a used item does (`onItemUsed`: open a pouch by binding `item.getContent()` to a panel), and whether an item pressed outside the panels is taken (`onItemOffered`: `true` to throw it away);
     4. each update step, after `InputState.advance()`, fill one `UiInput` as for a menu, `UiActions.pointer(primary).fill(input, uiInput, hover)` then `uiInput.setSecondaryPressed(input.wasPressed(secondary))`, call `ui.update(uiInput, input.isDown(split))`, and ignore the press for the world when it returns `true`; `ui.cancel()` puts the held item back before a panel closes;
     5. each frame, call `ui.render(commands, frameWidth, frameHeight, layer)` with layers above the game's: panel `i` on `layer + i`, then the held item and the description; give `setDescriber` an `ItemDescriber.createDefault(catalog, texts)` for the language of the player, and switch `setInspect(true)` on a touch screen, where a tap shows the description instead of picking the item;
     6. in `exit`, `close()` the screen and each panel and release the sheet group; `InventoryWriter` and `InventoryReader` over the catalog save the content (`InventorySaveExample`).
   - **Recipe: menus** (example `MenuDesktop`, scene `MenuDemoScene`; test `MenuDesktopTest`; the steps alone: `MenuExample`, `ValueWidgetsExample`, `ListExample`; screen capture). Build title menus, option pages, lists and dialogs with the widgets of `ui`, played with the keys, a gamepad, the mouse or a finger:
     1. bind the actions of the menus in the `Bindings` of the game: the four directions to the arrows, the D-pad and the left stick (`"-GAMEPAD_AXIS_LEFT_Y"` for up in a bindings file, `StickMenuExample`), `confirm` to enter, space and the gamepad button A, `back` to escape, `Key.BACK` (the Android back key) and the gamepad buttons B and start, the pointer to the left mouse button;
     2. describe the look in a `UiTheme(font)` and its `with` methods: the scale, the padding, the colors of each state, the value markers, and a frame image per state with `withImage(state, new NineSlice(key, left, top, right, bottom))`, whose corners stay sharp;
     3. in the `enter` of the scene, create `new UiScreen(theme, cache, textures)`, set its listener, create each page with `new Page(screen)`, `add` its widgets (`Label`, `Button`, with its target page for a button that opens one, `Toggle`, `Choice`, `Slider`, `ListBox`), place them in pixels of the frame with `column` (or `row`), and `open` the first page. A dialog over a page is a page with a frame (`setFrame`) and `setOverlay(true)`; a dialog over the game is a second screen. A text to type is a `TextField`, the screen being given the platform with `setPlatform` (`TextFieldExample`); a widget the module lacks extends `CustomWidget` (`CustomWidgetExample`); in Arabic or Hebrew, `setMirror(frameWidth)` turns the whole screen the other way round (`MirroredMenuExample`); the pages may be written in a file laid out in the desktop editor (`PagesExample`, `features/interface-pages.md`);
     4. each update step, after `InputState.advance()`, fill one reused `UiInput` with a `UiActions` that names the seven actions of the menus: `actions.fill(state, input, hover)`, `hover` `true` for a mouse and `false` for a finger; then `screen.update(ui, stepSeconds)` returns `true` when the pointer is over the menu, so the game ignores that press for its world;
     5. give a button its action with `setAction` (`resume.setAction(screen::closePage)`), or act in the listener: `onActivated` for a button, `onChanged` to apply a setting at once (a volume, the fullscreen), `onBack` on the first page (leave the menu or resume), `closePage()` for a return button, `closePages()` for the title page;
     6. each frame, call `screen.render(commands, layer)` above the layers of the game; in `exit`, `close()` each screen, which releases its images.
   - **Recipe: a scene in depth (2.5D)** (examples `DepthSceneDesktop`, `DepthCorridorDesktop` and `DepthFlightDesktop`, each with its OpenGL twin `...Lwjgl`; tests `DepthSceneExampleTest`, `DepthCorridorExampleTest`, `DepthFlightExampleTest`; the corridor, the flight). Place ordinary sprites and background layers in a world with a third coordinate, and let one projection give each its place, its size and its order:
     1. think in meters: X to the right, Y up, Z away from the viewer, the floor at `y = 0`. Create `Projection projection = new Projection(320, 180, 20.0)` with the logical frame in pixels and the width of world, in meters, that crosses the frame at the reference depth: here 16 pixels per meter, the scale to draw the art at. By default the vanishing point is the center of the frame and the reference depth the view width: a sprite 20 m away has its authored size, twice at 10 m. `setReferenceDepth` changes the field of view, `setVanishingPoint` the horizon, `setRange` the nearest and farthest depths drawn (1.25 m and 1,280 m here);
     2. depend on `lionengine-scenery`, create `DepthLayer scene = new DepthLayer(projection, capacity)` and add each object once, `int handle = scene.add(sprite, x, y, z)`: the middle of its bottom edge stands on that point (`scene.setAnchor(handle, 0.5, 0.5)` for its center);
     3. give each far background a distance in meters from the camera, instead of a factor, when it is drawn; draw the ground from an image seen from above, `DepthFloor ground = new DepthFloor(projection, image, texelsPerMeter)`, rendered before the depth layer (`DepthFloorExample`);
     4. each frame: `projection.setCamera(x, y, z)`, interpolated with `alpha` when it moves (`setCamera(camera, alpha, z)` follows the 2D `Camera`, `DepthCameraExample`; `setCameraDolly(camera, alpha, z)` moves back instead of zooming out, `DepthDollyExample`), `mountains.render(commands, projection, 400.0)` for a `ParallaxLayer` 400 m away, then `scene.render(commands)`;
     5. move the camera or the objects, never a scale: a `Tween` on the depth of the camera walks through a corridor, `scene.setPosition(handle, x, y, z)` moves an object. An object that must not look larger must not come nearer;
     6. for the objects of a world, register `Depth.TYPE` beside `Transformable.TYPE`, add `new DepthCaptureSystem(world)` beside `TransformCaptureSystem`, and give each object a `Depth`, placed with `place(z)` (`setAnchor(0.5, 1.0)` for an object placed by its feet). `DepthObjects objects = new DepthObjects(world, transformables, depths, scene)`: `objects.attach(id, sprite)` where the object is created, `objects.update(alpha)` each frame before `scene.render(commands)`; an object removed from the world leaves the picture by itself, and one you take out leaves with `objects.detach(id)`, never `scene.remove(handle)`;
     7. dress the picture: `setDepthCue(start, end, tint, alpha)` fades the far objects, `setScaleStep(1.0 / 16.0)` rounds the scale of pixel art, `scene.setScale(handle, x, y)`, `setTint` and `setAlpha` change one object (ask `objects.getHandle(id)` again rather than keep it), `setLayer` puts the scene between the other layers;
     8. objects that must hide each other belong to one depth layer; the camera always looks along +Z; an object passing the near limit disappears. Test a scene headless from its render commands.
   - **Recipe: raster effects** (examples `RasterEffectsDesktop` and its OpenGL twin `RasterEffectsLwjgl`, scene `RasterEffectsExample` with `RasterTiles` and `RasterHero`; test `RasterEffectsExampleTest`; a frame). Change the colors of sprites and tiles line by line of the screen, and shift the lines of the picture, as the games of the Amiga did with their Copper: a sky gradient, a water surface, a wave. The art is drawn once, with few colors:
     1. draw a palette image for each art that changes color: a PNG file whose first row holds the colors of the art to replace (at most 255) and each next row one set of colors that replaces them; load it with `new RasterPaletteLoader(resources).load(key)`;
     2. once, for each image drawn with it: `IndexMap map = cache.bakeIndexMap(image, palette)` and `LinePalette colors = new LinePalette(textures, palette, frameHeight)`; then `sprite.setRaster(map, colors)`, `tileMap.setRaster(map, colors)`, or `layer.setRaster(map, colors)` for a background (`RasterBackgroundExample`). Give each kind of object its own line palette: the gradient of the tiles then leaves the hero alone;
     3. each frame, before the present, write a `LineProgram` of the height of the frame: `clear()`, then segments, each overriding the ones before on its lines: `bands(startLine, bandHeight, firstRow, rowCount)` for a gradient, `split(line, row)` for everything from a line down; then `colors.resolve(program)`. After `program.setCameraY(cameraLine)` the lines given are world lines, so a gradient stays on the level when the camera moves;
     4. for the lines of the picture, one `LineScroll` of the height of the frame: each frame `clear()`, `wave(fromLine, toLine, amplitude, wavelength, phase, linesPerStep)` (or `steps`, `mirror`, `rows`), then `scroll.render(commands, layer)`, which moves everything drawn up to that layer. Draw the heads-up display at a higher layer;
     5. for hours that follow each other, make a `ThemeCycle` from the themes (`ThemeCycleExample`); `setLight(argb)` dims or colors everything a theme gives, for a cloud cover or a flash of lightning;
     6. when the scene ends, `close()` each line palette and `release()` each index map.
   - **Recipe: a shader on one sprite, a mesh, a texture drawn into** (examples `DissolveExample`, `FlagExample`, `GroundExample` and `MinimapExample`, drawn together by `MaterialPanel`; test `MaterialExamplesTest`):
     1. write the effect as one function `vec4 shade(vec2 pixel, vec4 color)` in a `.frag` file, and the same in Java as a `CpuShader`, which a game never drawn by the AWT renderer may leave out;
     2. give the files with `LaunchOptions.withShaders(resources)`, register the `CustomShader` once with `context.getRenderer().registerShader(shader)`, and call `prepareShader(shader)` while loading;
     3. each frame, set the values of a `Material` (the time and the amount of the effect are parameters) and give it to a `Sprite`, a `Skeleton` or an entry, which copies the values;
     4. to bend a picture, move the vertices of a `Mesh.grid` before the entries of the frame, then `commands.add(...).mesh(mesh, wrap)`: one mesh for each shape drawn in the frame. A sprite with a raster keeps its palette per line with a material and on a mesh: a ground in perspective is then one entry (`GroundExample`);
     5. to draw once what does not change, `createTarget(width, height)`, then `draw` when the content changed or `isDrawn` is `false`; `drawOver` leaves marks. Release the texture at the end.
   - **Recipe: lights that stop at the walls** (example `CaveExample`; test `ShadowExamplesTest`; a frame):
     1. each frame, after the entries of the world, `commands.lighting(worldLayer, ambient)` then one `commands.light(...)` per lamp, in pixels of the frame; `.lightSize(4.0F)` after a light gives soft shadows, `.lightShadows(false)` a glow that nothing stops;
     2. for the walls of a level, one `TileShadows` for the map, then `walls.render(commands, x, y, width, height, margin)` after the lighting, with the rectangle given to the map and the largest radius of the lights as the margin: the tiles that are `SOLID` for the collision stop the light. An isometric or hexagonal map gives its view and the height of its walls on the image, `new TileShadows(view, 16)` (example `IsometricMapExample`);
     3. for an object, one `Occluder` made once (`Occluder.rectangle(...)`, or an outline a little smaller than the picture), placed each frame where the object is drawn: `commands.occluder(shape, x, y, degrees)`;
     4. draw what must stay bright, such as the heads-up display, on a higher layer.
   - **Recipe: a floor in perspective** (examples `PerspectiveFloorDesktop` and `PerspectiveFloorLwjgl`; test `PerspectiveFloorExampleTest`; a frame). Show a floor, or a ceiling of clouds, that goes away to the horizon and loops forever, from one image drawn in perspective:
     1. draw the image in perspective: its row `0` is the far edge of the plane and its last row the near edge, one image row per screen row (the example uses 256 by 96 pixels for a plane 640 pixels wide); anything that repeats along a row repeats every image width. Keep it loaded: the layer refers to it;
     2. create `PerspectiveLayer floor = new PerspectiveLayer(image)`, then `setOffset(0, top)` (the screen row of its far edge), `setLayer(layer)`, `setScale(scaleTop, scaleBottom)`, how many frame pixels a texel covers at the far edge and at the near edge (their ratio is the depth of the view), and `setFactor(nearFactor, 0)`, the speed of the near edge relative to the scroll. Start from `0.5`, `2` and `1` and tune by eye, as the example does with its keys;
     3. for a ceiling, a second layer with `setOrientation(PerspectiveLayer.Orientation.CEILING)` and, for clouds that move by themselves, `setDrift(pixelsPerSecond)` with `ceiling.update(stepSeconds)`; for a camera that also moves in depth, use `DepthFloor` instead;
     4. each frame, `floor.render(commands, scrollX, scrollY, width, height)`, once per layer: a split screen takes one layer per view over the same image;
     5. the place of a plane is computed from the absolute scroll, so changing `scaleBottom` or `nearFactor` in play moves the whole plane at once. Give with the change the scroll the last frame showed, `floor.setScale(scaleTop, scaleBottom, scrollX)` and `floor.setFactor(nearFactor, 0, scrollX)`, to keep it in place. To put an object on the plane, read `getRowScale(row)` of the row under its feet.
   - **Recipe: keep the settings and the keys between runs** (example `SaveOnBackgroundExample`, test `SaveOnBackgroundExampleTest`):
     1. take the store of the launcher, `context.getSaves()`, kept under the name given to `LaunchOptions.withStorage`. On a machine without a folder to write, the game runs the same code, its saves are lost when it ends, and `store.isOff()` lets its menu tell the player;
     2. hold the settings in a record and write its `SaveCodec`: one JSON object with `"format"` (your own text, such as `"mygame.settings"`), `"version"` (an `int` from 1), then one member per option, an enum by its name and the keys as an array of `KEY_*` names, never by code. Declare each member once, as a `Parameter` of a `Schema`: `LEVEL.write(writer, value)` writes it, and `LEVEL.readOr(file, fallback, log)` reads it, a wrong value giving the fallback without losing the other members. Check yourself what a schema cannot know, such as a screen size the monitor lacks;
     3. create `new SavedDocument<>(store, key, codec, defaults, log)` before the first menu: it reads the file at once, falls back to the backup copy, then to the defaults, and never stops the game. Give it a `refusedKey` to keep the content of a refused file, such as one of a newer version of the game, and ask the player before a new game replaces the only copy (`SaveOnBackgroundExample.isProgressAtRisk`). Call `set(value)` and `save()` at checkpoints, never during play; `attach(platform)` to save on the background event too, and `detach()` when the game ends;
     4. in a test, give the game a `SaveStore` over a `MemoryProvider`, change an option, start the game again over the same provider and check that the option came back.
   - **Recipe: load a level of the engine's format in a game** (examples `LevelFileExample` and `LevelSceneExample`, test of each; `features/level-format.md`). A level is one JSON file written by the editor: tile layers, object layers, shapes and values, read into an immutable model:
     1. read it once at load, with its schema of properties and the check of its objects: `Level level = new LevelLoader(resources).withProperties(properties).withCheck(check).load(key)`, `check` being `LevelObjects.check(resources, traits, kinds)`, so that a wrong value is refused here, at its line, and not when the object is built;
     2. build its tile maps: `LevelMaps maps = LevelMaps.create(level, group, resources)`, one per tile layer (`getMap(name)`, `update(stepSeconds)`, `close()`). Give the map that collides to the collision, `collision.setTiles(map)`, and its marks, `maps.getMarks(name)`, with `setMarkQuery`. A game on `WorldScene` gives them all in one call, `level(maps, "ground", collision)` of its builder, then `scene.setLevel(maps, "ground")` for another level;
     3. build its objects: `new LevelObjects(resources, traits, kinds, world).build(level)` builds each one at its position, from its definition file or its registry id (`Registry<LevelObjectKind>` for the kinds the game builds itself), and returns their IDs, which the game keeps to remove them;
     4. read the shapes (triggers, patrols, coins) from the model: the game never writes it, only the editors do;
     5. test it headless: build the objects of the file of the game in a world and check their count and positions, as `LevelSceneExampleTest` does.
   - **Recipe: extending the editor for a game** (example `BombEditor`, test `BombEditorTest`; `features/desktop-editor.md`). The desktop editor opens the data folder of a game in a window and shows its own types through their schemas, with no editor code in the game:
     1. in a launcher module that depends on `editor-swing`, never in the game itself, write an `EditorExtension`: `register(EditorRegistry)` calls the registration code the game already uses for its trait factories (over `registry.getWorld()`), declares the actions of the game with `registry.addActions(Game.getActions())` and the resource root of its data with `registry.addRoot(Game.class)` or its path;
     2. give the scale of the game, the logical pixels per meter of its camera at zoom 1, `registry.setPixelsPerMeter(Game.WIDTH / VIEW_WIDTH)` (16 by default, 1 for a game whose unit is the pixel; for levels, the width in pixels of a tile divided by its width in meters), and for each object file drawn with a sprite, its sheet and its animation: `registry.addObjectSprite(new ResourceKey("objects/hero.json"), new ResourceKey("hero.json"), "walk")` (`features/object-editors.md`, "Data of the game");
     3. for each format of the game, its kind and its readable name, `registry.getFormatData().describe("game.scores", FormatKind.DATA, "Scores")`: the project panel files it, filters it and gives it an icon; `setIcon(format, finder)` shows a sprite of the game instead, `root -> FileIcon.of(sheetKey)`;
     4. make the `main` of the launcher one line: `SwingLauncher.run(args, new GameEditor())`. Without a command it opens the window; with one (`validate`, `import`, `pack`, `playtest`, `serve`, `help`...) it runs the command line and exits with its code, so `GameEditor validate <folder>` checks the files as the engine reads them;
     5. where the generated components do not suit, register an inspector by name (`registry.addInspector(schema, name)`) and give its Swing component, a `CustomInspector`, to the launcher: `SwingLauncher.run(args, Map.of(name, component), extensions...)`; a format of the game opens with the view of `registry.addPreview(format, factory)` (`GamePreviewExample`);
     6. for levels, through `LevelData levels = registry.getLevels()`: the schema of their properties, `levels.setProperties(schema)`, the object kinds of the game, `levels.setObjects(kinds)`, the picture of each kind, `levels.addSprite(id, sheet, animation)`, shown in the view and in the palette, and the objects of a Tiled or LDtk map to import, `levels.addImport(new LevelImport(type, property, value, file, id))`. In the game, the in-game editor follows a level with a `LevelReloader` (`LevelEditExample`), `editor.getProvider()` of the `LiveEditor` placed first in the resources its loaders read;
     7. for data of the game edited on the picture of a level (its own objects, checkpoints, ground), write a `GameTool` and give its factory to the launcher, `SwingLauncher.run(args, inspectors, List.of(CoinTool.FACTORY), extensions...)` (`CoinTool`, test `CoinToolTest`): its `GameToolContext` applies each gesture to the level or to another file, with the undo and the saves of the tab (`features/level-format.md`, "Tools of a game"). Draw the ground, its decorations and the checkpoints with the ready tools `GroundTool`, `DecorationTool`, `GroundMoveTool` and `CheckpointTool` (`GroundTools`), and compose a palette with `Form`, `ColorPicker` and `GradientEditor`;
     8. for the playtests (`features/playtest-bots.md`), give the registry a `PlaytestGame`, `registry.setPlaytest(hook)`: its probes and its `start(context)`, which builds the play scene over the platform, the backend and the resources of the context and gives a `PlaytestRun` (`PlaytestExample`). Write the scripts in the data of the game (`playtests/`, `lionengine.playtest` files) and run them with `GameEditor playtest playtests/<script>.json <data>` (exit `0` passed, `1` failed with its step).
   - **Recipe: attaching the editor to a running game** (examples `EditSessionExample` and `GameAttachmentExample`, test of each; `features/editor-attachment.md`). In a development build, the desktop editor attaches to the game while it runs: a value changed in the window is followed by the game at its next step, and a change made in the in-game editor comes back to the window:
     1. in the game, keep the session out of the shared code: a small interface of the game (`start(LiveEditor)`, `update()`, `close()`), implemented by a class created for a development build only, which holds a `GameSession` of `edit-session` over the `LiveEditor` with a `SessionConfig`; `update()` it once per step, `close()` it before the editor; a port in use is a `NetworkException`: log it and play on;
     2. on the desktop, UDP on `127.0.0.1` (`SessionWay.UDP.openGame(SessionWay.LOOPBACK, SessionProtocol.DEFAULT_PORT)`); on a device, UDP on every interface (`SessionWay.EVERY_INTERFACE`), found by `Game` > `Search games...`, and TCP (`SessionWay.TCP`), reached over USB after `adb forward tcp:19890 tcp:19890`;
     3. the window asks in `Game` > `Attach...` the pairing code of six digits that the in-game editor shows, then lists the documents that differ from the project, to send with `Game` > `Send project version` or to leave; `Game` also pauses, resumes, steps and slows the world;
     4. keep it out of a release: only a development build links `edit-session` and creates the session; on Android, put the class that starts it in a source folder added with the development property only, with a class of the same name that starts none in the other;
     5. test it headless over a `LoopbackNetwork`, where an `EditorLink` joins the session and sends a group.
   - **Recipe: letting players change a game** (examples `PlayerScopeExample`, `PlayerPatchExample` and `PlayerEditExample`, test of each; `features/player-editor.md`). A released game may let its players change what it allows, with the in-game editor, their changes kept in their own storage, never in the files of the game:
     1. the scope: build a `PlayerScope` before the patches and the editor; allow the files whose `player-editable` parameters a player may change with `allowFile`, the levels with `allowLevel(level, definitions, operations, kinds)` (the objects a player may place, and the `LevelOperation`s among `PLACE`, `MOVE`, `REMOVE` and `VALUES`), a level of the player built from a shipped one with `addPlayerLevel(key, template)`, then `close()` it;
     2. the patches: create `PlayerPatches` over the save store of the game, the shipped `Resources`, the edit formats and the scope, and read the game files through `new Resources(patches.getProvider(), shipped)`; a change that no longer applies after an update of the game is skipped and reported by `getReport(key)`; `reset(key)` brings the shipped document back;
     3. the editor: `new LiveEditor(inbox, patches, strings, log)`, opened by `openInterface(theme, cache, textures, objects, frontEnd, width, height)` with the size of the logical frame, from 320 by 180: it shows only what the scope allows, labelled by the strings `edit.undo`, `edit.redo`, `edit.close`, `edit.refused`, `edit.remove`, `edit.place` and `edit.object.<name>` of the game, in each of its languages; closing it saves the patch;
     4. in the game: give the player entries of the menu to play, edit and reset their level, and show the count of the lost changes; a release links `edit-live`, never `edit-session`; on Android the same code runs by touch;
     5. test it headless: edit, place, close, a new game reads the change, a reset, a report after a changed template.
5. **Pitfalls**
   - World units are meters and seconds; pixels exist only at presentation.
   - An extrapolated state is never reused as simulation input.
   - Closing and ownership of resources; modules handling resources follow one convention for keys and release: normalized logical path keys, idempotent release.
   - Caches, sheet groups and their handles belong to the runtime thread, the thread of their first operation: use them from scenes and inbox events, never from a loading worker or a platform callback, which get an `IllegalStateException`.
   - Audio completion callbacks (playlist advance) must not mutate simulation state from the audio thread.
   - Not every capability exists on every platform; look it up on the platform object before using it.
   - Objects created or removed during a step exist or vanish only at the end of the step (the flush, ADR-0030).
   - A game system runs at its slot only: a system that writes what a standard system reads (a velocity, the jump held flag) must take a slot before it, and one that reacts to its result (the collision events, `grounded`) a slot after it; do not keep a reference to a pooled trait instance across steps.
   - Read input through actions; a press is seen by exactly one step.
   - A scene releases in `exit()`, and only there: it is called once for each `enter()`, also when that `enter()` threw, so check for `null` what a failed entry did not create.
   - A key code names a position on a US keyboard: let the player change the keys, and prefer for the defaults the keys that no layout moves, such as the arrows; write what the player chose with `Bindings.write` and read it back over your defaults.
   - After a load that lasts longer than a frame in an update, call `loop.dropLag()`, so that its time is not caught up.
   - A settings menu changes one display setting from `platform.getDisplayRequest()` and its `with` methods, never from a request written whole, which forgets the others.
   - In a networked game the server sends to a player from `onPlayerJoined`, not when the client says it is connected: the player exists one server update later; the step given to `ServerWorld.update` is the one of `ServerConfig.withStepRate`, and the loop of a client runs at that rate too: `ClientWorld.hasStepRateMismatch()` tells when it does not.
   - Every data file is strict JSON with `format` and `version`; an unknown field is an error.
   - Simulation randomness comes from the world's seeded generator, never `Math.random` or `java.util.Random`.
   - Animation time advances in the update step only; a sprite emits render commands and never draws directly.
   - Screen mode, display mode and filter requests are best-effort: read the effective result, delivered at the frame boundary, instead of assuming it.
   - Android compatibility of any added dependency or Java API (`android-compatibility.md`).
   - On Android the loop runs on the GL thread, not on the main thread: an Android callback of the game (a view listener, a broadcast) posts to the inbox instead of touching the game, and the game never blocks a frame waiting for the main thread.
6. **Earlier LionEngine versions** — nothing of their API is carried over, and no table maps it to this one: never reuse it from memory, and never read the tag `v10.0.0`, the previous engine line, to write code for this one. Use only the classes of this version's code, Javadoc and `api-index.md`.
7. **Where to look next** — `api-index.md`, the Javadoc, `examples`, and complete games: Lionheart Remake and Swell Window, each in its own repository, and the smaller ones of `lionengine-showcase`, each with a platform-independent `Game`, rules without devices or drawing, a desktop and an Android launcher, and a headless test of the whole game (`GameTest`). Copy the structure of the closest one:
   - Fox Hop: a side-scrolling platform game on the standard traits, a level of the engine's format, raster effects, moving platforms and crates, the editor, the playtests and the levels of the players;
   - Star Moth: a shooter where every object is an object of the world, with waves from the seeded generator;
   - Grim Hollow: a hack and slash seen from above, with an inventory, equipment, drops, a distance field for the monsters, and lights with shadows;
   - Bog and Bone: a strategy game moving many units, with a queue of path searches, groups, a selection and its own cursor;
   - Copper Coast: a racing game drawn line by line, its road, bends and hills;
   - Crimson Fell: a versus fighting game, with skeletons, two players on one machine or a computer player, a scene in depth, a weather and hours that run;
   - Windfall Ridge: a turn-based artillery game on a ground that every shot digs, over a local network too;
   - Pearl Puff and Neon Rally: the smallest ones, to read first.
