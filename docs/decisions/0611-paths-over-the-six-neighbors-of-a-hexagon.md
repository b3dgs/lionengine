# ADR-0611 — Paths over the six neighbors of a hexagon

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (request of 2026-12-29: isometric and hexagonal maps, and "Tiled and the LionEngine editor" chosen as the scope); agent for the details below, reviewed in the pull request
- Related requirements: `REQ-PATH-006`
- Open questions resolved: none
- Supersedes / superseded by: supersedes none; superseded by none

## Context

`GridPathFinder` and `CostField` know four and eight moves. On a hexagonal grid the neighbors depend on the parity of the row or of the column.

## Decision

1. **Four values of `GridMoves`**, one per stagger, named as those of `TileStagger`; `pathfinding` keeps depending on `core` only.
2. **Each move costs the cell entered**, as a straight move.
3. **The estimate of A\*** is the least number of moves to the goal, counted in half cells, never above the true cost.
4. **A wrap across the shift needs an even size**, else two rows shifted alike would meet: refused.

## Options considered

### Axial coordinates in the interface

Rejected: the maps, the files and the other searches count columns and rows; the game would convert at each call.

## Consequences

- Positive consequences: the areas, budgets, destinations and wraps of the searches work on hexagons.
- Costs / constraints: `GridDistances` keeps four neighbors; a `CostField` replaces it on hexagons.
- Impact on modules and APIs: four constants and `GridMoves.isHexagonal`; the paths of square grids are the same.
- Impact on tests and documentation (including Android/DEX compatibility): random grids against a reference; no new platform API.

## Validation

The request and the scope are the owner's; the details are reviewed in the pull request.
