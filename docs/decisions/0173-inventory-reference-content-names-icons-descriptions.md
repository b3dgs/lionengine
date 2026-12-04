# ADR-0173 — Inventory reference content: display names, icons, description lines and the quality of the belt pouch

- Status: ACCEPTED
- Date: 2026-12-04
- Decision makers: project owner (answer of 2026-12-04 to `OQ-204`: the recommended option A)
- Related requirements: `REQ-INV-001`, `REQ-INV-009`
- Open questions resolved: `OQ-204`
- Supersedes / superseded by: none. It completes the reference content of [`features/inventory.md`](../features/inventory.md) for decision 2 of [ADR-0172](0172-inventory-batch-1-grid-items-and-stacks-details.md)

## Context

The reference content of [`features/inventory.md`](../features/inventory.md) is the one catalog of every example and test of the inventory pages. It gave the belt pouch no quality, and no item a display name, an icon or description lines. A definition requires a name, a quality and an icon ([ADR-0172](0172-inventory-batch-1-grid-items-and-stacks-details.md) decision 2), and the reference catalog file of inventory batch 2 holds all of them, description lines included ([ADR-0170](0170-inventory-model-in-a-headless-module.md) decisions 3 and 13). Inventory batch 1 opened `OQ-204` and used these values as its own data in `InventoryExample`, leaving the pouch out.

## Decision

1. **Quality of the belt pouch.** `common`.
2. **Display names.** Written from the ids: `Short sword`, `Round shield`, `Leather armor`, `Health potion`, `Arrow`, `Scroll`, `Belt pouch`.
3. **Icons.** One image per item, the whole image, keyed `inventory/<id>.png` (for example `inventory/short_sword.png`), until [`features/inventory-ui.md`](../features/inventory-ui.md) ships the images of its demonstrator.
4. **Description lines.** One line per item; inventory batch 2 writes its text in the reference catalog file.

## Options considered

- **A — the values above (recommended, taken).** Names read from the ids, one icon key per item, one description line each; batch 2 writes the catalog without another question round.
- **B — the owner gives the values.** Same shape, the texts chosen by the owner.

## Consequences

- Positive consequences: the reference catalog file of batch 2 and the examples of both inventory pages share one complete content.
- Costs / constraints: the icon keys name images that `inventory-ui` ships later; the model loads nothing (ADR-0170 decision 2), so the examples of `inventory` do not need the files.
- Impact on modules and APIs: none.
- Impact on tests and documentation (including Android/DEX compatibility): the reference content table of [`features/inventory.md`](../features/inventory.md) gains the names, the icon keys and the quality of the pouch; `InventoryExample` of batch 1 already uses these names and keys; the pouch enters the tests and examples with batch 4 (pockets).

## Validation

ACCEPTED on 2026-12-04 with the owner's answer to `OQ-204` (option A). Applied by [`features/inventory.md`](../features/inventory.md) batch 2 (the reference catalog file and its description lines) and batch 4 (the belt pouch).
