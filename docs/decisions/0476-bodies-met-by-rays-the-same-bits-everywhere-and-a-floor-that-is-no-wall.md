# ADR-0476 — Bodies met by rays, the same bits on every platform, a floor that is no wall

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-22 to the options of `OQ-280` to `OQ-322`: option A of each question below) and agent (the details each batch chose, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: changed: `REQ-DYN-001`, `REQ-DYN-003`, `REQ-PHYS-002`, `REQ-DEBUG-004`; kept: `REQ-DET-001`, `REQ-DET-002`, `REQ-STD-012`, `REQ-STD-015`, `REQ-STD-016`, `REQ-STD-017`, `REQ-MP-013`
- Open questions resolved: `OQ-291` (option A), `OQ-292` (option A), `OQ-295` (option A), `OQ-309` (option A, the slopes left as they are: decision 8)
- Supersedes / superseded by: supersedes in part [ADR-0083](0083-standard-traits-tile-push-out-grounded-and-shape-query-suite.md) decision 3 (no tolerance in the X pass of the push-out), [ADR-0224](0224-rigid-bodies-batch-1-shapes-mass-and-manifolds.md) decision 1 (the vertices turned by `Math.cos` and `Math.sin`), [ADR-0227](0227-rigid-bodies-batch-2-dynamic-bodies-and-solver-details.md) decision 11 (the same bits on one machine only), [ADR-0233](0233-rigid-bodies-batch-3-sleeping-sensors-bullets-and-contact-events.md) decisions 1, 3 and 7 (the words `sensor` and `bullet`: `setSensor`, `isSensor`, `setBullet`, `isBullet`), [ADR-0257](0257-rigid-bodies-batch-5-coexistence-with-kinematic-collision.md) decision 5 (the parameters `sensor` and `bullet` of a definition file), [ADR-0422](0422-fox-hop-playtest-hook-and-meadow-scripts.md) decision 6 (the timing of the steps of the script `meadow-den.json`) and [ADR-0463](0463-storages-read-from-the-world-and-tiles-given-whole.md) decision 25 (the rigid bodies do not take their sine and cosine from `Angles`)

## Context

- **Rays (`OQ-291`, finding OBJ-15).** `CollisionSystem.castRay` meets the objects that have a `Collidable`: a line of sight passed through a pile of crates that are rigid bodies only.
- **Bits (`OQ-292`, finding OBJ-17).** `dynamics` and the hulls of `physics` were the only simulation code of the object model that used `Math.sin` and `Math.cos`, whose last bits differ from one platform to another.
- **Words (`OQ-295`, finding OBJ-20).** The same idea had two names: `trigger` and `swept` on a `Collidable`, `sensor` and `bullet` on a `RigidBody`.
- **Cost (`OQ-309`, finding OBJ-10).** `SolidObjects` sorted eleven parallel arrays by insertion, and the sided cells answered the push-out by a protocol of their own. Nothing had been measured.
- **Rounding (to-do OBJ-2 of the review).** An object placed on a floor by a sum that rounds one unit in the last place under it took that floor for a wall: its first move threw it to the side of the first floor tile, 0.8 m in the test, 2.25 m on a solid object. A monster of the meadow of Fox Hop met this defect.

## Decision

### Rays

1. **`Ray.shape(x, y, dx, dy, shape, hit)` (`physics`)** tests a ray against a `ConvexShape`, an oriented box or a convex polygon at its pose, with the rules of `Ray.box` and `Ray.circle`.
2. **`DynamicsSystem.castRay(x, y, dx, dy, mask, hit)`** has the signature of `CollisionSystem.castRay` and returns the ID of the nearest body met, or `World.NO_OBJECT`. It meets the bodies by their real shape where the last step left them, never a trigger, only those whose layer is in the mask, the lower ID on a tie. It meets neither the tiles nor the objects of an attached collision: a game casts the same ray by both and keeps the lowest fraction, as `PlankCoverExample.look()` does.
3. **The one-way platforms, the slopes and the sided cells of a tile map are not supported for the rigid bodies**: `DynamicsSystem.setTiles` reads the solid shapes, so a body falls through the others. A platform a body must rest on is an object of role `PLATFORM`, a slope a static polygon body.

### Bits

4. **The hulls of `physics` and the bodies of `dynamics` use `Angles` of `core`.** The vertices of an `OrientedBox` and of a `ConvexPolygon`, and the results of a step, have the same bits on every platform; a quarter turn is exact. `REQ-DET-002` stays as it is: it promises nothing for the engine as a whole.

### Words

5. **`trigger` and `swept` everywhere**: `RigidBody.setTrigger`, `isTrigger`, `setSwept` and `isSwept`, `RigidContact.isTrigger`, the parameters `trigger` and `swept` of `lionengine:rigid-body`, and the family `BodyOutlines.TRIGGERS` with `DEFAULT_TRIGGER` in `debug`, renamed by the lead at the merge.

### Push-out

6. **A shape that enters the rows of a mover by at most 1e-6 m at its top or its bottom is no wall**, for the solid tiles, the sided cells, the solid objects, the pushables and the bodies. The same tolerance holds for a pushed crate and for the crush test.
7. **`SolidObjects` sorts its identifiers with the place each object is read from, then writes each entry once**, and `SidePass` gives its cells as `FoundBoxes`, asked the three questions of the tiles and of the objects. Between two sided cells, or a sided cell and a solid tile, that share the bound, the one nearest to the center of the mover is now reported, as the Javadoc of `TileContactListener` already said.
8. **`SlopePass` keeps its own question.** The three questions of `FoundBoxes` are about the sides of boxes; a slope stops a mover at the height of its surface under one point, which is no side of its box. It has no wall and no ceiling, and its floor must be known before the others. The measure shows no cost there. This is the answer to the last point of `OQ-309`.

## Details chosen by the batch

- Tolerance of decision 6: 1e-6 m, `SolidPass.TOLERANCE`, the value of the other tests of the push-out and of `HangSystem`; on both sides of the rows, not on X in the Y pass. A mover whose bottom is at most 1e-6 m under the corner of a ledge now steps on it.
- `Ray.shape`, beside `Ray.box` and `Ray.circle`. A ray through a corner takes the more vertical of the two normals, so a box of angle 0 gives the hit of `Ray.box`.
- `castRay` reads the current layer and trigger flag of a body, but its placed shape: a body added, given another shape or removed since the last step is not met.
- No broad phase for the cast: one pass over the bounds of the bodies, read at the first cast after a step.
- `Radians` (package-private) converts by a constant, with the bits of `Math.toRadians` of the JDK since Java 9. The conversion of an older library, as on Android API 26, is expected to round another way; this was not checked on a device.
- `Rotations` (package-private) keeps the cosine and the sine of a body until its angle changes, because `Angles` costs more than `Math`. No result changes.
- `RigidBody.setDensity` leaves the shape where the last step placed it; it moved it to the origin until the next step, against its Javadoc.
- The object definition format keeps its version 1: version 11 is not released. A file with an old name is refused as an unknown field, not read silently. No data file of the repository used them.
- The byte of flags of the network codec of `RigidBody` is unchanged.
- The sort is a heapsort, skipped when the identifiers come in order, the usual case.
- The recorded input of `meadow-den.json` is timed again: a monster placed at 4 + 0.35 m was thrown from x = 106.5 to 107.4 at its first step by the defect of decision 6, and now walks from where the level puts it. The expectation and the picture are unchanged.

## Measurements

Processor time of the thread, one process per run, the versions alternated, four processors shared with other builds: median of the runs, in microseconds.

The scene of `DynamicsBenchmarkTest` (1,000 bodies piled in a bin, 1,823 contacts solved per step before and after):

| Sleeping | Before | After |
|---|---|---|
| off | 2,779 | 3,157 (+14 %) |
| on | 1,347 | 1,377 (+2 %) |

The collision step alone, `n` solid objects, `n` pushables and `n` bodies with `2 n` movers on tiles, by the order in which the objects were created (in order: kind by kind, so the identifiers come sorted; mixed: at random; reversed: bodies and movers first):

| `n` | Order | Before | After |
|---|---|---|---|
| 30 | in order | 35 | 38 (noise: no sort runs) |
| 30 | mixed | 43 | 43 |
| 30 | reversed | 61 | 39 |
| 100 | in order | 141 | 140 |
| 100 | mixed | 322 | 204 |
| 100 | reversed | 433 | 146 |
| 300 | in order | 468 | 500 (noise) |
| 300 | mixed | 1,565 | 541 |
| 300 | reversed | 1,785 | 513 |

A ray against 1,000 bodies: 2.6 microseconds, 17 for the first one after a step.

## Options considered

- **The one-way platforms of a `TileShapes` as static boxes from above** (`OQ-291`, B). Not chosen: a platform object does it today, and no game asked.
- **Keep the `Math` functions** (`OQ-292`, B). Not chosen: it leaves the bodies out of a replay or a prediction between two platforms.
- **Keep `sensor` and `bullet`**, the usual words of rigid-body engines (`OQ-295`, B). Not chosen: two words for one idea in one engine.
- **A grid rebuilt at each step for the rays.** Rejected: every game would pay it, casting or not.
- **`SlopePass` behind `FoundBoxes` too.** Rejected: two methods that always answer "none" and a box that is not the slope would be a disguise.

## Consequences

- **Positive consequences:** a line of sight sees crates; a scene of rigid bodies gives the same bits on every platform; one vocabulary; a scene that mixes solid objects, pushables and bodies costs up to 3.5 times less in its collision step.
- **Costs / constraints:** a step of 1,000 bodies with the sleeping off is 14 % slower, 2 % with it on: a sine and a cosine cost about 75 ns by `Angles` and 30 ns by `Math`. A fast path in `Angles.reduce` was measured to bring it to about 10 % (`OQ-327`). The time of a cast grows with the number of bodies. A recorded input (a replay, a playtest) may have to be taken again when an object of its level was placed by a sum that rounds.
- **Impact on modules and APIs:** `physics`, `dynamics`, `traits` (no signature), `multiplayer` and `debug` (the renamed calls). A game renames the four methods and the two parameters.
- **Impact on tests and documentation (including Android/DEX compatibility):** `PushOutRoundingTest` (8 of its 9 cases, then `testNotCrushed`) and `SideCollisionTest.testNearestCellReported` failed before the corrections. New: `RayShapeTest`, `DynamicsRayCastTest`, `RadiansTest`, `SolidObjectsTest`, `DynamicsDeterminismTest.testSameBitsEverywhere` (the expected hash of three scenes: a change of the solver changes it on purpose, and the test says how to take the new one), `PlankCoverExampleTest`. `DynamicsBulletTest` is renamed `DynamicsSweptTest`. The bodies no longer call `Math.sin`, `Math.cos`, `Math.toRadians` nor `Math.toDegrees`; no JDK API is added.

## Validation

The options are decided by the owner's answer of 2026-12-22; the details above await his review in the pull request. The hash of decision 4 was the same with JDK 21, with JDK 21 interpreted only and with JDK 25 on one Linux machine; the Windows, macOS and arm64 jobs of the CI are the check of the other systems, and no device ran it. Open: `OQ-327` (the fast path of `Angles`), `OQ-328` (two other tests of the push-out without tolerance). Left as found, without a question: a swept object placed one rounding error inside a floor is resolved by the two passes, not swept, at that step.
