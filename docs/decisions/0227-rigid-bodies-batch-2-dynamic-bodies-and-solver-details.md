# ADR-0227 — Rigid bodies batch 2: the shared convex shape type, the angle range and the details of the bodies and the solver

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: project owner (the answer to `OQ-223`, option A, and the answers of 2026-12-07 to the four questions of the batch: the shared shape type, the reading of the stack test, the materials of the tiles and the origin of a polygon, each the recommended option A); agent for the rest, under the delegation of rigid-bodies batch 2 (new signatures implementing the VALIDATED [`features/rigid-bodies.md`](../features/rigid-bodies.md) and [ADR-0221](0221-rigid-body-dynamics-module.md), `AGENTS.md` section 3), reviewed in the pull request of the batch and reversible by a superseding ADR
- Related requirements: `REQ-DYN-001`, `REQ-DYN-002`, `REQ-PHYS-003`; keeps `REQ-DET-001`, `REQ-DET-002`, `REQ-RT-006`
- Open questions resolved: `OQ-223` (the angle range of a rigid body: `[0, 360)`); opened: `OQ-224` (the batch of the definition-file factory `lionengine:rigid-body`)
- Supersedes / superseded by: supersedes [ADR-0224](0224-rigid-bodies-batch-1-shapes-mass-and-manifolds.md) decision 4 in part (the nine `collide` overloads become four, decision 1 below); details decisions 2 and 3 of [ADR-0221](0221-rigid-body-dynamics-module.md) and the step of the feature page

## Context

Batch 2 adds the module `dynamics`: the trait `RigidBody`, `BodyType`, `DynamicsSystem` and `DynamicsSettings`, the step and its solver, and the solid tiles as static boxes. The feature page and ADR-0221 give the types, the defaults and the order of the step; they leave to the batch the duplication between `OrientedBox` and `ConvexPolygon` (batch 1 gave both the same accessors and the manifold nine overloads), the angle range (`OQ-223`: the feature page wrote `(-180, 180]`, ADR-0016 normalizes an orientation to `[0, 360)`), the materials and the filtering of the tiles, the origin of a polygon body, and how the solver reaches the stack test of the page at 30, 60 and 120 steps per second.

## Decision

1. **Shared convex shape type** (owner answer A). `ConvexShape`, a public abstract class of `physics` with a package-private constructor, holds the hull, the pose and the final accessors common to `OrientedBox` and `ConvexPolygon` (`setPose`, `getX`, `getY`, `getAngle`, the vertices, the bounds); the two classes extend it and keep their own setters. `ContactManifold.collide` has four overloads: two circles, a circle and a `ConvexShape`, a `ConvexShape` and a circle, two `ConvexShape`. `MassData.compute` keeps one overload per shape. No other class may extend `ConvexShape`.
2. **Angle range** (owner answer to `OQ-223`, A). The angle of a `RigidBody` is normalized to `[0, 360)` at each step, as ADR-0016 states for orientations; a value that rounds to a full turn reads `0`. Any finite value may be set; the angular velocity is not normalized. The feature page is corrected.
3. **Shapes of a body** (owner answer A for the polygon). The shape given is copied and its pose ignored: a circle and a box are centered on the center of mass at the angle of the body; a polygon keeps its vertices relative to its pose, turned back by its angle, and shifted so that their centroid is the center of mass, which the `Transformable` holds. A body without a shape is not stepped and its loads are cleared at each step.
4. **Types.** A static body never moves and keeps the velocities set on it without using them; a kinematic body moves and turns at its velocities, without gravity or loads, with an infinite mass; a dynamic body of zero density is refused. A fixed rotation gives an infinite inertia and keeps the angle. Loads (forces, torques, impulses, at the center or at a world point) are applied by the next step to a dynamic body, then cleared whatever the type.
5. **Tiles and filtering** (owner answer A). `DynamicsSettings` holds a tile friction, default `0.6`, and a tile restitution, default `0`, combined with the body's as two bodies are. The solid tiles of the `ShapeQuery` (`DynamicsSystem.setShapeQuery`) meet every dynamic body whatever its layer and mask; two bodies meet when one of them is dynamic and each one's mask includes the other one's layer; the layer and the mask of a body default to `Collidable.DEFAULT_LAYER` and `Collidable.ALL_LAYERS`.
6. **Order of the step**, all in ascending body ID: the velocities integrated (gravity times the gravity scale, forces and impulses, then damping as `1 / (1 + step * damping)`); the broad phase on the bounding boxes grown by the slop, the pairs sorted; for each dynamic body, the tiles found in its grown box sorted by their center (`y`, then `x`); the contacts kept in ascending key (the lower ID, the tiles before the bodies, the tile center, the higher ID); the velocity iterations; the positions integrated; the position iterations; the angle written back in degrees, normalized.
7. **Kept contacts.** A pair in contact at the previous step is tested with its second shape moved toward the first by the slop along the previous normal, the move removed from the depths: a point up to the slop apart stays a contact, of negative depth, whose target normal speed is its gap over the step (a speculative point), so a resting contact is not lost to a rounding gap.
8. **Velocity solver.** Each point is warm started with the impulses of the point of the same feature key in the contact of the same key at the previous step; a point without one takes those of the nearest previous point of that contact not taken yet whose anchor on the first body, in its frame, is at most the slop away (an incident vertex crossing the side of the reference edge of a box of the same width changes its key). Each iteration solves for each contact the friction of each point, clamped by the friction times its normal impulse, then the normal impulses of its two points together (the block solver of two unknowns, its four cases), or of its one point; a contact whose two points act as one (condition number of the block over `1000`) keeps one point. Restitution: a point approaching faster than the threshold targets the combined restitution times its approaching speed.
9. **Position solver.** Each iteration measures each point again from its two surface points moved with their bodies, along the normal of the step, and moves the bodies apart by the correction factor times the depth beyond the slop, without changing the velocities; the two points of a contact are corrected together (both position impulses when both are positive or zero, otherwise the deeper point alone).
10. **Stack test reading** (owner answer A). The test of the page ("within `0.01 m` of the initial positions") is read as: each box within `0.01 m` horizontally of its start, and vertically within its contacts below it times the slop plus `0.01 m`, since each resting contact settles near the slop of `0.005 m`; and each box within `0.01 m` between 1 s and 10 s (no drift, no topple).
11. **Allocation and determinism.** The arrays of the bodies, the contacts and the tiles grow to the busiest step, then a step allocates nothing; the same world and inputs give the same bits on one machine.

## Options considered

### `ConvexShape` as an interface

Not chosen (owner answer): an abstract class holds the shared hull and pose once and keeps the accessors final; a package-private constructor keeps the set of convex shapes closed.

### The angle in `(-180, 180]`

As the feature page wrote. Not chosen (owner answer to `OQ-223`): ADR-0016 keeps `(-180, 180]` for signed differences and `[0, 360)` for orientations, and an ADR prevails over a feature page.

### The strict reading of the stack test

Each box within `0.01 m` of its start in both axes. Measured with the defaults (8 and 3 iterations, slop `0.005 m`, factor `0.2`), the top box sinks `0.0514 m` at 30 steps per second, `0.0141 m` at 60 and `0.0035 m` at 120, horizontal moves under `2e-13 m`: the strict reading holds at 120 only, the stack being at rest. Not chosen (owner answer), the sink being the slop the page itself sets for each contact.

### Warm starting by feature key alone, sequential position correction, no kept contacts

Measured at 30 steps per second: without the nearest-anchor match the stack rocks from step 5 (keys change when the boxes shift by a rounding error) and topples; without the block position correction it moves `0.014 m` horizontally; without the kept contacts, points of depth `0` separate by a rounding gap and lose their impulses. Not chosen.

### Tiles filtered by a layer and a mask of their own

Not chosen (owner answer): a tile has no trait and the page names no tile layer; a game that wants a body through the tiles removes them from its `ShapeQuery`.

### A polygon body keeping the origin of its vertices

Not chosen (owner answer): the `Transformable` holds the center of mass, as the page states, and the solver turns a body about it.

## Consequences

- Positive: the stack, the bounce and the ramp of the page pass at 30, 60 and 120 steps per second with the defaults; measured: the top box of the stack sinks `0.0514`, `0.0141` and `0.0035 m`, under the bound of `0.06 m`, and no box moves more than `0.0097`, `0.00002` and `0.00000002 m` between 1 s and 10 s (at 30 steps per second still settling, close to the bound of `0.01 m`); the ball rebounds to `0.2561`, `0.2554` and `0.2551` of its drop height (a quarter within 5 %); the box on a ramp of 30 degrees slides down `0.86 m` in 2 s at a friction of `tan 30° - 0.05` (closed form `0.86 m`) and stays at `tan 30° + 0.05`.
- Costs / constraints: two stacked boxes of the same width touch exactly at the sides of their reference edge, so their feature keys change with rounding; the nearest-anchor match covers it. Kept contacts make a body leave a resting contact one slop later than its exact separation. `Math.sin`, `Math.cos` and `Math.toRadians` make the results exact on one machine only (`REQ-DET-002`).
- Impact on modules and APIs: new public type `ConvexShape` in `physics`, `ContactManifold.collide` reduced to four overloads; new module `dynamics` (`lionengine-dynamics`, on `core`, `ecs`, `physics` and `traits`) with `RigidBody`, `BodyType`, `DynamicsSystem` and `DynamicsSettings`; `examples` depends on it for `BoxStackExample`.
- Impact on tests and documentation (including Android/DEX compatibility): the solver scenes, the unit tests of the bodies and the settings, a determinism test and an allocation test; only `Math` functions of API 1, `Math.clamp` and a pattern `switch` with `case null` (both verified on API 26), `System.arraycopy` and arrays.

## Validation

`ConvexShapeTest` in `lionengine-physics`; `DynamicsSolverTest`, `DynamicsSystemTest`, `RigidBodyTest`, `DynamicsSettingsTest`, `DynamicsDeterminismTest` and `DynamicsAllocationTest` in `lionengine-dynamics`; `BoxStackExampleTest` in `lionengine-examples`; reviewed in the pull request of rigid-bodies batch 2.
