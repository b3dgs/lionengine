# Inventory

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Hold items in a grid inventory: items of several cells, stacks, automatic add

- Module: `inventory`
- Types: `Inventory`, `Item`, `ItemDefinition`, `ItemDefinitionBuilder`, `ItemFilter`
- Example: `InventoryExample`
- Since: 11.0.0

Build each definition once with `new ItemDefinitionBuilder(id)` (`name`, `category`, `quality` and `icon` required, the icon a `ResourceKey` or an `ItemIcon(key, x, y, width, height)`; `size`, `maxStack`, `container`, `attribute`, `description` optional), then `new Inventory(columns, rows)`, cell `(0, 0)` at the top-left, or with an `ItemFilter`. `add(item)` pours a stack into the stacks of its definition, places the rest at the first free rectangle, row by row, and returns the count left; `canPlace`, `place`, `move`, `remove` at a cell; `exchange(held, column, row)` places an item and returns the one its cells held, or the item given when refused; `accepts(definition)` asks the filter alone; `merge`, `split`, `count`, `take` for the stacks. Two items stack when they share the definition object; an item emptied into another stack is spent (count 0)

## Sort an inventory and follow its changes

- Module: `inventory`
- Types: `Inventory`, `InventoryListener`
- Example: `InventorySortExample`
- Since: 11.0.0

`sort()` merges the stacks of each definition, then places the items from the largest at the first free rectangle, row by row; `sort(comparator)` takes the game's `Comparator<Item>`; `false`, every item back at its cell, when one finds no room (the merge stays). `addListener(listener)`: `InventoryListener` methods `onItemAdded`, `onItemRemoved` (with the cell it covered), `onItemMoved` (with the previous cell), `onCountChanged` (with the previous count), called once the change is complete; a change made by a listener is reported after the current one

## Keep items in a pocket and equip items in named slots

- Module: `inventory`
- Types: `Item`, `Equipment`, `EquipmentListener`
- Example: `PocketExample`
- Since: 11.0.0

`item.getContent()` is the `Inventory` of a container item (a pocket), kept wherever the item goes, `null` for an item that is not a container. It refuses container items and, when the definition lists its accepted categories, the others; the inventory holding a pocket never looks into it (`add`, `count`, `sort`). Move an item into it with `remove`, then `add` or `place`. `new Equipment()`, then `addSlot(name, categories)` per slot (an empty list accepts none). `equip(slot, item)` takes an item that is nowhere and returns what the caller holds afterwards: the replaced item, `null` for an empty slot, or the item given when it is refused; `canEquip(slot, item)` answers without change. `unequip(slot)`, `getItem(slot)`; `item.getEquipment()`, `getSlot()`. An `EquipmentListener` hears `onItemAdded` and `onItemRemoved` with the slot name, a replacement as a removal then an addition

## Save an inventory and an equipment in the save of a game, and read them back

- Module: `inventory`, `core`
- Types: `InventoryWriter`, `InventoryReader`, `Inventory`, `Equipment`, `ItemCatalog`, `JsonWriter`
- Example: `InventorySaveExample`
- Since: 11.0.0

`new InventoryWriter(catalog).write(writer, inventory)` (or an `Equipment`) writes one object where the `JsonWriter` expects a value, usually after `writer.name("backpack")` in the save document of the game. To load, create the empty inventory with its size and filter, or the equipment with its slots (neither is saved), then `new InventoryReader(catalog).read(value, inventory)` with the `JsonValue` of that member. All or nothing, the listeners told once: an item, an attribute or a slot the game no longer declares, or cells that do not fit, are a `DefinitionException`. The bytes go to a `SaveStore`

## Read item definitions from a data file and describe an item in colored lines

- Module: `inventory`
- Types: `ItemCatalog`, `ItemCatalogLoader`, `ItemQuality`, `ItemAttribute`, `ItemDescriber`, `ItemTexts`, `DescriptionLine`
- Example: `ItemCatalogExample`
- Since: 11.0.0

`new ItemCatalogLoader(resources).load(key)` reads a `lionengine.items` file, version 1: `qualities` (`id`, `name`, `color`), `attributes` (`id`, `label`, `color`), `descriptionColor`, and `items` with `id`, `name`, `category`, `quality`, `icon` (a key, or `image` with `x`, `y`, `width`, `height`), optional `width`, `height`, `maxStack` (1), `container` (`columns`, `rows`, optional `accepts`), `attributes`, `description` (lines); colors `#RRGGBB` or `#AARRGGBB`. Or `new ItemCatalog(qualities, attributes, descriptionColor, definitions)` in code. `getDefinition(id)` throws for an unknown id. `ItemDescriber.createDefault(catalog).describe(item)` gives the name in the quality color, a `label: value` line per attribute, then the description; `createDefault(catalog, texts)` takes the translated texts from an `ItemTexts` of the game (`ItemCatalogExample.createTexts`, over a `StringTable`); implement `ItemDescriber` for another layout

## Find the members of an item catalog definition file

- Module: `inventory`, `core`
- Types: `ItemCatalog`, `Schema`
- Example: `ItemCatalogExample`
- Since: 11.0.0

`getSchema()` gives the schema the reader itself reads through (declare no parameter on it); the command `schema` of the `editor` writes it as `<format>.schema.json`
