# ADR-0352 — Grim Hollow: a camera zoom with the mouse wheel and the plus and minus keys

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: project owner (the request of 2026-12-10 for a camera zoom in and out in Grim Hollow with the mouse wheel and the `+` and `-` keys, clamped between a lowest and a highest zoom left to the batch, the heads-up display and the other screen images not zoomed; the decision of 2026-12-10 that the zoom commands are customizable, the wheel and `+` and `-` being only the defaults of Grim Hollow); agent, under the delegation of the batch, for the details listed under "Assumptions"
- Related requirements: `REQ-DOC-001`; uses `REQ-SPRITE-018`, `REQ-IN-006`, `REQ-IN-009`, `REQ-IN-010`, `REQ-CAM-002` and `REQ-SAVE-006`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0183](0183-grim-hollow-the-hack-and-slash-showcase.md) decisions 9 and 11, [ADR-0188](0188-grim-hollow-options-ranged-weapons-random-hollow-and-living-scenery.md) decision 1 and [ADR-0193](0193-save-data-batch-4-showcase-games-keep-their-settings.md) decision 1, for the points named in "Decision"; builds on [ADR-0351](0351-zoomed-world-view-mouse-wheel-and-zoom-keys.md). Their bodies are not modified

## Context

ADR-0351 gave the renderers a zoomed world view (`Viewport.zoom`, the heads-up display after `resetViewport` at its own size), the mouse wheel (`PointerButton.WHEEL_UP` and `WHEEL_DOWN`) and the keys of `+` and `-` (`Key.EQUALS`, `MINUS`, `NUMPAD_ADD`, `NUMPAD_SUBTRACT`), and left the zoom commands to the games. The owner asked for the zoom in Grim Hollow, its commands customizable by the player. Until now the game drew its world at a fixed scale of 32 pixels a meter, 20 meters across the frame (ADR-0183 decision 11), from the pixel rectangle of the camera; its keys page held seven slots (ADR-0188 decision 1), kept in its settings file as `KEY_*` names (ADR-0193 decision 1).

## Decision

1. **Zoom steps.** Each zoom in multiplies the zoom of the camera by `1.25` (`Tuning.ZOOM_STEP`), each zoom out divides it, from the zoom the camera is going to (`Camera.getZoomTarget`), so that quick presses add up; the camera eases there over `0.15` s with its default curve (`Camera.zoomTo`, `DEFAULT_ZOOM_CURVE`), pivoting on the center of the view, which follows the soldier. The zoom range of the camera (`Camera.setZoomRange`) is `0.8` (`Tuning.ZOOM_MIN`, one step out, 25 meters across) to `1.953125` (`Tuning.ZOOM_MAX`, three steps in, 10.24 meters across, about 2). The zoom is asked only while the hunt runs: not in the menus, not in the pause, not while the inventory screen is open, not once the hunt is over. Each hunt starts at zoom 1; the zoom is not kept in the settings.
2. **Commands, customizable.** `Controls.ZOOM_IN` and `Controls.ZOOM_OUT` are two digital actions bound to two new slots of the keys of the hunt (`Settings.ZOOM_IN`, `Settings.ZOOM_OUT`; nine slots), `+` and `-` by default: `Key.EQUALS` (the main-row key that carries `+`) and `Key.MINUS`. Each also keeps, as a spare binding like the arrows, the right shift and the tabulation (ADR-0188 decision 1), a notch of the wheel (`WHEEL_UP` to zoom in, `WHEEL_DOWN` to zoom out) and the add or subtract key of the numeric keypad, dropped while a slot takes that code. The keys page lists `ZOOM IN` and `ZOOM OUT` after `BAG`, each waiting for a key like the other rows; these two rows also take a notch of the wheel (the first button pressed, `REQ-IN-006`), the other rows ignore it, as their actions are held and a notch is never held. Amends ADR-0188 decision 1 (the rows of the keys page) and ADR-0183 decision 9 (the controls).
3. **Kept between two runs.** The nine slots are written as names in the `keys` array of the settings file; a slot holding a notch is written `POINTER_WHEEL_UP` or `POINTER_WHEEL_DOWN`, and `SettingsReader.getKeys` takes these two names besides the `KEY_*` names. A file of seven keys, written before, no longer matches the nine slots: the keys fall back to their defaults with the warning of a member not offered. Amends ADR-0193 decision 1 (the keys an array of `KEY_*` names, seven slots for `hollow`).
4. **Names shown.** `KeySlots.label` names a notch by its definition-file name without `POINTER_` (`WHEEL UP`, `WHEEL DOWN`), `Key.EQUALS` `+`, `Key.MINUS` `-`, the keypad keys `NUMPAD +` and `NUMPAD -`, and the other keys as before. Key names stay in English in every language (ADR-0204 decision 2), with the characters of the font. The main page shows a third help line, `menu.zoom`, in the six languages, with the keys of the two slots as `{0}` and `{1}` (`ZOOM: MOUSE WHEEL OR + -`).
5. **World and screen.** The world is drawn under a viewport of the whole frame with the zoom of the frame (ADR-0351): the three tile layers, the props, the bodies, the loot, the fighters, the arrows, the effects and the particles (blood, smoke, embers, the splashes of the rain, the dust). Its entries are placed in pixels of the map (32 a meter) from the top-left corner of the view, the pixel rectangle of the camera divided by the zoom, so that the scroll moves by whole pixels of the map; the tile layers are drawn for the frame divided by the zoom, rounded up, and the props for that area, so that no tile or prop is missing at the edges when zoomed out. Then the viewport is reset and the rest is drawn at its own size: the weather (the gloom, the drops, the leaves and the lightning, a square laid over the frame whose scroll follows the ground in pixels of the frame), the heads-up display, the inventory screen, the virtual buttons, the red and orange flashes and the cursor. At zoom 1 the frame is drawn as before. Amends ADR-0183 decision 11 (a view of 20 m: 20 m at zoom 1, 25 m to 10.24 m with the zoom).
6. **The pointer.** The point of the world under the pointer is the center of the camera plus the offset of the pointer from the center of the frame divided by the scale of the camera, zoom included (`PlayScene.toWorldX`, `toWorldY`), as before; the sight over a monster reads the last frame drawn through the zoom (`Brush.toWorldX`, `toWorldY`). The distances at which a sound is heard stay those of zoom 1 (`Tuning.HEARD_X`, `HEARD_Y`).

## Assumptions

Values and details the request left open, taken by the batch; each is reversible in `Tuning` or the named class:

- The range: the orchestrator recommended `0.75` to `2.0` with steps of `1.25`; `0.75` and `2.0` are not powers of `1.25`, so a clamped end would leave a press that changes the zoom by a few percent and the way back would miss zoom 1 (`2.0 / 1.25 / 1.25 / 1.25 = 1.024`). The range is the powers of `1.25` nearest to those values inside them, `0.8` and `1.953125`, and the steps then return to zoom 1 exactly, where the tiles are drawn one pixel of the map per pixel of the frame.
- One code per slot (`KeySlots`): the menu shows one key per action, so `+` and `-` are the slot defaults and the wheel and the keypad keys are spares, not second slot defaults. The key was preferred as the slot because the key that carries `+` differs between keyboard layouts, while the wheel does not.
- The label `+` for `Key.EQUALS`, the key that types `+` with shift on the United States and French layouts.
- The weather stays at its own size: the rain that falls is a layer laid over the frame, not on the ground; the splashes of the rain on the ground are particles of the world and zoom with it. The splashes are emitted over the view of zoom 1 around the camera, so at the lowest zoom the edges of the frame have fewer splashes.
- The zoom is reset at each hunt and not saved: a zoom is a look at a moment of a hunt, not a setting.

## Options considered

### Option A: the world under a zoomed viewport, placed in pixels of the map (chosen)

The tiles, the sprites and the particles are drawn as at zoom 1, in pixels of the map, and the renderer scales them; the tiles meet at any zoom (ADR-0351), and the display is the usual `resetViewport`.

### Option B: the camera scale in every drawer

Each sprite and tile placed at the scale of the camera, zoom included: the tile map draws whole tiles of its own size and cannot follow, and the sprites would slide against the tiles at a zoom that is not a whole number.

### Option C: two slots per action, a key and a wheel

The wheel customizable as well as the key, four rows on the keys page: the page would pass its help line at the bottom of the frame, and a player sets the wheel to another use only rarely.

## Consequences

- Positive consequences: Grim Hollow shows the zoomed world view and the wheel of ADR-0351 in a game, its commands changed in the keys page like any key and kept between two runs; the display, the screens and the cursor keep their size.
- Costs / constraints: a settings file of seven keys resets the keys to their defaults once; the wheel and the keypad keys zoom as spares unless a slot takes them; touch play has no zoom (Android reads no wheel, ADR-0351 decision 10, and no pinch is offered).
- Impact on modules and APIs: `lionengine-showcase` only: `hollow` (`Controls`, `Settings`, `Tuning`, `Brush`, `View`, `Sky`, `PlayScene`, `MenuScene`, strings), and in the shared package `KeySlots.label` (new names), `KeySlots.isWheel` (new public helper) and `SettingsReader.getKeys` (the wheel names); the recording backend of `test-support` now records the zoom of a viewport (`RecordedCommand.getViewport`, `RecordedStage.viewport`), a gap left by ADR-0351.
- Impact on tests and documentation (including Android/DEX compatibility): `ZoomTest` (the steps and the clamps from the keys and the wheel, only while the hunt runs, the world zoomed and the screen not, the tiles covering the frame and the view inside the hollow at the lowest zoom, the pointer and the sight at the highest and the lowest zoom, the wheel captured by the zoom rows only, the names of the new codes), `ControlsTest`, `SettingsSaveTest`, `SettingsReaderTest` and `RecordingBackendTest`; `docs/engine-features.md`. No new API beyond those of ADR-0351, which are verified on Android.

## Validation

Owner request and decision of 2026-12-10, relayed to the batch by the orchestrator; the details listed under "Assumptions" are the agent's, reviewed in the pull request. The desktop game was run under Xvfb: a hunt at zoom 1, zoomed in to the highest zoom and out to the lowest with the keys and with the wheel (`xdotool click 4` and `5`), and the keys page.
