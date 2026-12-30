# Inventory ui

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Draw an inventory panel: background, cells, item icons, stack counts and equipped items

- Module: `inventory-ui`
- Types: `PanelLayout`, `PanelLayoutLoader`, `GridArea`, `PanelArea`, `InventoryStyle`, `UiTheme`, `InventoryPanel`
- Example: `InventoryPanelExample`
- Since: 11.0.0

`new PanelLayoutLoader(resources).load(key)` reads a `lionengine.panel` file, version 1: `width`, `height`, optional `background` (an image key), `grids` (`id`, `x`, `y`, `cellWidth`, `cellHeight`, optional `cell` image), `slots` and `buttons` (`id`, `x`, `y`, `width`, `height`); or `new PanelLayout(...)` in code. `new InventoryStyle(new UiTheme(font))`, with `withAcceptColor(argb)` and `withRefuseColor(argb)` for the highlights. `new InventoryPanel(layout, style, definitions, cache)` acquires the background, the cells and the icon of each definition given (usually `catalog.getDefinitions()`) from the `ImageCache` and releases them at `close()`. Then `setPosition(x, y)`, `bind(gridId, inventory)`, `bind(equipment)` (one slot per slot area), `setVisible`. `render(commands, layer)` draws the background, the cells, the icons scaled to their cells, the count of each stack above 1 and the equipped items, all on that layer

## Pick and place items in inventory panels with the pointer: pick, split, place, pour, exchange, equip, throw away, buttons

- Module: `inventory-ui`
- Types: `InventoryUi`, `InventoryUiListener`, `UiInput`, `UiActions`
- Example: `InventoryUiExample`
- Since: 11.0.0

`new InventoryUi(style, catalog, listener, cache, textures)`, closed with the panels; `add(panel)` per panel, the last added on top. Each update step: `UiActions.pointer(primary).fill(state, input, hover)`, then `input.setSecondaryPressed(state.wasPressed(secondary))` (`fill` resets it), then `update(input, state.isDown(split))`, `true` when the press belongs to the interface. A primary press picks an item (half a stack with the split flag), then places, pours, exchanges or equips it at the aimed place, or offers it to `listener.onItemOffered(item)` outside the panels; `onButtonPressed(panel, id)`; `onItemUsed(panel, item)` for a secondary press; `getHeld()`, `cancel()`. `render(commands, width, height, layer)` draws panel `i` on `layer + i`, then the highlight, the held item and the tooltip on `layer + n`

## Show the description of the item under the pointer in colored lines, or of the item pressed on a touch screen

- Module: `inventory-ui`
- Types: `InventoryUi`
- Example: `InventoryDesktop` (scene `InventoryScene`)
- Since: 11.0.0

With nothing held, `InventoryUi.update` shows the description of the item under the pointer: the lines of `ItemDescriber.createDefault(catalog)`, or of `setDescriber(describer)`, drawn right of the pointer in the look of the theme and kept inside the frame given to `render`; `getTooltipItem()` reads it. On a touch screen `setInspect(true)`: a primary press shows the description of the item pressed until the next press, instead of picking it

## Find the members of a panel layout definition file

- Module: `inventory-ui`, `core`
- Types: `PanelLayout`, `Schema`
- Example: `InventoryPanelExample`
- Since: 11.0.0

`getSchema()` gives the schema the reader itself reads through (declare no parameter on it); the command `schema` of the `editor` writes it as `<format>.schema.json`
