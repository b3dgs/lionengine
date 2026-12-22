# ADR-0467 — Widgets a game can extend, the input adapter of `ui`, levels at an offset

- Status: ACCEPTED
- Date: 2026-12-22
- Decision makers: owner (the review request of 2026-12-22, which leaves each change to this run: a full review of the engine with the refactors worth their cost, breaking changes allowed before the release) and agent (every decision below), reviewed in the pull request
- Related requirements: changed: `REQ-UI-001`, `REQ-UI-003`, `REQ-UI-004`, `REQ-UI-005`, `REQ-UI-006`, `REQ-UI-007`, `REQ-INV-009`, `REQ-INV-013`, `REQ-DEBUG-001`; kept: `REQ-UI-002`, `REQ-UI-008`, `REQ-DEBUG-003`, `REQ-DEBUG-005`, `REQ-EDIT-014`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0198](0198-interface-widgets-in-a-ui-module.md) decisions 1, 6 and 8 (no input module, the closed set of widgets, the top page drawn alone), [ADR-0201](0201-ui-widgets-batch-1-api-focus-repeat-and-drawing-details.md) decision 4 (`closePage` refused on the only page), [ADR-0203](0203-ui-widgets-batch-2-pointer-capture-hover-and-shapes.md) decision 4 (the pointer read inside the frame only), [ADR-0207](0207-ui-widgets-batch-3-value-widgets.md) decisions 1 and 7 (the values of a `Choice`, the press on the label of a slider), [ADR-0222](0222-ui-widgets-batch-5-nine-slice-images-and-menu-demonstrator.md) decision 2 (`withoutImage`), [ADR-0276](0276-ui-widgets-batch-7-image-buttons-tooltips-and-shortcut-keys.md) decisions 2, 4 and 10 (four shortcut codes, the fifth refused, `withoutTooltipImage`, the icons acquired by the first drawing), [ADR-0225](0225-ui-widgets-batch-6-showcase-games-on-ui.md) decisions 3 and 4 (`MenuActions`, `MenuSteps`), [ADR-0180](0180-inventory-filter-query-and-refused-exchange.md) decision 2 (the exchange in two changes), [ADR-0215](0215-debug-overlay-module.md) decision 6 (the lines of the overlay), [ADR-0153](0153-showcase-on-the-game-wiring-and-the-loop-hook.md) decision 1 (the three methods of `LoopHook`), [ADR-0428](0428-projectiles-entries-checkpoints-and-exits-of-a-level.md) decision 8 and [ADR-0431](0431-debug-drawing-of-the-tile-collision-and-the-level-markers.md) decision 3 (the origin of the level is the origin of the world), and [ADR-0443](0443-the-next-level-preloaded-and-changed-in-one-step.md) decision 4 (the objects built before the maps are placed); completes [ADR-0174](0174-inventory-batch-2-catalog-file-and-descriptions-details.md) decision 6 without changing it

## Context

The review of 2026-12-22 found the interface modules sound inside and weak at the edge with the game:

- a tap activated nothing on a touch screen unless the game knew that a lifted finger is outside the frame at the step of its release (KIT-1); a tap on the word of a slider set it to its minimum (KIT-9); a fifth key in one step ended the game (KIT-14);
- the filling of `UiInput` was written four times (KIT-8, USE-7), and an option menu fought the module with three workarounds (USE-8, KIT-16);
- a game could not add a widget (KIT-4), nor close its last page, frame a page or draw a dialog over a page (KIT-5);
- `InventoryUi` could lose the held item when a listener filled the freed cells (KIT-10), and an item catalog could not be shown in the language of the player without rewriting its describer (KIT-11);
- a level placed at an offset by `LevelChange` was not followed by `LevelProgress` nor `LevelMarkersDrawing` (KIT-3).

## Decision

### Input

1. **`ui` depends on `input-api`, for the adapter `UiActions` only.** `UiActions(up, down, left, right, confirm, back, click)` names the actions of the game, `null` for one that is not heard; `fill(state, input, hover)` writes a whole `UiInput` from an advanced `InputState`: a direction held or pressed in the step, the press edges of `confirm` and `back`, pointer `0` with the edges of its button. It clears the shortcut codes and the scroll, which a game adds after it. `UiActions.pointer(click)` is a screen driven by the pointer alone. `UiInput` stays the contract of `UiScreen`: no other type of the module sees an input state.
2. **The screen, not the game, handles a lifted finger.** At the step of a release, the widget is read under the last position of the pointer, even outside the frame, when the screen holds the press or gets the press and the release in that step. The game gives the input as it is.
3. **A press on the label of a slider, more than half a knob left of the track, only focuses it** until its release. The control of a slider or of a stepper acts at the press, before the delay of a tooltip.
4. **At most 8 shortcut codes in a step** (`UiInput.MAX_SHORTCUTS`); `addShortcut` ignores one past the maximum and answers `false`, since the number of keys pressed is up to the player.
5. **The mouse wheel**: `UiInput.setScroll(rows)` scrolls the enabled `ListBox` under the pointer. It counts rows, so the game chooses the rows of a notch. `ListBox.setScrollBar(true)` draws a bar while rows are hidden; **it is off by default**, so no existing list changes its look.

### Widgets

6. **Each widget draws itself on a `WidgetCanvas`** (fill, text, icon, the theme, the layer); the switch over the widget types is gone.
7. **A game adds a widget by extending `CustomWidget`**: `canFocus`, `onActivate`, `onShift`, `onDrag`, `prepare` and `draw`, all optional, called by the screen only; `tellActivated` and `tellChanged` tell the listener. The widgets of the module stay final and the constructor of `Widget` stays package-private.
8. **`Choice` over a source**: `ChoiceValues` gives the values at each use, as `ListRows` for a list. A game that steps the value itself answers `UNCOUNTED` and hears `UiListener.onStepped(widget, direction)`, which calls `onChanged` by default.
9. **Icons are acquired when their page opens**; if one fails, the page stays closed and `UiScreen.open` throws. An icon set later is still acquired by its first drawing.

### Pages

10. **`closePage()` closes the only page too**, `closePages()` goes back to the first. `Page.clear()` removes the widgets and frees their ids and codes, refused while the page is in the stack.
11. **`Page.setFrame(x, y, width, height)`** draws a frame under the widgets, in the color or the image of the theme (`withFrameColor`, `withFrameImage`); **its default color is the one of the tooltip**. The pointer over it belongs to the interface.
12. **`Page.setOverlay(true)`** draws the page under it first; the overlay is **two layers above**, since a page takes two layers (fills, then texts). Only the top page is updated.
13. **`Page.setFocus(widget)`** chooses the option a menu starts on, **`Widget.setGapBefore(pixels)`** separates two groups, and **`Page.layout()`** places the page again after a widget was shown, hidden or added.
14. **`UiTheme.withoutImage` and `withoutTooltipImage` are removed**: a theme is immutable, and the theme before the image is the one without it.

### Inventory

15. **`Inventory.exchange(held, column, row)`** places an item and takes out the one its cells hold, in one change: the listeners are told once it is complete. It returns what the caller holds afterwards, as `Equipment.equip`. `InventoryUi` uses it.
16. **`ItemTexts`** gives the texts of the default describer: `getName`, `getLabel`, `getValue`, `getLine(label, value)` and `getDescription`, each defaulting to the catalog; `ItemDescriber.createDefault(catalog, texts)` keeps the order and the colors. `getLine` is there because the punctuation belongs to the language: French writes `LABEL : VALUE`.

### Composition and debug

17. **`new LevelProgress(level, entry, offset)`** takes the `LevelOffset` given to `LevelChange.change`; its areas and its restart point are in the world. **`new LevelMarkersDrawing(level, offsetX, offsetY, shapes, font)`** takes two `double`, because `debug` does not depend on `composition`, where `LevelOffset` lives.
18. **`LevelChange.change` places the maps, then builds the objects**, so an object that queries its map at its creation finds it in place; the maps go back to the origin when the builder refuses the level.
19. **`LoopHook.afterStep()`** runs at the end of each step, after the scenes, and **`GameWiring.stop()`** asks the loop to stop.
20. **`DebugOverlay.addLine(DebugLine)`** draws a line of the game under the statistics, above the graph. `STAT_LINES` is private. `LogConsole` calls the next sink outside its lock, so a sink shared by threads must accept concurrent calls.

## Options considered

- **The adapter in `composition`, or in a module of its own.** Rejected: a game with a menu alone would take `ecs`, `traits`, `tilemap` and `level`, or a module for one class. `input-api` is headless and brings only `core` and `resources`, which `ui` has.
- **`UiScreen` reading an `InputState` in place of `UiInput`.** Still rejected, as in [ADR-0198](0198-interface-widgets-in-a-ui-module.md): a game may drive its menus from anything.
- **The level always placed at the origin, the kept objects and the camera moved instead.** Not chosen: it changes what `LevelChange` returns and every game that uses it. The offset given to the two readers costs one argument.
- **The three workarounds of the showcase kept beside the corrections.** Rejected: `MenuActions`, `MenuSteps` and their tests are deleted.

## Consequences

- **Positive consequences:** a menu needs no knowledge of the touch rules; an option menu, a dialog and a new widget need no engine change; one describer for the six languages of a game.
- **Costs / constraints:** a menu on `ui` brings `input-api`. `WidgetCanvas` and `CustomWidget` fix how a widget is drawn. A screen takes more layers when it shows overlays.
- **Impact on modules and APIs:** `ui` (the dependency), `inventory`, `inventory-ui` (no signature), `composition`, `debug`, `edit-live`, the examples and the showcase follow. A game breaks at compile time only if it calls a removed member.
- **Impact on tests and documentation (including Android/DEX compatibility):** `UiScreenTest.testFingerLifted`, `ValueWidgetsTest.testSliderPressOnLabel`, `InventoryUiTest.testExchangeListenerFills`, `UiInputTest.testShortcuts` and `LevelChangeTest.testMapsPlacedFirst` failed before the corrections; new: `UiActionsTest`, `CustomWidgetTest`, `PageFrameTest`, `CustomWidgetExampleTest`. No JDK API is added.

## Validation

Decided under the review request of the owner of 2026-12-22, accepted by the owner the same day (his answer in the session to the list of the decision records of the review: "mark all ACCEPTED") and reviewed in its pull request. Not done: one API shape for the four world drawings of `debug` (KIT-13, `OQ-302`). Open questions: `OQ-296` (`inventory-ui` on `ui`), `OQ-297` (`WorldScene` and a level of several maps), `OQ-298` (an inventory saved), `OQ-299` (`ResourceKey` in the inventory), `OQ-300` (packages of `composition`) and `OQ-301` (an action given to a button). No example uses the wheel, an overlay page, `ItemTexts`, `Inventory.exchange` or a line of the overlay: their unit tests do. Not checked in this batch: the Android build and a device.
