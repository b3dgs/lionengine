# ADR-0220 — A pushed pushable is stopped by the other movers

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: project owner (2026-12-07: "Character blocks it", the recommended option, after the agent reported the case as a known limitation of collision batch 5); the details by the agent
- Related requirements: `REQ-STD-017`
- Open questions resolved: none (a case [ADR-0210](0210-kinematic-collision-circles-rays-swept-and-solid-objects.md) left open, asked and answered directly)
- Supersedes / superseded by: amends [ADR-0210](0210-kinematic-collision-circles-rays-swept-and-solid-objects.md) decision 4 (what stops a pushable pushed by a mover); the rest of ADR-0210 is unchanged

## Context

[ADR-0210](0210-kinematic-collision-circles-rays-swept-and-solid-objects.md) decision 4 makes a `PUSHABLE` object a mover that the movers of role `NONE` push on X, "one level, no chain", and the feature page lists what stops it: the solid tiles, the solid objects and the other pushables. Another mover of role `NONE` is not in that list. In the implementation of collision batch 5, a crate pushed into a second character therefore overlapped it; that character, resolved after the pushables, was pushed out of the crate on Y and popped on top of it. No test covered the case.

## Decision

1. **The other movers stop a pushed pushable.** When a mover of role `NONE` pushes a pushable on X, the pushable is stopped, besides the solid tiles, the solid objects and the other pushables, by every other non-trigger mover of role `NONE` whose box it would overlap, by the rule of layers and masks of the solid objects (each one's mask includes the other one's layer). The pusher is then stopped against the pushable, as when a wall stops it. The stopping mover is not moved, nor told: no contact is reported between a pushable and a mover of role `NONE` that stops it (the pusher still gets its contact with the pushable).
2. **Where the stopping mover is.** A mover already resolved in the step is at its current position; a mover not yet resolved is at its current X and its vertical reference (its previous Y, raised by the displacement of the object carrying it), the box the X pass of its own resolution uses. So a mover standing on the pushable does not stop it (it only touches its top), and a mover walking toward the pushable stops it where it would be.
3. **Still one level.** The pushable never pushes the mover that stops it (no chain, as decided by ADR-0210), and nothing changes for the objects of role `SOLID` and `PLATFORM`, which still push every mover in their way, pushables included, nor for the swept movers, which never push a pushable.

## Options considered

### The other mover stops the pushable (chosen)

The rule of another pushable applied to the characters: a crate pushed against a character stops, and so does its pusher. It keeps "one level, no chain" and needs no new contact.

### The pushable pushes the other mover

A crate would carry a character along until a wall. A push chain, which ADR-0210 decision 4 excludes; it would need the order of a chain resolution and a new contact. Not chosen.

### Keep the overlap and document it

The character pops on top of the crate, a visible defect in a platform game. Not chosen.

## Consequences

- Positive: a crate never enters a character; two characters pushing a crate from both sides hold it in place.
- Costs / constraints: the mover grid of the solids step also gets the box of each mover once resolved, and the boxes added for the movers an object moves cover their vertical reference too; a push queries that grid once per pushable pushed. No allocation per step once the arrays and grids fit the busiest step.
- Impact on modules and APIs: `traits` only, no public API change; the Javadoc of `CollisionRole.PUSHABLE` and `CollisionSystem` states the rule.
- Impact on tests and documentation (including Android/DEX compatibility): the regression test `PushableCollisionTest.testStoppedByMover`; `REQ-STD-017` and the feature page [`collision.md`](../features/collision.md) amended; no new JDK API.

## Validation

`PushableCollisionTest.testStoppedByMover` failed before the change (the second character ended on top of the crate) and passes after it: the crate stops against a standing character that stays on the floor, its pusher stops against the crate, a crate pushed from both sides does not move, and a character standing on a crate does not stop it. The other collision tests, the allocation tests and the determinism test pass unchanged.
