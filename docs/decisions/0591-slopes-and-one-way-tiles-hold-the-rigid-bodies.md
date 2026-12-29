# ADR-0591 — Slopes and one-way tiles hold the rigid bodies

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (request of 2026-12-29: bodies of several shapes or concave, and bodies that no longer fall through slopes and one-way tiles); agent for the details below, reviewed in the pull request
- Related requirements: `REQ-DYN-007`
- Open questions resolved: none
- Supersedes / superseded by: supersedes [`ADR-0476`](0476-bodies-met-by-rays-the-same-bits-everywhere-and-a-floor-that-is-no-wall.md) decision 3; superseded by none

## Context

A body stands on the solid tiles of a map and falls through its slopes, its one-way platforms and its cells solid on some sides, where a character of the kinematic collision stands. A game must double each of them with an object or a static body.

## Decision

1. **`DynamicsSystem.setTiles` reads every shape of a `TileShapes`**, a `TileMap` for example. A `ShapeQuery` that is not one gives its solid shapes only, so `map::query` keeps the bodies on the solid tiles.
2. **A slope is the convex polygon under its surface**, clipped to its cell, met from every side by the usual manifolds.
3. **A one-way side holds a body that comes from beyond it.** A contact with a platform, or with a solid side of a sided cell, begins only when the whole body was beyond that side at the start of the step, within the slop, and lasts while its normal leads out of that side. The other sides are crossed. The swept moves follow the same rule.
4. **A side that the next tile hides stops nothing** when one of the two tiles is a slope: a contact whose normal leads toward an edge behind which another tile fills the point is left out. Two solid tiles keep their contacts as they are, bit for bit.

## Options considered

### An option that the game switches on

Rejected: a body that sinks into a hill is a defect for every game, and the old behavior stays one method reference away.

### The seams smoothed by joining the slopes into chains

Rejected: the tiles are a query, read around each body at each step; a chain needs the whole map, kept up to date when a tile changes.

## Consequences

- Positive consequences: the characters and the bodies meet the same map.
- Costs / constraints: a body near a slope costs the queries of its neighbors; a corner between two slopes of different angles still costs speed, as an inelastic turn does.
- Impact on modules and APIs: no signature changes, and no interface of the tile maps; a game that gives a `TileMap` with slopes or one-way tiles near its bodies sees them held. In the showcase, only the crates of Fox Hop are concerned: pushed back to the hill, they stop there.
- Impact on tests and documentation (including Android/DEX compatibility): `DynamicsSlopeTest`, `SlopeOutlineTest`, `DynamicsOneWayTest`, the example `SledgeHillExample`; no new platform API.

## Validation

The request is the owner's; the details are reviewed in the pull request.
