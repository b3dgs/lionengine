# ADR-0625 — A circle and a box set from their sizes

- Status: ACCEPTED
- Date: 2026-12-30
- Decision makers: project owner (asked for the fix of the memory used at each network update on 2026-12-30), agent for the details below
- Related requirements: `REQ-RT-006`, `REQ-MP-013`, `REQ-DYN-006`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

A client reads each received body into an instance that was reset, so it sets the shape at every reading. `RigidBody.setShape` takes a `Circle` or an `OrientedBox`, which the codec creates each time only for the body to copy its sizes. In steady state, each update of a moving circle or box leaves garbage on the client, against REQ-RT-006.

A codec is one constant used by the server and the client of a process, maybe on two threads: it cannot keep a shape of its own to fill again.

## Decision

1. **`ShapeParts.setCircle(body, radius)` and `ShapeParts.setBox(body, halfWidth, halfHeight)`** set the shape from its sizes, in the instances the body keeps. The shape, the mass and the inertia are those `setShape` gives, bit for bit. A size not positive and finite is refused by an `IllegalArgumentException`, the shape left unchanged.
2. **The codec of a rigid body uses them**, so that reading any shape allocates nothing. The bytes sent do not change.

## Options considered

- **Methods of `RigidBody`**: the first place to look, but the class already has the 50 methods the quality rules allow, and a game that builds a body has no need of them.
- **Changing the circle or the box the body gives**: no new method, but the body gives them read only, and a body that was reset has none.
- **A shape kept by the codec**: not safe for two threads.

## Consequences

- Positive: a client of moving circles and boxes allocates nothing in steady state.
- Costs / constraints: two ways to set a circle or a box; `setShape` stays the one of a game.
- Impact on modules and APIs: `dynamics` (`ShapeParts`, two methods), `multiplayer` (the codec).
- Impact on tests and documentation (including Android/DEX compatibility): `ShapePartsTest`, `RigidBodyReplicationTest`; no JDK API beyond those the modules already use.

## Validation

`RigidBodyReplicationTest`: turning polygons, compounds, circles and boxes are sent, applied and interpolated without allocation.
