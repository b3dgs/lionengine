# ADR-0628 — Shadows of the tiles of isometric and hexagonal maps

- Status: ACCEPTED
- Date: 2026-12-30
- Decision makers: owner (request of 2026-12-30: automatic tile shadows on isometric and hexagonal maps); agent for the details below, reviewed in the pull request
- Related requirements: `REQ-SPRITE-023`, `REQ-MAP-026`, `REQ-MAP-030`
- Open questions resolved: none
- Supersedes / superseded by: supersedes none (extends ADR-0603); superseded by none

## Context

`TileShadows` gives a lighting the borders of the solid tiles of a map, as rectangles. A map drawn by a `TileLayoutView` has diamonds or hexagons, a ground of several heights, and walls whose image rises above their cell. With the border of the cell alone, a light in front of such a wall is stopped at the back of its foot, and the face of the wall, drawn above it, stays dark.

## Decision

1. **The shadows take the view** (`new TileShadows(TileLayoutView, int wallHeight)`), which knows the map, the layout and the heights. The call of each frame is the one of a square map.
2. **A wall has the height of its image** over its cell, given by the game, with another one by tile (`setWallHeight`). The sides at the back of a solid are raised by it, so the solid goes from its foot to its top and is lit as a whole.
3. **The borders of a solid are always closed.** Two borders that follow each other at different heights, by the ground or by the wall, are joined by a vertical face.
4. **The ground stops no light.** Only solid tiles do; a raised cell moves the borders of its own tile.

## Options considered

### The height of the walls from the size of the tiles

Rejected: one tileset holds low and tall walls in cells of the same size, and an image may have an empty top.

### The border of the cell only

Kept as the wall height `0`, for a map seen from above. As the only choice, it leaves the lit faces of every wall in the dark.

### A height of the light, and walls it passes over

Not done: a lighting is a flat picture (ADR-0603), and every renderer would change.

## Consequences

- Positive consequences: a game of any map shape has its shadows with the same call; no renderer changes.
- Costs / constraints: a light behind a wall also lights the face the player sees. The cost depends on the part in view.
- Impact on modules and APIs: `tilemap` only: a constructor and `setWallHeight` on `TileShadows`.
- Impact on tests and documentation (including Android/DEX compatibility): the borders against the shapes of the cells, on each layout; no new platform API.

## Validation

The request is the owner's; the details are reviewed in the pull request.
