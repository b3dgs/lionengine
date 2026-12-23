# Grid inventory

The backpack of an action role-playing game as plain data, usable in a game, on a server and in a test: a grid of cells, items that cover a rectangle of cells, stacks, pockets, equipment slots, a sort, colored descriptions and a save.

- State: Available
- Modules: `inventory`
- Requirements: `REQ-INV-001` to `REQ-INV-010`, `REQ-INV-016`
- Decision records (the reasons, opened by number): ADR-0019, ADR-0032, ADR-0155, ADR-0170, ADR-0172, ADR-0173, ADR-0174, ADR-0175, ADR-0176, ADR-0180, ADR-0467, ADR-0477

## What it does

- Declares the items of a game in a catalog, in code or in a file, with their size in cells, stack, category, quality, attributes, description and icon.
- Places, moves, stacks, splits, counts, takes and sorts items in a grid, with an optional filter, and holds items in named equipment slots.
- Gives an item a grid of its own (a pocket), and describes an item in colored lines, in the language of the player.
- Writes and reads the content of an inventory or of an equipment in the save of the game.

The interface that shows it is [`inventory-ui.md`](inventory-ui.md).

## Rules

### Definition and catalog

- `ItemDefinition` is immutable, built by `ItemDefinitionBuilder` or read by the catalog. Required: `id`, `name`, `category` (free text), `quality`, `icon`. Defaults: `width` and `height` `1`, `maxStack` `1` (not stackable), no container, no attribute, no description. An item cannot be both stackable and a container.
- A container has `columns`, `rows` and an optional `accepts`, a list of categories: absent, every category is accepted; empty, none is.
- `ItemIcon` is an image key with an optional source rectangle in pixels; without one, the whole image.
- `ItemCatalog` holds the definitions, the qualities (`id`, `name`, `color`), the attribute declarations (`id`, `label`, `color`) and the color of the descriptions, each in file order. An id given twice, or a quality or an attribute that the catalog does not declare, is refused.
- A definition asked by an unknown id is an `IllegalArgumentException`; `hasDefinition` asks first.

### Item

- An `Item` has a definition, a count in `[1, maxStack]`, its own values for attributes of its definition, and the content grid of a container, created with it.
- A stackable item overrides no attribute: `setAttribute` is then an `IllegalStateException`.
- It is in one place at most: cells of an inventory, a slot of an equipment, or nowhere. `getColumn` and `getRow` are an `IllegalStateException` outside an inventory.
- An item whose whole count went into other stacks has the count `0`: it is spent, and every call that places refuses it.

### Grid

- `new Inventory(columns, rows)`, each at least `1`, at most 4,096 cells (`Inventory.MAX_CELLS`), a fixed size. The cell `(0, 0)` is at the top left and rows go down. Items neither overlap, cross an edge nor turn.
- `getItems()` is in row-major order of the top-left cells.
- `canPlace`, `place` (an item that is nowhere) and `move` (an item of this inventory, whose own cells count as free) return `false` and change nothing when they refuse. `canPlace` also answers for an item of this inventory.
- The optional `ItemFilter` is asked by `canPlace`, `place`, `add` and `exchange`. `accepts(definition)` gives its answer alone, `true` without a filter: it promises no free cell.
- `exchange(held, column, row)` places an item that is nowhere and takes out the one item its cells hold, in one change. It returns what the caller holds afterwards: the item taken out, `null` when the cells were free, or `held` itself on a refusal (two items under it, an edge, the filter).

### Add and stacks

- `add(item)` pours a stackable count into the unfilled stacks of the same definition in row-major order, then places the rest at the first free rectangle in row-major order. It returns the count left, which the item keeps, nowhere. It never looks into the pockets.
- `merge(source, target)` returns the count moved, and removes a source emptied. The source is in this inventory or nowhere.
- `split(item, count)`, `count` in `[1, item count - 1]`, returns a new item that is nowhere.
- `count(definition)` adds the stacks, capped at the largest `int`. `take(definition, count)` is all or nothing, from the stacks in row-major order.

### Sort

- `sort()` first merges the stacks, then places the items again on the emptied grid, each at the first free rectangle in row-major order. The order is: height descending, width descending, category, definition id, count descending, and the former row-major order on a tie. `sort(comparator)` uses the order of the game.
- When an item does not fit, every item is back at its cell, the stacks stay merged, and the call returns `false`.
- The same content gives the same layout.

### Pockets and equipment

- `Item.getContent()` is the inventory of a container item, `null` for another item. It refuses every container item, and the categories the container does not accept. The content moves with the item.
- `Equipment.addSlot(name, categories)` declares a slot; an empty list accepts nothing. A slot holds one item, whatever its size.
- `equip(slot, item)` returns what the caller holds afterwards: the item replaced, `null` when the slot was free, or the item given when it is refused. `canEquip` asks without changing anything. `unequip` empties a slot.
- `Item.getEquipment()` and `getSlot()` tell where an item is worn.

### Listeners

- An `InventoryListener` hears an item added, removed (with the cell it covered), moved (with its cell before) and a count changed (with the count before). An `EquipmentListener` hears an item added and removed, with the slot.
- The events of a call come once the call is complete, on the same thread. A sort gives the stacks its merge changed or emptied, in their row-major order before it, then the moves in the order of the placement.
- A change made by a listener applies at once and is told after the current dispatch. A listener added or removed during a dispatch counts from the next one. An exception of a listener goes through, with the change applied and the events left dropped.

### Description

- `ItemDescriber.createDefault(catalog)` gives lines of text with a color: the name in the color of the quality; `label: value` for each attribute the item has, in the order of the catalog and in the color of the attribute; the description lines in the color of the descriptions.
- A number has at most two decimals, rounded half up, with a period and no trailing zero, whatever the locale.
- `ItemTexts` gives the texts of the game in place of those of the catalog (name, label, value, line, description), in the same order and colors.

### Save

- `InventoryWriter` and `InventoryReader` write and read an `Inventory` or an `Equipment` over the catalog of the game. The size of the grid, the filter and the slots stay in the code: the game creates an empty inventory or equipment, then reads into it. One that is not empty is an `IllegalArgumentException`.
- A read is all or nothing. An item, attribute or slot no longer declared, a count above the stack, cells taken or outside the grid, or a refusal of the filter is a `DefinitionException` at the line of the member.
- A read tells the listeners every item added in one dispatch.

### Refusals

A `null` argument, a cell outside the grid given to `getItemAt`, an item of another inventory given to `move`, `remove` or `split`, a slot not declared: `IllegalArgumentException`, nothing changed.

## API

Signatures: [`lionengine-inventory.txt`](../agent-pack/api/lionengine-inventory.txt).

| Type | Role | Example |
|---|---|---|
| `Inventory`, `Item`, `ItemFilter`, `InventoryListener` | the grid and its items | `InventoryExample`, `InventorySortExample` |
| `ItemDefinition`, `ItemDefinitionBuilder`, `ItemIcon` | a kind of item | `InventoryExample` |
| `ItemCatalog`, `ItemCatalogLoader`, `ItemQuality`, `ItemAttribute` | the definitions of a game | `ItemCatalogExample` |
| `ItemDescriber`, `ItemTexts`, `DescriptionLine` | description lines | `ItemCatalogExample` |
| `Equipment`, `EquipmentListener` | slots; pockets are `Item.getContent()` | `PocketExample` |
| `InventoryWriter`, `InventoryReader` | the save | `InventorySaveExample` |

## Files and formats

A member that a format does not know, except `comment`, is refused with its file, line and field.

### `lionengine.items`, version 1

- `qualities`, `attributes`, `descriptionColor` and `items` are required. The first two and the items are arrays of objects with an `id`.
- An item has `id`, `name`, `category`, `quality`, `icon`, and optionally `width`, `height`, `maxStack`, `container`, `attributes` (attribute id to a number or a text) and `description` (an array of lines).
- `icon` is an image key, or an object with `image`, `x`, `y`, `width` and `height`.
- A color is `#RRGGBB`, opaque, or `#AARRGGBB`.

### `lionengine.inventory`, version 1

- `items`: objects with `item` (the id), `count` (`1` by default), `attributes` (the values the item overrides), `content` (the items of a pocket), and either `column` and `row` or, for an equipment, `slot`.
- It is a whole document or a member of the save of the game.

### Reference content

The examples of this page and of [`inventory-ui.md`](inventory-ui.md) share one catalog, `inventory/items.json` of the resources of `examples` (ADR-0173). The tests of the module have their own copy.

| Id | Category | Cells | Stack | Quality and notes |
|---|---|---|---|---|
| `short_sword` | `weapon` | 1 by 3 | 1 | `magic`; `level` 4, `damage` 7 |
| `round_shield` | `shield` | 2 by 2 | 1 | `common`; `armor` 5 |
| `leather_armor` | `armor` | 2 by 3 | 1 | `rare`; `level` 6, `armor` 12 |
| `health_potion` | `potion` | 1 by 1 | 20 | `common` |
| `arrow` | `ammunition` | 1 by 1 | 99 | `common` |
| `scroll` | `paper` | 1 by 2 | 10 | `common` |
| `belt_pouch` | `pocket` | 2 by 2 | 1 | `common`; container of 4 by 2 cells accepting `potion` and `paper` |

The backpack has 10 columns and 4 rows; the equipment has the slots `weapon`, `shield` and `armor`.

## Lifecycle and threads

- Plain objects, collected with the game; nothing is closed. One thread at a time, the runtime thread in a game. A catalog and its definitions are immutable and may be shared.
- The queries (`canPlace`, `accepts`, `getItemAt`, `count`, walking `getItems()`) and the events allocate nothing.
- `inventory` depends on `core` and `resources` only: no `ecs`, renderer, input or platform module.

## Editor impact

`lionengine.items` publishes its schema and the editor validates it; no view of its own. A save is not a data file of a project.

## Tests

- `ItemDefinitionTest`, `ItemTest`, `InventoryTest`, `InventorySortTest`, `ContainerTest`, `EquipmentTest`, `ItemDescriberTest`: each rule and each refusal, the exact layouts of a sort, the order of the events, no allocation of the queries.
- `ItemCatalogTest`: every mistake of a file, with its line and field. `InventorySaveTest`: the round trip and the refusals of a save.
- `CatalogSchemaContractTest`, `InventorySchemaContractTest`: a file reads what its schema declares.
- One test per example, in `examples`.

## Not done

- No rotation of an item, weight, currency, trade, crafting or loot table, and no replication over the network (ADR-0170).
- No trait: a game that attaches an inventory to an object of a world writes its own.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 250
-->
