# Engine features

**Status: VALIDATED — what the engine lets a game do, area by area. Kept up to date by every batch that changes a capability (see "Keeping this page current" below).**

One line per capability, no implementation detail. Each area links to its feature page, which holds the rules and values. The *State* column says where each area stands:

- **Specified**: decided and documented; no code yet.
- **In progress**: some batches merged; the page lists what works.
- **Available**: implemented, tested, with an example.
- **Planned**: in the roadmap, not yet specified in detail.

Complete small games show the areas working together, in `lionengine-showcase`: Neon Rally (ADR-0104), a two-paddle ball game with a menu, mouse and keyboard players, a computer opponent, a horizontal and a vertical view, window and full-screen resolutions, rebindable keys and sounds; and Pearl Puff (ADR-0111), a maze chase in a coral reef on the object model and the standard traits, with jellies played by the computer, a reverse mode where the players are the jellies, two players on one screen, crafted and random mazes drawn as a tile map, a camera that shakes, streamed OGG music and an animated background; both played on the desktop and tested headless.

Today the build skeleton, the cross-module contracts ([`features/contract-skeleton.md`](features/contract-skeleton.md)), the core foundation ([`features/core-foundation.md`](features/core-foundation.md)), the game loop with asynchronous loading ([`features/game-loop.md`](features/game-loop.md)), the scenes with their overlay stack and declared flow ([`features/scenes.md`](features/scenes.md)), the file, memory and application-stream resource providers ([`features/resources.md`](features/resources.md)), the platform with rendering, headless and in a desktop window ([`features/platform-and-rendering.md`](features/platform-and-rendering.md)), the image decoding, image cache and sprite sheets with their definition files ([`features/sprite-sheet.md`](features/sprite-sheet.md)), the sprites drawn with render commands ([`features/sprite.md`](features/sprite.md)), the animated sprites ([`features/animated-sprite.md`](features/animated-sprite.md)), the screen and display modes ([`features/display-modes.md`](features/display-modes.md)), the output filters of the desktop renderer ([`features/output-filtering.md`](features/output-filtering.md)), the audio contracts ([`features/audio-short-and-long-sounds.md`](features/audio-short-and-long-sounds.md)) the six batches of the object model ([`features/ecs.md`](features/ecs.md)) and the standard traits, position, movement, gravity, jump, collision with objects and tiles and lifetime, with their pipeline and the model for game-defined traits ([`features/standard-traits.md`](features/standard-traits.md)), exist: and the tile maps, loaded from Tiled or built in code, drawn, destroyed and solid ([`features/tile-map.md`](features/tile-map.md)), and the camera, moved, zoomed, animated, shaken, following an object smoothly with a dead zone and an offset, and kept inside the level bounds ([`features/camera.md`](features/camera.md)), and the wire format, transports, sessions and players of the network ([`features/network.md`](features/network.md)), exist: the game loop, scenes and navigation, images, sprites and animations, tile maps and the camera are *Available*; resources and data files, window and display, audio, objects and behaviors, input, platforms, and multiplayer and network are *In progress*; every other area is *Specified*.

| Area | State | Phase |
|---|---|---|
| [Game loop and timing](#game-loop-and-timing) | Available | 1–2 |
| [Scenes and navigation](#scenes-and-navigation) | Available | 1–2 |
| [Resources and data files](#resources-and-data-files) | In progress | 1 |
| [Window, display and rendering](#window-display-and-rendering) | In progress | 1–2 |
| [Images, sprites and animations](#images-sprites-and-animations) | Available | 2 |
| [Audio](#audio) | In progress | 2 |
| [Objects and behaviors](#objects-and-behaviors) | In progress | 3 |
| [Tile maps](#tile-maps) | Available | 3 |
| [Camera](#camera) | Available | 3 |
| [Input](#input) | In progress | 3–4 |
| [Platforms](#platforms) | In progress | 1–4 |
| [Multiplayer and network](#multiplayer-and-network) | In progress | 5 |

## Game loop and timing

[`features/game-loop.md`](features/game-loop.md)

- The game runs at a fixed simulation rate (60 updates per second by default, configurable), identical on fast and slow machines.
- Motion is drawn smoothly between updates, whatever the display rate.
- Pause and resume without jumps; slow motion and fast motion from 0.1× to 4×, for example for bullet time.
- Under heavy load the game slows down briefly instead of freezing; the lost time is reported.
- Menus and other presentation-only effects keep animating during pause and slow motion.
- Long loads can run in the background, with a progress value for a loading screen.
- Every behavior can be tested without a window, with a clock that the test controls.

Works now: the fixed-step loop with interpolation, catch-up, lag cap and report, pause, time scale, snapping, fail-fast stop, and the inbox for events from other threads (example `GameLoopExample`); background loading on worker threads with progress and load groups for a loading screen, images first (example `LoadingScreenExample`).

## Scenes and navigation

[`features/scenes.md`](features/scenes.md)

- A game is split into scenes: introduction, menu, level, pause, credits.
- The links between scenes are declared in one place: "on *finished*, go to the menu", "on *start*, if a slot is selected, go to the level".
- A pause menu or dialog can be shown over a scene, which stays visible but frozen.
- Mistakes in the links (unknown scene, missing start) are reported at startup.
- Data shared between scenes (save slot, level, score) lives in one game-owned object.

Works now: one active scene, switched by the game at a frame boundary, with every scene exited and disposed before the next is entered (example `SceneExample`); a pause menu or dialog shown over a scene, which stays visible but frozen and continues where it was once the menu closes (example `PauseOverlayExample`); the links between scenes declared in one place, as scene ids and named triggers with conditions on the game's data, checked at startup, replacing a scene, opening and closing an overlay, or ending the game from any scene (example `SceneFlowExample`).

## Resources and data files

[`features/resources.md`](features/resources.md), [`features/core-foundation.md`](features/core-foundation.md)

- Files are named by a logical key (`sprites/hero.png`) wherever they are: folder, ZIP archive, memory, Android assets, or a stream given by the game.
- Several sources can be stacked; the first one that has a file wins, so a mod folder can override the base data.
- Loaded data is shared and freed when nobody uses it any more.
- Game data (sprite sheets, animations, maps, object definitions, input bindings) is written in JSON; a mistake is reported with the file, line and field.
- Object types used by data files are registered by name (`game:enemy`), so data can create them without code changes.
- A seeded random generator gives the same results on every platform.

Works now: reading JSON data files with exact error positions, typed parameters with strict fields, the registry of data-driven types, logging and the seeded random generator (examples `DefinitionExample` and `RandomExample`). Files are opened by key from a folder, from memory or from streams registered by the game, with providers stacked so that the first one having a key wins (example `ResourcesExample`). Decoded images are cached and shared by the image cache, which follows the cache convention every module that caches decoded data must pass. ZIP archives and Android assets come with the next resources batch.

## Window, display and rendering

[`features/platform-and-rendering.md`](features/platform-and-rendering.md), [`features/display-modes.md`](features/display-modes.md), [`features/output-filtering.md`](features/output-filtering.md)

- The game draws at a fixed logical resolution (for example 320 × 180) and the engine scales it to the window: keep the aspect ratio, whole multiples only (crisp pixel art), or stretch.
- Windowed, borderless full-window and full-screen modes, with resolution and refresh-rate selection where the platform allows it, and the window size in windowed mode; the game reads what was actually applied.
- Output filters on the final image: none (sharp pixels), smooth, `HQ2X`-style upscaling, CRT effect; custom filters can be added.
- Drawing is done in layers; several views can share the screen (split screen, minimap).
- The window reports resize, focus, background and close; closing can be confirmed by the game.
- Version 11 opens on the default monitor; on high-density (HiDPI) screens the scaling works on real device pixels, so whole-multiple scaling stays crisp. Choosing another monitor is not offered yet (ADR-0043).

Works now: the scaling of the logical frame to any surface size with the three policies; drawing with render commands (textures, positions, scale, rotation, tint, opacity, layers, views); a desktop window that shows the game, scales it when resized, pauses when iconified and stops when closed unless the game vetoes it (example `MovingRectangleDesktop`); and a headless platform with a recording renderer on which a game runs, draws and reacts to resize, background, foreground and close, for tests without a window (examples `HeadlessGameTest`, `MovingRectangle`). The game asks which screen modes the platform offers, switches the desktop window between windowed, borderless full window and full screen (falling back to full window where the system has no exclusive full screen), and is told of every display change, with what was applied and why (example `ScreenModeExample`). It opens its window at the size it wants (for example three times the logical frame) and resizes it from a settings menu; a window larger than the screen is reduced to fit and reported (example `WindowSizeExample`). It lists the monitor's display modes (resolution, refresh rate, color depth) and requests one: in full screen on the desktop the monitor switches to the nearest listed mode and gets its own mode back afterwards, and a mode that is not available is reported with the one used instead (example `DisplayModeExample`). The display feature is complete; the sizes of the display modes on a scaled (Retina) macOS screen are still to be verified (`OQ-174`). The game requests output filters as a chain (one scaling filter, then post effects) and learns which ones were applied: a filter the renderer lacks falls back (`HQ2X` to smooth, then to sharp pixels) or is skipped, with the reason (example `OutputFilterExample`). On the desktop the frame is scaled sharp, smooth (bilinear) or with a pixel-art scaler (`Scale2x`, standing in for `HQ2X` until its license is recorded, from a scale of 2). A game adds its own filters (for example scanlines or color grading) by registering them on the renderer: the desktop runs their CPU version on the presented frame, and a renderer without the needed version skips them with the reason (example `ScanlinesExample`). GPU filters, CRT and the real `HQ2X` come later with OpenGL and the `HQ2X` license record.

## Images, sprites and animations

[`features/sprite-sheet.md`](features/sprite-sheet.md), [`features/sprite.md`](features/sprite.md), [`features/animated-sprite.md`](features/animated-sprite.md)

- PNG images are loaded on every platform with the same result; sprite sheets cut an image into a grid of frames.
- Many sprites can share one image; each can be moved, scaled, rotated around its pivot, tinted, faded, flashed to a silhouette or color-graded.
- Color variants of one sprite (team colors) from a color mapping, without extra image files.
- Animations from frames and durations: play once, loop or ping-pong; pause, resume, stop.
- Animations advance with the simulation, so they stay in sync with gameplay.

Works now: decoding PNG images of every kind but interlaced and animated ones, with the same result on every platform and size limits against oversized files, and on desktop JPEG, GIF and BMP images through the optional ImageIO decoder (first frame only, same limits; example `ImageFormatsExample`); an image cache that decodes each image once, shares it and its texture between scenes, keeps modified copies as their own images, frees each image with its last user, reports its memory with an optional limit, reloads a changed image during development, and refuses use from another thread than the game's (examples `ImageDecodingExample`, `ImageCacheExample`); sprite sheets that cut an image into a grid of cells, with margin and spacing, grouped by id and released together (example `SpriteSheetExample`), read from JSON definition files that also declare animations and color templates, with every mistake reported by file, line and field (example `SheetLoaderExample`); sprites showing an image or a frame of a sheet, moved, scaled, mirrored and rotated about their pivot, drawn with render commands in layers (example `SpriteExample`), any number of them sharing one image and its texture, beside modified copies drawn as images of their own (example `SpriteSharingExample`); sprites tinted and faded every frame at no cost, flashed to a silhouette or color-graded (gray, sepia, brightness) once and shared, with the same colors on a backend that cannot tint (example `ColorTransformExample`); color variants of one sprite such as team colors, from the color templates of its definition file, each computed once and shared, combinable with the other color effects (example `TeamColorExample`); animations defined in code or read from the sheet definition, with frame durations in seconds and their loop mode (example `AnimationDefinitionExample`), played from the update step (play, pause, resume, stop; loop, ping-pong or once), at the same speed whatever the step (example `AnimatorExample`); animated sprites drawn in the game loop, their frame advanced by the update step only and drawn at interpolated positions (example `AnimatedSpriteExample`). Text drawn with a bitmap font: the glyphs of a sprite sheet, one per cell, monospaced, scaled, tinted, aligned left, centered or right, a missing lower-case letter drawn upper case, scores and times written without memory churn (example `BitmapFontExample`). Optional platform image decoders (other formats than PNG) are not written yet.

## Audio

[`features/audio-short-and-long-sounds.md`](features/audio-short-and-long-sounds.md)

- Sound effects that start quickly and can be played many times at once (16 voices by default, the least important ones cut first).
- Random variants of an effect without immediate repetition, or several layered together (an explosion).
- Music and ambient sounds streamed with little memory; playlists that chain tracks and can loop.
- Volume per sound, and per group (music, effects, interface) with fades.
- WAV everywhere, OGG Vorbis on desktop and Android.

Works now: the audio contracts under every backend: sounds as 16-bit PCM, decoders, and a backend that plays sounds on voices and reports their end; a fake backend with a manual clock tests audio code without a sound card (example `BeepExample`). Short sound effects: WAV files decoded by the engine, preloaded by a scene (or on first play) and shared, at most 10 s long, an optional memory limit; played on 16 voices with priorities, the oldest least important voice cut first, or the new sound dropped or refused (example `ShortSoundExample`). Variants of an effect chosen at random, never the same twice in a row, with weights to make some rarer, the same choices for the same seed on every platform without touching the game's randomness; several layers of an effect started together, such as an explosion (example `VariantSetExample`). Music and ambient sounds of any length streamed from their files with a small fixed memory (about 0.37 s decoded ahead at 44.1 kHz), or decoded entirely for a short loop; prepared by a scene so that they start at once, and released on exit; playlists that chain tracks, stop or loop at the end, and skip a missing or broken track and tell the game (example `LongSoundExample`). A master volume and a volume per sound, changed while they play; any sound looping without gap, an effect, a streamed or a decoded ambient sound, or a looping track that holds its playlist; one sound, a playlist or every sound paused and resumed where it was, as when the game goes to the background (example `AudioControlsExample`). Sound on the desktop speakers through Java Sound: up to 32 sounds mixed at once, any WAV rate, mono or stereo, within 50 ms of the request (example `JavaSoundExample`). Volume per group, music, effects, interface and groups of the game, for a settings screen; a sound or a whole group faded smoothly to a volume over a duration, the game told when the fade ends, for a music fade-out on scene exit, a fade-in or a crossfade (example `MixerGroupExample`). OGG Vorbis files on desktop, for music streamed, looped or in playlists and for effects, with the same sound as the reference decoder; a broken, cut or unsupported OGG file is refused without exhausting the memory (example `OggVorbisExample`). Android sound, OGG included, comes in Phase 4. A broken or unreadable sound ends alone and is reported to the game, the others play on.

## Objects and behaviors

[`features/ecs.md`](features/ecs.md), [`features/standard-traits.md`](features/standard-traits.md)

- Objects are created and destroyed at any time, and receive or lose behaviors ("traits") while the game runs.
- Ready-made behaviors: position and size, movement with a speed limit, gravity, jump (with the forgiving "coyote time" and jump buffering), collision with layers and triggers, limited lifetime.
- Objects stand on and bump into solid tiles of the map.
- Games add their own behaviors and logic in the same way as the ready-made ones, in a fixed, documented order.
- Designed for at least 1,000 moving objects per frame, including on mid-range Android phones.
- Objects can be described in JSON and created from the description.

Works now: a world of objects created and removed by ID at any time, the changes applied together at the end of the step so that the game never sees an object half created; an ID kept after its object is gone is recognized as stale and never points to a newer object, so a camera or an enemy holding it can check it safely; several worlds side by side; sized once for the busiest moment, creating and removing objects costs no memory churn (example `ObjectLifecycleExample`). Games define their own behaviors as plain data (traits), register each kind once, and give, replace or take them from objects while the game runs, again applied together at the end of the step; removing an object takes its behaviors with it, and behavior data is recycled instead of reallocated (example `TraitExample`). Queries list the objects having given behaviors and not others (for example "burning and not frozen"), kept up to date at the end of each step, walked without memory churn, in a reproducible order, with an explicit sorted copy when order matters; objects can be removed or changed while a query is being walked (example `QueryExample`). Games add their own logic as systems placed by a number in a fixed order, before, between or after the places of the ready-made behaviors, switched on and off from the next step; one call per step runs them all with the fixed step and then applies their changes together; the game is told synchronously when an object appears or disappears and when it gains or loses a behavior, in the order the changes happen, without memory churn (example `SystemExample`). A broken system or listener stops the game loudly instead of leaving a half-applied step. Each world has its own random generator, started from a seed given in its configuration: systems draw from it, so the same seed and the same play give the same game on every platform, worlds never disturb each other's numbers, and the world can be reseeded between two steps for a new round or a seed received from a server, without memory churn (example `RandomSpawnExample`). Measured: a step of 1,000 objects with the four ready-made behaviors (position, movement, gravity, lifetime) takes about 30 µs on the reference desktop runner, against a budget of 1 ms, and allocates nothing; ten times the objects means exactly ten times the work, checked by every build. The first ready-made behaviors exist: a position (the object center) and a size in meters, and a movement with a speed limit that keeps the direction, the same at 30, 60 or 120 updates per second; the position at the start of each step is kept for every object, so drawing between two steps stays smooth whatever moved the object; any object can be kept out of the ready-made movement by a behavior of the game (for example network copies), without memory churn (example `MovementExample`). Objects can fall under a gravity, pulling down or up, that stops speeding them up at a terminal velocity while leaving a faster dash or dive alone, and can live for a limited time, removed together with everything they carry at the end of the step their time runs out, the same at 30, 60 or 120 updates per second, without memory churn (example `FallExample`). Objects detect when their boxes start and stop overlapping, each told once with the two objects in a fixed order, the same on every platform and at 30, 60 or 120 updates per second; layers and masks choose who meets whom (a ghost can cross a zone unseen), trigger zones report what enters and leaves them, and an object removed while touching another one is reported as leaving; detection only, the game decides what happens; thousands of objects are checked with a grid instead of every pair, without memory churn (example `CollisionExample`). Objects stand on and bump into solid ground: a falling object lands exactly on the floor and is told it is grounded, walks across the floor without catching on the joints between tiles, stops against a wall or under a ceiling, and lands on the top of a wall it falls onto; trigger zones and objects that never move pass through; the same at 30, 60 or 120 updates per second, without memory churn (example `LandingExample`). The ground is the tile map itself, or anything else that can say which solid boxes overlap an area. Objects jump: a press on the ground jumps, a press just after walking off a ledge still jumps (the coyote time), a press just before landing is remembered and jumps on landing (the jump buffer), releasing early makes a lower jump when the game wants a variable height, and holding the button never jumps twice; the game only says whether its jump action is held, the same at 30, 60 or 120 updates per second, without memory churn (example `JumpExample`). All the ready-made behaviors run together in their fixed order, jump, gravity, movement, collision, lifetime, with the game's own logic between them (reading its controls before the jump, reacting to a collision before the lifetime), and give the same game whatever the display rate of the screen: the same steps at 60, 144 or 30 frames per second, checked through the game loop with a test clock (example `PipelineExample`). A game writes its own behaviors exactly like the ready-made ones, following the recipe of the [game development guide](game-development-guide.md), and runs them at its own place in that order: guards patrolling between two points, falling, landing and walking with the ready-made gravity, movement and collision, without memory churn (example `PatrolExample`). Objects described in JSON come with a later batch.

## Tile maps

[`features/tile-map.md`](features/tile-map.md)

- Maps made with the Tiled editor (JSON export) are loaded directly; maps can also be built in code.
- Tiles can be placed, changed and destroyed during the game; neighbors update their look automatically (auto-tiling).
- Solid tiles block objects; only the visible part of a map is drawn, so map size does not slow rendering.

Works now: a map built in code over a tileset image cut into tiles: tiles are placed, read and removed by their column and row, counted from the bottom-left corner upward like the world; a place outside the map or a tile the tileset does not have is refused at once instead of failing later, and placing or reading tiles costs no memory churn. The map keeps its tileset image loaded for as long as it is open, even after the scene let go of its own copy, and gives it back when the scene closes it (example `TileMapExample`). The map draws only the tiles in view, plus one tile around it by default, with the bottom row of the map at the bottom of the screen; drawing a huge map costs the same as drawing a small one and churns no memory (example `TileMapRenderExample`). Maps saved by Tiled in its JSON format load directly, with their tileset embedded or in its own file, the layer data plain, base64 or compressed (zlib, gzip), and the rows turned so that the bottom row of the editor is the bottom row of the game; maps of one scene share their tileset image; a Tiled feature the engine does not support yet (flipped or rotated tiles, infinite or isometric maps, several tile layers) is refused with a message naming the file, the line and the feature, and a missing file names its path (example `TileMapLoadExample`). A tile can be destroyed during the game: its neighbors change their look by themselves following an ordered list of rules on which of their 8 neighbors are filled, written in a small file named in the Tiled tileset or given in code, and the game is told of every change of every tile, at once, to start an effect or update a score (example `TileMapDestroyExample`). Tiles are solid or not, as marked in the Tiled tileset or in code; the map is placed in the world in meters, one meter per tile unless the game says otherwise, and tells the ready-made collision which solid tiles an area overlaps, so objects land on it and bump into its walls; a tile placed or destroyed blocks or stops blocking at once, and a mistake in the collision marks of a Tiled file is refused with its place in the file; asking costs no memory churn (example `TileCollisionExample`).

## Camera

[`features/camera.md`](features/camera.md)

- Follow an object with optional smoothing, a dead zone and an offset; stay inside the level bounds.
- Zoom in and out, instantly or with an eased animation, around the center or a chosen point.
- Screen shake, identical on every platform for the same seed.
- Convert between screen and world positions (for mouse or touch picking).

Works now: a camera over a world measured in meters: the game says how many meters the screen shows across, and the camera turns meters into pixels of the screen, with the world's Y up and the screen's Y down handled for it; one tile per meter keeps pixel art crisp. The camera is moved to a place or by a distance, zoomed at once from a quarter to four times (a range the game can change; a zoom outside it stops at the end), and drawing between two updates shows it gliding smoothly, while a cut to a new place can be made without a sweep. Each frame it gives the render code plain values only: the conversion for sprites, the visible area in meters, and the whole-pixel rectangle a tile map draws, so a screen tap converts back to the world point under it; reading them never changes the camera and costs almost no memory churn (example `CameraExample`). The camera follows an object of the world by its ID, rigidly or with a smooth delay that feels the same at 30, 60 or 120 updates per second; switching to another object glides there, a teleport cuts without a sweep, by an explicit call or past a chosen distance; when the followed object is removed the camera stops where it was, without error; no memory churn while following (example `CameraFollowExample`). The zoom can also glide to a new value over a chosen time, at a steady pace or eased in, out or both, arriving at the same moment at any update rate and drawn smoothly between updates; it zooms on the center or towards a chosen point of the world that stays still on the screen (the center while following an object), and a new zoom request takes over from wherever the zoom is (example `CameraZoomExample`). The camera shakes for an explosion or a hit: a strength in meters, a speed and a duration, fading out evenly to a still view; the shake is drawn only, the camera itself never moves, and a screen tap still lands on the world point under it; the same shake looks exactly the same on every platform and at any display rate, a new seed varies it, and a weaker shake during a stronger one is ignored instead of adding up; no memory churn (example `CameraShakeExample`). The camera stays inside the level: given its bounds, it stops at each edge after following and zooming, and centers the view on a level smaller than the screen, while a shake may still show a little past the edge; a dead zone lets the followed object move freely in the middle of the screen, the camera moving only to keep it in the zone, and an offset follows a point ahead of the object, for example where the hero runs to (example `CameraBoundsExample`).

## Input

[`features/input.md`](features/input.md)

- Games react to actions ("jump", "move") rather than keys; bindings can be changed and loaded from a file.
- Keyboard, mouse and touch on desktop and Android; gamepads on Android first.
- A quick tap is never missed and never counted twice.
- Several local players, each with their own devices and bindings.
- Input can be recorded and replayed.

Works now: the game names its actions ("jump", "fire", "move") and binds each to several keys, mouse and gamepad buttons, in code or in a bindings file where a misspelled key or action is reported with its line; game logic asks whether an action is down, was just pressed or was just released in this update, and each press is seen by exactly one update, a quick tap included, at 30, 60 or 120 updates per second; bindings can be swapped while keys are held, without memory churn (example `InputExample`). An analog action such as "move" reads a value from -1 to 1: keys give -1 or 1 as bound ("-KEY_LEFT"), gamepad sticks and triggers rest at 0 inside a dead zone (0.15 by default, per binding) and reach full value at their edge, and the strongest binding wins. The pointer position is read in the pixels of the game's frame whatever the window size and scaling, with a flag when it is outside the picture (example `InputExample`). On desktop the keyboard, the mouse buttons and the mouse position play the game (example `InputDesktop`): keys by their position, left and right modifiers apart, key repeat ignored; a device can be detached or moved to another player state without leaving keys stuck. When the window loses the focus every held key, button and stick is released, so nothing stays stuck; a gamepad plugged in or out is reported to the game in the next update and keeps its number while connected; several local players each read their own devices through their own bindings, and a device can be handed from one player to another; each update's actions can be recorded and replayed exactly (example `PlayersExample`). A settings menu binds the next key a player presses: the input tells which button was pressed first in an update, bound or not, so the key that opened the capture is never taken (example `KeyCaptureExample`). Desktop gamepads need a recorded library and are not available yet. Next: Android touch, keys and gamepads; the split-screen views come with the scene composition.

## Platforms

[`features/platform-and-rendering.md`](features/platform-and-rendering.md), [`features/build-skeleton.md`](features/build-skeleton.md), [`features/contract-skeleton.md`](features/contract-skeleton.md)

- Desktop (Windows, macOS, Linux) through Java AWT: the first reference platform.
- Android from API level 21, with the same game code (Phase 4).
- OpenGL rendering on desktop and Android, needed for the CRT filter (Phase 4).
- A headless mode for automated tests and servers.

Works now: desktop through Java AWT (a window, the loop on its own thread, events, rendering), desktop sound through Java Sound (example `JavaSoundExample`), and the headless platform for tests (examples `MovingRectangleDesktop`, `HeadlessGameTest`). The Android frontend and OpenGL are not started; the shared modules already dex and run on an Android API 21 emulator in CI (Android/DEX job, [`android-compatibility.md`](android-compatibility.md)).

## Multiplayer and network

[`features/network.md`](features/network.md), [`features/multiplayer.md`](features/multiplayer.md)

- Local multiplayer and split screen are covered by views and input players above (input players work now, example `PlayersExample`; the split-screen views come with the scene composition).
- Host a game on one machine and let others join by IP address and port with a player name; the host plays too, no dedicated server needed. A dedicated server can also run without a window.
- Every machine sees the same list of players with their ping and game-defined details (team, color, ready); the host can kick a player or close the game to newcomers.
- A built-in chat, to everyone or to one player, with a filter and flood protection.
- The server is the reference: it sends the real values of the objects about 20 times per second, so a client can never stay out of sync, even when packets are lost.
- Your own character reacts at once (prediction, corrected by the server if needed); other objects move smoothly (interpolation, about 0.1 s behind).
- Fits platformers and shoot'em ups (each player's input sent every step) and strategy games (orders sent as commands, only changed units sent).
- Games can send their own messages; servers on the local network can be found automatically.
- Designed for up to 16 players; a test mode simulates lag and packet loss on one machine.
- Not provided yet: encryption and passwords (the protocol is ready for them), internet matchmaking and NAT traversal, taking over when the host leaves.

Works now: the wire format: a game writes and reads the values of its messages (whole numbers in a compact form, exact decimal numbers, text with a length limit), and a damaged, cut, foreign or hostile packet is recognized and dropped without stopping the game (example `MoveOrderExample`); sending and receiving datagrams over UDP by IP address (IPv4 and IPv6) and port, between two parts of one program with no network, or through a simulated bad link with lag, jitter, loss, duplicates and reordering that gives the same result every run for a seed (example `PingExample`); sessions: a game hosts a server, its own player joining through an in-process link and the others over the network, and a player joins by IP address, port and name; a player of another game, version, content or protocol, a full or closed server, an empty, too long or already used name, or a refusal of the game's own password check is told the first reason why; connections stay alive on their own, a silent player or server is dropped after 10 seconds (configurable), a player who leaves or a server that stops tells the other side at once; every connection measures its round trip, its packet loss and its traffic, and counts what it rejected, without memory churn; foreign, damaged or spoofed packets are dropped and counted (example `JoinExample`); underneath, the connections already carry messages: important ones arrive exactly once and in order even over a lossy link, large ones (up to 64 KiB) split and put back together, frequent ones where only the newest counts (positions, snapshots) without memory churn, and a connection that cannot keep up is closed with its reason; every machine sees the same list of players, the host's own player marked, with their ping updated every second and game-defined details such as a team or a ready flag, and every machine is told the same joins, departures (with why), renames and changes in the same order even over a lossy link; the server sets the details, or a player asks and the game's own rule accepts or refuses, the refusal told to that player alone; a player can ask for a new name, refused when taken or invalid; the host kicks a player with a message, closes the game to newcomers, renames the server or stops it, without memory churn for the pings (example `LobbyExample`); games send their own messages and chat with the next batch.

## Not provided

A game editor (maps come from Tiled), a scripting language, a full physics engine (rigid bodies, joints), online services (matchmaking, server lists, relays), 3D.

## Keeping this page current

This page is part of the definition of done of every batch ([`../AGENTS.md`](../AGENTS.md) section 7, [`change-process.md`](change-process.md), [`templates/FEATURE-TEMPLATE.md`](templates/FEATURE-TEMPLATE.md)):

- a batch that adds, removes or changes what a game can do updates the matching bullet in the same pull request, in plain words, without implementation detail;
- the *State* column changes from *Specified* to *In progress* with the first merged batch of an area, and to *Available* when every batch of its feature page is merged with its example;
- a new feature page is added to the table and gets its own section; `scripts/check-docs.py` fails if a feature page is not linked from this page.
