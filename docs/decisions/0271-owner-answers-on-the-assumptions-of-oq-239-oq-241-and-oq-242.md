# ADR-0271 — Owner answers on the assumptions of OQ-239, OQ-241 and OQ-242

- Status: ACCEPTED
- Date: 2026-12-08
- Decision makers: project owner (decision packet of issue #1268, "apply the packet with all recommendations": option A of its four points)
- Related requirements: `REQ-DEPTH-001`, `REQ-DYN-005`, `REQ-STD-020`
- Open questions resolved: `OQ-239`, `OQ-241`, `OQ-242`
- Supersedes / superseded by: none; confirms [ADR-0251](0251-two-and-a-half-d-batch-1-projection-signatures-and-details.md) decision 5, [ADR-0257](0257-rigid-bodies-batch-5-coexistence-with-kinematic-collision.md) decisions 1 to 5 and its limits, and [ADR-0262](0262-game-ai-batch-5-flocking-and-avoidance-signatures-and-details.md) decisions 4 and 5, as built

## Context

Three batches ran on a working assumption for a point no document settled, and recorded it as an open question for the owner: 2.5D depth batch 1 (`OQ-239`, picking while the 2D camera shakes), rigid-bodies batch 5 (`OQ-241`, five points of its prompt not put to the owner in an unattended session, and the limits of the batch) and game-ai batch 5 (`OQ-242`, the avoidance of the steering with one ray). The code of each batch is merged and works by its assumption. The review of 2026-12-08 gathered the three in one decision packet (issue #1268), the recommended option of each being the assumption already built.

## Decision

1. **Picking in depth while the camera shakes (`OQ-239`, option A).** No new API. `Projection.setCamera(camera, alpha, z)` keeps the shake (ADR-0250 decision 4, ADR-0251 decision 5), as its Javadoc states; a game that picks in depth during a shake sets the camera of the projection by its coordinates (`setCamera(x, y, z)`) from the center of the view without the shake.
2. **The points of rigid-bodies batch 5 (`OQ-241`, option A).** ADR-0257 decisions 1 to 5 are confirmed as built: the seam `SolidBodies` of `traits` set on `CollisionSystem` by `DynamicsSystem.attach`, the slots unchanged; the objects of role `SOLID` and `PLATFORM` read from the collision query each step as kinematic boxes, a platform one-way for a body above it at the start of the step; the push at the contact point, along X, bounded by the push force times the step; an object with `RigidBody`, `Collidable` and `Movable` refused at the flush; the codec and the factory `lionengine:rigid-body` in that batch.
3. **The limits of rigid-bodies batch 5 (`OQ-241`, option A).** They are the documented limits of the module, not open points: a body is its bounding box for the movers; the movers have no weight for the bodies and push along X only; the platform tiles of the collision are not bodies for the dynamics; a polygon body keeps on a client the shape its game gives it; the objects of role `PUSHABLE` are not bodies for the dynamics. They stay stated in ADR-0257 and in the row of `REQ-DYN-005`; lifting one is a new batch with its own ADR.
4. **The avoidance of the steering (`OQ-242`, option A).** One ray, as [`../features/game-ai.md`](../features/game-ai.md) states: it keeps the line of the heading off a shape, not the whole body; a game grows the shapes of its obstacles by the half size of its objects and keeps its flock loose, as `FlockExample` does. A swept box or several rays would be a public API of a later batch.

## Options considered

- `OQ-239`: (A, chosen) no new API; (B) a variant of `setCamera(camera, alpha, z)` without the shake.
- `OQ-241` points: (A, chosen) confirm the five as built; (B) change some, each by a new batch.
- `OQ-241` limits: (A, chosen) accept them as the limits of the module and close the question; (B) keep the question open until a game needs one.
- `OQ-242`: (A, chosen) one ray; (B) the box of the object swept along its heading; (C) several rays.

## Consequences

- Positive consequences: three open questions closed with no code change; what each batch built stands as decided, not as an assumption.
- Costs / constraints: the limits of decisions 1, 3 and 4 stay with the games: a game that picks during a shake, needs the weight of a character on a crate, one-way platform tiles for the bodies, or a flock that never touches its obstacles works around them or asks for a batch.
- Impact on modules and APIs: none.
- Impact on tests and documentation (including Android/DEX compatibility): `open-questions.md` and its sources, the "Open questions involved" lines of [`../features/two-and-a-half-d.md`](../features/two-and-a-half-d.md), [`../features/rigid-bodies.md`](../features/rigid-bodies.md) and [`../features/game-ai.md`](../features/game-ai.md), `engine-features.md`, the row of `REQ-DYN-005`. No test and no Android impact.

## Validation

Owner decision of 2026-12-08 on the decision packet of issue #1268: option A of each of its four points, the recommended ones.
