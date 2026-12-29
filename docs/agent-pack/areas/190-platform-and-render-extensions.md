# Platform and render extensions

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Set the title and the icon of the desktop window

- Module: `platform-api` (capability), `platform-awt`, `platform-lwjgl`
- Types: `WindowAppearance`, `WindowIcon`, `Platform`
- Example: `MovingRectangleDesktop`, `MovingRectangleLwjgl`
- Since: 11.0.0

A launcher sets both from the title and the icon of its `LaunchOptions` (ADR-0487). To change them, `platform.getCapability(WindowAppearance.class)` is `null` on a platform without a window of its own (Android: the manifest); `setTitle(String)` and `setIcon(new WindowIcon(width, height, argb))` (straight-alpha pixels, copied; `WindowIcons.load(resources, key)` of `composition` reads one from a PNG image) before `start` or while running, on the runtime thread; applied at the window opening or the next frame; the icon is ignored on macOS and Wayland; until the game sets one the window shows `WindowIcon.getEngineIcon()`, the engine icon, also the default Android launcher icon of `platform-android` (REQ-PLATFORM-003, ADR-0139, ADR-0187)

## Hide the system cursor over the desktop window and draw the game's own

- Module: `platform-api` (capability), `platform-awt`, `platform-lwjgl`
- Types: `SystemCursor`, `Platform`, `Shapes`
- Example: `CursorExample`
- Since: 11.0.0

`platform.getCapability(SystemCursor.class)` is `null` where the system draws no cursor (Android, libretro, the headless platform): draw none; `setVisible(false)` before `start` or while running, on the runtime thread, applied when the window opens or at the next frame boundary, kept across the screen modes; hidden over the content of the window only (the title bar and the borders keep it), the pointer still absolute (no captured cursor, no relative motion); draw the cursor at `InputState.getPointerX(0)`, `getPointerY(0)` when `isPointerInside(0)`, on the top layer; `isVisible()` reads the value back; tests: `SystemCursorContract` and `FakeSystemCursor` (it records the requests) of the `platform-api` test JAR (REQ-PLATFORM-004, ADR-0272, ADR-0277)

## Capture the mouse to the desktop window and steer by its relative motion

- Module: `platform-api` (capability), `platform-awt`, `platform-lwjgl`
- Types: `PointerCapture`, `Platform`, `PresentationGeometry`
- Example: `PointerCaptureExample`
- Since: 11.0.0

`platform.getCapability(PointerCapture.class)` is `null` where there is no mouse to hold (Android, libretro, the headless platform): follow the absolute pointer of `InputState`; `setCaptured(true)` while playing, `setCaptured(false)` on the pause, the menu and the end, so that `ESCAPE` always frees the pointer; captured, the system cursor is not drawn and the pointer stays in the window while it has the focus; once per step `takeMotionX()`, `takeMotionY()` give the motion since the last call in device pixels, Y down, divided by `PresentationGeometry.scaleX()`, `scaleY()` for logical-frame pixels; the absolute positions of the input mean nothing while captured; LWJGL `GLFW_CURSOR_DISABLED` at the frame boundary, AWT the pointer read at each take and moved back to the middle of the canvas by `java.awt.Robot`; tests: `PointerCaptureContract` and `FakePointerCapture` (it records the requests, `move(x, y)` gives motion) of the `platform-api` test JAR (REQ-PLATFORM-004, ADR-0306)

## Know whether the player can type: a hardware keyboard attached (Android)

- Module: `platform-api` (capability), `platform-android`
- Types: `HardwareKeyboard`, `Platform`
- Example: `NameEntryExample`
- Since: 11.0.0

`platform.getCapability(HardwareKeyboard.class)` is `null` where a keyboard is always there or the platform cannot tell (AWT, LWJGL, libretro, the headless platform): take it as a keyboard being there; on Android `isAttached()` is `true` while a typing keyboard (`KEYBOARD_QWERTY`) is attached and not hidden, and follows a keyboard plugged in or out at once (configuration changes heard by the platform, nothing posted to the inbox, nothing for the activity to forward); ask it on the runtime thread when a page opens or at each step, it allocates nothing; without one, `TextEntry` shows the on-screen keyboard; tests: `HardwareKeyboardContract` and `FakeHardwareKeyboard` (`setAttached`) of the `platform-api` test JAR, set with `HeadlessPlatform.setCapability` (REQ-PLATFORM-005, ADR-0291, ADR-0293)

## Let the player type a text with the input method of the system and the on-screen keyboard

- Module: `platform-api` (capability), `platform-awt`, `platform-lwjgl`
- Types: `TextEntry`, `Platform`
- Example: `NameEntryExample`
- Since: 11.0.0

`platform.getCapability(TextEntry.class)`, `null` on the headless platform: `start()` when the player opens a field, `stop()` when it closes; meanwhile the on-screen keyboard of a phone shows and the input method composes Japanese, Chinese, Korean or accented letters. Read the text from the input state as ever (`TypedText.applyTo`, `getComposition()`). `setCaret(x, y, height)` in pixels of the logical frame when the caret moves, so that the choices of the input method stand beside it. `getCoveredHeight()` is what the keyboard covers from the bottom, in device pixels: read it at each step and draw the field above, converted by `PresentationGeometry.toLogicalY`. Call `start()` again to show a keyboard the player closed. Android, iOS and the web have it too. Runtime thread. Tests: `TextEntryContract` and `FakeTextEntry` of the `platform-api` test JAR (REQ-PLATFORM-010, ADR-0550)

## Keep a touch control clear of the system gestures (Android)

- Module: `platform-api` (capability), `platform-android`
- Types: `SafeArea`, `Platform`, `PresentationGeometry`
- Example: `SafeAreaExample`
- Since: 11.0.0

`platform.getCapability(SafeArea.class)` is `null` where the system takes no gesture (AWT, LWJGL, the headless platform): place the controls to the edges; on Android `getLeft()`, `getTop()`, `getRight()`, `getBottom()` give how far the gestures reach inside the surface from each side, in device pixels, `0` below API 29 and until measured; read them on the runtime thread when the controls are placed, or at each step, since they follow the window at a frame boundary without an event; convert with `PresentationGeometry`: the left edge `toLogicalX(area.getLeft())`, the bottom one `toLogicalY(platform.getSurfaceHeight() - area.getBottom())`; nothing is reserved, the touches of these borders reach the game until the system recognizes its gesture; tests: `FakeSafeArea.setInsets` and `SafeAreaContract` of the `platform-api` test JAR (REQ-PLATFORM-007, ADR-0538)

## Write a platform: share its display state, its worker pool, its listeners, the events it posts and the pacing of its frames

- Module: `platform-api`
- Types: `AbstractPlatform`, `DisplayState`, `DisplayModePolicy`, `PlatformEvents`, `FramePacer`, `ThreadWorkerPool`, `PlatformListeners`, `PostedPlatformEvent`, `PlatformEventHandler`, `PlatformEvent`
- Example: `PlatformSupportExample`
- Since: 11.0.0

For platform authors, not for games (ADR-0154, ADR-0459): extend `AbstractPlatform` over a `DisplayState` created with the `DisplayModePolicy` of the monitor, open the window in `start`, give its size to `resize` before the first iteration, realize the request when `takeRequest()` answers `true`, and post the events of the window with `post`; `FramePacer` paces a loop the platform runs itself. The parts by themselves: one `PlatformListeners` per platform, `new PostedPlatformEvent(handler, kind, width, height)` posted to the inbox and applied by the handler on the runtime thread, `new ThreadWorkerPool(workers)` closed when the loop ends

## Write a render backend: read the entries of a frame in drawing order

- Module: `render-api`
- Types: `CommandBuffer`, `RenderCommand`, `RenderStage`, `StageKind`
- Example: `RenderCommandExample`
- Since: 11.0.0

For backend authors, not for games (ADR-0156): keep one `RenderCommand`; each frame, for `rank` from `0` to `commands.size()`, `commands.read(rank, command)` fills it with the entry (by ascending layer, then the order added) after one check of the rank, then `command.getTexture()`, `getSourceX()` to `getSourceHeight()`, `getX()`, `getY()`, `getScaleX()`, `getScaleY()`, `getRotation()`, `getPivotX()`, `getPivotY()`, `getTint()`, `getAlpha()`, `getLayer()`, `getBlend()` (combine the entry with the frame by its `BlendMode`, ADR-0196) and `getViewportX()` to `getViewportHeight()` (the whole logical frame when no viewport was set); a test or a tool reads an entry by its index in the order added with `commands.readEntry(entry, command)`, the same values; `getViewportX()` includes the guard band, `commands.getGuard()` columns (`setGuard(columns)`, `0` by default); `commands.getLogicalWidth()` and `getLogicalHeight()` give the logical frame of the buffer; nothing allocated (REQ-SPRITE-010, ADR-0452, ADR-0485); the effect stages (ADR-0209): keep one `RenderStage`, for `rank` from `0` to `commands.getStageCount()`, `commands.readStage(rank, stage)` gives its layer, its filter and its viewport, by ascending layer then the order added; run a stage after every entry of a layer up to its own and before the first entry of a higher layer, those left after the last entry, and skip one whose filter is not supported (REQ-FILTER-009); `stage.getKind()` tells an `EFFECT` from a `LIGHTING`, whose `getAmbient()` and lights (`getLightCount()`, `getLightX(i)` to `getLightIntensity(i)`, `getLightHeight(i)`, read from the buffer without a copy) give the light map of ADR-0209 that multiplies the frame inside the viewport (REQ-SPRITE-016); `command.getNormalMap()` (`CommandBuffer.NO_NORMAL_MAP` for none) gives the normal map of an entry, whose normals the backend draws into a normal image read by the lightings, `D = 1` where none is drawn (ADR-0223, REQ-SPRITE-017)

## Write a render backend: register the custom filters and find the entries a lighting reads

- Module: `render-api`
- Types: `FilterRegistry`, `LitEntries`, `CustomFilter`, `FilterValues`, `RenderBackend`
- Example: *(no example: the backends of the engine)*
- Since: 11.0.0

For backend authors, not for games (ADR-0460): keep one `FilterRegistry`; in `register(filter)`, `FilterValues values = registry.check(filter)` refuses an invalid filter with the rules of the contract, then `registry.add(filter, values)` once the implementation of the backend is ready; the backend keeps its implementations and answers `isSupported` from them. Keep one `LitEntries`: `read(commands)` before drawing a frame, `isEmpty()` when no normal is needed, `contains(entry)` for the entries whose normals are drawn. Clip each entry and stage with `getClipLeft(targetWidth)`, `getClipTop(targetHeight)`, `getClipRight(targetWidth)` and `getClipBottom(targetHeight)` of `RenderCommand` and `RenderStage`, the size of the target drawn on; no allocation

## Write a render backend: hold the index maps and line palettes of the rasters and draw the entries that name them

- Module: `render-api` (tests: `test-support`)
- Types: `TextureStore`, `RasterResources`, `RenderCommand`, `RecordedIndexMap`, `RecordedLinePalette`
- Example: *(the example of the raster effects)*
- Since: 11.0.0

For backend authors, not for games (ADR-0245, ADR-0247): implement `createIndexMap`, `createLinePalette` and `update` of `TextureStore` in the handle space of the textures, checking the arguments with `RasterResources.checkIndexMap` and `checkLinePalette` (the same refusals in every backend; `RasterResources.MAX_COLORS` is `255`); keep the slots shared read-only and the color array of the caller, read at each present (CPU) or uploaded once after each `update` (GPU); `prepare` and `release` apply to both. At the present, after `commands.read(rank, command)`, `command.getIndexMap()` and `getLinePalette()` give the raster of an entry (the buffer has no getter per entry for it): it applies when both are alive and have the same number of colors, otherwise the entry is drawn without it. A store that holds none keeps the default methods, which throw `UnsupportedOperationException`. The contract `RasterBackendContract` of the `render-api` test JAR checks the rules and, on a backend that captures the pixels it draws, every formula; `RecordingBackend` records each resource as a `RecordedIndexMap` or a `RecordedLinePalette` (REQ-RASTER-001)

## Write a render backend: draw the entries and the stages given a line table

- Module: `render-api` (tests: `test-support`)
- Types: `LineTable`, `WrapMode`, `RenderCommand`, `RenderStage`, `StageKind`, `RecordedLineTable`
- Example: *(the example of the perspective floor)*
- Since: 11.0.0

For backend authors (ADR-0256, ADR-0258): an entry whose `command.getLineTable()` is not `null` is drawn line by line instead of as a quad, over `getLineWidth()` pixels from the left edge of its position and one row per line of the table from its top edge, both rounded down; the pixel `x` of the line `r` shows the column `floor((table.getStart(r) + x * table.getStep(r)) / LineTable.ONE)` of the row `table.getSourceRow(r)` of its source rectangle, computed in `long`, taken modulo the width of the rectangle (`WrapMode.REPEAT`) or kept inside it (`CLAMP`) by `getLineWrap()`; a row outside the rectangle draws nothing; its tint, alpha, blend mode, layer and viewport apply, its scale, rotation, pivot, normal map and raster do not; a stage whose `getKind()` is `StageKind.LINE_SCROLL` replaces, inside its viewport, each line of the logical frame drawn so far by the frame line its row of `stage.getLineTable()` names, walked the same way with `x` the column of the logical frame, rows and columns kept inside the viewport (the buffer refuses a table of fewer lines than the logical frame); the recording backend copies the tables at the present (`RecordedCommand.getLineTable()`, `RecordedStage.lineTable()`, equal to `RecordedLineTable.of(table)`)

## Copy a text to the clipboard of the system, or read it (a room code, an address)

- Module: `platform-api` (capability), `platform-awt`, `platform-lwjgl`
- Types: `Clipboard`, `Platform`
- Example: `TextFieldExample`
- Since: 11.0.0

`platform.getCapability(Clipboard.class)`, `null` on the headless platform; `setText(text)` copies, in answer to an action of the player in a web page; `getText()` is `null` when there is no text or the platform cannot tell (a web page): call it when the player asks for a paste, never at each step. A text field copies and pastes by itself (REQ-PLATFORM-011, ADR-0593)

## Write a render backend: run the shaders of the entries, draw the meshes and draw into a texture

- Module: `render-api` (tests: `test-support`)
- Types: `ShaderRegistry`, `EntryTriangles`, `TargetCommands`, `RenderCommand`, `RecordedMaterial`
- Example: *(no example: the backends of the engine)*
- Since: 11.0.0

For backend authors, not for games (ADR-0581 to ADR-0583): `ShaderRegistry.add(shader)` in `registerShader`; an entry whose `command.getShader()` runs, or whose `getMesh()` is not `null`, without line table, is drawn from `EntryTriangles.read(command, textureWidth, textureHeight)`: the triangles placed on the frame, their points of the picture and their colors, tint and opacity applied; `getValue(index)` and `getDetail()` give the material, `getMaterial()` a number to group the entries. `TargetCommands.check(commands, width, height)` first in `draw` and `drawOver`. The contract suite is `MaterialBackendContract` of the `render-api` test JAR

## Write a render backend: draw the shadows of the lights

- Module: `render-api` (tests: `test-support`)
- Types: `LightShadows`, `RenderStage`, `Occluder`
- Example: *(no example: the backends of the engine)*
- Since: 11.0.0

For backend authors, not for games (ADR-0603): keep one `LightShadows`; when `stage.getOccluderCount()` is not `0`, for each light `begin(stage, light, left, top, right, bottom)` with the pixels it may change, then while `next()`: the polygon `getPointX(i)`, `getPointY(i)` for `i` below `getPointCount()` holds every pixel the edge hides the light from, relative to the light, and `getHidden(x, y)` gives the part hidden, which a shader computes from `getStartX()` to `getEndY()` and `getSize()`; add the parts up, `1` at most, and multiply what the light adds by the rest. The contract suite is `ShadowBackendContract` (REQ-SPRITE-023)
