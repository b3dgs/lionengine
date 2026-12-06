# Feature: interface widgets (focus navigation, buttons, lists, sliders)

**Status: VALIDATED** (written on 2026-12-06 from rank 6 of the gap analysis, [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4; owner answers of 2026-12-06 to `OQ-211`: `1ok` to `11ok`, option A of each point; [ADR-0198](../decisions/0198-interface-widgets-in-a-ui-module.md) ACCEPTED, `REQ-UI-001` to `REQ-UI-006` VALIDATED). Every value this page marked "proposed" before the answers is decided (ADR-0198 decision 12).

- Owner: project owner
- Roadmap phase: before Phase 6, or driven by the first game's needs (the order suggested by the review report; [`../roadmap.md`](../roadmap.md))
- Affected modules: `ui` (new), `examples`; `showcase` in the optional last batch
- Requirements: `REQ-UI-001` to `REQ-UI-006`; keeps `REQ-PERF-001`, `REQ-DET-003`, `REQ-SPRITE-011`, `REQ-TEXT-001`
- Applicable ADRs: [`ADR-0171`](../decisions/0171-inventory-panel-interaction-and-tooltip.md) (the inventory interface: the game hands the pointer and the presses, decision 1; a general-purpose toolkit left to a new question, decision 10), [`ADR-0178`](../decisions/0178-inventory-ui-batch-2-pick-and-place-details.md) (the white pixel derived in the image cache), [`ADR-0111`](../decisions/0111-bitmap-font-and-key-capture.md) and [`ADR-0195`](../decisions/0195-proportional-text-bmfont-files-and-text-boxes.md) (the font and `TextAlign`), [`ADR-0035`](../decisions/0035-input-actions-devices-and-step-edges.md) (actions, press edges seen by one step, pointers in pixels of the frame), [`ADR-0021`](../decisions/0021-scene-world-viewport-and-object-model.md) and [`ADR-0031`](../decisions/0031-runtime-defaults-loop-calibration-inbox-scenes-platform-lifecycle.md) (scenes and overlays), [`ADR-0194`](../decisions/0194-tweens-timers-and-easing-in-core.md) (simulated seconds), [`ADR-0037`](../decisions/0037-package-tree-per-module-callbacks-and-canonical-names.md) (names and callbacks); [`ADR-0198`](../decisions/0198-interface-widgets-in-a-ui-module.md) (ACCEPTED, the answers to `OQ-211`); [`ADR-0200`](../decisions/0200-ui-widgets-batch-1-api-focus-repeat-and-drawing-details.md) (batch 1: the signatures and the details of focus, repeat and drawing); [`ADR-0197`](../decisions/0197-drawn-primitives-shapes-of-a-white-pixel.md) (the drawn primitives of platform-and-rendering batch 8, `Shapes` of `render-api`, merged on 2026-12-06 while batch 1 ran, for the plain fills from batch 2)
- Open questions involved: none open; `OQ-211` (points 1 to 11) resolved on 2026-12-06, option A of each point

## Objective

Give every game the menus it needs without writing them again: a title menu, option pages with on/off settings, choices and volume sliders, a list of save slots or resolutions, a pause menu over a level and a yes/no dialog, played with the keys, a gamepad, the mouse or a finger, the same game code on the desktop and on Android. Today the five showcase games each write their menus over two helpers of `lionengine-showcase`, not part of the engine: `MenuList` (one vertical list of rows, labels at the left, values at the right, `<` and `>` around the focused value, a hit test by row) and `MenuInput` (one `InputState`, edges and key capture). Each game repeats its own option type, page stack, opener focus, navigation chain and capture branch: about 1,000 lines across the five games (an estimate of this proposal). None repeats a held direction, two of the five have no gamepad binding in their menus, none has a slider or a pause menu, and the focus loops forever when every row of a page is inactive. The inventory interface (`inventory-ui`) handles a pointer only.

## Out of scope

Text input fields (rank 13 of the gap analysis: the input reads no typed text yet); a layout engine (flex boxes, anchors, automatic sizing to the text); a data file describing the pages (a later question when a game asks for it, point 10); scrolling by pixels, clipping and the mouse wheel (the input reads no wheel; a list scrolls by whole rows); animations of the widgets (a game drives a `Tween` on what it draws); sounds (the listener tells the game, which plays its own, point 7); tooltips beyond `inventory-ui`; drag and drop between widgets; right-to-left layouts; accessibility services (screen readers); key rebinding itself (the game captures the key, ADR-0111, and shows it as the value of a button); a cursor moved from cell to cell in the inventory screen (ADR-0171 decision 10 is not changed by this page).

## Expected behavior

"Point n" is point n of `OQ-211`, decision n of ADR-0198 ([`../open-questions.md`](../open-questions.md), section "Interface widgets"). Positions and sizes are whole pixels of the logical frame, origin top-left, Y downward (the unit of the pointer positions of `input-api`); time is in simulated seconds given to `update`.

### Module and input (points 1 and 2)

- **Module.** A new optional module `ui` (artifact `lionengine-ui`, root package `com.b3dgs.lionengine.ui`) on `graphics`, `render-api`, `resources` and `core`, declared by batch 1. It does not depend on `input-api`, `ecs`, `inventory-ui` nor any platform module.
- **Input of a step.** The game fills one reusable `UiInput` per update from its own actions and hands it to `UiScreen.update(input, seconds)`: the pointer position (`double`), whether it is inside the frame, whether the pointer hovers (`true` for a mouse, `false` for a finger: a finger is only seen while it touches), and the primary button pressed in this step, held, released in this step; the four directions held (`up`, `down`, `left`, `right`, from keys, a D-pad or a stick read as a direction by the game); `confirm` and `back` pressed in this step. A pressed edge comes from `InputState.wasPressed`, so a quick tap is seen by exactly one step (ADR-0035). The recipe of [`../game-development-guide.md`](../game-development-guide.md) (batch 5) shows the dozen lines that fill it from the game's bindings (keys, gamepad and the Android back key).

### Widgets (point 6)

- **Common state.** Every widget has an id (a non-empty `String` unique in its screen, given at creation), a rectangle (`x`, `y`, `width`, `height`, set by the game or by a page column, sizes at least `1`), a label (`CharSequence`, read at each frame and never copied, so a reused `StringBuilder` may change; empty allowed), an optional value text drawn at the right edge (a key name, a resolution), enabled (default `true`) and visible (default `true`). A disabled widget is drawn in the disabled look and is skipped by the focus; a hidden one is neither drawn nor focusable nor pressed.
- **`Label`.** Text only, never focusable.
- **`Button`.** Activated by `confirm` while focused, or by the pointer (point 4). A button may open a page (point 8).
- **`Toggle`.** A boolean (default `false`): `confirm`, `left`, `right` or a pointer activation flips it.
- **`Choice`.** One of `n` value texts (`n` at least `1`, index default `0`): `right` and `confirm` go to the next, `left` to the previous, wrapping at both ends; a pointer activation goes to the next. The value text is the current one.
- **`Slider`.** An `int` value in `[min, max]` (`min < max`) with a step (at least `1`, default `1`); `left` and `right` change it by one step, clamped (no wrap). By the pointer, a press on the slider sets the value at the pointer and it follows while the button is held: `value = min + round((px - trackX) / trackWidth * (max - min) / step) * step` (rounded half up), clamped. The track runs from the middle of the widget, `x + floorDiv(width, 2)`, to the left of the value column (the width of the value text of `max` plus the padding, at the right edge); a slider whose track would be narrower than 1 pixel is refused when it is placed. The value text is the number, written without allocation.
- **`ListBox`.** Rows of a fixed height given by a `ListRows` source of the game (`size()`, `get(index, builder)` writing the row text into a builder the list owns, so nothing is allocated); the number of visible rows is `floor(height / rowHeight)`; one selected row (`-1` when the source is empty). While the list has the focus, `up` and `down` move the selection without wrapping, and leave the list to the previous or next widget at its ends; `confirm` activates the selected row. The first visible row follows the selection so that it stays visible. By the pointer, a press then a release on one row selects and activates it; a move of more than the drag distance (4 pixels) with the button held scrolls by whole rows (one row per `rowHeight` pixels moved) and activates nothing. Scrolling is by whole rows only, so nothing is clipped.

### Pages and focus (points 3 and 8)

- **Page.** A `Page` holds widgets in order and an axis, `VERTICAL` (default) or `HORIZONTAL`, and a wrap flag (default `true`). `column(x, y, width, rowHeight, spacing)` places its widgets one under the other; `row(...)` places them side by side; or the game sets each rectangle.
- **Focus.** One focused widget per page, the first focusable one when the page is first shown, none when the page has no focusable widget (a direction then does nothing; nothing loops). A widget made disabled or hidden while focused passes the focus to the next focusable one in the order of the page, or none. A direction along the axis moves to the previous or next focusable widget in the order of the page, wrapping when the wrap flag is on and stopping otherwise. A direction across the axis goes to the focused widget (a `Slider`, `Toggle` or `Choice` changes its value; a `Button` ignores it). A link set by the game (`link(widget, direction, target)`) overrides both for that widget and direction, for grids and dialogs.
- **Repeat (point 5).** A direction held repeats: the first move on the step where it is first held, then one after 0.4 s and one every 0.1 s while it stays held (the default values, set per screen; seconds summed from `update`, so a paused overlay menu still counts the steps the game gives it). Two directions held at once: the last one pressed wins.
- **Stack.** A `UiScreen` holds a stack of pages: a `Button` given a page opens it on top (`confirm` or a pointer activation), `back` closes the top page and gives the focus back to the widget that opened it; `back` on the only page tells the listener (`back(page)`), so that the game resumes, quits or asks a dialog. The page under the top one is neither drawn nor updated (a dialog over a page is a page drawn by the game over the other, or a second screen).

### Pointer and touch (point 4)

- **Press and release.** A primary press on an enabled, visible widget captures it: the widget is drawn pressed while the pointer stays over it and the button is held; the release over the same widget activates it; a release elsewhere activates nothing (sliding off cancels). A `Slider` and a `ListBox` take the moves while captured, as above. The press also gives the widget the focus.
- **Hover.** When the input says the pointer hovers (a mouse), the focus follows the pointer over focusable widgets; a finger moves the focus only by its presses.
- **Focus shown.** The focus is drawn after a direction, `confirm` or a hover, and hidden after a press without hover (a finger) until the next direction, so that a touch menu shows no highlight left behind.
- **Return.** `update` returns `true` when the pointer is over a visible widget of the top page or a widget is captured, so that the game ignores that press for its world (the rule of `InventoryUi.update`).

### Look (point 9)

- **Theme.** A `UiTheme`, immutable after creation: the font and its scale, the text color of each state (`NORMAL`, `FOCUSED`, `PRESSED`, `DISABLED`), the fill color of each state (`0` for none), the padding (2 pixels), the slider track and knob colors and knob width, the list selection color, and the value markers: when on, `<` and `>` drawn on each side of the value text of the focused value widget, 5 pixels times the scale away from it, in a color of their own (the look of the showcase menus; off by default). Defaults: text `#FFFFFFFF`, `#FFFFFF00`, `#FFFFC000`, `#FF808080`; fills none, `#40FFFFFF`, `#60FFFFFF`, none.
- **Images (batch 5).** Optionally, per state, an image drawn as a nine-slice (an image key and four border widths in pixels: the corners drawn at their size, the edges and the center scaled), acquired from the `ImageCache` when the theme is bound to a screen and released at `close()`.
- **Drawing.** `render(commands, layer)` draws the top page: each visible widget's fill or image, then its label at the left of its padded rectangle, vertically centered on the font's line height, and its value text at the right; a slider draws its track and its knob; a list draws its visible rows and the selection. The plain fills are drawn with `Shapes` of `render-api` (the drawn primitives of platform-and-rendering batch 8, pull request #1145) when it is merged before the batch; otherwise with one white pixel derived in the image cache, as `inventory-ui` does (ADR-0178), replaced by `Shapes` in the first batch after its merge (ADR-0198 decision 9). Everything goes to `layer` and `layer + 1` (text above fills). Nothing is allocated per update or frame (`REQ-PERF-001`).

### Events (point 7)

`UiListener`, one per screen, called during `update` on the runtime thread: `focused(widget)` (to play a move sound), `activated(widget)` (a button, a list row: `ListBox.getSelected()`), `changed(widget)` (a toggle, a choice, a slider; once per change, not once per frame of a drag that does not change the value), `back(page)`. Widgets are told apart by their id or by reference.

### Refusals

`IllegalArgumentException`, nothing changed: a `null` argument, an empty or duplicate id, a size below `1`, `min >= max` or a step below `1`, a choice without value, a link to a widget of another page, a page given twice to the stack, a position or a time that is not finite or a negative time. `IllegalStateException`: a call after `close()`.

## Envisaged APIs / contracts

Package `com.b3dgs.lionengine.ui` (point 1). Names as listed; signatures and Javadoc are written by each batch under [`../conventions.md`](../conventions.md) and reviewed in its pull request.

| Type | Role | Batch |
|---|---|---|
| `UiInput` | the input of a step, filled by the game | 1 (pointer fields used from 2) |
| `Widget`, `Label`, `Button` | common state, text, activation | 1 |
| `Page`, `Direction` | widgets in order, axis, wrap, links, column and row | 1 |
| `UiScreen`, `UiListener` | page stack, focus, repeat, update, render, close | 1 |
| `UiTheme`, `WidgetState` | colors, font, padding; nine-slice images in 5 | 1 |
| `Toggle`, `Choice`, `Slider` | value widgets | 3 |
| `ListBox`, `ListRows` | scrolling list | 4 |

## Batches (order)

`OQ-211` is answered and ADR-0198 is ACCEPTED (2026-12-06); batch 1 is done (2026-12-06, ADR-0200), batch 2 is next. Each batch reads this page (the sections named), the ADR and the files listed; its report ends with the prompt of the next one.

1. **The module and menus played with keys and gamepads** (`REQ-UI-001`, `REQ-UI-002`, `REQ-UI-003`; `REQ-UI-005` for `Label` and `Button`; `REQ-UI-006` for the colors). Declares `ui` as `inventory-ui` batch 1 did (POM, `module-info`, `modules.md`, `check-modules.py`), then `UiInput`, `Widget`, `Label`, `Button`, `Page`, `Direction`, `UiScreen`, `UiListener`, `UiTheme` with plain fills and the font. Depends on: nothing (ADR-0198 accepted); platform-and-rendering batch 8 (pull request #1145) preferred, for `Shapes`. Read: "Module and input", "Widgets" (common state, `Label`, `Button`), "Pages and focus", "Look" (theme, drawing), "Events", "Refusals"; ADR-0198; ADR-0171 decisions 1 and 7; `render-api` `Shapes` and its ADR if merged, else ADR-0178 (the white pixel); `inventory-ui` `InventoryUi`, `UiStyle`, `PanelImages` and their tests; `graphics/BitmapFont`; `test-support` `RecordingBackend`; `examples/inventory/InventoryUiExample`. Acceptance: `UiScreenTest` (focus order, wrap on and off, links, repeat at 0.4 s then every 0.1 s over a split of the steps, the last direction pressed winning, a disabled and a hidden widget skipped, the page stack with the focus given back, `back` on the root page), `UiScreenRenderTest` (recorded commands of a three-button page: fills, labels, the focused look), an allocation test of 1,000 updates and frames; `MenuExample` runs a scripted title menu headless. Model Opus, effort `xhigh` (first public API of a module, resource ownership).
2. **Pointer and touch** (`REQ-UI-004`). Press, capture, release, sliding off, hover, the focus shown rule, the returned flag; the plain fills drawn with `Shapes` in place of the white pixel of batch 1 (ADR-0198 decision 9, ADR-0200 decision 11: where the screen takes its `TextureStore` from is asked first). Depends on: batch 1. Read: "Pointer and touch"; ADR-0178 (the pointer rules of the inventory); ADR-0200; ADR-0197 and `render-api` `Shapes`; `UiScreen` and its tests; `examples/input/InputExample` (pointer and press edges). Acceptance: one test per rule of "Pointer and touch" with a mouse (hover) and a finger (no hover), the returned flag, no allocation. Model Opus, effort `high`.
3. **Value widgets** (`REQ-UI-005`). `Toggle`, `Choice`, `Slider` with keys, repeat and the pointer, and the value text without allocation. Depends on: batch 2. Read: "Widgets" (`Toggle`, `Choice`, `Slider`), "Events"; `UiScreen`, `Button` and their tests. Acceptance: the slider formula at both ends, the middle and a step of 5, clamping, the wrap of a choice, one `changed` per change during a drag, a volume slider of `MixerGroupExample` style driven in `ValueWidgetsExample`; no allocation. Model Opus, effort `high`.
4. **The list** (`REQ-UI-005`). `ListBox`, `ListRows`, selection, scroll, drag. Depends on: batch 2. Read: "Widgets" (`ListBox`); `UiScreen` and its tests. Acceptance: selection and scroll at both ends, leaving the list at its ends, an empty source, a tap activating a row, a drag of 4 and 5 pixels (no scroll, then scroll), whole-row scrolling; `ListExample` (save slots); no allocation. Model Opus, effort `high`.
5. **Images and the demonstrator** (`REQ-UI-006`). Nine-slice images per state in `UiTheme`, their acquisition and release; `MenuDesktop`, a desktop demonstrator (title menu, options page with every widget, a list, a pause dialog) with images generated for it and their provenance records, and the recipe "menus" of [`../game-development-guide.md`](../game-development-guide.md) with the filling of `UiInput` from bindings (keys, gamepad, Android back key). Depends on: batches 3 and 4. Read: "Look"; ADR-0179 (generated images, the desktop demonstrator); `examples/inventory/InventoryDesktop` and its test; `scripts/check-provenance.py` usage in [`../implementation-guide.md`](../implementation-guide.md). Acceptance: recorded nine-slice commands (corners at size, edges and center scaled) at sizes equal to and larger than the image, images released at `close()`; `MenuDesktopTest` plays it headless and opens its window under `xvfb-run` with a screen capture. Model Opus, effort `high`.
6. **The showcase games on `ui`** (optional, point 11, `showcase`). The menus and option pages of the five games (`rally`, `reef`, `meadow`, `hollow`, `nebula` `MenuScene` with their `Option`, `MenuOption`, `MenuEntry` and `Page` types) move to `ui`, `MenuList` is removed and `MenuInput` keeps only the key capture; each game keeps its look through its theme (white focused text, value markers) and gains the repeat of a held direction and gamepad bindings in its menus (Fox Hop and Grim Hollow have none today); an option hidden on a platform (`available`) is a hidden widget, a dimmed one (`active`) a disabled widget; the volumes stay `Choice` values `0` to `10` that wrap unless the owner prefers clamped sliders. One pull request per game if the diff is large. Depends on: batch 5. Read: `MenuList`, `MenuInput`, `KeySlots`, `GameText` and one `MenuScene`; the tests `meadow/CrtMenuTest`, `rally/GamepadGameTest`, `rally/ControlsTest`, `hollow/GameTest`. Acceptance: those tests pass with their scripted inputs (adapted only where a press becomes a press and a release), the launch tests unchanged. Model Sonnet, effort `high` (no new API, five games).

## Lifecycle and concurrency

A screen owns the white pixel and the theme images it acquired until `close()`, called by the scene that created it (twice is harmless); widgets and pages own nothing. Runtime thread only (`ThreadConfinement`, ADR-0018); the listener is called inside `update`.

## Units and Android/DEX compatibility

Pixels of the logical frame (`int` for rectangles, `double` for the pointer), seconds (`double`), colors packed `0xAARRGGBB`. Shared code at the Java 21 level, API 26, checked by the Android verification job; no new Java API beyond `java.lang` and `java.util`, no new dependency. On Android a finger is pointer 0 without hover, and the back key is bound by the game to `back` ([`input.md`](input.md)).

## Dependencies

`graphics`, `render-api`, `resources`, `core`; `test-support` and the `core` test JAR in test scope. Forbidden: `input-api` and every input adapter (point 2), `ecs`, `inventory-ui`, any platform or frontend module. `examples` and `showcase` depend on it.

## Tests

- Unit tests: those named in the batches, on the recording backend, with scripted `UiInput` values.
- Contract tests: none (one implementation).
- Integration tests: the examples run by the build; `MenuDesktopTest` through the game loop on the headless platform.
- Platform/performance tests: allocation tests of updates and frames; the desktop window of the demonstrator under the `platform` tag.

## State

Proposal written on 2026-12-06 and decided the same day (`OQ-211`, ADR-0198). Each batch records here what it delivered, with its date, ADR and the gaps it found.

- Batch 1, the module and menus played with keys and gamepads (2026-12-06, [ADR-0200](../decisions/0200-ui-widgets-batch-1-api-focus-repeat-and-drawing-details.md)): the module `ui` is declared (on `graphics`, `render-api`, `resources` and `core`; no `module-info`, the repository has none) with `UiInput` (its pointer fields read from batch 2), `Widget`, `Label`, `Button`, `Page`, `Direction`, `UiScreen`, `UiListener`, `UiTheme` and `WidgetState`. A page is created for one screen and refuses an id already used in it; the focus moves along the axis of the page with wrap on or off, along links, and skips disabled and hidden widgets; a held direction repeats at 0.4 s then every 0.1 s, counted by time; a button opens its page, `back` closes it and gives the focus back to the opener, `back` on the only page goes to the listener; `render` draws the fills of the top page on its layer and the labels and value texts on the layer above. `UiScreenTest`, `UiScreenRenderTest` (with no allocation per update and frame, 1 KiB over 1,000 steps, its measured values in [`../testing.md`](../testing.md)), `PageTest`, `WidgetTest`, `UiThemeTest`, `UiInputTest`; `MenuExample` plays a title menu with an options page headless. The plain fills use a white pixel derived in the image cache, as `inventory-ui` does (ADR-0178): `Shapes` (pull request #1145) was still open when the batch started and was merged while it ran, so batch 2 draws them with `Shapes`. Gaps this page leaves open, decided in ADR-0200: the listener methods and `setListener` (owner answer), pages created for a screen with ids checked at `add` and `closePage()` (owner answer), several repeat instants in one step and the release of the last direction pressed (owner answer), the focus reset at each opening and `onFocused` for moves only (owner answer), the order of an update, the drawn positions of the texts, a fill color of `0` drawing nothing, the immutable theme with `with` methods, the defaults of a widget, the placement of hidden widgets, the repeat times refused unless finite and positive, and the use after `close()`.

## Acceptance criteria

Per batch; batch 1 (`REQ-UI-001` to `REQ-UI-003`; `REQ-UI-005` and `REQ-UI-006` in part) is checked here, batches 2 to 6 are open.

- [ ] Requirements covered (batch 1: `REQ-UI-001` to `REQ-UI-003` for keys and gamepads; `REQ-UI-004` to `REQ-UI-006` need batches 2 to 5).
- [ ] API reviewed in the pull request (batch 1: the pull request of ADR-0200).
- [x] Automated tests added and passing (batch 1).
- [x] Complete Javadoc (batch 1).
- [x] Headless example, `api-index.md` entry, traceability matrix, `docs/features/README.md` and `docs/engine-features.md` (capability bullets and state) updated (batch 1: `MenuExample`).
- [x] No forbidden coupling (batch 1: `check-modules.py`).
- [ ] Android/DEX compatibility verified (batch 1 uses only `ArrayList`, `HashSet`, `Collections.unmodifiableList`, `Arrays.copyOf`, `Math.floor`, `Math.floorDiv`, `Math.floorMod` and `Double.isFinite`, API 1 to 24; its shared sources are compiled and linted by the `android` job of the pull request).
