# ADR-0624 — Polygons and compounds over the network

- Status: ACCEPTED
- Date: 2026-12-30
- Decision makers: project owner (asked for polygon and multi-shape bodies over the network on 2026-12-30), agent for the details below
- Related requirements: `REQ-MP-013`, `REQ-DYN-006`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part decision 5 of [ADR-0257](0257-rigid-bodies-batch-5-coexistence-with-kinematic-collision.md) (a polygon written without its vertices) and decision 6 of [ADR-0590](0590-bodies-of-several-shapes.md) (a compound not replicated)

## Context

`DynamicsCodecs.RIGID_BODY` replicates every field of a body but the vertices of a polygon and the parts of a compound: a game sets them itself on both sides. A shape that changes, or that only the server knows, cannot reach a client.

The placed vertices a body gives are rounded by its angle, and `setShape` shifts a shape to its center of mass each time. A copy made from them differs from the original in the last bits, so a client would find its prediction wrong at each snapshot.

## Decision

1. **The codec writes the vertices of a polygon and the parts of a compound**, all `double` values exact, as kinds `3` and `4`. The layout is documented by `RigidBodyCodec`. A game has nothing to declare.
2. **A body gives and takes its shape as it keeps it**: `ShapeParts.get(body)` gives the values around the center of mass at an angle of `0`; `edit(body)` then `apply(body)` give them to another body without shifting them. The two bodies have the same shape, mass and inertia, bit for bit.
3. **Parts that do not form a shape are refused by a return value**, the shape left unchanged, so that a codec fails its reader without an exception.
4. **Reading a polygon or a compound allocates nothing** once the body held shapes as large: the parts, the polygon and the compound are used again. `CompoundShape.clear()` keeps its instances for the parts added next.

## Options considered

- **Both sides build the shape from the same definition**, as before: nothing to send, but a shape made or changed during a match stays on the server.
- **A replicated trait of its own for the shape**, sent only when it changes: the smallest messages, but a schema takes one replicated trait per trait type, so a body would need a second trait that its game keeps in step with the first.
- **The coordinates as `float`**: half the size, but not the shape of the server, so a predicted body would drift.

## Consequences

- Positive: any body is replicated and predicted, whatever its shape, and its shape may change.
- Costs / constraints: a snapshot sends a trait whole when one of its values changed, so a moving body sends its shape again: 16 bytes per vertex. A quadrilateral takes 156 bytes, a hammer of two boxes and a circle 247, against 107 for a box. A body at rest sends nothing.
- Impact on modules and APIs: `dynamics` (`ShapeParts`), `physics` (`CompoundShape` uses its instances again), `multiplayer` (the codec). Both sides of a session need the same engine version, as for any change of a codec.
- Impact on tests and documentation (including Android/DEX compatibility): `ShapePartsTest`, `RigidBodyCodecTest`, `RigidBodyReplicationTest`, the example `ThrownToolsExample`; no JDK API beyond those the modules already use.

## Validation

`RigidBodyReplicationTest`: a client whose factory gives no shape has the bytes, the mass and the inertia of the server, predicts a thrown compound without a correction, and allocates nothing in steady state.
