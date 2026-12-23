# Feature: grid inventory (module `inventory`)

**Status: VALIDATED** (owner answers of 2026-12-04 to `OQ-203`, the recommended option of each point; [ADR-0170](../decisions/0170-inventory-model-in-a-headless-module.md))

- Owner: project owner
- Roadmap phase: Phase 5 (optional module)
- Affected modules: `inventory` (new), `examples`
- Requirements: `REQ-INV-001` to `REQ-INV-010`, `REQ-INV-016` (the saved inventory, ADR-0477)
- Applicable ADRs: [`ADR-0170`](../decisions/0170-inventory-model-in-a-headless-module.md) (ACCEPTED), [`ADR-0032`](../decisions/0032-definition-files-registry-ids-resource-providers-dependency-policy.md) (definition files), [`ADR-0019`](../decisions/0019-loading-resource-policy-and-memory.md) (no allocation in hot paths), [`ADR-0155`](../decisions/0155-conventions-closing-listeners-since-module-names-and-threads.md) (listeners), [`ADR-0044`](../decisions/0044-java-21-shared-level-and-api-21-constraints.md), [`ADR-0162`](../decisions/0162-android-minimum-api-26.md)
- Open questions involved: none open; `OQ-203` (points 1 and 3 to 8) resolved on 2026-12-04, option A of each point

## Objective

Give a game the backpack of an action role-playing game: a grid of cells, items that take a rectangle of cells, stacks, pockets, equipment slots, a sort and colored descriptions, as plain data usable in a game, on a server and in a test. The interface that shows it is [`inventory-ui.md`](inventory-ui.md).

## Out of scope

Drawing and pointer handling ([`inventory-ui.md`](inventory-ui.md)); replication over the network; item rotation; weight, currency, trading, crafting, loot tables; translation; attaching an inventory to an object of a world (a game keeps it in a trait of its own). Each waits for a game need and a new question (ADR-0170 decision 15).

## Expected behavior

Every rule below is a decision of ADR-0170 (number in brackets), accepted with the owner's answers to `OQ-203`.

- **Item definition [2].** Immutable: `id`, `name`, `category` (free text), `width` and `height` in cells (each at least 1, default 1), `maxStack` (at least 1, default 1 = not stackable), optional container (`columns`, `rows`, optional `accepts`, a list of categories; absent = every category), `quality` (id of a quality of the catalog), `attributes` (attribute id to a number or a text), `description` (lines of text), `icon` (image resource key, optional source rectangle `x`, `y`, `width`, `height` in pixels; the whole image when absent). Stackable and container together: refused.
- **Catalog [3].** Definitions, qualities (`id`, `name`, `color`) and attribute declarations (`id`, `label`, `color`), each kept in file order; a description color. Colors are written `#RRGGBB` or `#AARRGGBB`. File: `"format": "lionengine.items"`, `"version": 1`, members `qualities`, `attributes`, `descriptionColor`, `items`, and `comment` at every level; any other member is an error. Refused with file, line and field: an unknown member, a duplicate id, an undeclared quality or attribute, a size or stack below 1, a container that is stackable, a malformed color, a version above 1. A definition asked by an unknown id is an `IllegalArgumentException`.
- **Item [4].** A definition, a count in `[1, maxStack]`, attribute values overriding the definition's (not allowed on a stackable item: `IllegalStateException`), and the content grid of a container. In at most one place: cells of one inventory, one equipment slot, or nowhere.
- **Grid [5].** `columns` by `rows`, each at least 1, at most 4,096 cells, fixed. Cell `(0, 0)` top-left, rows downward. No overlap, nothing across an edge, no rotation.
- **Placement [6].** `canPlace`, `place` (item nowhere), `move` (item of this inventory, its own cells free), `remove`. A refusal returns `false` and changes nothing. An optional filter on the definition is checked by `canPlace`, `place` and `add`.
- **Automatic add [7].** Stackable count poured into the unfilled stacks of the definition in row-major order, the rest placed at the first free rectangle in row-major order. Returns the count left (the item keeps it and stays nowhere when not 0). Never looks into container items.
- **Stacks [8].** `merge(source, target)` returns the count moved, removes an emptied source; `split(item, count)` with `count` in `[1, item count - 1]` returns a new item nowhere; `count(definition)`; `take(definition, count)` all or nothing, from the stacks in row-major order.
- **Sort [10].** Merge the stacks; order by height descending, width descending, category, definition id, count descending, ties in previous row-major order (or the game's comparator); first free rectangle row-major on the emptied grid; all or nothing: on a failure every item is back at its cell after the merge and the call returns `false`.
- **Containers [9].** `getContent()` is the pocket's own inventory; a container item is refused by the content of any container item; `accepts` is checked like a filter. The content moves with the item.
- **Equipment [11].** Named slots with accepted categories (an empty list accepts none; the game lists them); one item per slot whatever its size; `equip` returns the replaced item or refuses; `unequip`; the item of a slot.
- **Listeners [12].** Item added, removed, moved, count changed, for an inventory and an equipment, synchronous, after the change; a sort reports its moves at its end.
- **Description [13].** `ItemDescriber` gives the lines (text, ARGB color) of an item; the default: name in the quality color, `label: value` per attribute in declaration order (the item's value over the definition's; whole numbers without decimals, others with at most two decimals and a period), then the description lines in the description color. An `ItemTexts` of the game gives the texts of these lines in its place, in the same order and colors: the name, the label, the value, the line made of both, the description ([ADR-0467](../decisions/0467-widgets-a-game-can-extend-and-the-input-adapter-of-ui.md)).
- **Saved content** (`REQ-INV-016`, [ADR-0477](../decisions/0477-the-inventory-interface-on-ui-a-saved-inventory-and-one-debug-drawing.md)). `InventoryWriter` and `InventoryReader` write and read an `Inventory` or an `Equipment` over the catalog of the game, in the format `lionengine.inventory`, version 1, a whole document or a member of the save of the game. The game creates the empty inventory with its size, its filter or its slots; a read is all or nothing, and what the catalog no longer declares is a `DefinitionException` that names it, with the line.
- **Errors.** A null argument, an index out of the grid given to a read, an item of another inventory given to `move` or `remove`: `IllegalArgumentException`, nothing changed.

### Reference content of the examples and tests

One catalog, used by every example of this page and of [`inventory-ui.md`](inventory-ui.md), so that a reader compares them:

| Id | Name | Category | Cells | Stack | Notes |
|---|---|---|---|---|---|
| `short_sword` | Short sword | `weapon` | 1 by 3 | 1 | quality `magic`; attributes `level` 4, `damage` 7 |
| `round_shield` | Round shield | `shield` | 2 by 2 | 1 | quality `common`; attribute `armor` 5 |
| `leather_armor` | Leather armor | `armor` | 2 by 3 | 1 | quality `rare`; attributes `level` 6, `armor` 12 |
| `health_potion` | Health potion | `potion` | 1 by 1 | 20 | quality `common` |
| `arrow` | Arrow | `ammunition` | 1 by 1 | 99 | quality `common` |
| `scroll` | Scroll | `paper` | 1 by 2 | 10 | quality `common` |
| `belt_pouch` | Belt pouch | `pocket` | 2 by 2 | 1 | quality `common`; container of 4 by 2 cells accepting `potion` and `paper` |

Qualities `common` (white), `magic` (blue), `rare` (yellow). Each item has one icon, the whole image keyed `inventory/<id>.png` (`inventory/short_sword.png`), until [`inventory-ui.md`](inventory-ui.md) ships the images of its demonstrator, and one description line, written by batch 2 in the reference catalog file ([ADR-0173](../decisions/0173-inventory-reference-content-names-icons-descriptions.md)). The backpack is 10 columns by 4 rows; the equipment has the slots `weapon`, `shield` and `armor`.

## Envisaged APIs / contracts

Package `com.b3dgs.lionengine.inventory`. Names proposed; signatures and Javadoc are written by each batch and reviewed in its pull request.

| Type | Role | Batch |
|---|---|---|
| `ItemDefinition` | immutable definition, built in code by a builder or read by the catalog | 1 |
| `Item` | an entry: definition, count, own attribute values, content of a container | 1 (content: 4) |
| `Inventory` | the grid: placement, add, stacks, sort, listeners, the query of the filter (`accepts`, follow-up of `OQ-205`), `exchange` (ADR-0467) | 1 (sort, listeners: 3) |
| `ItemFilter` | predicate on a definition | 1 |
| `ItemCatalog`, `ItemCatalogLoader` | definitions, qualities and attributes; `FORMAT`, `VERSION`; read from a parsed file, loaded by key | 2 |
| `ItemQuality`, `ItemAttribute` | a quality and an attribute declaration | 2 |
| `ItemDescriber`, `ItemTexts`, `DescriptionLine` | description lines; the default describer and the texts of a game | 2 (`ItemTexts`: ADR-0467) |
| `ItemIcon` | the image of an item and its optional rectangle | ADR-0477 |
| `InventoryWriter`, `InventoryReader` | the content of an inventory or of an equipment in a save | ADR-0477 |
| `InventoryListener` | changes of an inventory | 3 |
| `Equipment`, `EquipmentListener` | named slots | 4 |

## Batches (order)

`OQ-203` is answered and ADR-0170 is ACCEPTED (2026-12-04): batch 1 may start. Each batch reads this page (the sections named), ADR-0170 (the decisions named) and the files listed; its report ends with the prompt of the next one.

1. **The grid and the items** (`REQ-INV-002`, `REQ-INV-003`, `REQ-INV-004`, `REQ-INV-010`, the definition part of `REQ-INV-001`). Declares the module (aggregator `pom.xml`, `package-info.java`, the module lists of the Android Gradle build, `modules.md`, `overview.md`, `interfaces.md`, `testing.md`, the glossary, the root `README.md`), then `ItemDefinition` built in code, `Item`, `ItemFilter`, `Inventory` with placement, automatic add and stacks. Depends on: nothing. Read: "Expected behavior" (item definition, item, grid, placement, automatic add, stacks, errors) and the reference content; ADR-0170 decisions 1, 2, 4 to 8, 14, 16; `lionengine-pathfinding` (its `pom.xml`, `package-info.java`, `GridDistances` and `GridDistancesTest` for the shape of a small headless module and its allocation test); the commit that declared `pathfinding` for the list of files a new module touches; `examples/pathfinding/PathExample` and its test. Acceptance: `InventoryTest`, `ItemTest`, `ItemDefinitionTest` cover every rule and refusal; an allocation test of `canPlace`, the item at a cell and the counts reports zero; `InventoryExample` fills the reference backpack and prints its cells; `check-modules.py` and the Android job pass with the new module. Model: Opus, effort `xhigh` (first public API of a module).
2. **The catalog file and the descriptions** (`REQ-INV-001`, `REQ-INV-009`). `ItemCatalog`, `ItemCatalogLoader`, `ItemQuality`, `ItemAttribute`, `ItemDescriber`, `DescriptionLine`. Depends on: batch 1. Read: "Expected behavior" (catalog, description); ADR-0170 decisions 3 and 13; `graphics/SheetLoader` and `SheetLoaderTest` (a loader by key and its refusals), `input/Bindings.read` and `BindingsLoader`; `examples/graphics/SheetLoaderExample`. Acceptance: `ItemCatalogTest` reads the reference catalog and refuses each mistake with its file, line and field; `ItemDescriberTest` checks the default lines and colors of the short sword with an overridden level; `ItemCatalogExample` loads the reference catalog file of the examples and prints the description of each item. Model: Opus, effort `high`.
3. **The sort and the listeners** (`REQ-INV-005`, `REQ-INV-007`). `Inventory.sort()`, `sort(comparator)`, `InventoryListener`. Depends on: batch 1. Read: "Expected behavior" (sort, listeners); ADR-0170 decisions 10 and 12; `Inventory` and its tests; the listener rules of ADR-0155 and one existing listener list (`ecs` `ObjectListener` handling). Acceptance: `InventorySortTest` checks the exact layout of the reference backpack after a sort, that a fragmented backpack refusing the leather armor takes it after a sort, that a failed sort leaves every item at its cell, that two sorts in a row give the same layout, and the order of the listener calls; `InventorySortExample` prints the backpack before and after. Model: Opus, effort `high` (exact layouts to derive).
4. **Pockets and equipment** (`REQ-INV-006`, `REQ-INV-008`). The content of a container item, the nesting and `accepts` rules, `Equipment`, `EquipmentListener`. Depends on: batches 1 and 3. Read: "Expected behavior" (containers, equipment); ADR-0170 decisions 9 and 11; `Inventory`, `Item` and their tests. Acceptance: `ContainerTest` (content created with the item, kept across moves, a pocket refused in a pocket, categories refused), `EquipmentTest` (accepted and refused categories, the replaced item returned, listeners); `PocketExample` stores potions in the belt pouch and equips the sword. Model: Opus, effort `high`.

## Lifecycle and concurrency

Catalogs, inventories and items are plain objects created by the game and collected with it; nothing is closed. One thread at a time (the runtime thread in a game); listeners are called on the calling thread. A catalog is immutable once built and may be shared.

## Units and Android/DEX compatibility

Cells, counts (`int`); attribute numbers (`double`); colors (`int`, packed `0xAARRGGBB`). No time, no meter. Shared code at the Java 21 level with the collections and arrays of API 26, checked by the Android verification job like every shared module ([`../android-compatibility.md`](../android-compatibility.md)); no new dependency.

## Dependencies

`core` (JSON reader, definition exception) and `resources` (the catalog loader); the `core` test JAR in test scope for the allocation measure. Forbidden: `ecs`, `graphics`, `render-api`, any input, platform or frontend module.

## Tests

- Unit tests: those named in the batches; every refusal has its test.
- Contract tests: none (single implementations).
- Integration tests: the examples run by the build (`InventoryExampleTest`, `ItemCatalogExampleTest`, `InventorySortExampleTest`, `PocketExampleTest`).
- Platform/performance tests: allocation test of the queries (`AllocationMeasure`); none on a device beyond the Android job.

## State

Each batch records here what it delivered, with its date, ADR and the gaps it found.

- Batch 1, the grid and the items (2026-12-04, [ADR-0172](../decisions/0172-inventory-batch-1-grid-items-and-stacks-details.md)): the module `inventory` is declared (on `core`; `resources` joins with the catalog loader of batch 2); `ItemDefinition` built in code with `ItemDefinitionBuilder`, `Item`, `ItemFilter` and `Inventory` with placement, automatic add and stacks. `ItemDefinitionTest`, `ItemTest` and `InventoryTest` cover every rule and refusal; the allocation test of the queries (a placement asked, the item at a cell, the counts, walking the items) reports 0 bytes; `InventoryExample` fills the reference backpack and logs its cells. ADR-0172 records the details the page leaves open: the values a definition built in code requires, `canPlace` for an item of the inventory, the spent item (count 0 once its whole count went into other stacks), which items each call takes, and the count above the largest `int`. The reference content lacked the quality of the belt pouch and the names, icons and description lines of the items (`OQ-204`); [ADR-0173](../decisions/0173-inventory-reference-content-names-icons-descriptions.md) completes it (the owner's answer, the same day). The tests and the example of batch 1 leave the pouch out.
- Batch 2, the catalog file and the descriptions (2026-12-04, [ADR-0174](../decisions/0174-inventory-batch-2-catalog-file-and-descriptions-details.md)): `ItemCatalog` (built in code or read from a `lionengine.items` file), `ItemCatalogLoader` (by key through the `Resources`, which the module now depends on), `ItemQuality`, `ItemAttribute`, `ItemDescriber` with its default implementation (`ItemDescriber.createDefault`) and `DescriptionLine`; the reference catalog file of the examples, `inventory/items.json`, holds the seven reference items with the belt pouch and one description line each. `ItemCatalogTest` reads it and refuses each mistake with its file, line and field; `ItemDescriberTest` checks the lines and colors of the short sword with an overridden level and the number formats whatever the locale; `ItemCatalogExample` loads the file and logs the description of each item. ADR-0174 records the file layout (arrays of objects with an `id`, the four root members required, an icon as a key or an object with its rectangle), the half-up rounding of the numbers, and the values the page left open, reported as gaps: the colors of the qualities (named in words only), the labels and colors of the attributes, and the description color.
- Batch 3, the sort and the listeners (2026-12-04, [ADR-0175](../decisions/0175-inventory-batch-3-sort-and-listeners-details.md)): `Inventory.sort()` and `sort(comparator)` (a `java.util.Comparator<Item>`), `addListener` and `removeListener` with `InventoryListener` (item added, removed with the cell it covered, moved with its previous cell, count changed with the previous count). `InventorySortTest` checks the layout of the reference backpack after a sort (`AAWSSSSLRP`, `AAWSSSSLP.`, `AAW.......`, empty last row), a backpack fragmented by five potions that refuses the leather armor and takes it after the sort, a failed sort on a grid of 4 by 5 cells (every item back at its cell, the potions merged), that a second sort moves nothing, the game's order, the order of the events of each call, a listener added or removed during a dispatch, a change made by a listener, a listener exception, and no allocation per event; the allocation test of the queries still reports 0 bytes; `InventorySortExample` logs the backpack before and after the sort. ADR-0175 records the details the page leaves open, reported as gaps: the names of the registration methods, what each event carries, that every call reports its events once complete and in which order (a sort: the stacks its merge changed or emptied, in the row-major order before it, then its moves in the order of the placement), that the events of one call are one dispatch, that a change made by a listener is applied at once and reported after the current dispatch, and that a listener exception propagates with the change applied.
- Batch 4, pockets and equipment (2026-12-04, [ADR-0176](../decisions/0176-inventory-batch-4-pockets-and-equipment-details.md)): `Item.getContent()` (the inventory of a container item, created with it, `null` for another item), whose filter refuses every container item and the categories the container does not list; `Equipment` (`addSlot(slot, categories)`, `getSlots`, `getAccepts`, `getItem`, `canEquip`, `equip`, `unequip`) and `EquipmentListener` (item added, item removed, with the slot name); `Item.hasEquipment`, `getEquipment` and `getSlot`; an inventory refuses an item in a slot as an item of another inventory. `ContainerTest` checks the content created with the item and kept across moves, inventories, a slot and sorts, a pocket refused in any pocket, the refused categories and an empty list, and that the backpack never looks into its pockets; `EquipmentTest` checks the slots and their refusals, accepted and refused categories, the replaced item returned, an item already placed, in another slot or spent refused, the unequip, the order of the events, the registration and a change during a dispatch, a listener exception and no allocation; the allocation test of the queries, now with a pocket content, still reports 0 bytes; `PocketExample` stores the potions and the scrolls in the belt pouch, refuses the arrows and a second pouch, equips the sword once out of the backpack and moves the pouch with its content. ADR-0176 records the details the page leaves open, reported as gaps: how the slots are declared, that `equip` returns the item given when it refuses (what the caller holds afterwards), the query `canEquip` the interface needs, how an item tells which slot holds it, and that an equipment reports two events only (added, removed): no call of an equipment moves an item between slots or changes a count, which ADR-0170 decision 12 and `REQ-INV-007` name for it. The inventory model of this page is complete; the interface is [`inventory-ui.md`](inventory-ui.md).
- Follow-up, the query of the filter (2026-12-04, [ADR-0180](../decisions/0180-inventory-filter-query-and-refused-exchange.md), owner answer to `OQ-205`): `Inventory.accepts(ItemDefinition)` returns the answer of the filter, `true` without a filter, and asks nothing else (the cells, the count and the origin of an item are not looked at, so it is no promise that `canPlace` succeeds); it changes nothing and allocates nothing. `InventoryTest.testAccepts` covers an inventory without a filter, with one, a pocket refusing a pocket and a category it does not list, and a `null` definition.
- 2026-12-22, review ([ADR-0467](../decisions/0467-widgets-a-game-can-extend-and-the-input-adapter-of-ui.md)): `Inventory.exchange(held, column, row)` places an item and takes out the one its cells hold in one change, and returns what the caller holds afterwards; `ItemTexts` and `ItemDescriber.createDefault(catalog, texts)` give the descriptions in the language of the player (Grim Hollow uses them). Nothing is removed. Open: saving an inventory (`OQ-298`), its resource keys (`OQ-299`).
- 2026-12-23, follow-up of the review ([ADR-0477](../decisions/0477-the-inventory-interface-on-ui-a-saved-inventory-and-one-debug-drawing.md), `REQ-INV-016`): `InventoryWriter` and `InventoryReader` save an inventory or an equipment over the catalog, in the format `lionengine.inventory` version 1, a whole document or a member of the save of the game (example `InventorySaveExample`); the size of the grid, the filter and the slots stay in the code of the game. `ItemDefinition.getIcon()` gives an `ItemIcon`, a `ResourceKey` with an optional rectangle, in place of a text and four getters. Editor impact: none, a save is not a data file of a project; an invalid icon key is now refused by the reader of `lionengine.items`. Closes `OQ-298` and `OQ-299`.

## Acceptance criteria

- [x] Requirements covered.
- [x] API reviewed in the pull request.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Headless example, `api-index.md` entry, traceability matrix, `docs/features/README.md` and `docs/engine-features.md` (capability bullets and state) updated.
- [x] No forbidden coupling.
- [x] Android/DEX compatibility verified.

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 250
phase: 5
modules: `inventory` (new)
requirements: REQ-INV-001 to REQ-INV-010, REQ-INV-016
batches: 4
done: all: 1 (2026-12-04, ADR-0172), 2 (2026-12-04, ADR-0174), 3 (2026-12-04, ADR-0175), 4 (2026-12-04, ADR-0176)
remaining: none
-->
