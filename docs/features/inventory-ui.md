# Feature: inventory interface (module `inventory-ui`)

**Status: VALIDATED** (owner answers of 2026-12-04 to `OQ-203`, the recommended option of each point; [ADR-0171](../decisions/0171-inventory-panel-interaction-and-tooltip.md))

- Owner: project owner
- Roadmap phase: Phase 5 (optional module)
- Affected modules: `inventory-ui` (new), `examples`
- Requirements: `REQ-INV-011` to `REQ-INV-015`
- Applicable ADRs: [`ADR-0171`](../decisions/0171-inventory-panel-interaction-and-tooltip.md) (ACCEPTED), [`ADR-0177`](../decisions/0177-inventory-ui-batch-1-panels-and-drawing-details.md), [`ADR-0178`](../decisions/0178-inventory-ui-batch-2-pick-and-place-details.md) and [`ADR-0179`](../decisions/0179-inventory-ui-batch-3-tooltip-and-demonstrator-details.md) (batch details, ACCEPTED), [`ADR-0170`](../decisions/0170-inventory-model-in-a-headless-module.md) (ACCEPTED, the model), [`ADR-0111`](../decisions/0111-bitmap-font-and-key-capture.md) (bitmap font), [`ADR-0142`](../decisions/0142-screen-flash-and-fade-in-graphics.md) (plain color from a white pixel), [`ADR-0035`](../decisions/0035-input-actions-devices-and-step-edges.md) (pointer positions), [`ADR-0019`](../decisions/0019-loading-resource-policy-and-memory.md), [`ADR-0032`](../decisions/0032-definition-files-registry-ids-resource-providers-dependency-policy.md)
- Open questions involved: `OQ-205` (a query of the filter of an inventory, opened by batch 2, resolved on 2026-12-04 by [ADR-0180](../decisions/0180-inventory-filter-query-and-refused-exchange.md), option A); `OQ-203` (points 1 and 2) resolved on 2026-12-04, option A of each point

## Objective

Show the inventories of [`inventory.md`](inventory.md) and let the player handle them with a pointer: a panel with a background and clickable areas, items picked and placed, exchanged, stacked, equipped, thrown away, a sort button, a colored description under the pointer; opened by a shortcut, by a button, or always visible, as the game decides.

## Out of scope

Dragging with the button held; a cursor moved from cell to cell by a gamepad or the keys; animations, sounds, scrolling, text wrapping; a general-purpose interface toolkit (ADR-0171 decision 10). What a button or a used item does is the game's code.

## Expected behavior

Every rule below is a decision of ADR-0171 (number in brackets), accepted with the owner's answers to `OQ-203`. Positions and sizes are in pixels of the logical frame, origin top-left, Y downward [2].

- **Layout [3].** `PanelLayout`, immutable: `width`, `height`, optional `background` (`ResourceKey`), and areas with unique ids, rectangles relative to the panel's top-left: grid areas (`id`, `x`, `y`, `cellWidth`, `cellHeight`, optional `cell`, a `ResourceKey`), slot areas (`id`, `x`, `y`, `width`, `height`), button areas (`id`, `x`, `y`, `width`, `height`). File: `"format": "lionengine.panel"`, `"version": 1`, members `width`, `height`, `background`, `grids`, `slots`, `buttons`, and `comment` at every level; any other member, a duplicate id, a size below 1 or an area outside the panel is refused with file, line and field. A grid area has no column or row count: it takes them from its inventory.
- **Panel [4].** `InventoryPanel`: a layout, a position, `bind(gridId, inventory)`, `bind(equipment)` (slot ids are the slot area ids; an area without a slot of that name is refused), visible or hidden (visible when created). A bound grid that does not fit in the panel is refused. Hidden: draws nothing, takes no press. Images are loaded at creation and released by `close()`.
- **Screen [5].** `InventoryUi`: panels in drawing order, the held item, the tooltip, a style, a listener, a describer (the default one of the catalog unless the game gives its own). `update(input, splitHeld)` once per update step, with the `UiInput` of `ui` (pointer, primary and secondary press, ADR-0477); returns `true` when the pointer is over a visible panel or an item is held. The topmost visible panel under the pointer takes the press.
- **Pick and place [6].** As listed in ADR-0171 decision 6, restated for the tests:

  | Held | Press | Under the pointer | Result |
  |---|---|---|---|
  | nothing | primary | an item | picked (half of a stack, rounded up, with the split flag) |
  | nothing | primary | a button area | listener: button pressed (panel, id) |
  | nothing | secondary | an item | listener: item used |
  | an item | primary | free cells of a grid | placed |
  | an item | primary | one stack of the same definition | poured; the rest stays held |
  | an item | primary | one other item | exchanged when the filter of the inventory accepts the held definition (`Inventory.accepts`), refused otherwise; one change of the inventory (`Inventory.exchange`, ADR-0467) |
  | an item | primary | two items or more, outside the grid, refused by the model | nothing |
  | an item | primary | a slot area that accepts it | equipped; the replaced item becomes held |
  | an item | primary | outside every visible panel | listener asked to take it; kept held if it declines |

  The aimed rectangle is the one of the held item's size centered on the pointer, snapped to cells. `cancel()` returns the held item to its origin, else anywhere in its origin inventory, else keeps it and returns `false`; an update with an item held and no visible panel cancels.
- **Drawing [7].** Per visible panel, in order: background, cell images, item icons (scaled to their cells), stack counts above 1 at the bottom-right, equipped items centered in their slot areas; then the highlight of the aimed rectangle while holding (accept color or refuse color), the held item under the pointer, the tooltip. Layers start at a base layer the game sets. `InventoryStyle` (ADR-0477): accept color `#6000FF00`, refuse color `#60FF0000`, and a `UiTheme` for the font, its scale 1, the padding of the tooltip and its color, `#E0181818` by default. No allocation per frame.
- **Tooltip [8].** Nothing held and an item under the pointer: its description lines, one per row in their colors, on a plain background beside the pointer, moved to stay inside the frame. Recomputed only when the item or its content changes. Inspect mode (off by default): a primary press on an item shows its description until the next press, and picks nothing.
- **Listener [9].** `InventoryUiListener`: button pressed, item used, item offered outside (returns whether the game took it); called during `update`.

### Demonstrator

`InventoryDesktop` (batch 3): the reference content of [`inventory.md`](inventory.md) in a 320 by 180 frame. A heads-up panel with one button opens and closes the backpack panel, as does the key `I`; the backpack panel has the 10 by 4 grid, the three equipment slots, and the buttons `sort` and `close`; using the belt pouch opens its 4 by 2 panel beside the backpack; an item pressed outside the panels is thrown away (removed, and counted on the screen). Its scene is headless and tested with scripted pointer presses.

## Envisaged APIs / contracts

Package `com.b3dgs.lionengine.inventory.ui`. Names proposed; signatures and Javadoc are written by each batch and reviewed in its pull request.

| Type | Role | Batch |
|---|---|---|
| `PanelLayout`, `PanelLayoutLoader` | areas of a panel; `FORMAT`, `VERSION`; built in code, read from a parsed file, loaded by key | 1 |
| `InventoryPanel` | a layout on the frame with its inventories and equipment; drawing | 1 |
| `InventoryStyle` | the theme of `ui` and the two highlight colors (`UiStyle` until ADR-0477) | 1 |
| `InventoryUi` | panels, held item, update, drawing order | 2 (tooltip: 3) |
| `GridArea`, `PanelArea` | the areas of a layout | 1 |
| `InventoryUiListener` | buttons, used items, items offered outside | 2 |

## Batches (order)

`OQ-203` is answered and ADR-0171 is ACCEPTED (2026-12-04); batch 1 starts after [`inventory.md`](inventory.md) batches 1, 2 and 4. Each batch reads this page (the sections named), ADR-0171 (the decisions named) and the files listed; its report ends with the prompt of the next one.

1. **Panels and their drawing** (`REQ-INV-011`, `REQ-INV-012`). Declares the module as `inventory` batch 1 did, then `PanelLayout`, `PanelLayoutLoader`, `UiStyle`, `InventoryPanel` with the drawing of the background, cells, icons, counts and slots. Depends on: [`inventory.md`](inventory.md) batches 1, 2 and 4. Read: "Expected behavior" (layout, panel, drawing); ADR-0171 decisions 1 to 4 and 7; `graphics/BitmapFont`, `ScreenFlash`, `ImageCache`, `Sprite.render`; `test-support` `RecordingBackend`; `examples/graphics/BitmapFontExample` and its test. Acceptance: `PanelLayoutTest` (the file and each refusal), `InventoryPanelTest` (the recorded commands of the reference backpack: position, source rectangle and layer of each icon and count; nothing for a hidden panel; images released at the close), an allocation test of a frame reports zero; `InventoryPanelExample` draws the reference backpack headless. Model: Opus, effort `xhigh` (first public API of a module, resource ownership).
2. **Pick and place** (`REQ-INV-013`, `REQ-INV-015`). `InventoryUi`, `InventoryUiListener`, the highlight and the held item. Depends on: batch 1; [`inventory.md`](inventory.md) batch 3 for the sort button of the example. Read: "Expected behavior" (screen, pick and place, listener); ADR-0171 decisions 5, 6 and 9; `InventoryPanel` and its tests; `input/InputState` (pointer and press edges) and `examples/input/InputExample`. Acceptance: `InventoryUiTest` has one test per row of the pick and place table, the split, the cancel cases, two panels with an item carried from one to the other, the topmost panel taking the press, and the returned flag; `InventoryUiExample` runs scripted presses headless (pick the sword, exchange it with the shield, pour arrows, press `sort`). Model: Opus, effort `high`.
3. **Tooltip and demonstrator** (`REQ-INV-014`). The tooltip, the inspect mode, `InventoryDesktop` with its images (made for the example, with their provenance record) and the recipe "an inventory screen" of [`../game-development-guide.md`](../game-development-guide.md). Depends on: batch 2. Read: "Expected behavior" (tooltip) and "Demonstrator"; ADR-0171 decision 8; `InventoryUi` and its tests; `examples/input/InputDesktop` and `KeyCaptureExample` (a desktop example over a headless scene); `scripts/check-provenance.py` usage in [`../implementation-guide.md`](../implementation-guide.md). Acceptance: `TooltipTest` (lines, colors, the position kept inside the frame at each edge, no recomputation while the pointer stays on one item, the inspect mode), `InventoryDesktopTest` plays the demonstrator headless; the desktop window run once under `xvfb-run` with a screen capture attached to the pull request. Model: Opus, effort `high`.

## Lifecycle and concurrency

A panel owns the images it loaded until `close()`, called by the scene that created it (twice is harmless); the screen owns the `Shapes` of its fills and the tooltip image of its theme until its own `close()`, and does not close its panels (ADR-0477). Runtime thread only; the listener is called inside `update`.

## Units and Android/DEX compatibility

Pixels of the logical frame (`int` for the layout, `double` for the pointer), cells, colors packed `0xAARRGGBB`. No time. Shared code at the Java 21 level, API 26, checked by the Android verification job; no new dependency.

## Dependencies

`inventory`, `ui` (ADR-0477), `graphics`, `render-api`, `resources`, `core`; `test-support` and the `core` test JAR in test scope. Forbidden: a direct use of `input-api` and every input adapter, `ecs`, any platform or frontend module.

## Tests

- Unit tests: those named in the batches, on the recording backend.
- Contract tests: none.
- Integration tests: the examples run by the build; `InventoryDesktopTest` through the game loop on the headless platform.
- Platform/performance tests: allocation test of a frame; the desktop window of the demonstrator under the `platform` tag.

## State

Each batch records here what it delivered, with its date, ADR and the gaps it found.

- Batch 1, panels and their drawing (2026-12-04, [ADR-0177](../decisions/0177-inventory-ui-batch-1-panels-and-drawing-details.md)): the module `inventory-ui` is declared (on `inventory`, `graphics`, `render-api`, `resources` and `core`); `PanelLayout`, built in code or read from a `lionengine.panel` file by `PanelLayoutLoader`, with its areas `GridArea` and `PanelArea`; `UiStyle` with the defaults of this page; `InventoryPanel`, which acquires its images when it is created (the background, the cell images and the icon of each definition given), binds an inventory to each grid area and an equipment to its slot areas, and draws the background, the cells, the icons, the counts and the equipped items on one layer in the order of ADR-0171 decision 7. `PanelLayoutTest` reads the reference file and refuses each mistake with its line, field and path; `InventoryPanelTest` checks the 61 recorded commands of the reference backpack with the sword equipped (position, source rectangle, scale and layer of each image, icon and count digit), a count scale of 2, nothing for a hidden panel, the images released at the close and on a failed creation, and the bindings; drawing a frame allocates nothing (the allocation test of 1,000 frames stays below 1 KiB, its measured values in [`../testing.md`](../testing.md)); `InventoryPanelExample` reads `inventory/backpack_panel.json` and draws the reference backpack headless. Gaps this page leaves open, decided in ADR-0177: the area types of a layout built in code (two records beyond the table above), the optional members of the file, the icons a panel acquires (those of the definitions given at its creation), one layer per panel, the sizes of the background, the cell images and the equipped items, where and in which color a count is drawn (none for an equipped stack), and what an unbound grid draws (nothing). The white-pixel texture of the lifecycle section comes with batch 2.
- Batch 2, pick and place (2026-12-04, [ADR-0178](../decisions/0178-inventory-ui-batch-2-pick-and-place-details.md)): `InventoryUi`, the screen, holds the panels in drawing order and the item held; `update(x, y, inside, primaryPressed, secondaryPressed, splitHeld)` picks, splits, places, pours, exchanges, equips, offers outside and presses the buttons of the table above, the topmost visible panel taking the press, and returns whether the pointer was over a visible panel or an item is held; `cancel()` puts the held item back, also by itself when no panel is visible; `render(commands, layer)` draws each panel on its own layer from the base, then the highlight of the aimed rectangle in the accept or refuse color and the held item with its count under the pointer; `InventoryUiListener` receives the buttons, the used items and the offers. Each panel now acquires an image of one white pixel from its cache, shared by the panels of the cache. `InventoryUiTest` has one test per row of the table, the split, the cancel cases, two panels with an item carried from one to the other, the topmost panel, the returned flag, the recorded commands of the highlight and the held item, and no allocation per update and frame (1 KiB over 1,000 steps, its measured values in [`../testing.md`](../testing.md)); `InventoryUiExample` picks the sword, exchanges it with the shield, pours the arrows and presses `sort` headless. Gaps this page leaves open, decided in ADR-0178: the white pixel as an image derived in the cache (the panel's constructor unchanged), the order of overlapping areas (slots, grids, buttons), the snapping of the aimed cells, a full stack refused, a primary and a secondary pressed in one step, no press outside the frame, the origin of an exchanged or replaced item, the layers, the size of the held item and the count of a held stack. `OQ-205` was open after this batch and is resolved by the follow-up below.
- Batch 3, tooltip and demonstrator (2026-12-04, [ADR-0179](../decisions/0179-inventory-ui-batch-3-tooltip-and-demonstrator-details.md)): the screen is created with the catalog of the items, `InventoryUi(style, catalog, listener)`, and keeps its default describer until the game gives its own (`setDescriber`); with nothing held, the description lines of the item under the pointer (a grid cell or a slot of the topmost visible panel) are drawn in their colors, left-aligned in a box of the tooltip background and padding of the style, 4 pixels right of the pointer, put left of it at the right edge and moved inside the frame, on the layer above the panels, after the held item; `render(commands, width, height, layer)` takes the size of the frame. The lines are described again only when the item, its count, the value of one of its attributes or the describer changes. The inspect mode (`setInspect`, off by default) shows the description of the item pressed until the next press, in place of picking it. `TooltipTest` checks the lines and their colors, the style, the box at each edge, the recomputation, the hidden cases, the inspect mode and the describers, and no allocation per update and frame with the tooltip shown (1 KiB over 1,000 frames, its measured values in [`../testing.md`](../testing.md)). `InventoryDesktop` plays `InventoryScene` in a desktop window with images made for it by `lionengine-examples/src/assets/generate-inventory-assets.py` (provenance records in `inventory/desktop`); `InventoryDesktopTest` plays it headless through the AWT listeners and opens its window under `xvfb-run` ([screen capture](../images/example-inventory-desktop.png)); the recipe "an inventory screen" is in [`../game-development-guide.md`](../game-development-guide.md). Gaps this page leaves open, decided in ADR-0179: the catalog given to the constructor and the frame size given to `render` (two signatures of ADR-0178 replaced), what the content of an item is (its count and attribute values, not the content of a container), the gap and the sides of the box, what ends an inspection, and the layout, the keys and the image folder of the demonstrator. `OQ-205` stayed open after this batch (the pouch of the demonstrator accepts potions and paper only) and is resolved by the follow-up below.
- Follow-up, the exchange refused beforehand (2026-12-04, [ADR-0180](../decisions/0180-inventory-filter-query-and-refused-exchange.md)): an exchange is chosen only when `Inventory.accepts(held definition)`; otherwise the action is a refusal, the highlight is drawn in the refuse color and the press changes nothing, so the listeners of the inventory see no removal and no addition. The trial removal and its put-back are gone; the pouch panel of `InventoryDesktop` shows the right color through the same rule. `InventoryUiTest.testRefusedExchange` checks the refuse color, the unchanged content, no event and the accept color of an accepted exchange.
- 2026-12-22, review ([ADR-0467](../decisions/0467-widgets-a-game-can-extend-and-the-input-adapter-of-ui.md)): the exchange is one change of the inventory, `Inventory.exchange`: a listener that fills free cells can no longer make the held item disappear (`InventoryUiTest.testExchangeListenerFills`). No signature changes. Open: the module built on `ui` (`OQ-296`).
- 2026-12-23, follow-up of the review ([ADR-0477](../decisions/0477-the-inventory-interface-on-ui-a-saved-inventory-and-one-debug-drawing.md)): the module depends on `ui`. `InventoryUi.update(UiInput, boolean)` replaces the six arguments, `InventoryStyle` over a `UiTheme` replaces `UiStyle`, the tooltip is drawn by `TooltipBox`, the fills by `Shapes`; `InventoryUi` takes the image cache and the texture store and must be closed. The keys of the images are `ResourceKey`s: a wrong one is refused with its line in the file. **A change of look**: the default color of the tooltip is `#E0181818`, that of the menus, where it was `#C0000000`. The entries above keep the names of their day. Editor impact: none, no member of `lionengine.panel` changes; an invalid image key is now reported by `validate`. Closes `OQ-296` and `OQ-299`.

## Acceptance criteria

- [x] Requirements covered.
- [ ] API reviewed in the pull request.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Headless example, `api-index.md` entry, traceability matrix, `docs/features/README.md` and `docs/engine-features.md` (capability bullets and state) updated.
- [x] No forbidden coupling.
- [x] Android/DEX compatibility verified: built, linted and dexed with the other shared modules by the Android verification job (job `android` of the full build of pull request #1412, 2026-12-22); no device test of its own.

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 260
phase: 5
modules: `inventory-ui` (new)
requirements: REQ-INV-011 to REQ-INV-015
batches: 3
done: all: 1 (2026-12-04, ADR-0177), 2 (2026-12-04, ADR-0178), 3 (2026-12-04, ADR-0179)
remaining: none; `OQ-205` resolved by the follow-up of 2026-12-04 (ADR-0180)
-->
