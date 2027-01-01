# ADR-0638 — Ready tools for the ground, the decorations and the checkpoints

- Status: ACCEPTED
- Date: 2027-01-01
- Decision makers: project owner (asked on 2027-01-01 for a ground brush with clean tiles and borders, decorations as prefabs, movable parts of ground, clouds drawn the same way, and that anything that fits in the editor of the engine moves there), agent for the details below
- Related requirements: `REQ-EDIT-012`
- Open questions resolved: none
- Supersedes / superseded by: extends [ADR-0631](0631-a-game-adds-its-own-tools-to-the-level-tab.md) (the tools of a game)

## Context

The brush of the level tab replaces a tile by its neighbors, from the rules of the tileset. The grounds of a platform game are several cells high, with a top, a body, borders and slopes that join in few ways: their author knows them from the finished maps, not as rules. Lionheart Remake held such a brush, a checkpoint tool, a form, a color picker and a gradient in its own editor, and none of them depends on that game.

## Decision

1. `editor-swing` gives ready `GameTool`s in the packages `ground` (`GroundTool`, `DecorationTool`, `GroundMoveTool`) and `checkpoint` (`CheckpointTool`). The launcher of a game chooses them; no launcher gets them by itself.
2. A `GroundLibrary` learns the grounds of each tileset from the levels of the project. The game tells which levels are models and, when marks of its own change it, where an actor stands in a cell.
3. The brush draws only what the models show: a slope, a join or a border they do not show is refused. What stands on a ground is a decoration, and teaches nothing to the brush.
4. A tileset without a floor whose tiles make one silhouette is drawn as a skyline.
5. A ground from border to border and a decoration are moved as one piece, refused where the joins are not among those learnt.
6. The level keeps tiles only. The pieces are recognized from the tiles when a level is opened.
7. What these tools use is public for the tools of a game: `Form`, `FormNumber`, and the package `color` (`ColorPicker`, `ColorKey`, `GradientEditor`).

## Options considered

- **Rules written by hand in the tileset.** Hundreds per tileset, which the maps already hold.
- **A file of pieces beside the level.** It would disagree with the level after any edit by another tool, and would be missing for the existing maps.
- **The tools given to every launcher.** A game seen from above, or a map without square cells, has no use for them.

## Consequences

- Positive: a game with finished levels has its brush and its decorations from one line each.
- Costs / constraints: a tileset needs several maps, or a large one, to teach much; a join seen once is left out. Learning takes up to a few seconds for the largest tilesets, away from the event thread. Square cells only.
- Impact on modules and APIs: the types above in `editor-swing`. No dependency, no data format changed.
- Impact on tests and documentation: [`features/level-format.md`](../features/level-format.md), "Ground, decoration and checkpoint tools". Desktop only.

## Validation

`GroundToolTest`, `GroundPartsTest`, `GroundSurfaceTest`, `CheckpointToolTest`, `FormTest`, `ColorKeyTest`, `GradientEditorTest` (`editor-swing`), `CoinToolTest` (`examples`).
