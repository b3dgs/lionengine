# ADR-0180 — A query of the filter of an inventory, and the exchange refused beforehand by the screen

- Status: ACCEPTED
- Date: 2026-12-04
- Decision makers: owner (answer to `OQ-205`: option A, recommended), for the choice; agent, for the signature, reviewed in the pull request of the batch and reversible by a superseding ADR
- Related requirements: `REQ-INV-002`, `REQ-INV-013`
- Open questions resolved: `OQ-205`
- Supersedes / superseded by: supersedes decision 5 of [ADR-0178](0178-inventory-ui-batch-2-pick-and-place-details.md) for the exchange (the trial removal and the approximate highlight) and the remark on `OQ-205` of decision 6 of [ADR-0179](0179-inventory-ui-batch-3-tooltip-and-demonstrator-details.md); the rest of both stays

## Context

The screen of `inventory-ui` exchanged a held item with the one item of the aimed cells by removing that item, placing the held one and putting the other back when the inventory refused the placement. The filter of an inventory (`ItemFilter`: the content of a pocket refusing pockets and the categories it does not list) could not be asked, so the highlight showed the accept color over an exchange the filter refuses, and the listeners of the inventory saw a removal and an addition of the other item. `OQ-205` asked for a query; the owner answered option A.

## Decision

1. **The query.** `Inventory.accepts(ItemDefinition)` returns the answer of the filter given at the creation, `true` for an inventory without a filter. Only the filter is asked: a `true` is no promise that `canPlace` succeeds. It changes nothing, allocates nothing, and a `null` definition is an `IllegalArgumentException`, as in the other queries. `canPlace` and the placements keep their own checks.
2. **The screen.** When the aimed cells hold one item that the held item does not stack on, the action is `EXCHANGE` only if `inventory.accepts(held definition)`, `REFUSE` otherwise: a press then changes nothing and the highlight is drawn in the refuse color. The exchange itself removes the other item, places the held one and holds the other: the trial and the put-back are gone, so the listeners of the inventory see nothing for a refused exchange. The held item comes from no cell of this inventory and the aimed cells hold the other item alone, so the placement cannot fail once the filter accepts it.
3. **The pouch of the demonstrator.** `InventoryDesktop` and its pouch panel use the same rule through the screen: an item the pouch refuses is highlighted in the refuse color, with no code of their own.

## Options considered

### Option A (taken)

The query on `Inventory`, the screen deciding beforehand. A small public method, no other cost, correct highlight, no spurious events.

### Option B

Keep the trial and the approximate highlight: no API, but a wrong color and events the game must tolerate.

## Consequences

- Positive consequences: the highlight tells the truth; a refused exchange is invisible to the inventory's listeners.
- Costs / constraints: one public method more (`@since 11.0.0`, the module being unreleased); the screen relies on the model's placement succeeding after the filter accepts, which holds as long as the aimed cells hold exactly one item.
- Impact on modules and APIs: `Inventory.accepts(ItemDefinition)`; `PointerTarget` and `InventoryUi` in `inventory-ui`, package-private and private code.
- Impact on tests and documentation (including Android/DEX compatibility): `InventoryTest.testAccepts`, `InventoryUiTest.testRefusedExchange`; the pages of `features/inventory.md` and `features/inventory-ui.md`, `api-index.md`, `traceability.md`, `open-questions.md`; no Android concern, plain Java.

## Validation

Option A answered by the owner on 2026-12-04 (`OQ-205`); the signature reviewed in the pull request of this batch. Tests: `InventoryTest.testAccepts` (without a filter, with one, a pocket refusing a pocket and a category it does not list, a `null` definition), `InventoryUiTest.testRefusedExchange` (the refused exchange highlighted in the refuse color, nothing changing, no event seen by the inventory, an accepted exchange in the accept color).
