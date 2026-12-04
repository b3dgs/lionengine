# ADR-0172 — Inventory batch 1: the API of the grid, the items and the stacks, and the details the page leaves open

- Status: ACCEPTED
- Date: 2026-12-04
- Decision makers: agent, under the delegation of inventory batch 1 (new signatures implementing the VALIDATED [`features/inventory.md`](../features/inventory.md), `AGENTS.md` section 3), reviewed in the pull request of the batch and reversible by a superseding ADR
- Related requirements: `REQ-INV-001` (the definition part), `REQ-INV-002`, `REQ-INV-003`, `REQ-INV-004`, `REQ-INV-010`
- Open questions resolved: none; opens `OQ-204` (the reference content lacks a quality for the belt pouch, and names, icons and description lines for every item)
- Supersedes / superseded by: none. It applies decisions 1, 2 and 4 to 8, 14 and 16 of [ADR-0170](0170-inventory-model-in-a-headless-module.md)

## Context

[ADR-0170](0170-inventory-model-in-a-headless-module.md) and the feature page state the rules of the grid, the items and the stacks, and leave the signatures to the batch. Writing them meets details neither states: which values of a definition built in code are required, what a read of an absent value does, what `canPlace` answers for an item already in the inventory, what an item becomes once its whole count went into other stacks, and which items `move`, `remove`, `merge` and `split` take. Each detail below is the smallest choice that keeps the rules of the page; none adds a behavior the page excludes.

## Decision

1. **Types.** Package `com.b3dgs.lionengine.inventory`: `ItemFilter` (functional interface, `accepts(ItemDefinition)`), `ItemDefinition`, `ItemDefinitionBuilder` (a top-level class, like `BindingsBuilder` and `ReplicationSchemaBuilder`: a nested builder of this size breaks the 40-line limit of Sonar rule S2972 on inner classes), `Item`, `Inventory`. No other public type.
2. **Definition built in code.** `new ItemDefinitionBuilder(id)`, then `name`, `category`, `quality` and `icon(key)` or `icon(key, x, y, width, height)` are required: `build()` throws `IllegalStateException` naming the first missing one. `size(width, height)` (default `DEFAULT_WIDTH` = `DEFAULT_HEIGHT` = 1), `maxStack` (default `DEFAULT_MAX_STACK` = 1), `container(columns, rows)` or `container(columns, rows, accepts)`, `attribute(id, double)`, `attribute(id, String)` and `description(line)` are optional. A setter checks its own values (`IllegalArgumentException`, nothing changed) and replaces the value of an earlier call; an attribute keeps the place of its first call; `description` appends a line. `build()` also refuses a stackable container (`IllegalStateException`). The builder can go on after `build()`; the definition copies what it holds.
3. **Texts.** The id, the name, the category, the quality, the icon key, an attribute id and an accepted category are given and not empty; a description line and a text value are given and may be empty.
4. **Container and icon.** A container grid follows the grid rule of decision 5 of ADR-0170 (each side at least 1, at most `Inventory.MAX_CELLS` = 4,096 cells), as its content will be an inventory (batch 4). Without a list it accepts every category (`hasContainerAccepts()` false, `getContainerAccepts()` `null`); an empty list accepts none, like an equipment slot. An icon rectangle has `x` and `y` at least 0 and a width and a height at least 1.
5. **Absent values.** An absent object is `null` with a `has...` check (`Item.getInventory()`, `ItemDefinition.getContainerAccepts()`, `Inventory.getItemAt` of a free cell); an absent number is an `IllegalStateException` (`Item.getColumn()` and `getRow()` of an item in no inventory, the container size of a definition that is not a container, the icon rectangle of a whole image). Reading an attribute that is absent or of the other kind (`getNumber` of a text) is an `IllegalArgumentException`.
6. **Attributes of an item.** An item overrides only an attribute its definition has (`IllegalArgumentException` otherwise), with a number or a text whatever the kind of the definition's value (an unidentified item may show a text level); `isOverridden(id)` tells which values are its own, so that a game saves them. A stackable item overrides none (`IllegalStateException`, decision 4 of ADR-0170).
7. **Same definition.** Two items stack when they share the same `ItemDefinition` object; a definition has no equality of its own. Within one catalog ids are unique, so this is the same as equal ids.
8. **`canPlace`.** For an item that is nowhere it answers as `place`; for an item of this inventory as `move`, its own cells counting as free; for an item of another inventory or a spent one it answers `false`. It is the one query an interface needs while an item is held or moved.
9. **Spent item.** An item whose whole count went into other stacks (`add`, `merge`) or was taken (`take`) has the count 0, is nowhere, and is refused by every placement (`canPlace` and `place` answer `false`, `add` returns 0, a merge from it moves 0): a game that keeps a reference to it cannot duplicate items.
10. **Which items a call takes.** `move`, `remove` and `split` take an item of this inventory; any other item (nowhere, or in another inventory) is an `IllegalArgumentException`. `remove` therefore has no refusal and returns nothing. `place` and `add` take an item that is nowhere; an item already in an inventory, this one included, is refused: `place` returns `false`, `add` returns the whole count, and nothing changes. `merge(source, target)` takes a target of this inventory and a source of this inventory or nowhere (the stack held by the pointer, ADR-0171); a source in another inventory is an `IllegalArgumentException`. A merge of the same item, of two definitions, into a full target or from a spent source moves 0.
11. **Counts.** `split` takes a count from 1 to the count minus 1 and `take` a count of at least 1; another count is an `IllegalArgumentException`. `count(definition)` returns `Integer.MAX_VALUE` when the sum is larger (a stack of `Integer.MAX_VALUE` is allowed, and counts stay `int`, as the page states).
12. **Walking the items.** `getItems()` is a live unmodifiable view, in row-major order of the top-left cells (rows from the top, then columns), kept in that order by every change. `add` and `take` walk it to find the stacks in the order the page states; a game walks it with an index, without allocation.
13. **Dependencies.** The POM declares `core` and the `core` test JAR (for `AllocationMeasure`) only; `resources`, allowed by decision 1 of ADR-0170, is declared by batch 2 with the catalog loader that uses it.

## Options considered

- `canPlace` for an item of this inventory: **A (taken) the answer of a move**, one query for every held or moved item; B `false`, as `place` refuses it, which leaves no query for a move.
- An emptied item: **A (taken) count 0 and refused by every placement**; B its last count kept, which lets a game place it again and duplicate the stack.
- `remove` of an item that is not in this inventory: **A (taken) an `IllegalArgumentException`**, as the page states for an item of another inventory; B `false` for an item that is nowhere, two answers for one caller mistake.
- Required values of a definition built in code: **A (taken) the name, the category, the quality and the icon required**, as the page lists no default for them; B a default taken from the id, a value the page does not state.

## Consequences

- Positive consequences: a game holds items in a grid with stacks, on a server or in a test; batches 2 to 4 add the catalog, the sort, the listeners, the pockets and the equipment to these five types.
- Costs / constraints: five public types; an item emptied into another stack stays as a spent object the game drops.
- Impact on modules and APIs: new module `inventory` (artifact `lionengine-inventory`) on `core`; `examples` depends on it. No existing module changes.
- Impact on tests and documentation (including Android/DEX compatibility): `ItemDefinitionTest`, `ItemTest`, `InventoryTest` (with the allocation test of the queries, 0 bytes), `InventoryExampleTest`; the module is shared code at the Java 21 level, listed by the aggregator `pom.xml`, so the Android verification job dexes and lints it ([`android-compatibility.md`](../android-compatibility.md)).

## Validation

Details decided by the agent under the delegation of inventory batch 1, reviewed in its pull request. Tests: `ItemDefinitionTest`, `ItemTest`, `InventoryTest`, `InventoryExampleTest`.
