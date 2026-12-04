# ADR-0170 — Grid inventory model in a new headless module `inventory`

- Status: ACCEPTED
- Date: 2026-12-04
- Decision makers: project owner (answers of 2026-12-04 to `OQ-203`, `1ok 2ok 3ok 4ok 5ok 6ok 7ok 8ok`: the recommended option A of each point); proposal written by the agent at the owner's request of 2026-12-04
- Related requirements: `REQ-INV-001` to `REQ-INV-010` (VALIDATED on 2026-12-04)
- Open questions resolved: `OQ-203` (points 1 and 3 to 8; point 2 is in [ADR-0171](0171-inventory-panel-interaction-and-tooltip.md))
- Supersedes / superseded by: none

## Context

The owner asked on 2026-12-04 for a full inventory system: a backpack that is a grid of cells, items that occupy a rectangle of cells (2 by 3, 4 by 1), stackable items (papers, potions, ammunition), items that are themselves a small backpack (a pocket), a sort that frees space, descriptions with colored information (level, attributes, characteristics), and a customizable interface. The references named are Diablo II, Titan Quest, Torchlight II and Sacred. The request leaves the structure to the proposal: "something usable and logical", without unnecessary complexity.

The engine has nothing of the kind. What exists and is reused: definition files read by the strict JSON reader with a `format` and a `version` (ADR-0032), resources opened by key (ADR-0007), listeners called synchronously on the runtime thread (ADR-0018, ADR-0155), no allocation in hot paths (ADR-0019), colors written `#RRGGBB` or `#AARRGGBB` in definition files (the color templates of a sheet), the Java 21 level and the Android API 26 minimum of shared code (ADR-0044, ADR-0162). The interface is the subject of [ADR-0171](0171-inventory-panel-interaction-and-tooltip.md).

Constraints: a dedicated server (ADR-0038) and a test must be able to hold and change inventories without `graphics`, `render-api` or an input module; no public API without a game need (`AGENTS.md` section 2), so every point below traces to a line of the request or to a rule the references share.

## Decision

Accepted on 2026-12-04: the owner took option A of each point of `OQ-203`, so every numbered point below stands as written.

1. **Module.** A new optional headless module `inventory` (artifact `lionengine-inventory`, root package `com.b3dgs.lionengine.inventory`) depends on `core` and `resources` only. Nothing in the core graph depends on it; `inventory-ui` (ADR-0171), `examples` and `showcase` may. It does not depend on `ecs`: an inventory is plain data a game owns, and a game that wants one per object keeps it in a trait of its own. (`OQ-203` point 1.)
2. **Item definition.** An `ItemDefinition` is immutable and holds: an id (unique in its catalog), a display name, a category (a free text such as `potion` or `weapon`, used by filters, by the equipment slots and by the sort), a width and a height in cells (each at least 1), a maximum stack (at least 1; 1 means not stackable, the default), an optional container grid (columns, rows and the categories it accepts, all categories when the list is absent), a quality id, attribute values (a number or a text per attribute id), description lines, and an icon (the resource key of an image with an optional source rectangle in pixels; the model holds the key and the four numbers, it loads nothing). A definition that is both stackable and a container is refused.
3. **Catalog file.** An `ItemCatalog` holds the definitions, the qualities (an id, a display name, a color) and the attribute declarations (an id, a label, a color), in file order. It is built in code or read from a definition file `"format": "lionengine.items"`, `"version": 1`, through the strict JSON reader: an unknown field, a duplicate id, a quality or an attribute an item names without the catalog declaring it, a size or a stack below 1, or a malformed color is a `DefinitionException` with the file, the line and the field (`REQ-DEF-001`, `REQ-DEF-002`). A loader opens the file by key through the `Resources`, as `SheetLoader` and `BindingsLoader` do.
4. **Item.** An `Item` is one entry of an inventory: its definition, a count from 1 to the maximum stack, the values of the attributes this entry overrides (an item level, a durability), and, for a container definition, its own `Inventory` created with it. An item is in at most one place at a time: a cell rectangle of one inventory, one equipment slot, or nowhere (just created, picked up, or removed). A stackable item carries no attribute of its own, so that two stacks of one definition are always interchangeable.
5. **Grid.** An `Inventory` is a grid of `columns` by `rows` cells given at construction (each at least 1, at most 4,096 cells in all), fixed for its life. The cell `(0, 0)` is the top-left one, columns grow to the right and rows downward, like the pixels of the screen and unlike the rows of a tile map: an inventory is an interface grid, not a place in the world. An item at `(column, row)` covers `width` by `height` cells from that cell. Two items never share a cell and no item crosses an edge. Items are not rotated. (`OQ-203` point 3.)
6. **Placement.** `canPlace(item, column, row)` answers without changing anything and allocates nothing; `place` puts an item that is nowhere at a cell, `move` changes the cell of an item of this inventory (its own cells count as free), `remove` takes it out. A refused call (occupied or outside cells, an item already placed elsewhere, a category the filter refuses, a container rule of point 9) returns `false` and changes nothing; a null argument or an item of another inventory given to `move` or `remove` is an `IllegalArgumentException`. An inventory may carry a filter, a predicate on the definition, checked by every placement.
7. **Automatic add.** `add(item)` first pours the count of a stackable item into the stacks of the same definition that are not full, in row-major order of their top-left cell (rows from the top, columns from the left), then places what is left at the first free rectangle in the same row-major order. It returns the count that found no room (0 when everything is stored); the item given keeps that count and stays nowhere when it is not 0. The result depends only on the content, never on a hash order. `add` does not look into the container items of the inventory.
8. **Stacks.** `merge(source, target)` pours as much of one stack as fits into another of the same definition and returns the count moved; a source left empty is removed. `split(item, count)` takes `count` (from 1 to the count minus 1) out of a stack and returns it as a new item that is nowhere. `count(definition)` gives the total of a definition in the inventory, and `take(definition, count)` removes that many from its stacks in row-major order, all or nothing, for ammunition and consumables.
9. **Containers.** A container item owns a grid of its own, reached with `getContent()`. Moving the item moves its content. A container item is never placed inside the content of a container item: nesting stops at one level, which also rules out a cycle. Its accepted categories are checked like a filter. (`OQ-203` point 4.)
10. **Sort.** `sort()` repacks the inventory in three steps: stacks of one definition are merged (earlier stacks in row-major order filled first, emptied ones removed); the items are ordered by height descending, then width descending, then category, then definition id, then count descending, a tie keeping the previous row-major order; each is placed in that order at the first free rectangle of the emptied grid, row-major. If one item finds no room, every item goes back to the cell it had after the merge and the call returns `false`: a sort never loses, creates or changes an item. `sort(comparator)` takes the game's order in place of the default one. The same content always gives the same layout. (`OQ-203` point 5.)
11. **Equipment.** An `Equipment` is a set of named slots declared by the game, each with the categories it accepts. A slot holds at most one item, whatever its size in cells. `equip(slot, item)` puts an item that is nowhere in a slot and returns the item it replaces, or refuses and changes nothing; `unequip(slot)` takes it out. (`OQ-203` point 6.)
12. **Listeners.** An inventory and an equipment tell their listeners of an item added, removed, moved, and of a count changed, synchronously, on the calling thread, after the change is complete; a sort tells its moves once the whole layout is applied. Listeners follow ADR-0155: added and removed at any time, a listener added during a dispatch first called at the next one.
13. **Description.** An `ItemDescriber` turns an item into ordered lines, each a text and an ARGB color. The default one gives the name in the color of its quality, one line `label: value` per attribute in the order of the catalog declarations and in the attribute's color (the value of the item when it overrides the definition; a whole number without decimals, another number with at most two decimals and a period, whatever the locale), then the description lines in the catalog's description color. A game gives its own describer for another layout, more lines or translated text. (`OQ-203` point 7.)
14. **Threads and cost.** Everything is used on one thread, the runtime thread in a game. Queries (`canPlace`, the item at a cell, the counts, walking the items) allocate nothing. Changes may allocate (a split creates an item).
15. **Not in this decision.** Saving and loading the content of an inventory (the engine has no JSON writer and no save-file policy; every value is readable and an inventory is rebuilt with `place`, so a game saves it its own way, `OQ-203` point 8); replication over the network (a server changes inventories and tells its clients with game messages, ADR-0109); item rotation; weight, currency, trading, crafting, loot tables; translation of names and labels. Each waits for a game need and a new question.
16. **Android.** Shared code at the Java 21 level, collections and arrays of API 26 only, listed by the aggregator `pom.xml` so that the Android verification job dexes and lints it like the other shared modules.
17. **Delivery.** Batches, tests and examples are those of [`features/inventory.md`](../features/inventory.md). The module is declared by its first batch, which adds it to `architecture/modules.md`, `overview.md`, `interfaces.md`, `testing.md`, the glossary and the root `README.md`. Signatures and Javadoc are proposed by each batch and reviewed in its pull request.

## Options considered

### Modules (`OQ-203` point 1)

- **A — `inventory` headless, `inventory-ui` for the interface (recommended, taken).** A server and the tests use the model without graphics; the model has two dependencies. Cost: two modules to declare.
- **B — one module `inventory` holding the model and the interface.** One module, but a dedicated server and every model test pull `graphics` and `render-api`.
- **C — `inventory` headless and a general-purpose `ui` module (panels, buttons, tooltips for any menu) under the inventory interface.** The engine lacks a general interface toolkit, but none is asked for and its contract is far larger than this request; the panel of ADR-0171 is kept small enough to move there later.

### Item rotation (`OQ-203` point 3)

- **A — no rotation (recommended, taken).** The rule of Diablo II, Titan Quest and Torchlight II; icons are drawn once, the sort stays simple.
- **B — an item may be turned by a quarter.** Packs better; needs a rotated icon, a control to turn the held item and a harder sort.

### Containers (`OQ-203` point 4)

- **A — one level (recommended, taken).** A pocket holds items but never another pocket: no cycle check, no depth limit, an interface with at most two grids for one item.
- **B — any depth up to a limit, cycles refused.** Bags in bags; more rules and a harder interface for a case the request does not name.

### Sort (`OQ-203` point 5)

- **A — tallest first, then the game's comparator when given (recommended, taken).** Tall items placed first leave rows of small cells for the small ones.
- **B — a fixed order by category then size.** Reads better, packs worse.

### Equipment (`OQ-203` point 6)

- **A — `Equipment` in the module (recommended, taken).** The request names "equip" among the interactions, and every reference has slots beside the backpack.
- **B — left to each game.** Smaller module; every game writes the same slots and the interface cannot draw them.

### Description data (`OQ-203` point 7)

- **A — attributes and qualities declared in the catalog, with a default describer a game can replace (recommended, taken).** Colored descriptions with no code; full control when wanted.
- **B — a describer callback only, no attribute data.** Smaller format; every game writes its own item data beside the catalog.

### Saving (`OQ-203` point 8)

- **A — not now (recommended, taken).** No writer and no save policy exist; the model is fully readable.
- **B — a content file read and written by the module.** Needs a JSON writer in `core` and a save-file decision first: a separate ADR.

## Consequences

- Positive consequences: a tested inventory any game can use, on a server as well; item data in one definition file.
- Costs / constraints: one new module to declare and keep under the Android job; the default sort is a heuristic, so a full grid that a perfect packing could sort may be left as it is (the call then returns `false`).
- Impact on modules and APIs: new `inventory`; nothing changes in the existing modules.
- Impact on tests and documentation (including Android/DEX compatibility): unit tests of every rule above, an allocation test of the queries, one example per batch; `requirements.md` and `traceability.md` (`REQ-INV-001` to `REQ-INV-010`), `engine-features.md`, `roadmap.md`, `features/README.md` now; `modules.md`, `overview.md`, `interfaces.md`, `testing.md`, `glossary.md`, `api-index.md` and the root `README.md` with the first batch.

## Validation

ACCEPTED on 2026-12-04 with the owner's answers to `OQ-203` (`1ok 2ok 3ok 4ok 5ok 6ok 7ok 8ok`, option A of each point): no decision changed. `REQ-INV-001` to `REQ-INV-010` and [`features/inventory.md`](../features/inventory.md) are VALIDATED; its batch 1 may start. Each batch proves its part of the decision with the tests and the example the feature page names.
