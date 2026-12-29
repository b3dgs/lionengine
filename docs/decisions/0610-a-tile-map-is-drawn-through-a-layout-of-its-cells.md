# ADR-0610 — A tile map is drawn through a layout of its cells

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (request of 2026-12-29: isometric and hexagonal maps, and "Tiled and the LionEngine editor" chosen as the scope); agent for the details below, reviewed in the pull request
- Related requirements: `REQ-MAP-026`, `REQ-MAP-027`
- Open questions resolved: none
- Supersedes / superseded by: supersedes none; superseded by none

## Context

A `TileMap` draws squares side by side. Isometric and hexagonal games need other places for the cells, an order in which a near tile covers a far one, and the cell under the pointer. The existing square maps must behave and perform as before.

## Decision

1. **The map does not change.** `TileMap` stays a grid of columns and rows. `TileLayout` gives the place, the shape and the depth of each cell: `IsometricLayout`, and `HexagonalLayout`, whose side length `0` gives a staggered map. `TileLayoutView` draws a map through a layout.
2. **The cells are drawn by depth lines**, from the farthest, each found without a search, so the cost is the one of the visible rectangle.
3. **A sorted view has a render layer per depth line**, and one free between two of them, so that an object goes between the tiles.
4. **The height of a cell belongs to the view**, for the drawing and the picking only.
5. **The Tiled loader gives the views** of an isometric, staggered or hexagonal map beside its maps. `TiledMapLoader.load`, whose result is a map that draws squares, keeps refusing them.

## Options considered

### A shape held by `TileMap`

Rejected: each drawing, chunk, collision and query of the class would branch on it, and the square path would pay for it.

### Sorting all sprites by their position each frame

Rejected: the layers of the command buffer already sort, and the depth lines of a grid are known.

## Consequences

- Positive consequences: tiles, animations, marks, blocks and files are the same for every shape.
- Costs / constraints: a sorted view takes two layers per depth line. The chunks, the overview and the collision stay square.
- Impact on modules and APIs: new types in `tilemap`, `Tileset.setImageOffset`, `TiledLayers.views`; nothing removed.
- Impact on tests and documentation (including Android/DEX compatibility): a contract suite of the layouts; no new platform API.

## Validation

The request and the scope are the owner's; the details are reviewed in the pull request.
