# ADR-0612 — A level file gives the shape of its cells

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (request of 2026-12-29: isometric and hexagonal maps, and "Tiled and the LionEngine editor" chosen as the scope); agent for the details below, reviewed in the pull request
- Related requirements: `REQ-MAP-028`
- Open questions resolved: none
- Supersedes / superseded by: supersedes none; superseded by none

## Context

A level file, its loader, its scene and its editor count square cells of `tileSize` meters, with the objects in meters.

## Decision

1. **An optional member `grid`** gives the shape, the size of a cell in pixels, and the side and the shift of hexagons. A file without it is a square level, unchanged, and the format stays at version 1.
2. **The positions are on the image**: meters from the bottom-left corner of the drawn level, the box of a cell `tileSize` meters wide. An object is placed, drawn and moved as in any level, and `LevelCells` gives its cell.
3. **The tilesets may have images larger than the cell**, since the grid gives the size of the cell.
4. **The ground of such a level is not given to the collision of the engine**, whose shapes are those of squares.
5. **The editor works by cell**, with the outline of `LevelCells`, and keeps the objects on their cells when an isometric level is made wider.

## Options considered

### Positions on the ground, in cells

Rejected: every object, camera, particle and shape of the engine would need the conversion, and the editor two spaces. A game that wants them uses `IsometricLayout.toGridX` and `toGridY`.

### A second format

Rejected: everything but the place of the cells is the same.

## Consequences

- Positive consequences: one format, one editor and one importer for every shape.
- Costs / constraints: a change of width of an isometric level changes the positions of its objects.
- Impact on modules and APIs: new types in `level`, a component of the record `Level` with its former constructor kept, `LevelMaps.getViews`.
- Impact on tests and documentation (including Android/DEX compatibility): the editor tests of each shape; no new platform API.

## Validation

The request and the scope are the owner's; the details are reviewed in the pull request.
