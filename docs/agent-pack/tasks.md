# Tasks

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

One line per task: what to do, the module that holds it, the entry-point types, the example to copy. Search this file for the task, then read the notes of its row in the area file linked in the heading (units, lifecycle, the calls in order) and the signatures in `api/<module>.txt`. A type that is not in the pack does not exist.

## Platform and rendering ([`areas/010-platform-and-rendering.md`](areas/010-platform-and-rendering.md))

- Test a game without a window: run frames, post platform events, read the display state | `test-support` (test scope), `platform-api` | `HeadlessGame`, `HeadlessPlatform`, `RecordingBackend`, `RecordedCommand`, `Platform`, `PlatformEvent`, `CloseListener`, `FocusListener`, `LifecycleListener`, `PresentationGeometry`, `EffectiveResult` | `HeadlessGameTest`, `MovingRectangleTest`
- Draw with render commands: textures, positions, layers, viewports | `render-api` | `CommandBuffer`, `RenderBackend`, `TextureStore`, `Viewport` | `MovingRectangle`
- Capture the frame presented last, for a screenshot or a test | `render-api` (`render-awt`, `render-opengl`) | `RenderBackend`, `FrameSource` | `ScreenshotExample`, `ScreenshotDesktop`
- Record a take of a game played without a window, for a trailer: its frames as a lossless video, its sound and marks of what happened | `test-support` (test scope; `render-api`, `audio-mixer`) | `TakeRecorder`, `TakeFormat`, `TakeEncoder`, `FfmpegEncoder` | `TakeRecordingTest`
- Show a debug overlay: frame times and rate, draw calls, memory and allocation per frame, collision shapes, the last log lines | `debug` (`render-api`, `render-awt`, `render-opengl`) | `DebugOverlay`, `FrameStats`, `LogConsole`, `DebugLine`, `WorldDrawing`, `CollisionBoxes`, `BodyOutlines`, `AllocationCounter`, `RenderBackend` | `DebugOverlayExample`, `DebugOverlayDesktop`
- Find what takes the time of a frame: a profiler of the systems and of the parts of a frame | `debug`, `ecs`, `composition` | `Profiler`, `DebugOverlay`, `SystemListener`, `World`, `LoopHook` | `DebugOverlayDesktop`
- Draw over the game what the collision sees of a tile map and what a level holds: solid sides, floors, cell marks, areas, paths, entries, checkpoints, exits, with their names | `debug` (`tilemap`, `level`, `physics`, `render-api`, `camera`) | `WorldDrawing`, `TileCollisionDrawing`, `LevelMarkersDrawing`, `TileMap`, `TileMarks`, `Level`, `CameraView`, `Shapes`, `CommandBuffer` | `DebugTilesExample`
- Add light or darken with an image: glows, fire, sparks, shadows, light maps | `render-api` | `BlendMode`, `CommandBuffer`, `RenderCommand` | `GlowExample`
- Draw one sprite with a shader of the game: a hit flash, a dissolve, an outline, a distortion | `render-api`, `graphics` (`render-awt`, `render-opengl`; tests: `test-support`) | `CustomShader`, `CpuShader`, `ShaderInput`, `Material`, `FilterParameter`, `Sprite`, `Skeleton`, `RenderBackend` | `DissolveExample`
- Bend a picture: a flag, a cape, water, a rope, a road, a ground in perspective with a palette per line | `render-api` | `Mesh`, `CommandBuffer`, `WrapMode` | `FlagExample`, `GroundExample`
- Draw into a texture and show it: a minimap, a baked background, a mirror, tracks on the ground | `render-api` | `TextureStore`, `RenderBackend`, `CommandBuffer`, `TargetCommands` | `MinimapExample`
- Draw lines, rectangles, circles and polygons: debug boxes, ranges, paths, frames, bars, a field of view | `render-api` | `Shapes`, `CommandBuffer` | `DebugShapesExample`
- Draw the world zoomed under a heads-up display at its own size (a strategy or hack and slash view) | `render-api`, `camera` | `Viewport`, `CommandBuffer`, `RenderCommand`, `RenderStage`, `Camera` | `ZoomedViewExample`
- Draw detailed art smoothly under a zoom, without jagged or flickering lines | `render-api`, `graphics` | `TextureStore`, `TextureSampling`, `ImageCache` | `SmoothTextureExample`
- Launch a game in a desktop window, AWT or OpenGL, from its options and the factory of its first scene, with its devices, its sounds and its saves | `launcher-desktop`, `launcher-awt`, `launcher-lwjgl` (desktop only), `composition` | `DesktopLauncher`, `AwtLauncher`, `LwjglLauncher`, `LaunchOptions`, `GameFactory`, `GameContext`, `GameLaunch` | `MovingRectangleDesktop`, `MovingRectangleLwjgl`, `LaunchExample`
- Launch a game on Android from its options and its first scene, with its devices, its sounds and its saves | `launcher-android`, `composition` | `GameActivity`, `LaunchOptions`, `GameContext` | `MovingRectangleAndroid`, `DesertRunAndroid`, `SoundCheckAndroid`, `TouchTargetsAndroid`
- Launch a game on iOS from its options and its first scene, with its devices, its sounds and its saves | `launcher-ios`, `platform-ios`, `input-ios`, `audio-ios`, `graphics-ios`, `composition` | `GameApplication`, `IosPlatform`, `IosLogSink`, `IosInput`, `IosAudioBackend`, `CoreGraphicsDecoder`, `LaunchOptions`, `GameContext` | `IosExamples`
- Launch a game in a web page from its options and its first scene, with its devices, its sounds, its files and its saves | `launcher-web`, `platform-web`, `resources-web`, `graphics-web`, `input-web`, `audio-web`, `composition` | `WebLauncher`, `WebPlatform`, `WebLogSink`, `WebFiles`, `WebSaves`, `WebInput`, `WebAudioBackend`, `BrowserImageDecoder`, `LaunchOptions`, `GameFactory` | `WebExamples`
- Create the platform of a desktop window without a launcher | `platform-awt`, `render-awt` | `AwtPlatform`, `AwtRenderBackend`, `AwtSurface` | `DesertRunDesktop`
- Create the platform of a desktop window drawn with OpenGL without a launcher | `platform-lwjgl`, `render-opengl` | `LwjglPlatform`, `GlRenderBackend`, `GlContext` | `InputLwjgl`, `DepthLwjgl`
- Run the game on Android in an activity of its own, drawn with OpenGL ES 2.0 | `platform-android`, `render-opengl` | `AndroidPlatform`, `AndroidLogSink`, `GlRenderBackend`, `GlContext`, `Gl` | `DisplayModesAndroid`
- Choose the screen mode, the refresh rate and the filters on Android | `platform-android`, `render-opengl`, `platform-api`, `render-hqx` (optional) | `AndroidPlatform`, `DisplayRequest`, `DisplayMode`, `DisplayListener`, `GlRenderBackend`, `OutputFilter` | `DisplayModesAndroid`

## Runtime ([`areas/020-runtime.md`](areas/020-runtime.md))

- Start, update and stop an application | `runtime`, `core` | `GameLoop`, `LoopConfig`, `LoopState`, `Clock`, `UpdateCallback`, `RenderCallback`, `LagListener` | `GameLoopExample`
- Switch scenes and show a pause overlay | `runtime` | `SceneManager`, `Scene` | `SceneExample`
- Declare the scenes of a game and their links in one place | `runtime` | `SceneFlowBuilder`, `SceneFlow`, `SceneFactory`, `TransitionCondition`, `TransitionListener`, `SceneManager` | `SceneFlowExample`

## Core ([`areas/030-core.md`](areas/030-core.md))

- Read a definition file and register a data-driven type | `core` | `JsonReader`, `JsonValue`, `JsonObject`, `JsonArray`, `Configuration`, `Registry<T>`, `RegistryFactory<T>`, `DefinitionException` | `DefinitionExample`
- Declare the parameters of a data-driven type once, for its factory, its checks and an editor | `core` | `Schema`, `Parameter<T>`, `ParameterBuilder<T>`, `Alternatives`, `Unit`, `FormatHeader`, `Registry<T>` | `SchemaExample`
- Write a JSON document, such as a save file, or change one member of a document read | `core` | `JsonWriter`, `JsonValue`, `JsonObject` | `JsonWriterExample`
- Log messages | `core` | `Log`, `LogLevel`, `LogSink` | `DefinitionExample`
- Move a value over time along an easing curve (a slide, a fade, a pulse) | `core` | `Tween`, `Easing` | `TweenExample`
- Chain moves of one or several values: a banner that comes, stays and goes, a pulse without end | `core` | `TweenSequence`, `TweenSequenceBuilder` | `TweenSequenceExample`
- Follow a value smoothly, go around a period, draw between two steps, mix two colors: the small operations of a game | `core`, `graphics` | `Values`, `Argb` | `ValuesExample`
- Compute a sine or a cosine that is the same on every platform and never allocates | `core` | `Angles`, `EighthTurn` | `RopeBridgeExample` (a point of a turned plank), `RasterEffectsExample` (the functions by eighth of a turn: the swings of its camera, tide and hero)
- Wait, repeat or gate an ability in simulated time (a delay, a spawner, a cooldown) | `core` | `Timer` | `TimerExample`
- Drive the behavior of an object by states (a guard that patrols, chases, attacks and gives up; a character's idle, run and jump) | `core` | `StateMachine`, `StateMachineBuilder`, `StateHandler`, `StateTrack` | `StateMachineExample`
- Share a behavior between several states: ground states that all jump, air states that all fall | `core` | `StateMachine`, `StateMachineBuilder`, `StateHandler`, `StateTrack` | `NestedStatesExample`
- Show the texts of the game in the player's language, with plural forms and placeholders | `core`, `resources` | `StringTable`, `StringTableBuilder`, `PluralRule`, `PluralCategory`, `StringTableLoader` | `LocalizationExample`
- Draw reproducible random numbers | `core` | `RandomSource` | `RandomExample`
- Check a registry id or a name given by a player, a file or a network peer | `core` | `RegistryIds` | *(no example: the engine checks the ids it is given)*
- Sort the targets, the objects or the identifiers of a step without allocating | `core` | `Sorts` | `SortsExample`
- Check the arguments of a method: not `null`, finite, positive, not negative, in `[0, 1]` | `core` | `Checks` | *(no example yet: the engine checks its own arguments with it)*

## Resources ([`areas/040-resources.md`](areas/040-resources.md))

- Load a resource | `resources` | `Resources`, `ResourceKey`, `ResourceProvider`, `ResourceException`, `FileProvider`, `MemoryProvider`, `StreamProvider`, `StreamSupplier`, `ClassPathProvider` | `ResourcesExample`, `DesertRunDesktop`
- Keep settings and save slots between runs: whole writes with a backup, slots listed and deleted | `resources` | `SaveStore`, `SaveDecoder`, `FileStorageProvider`, `MemoryProvider`, `ResourceProvider` | `SaveStoreExample`
- Read the game files from a ZIP archive | `resources` | `ArchiveProvider`, `ResourceProvider`, `Resources` | `ArchiveExample`
- Read the game files from the Android assets | `resources-android` (contract in `resources`) | `AssetProvider`, `ResourceProvider`, `Resources` | `DesertRunAndroid`
- Save a game when the application goes to the background, and keep a game's settings between runs | `composition`, `resources`, `core`, `platform-api` | `SavedDocument`, `SaveCodec`, `SaveStore`, `Parameter`, `JsonWriter`, `LifecycleListener` | `SaveOnBackgroundExample`
- Keep settings and save slots between runs on Android | `resources-android` (provider and store in `resources`) | `ApplicationStorage`, `FileStorageProvider`, `SaveStore` | `SaveStoreAndroid`, `SaveStoreExample`

## Graphics ([`areas/050-graphics.md`](areas/050-graphics.md))

- Decode a PNG or GIF image into pixels and make a texture of it | `graphics`, `resources`, `render-api` | `PixelBuffer`, `PngDecoder`, `GifDecoder`, `ImageDecoder`, `ImageDecodingException`, `TextureStore` | `ImageDecodingExample`, `ImageFormatsExample`
- Write a frame or an image as a PNG file | `graphics` | `PngEncoder`, `PixelBuffer` | *(the screenshot example)*
- Check that a captured frame looks like a reference picture, ignoring a score, allowing a small difference per color channel, and see where it differs | `graphics` | `FrameComparison`, `FrameDifference`, `PixelBuffer`, `PngDecoder`, `PngEncoder` | `FrameComparisonExample`
- Decode JPEG or BMP images on desktop | `graphics-imageio` (contract in `graphics`) | `ImageIoDecoder`, `ImageDecoder`, `ImageCache.setDecoder` | `ImageFormatsExample`, `DesertRunDesktop`
- Decode JPEG, BMP or WebP images on Android | `graphics-android` (contract in `graphics`) | `BitmapFactoryDecoder`, `ImageDecoder`, `ImageCache.setDecoder` | `DesertRunAndroid`
- Load images once and share them between scenes, with their textures | `graphics` | `ImageCache`, `Image`, `PixelBuffer` | `ImageCacheExample`
- Cut an image into a grid of cells and group sheets by id | `graphics` | `SpriteSheet`, `SheetGrid`, `SheetGroup` | `SpriteSheetExample`
- Pack images into a texture atlas so that sprites of several sheets draw in one batch | `graphics` | `ImageCache.pack`, `ImageAtlas`, `Image.draw` | `AtlasExample`
- Pack the images and trimmed sprite sheets of a scene when the game is built, and load them from the atlas file | `graphics`, `editor` (desktop only, for the command) | `AtlasLoader`, `AtlasBuilder`, `BuiltAtlas`, `ImageAtlas`, `SheetLoader`, `SheetGroup` | `PackedAtlasExample`
- Draw the frames of a packed or trimmed image: rectangles anywhere in the image with their offsets in a common frame size | `graphics` | `SheetFrame`, `SheetFrames`, `SheetGroup`, `SpriteSheet` | `FrameSheetExample`
- Load a sprite sheet exported by Aseprite, with its tags as animations | `graphics`, `core` | `AsepriteLoader`, `SheetGroup`, `SpriteSheet`, `Animation`, `DefinitionException` | `AsepriteExample`
- Load a sprite sheet from its definition file | `graphics`, `core` | `SheetLoader`, `SheetDefinition`, `SheetGroup`, `SpriteSheet`, `DefinitionException` | `SheetLoaderExample`
- Draw a sprite: an image or a sheet frame, moved, scaled and rotated about its pivot | `graphics`, `render-api` | `Sprite`, `Image`, `SpriteSheet`, `CommandBuffer` | `SpriteExample`
- Draw text with a bitmap font: labels, scores and times | `graphics`, `render-api` | `BitmapFont`, `TextAlign`, `SpriteSheet`, `CommandBuffer` | `BitmapFontExample`
- Read a proportional font from a BMFont text file: letters of their own widths, kerning | `graphics`, `core`, `resources` | `FontLoader`, `BitmapFont`, `SheetGroup`, `DefinitionException` | `ProportionalFontExample`
- Read a TrueType font (`.ttf`) while the game runs, at any size, for any characters: no baking tool, translated texts, names typed by the player | `graphics`, `core`, `resources` | `TrueTypeLoader`, `TrueTypeSettings`, `BitmapFont`, `SheetGroup`, `DefinitionException` | `TrueTypeFontExample`
- Draw a text in Arabic, Hebrew or Hindi, or mixed with one: letters joined, order from right to left; place a caret or a selection in it | `graphics`, `core` | `TrueTypeLoader`, `BitmapFont`, `TextStyle`, `TextBox`, `GlyphLine`, `TextDirection`, `BidiLevels`, `TextClusters` | `ScriptTextExample`
- Put pictures inside a text: emoji, hearts, icons of the buttons of a gamepad | `graphics` | `TextPictures`, `BitmapFont`, `SpriteSheet` | `ScriptTextExample`
- Build a proportional font in code, from glyphs the game drew or a format of its own | `graphics` | `BitmapFontBuilder`, `FontGlyph`, `BitmapFont`, `SheetGroup`, `PixelBuffer` | *(none; `BitmapFontBuilderTest`)*
- Lay out text in a box: wrapped at spaces and line breaks, aligned, paged for a dialogue box | `graphics` | `TextBox`, `VerticalAlign`, `TextAlign`, `BitmapFont` | `TextBoxExample`
- Flash the screen on a hit, or fade to a color between scenes | `graphics`, `render-api` | `ScreenFlash`, `Easing`, `CommandBuffer`, `TextureStore` | `ScreenFlashExample`
- Draw particles: sparks, smoke, dust, rain, fire | `graphics`, `core`, `render-api` | `ParticleEmitter`, `ParticleDefinitionBuilder`, `ParticleDefinition`, `ParticleRange`, `ParticleArea`, `ParticleFrames`, `ParticleContact`, `ParticleLoader` | `ParticleExample`, `ParticleLoaderExample`, `ParticleGroundExample`, `ParticleWindExample`
- Play an effect of several emitters with one call: an explosion with its flash, its sparks and its smoke | `graphics` | `ParticleEffect`, `ParticleEffectLoader`, `ParticleEffectDefinition`, `ParticleEffectPart`, `ParticleEffectTiming`, `ParticleEmitter` | `ParticleEffectExample`
- Make a rain, debris or drops land on the tiles and the slopes of a level, and hide behind a floor to show again under it | `graphics` | `ParticleFloor`, `ParticleEmitter`, `ParticleRange` | `ParticleFloorExample`
- Draw particles by the game's own picture: streaks of whole pixels, a cell chosen by velocity or size | `graphics`, `render-api` | `ParticlePainter`, `ParticleEmitter`, `ParticleValues`, `CommandBuffer` | `ParticleFloorExample`
- Keep the emitters of the effects of a scene together: one by particle file, thrown by index, updated, drawn and closed at once | `graphics`, `resources`, `render-api` | `ParticleBank`, `ParticleEmitter` | `ParticleBankExample`
- Share one image between many sprites and users, and draw a modified copy | `graphics` | `Sprite`, `Image`, `ImageCache`, `PixelBuffer` | `SpriteSharingExample`
- Tint, fade, flash or gray a sprite with a color transform | `graphics`, `render-api` | `ColorTransform`, `ColorMatrix`, `ImageCache`, `Sprite` | `ColorTransformExample`
- Draw color variants of one sprite, such as team colors, from the templates of its sheet | `graphics` | `ColorMapping`, `SpriteSheet`, `ColorTransform`, `ImageCache`, `Sprite` | `TeamColorExample`
- Load in the background behind a loading screen | `core`, `graphics` | `AsyncHandle`, `AsyncState`, `LoadGroup`, `AsyncLoading`, `AsyncWork`, `AsyncCompletion`, `AsyncDiscard`, `WorkerPool`, `Inbox`, `ImageCache` | `LoadingScreenExample`
- Define the animations of a sprite in code or in its sheet definition | `graphics` | `Animation`, `AnimationLoop`, `SpriteSheet`, `SheetLoader` | `AnimationDefinitionExample`
- Play an animation from the update step: play, pause, resume, stop | `graphics` | `Animator`, `AnimatorState`, `Animation` | `AnimatorExample`
- Display and animate a sprite in the game loop | `graphics`, `runtime` | `AnimatedSprite`, `Sprite`, `Animation`, `Animator`, `SpriteSheet` | `AnimatedSpriteExample`
- Make the animation of an object follow its state (idle, run, jump, an attack back to idle) | `graphics`, `core` | `AnimationStates`, `AnimationStatesBuilder`, `StateMachine`, `StateTrack`, `Animator`, `AnimatedSprite` | `AnimationStatesExample`
- Draw a figure made of parts that move by their joints (cutout animation): a fighter, a robot, a boss, with animations by keys, blends, gear, aimed bones and limbs that come off | `graphics` (package `graphics.skeleton`), `core` | `Skeleton`, `SkeletonDefinition`, `SkeletonDefinitionBuilder`, `SkeletonBone`, `SkeletonSlot`, `SkeletonPicture`, `SkeletonAnimation`, `SkeletonAnimationBuilder`, `SkeletonTurn`, `SkeletonPlayer`, `SkeletonLoader`, `SheetLoader` | `SkeletonExample`
- Give a sprite a normal map, so that a light lights it by the direction it faces | `graphics`, `render-api` | `Sprite`, `AnimatedSprite`, `Image`, `CommandBuffer` | `LightsExample`
- Describe the colors of each line of the screen for an image of a few colors: read a raster palette, write a line program, resolve it | `graphics` | `RasterPalette`, `RasterPaletteLoader`, `LineProgram`, `LinePalette` | `RasterEffectsExample`
- Draw a sprite with a palette per line of the screen: a gradient, colors that change under a water line, without another image | `graphics`, `render-api` | `ImageCache`, `IndexMap`, `LinePalette`, `Sprite`, `AnimatedSprite` | `RasterEffectsExample`
- Find the members, units and ranges of a sprite sheet or a particle definition file | `graphics`, `core` | `SheetLoader`, `ParticleLoader`, `Schema`, `Parameter`, `Alternatives` | `SheetLoaderExample`, `ParticleLoaderExample`
- Find the members of a sprite sheet or a particle definition file from the format | `graphics`, `core` | `SheetLoader`, `ParticleLoader`, `Schema` | `SheetLoaderExample`, `ParticleLoaderExample`
- Follow a sprite sheet file changed while the game runs (the in-game editor) | `graphics` | `SheetLoader`, `SpriteSheet`, `AnimatedSprite`, `Animator` | `SheetReloadExample`
- Write a color as the definition files do and read it back, in a tool that shows or asks a color | `graphics` | `Argb` | *(no example: for the author of a tool; the editor uses it)*

## Scenery ([`areas/055-scenery.md`](areas/055-scenery.md))

- Draw a background in parallax: sky, mountains, clouds scrolling slower than the world | `scenery`, `graphics`, `render-api` | `ParallaxLayer`, `Image`, `CommandBuffer` | `ParallaxExample`
- Draw a floor or a ceiling in perspective: each row of an image at its own horizontal scale and speed, without seam at any scroll | `scenery`, `graphics`, `render-api` | `PerspectiveLayer`, `Image`, `CommandBuffer` | `PerspectiveFloorExample`
- Build a background of parallax layers and planes in perspective from a definition file, and give it new values while it runs | `scenery`, `graphics`, `core`, `render-api` | `BackgroundLoader`, `BackgroundDefinition`, `Background`, `ParallaxLayer`, `PerspectiveLayer`, `Unit` | `BackgroundExample`
- Draw a water from a definition file: a surface moved by a tide, the rows of the water in a line program, a wave, a tint and a surface line, given new values while it runs | `scenery`, `graphics`, `render-api` | `WaterLoader`, `WaterDefinition`, `Water`, `LineProgram`, `LineScroll`, `CommandBuffer` | `WaterExample`
- Give a level a theme from a definition file (a sky in bands of colors, the colors of the tiles by level line, tints by group, a background and a water), and fade to another theme by time or as the camera moves, in 8 or 4 bits per component | `scenery`, `graphics`, `render-api` | `ThemeLoader`, `ThemeDefinition`, `Theme`, `ThemeFade`, `ThemeView`, `LineProgram`, `LinePalette`, `ColorTransform` | `ThemeFadeExample`, `ThemeChangeExample`
- Let themes follow each other in a loop with the time, such as the hours of a day (dawn, day, dusk, night), and tint the sprites and the background with the hour | `scenery`, `graphics`, `render-api` | `ThemeCycle`, `Theme`, `ThemeView`, `ParallaxLayer`, `PerspectiveLayer`, `Background`, `Sprite` | `ThemeCycleExample`
- Dim or color a whole theme, sky, background and tints, by the weather or for a lightning: one light over a theme, a fade or a cycle | `scenery`, `graphics`, `render-api` | `ThemeView`, `ThemeCycle`, `ThemeFade`, `Theme`, `CommandBuffer` | `ThemeCycleExample`
- Recolor the layers of a background and the props of a stage line by line of the screen, with the hour: a palette per line on a parallax layer, on a layer of a background file and on the sprites of a depth layer | `scenery`, `graphics` | `ParallaxLayer`, `Background`, `DepthLayer`, `ThemeCycle`, `ImageCache`, `IndexMap`, `LinePalette`, `RasterPalette` | `RasterBackgroundExample`
- Fill the offsets and the source rows of a line scroll: a wave, steps travelling from strip to strip, a reflection | `scenery`, `render-api` | `LineScroll`, `CommandBuffer` | `RasterEffectsExample`
- Fill what a camera shows with a rain, a snow or a drifting mist, at the same density wherever it moves and however it zooms, leaning with the wind | `scenery`, `graphics`, `camera` | `Precipitation`, `ParticleEmitter`, `CameraView`, `Projection` | `PrecipitationExample`

## Input ([`areas/060-input.md`](areas/060-input.md))

- Read player input | `input-api` | `Action`, `ActionSet`, `ActionKind`, `Bindings`, `BindingsBuilder`, `BindingsLoader`, `InputState`, `Key`, `PointerButton`, `GamepadButton`, `GamepadAxis`, `InputCodes` | `InputExample`, `StickMenuExample`
- Play with buttons drawn on a touch screen | `input-api` | `TouchAreas`, `InputState`, `Player` | `ScreenPadExample`
- Steer with an on-screen stick, fixed or under the finger | `input-api` | `TouchAreas`, `TouchStick`, `InputState` | `TouchControlsExample`
- Play an action game with the two thumbs, without hiding the picture | `input-api` | `Thumbs`, `TouchSlide`, `SwipeDirection`, `TouchAreas` | `ThumbsExample`
- Move something with a finger that never covers it, or turn by swipes | `input-api` | `TouchDrag`, `TouchSwipes`, `TouchAreas` | `ThumbsExample`
- Read the gestures of one finger or of the mouse: tap, double tap, long press, drag, swipe | `input-api` | `TouchGesture`, `SwipeDirection`, `PointerFilter`, `TouchAreas` | `TouchControlsExample`
- Bind the key a player presses next (key capture for a settings menu), and keep the bindings between runs | `input-api` | `InputState`, `InputCodes`, `InputDevice`, `Bindings`, `BindingsBuilder` | `KeyCaptureExample`
- Play with the keyboard and mouse on desktop | `input-awt` | `AwtInput`, `InputDevice`, `AdapterDevice`, `DeviceEvents`, `PointerConversion` | `InputDesktop`, `TouchTargetsDesktop`
- Play with the keyboard and mouse in the desktop window drawn with OpenGL | `input-glfw`, `platform-lwjgl` (hook) | `GlfwInput`, `LwjglInputListener`, `LwjglPlatform`, `InputDevice` | `InputLwjgl`
- Play by touch, keys and gamepads on Android | `input-android`, `platform-android` (hook), `input-api` | `AndroidInput`, `Gamepads`, `AndroidInputListener`, `AndroidPlatform`, `InputDevice`, `Key` | `TouchTargetsAndroid`, `TouchTargets`
- Play with several local players, plug gamepads in and out, record and replay input | `input-api` | `Player`, `InputState`, `InputDevice`, `DeviceEvents`, `ActionFrame` | `PlayersExample`, `SharedKeyboardExample`
- Play with gamepads on desktop | `input-sdl` | `SdlGamepads`, `Gamepads`, `InputDevice`, `FocusListener` | `GamepadDesktop`, `GamepadLwjgl`
- Rumble a gamepad or vibrate the phone | `input-api`, `input-sdl`, `input-android` | `InputDevice`, `SdlGamepads`, `AndroidInput` | `GamepadDesktop`
- Read the text a player types (a name field, a chat line) | `input-api`, `input-awt`, `input-glfw`, `input-android` | `InputState`, `TypedText`, `DeviceEvents` | `NameEntryExample`
- Find the members of a bindings definition file | `input-api`, `core` | `Bindings`, `Schema` | `InputExample`
- Bind the mouse wheel and the `+` and `-` keys (zoom, weapon change, scroll) | `input-api`, `input-awt`, `input-glfw`, `platform-lwjgl` (hook) | `PointerButton`, `Key`, `DeviceEvents`, `BindingsBuilder`, `InputState`, `LwjglInputListener` | `ZoomedViewExample`
- Read a pinch of two fingers on a touch screen (zoom, rotate, move a map, scale a selection) | `input-api` | `PinchGesture`, `PointerFilter`, `InputState` | `PinchZoomExample`
- Record a run into a file and play it again: a ghost, an attract mode, a match to watch, a bug to reproduce, a test | `input-api`, `core` | `ReplayInfo`, `ReplayRecorder`, `Replay`, `ReplayPlayback`, `StateHash` | `ReplayExample`
- Edit a text with a caret in a field of your own, or write an input adapter that gives it | `input-api` | `TextEdits`, `TextEdit`, `InputState`, `DeviceEvents`, `TextSource` | `TextFieldExample`

## Ecs and traits ([`areas/070-ecs-and-traits.md`](areas/070-ecs-and-traits.md))

- Create objects and attach behaviors | `ecs` / `traits` | `World`, `TraitStorage`, `Transformable`, `Movable`, `Gravity`, `Jumpable`, `Collidable`, `Lifetime` | `PipelineExample`
- Create and remove objects by ID, and check that an ID still names an object | `ecs` | `World`, `WorldConfig` | `ObjectLifecycleExample`
- Define a game trait, and add, replace and remove traits of objects at runtime | `ecs` | `TraitType`, `TraitStorage`, `World`, `WorldConfig` | `TraitExample`, `BombDropSystem`
- Query the objects having given traits, and process them each step | `ecs` | `Query`, `World`, `TraitStorage` | `QueryExample`
- Run systems in order and listen to object and trait changes | `ecs` | `GameSystem`, `SlottedSystem`, `World`, `ObjectListener`, `TraitListener` | `SystemExample`
- Draw reproducible random numbers in the simulation | `ecs` | `World`, `WorldConfig`, `RandomSource` | `RandomSpawnExample`
- Create objects from an object definition file | `ecs` | `ObjectDefinition`, `TraitFactoryRegistry`, `TraitFactory`, `TraitInitializer` | `ObjectDefinitionExample`
- Find the parameters, units, ranges and exclusive members of the standard trait ids | `traits`, `ecs`, `core` | `Transformable`, `Movable`, `Gravity`, `Jumpable`, `Collidable`, `Lifetime`, `Depth`, `Steerer`, `TraitFactoryRegistry`, `Schema`, `Alternatives` | `HeroDefinitionExample`
- Position, size and move objects with the standard traits, and interpolate their drawing | `traits` | `Transformable`, `Movable`, `TransformCaptureSystem`, `MovementSystem` | `MovementExample`
- Make objects fall under gravity and expire after a lifetime with the standard traits | `traits` | `Gravity`, `GravitySystem`, `Lifetime`, `LifetimeSystem` | `FallExample`
- Detect overlapping objects and trigger zones, with layers and masks, with the standard traits | `traits`, `physics` | `Collidable`, `CollisionSystem`, `CollisionListener`, `Box`, `BroadPhase` | `CollisionExample`
- Stand on and bump into solid tiles, and know when an object is grounded, with the standard traits | `traits`, `physics` | `CollisionSystem`, `Jumpable`, `TileShapes`, `ShapeQuery`, `Box` | `LandingExample`
- Find the members of an object definition file and describe them to a tool | `ecs`, `core` | `ObjectDefinition`, `Schema`, `Parameter<T>` | `ObjectDefinitionExample`
- Give a living object the trait of a definition read again, between two steps | `ecs` | `ObjectDefinition` | `ObjectDefinitionExample`
- Give a second world the trait ids of a registry, to create an object apart from the game's world | `ecs` | `TraitFactoryRegistry`, `ObjectDefinition`, `World` | `ObjectDefinitionExample`
- Get the storage a trait factory registry fills for a trait type, for example in the world of a copy | `ecs` | `TraitFactoryRegistry`, `TraitStorage`, `TraitType` | `ObjectPreviewExample`
- Read an object definition file with the values of a placed object over its own, each wrong value reported at its place in its own document | `ecs`, `core` | `ObjectDefinition`, `JsonObject` | `ObjectDefinitionExample`

## Pathfinding ([`areas/080-pathfinding.md`](areas/080-pathfinding.md))

- Find the distance of every cell of a grid to a target, to chase or flee along the shortest way | `pathfinding` | `PathGrid`, `GridDistances` | `PathExample`
- Find the cheapest path between two cells of a grid with costs per cell, with four or eight moves | `pathfinding` | `CostGrid`, `GridMoves`, `GridPathFinder`, `GridPath` | `GridPathExample`
- Send a unit beside a building, a tree or any area of a grid, to the closest reachable cell when the area is walled in, a search spread over several steps by a budget of cells a call | `pathfinding` | `GoalArea`, `GoalReach`, `GridPathFinder`, `SearchResult`, `GridPath` | `GoalAreaExample`
- Send every unit home to the nearest of several places (town halls, depots) from wherever it is, in one computation | `pathfinding` | `CostField`, `GoalArea`, `CostGrid` | `GoHomeExample`
- Give each unit of a group its own destination around a target | `pathfinding` | `CostField`, `GoalArea` | `GroupMoveExample`

## Inventory ([`areas/090-inventory.md`](areas/090-inventory.md))

- Hold items in a grid inventory: items of several cells, stacks, automatic add | `inventory` | `Inventory`, `Item`, `ItemDefinition`, `ItemDefinitionBuilder`, `ItemFilter` | `InventoryExample`
- Sort an inventory and follow its changes | `inventory` | `Inventory`, `InventoryListener` | `InventorySortExample`
- Keep items in a pocket and equip items in named slots | `inventory` | `Item`, `Equipment`, `EquipmentListener` | `PocketExample`
- Save an inventory and an equipment in the save of a game, and read them back | `inventory`, `core` | `InventoryWriter`, `InventoryReader`, `Inventory`, `Equipment`, `ItemCatalog`, `JsonWriter` | `InventorySaveExample`
- Read item definitions from a data file and describe an item in colored lines | `inventory` | `ItemCatalog`, `ItemCatalogLoader`, `ItemQuality`, `ItemAttribute`, `ItemDescriber`, `ItemTexts`, `DescriptionLine` | `ItemCatalogExample`
- Find the members of an item catalog definition file | `inventory`, `core` | `ItemCatalog`, `Schema` | `ItemCatalogExample`

## Inventory ui ([`areas/100-inventory-ui.md`](areas/100-inventory-ui.md))

- Draw an inventory panel: background, cells, item icons, stack counts and equipped items | `inventory-ui` | `PanelLayout`, `PanelLayoutLoader`, `GridArea`, `PanelArea`, `InventoryStyle`, `UiTheme`, `InventoryPanel` | `InventoryPanelExample`
- Pick and place items in inventory panels with the pointer: pick, split, place, pour, exchange, equip, throw away, buttons | `inventory-ui` | `InventoryUi`, `InventoryUiListener`, `UiInput`, `UiActions` | `InventoryUiExample`
- Show the description of the item under the pointer in colored lines, or of the item pressed on a touch screen | `inventory-ui` | `InventoryUi` | `InventoryDesktop` (scene `InventoryScene`)
- Find the members of a panel layout definition file | `inventory-ui`, `core` | `PanelLayout`, `Schema` | `InventoryPanelExample`

## Ui ([`areas/110-ui.md`](areas/110-ui.md))

- Play menus with the keys, a gamepad, the mouse or a finger: pages of labels and buttons, focus navigation with wrap, links and the repeat of a held direction, a page stack with back, a theme | `ui` | `UiScreen`, `Page`, `Widget`, `Label`, `Button`, `UiInput`, `UiActions`, `UiListener`, `UiTheme`, `Direction`, `WidgetState` | `MenuExample`
- Change settings in a menu: on/off settings, choices that wrap, sliders with a step, a volume applied as it changes | `ui` | `Toggle`, `Choice`, `ChoiceValues`, `Slider`, `UiListener`, `UiTheme` | `ValueWidgetsExample`
- Pick an entry of a scrolling list in a menu: save slots, resolutions, levels, played with the keys, a gamepad, the mouse or a finger | `ui` | `ListBox`, `ListRows`, `UiListener`, `UiTheme` | `ListExample`
- Frame the widgets of a menu with images that stretch to any size: a frame per state, sharp at every scale | `ui` | `NineSlice`, `UiTheme`, `UiScreen`, `WidgetState` | `MenuDesktop` (scene `MenuDemoScene`)
- Play framed menus in a desktop window: a title menu, an options page with every kind of widget, a list of save slots, a pause dialog over the game, with the keys, a gamepad and the mouse | `ui`, `examples` | `MenuDesktop`, `MenuDemoScene`, `UiScreen`, `UiInput`, `UiActions` | `MenuDesktop`
- Show a command panel of a strategy game: buttons with an icon and their key, a tooltip on any entry after a hover or a long press, entries played by the game's own keys | `ui` | `ImageButton`, `ButtonAction`, `Icon`, `Widget`, `UiInput`, `UiScreen`, `UiTheme` | `CommandPanelExample`
- Place the commands of a panel in a grid played in two directions, and show gauges of health or progress | `ui` | `Page`, `Gauge`, `UiTheme` | `CommandPanelExample`
- Change a number that has no two bounds, by touch or keys: a count, a speed, a value of an inspector | `ui` | `Stepper`, `UiListener`, `UiTheme` | `StepperExample`
- Add a widget of the game to a menu: a row of color swatches, a stat bar with its icon, a key-binding row | `ui` | `CustomWidget`, `WidgetCanvas`, `WidgetState`, `Page`, `UiListener` | `CustomWidgetExample`
- Draw a dialog over a page of the same menu | `ui` | `Page`, `UiScreen`, `UiTheme` | `ConfirmDialogExample`, `PauseDialog`
- Give a button what it does, without a choice by the id of the widget in the listener | `ui` | `Button`, `ImageButton`, `ButtonAction`, `UiListener` | `PauseDialog`, `CommandPanelExample`
- Draw a tooltip of the game in the look of its menus: colored lines over the color or the image of the theme | `ui` | `TooltipBox`, `TooltipLines`, `UiTheme`, `Shapes` | `TooltipBoxExample`
- Draw the buttons and the sticks of a touch screen | `ui` | `TouchControls`, `UiTheme` | `TouchControlsExample`
- Draw the controls of the thumbs without a theme | `ui` | `TouchZoneView`, `TouchAreas` | `ThumbsExample`
- Let the player type and edit a text: a name, an address, a chat line, with a caret, a selection and the clipboard | `ui`, `platform-api` (capabilities), `input-api` | `TextField`, `TextFilter`, `UiScreen`, `UiInput`, `UiActions`, `TextEntry`, `Clipboard` | `TextFieldExample`, `TextFieldDesktop`
- Write the pages of a menu in a file, laid out in the desktop editor | `ui` (package `ui.file`) | `PagesLoader`, `PagesDefinition`, `PagesContent`, `Pages` | `PagesExample`
- Turn a menu the other way round for a language read from right to left, Arabic or Hebrew: places, alignment, pointer and left and right keys | `ui`, `inventory-ui` | `UiScreen`, `WidgetCanvas`, `TooltipBox`, `InventoryUi` | `MirroredMenuExample`

## Standard traits ([`areas/120-standard-traits.md`](areas/120-standard-traits.md))

- Jump with the standard traits: coyote time, jump buffer and variable height | `traits` | `JumpSystem`, `Jumpable` | `JumpExample`
- Run the standard traits together in their order, with game systems between them, from the game loop | `traits`, `ecs`, `runtime` | `TransformCaptureSystem`, `JumpSystem`, `GravitySystem`, `MovementSystem`, `CollisionSystem`, `LifetimeSystem`, `CollisionListener`, `World`, `GameLoop` | `PipelineExample`
- Create a platformer hero, an enemy or a spark from an object definition file with the standard traits | `traits`, `ecs` | `Transformable`, `Movable`, `Gravity`, `Jumpable`, `Collidable`, `Lifetime`, `StandardTraits`, `TraitFactoryRegistry`, `ObjectDefinition` | `HeroDefinitionExample`
- Steer an object toward a point, away from one, onto a moving target, at random or along a path found by A* | `traits`, `ecs` | `Steerer`, `Steering`, `Movable`, `Transformable`, `MovementSystem`, `GameSystem`, `RandomSource` | `SteeringExample`
- Steer a flock: keep apart, align, stay together, and turn away from the walls and the objects ahead | `traits`, `ecs`, `physics` | `Steering`, `NeighbourGrid`, `TraitReader`, `Query`, `RayCaster`, `ShapeQuery`, `CollisionSystem`, `Collidable` | `FlockExample`
- Read the neighbours of a flock from a grid, built once per step | `traits`, `ecs` | `NeighbourGrid`, `Steering`, `TraitReader`, `Transformable`, `Movable` | `FlockExample`
- Run an object through a loop, along walls and ceilings, or on any curve of lines and arcs, falling off when too slow | `physics`, `traits`, `ecs` | `Track`, `TrackRider`, `TrackSystem`, `Transformable`, `Movable`, `Collidable`, `World` | `LoopExample`
- Write a game-defined trait and system on the model of the standard traits | `ecs`, `traits` | `TraitType`, `TraitStorage`, `TraitReader`, `SlottedSystem`, `Query`, `World` | `PatrolExample`
- Read the ground under the two feet of a character: the floor found under each foot, its height, its kind and its marks, an edge or a marked floor | `traits` | `GroundProbe`, `GroundContact`, `GroundKind`, `CollisionSystem` | `TileSidesExample`
- Hang from a rope or a climbing edge marked on the cells: catch it while falling, move along it, climb up, let go or jump; climb down from it to hang | `traits`, `physics`, `tilemap` | `Hanger`, `HangKind`, `HangSystem`, `HangListener`, `HangEvent`, `HangState`, `MarkQuery`, `TileMarks` | `RopeExample`
- Fire a shot straight or aimed at a point, falling under gravity or not, living a while, ending on the first object of its mask, on a wall or at its life, with the id of its effect | `traits`, `ecs`, `physics` | `Projectile`, `ProjectileSystem`, `ProjectileListener`, `ProjectileEnd`, `CollisionSystem`, `Lifetime`, `Gravity` | `ProjectileExample`
- Query shapes and sort object identifiers in a system of the game without allocating at each step | `physics`, `core` | `BoxBuffer`, `ShapeQuery`, `Box`, `Sorts` | `LineOfSightExample` (the buffer of boxes), `SortsExample` (the sort)

## Tilemap ([`areas/130-tilemap.md`](areas/130-tilemap.md))

- Load a tile map | `tilemap`, `resources` | `TiledMapLoader`, `TileMap` | `TileMapLoadExample`
- Create and edit a tile map manually | `tilemap` | `TileMap`, `Tileset` | `TileMapExample`
- Render the visible part of a tile map | `tilemap`, `render-api` | `TileMap`, `CommandBuffer` | `TileMapRenderExample`
- Render a tile map with cached chunks: one command per chunk instead of one per tile | `tilemap`, `render-api` | `TileMapChunks`, `TileMap`, `TextureStore`, `CommandBuffer` | `TileMapChunksExample`
- Destroy a tile of a tile map | `tilemap` | `TileMap`, `AutoTileRules`, `AutoTileRulesLoader`, `TileChangedListener`, `Tileset` | `TileMapDestroyExample`
- Auto-tile an area or a whole tile map, place a tile with its neighbours | `tilemap` | `TileMap`, `AutoTileRules` | `AutoTileAreaExample`
- Shape the borders between terrains of a filled layer (grass, mud, water) | `tilemap` | `AutoTileRules`, `AutoTileRulesLoader`, `TileMap` | `TerrainTransitionsExample`
- Shape the borders of a Tiled tileset with its wang set (the terrain tool of Tiled), with no rules file | `tilemap` | `TiledMapLoader`, `AutoTileRules`, `TileMap` | `TiledWangSetExample`
- Show a tile map and its layers as an overview, one pixel per cell (a minimap) | `tilemap`, `render-api` | `TileMapOverview`, `TileMap`, `TextureStore`, `CommandBuffer` | `MapOverviewExample`
- Make tiles solid and query them | `tilemap` | `TileMap`, `Tileset`, `TileCollision`, `TiledMapLoader` | `TileCollisionExample`
- Load a level drawn in Tiled with its objects: spawns, start, goal, triggers | `tilemap` | `TiledMapLoader`, `TiledLayers`, `MapLayers`, `TiledObject` | `TiledObjectsExample`
- Load a map drawn in Tiled with several tile layers: a ground, the things on it, the tops drawn over the characters | `tilemap` | `TiledMapLoader`, `TiledLayers`, `MapLayers` | `TiledLayersExample`
- Make one-way platforms: jump through from below, land on top | `tilemap`, `traits` | `TileCollision`, `TileMap`, `CollisionSystem` | `OneWayPlatformExample`
- Give a tile map a normal map, drawn by the tiles and by the cached chunks | `tilemap`, `graphics`, `render-api` | `TileMap`, `TileMapChunks`, `Image` | `TileMapChunksExample`
- Draw a tile map with a palette per line of the screen: a sky gradient by bands, the colors of the water under a line that moves | `tilemap`, `graphics`, `render-api` | `TileMap`, `TileMapChunks`, `IndexMap`, `LinePalette` | `RasterEffectsExample`
- Flip and rotate tiles: one drawing placed in eight orientations | `tilemap`, `render-api` | `TileOrientation`, `TileMap`, `TileMapChunks` | `TileOrientationExample`
- Animate tiles: water, lava, torches drawn by the frames of one tile | `tilemap`, `graphics` | `Tileset`, `TileMap`, `MapLayers`, `TileMapChunks`, `Animation` | `AnimatedTilesExample`
- Make slope tiles: hills and ramps whose floor height is read at any x, walked up and down | `tilemap`, `physics`, `traits` | `Tileset`, `TileCollision`, `TileMap`, `Slope`, `SlopeQuery`, `TiledMapLoader`, `CollisionSystem` | `SlopeTilesExample`, `SlopeExample`, `TileSidesExample`
- Make tiles solid on some sides only: a wall that stops from one side, a ceiling that stops a jump from below, a floor landed on from above | `tilemap`, `physics`, `traits` | `Tileset`, `TileMap`, `TileSides`, `SidedBox`, `SideQuery`, `CollisionSystem` | `TileSidesExample`
- Mark cells: hurting, killing or breaking cells painted over their tiles, and marks per tile, read under the feet | `tilemap`, `physics`, `level`, `traits` | `TileMarks`, `Tileset`, `MarkQuery`, `TileLayer`, `LevelMaps`, `CollisionSystem` | `TileSidesExample`
- Load a level drawn in LDtk: its tile layers, flipped and stacked tiles, the collision and slopes of its tileset tags, its entities and their fields | `tilemap` | `LdtkMapLoader`, `LdtkLevel`, `MapLayers`, `LdtkEntity` | `LdtkLevelExample`
- Find the members of an auto-tiling rules file | `tilemap`, `core` | `AutoTileRulesLoader`, `Schema` | `TerrainTransitionsExample`
- Load a tileset file of the engine and share it between maps; write the tileset of a map as a file | `tilemap` | `TilesetLoader`, `TilesetDefinition`, `TilesetWriter`, `Tileset` | `TilesetFileExample`
- Fill a drawn shape with tiles learnt from maps: every pair of neighbours seen, the same tiles for the same seed, the cells where nothing fits reported; keep blocks of tiles with named sides in a blocks file | `tilemap`, `level` (the blocks file) | `TileClasses`, `TileAdjacency`, `TileFill`, `TileFillResult`, `TileBlock`, `TileBlocks`, `TileBlocksLoader`, `TileBlocksWriter` | `LearntTilingExample`
- Draw an isometric map: buildings that hide what is behind, a walker between them, roads that join, hills, the cell under the pointer | `tilemap`, `render-api` | `IsometricLayout`, `TileLayout`, `TileLayoutView`, `TileHeights`, `TileMap`, `Tileset`, `AutoTileRules` | `IsometricMapExample`
- Draw a map of hexagons or of staggered diamonds, find a path on it, and join its tiles | `tilemap`, `pathfinding`, `render-api` | `HexagonalLayout`, `TileStagger`, `TileLayoutView`, `GridMoves`, `GridPathFinder`, `CostField`, `Tileset`, `AutoTileRules` | `HexagonalMapExample`
- Load an isometric, staggered or hexagonal map drawn in Tiled | `tilemap` | `TiledMapLoader`, `TiledLayers`, `TileLayoutView`, `TileHeights` | `TiledLayersExample`

## Tile and object contacts ([`areas/140-tile-and-object-contacts.md`](areas/140-tile-and-object-contacts.md))

- Know which tile stopped an object and on which side: a block hit from below, a wall, a floor | `traits`, `physics` | `CollisionSystem`, `TileContactListener`, `MoverSide`, `Box` | `BlockHitExample`
- Test circles, cast a ray or sweep a box or a circle against boxes and circles, and find the first tile or shape a ray meets (line of sight, aim, thrown ball) | `physics` | `Circle`, `Ray`, `RayHit`, `RayCaster`, `ConvexShape`, `ShapeQuery`, `Box`, `BoxBuffer` | `LineOfSightExample`
- Describe turned boxes and convex polygons, compute their mass and moment of inertia, and find the contact points of any two circles, boxes or polygons (the narrow phase of rigid bodies) | `physics` | `OrientedBox`, `ConvexPolygon`, `ConvexShape`, `MassData`, `ContactManifold`, `Circle` | `BoxStackExample`
- Give objects a mass, a rotation, friction and bounce: stacks that rest, balls that bounce, crates that slide down a ramp, on solid tiles (rigid bodies) | `dynamics`, `physics`, `traits` | `RigidBody`, `BodyType`, `DynamicsSystem`, `DynamicsSettings`, `OrientedBox`, `ConvexPolygon`, `Circle`, `ShapeQuery`, `TraitFactoryRegistry` | `BoxStackExample`
- Give one rigid body several shapes or a concave outline (a hammer, a cup, a cart, a table), and let bodies slide down the slopes and land on the one-way tiles of a map (rigid bodies) | `physics`, `dynamics`, `tilemap` | `CompoundShape`, `RigidBody`, `MassData`, `DynamicsSystem`, `TileShapes` | `SledgeHillExample`
- Hear when rigid bodies start and stop touching, make zones that only report what enters them, keep fast bodies from crossing thin walls, and let bodies at rest sleep (rigid bodies) | `dynamics` | `RigidContactListener`, `RigidContact`, `RigidBody`, `DynamicsSystem`, `DynamicsSettings` | `RopeBridgeExample` (a trigger and a contact listener), `PlankCoverExample` (a swept shot)
- Find the nearest rigid body a ray meets (a line of sight behind crates, a laser stopped by a plank), beside the objects of the collision | `dynamics`, `traits`, `physics` | `DynamicsSystem`, `CollisionSystem`, `RayHit`, `RigidBody` | `PlankCoverExample`
- Join rigid bodies: ropes and springs, hinges that turn with limits and a motor (a swinging lamp, a wheel, a rope bridge), welded bodies (rigid bodies) | `dynamics` | `DynamicsSystem`, `Joint`, `DistanceJoint`, `RevoluteJoint`, `WeldJoint`, `JointListener`, `RigidBody` | `RopeBridgeExample`
- Let characters of the kinematic collision stand on, ride and push rigid bodies, and let bodies land on and ride solid and platform objects: crates a hero pushes, a pillar that topples under it, a moving platform carrying both (rigid bodies) | `dynamics`, `traits` | `DynamicsSystem`, `CollisionSystem`, `SolidBodies`, `DynamicsSettings`, `RigidBody`, `Collidable`, `CollisionRole` | `PushCratesExample`
- Give an object a round collision shape and find the nearest object a ray meets (a line of sight, a laser, an aim) with the standard traits | `traits`, `physics` | `Collidable`, `CollisionSystem`, `RayHit`, `BroadPhase` | `RayCastExample`
- Make a fast object, such as a shot, stop at a thin wall and hit what it crosses between two steps with the standard traits | `traits`, `physics` | `Collidable`, `CollisionSystem` | `BulletExample`
- Make lifts, moving planks and doors that block, carry and push the characters with the standard traits | `traits`, `physics` | `Collidable`, `CollisionRole`, `CollisionSystem`, `SolidContactListener`, `MoverSide` | `MovingPlatformExample`
- Make crates the characters push and stand on with the standard traits | `traits`, `physics` | `Collidable`, `CollisionRole`, `CollisionSystem`, `SolidContactListener`, `MoverSide` | `CrateExample`
- Tell a stomp from a hit: the side from which an object met another one | `traits` | `ContactSide`, `CollisionListener` | `StompExample`

## Camera and composition ([`areas/150-camera-and-composition.md`](areas/150-camera-and-composition.md))

- Translate and zoom a camera, and convert between world and screen positions | `camera` | `Camera`, `CameraView`, `CameraZoom` | `CameraExample`
- Show several views of the world, each with its own camera: split screen (two side by side, two stacked, four quarters) or a picture in picture | `composition`, `camera`, `render-api` | `View`, `Views`, `SplitLayout`, `ViewRenderer`, `ViewFrame` | `SplitScreenExample`
- Follow an object with a camera, smoothly or rigidly, and snap on a teleport | `camera`, `composition` | `Camera`, `CameraFollow`, `FollowLookup`, `WorldFollowLookup` | `CameraFollowExample`
- Build a level scene (a world, its views, a tile map with its collision, a scrolling background, music) and wire the game loop for it | `composition`, `runtime`, `ecs`, `traits`, `tilemap`, `graphics`, `audio-api` | `GameWiring`, `LoopHook`, `WorldScene`, `WorldSceneBuilder` | `PlatformGameExample`, `LevelSceneExample` (a level of the engine format)
- Animate the zoom of a camera, on its center or towards a point | `camera` | `Camera`, `CameraZoom`, `Easing` | `CameraZoomExample`
- Turn the view of a camera: a car seen from above that always points up, a tilt, a spin | `camera`, `composition`, `render-api` | `Camera`, `CameraRotation`, `CameraView`, `Views`, `CommandBuffer`, `TileMap`, `ParallaxLayer` | `TurnedViewExample`
- Keep several points in view with a camera, zooming out when they go apart and back in when they come close (two fighters, several players on one screen, a boss) | `camera` | `Camera`, `CameraFraming` | `CameraFramingExample`
- Shake a camera, and pick without the shake | `camera` | `Camera`, `CameraShake`, `CameraView` | `CameraShakeExample`
- Keep a camera in bounds, with a dead zone and a follow offset | `camera` | `Camera`, `CameraBounds`, `CameraFollow` | `CameraBoundsExample`
- Build the objects of a level in a world, as the game builds them: the object files it names with the values of each object over its file, the object kinds of the game by registry id, each placed at its position; and check their values when the level is read, a wrong value refused where the level file writes it | `composition`, `level`, `ecs`, `traits` | `LevelObjects`, `LevelObjectKind`, `Registry`, `ValuesCheck` | `LevelSceneExample`
- Track the progress of a character through the checkpoints and the exits of a level: the farthest checkpoint kept, the restart point, the exit entered | `composition`, `level`, `physics` | `LevelProgress`, `LevelOffset`, `LevelCheckpoint`, `LevelExit`, `LevelEntry`, `Box` | `CheckpointExample`
- Change to the level preloaded in one step, at an offset (seamless where the exit and the entry meet), the old level's objects removed and its maps closed one per step | `composition`, `level` | `LevelChange`, `LevelOffset`, `LevelObjects`, `LevelPreload`, `LevelExit`, `LevelMaps` | `LevelStreamingExample`
- Give the window of a game its own icon, from a PNG image packaged with it | `composition`, `platform-api`, `resources` | `WindowIcons`, `WindowIcon`, `LaunchOptions` | `WindowIconExample`
- Draw over every scene of a game from one place: a debug view, a fade, a frame shown in place of the scenes | `composition`, `render-api` | `LoopHook`, `GameWiring`, `GameContext`, `CommandBuffer` | `FrameBarExample`

## Depth ([`areas/155-depth.md`](areas/155-depth.md))

- Give a world point with a depth its place and its scale on screen (2.5D): a perspective projection for 2D sprites | `camera` | `Projection` | `ProjectionExample`, `DepthCameraExample` (the camera taken from the 2D one), `DepthDollyExample` (its zoom as a distance)
- Draw 2D sprites placed in a world with depth: scaled by their distance, the far ones first, those out of sight left out (2.5D, sprite scaling) | `scenery`, `graphics`, `camera` | `DepthLayer`, `Projection` | `DepthSceneExample`, `DepthSceneWalk`, `DepthSceneDesktop`, `DepthSceneLwjgl`
- Give a background layer a distance, so that its parallax comes from it and agrees with the sprites in depth (2.5D) | `scenery`, `camera` | `ParallaxLayer`, `Projection` | `DepthSceneExample`
- Draw the ground under the sprites of a scene in depth, from an image seen from above, for a camera that moves sideways, up and forward or backward (2.5D) | `scenery`, `camera`, `graphics` | `DepthFloor`, `Projection`, `WrapMode` | `DepthFloorExample`
- Draw the objects of a world in depth: each one placed, scaled and ordered by its distance, from its position and its depth trait (2.5D) | `traits`, `composition` (`scenery`, `graphics`, `camera`, `ecs`) | `Depth`, `DepthCaptureSystem`, `DepthObjects`, `DepthLayer`, `Projection` | `DepthCorridorExample`, `DepthFlightExample`, `DepthCorridorDesktop`, `DepthCorridorLwjgl`, `DepthFlightDesktop`, `DepthFlightLwjgl`

## Display and output filters ([`areas/160-display-and-output-filters.md`](areas/160-display-and-output-filters.md))

- Offer screen modes and learn what the platform applied | `platform-api` (desktop: `platform-awt`, `platform-lwjgl`; Android: `platform-android`; tests: `test-support`) | `Platform`, `ScreenMode`, `DisplayRequest`, `EffectiveResult`, `DisplayListener` | `ScreenModeExample`
- List display modes and request one | `platform-api` (desktop: `platform-awt`, `platform-lwjgl`; Android: `platform-android`; tests: `test-support`) | `Platform`, `DisplayMode`, `DisplayRequest`, `EffectiveResult`, `DisplayListener` | `DisplayModeExample`
- Turn the vertical synchronization on or off from a settings menu | `platform-api` (desktop: `platform-lwjgl`; tests: `test-support`) | `Platform`, `VerticalSync`, `DisplayRequest`, `EffectiveResult` | `VerticalSyncExample`
- Open the window at a chosen size and resize it | `platform-api` (desktop: `platform-awt`, `platform-lwjgl`; tests: `test-support`) | `DisplayRequest`, `WindowSize`, `EffectiveResult`, `DisplayListener`, `DisplayState` | `WindowSizeExample`
- Switch the logical frame size between two scenes (a high resolution menu, a low resolution play) | `platform-api` (desktop: `platform-awt`, `platform-lwjgl`; `platform-android`; tests: `test-support`), `render-api` | `LogicalSize`, `Platform`, `CommandBuffer`, `DisplayState` | `LogicalSizeExample`
- Request output filters and learn which ones were applied | `platform-api`, `render-api`, `render-hqx` (optional, `HQ2X` and `HQ3X`) (desktop: `platform-awt`; tests: `test-support`) | `DisplayRequest`, `OutputFilter`, `FilterKind`, `RenderBackend`, `EffectiveResult`, `DisplayListener`, `Hqx`, `HqxRules`, `HqxTable` | `OutputFilterExample`
- Add a custom output filter | `render-api` (desktop: `render-awt`; tests: `test-support`) | `CustomFilter`, `CpuFilter`, `OutputFilter`, `FilterKind`, `RenderBackend` | `ScanlinesExample`
- Light a scene with an ambient color and point lights after a layer | `render-api` (desktop: `render-awt`, `render-opengl`; Android: `render-opengl`; tests: `test-support`) | `CommandBuffer`, `RenderBackend` | `LightsExample`
- Cast shadows: stop the lights at a wall, a crate, a character, a door, or at the solid tiles of a map | `render-api`, `tilemap` (desktop: `render-awt`, `render-opengl`; phones and web: `render-opengl`; tests: `test-support`) | `Occluder`, `CommandBuffer`, `TileShadows` | `CaveExample`
- Give a drawn entry relief under the lights with a normal map, and a light its height | `render-api` (desktop: `render-awt`, `render-opengl`; Android: `render-opengl`; tests: `test-support`) | `CommandBuffer`, `TextureStore` | `LightsExample`
- Give a shader filter a vertex stage, the frame count and parameters the game tunes, and tune the CRT | `render-api` (desktop: `render-awt`, `render-opengl`; tests: `test-support`) | `FilterParameter`, `CustomFilter`, `CpuFilter`, `RenderBackend`, `OutputFilter` | `CrtExample`
- Show the game through tuned shader filters in a desktop window drawn with OpenGL | `launcher-lwjgl`, `composition`, `render-api` | `LwjglLauncher`, `LaunchOptions`, `GameContext`, `FilterParameter`, `CustomFilter` | `CrtLwjgl`
- Run a custom filter of several passes | `render-api` (GPU: `render-opengl`; tests: `test-support`) | `FilterPass`, `PassScale`, `CustomFilter`, `RenderBackend`, `OutputFilter` | `LibretroExample`
- Load a libretro GLSL shader or `.glslp` preset as an output filter | `render-libretro`, `render-api` (GPU: `render-opengl`) | `LibretroShaders`, `LibretroException`, `CustomFilter`, `RenderBackend`, `FilterParameter` | `LibretroExample`
- Offer an imported shader preset in a settings menu, and know first whether the graphics driver of the player accepts it | `render-api` (GPU: `render-opengl`; tests: `test-support`) | `RenderBackend`, `OutputFilter`, `Platform`, `RecordingBackend` | `LibretroExample`
- Show the game through a libretro preset in a desktop window drawn with OpenGL | `launcher-lwjgl`, `composition`, `render-libretro` | `LwjglLauncher`, `LaunchOptions`, `GameContext`, `LibretroShaders` | `LibretroLwjgl`
- Draw an entry with a palette per line: its few colors replaced, line by line of the screen, by those of a table | `render-api` (desktop: `render-awt`; `render-opengl`; tests: `test-support`) | `CommandBuffer`, `TextureStore` | *(the example of the raster effects)*

## Audio ([`areas/170-audio.md`](areas/170-audio.md))

- Build a PCM sound and play it on an audio backend | `audio-api` (tests: its test JAR) | `PcmFormat`, `PcmBuffer`, `AudioBackend`, `VoiceListener`, `AudioDecoder`, `AudioDecodingException` | `BeepExample`
- Load short sounds and play them on voices with priorities | `audio-api` (tests: its test JAR) | `ShortSoundCache`, `ShortSound`, `AudioDecoders`, `Audio`, `VoicePolicy`, `WavDecoder`, `AudioDecodingException` | `ShortSoundExample`
- Play an effect chosen at random among variants, or several layers at once | `audio-api` | `VariantSet`, `Audio`, `ShortSound`, `ShortSoundCache` | `VariantSetExample`
- Play a long sound or a playlist | `audio-api` (tests: its test JAR) | `LongSoundLoader`, `LongSound`, `LongSoundListener`, `Audio`, `Playlist`, `PlaylistListener`, `AudioDecoders`, `AudioStreamDecoder` | `LongSoundExample`
- Set the volume, loop a sound, pause and resume sounds | `audio-api` (tests: its test JAR) | `Audio`, `ShortSound`, `LongSound`, `Playlist` | `AudioControlsExample`
- Group sounds (music, effects, interface), set a group volume, fade a sound or a group | `audio-api` (tests: its test JAR) | `MixerGroup`, `FadeListener`, `Audio`, `ShortSound`, `LongSound` | `MixerGroupExample`
- Place sounds in the world, pan them, bend their pitch, muffle a group (a pause menu) | `audio-api` (tests: its test JAR) | `SoundEmitter`, `Audio`, `MixerGroup`, `AudioBackend` | `SpatialSoundExample`
- Make sounds echo: a room, a hall, a cave | `audio-api` (tests: its test JAR) | `Reverb`, `Audio`, `MixerGroup` | `ReverbExample`
- Play sounds on the desktop speakers | `audio-javasound` (desktop only) | `JavaSoundBackend`, `SilentAudioBackend`, `AudioBackend`, `Audio` | `JavaSoundExample`, `SoundCheckDesktop`
- Play OGG Vorbis music and effects on desktop and Android | `audio-codec-ogg` (shared; tests: the `audio-api` test JAR) | `OggVorbisDecoder`, `AudioDecoders`, `AudioStreamDecoder`, `ShortSoundCache`, `LongSoundLoader`, `AudioDecodingException` | `OggVorbisExample`, `SoundCheck`
- Play MP3 music and effects on every platform | `audio-codec-mp3` (shared; tests: the `audio-api` test JAR) | `Mp3Decoder`, `AudioDecoders`, `AudioStreamDecoder`, `AudioDecodingException` | `Mp3Example`
- Play Atari ST and Amiga music: SC68, SNDH and Sonic Arranger modules | `audio-codec-sc68` (shared; tests: its test JAR, `Sc68TestMusic`) | `Sc68Decoder`, `SonicArrangerDecoder`, `DecoderSettings`, `AudioStreamDecoder`, `LongSoundLoader`, `AudioDecodingException` | `Sc68Example`
- Play AdLib music: the OPL2 and OPL3 formats of AdPlug (LDS, D00, RAD, HSC, IMF, DRO, KSM, ROL, CMF, ...) | `audio-codec-adplug` (shared; tests: its test JAR, `AdPlugTestMusic`) | `AdPlugDecoder`, `AdPlugEmulator`, `DecoderSettings`, `AudioStreamDecoder`, `LongSoundLoader`, `AudioDecodingException` | `AdPlugExample`
- Play MIDI music on an emulated OPL3 chip: MIDI, RMI, XMI, MUS, HMI, HMP, GMF, CMF, IMF, KLM | `audio-codec-adlmidi` (shared; tests: its test JAR, `AdlMidiTestMusic`) | `AdlMidiDecoder`, `AdlMidiEmulator`, `DecoderSettings`, `AudioStreamDecoder`, `LongSoundLoader`, `AudioDecodingException` | `AdlMidiExample`
- Play sounds and music on Android | `audio-android`, `audio-api`, `composition` | `AndroidAudioBackend`, `AudioBackend`, `Audio`, `BackgroundAudioPause` | `SoundCheckAndroid`, `SoundCheck`
- Mix voices in software for a new audio backend or an offline mixdown | `audio-mixer` (shared; tests: its test JAR) | `SoftwareMixer`, `MixedBackend`, `MixOutput`, `MixLoop`, `AudioBackend` | `MixdownExample`

## Network ([`areas/180-network.md`](areas/180-network.md))

- Write and read the values of a game message on the wire | `network` | `NetWriter`, `NetReader` | `MoveOrderExample`
- Send and receive datagrams over UDP, in process or with simulated lag and loss | `network`, `core` (tests: the test JAR of `network`) | `Transport`, `UdpTransport`, `LoopbackNetwork`, `ConditionedTransport`, `NetworkConditions`, `NetAddress`, `Clock` | `PingExample`
- Carry the datagrams of a session over TCP, for a device reached through `adb forward` | `network` | `StreamTransport`, `NetworkServer`, `NetworkClient` | `StreamTransportExample`
- Host a network session and join it by address and name; refusals, leaving and connection statistics | `network` | `NetworkServer`, `NetworkClient`, `ServerConfig`, `ClientConfig`, `ConnectionListener`, `ConnectionState`, `RejectReason`, `DisconnectReason`, `Authenticator`, `ConnectionStats`, `ContentHash`, `DropCause` | `JoinExample`
- List the players of a session, give them properties (team, ready), rename, kick | `network` | `PlayerList`, `PlayerInfo`, `PlayerListener`, `PropertyValidator`, `NetworkServer`, `NetworkClient` | `LobbyExample`
- Chat, send game messages | `network` | `MessageType`, `MessageCodec`, `MessageListener`, `Delivery`, `ChatMessage`, `ChatListener`, `ChatFilter`, `ServerConfig`, `ClientConfig`, `NetworkServer`, `NetworkClient` | `ChatExample`
- Find servers on the local network, read the information of a known server before joining | `network`, `platform-api` (capability) | `Discovery`, `ServerInfo`, `UdpTransport`, `NetworkServer`, `MulticastLock` | `DiscoveryExample`
- Ask a web server over HTTP: a table of scores, a message of the day, a level | `network` | `HttpClient`, `HttpRequest`, `HttpResponse`, `HttpMethod` | `LeaderboardExample`
- Keep a WebSocket connection with a server: a chat, a lobby, live scores | `network`, `network-web` (in a page) | `WebSockets`, `WebSocket`, `WebSocketConfig`, `WebSocketListener`, `WebSocketState`, `SocketWebSockets`, `BrowserWebSockets` | `WebSocketChatExample`
- Run a session over WebSocket: a player in a web page, or an encrypted link | `network`, `network-web` (in a page) | `WebSocketServerTransport`, `WebSocketTransport`, `NetworkServer`, `NetworkClient` | `WebSocketSessionExample`
- Encrypt a session, and let the players know the host | `network` | `SecureServerTransport`, `SecureTransport`, `SecureState`, `HostKey`, `HostVerifier` | `SecureSessionExample`

## Platform and render extensions ([`areas/190-platform-and-render-extensions.md`](areas/190-platform-and-render-extensions.md))

- Set the title and the icon of the desktop window | `platform-api` (capability), `platform-awt`, `platform-lwjgl` | `WindowAppearance`, `WindowIcon`, `Platform` | `MovingRectangleDesktop`, `MovingRectangleLwjgl`
- Hide the system cursor over the desktop window and draw the game's own | `platform-api` (capability), `platform-awt`, `platform-lwjgl` | `SystemCursor`, `Platform`, `Shapes` | `CursorExample`
- Capture the mouse to the desktop window and steer by its relative motion | `platform-api` (capability), `platform-awt`, `platform-lwjgl` | `PointerCapture`, `Platform`, `PresentationGeometry` | `PointerCaptureExample`
- Know whether the player can type: a hardware keyboard attached (Android) | `platform-api` (capability), `platform-android` | `HardwareKeyboard`, `Platform` | `NameEntryExample`
- Let the player type a text with the input method of the system and the on-screen keyboard | `platform-api` (capability), `platform-awt`, `platform-lwjgl` | `TextEntry`, `Platform` | `NameEntryExample`
- Keep a touch control clear of the system gestures (Android) | `platform-api` (capability), `platform-android` | `SafeArea`, `Platform`, `PresentationGeometry` | `SafeAreaExample`
- Write a platform: share its display state, its worker pool, its listeners, the events it posts and the pacing of its frames | `platform-api` | `AbstractPlatform`, `DisplayState`, `DisplayModePolicy`, `PlatformEvents`, `FramePacer`, `ThreadWorkerPool`, `PlatformListeners`, `PostedPlatformEvent`, `PlatformEventHandler`, `PlatformEvent` | `PlatformSupportExample`
- Write a render backend: read the entries of a frame in drawing order | `render-api` | `CommandBuffer`, `RenderCommand`, `RenderStage`, `StageKind` | `RenderCommandExample`
- Write a render backend: register the custom filters and find the entries a lighting reads | `render-api` | `FilterRegistry`, `LitEntries`, `CustomFilter`, `FilterValues`, `RenderBackend` | *(no example: the backends of the engine)*
- Write a render backend: hold the index maps and line palettes of the rasters and draw the entries that name them | `render-api` (tests: `test-support`) | `TextureStore`, `RasterResources`, `RenderCommand`, `RecordedIndexMap`, `RecordedLinePalette` | *(the example of the raster effects)*
- Write a render backend: draw the entries and the stages given a line table | `render-api` (tests: `test-support`) | `LineTable`, `WrapMode`, `RenderCommand`, `RenderStage`, `StageKind`, `RecordedLineTable` | *(the example of the perspective floor)*
- Copy a text to the clipboard of the system, or read it (a room code, an address) | `platform-api` (capability), `platform-awt`, `platform-lwjgl` | `Clipboard`, `Platform` | `TextFieldExample`
- Write a render backend: run the shaders of the entries, draw the meshes and draw into a texture | `render-api` (tests: `test-support`) | `ShaderRegistry`, `EntryTriangles`, `TargetCommands`, `RenderCommand`, `RecordedMaterial` | *(no example: the backends of the engine)*
- Write a render backend: draw the shadows of the lights | `render-api` (tests: `test-support`) | `LightShadows`, `RenderStage`, `Occluder` | *(no example: the backends of the engine)*

## Multiplayer ([`areas/200-multiplayer.md`](areas/200-multiplayer.md))

- Replicate a world from a server to its clients with complete snapshots | `multiplayer`, `network` | `ReplicationSchemaBuilder`, `ReplicationSchema`, `ReplicatedTrait`, `TraitCodec`, `ReplicatedTypeFactory`, `ServerWorld`, `ClientWorld`, `Replicated`, `NetProxy`, `NetworkServer` | `ReplicationExample`
- Send each player only what changed and what matters to it, within a size limit; send a large game message where the newest wins | `multiplayer`, `network` | `ServerWorld`, `RelevanceFilter`, `OversizedSnapshotListener`, `ClientWorld`, `Delivery`, `MessageType`, `NetworkServer` | `RelevanceExample`
- Drive each player's objects on the server from the input of its client, read with the same code as a local game; send orders as commands | `multiplayer`, `input-api`, `network` | `ClientWorld`, `ServerWorld`, `InputFrame`, `InputState`, `ActionFrame`, `MessageType`, `Delivery` | `NetworkInputExample`
- Show replicated objects smoothly between snapshots, behind the server | `multiplayer` | `ClientWorld`, `TraitCodec` | `InterpolationExample`
- Keep each client's inputs arriving just before the server needs them | `multiplayer` | `ClientWorld`, `ClientWorldStats` | `TickAlignmentExample`
- Tell a client whose loop runs at another step rate than its server | `multiplayer` | `ClientWorld`, `ServerWorld` | `StepRateExample`
- Make the local player's own objects respond at once, corrected by the server | `multiplayer` | `ReplicationSchemaBuilder`, `ClientWorld`, `NetProxy`, `InputState` | `PredictionExample`
- Replicate the standard traits without writing codecs; check a codec of your own | `multiplayer` | `StandardCodecs`, `DynamicsCodecs`, `ReplicatedTrait`, `TraitCodec`, `ReplicationSchemaBuilder`, `RigidBody`, `ShapeParts` | `PlatformerExample`, `ThrownToolsExample`
- Host a game: the server and the hosting player's own client in one program, levels numbered by world epoch | `multiplayer`, `network`, `platform-api` | `Host`, `ServerWorld`, `ClientWorld`, `MulticastLock`, `Platform` | `PlatformerExample`
- Run a dedicated server and move many units with orders | `multiplayer`, `network`, `runtime` | `ServerWorld`, `StandardCodecs`, `MessageType`, `Delivery`, `Scene` | `OrdersExample`
- Judge a shot by what the shooter saw (lag compensation) | `multiplayer` | `PlayerViewReader`, `ServerWorld` | `ShootingExample`
- Play a match in lockstep, every machine running the same world from the inputs of all (many units, a fighting game) | `multiplayer`, `network` | `LockstepConfig`, `LockstepServer`, `LockstepClient`, `LockstepMatch` | `LockstepExample`

## Edit ([`areas/205-edit.md`](areas/205-edit.md))

- Open a definition file for editing, change it by groups of JSON Patch operations and save it in its canonical form | `edit` | `EditDocument`, `EditFormat`, `DocumentCheck`, `OperationGroup`, `Operation`, `JsonPointer` | `EditDocumentExample`
- Record the changes made to edit documents in a journal, write and read it as a file, and replay it on other copies of the documents | `edit` | `Journal`, `JournalGroup`, `ReplayResult` | `EditDocumentExample`
- Read the value of a field of a document at its place in a schema (a member, a member of a group, an item of a range or a list, a member of an element of a list of groups, an entry of a map, a form of a union) and get the operation group of a change of it, the same rule as the inspectors of the editors | `edit`, `core` | `FieldPath`, `JsonValue`, `JsonValues`, `JsonPointer` | `LiveEditExample`

## Edit live ([`areas/206-edit-live.md`](areas/206-edit-live.md))

- Change the definition files of a running game between two steps in a development build, follow the changes in the emitters and objects built from them, pause, step and slow its world, and keep the journal of the run | `edit-live` | `LiveEditor`, `EditProfile`, `LiveReloader`, `ParticleReloader`, `ObjectReloader`, `SheetReloader`, `BackgroundReloader`, `WaterReloader` | `LiveEditExample`, `SheetReloadExample`, `BackgroundReloadExample`
- Select an object or an effect of a running game by the pointer, through the view of its camera, and change the values of its file in an inspector built from the schemas, with a mouse or a finger, with a controls bar to pause, step, slow, undo, redo, save and close | `edit-live` | `LiveEditor`, `LiveObjects`, `LiveFrontEnd` | `LiveEditExample`
- Build the change of one gesture on a level file as a checked group of patches, for the in-game editor and the desktop level tab: cells painted or erased, the level resized, objects and shapes placed, moved and removed, the values of an object set and reset, layers added, removed, moved and renamed, the marks of cells painted, entries, checkpoints and exits placed, changed and removed | `edit` | `LevelEdits`, `LevelEdits.Cell`, `LevelEdits.Mark` | `LevelEditExample`
- Follow the level of a running game while its in-game editor changes it: the changed cells set in the game's tile maps, the objects of the level built again with the game's builder, a change of the size, layers or tilesets refused; select, drag, place and remove the objects of the level in the game, with a mouse or a finger | `edit-live` | `LevelReloader`, `LevelGame`, `LiveObjects` | `LevelEditExample`
- Lay out the interface pages of a running game where they are drawn, its menu following their file | `edit-live`, `ui` (package `ui.file`) | `PagesReloader`, `LiveObjects`, `Pages` | `PagesEditExample`
- Follow from outside the game what its in-game editor applies, post the groups of the desktop editor to it, and show a line of the session over the game, in a development build | `edit-live` | `LiveEditor`, `LiveListener` | `LiveListenerExample`
- Let the players of a released game change only what it allows: the `player-editable` parameters of the files it names and the operations it declares on the objects it lists in its levels, checked when a player makes a change and when a patch is read | `edit-live` | `PlayerScope`, `LevelOperation` | `PlayerScopeExample`
- Keep the changes of a player in the storage of the game, one patch per document, and serve the shipped data with them replayed when the game loads it, what no longer applies after a game update skipped, reported, then dropped at the next save | `edit-live` | `PlayerPatches` | `PlayerPatchExample`
- Let a player change their game in it, through the in-game editor limited to what the game allows, in the game's language, the changes saved into the patches of the player and found again after a restart | `edit-live` | `LiveEditor` | `PlayerEditExample`

## Edit session ([`areas/206-edit-session.md`](areas/206-edit-session.md))

- Attach the desktop editor to a running game in a development build: the game serves a session paired by a code it shows, the editor follows what the game applies, sends its own groups and controls the simulation | `edit-session` | `GameSession`, `SessionConfig`, `EditorLink`, `LinkListener`, `SessionHello`, `SessionDocument`, `SessionProtocol`, `SessionWay` | `EditSessionExample`

## Level ([`areas/207-level.md`](areas/207-level.md))

- Read a level file of the engine's format into an immutable model: its size, tile layers, object layers with their objects and shapes, properties and references, every mistake refused with its file, line and path | `level` | `LevelReader`, `Level`, `LevelLayer`, `TileLayer`, `ObjectLayer`, `LevelObject`, `LevelShape`, `LevelShape.Kind`, `LevelEmitter`, `LevelReferences`, `ValuesCheck` | `LevelFileExample`
- Write a level model to a file in the engine's level format, only the members that differ from their default, a model written then read again equal | `level` | `LevelWriter`, `Level`, `TileLayer` | `LevelFileExample`
- Create the tile maps of a level over its tileset files, each tile checked against its tileset at its row; make a tile layer from a tile map | `level`, `tilemap` | `LevelMaps`, `MapLayers`, `LevelLoader`, `LevelReader`, `TileLayer`, `TileMap`, `TilesetLoader` | `LevelFileExample`
- Mark the entries, checkpoints and exits of a level in its file, the exits checked against the entries of the levels they lead to | `level` | `LevelEntry`, `LevelCheckpoint`, `LevelExit`, `LevelArea`, `Transition`, `ObjectLayer`, `LevelLoader`, `LevelReader`, `LevelWriter` | `CheckpointExample`
- Load the next level while the current one is played: its file and tileset files read and its images decoded on workers, its textures and tile maps made one per step on the runtime thread | `level`, `graphics`, `core` | `LevelPreload`, `LevelLoader`, `LevelMaps`, `ImageCache`, `SheetGroup` | `LevelStreamingExample`
- Give a level isometric or hexagonal cells, draw it, and find the cell of a position | `level`, `tilemap`, `composition` | `LevelGrid`, `GridShape`, `LevelCells`, `LevelMaps`, `Level`, `TileHeights` | `LevelFileExample`

## Editor ([`areas/210-editor.md`](areas/210-editor.md))

- Give a game its editor launcher: one `main` that opens the desktop editor on its data, checks them in CI, serves them to an agent and runs its playtest scripts | `editor-swing`, `editor` (desktop only) | `SwingLauncher`, `EditorLauncher`, `EditorExtension`, `EditorRegistry`, `PlaytestGame`, `LevelData`, `LevelDrawing`, `LevelShown`, `LevelPen`, `PlayFrom`, `PlayStart` | `BombEditor` (`BombEditorTest`), `PlaytestExample` (`PlaytestExampleTest`)
- Check the data files of a project and export their JSON Schemas from the command line | `editor` (desktop only) | `EditorLauncher`, `EditorExtension`, `EditorRegistry`, `EngineExtension`, `FormatReader`, `DataFile` | `BombEditor`
- Open the data folders of a game as a project of the desktop editor: its files by format with their problems, documents changed through one journal, undo, redo, save with the round trip, files changed on disk | `editor` (desktop only) | `Workspace`, `WorkspaceProgress`, `WorkspaceListener`, `WorkspaceChange`, `SaveConflictException`, `Validator`, `Problem`, `ProjectFile` | `ParticlePreviewExample`
- Tell the author, in a front end of the editor, which changed files a save broke on the disk | `editor` (desktop only) | `SaveCheck`, `BrokenFile`, `Workspace` | *(no example: for the author of an editor front end; `SaveCheckTest` of `editor` calls it)*
- Open the desktop editor of a game in a window, or run its commands, from one launcher | `editor-swing` (desktop only) | `SwingLauncher` | `BombEditor` (`BombEditorTest`), the seven launchers of `showcase-editor`
- Inspect and change a field of a data file in the desktop editor: rows by kind with their value at a revision, changes, structural edits and gestures as edit groups, the basic filter, an inspector registered for a schema or a parameter type | `editor` (desktop only) | `InspectorModel`, `InspectorRow`, `RowKind`, `ValuePrompt`, `EditorRegistry` | `ParticlePreviewExample`
- Run a scene of the engine in a view of the desktop editor: updated in fixed steps and rendered into render commands by the engine's renderer, with play, pause, one step and the time scales 1, 1/2 and 1/4, in the logical frame of the game | `editor` (desktop only) | `EngineView`, `ViewScene`, `ViewSceneFactory`, `FrameListener`, `EditorRegistry` | `ParticlePreviewExample`
- Edit every value of a data file in the desktop editor through components generated from its schema, or bind the Swing component of an extension to an inspector it registers | `editor-swing` (desktop only) | `CustomInspector`, `InspectorModel`, `InspectorRow`, `EditorRegistry` | `BombEditor` (its inspector given to the launcher; the components themselves are shown by the tests of editor-swing)
- Preview a particle file in the desktop editor: its emitter run in a view of the engine as the game runs it, following each change, undo and redo of its document through the reloader of the in-game editor, with the controls of the preview | `editor` (desktop only) | `ParticlePreview`, `EngineView`, `Workspace`, `InspectorModel` | `ParticlePreviewExample`
- Give the desktop editor the scale of a game and the sprite of its object files, read a data file with the resources of its root, and add a trait among the ids an object file may still take | `editor` (desktop only) | `EditorRegistry`, `ObjectSprite`, `Workspace`, `InspectorRow` | `BombEditor` (the scale 16 and the sprite of the hero of the editor examples, `BombEditorTest.testGameData`)
- Preview a sprite sheet file in the desktop editor: its whole image with the cell under a point, or one of its animations played as the game plays it, following each change, undo and redo of its document through the reloader of the in-game editor, the sheet built again when its cells or its image change | `editor` (desktop only) | `SheetPreview`, `SheetPreview.Mode`, `EngineView`, `Workspace` | `SheetPreviewExample`
- Preview an object definition file in the desktop editor: the object the game builds from it in a world of its own, its sprite and the outlines of its collision shapes drawn by the debug drawing of the engine at the scale of the game, created again after each change, undo and redo of its document | `editor` (desktop only) | `ObjectPreview`, `ObjectSprite`, `EditorRegistry`, `EngineView`, `Workspace` | `ObjectPreviewExample`
- Edit a sprite sheet file in the desktop editor: its cells seen and numbered over its image, the frames of an animation chosen by clicking the cells, the animation played with its pivot beside the inspector | `editor-swing` (desktop only) | `SwingLauncher`, `SheetPreview`, `Workspace` | `SheetPreviewExample` (the scene of the tab; the tab itself is shown by the tests of editor-swing)
- Edit an object definition file in the desktop editor: its traits added and removed from a list, its shapes and its sprite shown or hidden in the view beside the inspector, the sprite of a game that names none chosen and kept by the editor | `editor-swing` (desktop only) | `SwingLauncher`, `ObjectPreview`, `ObjectSprite`, `EditorRegistry`, `Workspace` | `ObjectPreviewExample` (the scene of the tab; the tab itself is shown by the tests of editor-swing)
- Check the level and tileset files of a game with the editor, and give the editor the game data of its levels: the schema of its level properties, its object kinds, its import table and the sprites of its kinds | `editor` (desktop only) | `EngineExtension`, `EditorRegistry`, `LevelData`, `LevelImport`, `ObjectSprite` | `BombEditor` (`BombEditorTest.testLevelGameData`, `testExamplesLevels`)
- Import a level drawn in Tiled or LDtk into the level format of the engine, once, its objects given their definitions by the import table of the game | `editor` (desktop only) | `LevelImporter`, `ImportReport`, `LevelImport`, `EditorRegistry` | `LevelImportExample` (`HillsGame`), `BombEditor` (`BombEditorTest.testImport`)
- View a level file in the desktop editor as its game draws it: its backgrounds, its tile maps, the sprites of its objects, its particle emitters and the outlines of the collision shapes of its objects, following each change, undo and redo of its document, with the markers, shapes and cells its overlay draws | `editor` (desktop only) | `LevelPreview`, `LevelMarker`, `EditorRegistry`, `EngineView`, `Workspace` | `LevelPreviewExample`
- Edit a level file in the desktop editor: its layers listed, added, removed, renamed, moved and hidden in the view, its tiles painted, erased, filled and picked from the palette of the tileset of a tile layer with their flips and rotations, auto-tiled by the rules of the tileset on demand, the level resized | `editor-swing` (desktop only) | `SwingLauncher`, `LevelPreview`, `LevelEdits`, `EditorRegistry`, `Workspace` | `LevelPreviewExample` (the scene of the tab; the tab itself is shown by the tests of editor-swing)
- Place, move and remove the objects and shapes of a level file in the desktop editor, edit the values of a placed object from the schema of its definition, and import a Tiled or LDtk level from the menu of the window | `editor-swing` (desktop only) | `SwingLauncher`, `LevelPreview`, `LevelEdits`, `LevelImporter`, `EditorRegistry`, `Workspace` | `LevelPreviewExample` and `LevelImportExample` (the scene and the importer of the tab; the tab itself is shown by the tests of editor-swing)
- Apply the tools of the level tab of the editor without a window: paint classes of tiles with a brush that learns from the levels of the project, ask it which tiles fit a cell and which pairs were never seen, and see the levels of a project and their exits as a stage map with its problems | `editor` (desktop only) | `LevelBrush`, `StageMap`, `Workspace`, `LevelEdits`, `EditorRegistry` | `LevelToolsExample` (`LevelToolsExampleTest`)
- Import a level from a picture of it and the tileset it was drawn with: each cell matched to a tile in any orientation, the cells not found reported | `editor` (desktop only) | `PictureImporter`, `PictureReport`, `EditorRegistry` | `LevelToolsExample` (`LevelToolsExampleTest`)
- Attach the workspace of the desktop editor to a running game in a development build: the documents of the game linked to the files of the project, the journal of the run replayed, the different documents listed and the project's version sent on demand, the groups both ways, a refused group undone, the simulation controlled | `editor` (desktop only) | `GameAttachment`, `AttachmentListener`, `Workspace`, `SessionWay` | `GameAttachmentExample`
- Attach the window of the desktop editor to a running game from its menu: the address, port, way and pairing code asked, the games of the local network searched, the different documents sent or left, the simulation paused, stepped and slowed, the state in the status bar and the refusals in the problems panel | `editor-swing` (desktop only) | `SwingLauncher`, `GameAttachment`, `Workspace` | `GameAttachmentExample` (the model of the window; the window itself is shown by the tests of editor-swing)
- Draw a level, an object, a sprite sheet, a particle file or a theme of a project into a PNG without a window or a display, as the window shows it | `editor` (desktop only) | `EditorLauncher`, `EditorPictures`, `EditorRegistry`, `ViewPictures`, `ViewPlatform` | `LevelPictureExample`
- Give the editor the view of a format of a game: shown beside the inspector in the window, drawn by the command `render` and for an agent | `editor` (desktop only) | `EditorRegistry`, `PreviewFactory`, `ViewScene`, `ViewPictures` | `GamePreviewExample`
- Check that a level of a game plays as intended without a person at the controls: an input script of the game's actions run headless at the fixed step, its expectations reported passed or failed with their step, the values of the game and pictures | `editor` (desktop only) | `PlaytestGame`, `PlaytestRun`, `PlaytestValues`, `PlaytestContext`, `PlaytestProbe`, `EditorRegistry`, `ViewPlatform` | `PlaytestExample`
- Let an agent read and change the data files of a game through the Model Context Protocol: the files, their JSON text, their schemas, their problems, the objects of a level, checked changes with undo, their picture and their save, as a person does in the editor | `editor` (desktop only) | `EditorLauncher`, `EditorExtension`, `EditorRegistry` | `LevelServerExample`
- Generate a theme file from a few key colors (the sky from `skyTop` to `skyHorizon`, each source color of a raster palette moved toward `light` at the top of the level and toward `shade` at the bottom by a `contrast` in [0, 1], optionally at 4 bits per component), the same colors giving the same bytes | `editor` (desktop only) | `ThemeGenerator` | `ThemeGenerateExample`
- Lay out the interface pages of a file in the desktop editor, with the theme and the strings of the game | `editor` (desktop only), `edit` (package `edit.page`) | `PagesPreview`, `PageEdits`, `PageArea`, `PageHandle`, `PageArrangement`, `PageWidgetKind`, `PagesData`, `PagesTheme`, `EditorRegistry`, `InspectorModel` | `PagesPreviewExample`
- Show the data files of a game in the desktop editor by their kind, with a readable name and a picture of their own, so that the project panel sorts, filters and finds them | `editor` (desktop only) | `FormatData`, `FormatKind`, `FileIcon`, `FileIconFinder`, `EditorRegistry` | `BombEditor`
- Give the level tab of the desktop editor a tool of the game, with its toggle, its palette and its gestures on the level | `editor-swing` (desktop only) | `GameTool`, `GameToolFactory`, `GameToolContext`, `GameToolPress`, `SwingLauncher`, `LevelPen` | `CoinTool` (`CoinToolTest`), `BombEditor`
- Draw the ground of a level in the desktop editor with a brush that learns the tiles, the slopes and the borders from the levels of the game, put decorations on it, move both, and edit its start and checkpoints | `editor-swing` (desktop only) | `GroundTool`, `DecorationTool`, `GroundMoveTool`, `GroundLibrary`, `GroundSurface`, `GroundSurfaces`, `CheckpointTool`, `CheckpointRules`, `StartView` | `GroundTools`, `BombEditor`
- Make the palette or the inspector of a tool of a game in the desktop editor: a form of numbers, choices and checks, a color picker, a gradient of key colors | `editor-swing` (desktop only) | `Form`, `FormNumber`, `ColorPicker`, `ColorKey`, `GradientEditor` | none

## Tutorials ([`areas/990-tutorials.md`](areas/990-tutorials.md))

- Make a complete small game with a board, keyboard and mouse input and sounds (the Tic Tac Toe of the tutorial website) | `examples` over `runtime`, `graphics`, `input-api`, `audio-api`, `resources`, `platform-awt`, `render-awt`, `input-awt`, `audio-javasound` | `Board`, `BoardView`, `BoardInput`, `GameSounds`, `TicTacToeScene`, `TicTacToeDesktop` | `TicTacToeDesktop`
- Make a small platform game step by step: a level made in Tiled, a hero with gravity, run, jump and collisions, a following camera, a parallax background, coins, a patrolling enemy and a goal (the platform game of the tutorial website) | `examples` over `composition`, `ecs`, `traits`, `tilemap`, `camera`, `graphics`, `scenery`, `input-api`, `audio-api`, `resources`, `platform-awt`, `render-awt`, `input-awt`, `audio-javasound` | `Platformer`, `PlatformerAssets`, `PlatformerSounds`, `LevelWorld`, `Fox`, `FoxControl`, `Hedgehogs`, `Patrol`, `Coins`, `Area`, `Level`, `PlatformerCamera`, `LevelView`, `PlatformerDesktop` | `PlatformerDesktop`
