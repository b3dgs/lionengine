# ADR-0171 — Inventory interface in a new module `inventory-ui`: panels, pick and place, tooltip

- Status: ACCEPTED
- Date: 2026-12-04
- Decision makers: project owner (answers of 2026-12-04 to `OQ-203`, `1ok 2ok 3ok 4ok 5ok 6ok 7ok 8ok`: the recommended option A of each point); proposal written by the agent at the owner's request of 2026-12-04
- Related requirements: `REQ-INV-011` to `REQ-INV-015` (VALIDATED on 2026-12-04)
- Open questions resolved: `OQ-203` (point 2, and point 1 for `inventory-ui`; the other points are in [ADR-0170](0170-inventory-model-in-a-headless-module.md))
- Supersedes / superseded by: none

## Context

The owner's request of 2026-12-04 (see [ADR-0170](0170-inventory-model-in-a-headless-module.md) for the model) asks for a customizable interface base with a background and clickable areas, items that are clicked to interact with them (move, throw away, equip), a sort reachable from the interface, a description shown when the mouse is over an item, with colored information, and an inventory that pops up from a shortcut, from a button, or stays in the heads-up display, as the game's design wants.

The engine has no interface toolkit. What exists and is reused: images and their cache (`ImageCache`, `Image`), render commands with a source rectangle, a tint, an opacity and a layer (`CommandBuffer`), a monospaced bitmap font (`BitmapFont`, ADR-0111), the one-pixel white texture technique of `ScreenFlash` for a plain color (ADR-0142), pointer positions in pixels of the logical frame and per-step press edges of actions (`InputState`, ADR-0035), on desktop and on Android where each finger is a pointer and there is no hover.

Constraints: no platform type; render commands only, so the interface is tested with the recording backend; no allocation while drawing a frame (ADR-0019); it must work with a mouse and by touch.

## Decision

Accepted on 2026-12-04: the owner took option A of each point of `OQ-203`, so every numbered point below stands as written.

1. **Module.** A new optional module `inventory-ui` (artifact `lionengine-inventory-ui`, root package `com.b3dgs.lionengine.inventory.ui`) depends on `inventory`, `graphics`, `render-api`, `resources` and `core`. It does not depend on `input-api`: the game hands it the pointer position and the presses of each update, read from its own actions, so that a mouse, a finger or a cursor moved by a gamepad drive it the same way. Nothing depends on it but `examples` and `showcase`.
2. **Units.** Every position and size is in pixels of the logical frame, origin at the top-left, Y downward, the unit of the pointer positions of `input-api`. Cells are those of ADR-0170.
3. **Panel layout.** A `PanelLayout` is immutable: a width and a height, an optional background image, and named areas of three kinds, each a rectangle relative to the top-left of the panel: a **grid area** (an id, its top-left, the size of a cell, an optional image drawn in every cell), a **slot area** (an id, a rectangle), and a **button area** (an id, a rectangle). Ids are unique in a layout. It is built in code or read from a definition file `"format": "lionengine.panel"`, `"version": 1`, with the same strict errors as the catalog. A grid area takes its number of columns and rows from the inventory bound to it, so one layout without a background serves a backpack of any size.
4. **Panel.** An `InventoryPanel` is a layout placed on the frame: a position the game sets, an inventory bound to each grid area, an equipment whose slot ids are those of the slot areas, visible or hidden. A hidden panel draws nothing and takes no press. A game opens it from an action (a shortcut), from a button area of another panel (a heads-up display is a panel with button areas and no grid), or leaves it always visible: the engine imposes none of the three. A panel loads its images through the `ImageCache` when it is created and releases them when it is closed.
5. **Screen.** An `InventoryUi` holds the panels in drawing order, the item held by the pointer, and the tooltip; one of them serves a backpack, a chest and an open pocket together, so that an item is carried from one to another. Each update the game calls it once with the pointer position, whether the pointer is inside the frame, and three flags: primary pressed, secondary pressed, split held. It returns whether the pointer is over a visible panel or an item is held, so that the game ignores the press for its world.
6. **Pick and place.** (`OQ-203` point 2.)
   - A primary press on an item with nothing held picks it up: it leaves its cells or its slot and follows the pointer. With the split flag on a stack of more than one, half of it (rounded up) is picked and the rest stays.
   - A primary press with an item held aims at the rectangle of cells centered under the pointer in the grid area there. No item in that rectangle: the held item is placed. One item of the same stackable definition: the held stack is poured into it, what does not fit stays held. One other item: the two are exchanged, the other becomes held. Two items or more, cells outside the grid, or a refusal of the model: nothing changes.
   - A primary press with an item held on a slot area equips it when the slot accepts it; the item it replaces becomes held.
   - A primary press with an item held outside every visible panel asks the game's listener to take it (to throw it on the ground or destroy it); if the listener declines, it stays held.
   - A primary press on a button area with nothing held tells the listener the panel and the id of the button: the game calls `sort()`, closes the panel, or does what the button means.
   - A secondary press on an item with nothing held tells the listener that the item is used: the game drinks the potion, equips the sword, or opens the panel of the pocket.
   - `cancel()` puts the held item back where it came from, or anywhere in the inventory it came from when that place is taken; if neither is possible it stays held and the call returns `false`. An update with an item held and no visible panel cancels by itself.
7. **Drawing.** `render(commands)` adds, for each visible panel in order: the background, the cell image of each grid cell, each item's icon at its cells (scaled to its rectangle of cells when the source differs), the count of each stack of more than one at the bottom-right of its rectangle, each equipped item centered in its slot area; then a highlight over the aimed rectangle while an item is held (one color when the press would do something, another when it would not); then the held item under the pointer; then the tooltip. Everything goes to layers from a base layer the game sets, above its own. A style object holds the two highlight colors, the font, its scale, the tooltip background color and padding. Drawing a frame allocates nothing.
8. **Tooltip.** With nothing held, the description of the item under the pointer (ADR-0170 point 13) is drawn beside the pointer on a plain background, one line per description line in its color, kept inside the frame. The lines are computed when the item under the pointer or its content changes, not every frame. By touch there is no hover: an inspect mode the game switches on makes a primary press show the description of the item pressed, and hide it on the next press, in place of picking it.
9. **Listener.** One `InventoryUiListener` receives the button presses, the items used and the items offered outside the panels, synchronously during the update call, on the runtime thread.
10. **Not in this decision.** Dragging with the button held; moving a cursor from cell to cell with a gamepad or the keys; animations, sounds and scrolling; text wrapping; a general-purpose interface toolkit. Each waits for a game need and a new question.
11. **Android.** Shared code like `inventory`; pointer 0 is the first finger, so pick and place work by taps.
12. **Delivery.** Batches, tests and examples are those of [`features/inventory-ui.md`](../features/inventory-ui.md), after the first two batches of `inventory`. The module is declared by its first batch.

## Options considered

### Interaction (`OQ-203` point 2)

- **A — pick and place by presses (recommended, taken).** A press picks, the item follows the pointer, a press places, exchanges or merges: the rule of Diablo II and its successors, the same by mouse and by taps, one state (the held item).
- **B — drag and drop.** Press, move with the button held, release. Natural by touch; a release outside or on a wrong cell needs a return rule, and a quick tap does nothing.
- **C — both: a press picks, a release over another cell places, a release over the same cell keeps the item held.** Pleases everyone; needs the release edges and the held state of the button too, and one more rule to test on every case above.

### Input dependency

- **A — the game hands the pointer and the presses (decided in point 1).** No dependency on `input-api`, any device, trivially tested.
- **B — the screen reads an `InputState` and two actions.** One line less in the game, one more dependency and a fixed device.

## Consequences

- Positive consequences: an inventory screen with data files and a few lines of game code; the same on desktop and Android; headless tests of every interaction.
- Costs / constraints: a second module; no hover by touch (the inspect mode); a monospaced font only, as everywhere in the engine.
- Impact on modules and APIs: new `inventory-ui`; nothing changes in the existing modules.
- Impact on tests and documentation (including Android/DEX compatibility): unit tests on the recording backend, an allocation test of the frame, a desktop demonstrator; `requirements.md` and `traceability.md` (`REQ-INV-011` to `REQ-INV-015`) now; the architecture documents and the API index with the first batch.

## Validation

ACCEPTED on 2026-12-04 with ADR-0170, from the owner's answers to `OQ-203` (`1ok 2ok 3ok 4ok 5ok 6ok 7ok 8ok`, option A of each point): no decision changed. `REQ-INV-011` to `REQ-INV-015` and [`features/inventory-ui.md`](../features/inventory-ui.md) are VALIDATED; its batch 1 starts after [`features/inventory.md`](../features/inventory.md) batches 1, 2 and 4.
