# ADR-0377 — Circles and rigid bodies in the debug drawing: `CollisionBoxes` outlines a circle as a circle, `BodyOutlines` outlines the rigid bodies, `debug` depends on `dynamics`

- Status: ACCEPTED
- Date: 2026-12-12
- Decision makers: project owner (2026-12-12: every recommended option of [`object-editors.md`](../features/object-editors.md), decisions 1 to 14, and every choice proposed by the batches of this run validated); agent for the names and the details below, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-DEBUG-004` (changed), `REQ-EDIT-012`
- Open questions resolved: none
- Supersedes / superseded by: none; extends [ADR-0215](0215-debug-overlay-module.md) decisions 1 and 7 (the dependencies of `debug`, the collision boxes); applies decision 3 of [`object-editors.md`](../features/object-editors.md) (engine change request 2 of phase E4)

## Context

The collision preview of the object editor (phase E4) draws the shapes of an object with the engine's own debug drawing, so that the editor shows what the game's debug overlay shows ([`object-editors.md`](../features/object-editors.md), decision 3, option A). `CollisionBoxes` ([ADR-0215](0215-debug-overlay-module.md) decision 7) outlined every `Collidable` as its box, a circle ([ADR-0210](0210-kinematic-collision-circles-rays-swept-and-solid-objects.md)) as its bounding box, and nothing drew the `RigidBody` of `dynamics` ([ADR-0224](0224-rigid-bodies-batch-1-shapes-mass-and-manifolds.md), [ADR-0227](0227-rigid-bodies-batch-2-dynamic-bodies-and-solver-details.md)): the object files of Fox Hop, which name only `lionengine:rigid-body`, showed nothing.

## Decision

1. **A circle as a circle.** `CollisionBoxes` outlines a `Collidable` whose shape is a circle (`isCircle()`) with `Shapes.circle`, centered on the interpolated position plus the offset, of the radius times the scale of the `ViewTransform`; a box is drawn as before. A shape of no area draws nothing; the return value counts the shapes drawn. No new method.
2. **`BodyOutlines` (new, public, `debug`).** `new BodyOutlines(World, TraitStorage<Transformable>, TraitStorage<RigidBody>)`, the same shape as `CollisionBoxes`: a query of both traits created with the object; `setColors(int solid, int sensor)`, `getSolidColor()`, `getSensorColor()`, the constants `DEFAULT_SOLID` and `DEFAULT_SENSOR` equal to the solid and trigger colors of `CollisionBoxes` (green, yellow); `int draw(CommandBuffer, Shapes, ViewTransform, double alpha)`, returning the bodies drawn, with the refusals of `CollisionBoxes.draw` (`IllegalArgumentException` for a `null` or an `alpha` outside [0, 1], nothing drawn then).
3. **Where a body is drawn.** Around its center of mass, which is the position of its `Transformable` interpolated with `alpha` ([ADR-0227](0227-rigid-bodies-batch-2-dynamic-bodies-and-solver-details.md)); at its current angle (`getAngle()`, not interpolated: a body keeps no previous angle). A circle with `Shapes.circle`; an oriented box or a convex polygon with one `Shapes.line` per edge between its vertices (flat ends, so a corner may miss a fraction of a pixel). The vertices are taken from the shape of the body relative to its last pose and turned by the difference between the angle of the body and the angle of that pose, so a body that no `DynamicsSystem` stepped yet (the object preview of the editor runs no system, decision 5 of the page) is drawn at its position and angle as a stepped one is. A body without a shape draws nothing; a sensor is drawn in the sensor color.
4. **The dependency.** `debug` depends on `dynamics` (main scope); `physics`, whose `ConvexShape` the drawing reads, comes through `dynamics`. Both are shared modules already in the Android build, so the Android verification build is unchanged in kind. No engine module depends on `debug`.
5. **`DebugOverlayExample`.** The world of the example gains a ball (a `Collidable` circle, standing still) and a plank (a `RigidBody` oriented box, no dynamics system, turned 45 degrees per second by the example), outlined by `CollisionBoxes` and `BodyOutlines`; `getPlankAngle()` is added to the example for its test.
6. **Not changed.** `DebugOverlay`, and the Fox Hop development build, which keeps outlining its `Collidable` actors only: outlining its rigid bodies is a showcase change left to a later batch.

## Options considered

- Drawing a polygon as a filled shape, or with joined corners (rejected): `Shapes` has lines, rectangles and circles only (ADR-0197); a debug outline does not need joints.
- Interpolating the angle (rejected): `RigidBody` keeps no previous angle, and adding one is a change of `dynamics` that nothing else needs.
- Reading the placed shape as it is (rejected): the shape is placed by the step only, so the editor preview, which runs no system, would draw every body at the origin.
- One class drawing both traits (rejected): a game without `dynamics` would have to register `RigidBody`; two drawers keep the queries apart, each with the shape of `CollisionBoxes`.

## Consequences

- Positive consequences: the debug overlay of a game and the collision preview of the editor show circles and rigid bodies the same way; Fox Hop's object files can be previewed.
- Costs / constraints: `debug` gains `dynamics` and `physics` on its class path; one cosine and one sine per body with a box or a polygon, per frame (`Math.cos`, `Math.sin`, no allocation measured).
- Impact on modules and APIs: `debug` (new public `BodyOutlines`; the Javadoc of `CollisionBoxes`), its POM, its row and diagram line in [`../architecture/modules.md`](../architecture/modules.md); `examples` (`DebugOverlayExample.getPlankAngle`).
- Impact on tests and documentation (including Android/DEX compatibility): `CollisionBoxesTest.testCircle` and circles in its allocation test; `BodyOutlinesTest`; `DebugOverlayExampleTest`; `REQ-DEBUG-004`, its traceability row, the API index row, [`../features/debug-overlay.md`](../features/debug-overlay.md) and the "Debug overlay" area of [`../engine-features.md`](../engine-features.md). Plain Java 21, no Java API beyond those `debug`, `dynamics` and `physics` use already.

## Validation

`CollisionBoxesTest` (a circle against `Shapes.circle` at the same center and radius, a circle of radius 0 drawing nothing, no allocation with circles), `BodyOutlinesTest` (a circle at the interpolated position; a box given at another pose drawn at the angle of the body, in the sensor color; a polygon around its centroid, the same before and after a step of `DynamicsSystem`; the colors; the refusals; no allocation), `DebugOverlayExampleTest` (the entries of the ball and the plank, the angle of the plank), and the Android verification build.
