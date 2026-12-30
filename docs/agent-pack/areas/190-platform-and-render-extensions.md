# Platform and render extensions

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Set the title and the icon of the desktop window

- Module: `platform-api` (capability), `platform-awt`, `platform-lwjgl`
- Types: `WindowAppearance`, `WindowIcon`, `Platform`
- Example: `MovingRectangleDesktop`, `MovingRectangleLwjgl`
- Since: 11.0.0

A launcher sets both from its `LaunchOptions`. To change them, `platform.getCapability(WindowAppearance.class)`, `null` on a platform without a window of its own (Android: the manifest): `setTitle(String)`, `setIcon(new WindowIcon(width, height, argb))` (`WindowIcons.load(resources, key)` of `composition` reads one from a PNG image), before `start` or while running. The icon is ignored on macOS and Wayland; without one the window shows the engine icon

## Hide the system cursor over the desktop window and draw the game's own

- Module: `platform-api` (capability), `platform-awt`, `platform-lwjgl`
- Types: `SystemCursor`, `Platform`, `Shapes`
- Example: `CursorExample`
- Since: 11.0.0

`platform.getCapability(SystemCursor.class)`, `null` where the system draws no cursor (Android, the headless platform): draw none. `setVisible(false)`, before `start` or while running, hides it over the content of the window only, the pointer staying absolute; `isVisible()`. Draw the cursor at `InputState.getPointerX(0)`, `getPointerY(0)` when `isPointerInside(0)`, on the top layer. Tests: `FakeSystemCursor` of the `platform-api` test JAR

## Capture the mouse to the desktop window and steer by its relative motion

- Module: `platform-api` (capability), `platform-awt`, `platform-lwjgl`
- Types: `PointerCapture`, `Platform`, `PresentationGeometry`
- Example: `PointerCaptureExample`
- Since: 11.0.0

`platform.getCapability(PointerCapture.class)`, `null` where there is no mouse to hold (Android, the headless platform): follow the absolute pointer of `InputState` there. `setCaptured(true)` while playing, `setCaptured(false)` on the pause, the menu and the end, so that `ESCAPE` always frees the pointer. Captured, the cursor is hidden and the absolute positions mean nothing: once per step `takeMotionX()`, `takeMotionY()` give the motion since the last call in device pixels, Y down, divided by `PresentationGeometry.scaleX()`, `scaleY()` for logical pixels. Tests: `FakePointerCapture` of the `platform-api` test JAR

## Know whether the player can type: a hardware keyboard attached (Android)

- Module: `platform-api` (capability), `platform-android`
- Types: `HardwareKeyboard`, `Platform`
- Example: `NameEntryExample`
- Since: 11.0.0

`platform.getCapability(HardwareKeyboard.class)`, `null` where a keyboard is always there or the platform cannot tell: take it as being there. On Android `isAttached()` is `true` while a typing keyboard is attached, and follows it when plugged in or out; ask it when a page opens or at each step. Without one, `TextEntry` shows the on-screen keyboard. Tests: `FakeHardwareKeyboard` of the `platform-api` test JAR, set with `HeadlessPlatform.setCapability`

## Let the player type a text with the input method of the system and the on-screen keyboard

- Module: `platform-api` (capability), `platform-awt`, `platform-lwjgl`
- Types: `TextEntry`, `Platform`
- Example: `NameEntryExample`
- Since: 11.0.0

A `TextField` does this by itself. `platform.getCapability(TextEntry.class)`, `null` on the headless platform: `start()` when the player opens a field, `stop()` when it closes; meanwhile the on-screen keyboard of a phone shows and the input method composes. Read the text from the input state as ever (`TypedText.applyTo`, `getComposition()`). `setCaret(x, y, height)` in logical pixels when the caret moves, so that the choices of the input method stand beside it. `getCoveredHeight()` is what the keyboard covers from the bottom, in device pixels: read it at each step and draw the field above, converted by `PresentationGeometry.toLogicalY`. `start()` again shows a keyboard the player closed. Tests: `FakeTextEntry` of the `platform-api` test JAR

## Keep a touch control clear of the system gestures (Android)

- Module: `platform-api` (capability), `platform-android`
- Types: `SafeArea`, `Platform`, `PresentationGeometry`
- Example: `SafeAreaExample`
- Since: 11.0.0

`platform.getCapability(SafeArea.class)`, `null` where the system takes no gesture: place the controls to the edges. On Android `getLeft()`, `getTop()`, `getRight()`, `getBottom()` give how far the gestures reach inside the surface, in device pixels, `0` below API 29 and until measured: read them at each step, since they change without an event. Convert with `PresentationGeometry`: the left edge `toLogicalX(area.getLeft())`, the bottom one `toLogicalY(platform.getSurfaceHeight() - area.getBottom())`. Tests: `FakeSafeArea.setInsets` of the `platform-api` test JAR

## Write a platform: share its display state, its worker pool, its listeners, the events it posts and the pacing of its frames

- Module: `platform-api`
- Types: `AbstractPlatform`, `DisplayState`, `DisplayModePolicy`, `PlatformEvents`, `FramePacer`, `ThreadWorkerPool`, `PlatformListeners`, `PostedPlatformEvent`, `PlatformEventHandler`, `PlatformEvent`
- Example: `PlatformSupportExample`
- Since: 11.0.0

For platform authors, not for games: extend `AbstractPlatform` over a `DisplayState` created with the `DisplayModePolicy` of the monitor, open the window in `start`, give its size to `resize` before the first iteration, realize the request when `takeRequest()` answers `true`, and post the events of the window with `post`; `FramePacer` paces a loop the platform runs itself. The parts by themselves: one `PlatformListeners` per platform, `new PostedPlatformEvent(handler, kind, width, height)` posted to the inbox and applied by the handler on the runtime thread, `new ThreadWorkerPool(workers)` closed when the loop ends

## Write a render backend: read the entries of a frame in drawing order

- Module: `render-api`
- Types: `CommandBuffer`, `RenderCommand`, `RenderStage`, `StageKind`
- Example: `RenderCommandExample`
- Since: 11.0.0

For backend authors, not for games: keep one `RenderCommand`; each frame, for `rank` from `0` to `commands.size()`, `commands.read(rank, command)` fills it with the entry, by ascending layer then the order added: texture, source rectangle, position, scale, rotation, pivot, tint, alpha, `getBlend()`, `getNormalMap()` and its viewport (which includes the guard band, `commands.getGuard()`). `commands.getLogicalWidth()` and `getLogicalHeight()` give the frame. The stages: keep one `RenderStage`, for `rank` from `0` to `commands.getStageCount()`, `commands.readStage(rank, stage)`; run it after every entry of a layer up to its own and before the first of a higher one, and skip one whose filter is not supported. `stage.getKind()` tells an `EFFECT` from a `LIGHTING`, whose ambient color and lights multiply the frame inside its viewport. A test reads an entry by its index with `commands.readEntry(entry, command)`

## Write a render backend: register the custom filters and find the entries a lighting reads

- Module: `render-api`
- Types: `FilterRegistry`, `LitEntries`, `CustomFilter`, `FilterValues`, `RenderBackend`
- Example: *(no example: the backends of the engine)*
- Since: 11.0.0

For backend authors, not for games: keep one `FilterRegistry`; in `register(filter)`, `FilterValues values = registry.check(filter)` refuses an invalid filter, then `registry.add(filter, values)` once the implementation is ready; `isSupported` answers from the implementations of the backend. Keep one `LitEntries`: `read(commands)` before drawing a frame, `isEmpty()` when no normal is needed, `contains(entry)` for the entries whose normals are drawn. Clip each entry and stage with `getClipLeft(targetWidth)`, `getClipTop(targetHeight)`, `getClipRight(targetWidth)` and `getClipBottom(targetHeight)`

## Write a render backend: hold the index maps and line palettes of the rasters and draw the entries that name them

- Module: `render-api` (tests: `test-support`)
- Types: `TextureStore`, `RasterResources`, `RenderCommand`, `RecordedIndexMap`, `RecordedLinePalette`
- Example: *(the example of the raster effects)*
- Since: 11.0.0

For backend authors, not for games: implement `createIndexMap`, `createLinePalette` and `update` of `TextureStore` in the handle space of the textures, checking the arguments with `RasterResources.checkIndexMap` and `checkLinePalette`; share the slots read-only, and read the color array of the caller at each present (CPU) or upload it after each `update` (GPU). After `commands.read(rank, command)`, `command.getIndexMap()` and `getLinePalette()` give the raster of an entry: it applies when both are alive and have the same number of colors. A store without rasters keeps the default methods, which throw `UnsupportedOperationException`. The contract suite is `RasterBackendContract` of the `render-api` test JAR

## Write a render backend: draw the entries and the stages given a line table

- Module: `render-api` (tests: `test-support`)
- Types: `LineTable`, `WrapMode`, `RenderCommand`, `RenderStage`, `StageKind`, `RecordedLineTable`
- Example: *(the example of the perspective floor)*
- Since: 11.0.0

For backend authors, not for games: an entry whose `command.getLineTable()` is not `null` is drawn line by line, over `getLineWidth()` pixels from the left edge of its position and one row per line of the table from its top edge; the pixel `x` of the line `r` shows the column `floor((table.getStart(r) + x * table.getStep(r)) / LineTable.ONE)`, computed in `long`, of the row `table.getSourceRow(r)` of its source rectangle, repeated or clamped by `getLineWrap()`. Its tint, alpha, blend mode, layer and viewport apply; its scale, rotation, pivot, normal map and raster do not. A stage of kind `StageKind.LINE_SCROLL` replaces, inside its viewport, each line drawn so far by the frame line its row of `stage.getLineTable()` names, walked the same way

## Copy a text to the clipboard of the system, or read it (a room code, an address)

- Module: `platform-api` (capability), `platform-awt`, `platform-lwjgl`
- Types: `Clipboard`, `Platform`
- Example: `TextFieldExample`
- Since: 11.0.0

`platform.getCapability(Clipboard.class)`, `null` on the headless platform; `setText(text)` copies, in answer to an action of the player in a web page; `getText()` is `null` when there is no text or the platform cannot tell (a web page): call it when the player asks for a paste, never at each step. A text field copies and pastes by itself

## Write a render backend: run the shaders of the entries, draw the meshes and draw into a texture

- Module: `render-api` (tests: `test-support`)
- Types: `ShaderRegistry`, `EntryTriangles`, `TargetCommands`, `RenderCommand`, `RecordedMaterial`
- Example: *(no example: the backends of the engine)*
- Since: 11.0.0

For backend authors, not for games: `ShaderRegistry.add(shader)` in `registerShader`; an entry whose `command.getShader()` runs, or whose `getMesh()` is not `null`, without line table, is drawn from `EntryTriangles.read(command, textureWidth, textureHeight)`: the triangles placed on the frame, their points of the picture and their colors, tint and opacity applied; `getValue(index)` and `getDetail()` give the material, `getMaterial()` a number to group the entries. `TargetCommands.check(commands, width, height)` first in `draw` and `drawOver`. The contract suite is `MaterialBackendContract` of the `render-api` test JAR

## Write a render backend: draw the shadows of the lights

- Module: `render-api` (tests: `test-support`)
- Types: `LightShadows`, `RenderStage`, `Occluder`
- Example: *(no example: the backends of the engine)*
- Since: 11.0.0

For backend authors, not for games: keep one `LightShadows`; when `stage.getOccluderCount()` is not `0`, for each light `begin(stage, light, left, top, right, bottom)` with the pixels it may change, then while `next()`: the polygon `getPointX(i)`, `getPointY(i)` for `i` below `getPointCount()` holds every pixel the edge hides the light from, relative to the light, and `getHidden(x, y)` gives the part hidden, which a shader computes from `getStartX()` to `getEndY()` and `getSize()`; add the parts up, `1` at most, and multiply what the light adds by the rest. The contract suite is `ShadowBackendContract`
