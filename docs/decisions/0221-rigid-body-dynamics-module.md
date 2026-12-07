# ADR-0221 — Rigid-body dynamics in an optional module

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: project owner (answers to `OQ-222` of 2026-12-07: "Accept all recommended", the recommended option of each point, 1A, 2A, 3A, 4A, 5A, 6A); written by the agent on the owner's request of 2026-12-07 ("Specify only": a feature page and a proposed decision, no code before the owner's answers)
- Related requirements: `REQ-PHYS-003`, `REQ-DYN-001` to `REQ-DYN-005` (created on acceptance from the requirements R1 to R6 of [`../features/rigid-bodies.md`](../features/rigid-bodies.md), all Should); kept: `REQ-PHYS-001`, `REQ-PHYS-002`, `REQ-DET-001`, `REQ-DET-002`, `REQ-RT-006`, `REQ-PERF-001`
- Open questions resolved: `OQ-222`
- Supersedes / superseded by: amends [ADR-0210](0210-kinematic-collision-circles-rays-swept-and-solid-objects.md) decision 1 (its non-goal "a full physics engine (rigid bodies, mass, rotation, friction, bounce, joints)" becomes "not in the core modules: rigid bodies are the optional module `dynamics`") and the matching non-goal of [`../vision.md`](../vision.md); the kinematic collision of ADR-0210 stays unchanged and stays the default

## Context

[ADR-0210](0210-kinematic-collision-circles-rays-swept-and-solid-objects.md) made collision kinematic: circles, rays, sweeps, solid, platform and pushable objects, no mass, inertia, rotation, friction, restitution, impulses or joints, and kept "a full physics engine" among the non-goals of `vision.md`. The owner asked on 2026-12-07 to lift that limitation, and chose to specify it first: this decision was proposed with the choices open in `OQ-222`, and the owner took the recommended option of each point the same day.

What a game cannot do today: a stack of boxes that topples, a ball that bounces and rolls, a crate that slides on ice and stops on sand, a rope bridge, a swinging lamp, a ragdoll, a vehicle on two wheels, a physics puzzle. A game would need its own solver or an external library, with no access to the engine's world, traits and broad phase.

Constraints that any option keeps: headless shared code on `core` (ADR-0021), no frontend type, Android/DEX from API 26 (ADR-0001, ADR-0162), no allocation per step once warmed up (`REQ-RT-006`), determinism for a given sequence of inputs on one machine (`REQ-DET-001`) without a bit-exact promise between the JVM and Android (`REQ-DET-002`), meters, seconds, degrees in every public API and counter-clockwise rotation from `+X` (ADR-0013, ADR-0014, ADR-0016), steps of a fixed duration (ADR-0017).

## Decision

The recommended option of each point of `OQ-222`, taken by the owner on 2026-12-07 (point 6, A: the default values of the feature page as written); the details and default values are in [`../features/rigid-bodies.md`](../features/rigid-bodies.md).

1. **Module (point 1, A).** A new optional headless module `dynamics` (`lionengine-dynamics`), project code, on `core`, `physics`, `ecs` and `traits` only; the core modules do not depend on it, and a game that does not use it pays nothing.
2. **Bodies (point 2, A).** A new trait `RigidBody` beside `Transformable` (which keeps the position of the center of mass): a body type (`STATIC`, `KINEMATIC`, `DYNAMIC`), one shape (circle, oriented box or convex polygon of 3 to 8 vertices, in `physics`), a density from which the mass and the moment of inertia follow, the angle in degrees, the linear and angular velocities, damping, a gravity scale, a friction and a restitution, a layer and a mask, and a sleep state.
3. **Solver (point 3, A).** Sequential impulses with warm starting and persistent contacts, a fixed number of iterations, Coulomb friction, restitution above a velocity threshold, a split position correction, sleeping islands; every order by body ID and contact key, so a step depends only on the world.
4. **Joints (point 4, A).** A first set: distance (rigid or a spring), revolute (a pin, with limits and a motor) and weld; others later, each by its own decision.
5. **Coexistence (point 5, A).** An object is either a rigid body or a mover of the kinematic push-out, never both. The solid tiles of the `ShapeQuery` and the objects of role `SOLID` and `PLATFORM` are static or kinematic bodies for the rigid bodies; a dynamic body is a solid object for the kinematic movers (they stand on it and are stopped by it), and a mover walking into a dynamic body pushes it with a bounded impulse. Contacts go to a listener of the module, at most one event per pair and step.

## Options considered

The options of each point are listed in `OQ-222`; the main alternatives:

### An external library (point 1, B)

dyn4j (BSD 3-Clause) or JBox2D (BSD 2-Clause), adapted by the optional module. Mature solvers and joints at once. Costs: a dependency to record and verify on Android/DEX (ADR-0032, [`../dependencies.md`](../dependencies.md)), its own object model beside the ECS (bodies mirrored into traits each step, allocations in the library's step to measure), its own units and conventions to convert, and its release cycle. Not chosen: the engine keeps its collision code in project code so far, and the subset a 2D game needs is small enough.

### No rotation (point 2, B)

Mass, friction and restitution on axis-aligned boxes and circles only. Much smaller, and enough for bouncing balls and sliding crates, but no toppling stack, no wheel, no joint that swings. Not chosen: rotation is most of what a game asks a physics engine for.

### Rigid bodies in `physics` and `traits` themselves (point 1, C)

No new module, but every game would carry the solver, and `traits` would grow a second response model beside the kinematic one. Not chosen.

### Keep the non-goal

Leave ADR-0210 unchanged: games needing physics bring their own. Not chosen: the owner accepted the module.

## Consequences

- Positive: games get stacks, bounces, friction, ropes and hinges with the engine's world, traits, broad phase, determinism and allocation rules, and keep kinematic characters beside them.
- Costs / constraints: the largest feature of the engine after the renderers; a solver is hard to make stable (stacks, jitter, tunnelling), so the batches carry reference scenes with measured tolerances and a benchmark; the module needs its own Android device test.
- Impact on modules and APIs: a new module `dynamics`; new shapes and a contact manifold in `physics`; `traits` gains only what the coexistence needs (a dynamic body seen as a solid object); `multiplayer` gets a codec of `RigidBody` in a late batch; no change to the existing public APIs.
- Impact on tests and documentation (including Android/DEX compatibility): unit tests of the shapes and manifolds against references, solver scenes (stack, pendulum, ramp, bounce) with tolerances, allocation, determinism and benchmark tests, a device test; `vision.md`, `engine-features.md` and `requirements.md` updated on acceptance; the module documents and the API index updated by the batch that adds each module or type. Only `Math` functions of API 1 are planned (`sin`, `cos`, `atan2`, `sqrt`, `abs`, `min`, `max`); their results may differ in the last bits between the JVM and Android, which `REQ-DET-002` allows.

## Validation

Validated by the owner's answers to `OQ-222` on 2026-12-07 (the recommended option of each point): `REQ-PHYS-003` and `REQ-DYN-001` to `REQ-DYN-005` created, [`../features/rigid-bodies.md`](../features/rigid-bodies.md) set to `VALIDATED`; batch 1 starts from it.
