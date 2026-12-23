# Feature: debug drawing of the tile collision, the marks and the level markers

**Status: VALIDATED** (written on 2026-12-17 from the needs of a game: over the running game, see which sides of the tiles block, the floors and the slopes, the marks of the cells, and the areas, checkpoints, exits, entries and paths of the level with their names, each family shown or hidden apart). It extends [`debug-overlay.md`](debug-overlay.md) (the outlines of the collision boxes, [ADR-0215](../decisions/0215-debug-overlay-module.md), [ADR-0377](../decisions/0377-circles-and-rigid-bodies-in-the-debug-drawing.md)); the choices are decided in "Decisions of the owner" (validated by the owner on 2026-12-17, answer "Accept all A": option A of every decision).

- Owner: project owner
- Roadmap phase: 6 (the first games; [`../roadmap.md`](../roadmap.md))
- Affected modules: `debug`, `examples`
- Requirements: `REQ-DEBUG-005` (new); kept: `REQ-DEBUG-004`, `REQ-RT-006`
- Applicable ADRs: [ADR-0215](../decisions/0215-debug-overlay-module.md) (the module, its colors, no allocation per frame), [ADR-0377](../decisions/0377-circles-and-rigid-bodies-in-the-debug-drawing.md) (the drawing of shapes through a view), [ADR-0380](../decisions/0380-level-module-and-the-level-file.md) (the level model), [ADR-0330](../decisions/0330-engine-editor-scope-and-organization.md) decision 9 (the level view draws through the engine's debug drawing)
- Open questions involved: none
- Editor impact: none for the formats; the level view of the editor ([`level-format.md`](level-format.md), decision 19) may draw the same families through this drawing, which [`level-editor-blocks-stage-map-and-picture-import.md`](level-editor-blocks-stage-map-and-picture-import.md) uses for the marks and the markers

## Objective

A developer tuning a level sees, over the game, what the collision sees: the solid sides of each tile in view, the one-way tops and the slope surfaces, the cells that carry marks, and the markers of the level (the rectangles and paths of its shapes, its entries, checkpoints with their order and restart point, exits with their target), each with its name. Each family is switched on or off apart, on a key, and a family switched off costs nothing. Before this page `debug` outlined the shapes of the objects only.

## Out of scope

Editing anything (the editor's tools do it); drawing the objects' sprites or the ropes of [`ropes-and-climbing-edges.md`](ropes-and-climbing-edges.md) as anything but their marks; the cells outside the view; a picture of the whole level (the level view and the map overview give it); a text larger than the debug font at scale 1.

## Expected behavior

- **Two drawings** (starting points: `TileCollisionDrawing` and `LevelMarkersDrawing`), each built over its source and the debug font and shapes of the overlay ([ADR-0215](../decisions/0215-debug-overlay-module.md)), drawn through the view of a camera as `CollisionBoxes` is ([ADR-0377](../decisions/0377-circles-and-rigid-bodies-in-the-debug-drawing.md)), on the debug layer, with colors the game sets (defaults chosen by the batch, documented, each family its own color).
- **The tile collision of one map**, the cells in view only (one cell of margin), for a map of any source (code, Tiled, LDtk, the level file):
  - `SIDES`: a line on each solid side of a cell, after its orientation: the four sides of a full tile, the top of a one-way tile, each side of a sided tile ([`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md));
  - `FLOORS`: the floor of each slope cell (its clipped surface, as the collision reads it);
  - `PLATFORMS`: the tops of the one-way cells, in their own color (inside `FLOORS` until ADR-0477);
  - `MARKS`: each cell with marks filled with a translucent color per mark (the lowest mark of the cell's set when several, the batch proposing how a cell of several marks is told apart), with the mark's name when the game gives names and `NAMES` is on.
- **The markers of one level model** (its object layers):
  - `AREAS`: the rectangles and polygons of the shapes, outlined;
  - `PATHS`: the polylines, with their points;
  - `ENTRIES`, `CHECKPOINTS` (the area, the restart point and the order), `EXITS` (the area and its target level and entry), from [`projectiles-checkpoints-and-exits.md`](projectiles-checkpoints-and-exits.md);
  - `NAMES`: the name of each marker drawn beside it, in the debug font.
- **Families.** One set of flags per drawing (a starting point: `int` constants of the drawing, `setFamilies(mask)`); a family off adds no command and reads nothing; every family off makes `draw` return at once.
- **Cost.** No allocation per frame with any family on (the command buffer grown once); the commands of a frame for a map of 64 by 64 cells in a view of 20 by 15 cells counted and recorded in the ADR (no budget).

## Envisaged APIs / contracts

Starting points: `TileCollisionDrawing(map, marks, shapes, font)` with `setFamilies`, `setColor(family, argb)`, `setMarkNames(String[])` and `draw(commands, view, frameWidth, frameHeight, alpha)`, the shape of `WorldDrawing` (ADR-0477); `LevelMarkersDrawing(level, shapes, font)` with the same, or `(level, offsetX, offsetY, shapes, font)` for a level placed elsewhere than the origin (ADR-0467), in the package `debug.drawing`. `debug` depends on `tilemap` and `level` (decision 1).

## Batches (order)

1. **Tile collision and level markers** (`REQ-DEBUG-005`). Depends on [`projectiles-checkpoints-and-exits.md`](projectiles-checkpoints-and-exits.md) batch 1 (the markers of the level model) and on [`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md) batch 1 (the sides and the marks). Files to read: this page; `debug` `CollisionBoxes`, `BodyOutlines`, `DebugOverlay` and their tests; `tilemap` `TileMap` (`querySlopes`, `querySides`, the orientation), `TileMarks`; `level` `ObjectLayer` and its records; the example `DebugShapesExample`. Acceptance: the tests below; the example `DebugTilesExample` (a map with every kind of cell and a level with every marker, drawn through the recording backend). Model: Sonnet, effort medium.

## Lifecycle and concurrency

Runtime thread; a drawing holds its source and owns nothing to close.

## Units and Android/DEX compatibility

Meters in, frame pixels out through the view. No new Java API; `debug` is built by the Android verification job, so are its two new dependencies.

## Dependencies

`debug` gains `tilemap` and `level` (decision 1), both shared modules of the Android build; a change of a module boundary recorded by the ADR of the batch with the row and the edges of [`../architecture/modules.md`](../architecture/modules.md) (`scripts/check-modules.py`).

## Tests

- Unit tests (through the recording backend of `test-support`): the commands drawn for a map of each kind (a full tile, a one-way tile, a sided tile of each side, a slope of each kind, a flipped cell, marked cells), only for the cells in view; for a level with every marker; each family alone, and none; the names on and off; the colors set.
- Allocation tests: a frame of each drawing with every family on allocates nothing in steady state; with every family off, nothing and no command.

## Decisions of the owner

Asked in one round on 2026-12-17 and answered the same day by the owner, "Accept all A": option A of each decision below is decided.

1. **The dependencies of `debug` (decision 1).** A: `debug` gains `tilemap` and `level` and draws a map and a level model directly. B: `debug` draws the queries of `physics` (sides, slopes, marks) and markers given as plain shapes, the game adapting its level. **Recommended: A** (a game draws its map and its level in one line each; both modules are shared and optional like `debug`).

## State

Validated on 2026-12-17 (owner answer "Accept all A"). Batch 1 done on 2026-12-17 ([ADR-0431](../decisions/0431-debug-drawing-of-the-tile-collision-and-the-level-markers.md)): `TileCollisionDrawing`, `LevelMarkersDrawing`, the example `DebugTilesExample`. Nothing remains.

2026-12-22, review ([ADR-0467](../decisions/0467-widgets-a-game-can-extend-and-the-input-adapter-of-ui.md)): `LevelMarkersDrawing` takes the offset of a level in the world, two `double` in meters, since `debug` does not depend on `composition`, where `LevelOffset` lives.

2026-12-23, follow-up of the review ([ADR-0477](../decisions/0477-the-inventory-interface-on-ui-a-saved-inventory-and-one-debug-drawing.md)): **a change of behavior**: the tops of the one-way cells are a family of their own, `PLATFORMS`, so a game that draws `FLOORS` alone no longer sees them; all the families are still on by default. Both drawings implement `WorldDrawing`, in the package `debug.drawing`, with one color per family.

## Acceptance criteria

- [x] Requirement covered (`REQ-DEBUG-005`).
- [ ] API reviewed in the pull request.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Headless example `DebugTilesExample`, its rows in the sources of the API index and of the traceability matrix, the `batch-status` block of this page and the "Debug overlay" area of `docs/engine-features.md` updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [x] No forbidden coupling (`scripts/check-modules.py` with the two new edges).
- [x] Android/DEX compatibility verified (the device tests `DebugTest.testTileCollision` and `testLevelMarkers` on the API 26 emulator, 2026-12-18).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 515
phase: 6
modules: `debug`, `examples`
requirements: REQ-DEBUG-005
batches: 1
done: 1 (2026-12-17, ADR-0431)
remaining: none
-->
