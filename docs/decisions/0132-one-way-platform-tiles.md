# ADR-0132 — One-way platform tiles

- Status: ACCEPTED
- Date: 2026-12-01
- Decision makers: project owner (the request of a platform game showcase and the answer of 2026-12-01: "engine first" for the one-way platforms the game needs); agent, under the owner's delegation for the API details below, reversible by a superseding ADR
- Related requirements: `REQ-MAP-009` (new), `REQ-MAP-008`, `REQ-STD-009`, `REQ-STD-010`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0034](0034-camera-and-ecs-defaults-noise-clamp-slots-capacities-events-shapes.md), the order of arrival of the collision features (circle shapes, then one-way tiles, then slopes): one-way tiles come first, since a game needs them; circle shapes and slopes keep their order after them. Completes [ADR-0090](0090-tile-map-collision-shape-query-and-placement.md) (the collision property) and [ADR-0083](0083-standard-traits-tile-push-out-grounded-and-shape-query-suite.md) (the tile push-out)

## Context

The platform game of the showcase ([ADR-0133](0133-fox-hop-the-platform-game-showcase.md)) has wooden planks the fox jumps through from below and lands on from above, a staple of the genre. The tile collision of ADR-0090 knows `EMPTY` and `SOLID` only, and ADR-0034 listed one-way tiles for later, with the Tiled value `"one-way"`, "when a game needs it". The owner chose to add them to the engine before the game (answer of 2026-12-01).

## Decision

1. **Collision property.** `TileCollision.ONE_WAY`, a third value of the enum, set per tile with `Tileset.setCollision` or by the Tiled tile property `collision`, value `"one-way"` (the name ADR-0034 fixed; any other value is still refused, now with the message `Collision neither empty, solid nor one-way: <value>`).
2. **Platform query.** `TileMap.queryPlatforms(Box area, Box[] results)` finds the cells of `ONE_WAY` tiles with the rules of `query` (strict overlap, rows from the bottom up, one box per cell, the area clipped to the map, no allocation); `query` keeps finding the `SOLID` cells only. The `physics` contract `ShapeQuery` is unchanged: the method reference `map::queryPlatforms` is the shape query of the platforms.
3. **Collision system.** `CollisionSystem.setPlatformQuery(ShapeQuery)` and `getPlatformQuery()` (none by default; `IllegalStateException` on a system created without the tile storages, like `setShapeQuery`). In the Y pass of the tile push-out, an object moving down meets a platform overlapping its box only when the top of the platform is at or under the bottom of its box at the previous position, `(previousY + offsetY) - height / 2`; it then lands on the highest of the platforms and solid shapes met, grounded, its downward velocity zeroed. A platform is never met on X, moving up, or by an object already lower than its top: the object walks through it from the sides and jumps through it from below. With platforms and no solid shapes, the push-out runs; with neither, nothing is pushed and the grounded flags are not written (unchanged).
4. **No drop-through.** Pressing down to fall through a platform is left to the game (for example by setting the query to `null` for the object's world, or moving it under the top); no engine API until a game asks for it.

## Options considered

- A flag on `Box` telling a platform from a solid shape, returned by the one shape query (rejected: changes the `physics` contract and every implementation for one property of tiles).
- A second query on the map (chosen): the contract stays as it is, and a game that is not tile based can give any `ShapeQuery` as its platforms.
- One-way tiles as solid tiles the game removes from the query while an object rises (rejected: per-object state in the game for what the push-out knows from the previous position).

## Consequences

- Positive consequences: platform games get the planks of the genre with the standard traits; the Tiled value reserved by ADR-0034 is now read.
- Costs / constraints: one more query per falling object and step when platforms are set (none otherwise); the landing test is exact on the previous position, so a platform reached in one step from above lands at any step duration, within the limit of displacement per step of ADR-0083.
- Impact on modules and APIs: `tilemap` (`TileCollision.ONE_WAY`, `TileMap.queryPlatforms`, the Tiled value), `traits` (`CollisionSystem.setPlatformQuery`, `getPlatformQuery`); no new dependency, no change to `physics`.
- Impact on tests and documentation (including Android/DEX compatibility): `TileMapCollisionTest.testPlatforms`, `TileMapPlatformQueryContractTest` (the `physics` suite bound to `map::queryPlatforms`), `TiledMapLoaderTest` (the value `"one-way"`), `PlatformCollisionTest` (landing at 1/30, 1/60 and 1/120 s, jumping and walking through, the previous bottom under the top, beside a solid block, platforms alone, no allocation), the example `OneWayPlatformExample`; device tests `TileMapTest.testLoadCollision` (the Tiled value and the platform query) and `PhysicsTest.testPlatforms` on API 21, checked on the JVM with a temporary JUnit 5 copy; no Java API beyond the ones the modules already use.

## Validation

Owner answer of 2026-12-01 ("engine first"); the API details under the owner's delegation, reviewed in the pull request.
