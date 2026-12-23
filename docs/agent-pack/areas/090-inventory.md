# Inventory

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Hold items in a grid inventory: items of several cells, stacks, automatic add

- Module: `inventory`
- Types: `Inventory`, `Item`, `ItemDefinition`, `ItemDefinitionBuilder`, `ItemFilter`
- Example: `InventoryExample`
- Since: 11.0.0

build each definition once with `new ItemDefinitionBuilder(id)` (`name`, `category`, `quality` and `icon` required, the icon a `ResourceKey` or an `ItemIcon(key, x, y, width, height)`; `size`, `maxStack`, `container`, `attribute`, `description` optional), then `new Inventory(columns, rows)` (at most 4,096 cells; cell `(0, 0)` top-left, rows downward) or with an `ItemFilter`; `add(item)` pours a stack into the stacks of its definition that are not full, places the rest at the first free rectangle in row-major order and returns the count left; `canPlace`, `place`, `move`, `remove` at a cell; `exchange(held, column, row)` places an item and takes out the one its cells hold, in one change, and returns what the caller holds afterwards (the item given when refused; `InventoryExample.swap`); `accepts(definition)` asks the filter alone (`true` without one; no promise that `canPlace` succeeds, ADR-0180); `merge`, `split`, `count`, `take` for the stacks; two items stack when they share the definition object; an item emptied into another stack is spent (count 0); one thread at a time, the queries allocate nothing (ADR-0170, ADR-0172, ADR-0467)

## Sort an inventory and follow its changes

- Module: `inventory`
- Types: `Inventory`, `InventoryListener`
- Example: `InventorySortExample`
- Since: 11.0.0

`sort()` merges the stacks of each definition (earlier stacks in row-major order filled first, emptied ones removed and spent), then places the items at the first free rectangle in row-major order, height descending, then width descending, category, definition id, count descending, a tie keeping the previous row-major order; `sort(comparator)` takes the game's `Comparator<Item>`; all or nothing: `false` and every item back at its cell when one finds no room (the merge stays); `addListener(listener)`, `removeListener(listener)`: `InventoryListener` methods `onItemAdded`, `onItemRemoved` (with the cell it covered), `onItemMoved` (with the previous cell), `onCountChanged` (with the previous count), all `default`; called synchronously once the change call is complete (a sort: its merge, then its moves in placement order); a listener added during a dispatch is called from the next one; a change made by a listener is reported after the current dispatch; no allocation per event in steady state (ADR-0170, ADR-0175)

## Keep items in a pocket and equip items in named slots

- Module: `inventory`
- Types: `Item`, `Equipment`, `EquipmentListener`
- Example: `PocketExample`
- Since: 11.0.0

`item.getContent()` is the `Inventory` of a container item (a pocket), created with it and kept wherever the item goes, `null` for an item whose definition is not a container; it refuses every container item and, when the definition lists its accepted categories, the others; the inventory holding a pocket never looks into it (`add`, `count`, `sort`); move an item into a pocket with `remove` then `add` or `place`; `new Equipment()`, then `addSlot(name, categories)` per slot (an empty list accepts none); `equip(slot, item)` takes an item that is nowhere and returns what the caller holds afterwards: the replaced item, `null` for an empty slot, or the item given when refused (an item in an inventory or a slot, a spent item, a category the slot does not list); `canEquip(slot, item)` answers without change and allocates nothing; `unequip(slot)` returns the item or `null`; `getItem(slot)`; `item.getEquipment()`, `getSlot()`, and an inventory refuses an equipped item; `addListener`: `EquipmentListener` methods `onItemAdded` and `onItemRemoved` (with the slot name), a replacement reporting the removal then the addition, under the dispatch rules of `InventoryListener`; an unknown slot is an `IllegalArgumentException` (ADR-0170, ADR-0176)

## Save an inventory and an equipment in the save of a game, and read them back

- Module: `inventory`, `core`
- Types: `InventoryWriter`, `InventoryReader`, `Inventory`, `Equipment`, `ItemCatalog`, `JsonWriter`
- Example: `InventorySaveExample`
- Since: 11.0.0

`new InventoryWriter(catalog).write(writer, inventory)` (or an `Equipment`) writes one object where the `JsonWriter` expects a value, usually after `writer.name("backpack")` in the document of the game; to load, create the empty inventory with its size and its filter, or the equipment with its slots, then `new InventoryReader(catalog).read(value, inventory)` with the `JsonValue` of that member; format `lionengine.inventory` version 1 (`items`: `item`, `column` and `row` or `slot`, `count`, `attributes`, `content` of a pocket); the size of the grid, the filter and the slots are not saved; all or nothing, the listeners told once: an item, an attribute or a slot the game no longer declares, a count above the stack, cells taken or outside the grid are a `DefinitionException` with its line; every item must have a definition of the catalog; the bytes go to a `SaveStore` (REQ-INV-016, REQ-SAVE-001, ADR-0477)

## Read item definitions from a data file and describe an item in colored lines

- Module: `inventory`
- Types: `ItemCatalog`, `ItemCatalogLoader`, `ItemQuality`, `ItemAttribute`, `ItemDescriber`, `ItemTexts`, `DescriptionLine`
- Example: `ItemCatalogExample`
- Since: 11.0.0

`new ItemCatalogLoader(resources).load(key)` reads a JSON file of format `lionengine.items` version 1: `qualities` (`id`, `name`, `color`), `attributes` (`id`, `label`, `color`), `descriptionColor` and `items` required, colors `#RRGGBB` or `#AARRGGBB`; an item has `id`, `name`, `category`, `quality`, `icon` (a valid key, or `image` with `x`, `y`, `width`, `height`), optional `width`, `height`, `maxStack` (default 1), `container` (`columns`, `rows`, optional `accepts`), `attributes` (id to a number or a text), `description` (lines); `comment` anywhere; any other member, a duplicate id, an undeclared quality or attribute, a value below 1, a malformed color is a `DefinitionException` with file, line and field; or `new ItemCatalog(qualities, attributes, descriptionColor, definitions)` in code; `getDefinition(id)` throws for an unknown id; `ItemDescriber.createDefault(catalog).describe(item)` gives the name in the quality color, `label: value` per attribute in declaration order (whole numbers without decimals, others rounded half up to two, a period whatever the locale), then the description lines; `ItemDescriber.createDefault(catalog, texts)` keeps the order and the colors with the texts of an `ItemTexts` of the game (`getName`, `getLabel`, `getValue`, `getLine(label, value)`, `getDescription`, each the catalog's by default), for its languages (`ItemCatalogExample.createTexts`, over a `StringTable`); a game implements `ItemDescriber` for another layout; the catalog is immutable (ADR-0170, ADR-0174, ADR-0467)

## Find the members of an item catalog definition file

- Module: `inventory`, `core`
- Types: `ItemCatalog`, `Schema`
- Example: `ItemCatalogExample`
- Since: 11.0.0

Added by editor-command-line batch 2 (REQ-EDIT-010, REQ-EDIT-002, ADR-0341 decision 7): `getSchema()` returns the schema of the root the reader reads through, the same instance at every call, shared with the reader (declare no parameter on it); the files read and their errors do not change. The `editor` registers it for `schema`, which writes `<format>.schema.json`.
