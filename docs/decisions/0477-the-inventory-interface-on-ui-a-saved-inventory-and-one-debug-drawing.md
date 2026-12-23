# ADR-0477 — The inventory interface on `ui`, a saved inventory, one shape for the drawings of `debug`

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-22 to the options of `OQ-280` to `OQ-322`: option A of each question below) and agent (the details each batch chose, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: added: `REQ-INV-016`; changed: `REQ-UI-005`, `REQ-DEBUG-004`, `REQ-DEBUG-005`; kept: `REQ-UI-007`, `REQ-INV-001`, `REQ-INV-011` to `REQ-INV-015`, `REQ-SAVE-001`
- Open questions resolved: `OQ-296` (option A), `OQ-298` (option A), `OQ-299` (option A), `OQ-301` (option A), `OQ-302` (option A)
- Supersedes / superseded by: supersedes in part [ADR-0171](0171-inventory-panel-interaction-and-tooltip.md) decisions 1 and 7 (the dependencies of `inventory-ui`, the style object), [ADR-0177](0177-inventory-ui-batch-1-panels-and-drawing-details.md) decisions 1, 2 and 9 (`UiStyle`, the image keys as texts), [ADR-0178](0178-inventory-ui-batch-2-pick-and-place-details.md) decisions 1 and 2 (the arguments of `InventoryUi.update`, the white pixel), [ADR-0179](0179-inventory-ui-batch-3-tooltip-and-demonstrator-details.md) decision 1 (the constructor of `InventoryUi`), [ADR-0172](0172-inventory-batch-1-grid-items-and-stacks-details.md) decision 2 (the icon given as a text), [ADR-0170](0170-inventory-model-in-a-headless-module.md) decision 15 and [ADR-0189](0189-save-data-writable-storage-json-writer-and-save-store.md) decision 9 (no save of an inventory by the engine), [ADR-0198](0198-interface-widgets-in-a-ui-module.md) decision 7 (the listener alone hears a button), [ADR-0377](0377-circles-and-rigid-bodies-in-the-debug-drawing.md) decision 2 and [ADR-0431](0431-debug-drawing-of-the-tile-collision-and-the-level-markers.md) decisions 2 to 5 (the signatures of the drawings, the one-way tops inside `FLOORS`)

## Context

- `inventory-ui` was a second small toolkit beside `ui`: its own pointer arguments, tooltip box, white pixel and style (`OQ-296`, finding KIT-6), and its image keys were texts, so a wrong key passed the reading of the file and was refused at the creation of the panel, without its line (`OQ-299`, KIT-21).
- Nothing wrote or read the content of an `Inventory`: a game wrote the stacks, the cells, the attributes, the pockets and the slots itself (`OQ-298`, KIT-18).
- The one `UiListener` of a screen made each menu a choice by the id of the widget (`OQ-301`, KIT-17).
- The four drawings of the world in `debug` took their shapes, their view and their size in different places, set their colors by two to six positional numbers and returned different counts (`OQ-302`, KIT-13).

## Decision

### The inventory interface

1. **`inventory-ui` depends on `ui`.** `InventoryUi.update(UiInput, boolean)` reads the pointer and the primary press of a `UiInput`, and its new secondary press, `setSecondaryPressed`; the second argument is still the split of a stack. The panels, the grids and the slots are as they were.
2. **`TooltipBox` (`ui`) draws the tooltips of a `UiScreen`, of the inventory and of a game**, from the colored lines of a `TooltipLines`. Who draws it asks its size, then places it.
3. **`InventoryStyle` holds a `UiTheme` and the two highlight colors**, immutable. It replaces `UiStyle`: the font, the scale, the padding and the tooltip color are those of the theme.
4. **`InventoryUi` owns its `Shapes` and its tooltip image**: it takes the `ImageCache` and the `TextureStore` of the game and is `AutoCloseable`; the game must close it. The image `lionengine/inventory-ui/white-pixel` no longer exists.
5. **`ResourceKey` for the background of a `PanelLayout` and the cell of a `GridArea`, and the record `ItemIcon` for the icon of an item** and its optional rectangle. A key that is not valid is refused by the reader, with its line. No member of `lionengine.items` nor of `lionengine.panel` changes.

### A saved inventory

6. **`InventoryWriter` and `InventoryReader` (`inventory`) write and read an `Inventory` or an `Equipment` over the catalog of the game**, in the format `lionengine.inventory`, version 1. The writer writes one object where the `JsonWriter` expects a value: a whole document or a member of the save of the game.
7. **A read is all or nothing.** The game creates the empty inventory with its size, its filter or its slots, and its listeners; the reader checks the whole document, then places every item in one change, told once. What the catalog no longer declares is a `DefinitionException` that names it, with the line.
8. **The format is a save, not a file of a project**: its schema is published by `InventoryReader.getSchema()`, but it is not registered in the editor.

### Buttons

9. **A `Button` and an `ImageButton` take an optional `ButtonAction`**, run after the page of the button is opened and before the listener is told. The listener stays.

### The drawings of `debug`

10. **`WorldDrawing` is the one shape of the four drawings**: `setFamilies`, `getFamilies`, `setColor(family, argb)`, `getColor(family)` and `draw(commands, view, frameWidth, frameHeight, alpha)`, which returns the commands added. The shapes and the font are given at the creation.
11. **The drawings are in the package `debug.drawing`**; `DebugOverlay`, `DebugLine`, `FrameStats`, `LogConsole` and `AllocationCounter` stay in `debug`.
12. **`TileCollisionDrawing.PLATFORMS` is a new family**, the tops of the one-way cells: `FLOORS` draws the slopes only.

## Details chosen by the batch

- `ButtonAction.run()`, given by a setter: the two constructors of a button stay two. The listener is not told after an action that closed the screen. `ListBox`, `CustomWidget` and the value widgets take no action.
- `UiInput.clear()` and `UiActions.fill` reset the secondary press, so a game sets it after `fill`. `UiActions` has no secondary action.
- One save format for an inventory and an equipment, an item having either `column` and `row`, or `slot`. Members: `format`, `version`, `items` (required); for an item `item` (required), its place, `count` (1 by default), `attributes` (numbers or texts), `content` (the items of a pocket); `comment` allowed. A member equal to its default is not written.
- The document holds neither the size of the grid, nor its filter, nor the slots: they belong to the code of the game. A grid of another size is accepted while each item fits at its cell; a game whose bag grows saves its size itself.
- The inventory, or every slot, must be empty before a read (`IllegalArgumentException`).
- The writer refuses, before it writes anything, an item whose definition is not the object of the catalog and an attribute that is not finite.
- Messages of the reader: `Item not declared by the catalog: X`, `Attribute not declared by the item: X`, `Slot not declared by the equipment: X`, `Count above the maximum stack of X: n`, `Item is not a container: X`, `A stackable item overrides no attribute: X`, `Item refused by the filter of the inventory: X`, `Cells taken or outside the grid for the item: X`, `Slot given twice: X`, `Category refused by the slot: X`.
- `ItemIcon` has `0, 0, 0, 0` for a whole image, with `hasArea()`; the icon getters of `ItemDefinition` are replaced by `getIcon()`, which no longer throws for a whole image.
- **The default tooltip color of the inventory is that of `UiTheme`**, `0xE0181818`, where it was `0xC0000000`. Grim Hollow sets `0xC0000000` in its theme and looks the same; the inventory example takes the new default. The highlight colors keep their values.
- The box and the lines of the inventory tooltip stay on one layer, those of `ui` on two: `TooltipBox.draw` takes both layers, so no frame changes.
- `WorldDrawing.draw` takes the size and the alpha for the four, although three do not read the size and two do not read the alpha: that is the price of one shape.
- Families: `SOLIDS`, `TRIGGERS` and `ALL` for `CollisionBoxes` and for `BodyOutlines` (the lead renamed those of `BodyOutlines` at the merge with [ADR-0476](0476-bodies-met-by-rays-the-same-bits-everywhere-and-a-floor-that-is-no-wall.md) decision 5); `setColor(MARKS, ...)` is refused, since each mark has its color (`setMarkColor`).

## Options considered

- **Keep two toolkits** (`OQ-296`, B). Not chosen: two tooltips, two styles and two inputs for the menus and the bag of one game.
- **A reader that creates the inventory.** Rejected: it could give neither the filter nor the listeners.
- **Two formats, one per container.** Rejected: an item is the same in both.
- **The `Shapes` given to `InventoryUi` by the game.** Rejected: the tooltip image would have no owner.
- **A base class for the drawings.** Rejected: an interface leaves each drawing its own state.

## Consequences

- **Positive consequences:** one input, one theme and one tooltip for the menus and the inventory of a game; a bag saved and restored in two calls; a menu without a choice by id; the drawings of `debug` kept in one list and drawn by one loop.
- **Costs / constraints:** a game with an inventory screen brings `ui`, and through it `input-api`, which `inventory-ui` itself does not use. The game must close its `InventoryUi`. A game that draws `FLOORS` alone must add `PLATFORMS` to see the one-way tops again; the count returned by the two outline drawings is now a number of commands, not of objects.
- **Impact on modules and APIs:** `ui`, `inventory`, `inventory-ui` (the dependency), `debug`; the editor modules, the examples and the showcase follow.
- **Impact on tests and documentation (including Android/DEX compatibility):** new: `ButtonActionTest`, `TooltipBoxTest`, `InventorySaveTest`, `InventorySchemaContractTest`, `InventoryUiTest.testClose`, `CollisionBoxesTest.testFamilies`, `BodyOutlinesTest.testFamilies`; examples `InventorySaveExample`, `TooltipBoxExample`, `PauseDialog` and `CommandPanel` (`setAction`), `DebugTilesExample` (a list of `WorldDrawing`). `UiStyleTest` is replaced by `InventoryStyleTest`. No JDK API is added.

## Validation

The options are decided by the owner's answer of 2026-12-22; the details above await his review in the pull request, the default tooltip color and the family `PLATFORMS` first. Grim Hollow was looked at on a virtual display (the backpack, a held sword, the tooltip) without a picture of the state before to compare. An `ItemIcon` with a rectangle has unit tests and no example. Not checked in this batch: the Gradle build and a device; `DebugTest` of `android/verification` was compiled and passed on the JVM.
