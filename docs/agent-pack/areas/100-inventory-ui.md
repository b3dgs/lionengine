# Inventory ui

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Draw an inventory panel: background, cells, item icons, stack counts and equipped items

- Module: `inventory-ui`
- Types: `PanelLayout`, `PanelLayoutLoader`, `GridArea`, `PanelArea`, `InventoryStyle`, `UiTheme`, `InventoryPanel`
- Example: `InventoryPanelExample`
- Since: 11.0.0

`new PanelLayoutLoader(resources).load(key)` reads a JSON file of format `lionengine.panel` version 1: `width`, `height` required (at least 1), optional `background` (an image key), optional arrays `grids` (`id`, `x`, `y`, `cellWidth`, `cellHeight`, optional `cell` image key), `slots` and `buttons` (`id`, `x`, `y`, `width`, `height`); ids unique in the panel, every area inside it, `comment` anywhere, each mistake a `DefinitionException` with file, line and field; or `new PanelLayout(width, height, background, grids, slots, buttons)` in code; the background and the cell images are `ResourceKey`s; `new InventoryStyle(new UiTheme(font))` (the theme of `ui`: a `BitmapFont` the game owns, `withScale`, `withPadding`, `withTooltipColor`; `withAcceptColor(argb)` and `withRefuseColor(argb)` for the two highlights, each returning another style); `new InventoryPanel(layout, style, definitions, cache)` acquires the background, the cell images and the icon of each definition given (usually `catalog.getDefinitions()`) from the game's `ImageCache` and releases them at `close()`; `setPosition(x, y)`, `bind(gridId, inventory)` (the grid must fit in the panel from the first cell of the area), `bind(equipment)` (one slot per slot area), `setVisible`; `render(commands, layer)` adds, on that layer, the background over the panel, each cell image, each icon scaled to its rectangle of cells, the count of each stack above 1 aligned right on the bottom edge of its rectangle, then each equipped item centered in its slot area; nothing when hidden; no allocation per frame; runtime thread (REQ-INV-011, REQ-INV-012, ADR-0171, ADR-0177, ADR-0477)

## Pick and place items in inventory panels with the pointer: pick, split, place, pour, exchange, equip, throw away, buttons

- Module: `inventory-ui`
- Types: `InventoryUi`, `InventoryUiListener`, `UiInput`, `UiActions`
- Example: `InventoryUiExample`
- Since: 11.0.0

`new InventoryUi(style, catalog, listener, cache, textures)` (the `ImageCache` and the `TextureStore` of the game; `close()` it with the panels), `add(panel)` per panel (the last added on top); each update step fill the `UiInput` of the menus, `UiActions.pointer(primary).fill(state, input, hover)` then `input.setSecondaryPressed(state.wasPressed(secondary))` (`fill` resets it), and call `update(input, state.isDown(split))`, returning `true` when the press belongs to the interface; a primary press picks an item (half a stack with the split flag), then places, pours, exchanges (only when `Inventory.accepts` the held definition, otherwise a refusal in the refuse color with no change) or equips it at the aimed cells or slot, or offers it to `listener.onItemOffered(item)` outside the panels; `onButtonPressed(panel, id)` for a button, `onItemUsed(panel, item)` for a secondary press; `getHeld()`, `cancel()`; `render(commands, width, height, layer)` draws panel `i` on `layer + i`, then the highlight (accept or refuse color of the style), the held item and the tooltip on `layer + n`; no allocation per update without a press nor per frame; runtime thread (REQ-INV-013, REQ-INV-015, ADR-0171, ADR-0178, ADR-0179, ADR-0180, ADR-0477)

## Show the description of the item under the pointer in colored lines, or of the item pressed on a touch screen

- Module: `inventory-ui`
- Types: `InventoryUi`
- Example: `InventoryDesktop` (scene `InventoryScene`)
- Since: 11.0.0

with nothing held, `update` shows the description of the item under the pointer: the lines of `ItemDescriber.createDefault(catalog)` (the catalog given to the constructor) or of `setDescriber(describer)`, in their colors, on the tooltip color or image and the padding of the theme (drawn by `TooltipBox` of `ui`), right of the pointer and kept inside the frame given to `render`; described again only when the item, its count or an attribute value changes; `getTooltipItem()`; `setInspect(true)` for a touch screen: a primary press shows the description of the item pressed until the next press, in place of picking it; `InventoryDesktop` plays an inventory screen with the mouse (heads-up button and `I`, sort, close, a belt pouch opened by a right click, items thrown away); no allocation per frame (REQ-INV-014, REQ-INV-015, ADR-0171, ADR-0179)

## Find the members of a panel layout definition file

- Module: `inventory-ui`, `core`
- Types: `PanelLayout`, `Schema`
- Example: `InventoryPanelExample`
- Since: 11.0.0

Added by editor-command-line batch 2 (REQ-EDIT-010, REQ-EDIT-002, ADR-0341 decision 7): `getSchema()` returns the schema of the root the reader reads through, the same instance at every call, shared with the reader (declare no parameter on it); the files read and their errors do not change. The `editor` registers it for `schema`, which writes `<format>.schema.json`.
