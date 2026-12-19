# ADR-0447 — Assistant of the brush of the level tab

- Status: ACCEPTED
- Date: 2026-12-19
- Decision makers: agent, under the engine change request [#1387](https://github.com/b3dgs/lionengine/issues/1387) of a game (Lionheart Remake, batch G14, requirement E2 of the game), reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-015`; kept: `REQ-EDIT-009`, `REQ-EDIT-012`, `REQ-MAP-024`
- Open questions resolved: none
- Supersedes / superseded by: extends [ADR-0437](0437-level-tab-brush-and-blocks.md) (the brush); delivers "the assistant that offers the tiles seen next to a cell, best first", left to a later batch by [`level-editor-blocks-stage-map-and-picture-import.md`](../features/level-editor-blocks-stage-map-and-picture-import.md); uses the counts of `TileAdjacency` ([ADR-0434](0434-tiling-learnt-from-maps-and-blocks-of-tiles.md))

## Context

While painting a tile layer, a designer wants the editor to offer only the tiles seen next to the current neighbours in the levels of the project, best first; to mark in red a pair of tiles never seen; and to accept a pair, teaching it. The brush already learns the pairs of the levels of the project (`LevelBrush`, `TileAdjacency` with their counts); nothing reads them back per cell.

## Decision

1. **Headless, in `LevelBrush` (`editor`).** `suggest(level, layer, tx, ty)`: each value of the tileset (a tile with its orientation, the empty value excluded) whose pair with every neighbour of the cell inside the layer (left, right, below, above, as the layer holds them now, empty cells included) was seen, as `LevelBrush.TileChoice(value, count, total)` (`tile()`, `orientation()`): `count` the smallest count of its pairs, `total` their sum; best first by the largest `count`, then the largest `total`, then the lowest value; a cell without neighbour offers the values seen, by their cells. `isSeen(level, layer, tx, ty, value)`: every pair the value makes with the neighbours was seen (`false` when nothing of the tileset was learnt). `getUnseen(level, layer)`: the pairs of neighbour cells never seen, as `LevelBrush.UnseenPair(tx, ty, direction)`, a cell with its right (`TileAdjacency.HORIZONTAL`) or upper (`VERTICAL`) neighbour. `accept(level, layer, tx, ty, value)`: the pairs the value makes with the neighbours taught, each counted once as two cells seen next to each other (learnt from a level of two cells, so the cells are counted seen too); the fill of the brush may then use them. The issue's `brush.learn(levels)` is a loop over `learn(level)`; its `tile` arguments are values (`TileClasses.valueOf(tile, orientation)`), so an orientation is offered and checked too.
2. **No engine change.** The pairs are read with `TileAdjacency.getCount` and taught with `LevelBrush.learn` over a level of two cells; `tilemap` is unchanged.
3. **Kept in memory.** An accepted pair lives in the brush until `clear()`: the window learns again after each save from the levels of the project and the document as edited, so a pair accepted for a cell that keeps its tile is learnt again from the level itself. No file of the editor keeps accepted pairs (no editor file in a project, [ADR-0330](0330-engine-editor-scope-and-organization.md) decision 3).
4. **The window (`editor-swing`, package-private).** Below the brush palette, the assistant (`BrushAssistant`, `AssistantView`, `AssistantLayout`): the tiles offered at the cell last under the pointer while the brush is the tool, each by its picture, tile, orientation and counts, the selection kept on the same tile; `Put` puts the selected tile on the cell as one group `LevelEdits.setCells` undone as one; `Accept` teaches the pairs the tile of the cell makes with its neighbours; the toggle `Unseen pairs` (on at first) has the overlay draw in red, 3 units wide, the edge between the two cells of each pair never seen of the selected tile layer while the brush is the tool; the line of the cell says `(unseen pair)` when its tile makes one.
5. **The palette.** The brush palette and the assistant share the column of the palettes, half of its height each.

## Options considered

- **A method of `TileAdjacency` adding one pair.** Not needed: a level of two cells teaches the same pair through `learn`; an API of `tilemap`, shared with Android, is left unchanged.
- **Accepted pairs kept in a file of the project.** Rejected for now: an editor file in a game project; the owner may ask for it later (see the pull request).
- **The assistant following the cell of the last stroke.** Rejected: the brush paints classes on a stroke; following the pointer lets the designer look at any cell before choosing.

## Consequences

- **Positive consequences:** a designer sees which tiles fit a cell from the levels already drawn, and where two tiles never met.
- **Costs / constraints:** the offer reads every value of the tileset for the cell (eight per tile), and the unseen pairs every cell of the layer at each paint while the brush is the tool; cheap for the levels of the examples and the game, not measured beyond.
- **Impact on modules and APIs:** `editor`: `LevelBrush.suggest`, `isSeen`, `getUnseen`, `accept`, `LevelBrush.TileChoice`, `LevelBrush.UnseenPair`, package-private `BrushPairs`; `editor-swing`: package-private `BrushAssistant`, `AssistantView`, `AssistantLayout`, `BrushTools.getLearnt`, `MarkerTools.getAssistant`; `examples`: `LevelToolsExample.assist`. No dependency added.
- **Impact on tests and documentation (including Android/DEX compatibility):** `LevelBrushAssistantTest` (`editor`), `LevelAssistantTest` (`editor-swing`, headless), `LevelToolsExampleTest` (`examples`); the editor modules are desktop only, `tilemap` unchanged.

## Validation

Accepted by the agent on 2026-12-19 under the engine change request #1387, the detail of every point above left to the request; reviewed in its pull request.
