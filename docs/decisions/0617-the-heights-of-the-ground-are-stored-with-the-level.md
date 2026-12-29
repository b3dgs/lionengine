# ADR-0617 — The heights of the ground are stored with the level

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (request of 2026-12-29: better isometric features where they justify a change of the engine); agent for the details below, reviewed in the pull request
- Related requirements: `REQ-MAP-030`
- Open questions resolved: none
- Supersedes / superseded by: supersedes none; superseded by none

## Context

A view raises each cell by pixels a game gives in code (ADR-0610). A town on a hill is drawn by a person, in Tiled or in the editor, so its heights belong to the file of the map.

## Decision

1. **The heights are whole steps, with the pixels of a step** (`TileHeights`, immutable). A game compares steps, to tell what a unit climbs or where a building stands, and the drawing multiplies them.
2. **One set of heights a level**, given to every view of its layers: the ground and what stands on it rise together.
3. **A level file has the optional member `heights`**: `step`, then one text a row from the bottom, `.` for a flat cell. A file without it is a flat level, unchanged, and the format stays at version 1. A square grid refuses it.
4. **In Tiled, a tile layer with the property `heightStep`** gives them: the number of the tile of a cell in its tileset is its number of steps. It is painted as any layer, with a tileset of numbers.
5. **The editor has a tool** that raises the cells of a stroke by one step, and lowers them with the modifier. The first step is half the height of a cell.
6. **The objects do not move with the ground.** Their positions are on the image (ADR-0612).

## Options considered

### The heights on each layer

Rejected: the ground and the buildings of a cell would part at the first forgotten layer.

### A property of each tile

Rejected: the same grass is needed at every height, so a tileset would hold each tile once a height.

### Slopes between two heights

Rejected here: a slope is an image, which a game draws and chooses by the heights of the neighbors. The engine only places the images.

## Consequences

- Positive consequences: a hill is painted, saved, undone and reloaded as the rest of a level.
- Costs / constraints: the heights change what is drawn and picked, never what is solid.
- Impact on modules and APIs: `TileHeights`, `TileLayoutView.setHeights`, `TileLayout.getCellAt` with heights, a component of the records `Level` and `TiledLayers` with their former constructors kept, `LevelMaps.setHeights`, `LevelEdits.setHeights`.
- Impact on tests and documentation (including Android/DEX compatibility): the round trip, the import and the tool on headless tests; no new platform API.

## Validation

The request is the owner's; the details are reviewed in the pull request.
