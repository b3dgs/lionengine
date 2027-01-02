# Engine features

**Status: VALIDATED — what the engine lets a game do, area by area. It says what exists today; the rules, the default values and the limits are on the feature page each area links to.**

The *State* column says where each area stands:

- **Available**: implemented, tested, with an example.
- **In progress**: a part is built; the section says which.
- **Specified**: the contract is written; no code yet.
- **Planned**: in the roadmap, not specified in detail.

An `...Example` or `...Desktop` class is a compiled example of `lionengine-examples`; an `...Android` class is in `android/examples`, `IosExamples` in `ios/examples`, `WebExamples` in `web/examples`.

<!-- generated:begin area-summary (do not edit: the sources are the area-state line under each area heading of this page; run python3 -I scripts/generate-docs.py) -->

Where the 31 areas stand (the table below): 31 *Available*, 0 *In progress*, 0 *Specified*, 0 *Planned*.

<!-- generated:end area-summary -->

<!-- generated:begin area-states (do not edit: the sources are the area-state line under each area heading of this page; run python3 -I scripts/generate-docs.py) -->

| Area | State | Phase |
|---|---|---|
| [Game loop and timing](#game-loop-and-timing) | Available | 1–2 |
| [Scenes and navigation](#scenes-and-navigation) | Available | 1–2 |
| [Resources and data files](#resources-and-data-files) | Available | 1 |
| [Window, display and rendering](#window-display-and-rendering) | Available | 1–2 |
| [Images, sprites and animations](#images-sprites-and-animations) | Available | 2 |
| [Audio](#audio) | Available | 2, 4 |
| [Objects and behaviors](#objects-and-behaviors) | Available | 3 |
| [Tile maps](#tile-maps) | Available | 3, 5–6 |
| [Camera](#camera) | Available | 3 |
| [Scene composition](#scene-composition) | Available | 3 |
| [Input](#input) | Available | 3–4 |
| [Platforms](#platforms) | Available | 1–4 |
| [Multiplayer and network](#multiplayer-and-network) | Available | 5 |
| [Inventory](#inventory) | Available | 5 |
| [Save data](#save-data) | Available | 5–6 |
| [Tweens, timers and easing](#tweens-timers-and-easing) | Available | 5–6 |
| [Text](#text) | Available | 5–6 |
| [Interface widgets](#interface-widgets) | Available | 5–6 |
| [Particles](#particles) | Available | 5–6 |
| [Texture atlas](#texture-atlas) | Available | 5–6 |
| [Frame capture](#frame-capture) | Available | 5–6 |
| [Lights and layer effects](#lights-and-layer-effects) | Available | 5–6 |
| [Raster effects](#raster-effects) | Available | 5–6 |
| [Depth (2.5D)](#depth-25d) | Available | 5–6 |
| [Perspective floor](#perspective-floor) | Available | 5–6 |
| [Kinematic collision](#kinematic-collision) | Available | 5–6 |
| [Rigid bodies](#rigid-bodies) | Available | after 5 |
| [Game AI: paths, steering and state machines](#game-ai-paths-steering-and-state-machines) | Available | 5–6 |
| [Real-time strategy](#real-time-strategy) | Available | 6 |
| [Debug overlay](#debug-overlay) | Available | 5–6 |
| [Editor](#editor) | Available | E1–E7 |

<!-- generated:end area-states -->

## The showcase games

Complete small games of `lionengine-showcase` show the areas working together. They run on the desktop, in the OpenGL window or, where OpenGL is not available or with the launch argument `--awt`, in the AWT window, and on Android by touch or with a gamepad where the game takes one, from the same game code (application `android/showcase`).

The launcher `launcher.app.ShowcaseLauncher` shows a picture, the title in the colors of the game, the kind and a short description of each game, in six languages, draws its small pictures at the resolution of the screen, slides its strip of games under the mouse or the finger that drags it, opens the page of the project by its mark (ADR-0637), and starts the one chosen in its own window, then comes back; the web page opens on the same launcher (ADR-0634). A game joins it by one constant of `CatalogGame`.

| Game | What it is | What it shows of the engine |
|---|---|---|
| Neon Rally (ADR-0104, ADR-0316, ADR-0621) | a two-paddle ball game, against the computer or a second player | input of two players, resolutions, a horizontal and a vertical view, particles, a music in MP3, a ribbon of light as a mesh (ADR-0599) |
| Pearl Puff (ADR-0112, ADR-0621) | a maze chase in a coral reef, one or two players | objects and standard traits, a random or crafted maze as a tile map, distance maps, state machines, camera shake, a background that sways on a mesh (ADR-0599), the maze from above or as an isometric map |
| Fox Hop (ADR-0133, ADR-0268, ADR-0301, ADR-0303, ADR-0311, ADR-0312, ADR-0390, ADR-0621) | a platform game in a meadow | the level format, jump and slopes, one-way planks, lifts and crates, a loop, rigid bodies, one of several shapes, a background in perspective, a water, an iris drawn as a mesh (ADR-0599), the debug overlay with the time of each system and the in-game editor |
| Star Moth (ADR-0148, ADR-0315, ADR-0577, ADR-0621, ADR-0627) | a side-scrolling shooter in a nebula | waves from a seed, fast objects, sprite sheets and color variants, slow motion, a camera that zooms and turns, particle effects of several emitters, tweens and their sequences, texts in Arabic, Hebrew and Hindi beside the six languages, menus and display mirrored in the first two, shaders on single sprites (a flash and a line of light, ADR-0599), pointer capture |
| Grim Hollow (ADR-0183, ADR-0184, ADR-0188, ADR-0313, ADR-0320, ADR-0352, ADR-0353, ADR-0619, ADR-0621) | a hack and slash seen from above | the inventory and its screen, several tile layers, terrains and animated tiles, distance maps and steering, monsters whose states are nested, a texture atlas, a cursor of its own, camera zoom by wheel and pinch, a rain seen from above (ADR-0539), corpses that dissolve by a shader (ADR-0599), a night lit by a lantern and fires with cast shadows, echoes in a chapel and in houses, messages in a TrueType font |
| Bog and Bone ([`features/real-time-strategy.md`](features/real-time-strategy.md)) | a real-time strategy game | A* paths, group moves, fog and minimap, command panels, network play where an attack is judged as its player saw it, a chat typed in a text field, a pause page read from a page file, an outline by a shader on what is under the pointer (ADR-0599) |
| Copper Coast (ADR-0455, ADR-0621) | an arcade road racer | line tables for the road, positional sounds, a pitch that follows the speed, a muffled music, scores to beat read from a web server, a car that leans on its wheels as a mesh (ADR-0599) |
| Crimson Fell (ADR-0504) | a medieval duel, sword or axe, one against one, for one player, two or none | skeleton figures with a chosen gear and limbs that come off, a camera that frames two soldiers and moves back, the hours of a day in a loop with raster palettes on the scenery, a projected ground, particles tinted by the hour that land on it, a weather of rain, storm, snow, fog and dust in the wind, a slow motion on each cut (ADR-0515), the keyboard or a gamepad chosen by each player (ADR-0521), the keys and the buttons of a gamepad chosen by each (ADR-0522), a shader on a whole skeleton and the sweep of a blade as a mesh (ADR-0599) |
| Windfall Ridge (ADR-0575, ADR-0576, ADR-0621, ADR-0633) | a turn-based artillery game, two crews of three carts, for one player, two, two over the local network or none | a tile map dug and built during play and re-tiled by its rules, drawn in cached chunks, with a small map of it; shots that fall in a wind, a bouncing rigid body and crates beside kinematic carts, an inventory counted as ammunition, a framing camera, particle effects carried by the wind that fall on the tiles, a computer player that plays through the commands of a person; the last match recorded and watched again, an encrypted match in lockstep between two machines; flags that stream in the wind, one mesh each (ADR-0599) |

- By touch, a finger never covers what it plays: each has the gesture that suits it, listed in [`features/android-frontend.md`](features/android-frontend.md#showcase-games-androidshowcase) (ADR-0640).
- They speak English, French, Spanish, German, Portuguese and Italian, their texts in strings files, the language chosen in the options (ADR-0204).
- The settings that change the play are on the main page of the menu, above `PLAY`; the options page holds the technical ones (ADR-0305).
- Their menus offer the CRT and its levels, with every renderer (ADR-0143). Their options, keys, display and CRT levels are kept between two runs.
- In the key menu of a game, `ESCAPE` or the back key of Android gives up the capture of a key.
- At the end of a match of Crimson Fell, `ESCAPE`, the back key of Android and the back button of a gamepad go back to the menu at once; the button `B`, which blocks, only once a new match is offered.
- In Crimson Fell, a player who chose nothing has its keys and the gamepad of its rank, or any gamepad when its opponent chose the keyboard (ADR-0521, ADR-0535).
- The computer player of Crimson Fell keeps nothing from one round or match to the next: the same seed and the same inputs give the same match.
- Fox Hop, Star Moth, Copper Coast, Crimson Fell and Windfall Ridge rumble the gamepad, and the phone, with an option to turn it off (ADR-0202).
- Tech Demos (ADR-0642) is one application of 36 demos, each showing one capability of the engine alone with simple sprites, on the desktop, on Android and in the browser. A menu lists them in six families: backgrounds (parallax, copper bars, water, perspective, the night walk Moonlit Colonnade, the cycle of the day), light and effects (cast shadows, normal maps, particles, weather, shaders, filters), sprites (a crowd of two thousand, a skeleton, color swaps, meshes, a texture drawn into, scripts), maps and cameras (tiles that join, isometric, hexagonal, zoom and turn, split screen, the developer view), movement and physics (platforms, rigid bodies, joints, paths of a crowd, a flock, sight) and systems (widgets, devices, spatial sound, tweens, replay, network). A demo shows a short text in six languages, its live values and at most two actions, with the keys, a gamepad, the mouse or a finger. It is one game of the launcher.

## Game loop and timing
<!-- area-state: Available | phase: 1–2 -->

[`features/game-loop.md`](features/game-loop.md)

- The simulation runs at a fixed rate, 60 updates per second by default, the same on fast and slow machines; the motion is drawn smoothly between two updates (example `GameLoopExample`).
- Pause and resume without a jump; slow and fast motion from 0.1 to 4 times (`setTimeScale`).
- Fast forward up to 1,000 times, or as fast as the machine runs the steps, with the frames there is no time for left out: a debug key that reaches the end of a level in seconds (`GameLoop.setFastForward`, ADR-0635).
- Under a heavy load the game slows down briefly instead of freezing, and the lost time is reported. A load longer than a frame is left out of the time of the game.
- The frame rate is capped, for example at the update rate, so that each update is shown once on any monitor (`LoopConfig.maxFrameRate`).
- Menus and presentation-only effects go on during a pause and a slow motion.
- Long loads run on worker threads, with a progress for a loading screen (`LoadGroup`, example `LoadingScreenExample`); other threads send their events through an `Inbox`. When the game ends, what a load opened and nobody will take is given back (`AsyncDiscard`).
- Every behavior is tested without a window, with a clock the test controls.

## Scenes and navigation
<!-- area-state: Available | phase: 1–2 -->

[`features/scenes.md`](features/scenes.md)

- A game is split into scenes: introduction, menu, level, credits. One is active; it is changed between two updates, and each releases what it holds in one place (example `SceneExample`).
- A pause menu or a dialog is shown over a scene, which stays visible and frozen (example `PauseOverlayExample`).
- The links between scenes are declared in one place, by named triggers with conditions on the data of the game, and checked at startup (`SceneFlow`, example `SceneFlowExample`).
- The data shared between scenes (save slot, level, score) lives in one object of the game.

## Resources and data files
<!-- area-state: Available | phase: 1 -->

[`features/resources.md`](features/resources.md), [`features/core-foundation.md`](features/core-foundation.md), [`features/localization.md`](features/localization.md)

- Files are named by a key (`sprites/hero.png`) wherever they are: a folder, a ZIP archive, the classes of the game, the memory, the assets of an Android application, or a stream the game gives.
- Sources are stacked and the first one that has a file wins, so a mod folder overrides the data of an archive (examples `ResourcesExample`, `ArchiveExample`).
- Loaded data is shared and freed with its last user.
- Definition files (sheets, maps, objects, bindings) are JSON; a mistake is reported with its file, line and field (example `DefinitionExample`). A game reads and writes its own documents with the same rules (example `JsonWriterExample`).
- The types named by data files are registered by identifier (`game:enemy`), so data creates them without a code change.
- A seeded random generator gives the same numbers on every platform (example `RandomExample`), and so do the sines and cosines (`Angles`, `EighthTurn`).
- The texts are given by key in the language of the player, one file per language, with its plural forms, placeholders, and another language for a missing translation (example `LocalizationExample`).

## Window, display and rendering
<!-- area-state: Available | phase: 1–2 -->

[`features/platform-and-rendering.md`](features/platform-and-rendering.md), [`features/display-modes.md`](features/display-modes.md), [`features/output-filtering.md`](features/output-filtering.md), [`features/materials-and-meshes.md`](features/materials-and-meshes.md)

- The game draws at a fixed logical resolution (for example 320 × 180), scaled to the window with its aspect ratio kept, by whole multiples only, or stretched. On a high-density screen the scaling works on device pixels.
- Window, borderless full window or exclusive full screen; the display modes of the monitor are listed and the nearest one is taken; the window size is chosen. What was applied, and why, is told to the game (examples `ScreenModeExample`, `DisplayModeExample`, `WindowSizeExample`). The vertical synchronization is turned on or off with OpenGL (`VerticalSyncExample`). The default monitor is always used.
- The logical resolution is switched between two scenes, for example a fine menu and a coarse play (`Platform.setLogicalSize`, example `LogicalSizeExample`).
- Output filters on the final image: sharp, smooth, `HQ2X`, `HQ3X`, and a CRT whose settings change at any time (examples `OutputFilterExample`, `CrtExample`). `HQ2X` and `HQ3X` come with an optional module (`render-hqx`). A filter the renderer lacks is replaced or skipped, with the reason.
- A game adds its own filters, on the CPU or as shaders of one or several passes (example `ScanlinesExample`), and loads the GLSL shaders and presets of libretro (`render-libretro`, example `LibretroExample`). It asks first whether the graphics card accepts one.
- Drawing is done by commands in layers; several views share the screen, and a view is drawn zoomed by any factor or turned by any angle while the heads-up display keeps its size (examples `ZoomedViewExample`, `TurnedViewExample`).
- Each texture is sharp, for pixel art, or smooth, for detailed art under a zoom: its pixels are mixed, and its fine lines do not flicker when it is drawn small (`TextureSampling`, `ImageCache.setSmooth`, example `SmoothTextureExample`).
- An image covers what is under it, adds its light or darkens it (example `GlowExample`); lines, rectangles, circles and polygons, outlined or filled (`Shapes`, example `DebugShapesExample`). The pixels are the same on every renderer.
- A game writes its own shaders for single sprites or figures, such as a flash, a dissolve or an outline (`Material`, example `DissolveExample`), bends a picture on triangles that it moves (`Mesh`, example `FlagExample`), keeps a palette per line with both, down to a ground in perspective drawn as one entry (example `GroundExample`), and draws a scene into a texture that it shows as a picture, such as a minimap (example `MinimapExample`).
- The window tells its resize, focus, background and close, which the game may refuse. The title and the icon are set at any time; macOS and Wayland ignore the icon, and without one the engine icon is shown (`WindowIcon.getEngineIcon()`). A game reads its icon from a PNG image in one call (`WindowIcons`, example `WindowIconExample`).

## Images, sprites and animations
<!-- area-state: Available | phase: 2 -->

[`features/sprite-sheet.md`](features/sprite-sheet.md), [`features/sprite.md`](features/sprite.md), [`features/animated-sprite.md`](features/animated-sprite.md), [`features/skeleton.md`](features/skeleton.md), [`features/background-file.md`](features/background-file.md)

- PNG and GIF images give the same pixels on every platform (example `ImageDecodingExample`); JPEG and BMP on the desktop, and WebP too on Android, on iOS and in a browser, by an optional decoder (example `ImageFormatsExample`).
- An image is decoded once, shared between scenes and freed with its last user, with an optional limit of memory; a changed image is reloaded during development (example `ImageCacheExample`). On request, the pixels of the image files leave the memory once the graphics card has them, and are read again from their file when needed (example `PackedAtlasExample`).
- A sprite sheet cuts an image into a grid of cells, in code or in a file that also declares animations and color templates (examples `SpriteSheetExample`, `SheetLoaderExample`).
- Many sprites share one image; each is moved, scaled, mirrored, turned around its pivot, tinted and faded at each frame (examples `SpriteExample`, `SpriteSharingExample`), or flashed to a silhouette and color-graded once (example `ColorTransformExample`).
- Color variants of a sprite, such as team colors, come from a color template, without another image file (example `TeamColorExample`).
- Animations play once, in a loop or back and forth, pause, resume and stop; they advance with the simulation (examples `AnimationDefinitionExample`, `AnimatorExample`, `AnimatedSpriteExample`).
- A figure made of several pictures moves by its joints: its bones, its pictures and its keyed animations come from a file or from code; each figure blends from an animation to the next, plays a second one over some bones, aims a bone, changes a piece of gear, loses a limb and tells where its parts are (example `SkeletonExample`).
- Backgrounds scroll in parallax, repeat and drift by themselves (`ParallaxLayer`, example `ParallaxExample`); a whole background, its layers, floors and ceilings, is read from a file (example `BackgroundExample`).
- A color is laid over the whole screen, for a flash or a fade (example `ScreenFlashExample`).

## Audio
<!-- area-state: Available | phase: 2, 4 -->

[`features/audio-short-and-long-sounds.md`](features/audio-short-and-long-sounds.md), [`features/audio-pan-pitch-and-filters.md`](features/audio-pan-pitch-and-filters.md), [`features/audio-codec-sc68.md`](features/audio-codec-sc68.md), [`features/audio-codec-adplug.md`](features/audio-codec-adplug.md), [`features/audio-codec-adlmidi.md`](features/audio-codec-adlmidi.md), [`features/android-frontend.md`](features/android-frontend.md) (the Android backend)

- Short sounds start quickly and play many at once, on 16 voices by default, the least important cut first (example `ShortSoundExample`); random variants without an immediate repeat, or several layers together (example `VariantSetExample`).
- Music and ambient sounds are streamed with little memory, or decoded whole; playlists chain tracks, stop or loop, and skip a broken track (example `LongSoundExample`).
- Volume, loop, pause and resume of a sound, a playlist or everything (example `AudioControlsExample`); a volume and fades per group: music, effects, interface and those of the game (example `MixerGroupExample`).
- Sounds placed in the world: panned, and quieter with the distance; a pitch per sound; a low-pass filter per group, as under a pause menu (example `SpatialSoundExample`).
- The echoes of a room, a hall, a cave or a place of the game, on the groups of sounds that ask for them (example `ReverbExample`).
- WAV, OGG Vorbis and MP3 on the desktop, on Android, on iOS and in a browser (examples `OggVorbisExample`, `Mp3Example`). Desktop sound goes through Java Sound (example `JavaSoundExample`), Android sound respects the other applications (examples `SoundCheckDesktop`, `SoundCheckAndroid`).
- On Android, a game takes the sound of the phone at its first sound: one that plays nothing leaves the music of another application alone.
- Without a sound device the same game runs in silence, and a broken sound ends alone, reported to the game. A fake backend tests audio code (example `BeepExample`).
- Atari ST and Amiga music as on those machines: SC68, SNDH and Sonic Arranger modules, at the replay rate of the game (example `Sc68Example`).
- AdLib music of DOS games in the formats of AdPlug: LDS, D00, RAD, HSC, IMF, DRO, KSM, ROL, CMF and others (example `AdPlugExample`).
- MIDI music on an emulated OPL3 chip in the formats of libADLMIDI: MIDI, RMI, XMI, MUS, HMI, HMP and others, with a bank of the library or of the game (example `AdlMidiExample`).

## Objects and behaviors
<!-- area-state: Available | phase: 3 -->

[`features/ecs.md`](features/ecs.md), [`features/standard-traits.md`](features/standard-traits.md), [`features/pathfinding.md`](features/pathfinding.md), [`features/ropes-and-climbing-edges.md`](features/ropes-and-climbing-edges.md), [`features/projectiles-checkpoints-and-exits.md`](features/projectiles-checkpoints-and-exits.md)

- Objects are created and removed at any time, and take or lose behaviors (traits) while the game runs; the changes apply together at the end of the step. An identifier kept after its object is gone never names another one (examples `ObjectLifecycleExample`, `TraitExample`).
- Queries list the objects that have some traits and not others (example `QueryExample`); the systems of the game run in a fixed order, before, between or after the ready-made ones, and listeners hear what changed (example `SystemExample`).
- Ready-made behaviors: position and size, movement with a speed limit (example `MovementExample`), gravity and limited lifetime (example `FallExample`), collision with layers, masks and triggers (example `CollisionExample`), and jump with a coyote time, a jump buffer and a variable height (example `JumpExample`).
- Objects stand on and bump into the solid tiles (example `LandingExample`); the game is told which tile and which side (example `BlockHitExample`), and from which side two objects met (example `StompExample`).
- A character catches a rope, flat or sloping, or the edge of a ledge marked on the map, hangs from it, moves along it and past its end, climbs up or down, lets go, jumps or is hit out of a climb (`Hanger`, `HangSystem`, example `RopeExample`).
- A shot flies along a direction or at a point, falling or not, and ends once, on what it meets or at the end of its life, the game told where and why (`Projectile`, `ProjectileSystem`, example `ProjectileExample`).
- A game writes its own behaviors as the ready-made ones (examples `PipelineExample`, `PatrolExample`, recipe in the [game development guide](game-development-guide.md)).
- Objects are described in a JSON file that names each behavior and its settings, and created from it (examples `ObjectDefinitionExample`, `HeroDefinitionExample`). An object placed in a level gives values over its description, and a living object takes the changed behavior of a file read again.
- Several worlds live side by side, each with its random generator started from a seed (example `RandomSpawnExample`); one takes the trait identifiers of another registry in one call (`TraitFactoryRegistry.copy`).
- Designed for at least 1,000 moving objects per step, with no allocation while the game runs.
- The distance of every cell of a grid to a target, with tunnels between opposite edges, to chase or flee (`GridDistances`, example `PathExample`).

## Tile maps
<!-- area-state: Available | phase: 3, 5–6 -->

[`features/tile-map.md`](features/tile-map.md), [`features/tile-map-extensions.md`](features/tile-map-extensions.md), [`features/tile-sides-and-steep-slopes.md`](features/tile-sides-and-steep-slopes.md), [`features/map-shapes.md`](features/map-shapes.md), [`features/learnt-tiling-and-blocks.md`](features/learnt-tiling-and-blocks.md), [`features/level-format.md`](features/level-format.md) (the tileset file)

- A map is built in code (example `TileMapExample`), read from a level of the engine ([Scene composition](#scene-composition)), from Tiled in JSON, one map per tile layer, each layer with its tileset (examples `TileMapLoadExample`, `TiledLayersExample`), or from LDtk (example `LdtkLevelExample`). The objects of a Tiled or LDtk level come with their properties (example `TiledObjectsExample`).
- Only the visible part is drawn, whatever the size of the map (example `TileMapRenderExample`), tile by tile or in cached pieces (`TileMapChunks`, example `TileMapChunksExample`).
- Tiles are placed, changed and destroyed during the game, their neighbors take their new look (auto-tiling) and listeners are told of each change (example `TileMapDestroyExample`).
- Solid tiles block the objects (example `TileCollisionExample`); one-way platforms let them jump through from below and land on top (example `OneWayPlatformExample`).
- Floor slopes, gentle or steeper than 45 degrees, walked up and down without leaving the ground (examples `SlopeTilesExample`, `SlopeExample`).
- Each side of a tile is solid or not on its own; each cell carries up to 32 marks the game names (damaging, deadly, breaking); a probe tells the ground under each foot (`GroundProbe`, example `TileSidesExample`).
- Tiles turned and mirrored in eight ways (example `TileOrientationExample`), and animated tiles that follow the time of the game (example `AnimatedTilesExample`).
- A whole layer or a part of it is auto-tiled at once (example `AutoTileAreaExample`), with borders between kinds of ground (example `TerrainTransitionsExample`), from rules in code, in a file or in the wang sets of Tiled (example `TiledWangSetExample`).
- Which tiles go side by side is learnt from finished maps, and a shape drawn as ground, air or platform is filled with them; blocks of tiles are cut from a map and kept in a file (example `LearntTilingExample`).
- An overview of a map, one pixel per cell, kept up to date: a minimap that tells which cell a click points at (`TileMapOverview`, example `MapOverviewExample`).
- A tileset is a file of the engine: image, solid, one-way and slope tiles, animations and rules, shared by the maps drawn with it (example `TilesetFileExample`).
- Maps are square, isometric, staggered or hexagonal: near tiles and buildings hide what is behind them, objects included, the ground may have hills, kept in the level or in the Tiled map, roads and edges join by themselves when a cell is placed or removed, and the cell under the pointer is found (examples `IsometricMapExample`, `HexagonalMapExample`). They are read from Tiled, and drawn and edited as levels in the editor. The collision of the engine stays on square cells.

## Camera
<!-- area-state: Available | phase: 3 -->

[`features/camera.md`](features/camera.md)

- A camera shows a width of the world in meters and turns meters (Y up) into pixels (Y down) and back, for a click or a touch; one reader gives every number of a frame (`CameraView`, example `CameraExample`).
- It follows an object, or a point the game gives, rigidly or smoothed (example `CameraFollowExample`), with a dead zone and an offset, and stays inside the bounds of the level (example `CameraBoundsExample`).
- It frames several points, centered on them, zooming out when they go apart and back in when they come close, smoothly and inside the bounds, for a versus game or several players on one screen (example `CameraFramingExample`).
- It zooms at once or along an easing curve, on the center or on a point of the world (example `CameraZoomExample`).
- It turns, at once, with the heading of a vehicle or along an easing curve: sprites, tiles, parallax backgrounds and lights turn with it, in one view of a split screen or in all, and a tap is converted back (`CameraRotation`, example `TurnedViewExample`).
- It shakes for an explosion or a hit, the same shake on every platform for the same seed (example `CameraShakeExample`).

## Scene composition
<!-- area-state: Available | phase: 3 -->

[`features/composition.md`](features/composition.md), [`features/level-format.md`](features/level-format.md), [`features/projectiles-checkpoints-and-exits.md`](features/projectiles-checkpoints-and-exits.md), [`features/level-streaming.md`](features/level-streaming.md)

- The loop, the scenes, the inputs, the renderer and the sound are wired for the game, with its own code around each update and each frame, and what it draws over every scene (`GameWiring`, `LoopHook`, example `FrameBarExample`).
- Several views of a world, each with its camera: side by side, stacked, in quarters, or a picture in the picture (`Views`, example `SplitScreenExample`).
- A ready-made scene: a world, its views, a tile map or every layer of a level, its collision, a scrolling background and a music (`WorldScene`, example `PlatformGameExample`). It changes to another level while it runs (`WorldScene.setLevel`, example `LevelSceneExample`).
- The objects of a level file are built in the world, each at its place, a wrong value refused at its line (`LevelObjects`).
- A level names its entries, checkpoints and exits; the game knows the farthest checkpoint crossed, where a character comes back, and which exit it enters, to which level (`LevelProgress`, example `CheckpointExample`).
- The next level is loaded while the current one is played, then takes its place in one step, seamlessly where the exit meets the entry (`LevelPreload`, `LevelChange`, example `LevelStreamingExample`).
- The camera follows an object by its identifier (`WorldFollowLookup`).
- The sounds pause in the background and resume on return (`BackgroundAudioPause`); a game is told when it goes to the background, on Android before it stops, so that it saves.

## Input
<!-- area-state: Available | phase: 3–4 -->

[`features/input.md`](features/input.md), [`features/android-frontend.md`](features/android-frontend.md) (the Android adapter)

- The game reads actions ("jump", "move"), not keys; the bindings are in code or in a file, and are changed while the game runs (example `InputExample`).
- Keyboard, mouse and wheel on the desktop (examples `InputDesktop`, `InputLwjgl`); touch, keys and gamepads on Android (example `TouchTargetsAndroid`) and on iOS (example `IosExamples`), the two together in a browser (example `WebExamples`); gamepads through SDL3 on the desktop, 4 slots by default, plugged and unplugged at any time (examples `GamepadDesktop`, `GamepadLwjgl`).
- A quick tap is seen by exactly one update; losing the focus releases everything held.
- Analog values from -1 to 1 with a dead zone; a stick or a trigger plays as a button too (example `StickMenuExample`).
- A menu captures the next key pressed, prints it as the keyboard of the player does, or by a short label (`InputCodes.getLabel`: `SPACE`, `LB`, `RT`), and writes the bindings to a file (example `KeyCaptureExample`).
- Several players, each with its devices and its bindings, and several gamepads for one player (example `PlayersExample`); two players may share one keyboard (example `SharedKeyboardExample`).
- Buttons and sticks of a touch screen play the actions (`TouchAreas`, `TouchStick`, example `ScreenPadExample`), drawn by the engine (`TouchControls` of `ui`, example `TouchControlsExample`) or by the game.
- An action game is played by the two thumbs without hiding the picture: a stick that starts under the left one, a tap and four slides of the right one, a drag from anywhere, turns by swipes, and the borders beside the picture count (`TouchSlide`, `Thumbs`, `TouchDrag`, `TouchSwipes`, drawn by `TouchZoneView`, example `ThumbsExample`).
- One finger gives taps, double taps, long presses, drags and swipes (`TouchGesture`, example `TouchControlsExample`); two give a scale, a rotation and a move (`PinchGesture`, example `PinchZoomExample`).
- Gamepads rumble, and the phone vibrates.
- The characters a player types, for a name or a chat line, from a keyboard, the input method of the system or the on-screen keyboard of a phone (`TextEntry`, example `NameEntryExample`), with the text being composed; the moves of a caret, the selection and the clipboard (`TextEdits`, `Clipboard`).
- The actions of each update are recorded and replayed. A whole run is recorded into a small file and played again step by step, the first step that differs told ([`features/replay.md`](features/replay.md), example `ReplayExample`).

No physical gamepad was ever tried on macOS: an accepted limit (ADR-0572).

## Platforms
<!-- area-state: Available | phase: 1–4 -->

[`features/platform-and-rendering.md`](features/platform-and-rendering.md), [`features/platform-lwjgl.md`](features/platform-lwjgl.md), [`features/android-frontend.md`](features/android-frontend.md), [`features/ios-frontend.md`](features/ios-frontend.md), [`features/web-frontend.md`](features/web-frontend.md), [`features/composition.md`](features/composition.md) (the launchers), [`features/build-skeleton.md`](features/build-skeleton.md), [`features/contract-skeleton.md`](features/contract-skeleton.md), [`features/review-follow-ups.md`](features/review-follow-ups.md) (the costs of the hot paths and the checks)

- A game gives its options and its first scene once; the launcher of each front-end opens the window or the activity, gives it its input, sound and saves, and releases everything (`AwtLauncher`, `LwjglLauncher`, `GameActivity`, example `LaunchExample`). A desktop game runs with OpenGL where the machine gives it and in an AWT window elsewhere, in one call (`DesktopLauncher`). A game that reads no gamepad says so and loads nothing for them, and one with large saves gives their largest size (`LaunchOptions`).
- Desktop through Java AWT, the reference platform (example `MovingRectangleDesktop`).
- Desktop through LWJGL: a GLFW window drawn with OpenGL, with the shader filters and exclusive full screen (example `MovingRectangleLwjgl`). macOS needs the JVM option `-XstartOnFirstThread`; its windows, its input and a Retina display are verified there on both kinds of Mac with the software OpenGL renderer; a graphics card was never tried, an accepted limit (ADR-0572).
- The Steam Deck runs the Linux package of a game: what to do for its screen and its controls is in [`features/platform-lwjgl.md`](features/platform-lwjgl.md#steam-deck). It is not verified on the device.
- Android from API 26: the game runs in its activity, drawn with OpenGL ES 2.0, full screen or with the system bars, and survives the loss of its graphics context (examples `MovingRectangleAndroid`, `DesertRunAndroid`, `DisplayModesAndroid`).
- iOS from iOS 15, on an iPhone, an iPad and the simulator: the game runs full screen, drawn with OpenGL ES 2.0, by touch, with a hardware keyboard or a gamepad, with its sound and its saves (`GameApplication`, example `IosExamples`). It is checked in the simulator, not on a device yet.
- A web page, in a browser with WebGL: the game runs in a canvas or full screen, compiled to WebAssembly, or to JavaScript for an older browser, with the keyboard, the mouse, touch and gamepads, its sound and its saves (`WebLauncher`, example `WebExamples`). A game reaches a web server from there, and joins the match of a computer over WebSocket; it cannot host one. The showcase games and the depth demo are played from the website (`web/showcase`).
- A headless platform for tests and servers, with a recording renderer (example `HeadlessGameTest`).
- The renderers give the same pixels.
- A game hides the system cursor to draw its own (example `CursorExample`), captures the mouse to read its relative motion (example `PointerCaptureExample`), and knows whether a hardware keyboard is attached.
- On Android and iOS a game knows the borders of the screen where the gestures of the system start, and keeps its touch controls clear of them (example `SafeAreaExample`).
- A game lives in its own repository, a copy of the sample project, takes the versions of the modules from one list (`lionengine-bom`) and follows the engine at a pinned revision ([`game-development-guide.md`](game-development-guide.md), "Starting a game in its own repository").
- Java 21 is the level of a game on every platform; it runs on a later runtime too. The desktop systems supported, those only targeted (`OQ-278`) and what the CI runs on each are in the table of [`testing.md`](testing.md), "Desktop systems and what the CI runs on each".

## Multiplayer and network
<!-- area-state: Available | phase: 5 -->

[`features/network.md`](features/network.md), [`features/multiplayer.md`](features/multiplayer.md), [`features/lockstep.md`](features/lockstep.md), [`features/web-requests.md`](features/web-requests.md)

Several players on one machine are covered by [Input](#input) and the views of [Scene composition](#scene-composition).

- A player hosts a game and plays in it; the others join by address, port and name (example `JoinExample`). A dedicated server runs without a window. 16 players by default.
- Everybody sees the same list of players, with their ping and details of the game (team, ready); the host kicks a player, closes the game to newcomers and stops it (example `LobbyExample`).
- A chat to everyone or to one player, with a filter and a limit against a flood (example `ChatExample`), and typed messages of the game, reliable or newest only (example `MoveOrderExample`).
- The servers of the local network are found by themselves (example `DiscoveryExample`).
- The server is the reference: it sends the values of its objects several times per second, only what changed, and only what matters to each player, so a client never stays out of step (examples `ReplicationExample`, `RelevanceExample`).
- The character of a player answers at once, predicted then checked against the server (example `PredictionExample`); the other objects move smoothly, about 0.1 s behind (example `InterpolationExample`). The inputs arrive just in time for the server (examples `NetworkInputExample`, `TickAlignmentExample`).
- A shot is judged by what the shooter saw, up to a limit, so that a player with a slow connection hits what it aims at (example `ShootingExample`).
- It fits platform games and shooters, whose inputs are sent at every step (example `PlatformerExample`), and strategy games, whose orders are sent as commands (example `OrdersExample`).
- A match may run in lockstep instead: every machine runs the same world from the inputs of all, whatever its number of units, and a machine that differs is found at its step (example `LockstepExample`).
- The standard traits and the rigid bodies of any shape are shared without writing any encoding (example `ThrownToolsExample`).
- A player in a web page joins the others over WebSocket, encrypted or not, on a server of the desktop or of Android (example `WebSocketSessionExample`).
- A session may be encrypted, on the desktop and on Android, and a player recognizes the host by the fingerprint of its key (example `SecureSessionExample`).
- Transports over UDP, over TCP and inside one process, and a simulated link with delay, loss and reordering, the same for the same seed (example `PingExample`).
- A game asks a web server over HTTP (example `LeaderboardExample`) and keeps a WebSocket connection with it (example `WebSocketChatExample`), encrypted or not, on the desktop, on Android and in a page.
- Not provided: rollback, matchmaking and NAT traversal on the internet, a host that hands over when it leaves.

## Inventory
<!-- area-state: Available | phase: 5 -->

[`features/inventory.md`](features/inventory.md), [`features/inventory-ui.md`](features/inventory-ui.md)

- A backpack is a grid of cells; an item takes a rectangle of them, as in the action role-playing games (example `InventoryExample`).
- The items are described in a file: name, size, category, quality, attributes, description, icon (example `ItemCatalogExample`).
- Potions and ammunition stack up to a limit; stacks are merged, split, counted and used up. A sort packs the items without ever losing one (example `InventorySortExample`).
- An item can be a pocket, a grid of its own for some kinds of items (example `PocketExample`); equipment slots each take the kinds of items they accept.
- An inventory screen comes from a file: a background, grids, slots and buttons (example `InventoryPanelExample`). Items are picked, placed, exchanged, stacked, equipped, used and thrown away with the mouse or by touch, over several panels at once (examples `InventoryUiExample`, `InventoryDesktop`).
- The description of the item under the pointer is shown in colored lines, in the language of the player or as the game writes it.
- The backpack, its pockets and the equipment are written in the save of the game and read back, all or nothing (`InventoryWriter`, `InventoryReader`, example `InventorySaveExample`).
- The model works without a window, for a server and for tests.

## Save data
<!-- area-state: Available | phase: 5–6 -->

[`features/save-data.md`](features/save-data.md)

- A game keeps its settings, slots and bindings between two runs, with the same code on the desktop, in the usual folder of the system or one it chooses (example `SaveStoreExample`), and on Android, in the files folder of the application (example `SaveStoreAndroid`); in a browser, in its storage for the site.
- Slots are listed, read, written and deleted by name; the files are JSON, with a format and a version.
- A stop at any moment leaves the previous save; a damaged one is read from its backup copy.
- Settings or a progress are one object, read at the start and written when they changed; one bad value gives its default and does not lose the others (`SavedDocument`, `SaveCodec`, example `SaveOnBackgroundExample`). A save that fails never stops the game, and a file the game refuses, such as one of a newer version, can be kept aside as soon as it is read. The game knows whether the file was read, missing, refused or unreadable and whether a copy is kept, to ask its player before it replaces the only one (`SavedDocument.getLoad`, `isRefusedKept`).
- A machine without a folder to save in still plays: its saves last until the game ends, and the game can tell the player (`SaveStore.openOrOff`, `isOff`).

## Tweens, timers and easing
<!-- area-state: Available | phase: 5–6 -->

[`features/timing-and-tweens.md`](features/timing-and-tweens.md)

- A value moves from one number to another over a duration, along one of 11 easing curves, and ends exactly on its target (`Tween`, `Easing`, example `TweenExample`).
- Moves follow each other over one or several values, with waits between them, once or without end: a banner that comes, stays and goes, a pulse (`TweenSequence`, example `TweenSequenceExample`).
- A gauge follows a value by steps and stops exactly on it, a position goes around a period, a color is mixed from two others (`Values`, `Argb.mix`, example `ValuesExample`; [`features/core-foundation.md`](features/core-foundation.md)).
- A delay, a repeating period or a cooldown counts the time of the simulation, so a pause stops it; a long step fires a repeating timer as many times as it elapsed (`Timer`, example `TimerExample`).

## Text
<!-- area-state: Available | phase: 5–6 -->

[`features/text.md`](features/text.md)

- A monospaced font cut from the cells of a sheet (example `BitmapFontExample`), or a font whose letters have their widths and kerning, read from the text file of BMFont, Hiero or Littera (example `ProportionalFontExample`).
- A TrueType font (`.ttf`) read while the game runs, at any size and for the characters the game chooses, with its kerning (example `TrueTypeFontExample`).
- Arabic, Hebrew and Hindi, alone or mixed with another language, in a text, a box or a text field: joined letters, marks, order from right to left. Pictures inside a text: emoji and button icons drawn by the game (example `ScriptTextExample`).
- A text is laid out in a box: wrapped, aligned, spaced, scaled, measured before it is drawn, and paged when it is longer than its box (`TextBox`, example `TextBoxExample`).
- The layout is the same on every platform.

## Interface widgets
<!-- area-state: Available | phase: 5–6 -->

[`features/ui-widgets.md`](features/ui-widgets.md)

- Menus of labels, buttons, on/off settings, choices, sliders, steppers and scrolling lists, in pages opened from a button and closed by *back* (examples `MenuExample`, `ValueWidgetsExample`, `StepperExample`, `ListExample`).
- The same menu is played with the keys, a gamepad, the mouse or a finger; a held direction repeats; the focus follows the order of the page, or links for a grid or a dialog (example `MenuDesktop`).
- The actions of the game drive its menus in one call (`UiActions`), and the game is told of each focus move, activation, change of value and *back*. A button may hold what it does (`Button.setAction`, example `PauseDialog`).
- A theme gives the font, the colors of each state and images that stretch to any size.
- Command panels: buttons with an icon and their key, tooltips, shortcut keys, gauges, and a grid (example `CommandPanelExample`).
- Text fields with a caret, a selection and the clipboard, typed with a keyboard, an input method or the keyboard of a phone; on Android the menu of the system copies and pastes by touch (`TextField`, example `TextFieldExample`).
- For Arabic or Hebrew, one call turns a whole menu the other way round, places, alignment, pointer and left and right keys, without a second page (`UiScreen.setMirror`, example `MirroredMenuExample`); the panels of an inventory change sides too (`InventoryUi.setMirror`).
- A game writes widgets of its own (`CustomWidget`, example `CustomWidgetExample`).
- The pages may be written in a file the desktop editor lays out with the mouse ([`features/interface-pages.md`](features/interface-pages.md), example `PagesExample`).

## Particles
<!-- area-state: Available | phase: 5–6 -->

[`features/particles.md`](features/particles.md)

- Sparks, smoke, dust, rain or fire: many small images that appear by bursts or at a rate from a point, a rectangle or a circle, move, turn, grow, change color, fade and die (`ParticleEmitter`, example `ParticleExample`).
- They live in the world, in meters, and move with the simulation; they are squares of a color or the frames of a sheet, glowing if wanted.
- They take the light of the scene, a tint that may change at every frame, and may meet a ground, where they die, stay or bounce, on one line or across the depth of a floor seen from the side; the game reads where they landed and their size there, to leave a mark or a splash of that size (example `ParticleGroundExample`).
- They may land on a floor of any shape, the tiles and the slopes of a level, or splash on it, go on hidden and show again under it, as a rain over a bridge; and a game may draw them its own way, as streaks (`ParticleFloor`, `ParticlePainter`, example `ParticleFloorExample`).
- A wind carries them, light flakes at once and heavy drops little by little, and the rate of an emitter goes up and down while the game runs (example `ParticleWindExample`). A streak points where it goes.
- A rain or a snow fills what the camera shows, at the same density wherever it moves and however it zooms, leaning with the gusts, the large drops faster than the small ones if wanted (`Precipitation`, example `PrecipitationExample`); a game makes a weather of it with the tints, the flashes and the sounds.
- An effect starts several emitters together, each with its delay and its duration, from a file: the flash, the sparks and the smoke of an explosion, at several places at once (`ParticleEffect`, example `ParticleEffectExample`).
- An emitter holds a fixed number of them: the extra ones are dropped and counted. The same seed gives the same particles.
- They are described in a file (`ParticleLoader`, example `ParticleLoaderExample`), and an emitter takes a new definition while the game runs. A bank keeps the emitters of a scene together (`ParticleBank`, example `ParticleBankExample`).

## Texture atlas
<!-- area-state: Available | phase: 5–6 -->

[`features/texture-atlas.md`](features/texture-atlas.md)

- A game lists the images of a scene and the cache packs them into a few shared textures, so that OpenGL draws many sheets in one call; nothing else changes in the game, and the pixels on the screen are the same (example `AtlasExample`).
- The build of a game may pack its images and sprite sheets into an atlas file with the editor command `pack`; the empty borders of the sprites are cut, which saves memory, and the game loads the file in one line (example `PackedAtlasExample`).
- A sprite sheet is made of frames anywhere in its image, trimmed or not (example `FrameSheetExample`).
- The sheets Aseprite exports load with their tags as animations and the pivot of a slice (example `AsepriteExample`).

## Frame capture
<!-- area-state: Available | phase: 5–6 -->

[`features/frame-capture.md`](features/frame-capture.md), [`features/reference-checks.md`](features/reference-checks.md), [`features/take-recording.md`](features/take-recording.md)

- A game reads the frame it has just shown: its own pixels, or the window as the player sees it, and saves it as a PNG file (`PngEncoder`, examples `ScreenshotExample`, `ScreenshotDesktop`).
- A game played without a window is recorded step by step for its trailer: its frames as a lossless video, its sound and the moments to find again (`TakeRecorder`, example `TakeRecordingTest`), then drawn by `scripts/trailer.py` ([`trailer.md`](trailer.md)).
- The tests of every renderer read their frames the same way.
- A frame is compared with a reference picture: a mask, a tolerance per channel and a share of different pixels; the result tells where they differ and draws it (`FrameComparison`, `FrameDifference`, example `FrameComparisonExample`).

## Lights and layer effects
<!-- area-state: Available | phase: 5–6 -->

[`features/lights-and-layer-effects.md`](features/lights-and-layer-effects.md)

- A filter of the game is applied to the frame drawn so far, after a chosen layer and inside a view: the world is blurred, the heads-up display stays sharp (`CommandBuffer.effect`).
- An ambient color darkens a scene and colored lights that move light it; the layers drawn after stay unlit (`CommandBuffer.lighting`, `light`).
- The walls of a tile map, a crate or a door stop the lights and cast shadows, sharp or soft with the size of the light (`Occluder`, `TileShadows`, example `CaveExample`). The buildings of an isometric or hexagonal map do too, from their foot to their roof (`IsometricMapExample`).
- A normal map on a sprite or on tiles makes a light follow the direction they face (`Sprite.setNormalMap`, `TileMap.setNormalMap`).
- All of it in a dark room with a torch, the same pixels on every renderer: example `LightsExample`.

## Raster effects
<!-- area-state: Available | phase: 5–6 -->

[`features/raster-effects.md`](features/raster-effects.md), [`features/themes.md`](features/themes.md), [`features/background-file.md`](features/background-file.md) (the water file)

- The few colors of an image are replaced line by line of the screen: a vertical gradient by bands, or the underwater colors below a line that moves. Each object has its own palette, and no image is baked per variant.
- After a chosen layer, the lines of the picture are shifted, as a wave, or show another line, as a reflection; the heads-up display drawn after does not move (`LineScroll`). Columns drawn beyond the edges of the screen fill its borders (`CommandBuffer.setGuard`).
- A water is read from a file: its rest line, tide, waves, tint and surface line (`Water`, example `WaterExample`).
- A theme file gives a level its look: sky, colors by height, tints, background and water. A game fades from one theme to another, over a time or as the camera moves (example `ThemeFadeExample`), or lets themes follow each other in a loop, as the hours of a day, with the tint of the hour on what it draws and on its background (`ThemeCycle`, example `ThemeCycleExample`). A theme is generated from a few key colors (`ThemeGenerator`, a tool of the desktop editor, example `ThemeGenerateExample`).
- One light dims or colors a theme, a fade or a whole cycle at any frame, for a cloudy sky or a lightning, with everything drawn with their colors (`ThemeView.setLight`, example `ThemeCycleExample`).
- The layers of a background and the sprites placed in depth take such a palette too: with the one of a theme cycle, a whole stage changes its colors with the hour, line by line (`ParallaxLayer.setRaster`, example `RasterBackgroundExample`).
- The pixels are the same on every renderer (examples `RasterEffectsExample`, `RasterEffectsDesktop`, `RasterEffectsLwjgl`). No hardware graphics card is tested.

## Depth (2.5D)
<!-- area-state: Available | phase: 5–6 -->

[`features/two-and-a-half-d.md`](features/two-and-a-half-d.md)

- A point with a depth gets its place and its size on the screen by one true perspective, and a tap is converted back; the perspective has its own camera or follows the 2D camera of the game, whose zoom enlarges everything alike, as a lens, or moves the camera back and forth, the far scenery hardly changing (`Projection`, examples `ProjectionExample`, `DepthCameraExample`, `DepthDollyExample`).
- Ordinary sprites are placed in depth: the engine sorts and scales them, leaves out those that cannot be seen, and fades the far ones if asked (`DepthLayer`, examples `DepthSceneExample`, `DepthCorridorExample`, `DepthFlightExample`).
- A background layer takes a distance, and its parallax comes from it.
- A ground seen from above is drawn under the sprites by the same perspective, wherever the camera goes (`DepthFloor`, example `DepthFloorExample`).
- The objects of a world take a depth and are drawn in depth without sorting anything (`Depth`, `DepthObjects`).

## Perspective floor
<!-- area-state: Available | phase: 5–6 -->

[`features/perspective-floor.md`](features/perspective-floor.md)

- An image is shown as a floor that repeats forever, each row stretched and scrolled by its depth, or upside down as a ceiling of clouds (`PerspectiveLayer`, examples `PerspectiveFloorExample`, `PerspectiveFloorDesktop`, `PerspectiveFloorLwjgl`).
- A ground follows the camera of a scene in depth, forward and backward too, from an image seen from above (`DepthFloor`, example `DepthFloorExample`).
- A few independent values tune how deep the view is and how fast the plane goes, and change while it runs, without a seam nor a jump.
- A game writes the table of lines itself, for a road that bends and climbs (`LineTable`).
- The floors and ceilings of a background are read from its file (example `BackgroundExample`).

## Kinematic collision
<!-- area-state: Available | phase: 5–6 -->

[`features/collision.md`](features/collision.md), [`features/tile-sides-and-steep-slopes.md`](features/tile-sides-and-steep-slopes.md)

- Objects collide as boxes or as circles (`Collidable.setRadius`).
- A ray tells what a line meets first, a tile, an object or a rigid body, for a sight, a laser or an aim (`RayCaster`, `CollisionSystem.castRay`, examples `RayCastExample`, `LineOfSightExample`).
- A fast object never crosses a wall or a target between two steps (`Collidable.setSwept`, example `BulletExample`).
- Walls, doors, lifts and moving planks stop, push and carry the characters; one crushed is reported (`CollisionRole`, `SolidContactListener`, example `MovingPlatformExample`).
- A character pushes a crate and stands on it (`CollisionRole.PUSHABLE`, example `CrateExample`).
- Characters and crates follow the slopes and the solid sides of the tiles, once the map is given (`CollisionSystem.setTiles`, [Tile maps](#tile-maps)).
- A character runs along a track of lines and arcs, round a loop upside down when fast enough, and falls off when too slow (`Track`, `TrackRider`, `TrackSystem`, example `LoopExample`).
- No mass, rotation, friction, bounce or joints here: [Rigid bodies](#rigid-bodies) bring them.

## Rigid bodies
<!-- area-state: Available | phase: after 5 -->

[`features/rigid-bodies.md`](features/rigid-bodies.md)

An optional module, `dynamics`: a game that does not use it pays nothing.

- Circles, boxes and convex shapes with a mass turn, fall, slide with friction and bounce, stand on the tiles, and sleep once at rest (`RigidBody`, `DynamicsSystem`, example `BoxStackExample`).
- Fast bodies do not cross thin walls; triggers and contacts are reported (`RigidContactListener`).
- Joints: ropes, rods, springs, hinges with limits and a motor, welds (`DistanceJoint`, `RevoluteJoint`, `WeldJoint`, example `RopeBridgeExample`).
- The kinematic characters stand on the bodies, ride them, push the light ones and are stopped by the heavy ones (`DynamicsSystem.attach`, example `PushCratesExample`).
- A ray finds the nearest body by its real shape (`DynamicsSystem.castRay`, example `PlankCoverExample`).
- A body holds several shapes or a concave outline: a hammer, a cup, a cart (`CompoundShape`, example `SledgeHillExample`).
- The bodies slide down the slopes of a tile map, land on its one-way platforms and are held by its sided cells (`DynamicsSystem.setTiles`, example `SledgeHillExample`).

## Game AI: paths, steering and state machines
<!-- area-state: Available | phase: 5–6 -->

[`features/game-ai.md`](features/game-ai.md)

- The cheapest way between two cells of a grid, with a cost per cell, in four or eight directions (`GridPathFinder`, `CostGrid`, example `GridPathExample`); to an area such as the side of a building, to the closest reachable cell, or spread over several steps (`GoalArea`, example `GoalAreaExample`).
- The way to the nearest of several places from every cell at once, and the places of a group around its target (`CostField`, examples `GoHomeExample`, `GroupMoveExample`).
- A state machine over the states of an enum: what happens on entering, during and on leaving each one, and the changes allowed (`StateMachine`, example `StateMachineExample`).
- A state holds others and what they share is written once: every state on the ground jumps, every state in the air falls, a hit interrupts them all (`StateMachineBuilder.nest`, example `NestedStatesExample`).
- The animation of each state plays when it is entered, and may lead to another state when it ends (`AnimationStates`, example `AnimationStatesExample`).
- Objects seek, flee, arrive, pursue, evade, wander and follow a path (`Steerer`, `Steering`, example `SteeringExample`); a flock keeps apart, aligned and together, and avoids the walls (`NeighbourGrid`, example `FlockExample`).

## Real-time strategy
<!-- area-state: Available | phase: 6 -->

[`features/real-time-strategy.md`](features/real-time-strategy.md)

Bog and Bone, a showcase game built on the public engine API: goblins against skeletons on a marsh.

- Units are selected and moved as groups; workers cut wood, mine gold and build; barracks train soldiers for close and distant combat.
- Two drawn maps and maps made from a seed, a fog of war in three settings, a minimap and a panel of commands.
- A player against the computer at three levels, the computer against itself as a demo, or two players over the local network or by address, with a lobby and a chat.
- Mouse and keyboard on the desktop, touch on Android.

## Debug overlay
<!-- area-state: Available | phase: 5–6 -->

[`features/debug-overlay.md`](features/debug-overlay.md), [`features/debug-tiles-and-markers.md`](features/debug-tiles-and-markers.md)

- A developer sees over the running game its frame rate, frame times and their graph, the draw calls, the memory, the last lines of the log, and lines of the game (`DebugOverlay`, `DebugOverlay.addLine`, example `DebugOverlayExample`).
- The shapes of the objects and of the rigid bodies are outlined over the world.
- The solid sides, floors, one-way tops and marks of the tiles, of a map or of the shapes a game gives to its collision, and the areas, paths, entries, checkpoints and exits of a level, are drawn over the world, each family switched on its own (`TileCollisionDrawing`, `LevelMarkersDrawing`, example `DebugTilesExample`).
- A profiler tells what takes the time of a frame: the update and each of its systems, the drawing, the present and the parts the game names, in the overlay or as text (`Profiler`, example `DebugOverlayDesktop`).
- Fox Hop, launched with `--debug` on the desktop, shows the overlay with `F3`.

## Editor
<!-- area-state: Available | phase: E1–E7 -->

[`features/editor.md`](features/editor.md) is the overview: the parts, their pages and the rules they share. An editor of the data the engine reads, built on the engine: what it shows is what the game shows.

Definition files, from the command line or a tool:

- Every value of a definition file is declared once, with its name, type, default, range and unit; a game declares its own formats the same way ([`features/parameter-schemas.md`](features/parameter-schemas.md), example `SchemaExample`).
- The command line checks every data file of a project (`validate`), and writes the JSON Schemas with which a text editor or an agent completes them (`schema`). A game adds its traits, formats and tools in a launcher of a few lines ([`features/editor-command-line.md`](features/editor-command-line.md), example `BombEditor`).
- Each change is a group of JSON Patch operations, checked by the reader of the engine, undone, redone and kept in a journal that the command `apply` replays on the files ([`features/edit-documents.md`](features/edit-documents.md), example `EditDocumentExample`).

Desktop window, on Windows, macOS and Linux:

- The files of a project are shown with icons and with the pictures of their sprites, searched and filtered by kind, those of a game too. They open in tabs with an inspector made from their schema, undo and redo, and views that run the engine; a particle file plays beside its values ([`features/desktop-editor.md`](features/desktop-editor.md), example `ParticlePreviewExample`).
- Sprite sheets with their cells and animations, and object definitions with their traits, sprite and collision shapes ([`features/object-editors.md`](features/object-editors.md), examples `SheetPreviewExample`, `ObjectPreviewExample`); a format of a game in a view of its own (example `GamePreviewExample`).
- Levels in the format of the engine: layers painted and auto-tiled, objects, shapes, marks, entries, checkpoints and exits placed; Tiled and LDtk levels imported once ([`features/level-format.md`](features/level-format.md), examples `LevelFileExample`, `LevelPreviewExample`, `LevelImportExample`).
- A brush that chooses the tiles, blocks of tiles, an assistant, a stage map of every level and exit, the import of a picture, and the game started at the cell under the pointer ([`features/level-editor-blocks-stage-map-and-picture-import.md`](features/level-editor-blocks-stage-map-and-picture-import.md), example `LevelToolsExample`).
- Tools of a game in the level tab, which edit its own data on the picture of the level, with the undo and the saves of the editor ([`features/level-format.md`](features/level-format.md), example `CoinTool`).
- Interface pages, their widgets moved, resized, added and ordered in the view ([`features/interface-pages.md`](features/interface-pages.md), example `PagesPreviewExample`).
- Themes, with a grid of their colors, a preview over a level, a fade and a generator ([`features/themes.md`](features/themes.md)).
- An image per system with its own Java runtime, its launchers started on Windows, macOS and Linux by the build that makes it ([`features/editor-distribution.md`](features/editor-distribution.md)).
- Not built: the tabs for the lights and layer effects, the scene flows and state machines, the input bindings and the strings files.

In the running game:

- In a development build, on the desktop or on a phone, a developer selects an object, changes its values, places and removes the objects of a level and paints its cells, pauses, steps, slows and undoes; the game follows between two steps ([`features/in-game-editor.md`](features/in-game-editor.md), examples `LiveEditExample`, `SheetReloadExample`, `LevelEditExample`). Backgrounds and waters follow too ([`features/background-file.md`](features/background-file.md), example `BackgroundReloadExample`). Fox Hop shows it: `F4` with `--debug` on the desktop, two fingers held on the same half of the frame on Android in a build with `showcase.develop=true`.
- In a development build, the menu a game shows is laid out over the game: its widgets are dragged, resized and undone where they are drawn, and the menu follows its file ([`features/interface-pages.md`](features/interface-pages.md), example `PagesEditExample`).
- The desktop window attaches to the running game, on the same machine, over the local network or USB, and each side follows the changes of the other ([`features/editor-attachment.md`](features/editor-attachment.md), examples `EditSessionExample`, `GameAttachmentExample`). A release build holds none of it.
- A game lets its players change what it allows; their changes stay in the storage of the player and survive an update of the game where they still apply ([`features/player-editor.md`](features/player-editor.md), example `PlayerEditExample`).

For agents and the CI:

- `render` draws a level, an object, a sheet, a particle file, a theme or a format of the game into a PNG without a display, and `serve` drives the editor over the Model Context Protocol, with the checks and the undo of a person ([`features/editor-agents.md`](features/editor-agents.md), examples `LevelPictureExample`, `LevelServerExample`; how an agent uses it: [`agent-workflow.md`](agent-workflow.md), "Editing data with the editor").
- `playtest` runs a level off screen from a script of actions and a seed, at the update rate of the game, and reports each expectation passed or failed ([`features/playtest-bots.md`](features/playtest-bots.md), example `PlaytestExample`).
- The build checks the editor against every change of the engine: the files round trip, the schemas match the factories, and a view draws the same as the game.

## Not provided

- A scripting language.
- A full physics engine in the core modules: the collision is kinematic (ADR-0210), and rigid bodies are the optional module `dynamics` (ADR-0221). No soft bodies, cloth or fluids.
- Online services: matchmaking, server lists, relays.
- 3D.

What a feature leaves out is in the section "Not done" of its page.

## Keeping this page current

- A change that adds, removes or changes what a game can do updates the bullet of its area in the same pull request, in plain words, without implementation detail, with the example that shows it. The rules and the values go to the feature page ([`documentation.md`](documentation.md), "What goes where").
- The state of an area is the `area-state` line right under its heading (an HTML comment, `<!-- area-state: <state> | phase: <phase> -->`): *Specified*, then *In progress* when a part is built, then *Available* when its feature pages are, with their examples.
- The table and the summary line at the top are generated from those lines (ADR-0218): run `python3 -I scripts/generate-docs.py` after changing one, never edit them by hand.
- A new area gets its section with its `area-state` line, where it belongs in the reading order, which the table follows. Every feature page is linked from the section of its area; `scripts/check-docs.py` checks it.
