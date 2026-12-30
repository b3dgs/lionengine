# ADR-0626 — An interface mirrored for a language read from right to left

- Status: ACCEPTED
- Date: 2026-12-30
- Decision makers: project owner (asked for the mirrored interface of the gap analysis, on 2026-12-30), agent for the details below
- Related requirements: `REQ-UI-011`
- Open questions resolved: none
- Supersedes / superseded by: extends [ADR-0198](0198-interface-widgets-in-a-ui-module.md) (the widgets and their pages) and [ADR-0171](0171-inventory-panel-interaction-and-tooltip.md) (the inventory panels), completes [ADR-0607](0607-right-to-left-text-and-shaped-scripts-by-code-of-the-engine.md) (the text)

## Context

A text in Arabic or Hebrew is drawn, measured and edited from right to left, but the page around it still reads from the left: the labels start at the left, the value of an option is at the right, the slider grows to the right. A player of these languages expects the page the other way round. A game should not write each page twice, and a page written in a file, or a widget of a game, should follow without a change.

## Decision

The mirror belongs to the screen, and is applied where the screen meets the frame.

1. `UiScreen.setMirror(frameWidth)` turns the screen about the middle of the frame; `removeMirror()` puts it back; both take effect at the next update and frame. Without the call, nothing changes: the commands of a frame are the same.
2. What is drawn: a rectangle of a page at `x` is drawn at `frameWidth - x - width`, and a text aligned to the left is aligned to the right, and back. The letters, the icons and the images of the theme are moved, never turned over.
3. What is read: the pointer is turned the same way, and `LEFT` and `RIGHT` are exchanged once a held direction is chosen. The pages, the focus, the links and the widgets, those of a game included, work in the places and the directions of the page as it was written.
4. Nothing the game set changes: `Widget.getX()`, the links and the frames give what was written. `UiScreen.mirrorX(x, width)` gives the place in the frame, and `WidgetCanvas.mirrorX(x, width)` the same to a widget that adds commands of its own.
5. A text field is placed by the mirror; its text keeps the direction of its first letter, and starts at the right while it is empty.
6. `InventoryUi.setMirror(frameWidth)` mirrors the place of the panels and the side of the description. The inside of a panel is not turned: its background draws the slots at their places.
7. The controls of a touch screen are not mirrored: they are under the thumbs of the player, not in the reading order.
8. The game says which of its languages are read from right to left. The engine does not deduce it from a text or from the system.

## Options considered

- **Mirror the rectangles of the pages** when they are laid out. The game would read back other places than it wrote, a second call would turn them back, and each widget would still have to exchange its own parts.
- **A flag on each widget.** Every widget, those of the games too, would hold two ways to draw and to read the pointer.
- **Turn the whole frame over in the renderer.** The letters and the icons would be reversed.
- **Deduce the mirror from the font or the texts.** A menu that mixes languages would turn by surprise.

## Consequences

- Positive: a page, in code or in a file, is written once; a widget of a game follows by itself when it draws with the canvas.
- Costs / constraints: a widget that adds raw commands asks `mirrorX`. An icon that shows a direction, such as an arrow, is to be given in both versions by the game.
- Impact on modules and APIs: new methods on `UiScreen`, `WidgetCanvas`, `TooltipBox` (`ui`) and `InventoryUi` (`inventory-ui`); the page mode of `edit-live` works on a mirrored menu. No method changed, no dependency.
- Impact on tests and documentation: `MirrorTest`, `TooltipTest`, `PageModeTest`, `MirroredMenuExampleTest`; [`features/ui-widgets.md`](../features/ui-widgets.md), "Mirror". Android/DEX: integer arithmetic only, nothing to check.

## Validation

Asked for by the project owner on 2026-12-30. The recorded commands of a page and of its mirror are compared by `MirrorTest`, and every test written for a screen without mirror passes unchanged.
