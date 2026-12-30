# Inventory interface

The panels that show the inventories of [`inventory.md`](inventory.md), and the pointer that picks, places, exchanges, stacks, equips and throws away their items, with a colored description of the item under it.

- State: Available
- Modules: `inventory-ui`
- Requirements: `REQ-INV-011` to `REQ-INV-015`, `REQ-UI-011`
- Decision records (the reasons, opened by number): ADR-0019, ADR-0032, ADR-0111, ADR-0170, ADR-0171, ADR-0177, ADR-0178, ADR-0179, ADR-0180, ADR-0467, ADR-0477, ADR-0626

## What it does

- Draws panels made of a background, grids of cells, equipment slots and buttons, placed by a layout in code or in a file.
- Carries one item with the pointer, from a panel to another, and tells the game about buttons, items used and items released outside the panels.
- Shows the description of the item under the pointer; by touch, of the item pressed.
- The game decides when a panel is shown: by a key, by a button, or always.

## Rules

Positions and sizes are in pixels of the logical frame, origin at the top left, Y down.

### Layout

- `PanelLayout` is immutable: a size, an optional background image, and areas placed from the top left of the panel. An id is unique among all the areas of the panel, and an area lies inside it, a grid by its first cell.
- A `GridArea` has the size of a cell and an optional cell image; its columns and rows are those of the inventory bound to it. A `PanelArea` is a slot or a button.

### Panel

- `new InventoryPanel(layout, style, definitions, cache)` acquires the background, the cell images and the icons of the definitions given. An item drawn whose icon was not acquired is an `IllegalStateException`.
- `bind(gridId, inventory)` refuses an inventory that does not fit in the panel. `bind(equipment)` refuses an equipment without a slot named as each slot area.
- A panel is visible when created. Hidden, it draws nothing and takes no press.

### Screen and press

- `InventoryUi` holds the panels in drawing order and the item held. `update(input, splitHeld)` runs once per update step with the `UiInput` of `ui`: the pointer, the primary and the secondary press. It returns `true` when the pointer is over a visible panel or an item is held.
- The topmost visible panel under the pointer takes the press. Inside it, slots come before grids, and grids before buttons. A primary press wins over a secondary one in the same step.

| Held | Press | Under the pointer | Result |
|---|---|---|---|
| nothing | primary | an item, in a grid or a slot | picked; with `splitHeld`, half of a stack of a grid, rounded up |
| nothing | primary | a button | `onButtonPressed(panel, id)` |
| nothing | secondary | an item | `onItemUsed(panel, item)` |
| an item | primary | free cells of a grid | placed |
| an item | primary | one stack of the same definition | poured, the rest stays held; a full stack refuses |
| an item | primary | one other item | exchanged in one change (`Inventory.exchange`) when the inventory accepts the held definition, else refused |
| an item | primary | two items or more, cells outside the grid, a refusal of the model | nothing |
| an item | primary | a slot that accepts it | equipped; the item replaced becomes the one held |
| an item | primary | outside every visible panel, inside the frame | `onItemOffered(item)`: gone when the game returns `true`, else still held |

- The aimed rectangle has the size of the held item, centered on the pointer and snapped to the cells.
- `cancel()` puts the held item back at its origin, else anywhere in its inventory of origin; it returns `false` and keeps the item when there is no room, or when its slot of origin is taken. An item picked by an exchange has the place it held as its origin. An update with an item held and no visible panel cancels.

### Description

- With nothing held, the lines of the `ItemDescriber` of the item under the pointer are drawn in a box, 4 pixels to the right of the pointer (`InventoryUi.TOOLTIP_GAP`), to its left where the frame ends, and always inside the frame.
- The describer is the default one of the catalog, until `setDescriber`.
- The lines are asked again only when the item, its count, one of its attribute values or the describer changes.
- `setInspect(true)`, off by default, is for a touch screen: a primary press on an item shows its description in place of picking it, until the next press; the buttons still work.

### Drawing

- `render(commands, width, height, layer)` draws the panels in order, each on one layer from `layer` on; the layer above them holds the highlight of the aimed rectangle, the held item and the box of the description.
- A panel draws its background and cell images stretched to their areas, the icons scaled to their cells, the counts above `1` at the bottom right in the font of the theme, then the equipped items, centered in their slots at the size of their icon and without a count. A grid without an inventory draws nothing.
- The held item is drawn at the size of its icon, centered on the pointer, with its count above `1`.
- `InventoryStyle` is a `UiTheme` (font, scale `1`, padding, `#E0181818` for the box) with two colors: accept `#6000FF00`, refuse `#60FF0000`.

### Mirror

- `setMirror(frameWidth)` mirrors the screen for a language read from right to left, as `UiScreen` does ([`ui-widgets.md`](ui-widgets.md), "Mirror"); `removeMirror()` puts it back. Off by default.
- Each panel is at the same distance of the other side of the frame, and the description opens to the left of the pointer, to its right where the frame ends, its lines aligned to the right.
- The inside of a panel stays as its layout gives it, since its background draws the slots at their places. `InventoryPanel.getX()` gives what the game set.

## API

Signatures: [`lionengine-inventory-ui.txt`](../agent-pack/api/lionengine-inventory-ui.txt).

| Type | Role | Example |
|---|---|---|
| `PanelLayout`, `PanelLayoutLoader`, `GridArea`, `PanelArea` | the areas of a panel | `InventoryPanelExample` |
| `InventoryPanel`, `InventoryStyle` | a panel with its inventories, its drawing | `InventoryPanelExample` |
| `InventoryUi`, `InventoryUiListener` | the screen and what it tells the game | `InventoryUiExample`, `InventoryDesktop` |

`InventoryDesktop` shows the reference content in a frame of 320 by 180: a button and the key `I` open the backpack, using the belt pouch opens its panel, the right button uses, `SHIFT` splits, and an item pressed outside the panels is thrown away. Its scene, `InventoryScene`, is headless. A recipe is in [`../game-development-guide.md`](../game-development-guide.md), "an inventory screen".

## Files and formats

`lionengine.panel`, version 1: `width` and `height` of the panel, required; `background`, an image key; `grids`, objects with `id`, `x`, `y`, `cellWidth`, `cellHeight` and an optional `cell` image; `slots` and `buttons`, objects with `id`, `x`, `y`, `width`, `height`. A size is at least `1`. An unknown member other than `comment`, `Area id given twice: <id>` and `Area outside the panel: <id>` are refused with the file, the line and the field.

## Lifecycle and threads

- `InventoryPanel` owns the images it acquired until `close()`; `InventoryUi` owns the shapes and the box it draws until its own `close()`, and does not close its panels. A second close does nothing; a use after it is an `IllegalStateException`. A panel whose creation fails releases what it acquired.
- Runtime thread only. The listener is called inside `update`.
- Nothing allocates per update nor per frame, but a description that changes.
- `inventory-ui` depends on `inventory`, `ui`, `graphics`, `render-api`, `resources` and `core`; it never reads an input module itself.

## Editor impact

`lionengine.panel` publishes its schema and the editor validates it; no view of its own.

## Tests

- `PanelLayoutTest`: the reference file and each refusal. `PanelSchemaContractTest`: the reader against the schema.
- `InventoryPanelTest`: the commands recorded for the reference backpack, the images released, no allocation of a frame.
- `InventoryUiTest`: each row of the table, the split, the cancel, an item carried between panels, an exchange refused beforehand or met by a listener that fills the free cells.
- `TooltipTest`: the lines, the box at each edge, when the lines are asked again, the inspect mode, the mirror.
- `InventoryDesktopTest`: the demonstrator, headless, and in a window under the tag `platform`.

## Not done

- The inside of a panel is not mirrored: a game that wants it gives another layout and another background.
- No drag with the button held, no cursor moved by a gamepad or the keys, no animation, sound, scrolling or wrapping of the text (ADR-0171).

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 260
-->
