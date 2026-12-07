# ADR-0224 — Rigid bodies batch 1: oriented boxes, convex polygons, mass properties and contact manifolds

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: agent, under the delegation of rigid-bodies batch 1 (new signatures implementing the VALIDATED [`features/rigid-bodies.md`](../features/rigid-bodies.md) and [ADR-0221](0221-rigid-body-dynamics-module.md), `AGENTS.md` section 3), reviewed in the pull request of the batch and reversible by a superseding ADR; no question was open to the owner
- Related requirements: `REQ-PHYS-003`; keeps `REQ-PHYS-001`, `REQ-PHYS-002`, `REQ-DET-001`, `REQ-DET-002`, `REQ-RT-006`
- Open questions resolved: none (`OQ-223`, the angle range of a rigid body, is opened for batch 2)
- Supersedes / superseded by: none. It details decision 2 of [ADR-0221](0221-rigid-body-dynamics-module.md) for the shapes and item 3 of the step of the feature page ("narrow phase") for the manifolds

## Context

The feature page asks of `physics` an oriented box, a convex polygon of 3 to 8 vertices in counter-clockwise order (refused otherwise), mass properties from an area density, and contact manifolds of at most two points with a unit normal, depths and feature keys for every pair of circle, box and polygon, by separating axes and clipping, closest points for circles, without allocation. It leaves to the batch how a shape is placed in the world, what "convex" accepts, the frame of the center of mass, the sign of the normal, where a contact point lies, whether touching shapes are in contact, how a feature key is built and how the reference edge is chosen.

## Decision

1. **Placed shapes.** `OrientedBox` and `ConvexPolygon` are mutable values of world coordinates like `Box` and `Circle`: a box has a center, positive half extents and an angle; a polygon has local vertices, given once as `x0, y0, x1, y1, ...` and copied, and a pose (the world position of its local origin and an angle). The world vertices and the axis-aligned bounds are computed when the shape is set or moved (`setPose`), with `Math.cos` and `Math.sin` (API 1). Angles are in degrees, counter-clockwise from `+X`, kept as given: no normalization in a setter (ADR-0016).
2. **Valid shapes.** A box needs positive and finite half extents: a box of no area is no body. A polygon needs 3 to 8 vertices whose every vertex is strictly to the left of every edge it is not an end of: this refuses clockwise order, three vertices on one line, a repeated vertex, a concave or a crossed polygon (a pentagram turns left at every vertex) and a zero area. A refused value leaves the shape unchanged.
3. **Mass properties.** `MassData.compute(shape, density)` writes the mass (kg), the center of mass in world coordinates (m) and the moment of inertia about it (kg·m²), from a density positive or zero (kg/m²): the closed forms of the circle and the rectangle, and a fan of triangles from the first world vertex for a polygon. The local origin of a polygon need not be its centroid; batch 2 places the body at the center of mass.
4. **Normal and points.** `ContactManifold.collide(a, b)` fills the manifold of `A` and `B` (nine overloads) and returns whether they meet. The normal is the unit vector from `A` toward `B`. A point is the middle of the two surfaces: minus half its depth along the normal it is on the surface of `B`, plus half its depth on the surface of `A`; so swapping a circle and the other shape negates the normal and keeps the point and the depth. Two circles with the same center use the normal `(0, 1)`.
5. **Touching is a contact.** Shapes meet when their closed areas share a point: touching gives a point of depth `0`, and only points of depth `0` or more are kept. The strict overlap of `Box`, `Circle` and the kinematic collision (touching does not overlap) is unchanged: it is a detection rule, while a resting body needs its contact.
6. **Reference edge and clipping.** For two boxes or polygons, the separation of each hull is the largest, over its edges, of the smallest distance of the other hull's vertices in front of it; positive means apart. The edge of `A` is the reference unless that of `B` penetrates less by more than `ContactManifold.FACE_TOLERANCE`, `0.0005 m` (a tenth of the position slop of `0.005 m` of the feature page), so that a resting pair keeps its reference edge from step to step; the incident edge is the edge of the other hull most opposed to the reference normal; it is clipped to the two side planes of the reference edge, and its points behind the reference edge are the contact points. Every search keeps the first edge on a tie. The deepest point can then be shallower than the overlap along the normal, by at most the tolerance, when the clipping cuts the deepest vertex off the reference edge.
7. **Circles.** A circle against a box or a polygon: the edge of the largest separation of the center; when the center is inside, that edge and a depth of the radius plus the distance to it; otherwise the region of the closest feature, a vertex (the normal from the vertex to the center) or the edge.
8. **Feature keys.** An opaque `int` per point, equal while the same features touch and different for the two points of a manifold: for two hulls it packs the reference side, the reference edge, the incident edge and either the incident vertex or the reference vertex whose side plane cut the point; a circle against a hull uses the edge index, or the vertex index plus 8; two circles use `0`. The encoding is not a contract: a solver only compares keys.
9. **No allocation.** The shapes own fixed arrays of 8 vertices and normals, and the manifold owns its points and clipping buffers; filling a manifold, computing mass properties and moving a shape allocate nothing.

## Options considered

### Shapes in local coordinates, with a transform passed to each query

What a solver keeps per body. Not chosen: `Box` and `Circle` are world values; a placed shape keeps one style in `physics` and caches its world vertices once per move instead of once per pair.

### Points on the surface of `B` (as Box2D's manifold) or a contact point and a separation

Not chosen: the middle of the surfaces makes a swapped pair give the same points, and both surface points follow from the depth.

### Touching shapes not in contact, as the strict overlap

Not chosen: a body resting exactly on another would lose its contact and its warm-started impulse; batch 2 may still treat depths under its slop as it chooses.

### No tolerance in the choice of the reference edge

Exact minimum separation. Not chosen: two boxes of equal width stacked on each other switch between their two faces with rounding, which loses the feature keys from step to step.

## Consequences

- Positive: the narrow phase of batch 2 exists, verified against brute-force references; the dynamics module only places shapes and reads manifolds.
- Costs / constraints: vertices turned by `Math.cos` and `Math.sin` are exact on the JVM of one machine only (`REQ-DET-002`); the manifold of two hulls depends on their order within the tolerance.
- Impact on modules and APIs: new public types of `physics`: `OrientedBox`, `ConvexPolygon`, `MassData`, `ContactManifold`; no change to existing types; `physics` stays on `core` only.
- Impact on tests and documentation (including Android/DEX compatibility): unit tests, seeded brute-force reference tests of the nine ordered pairs (the Minkowski difference of the vertices for two hulls, exact signed distances for a circle), mass properties against closed forms and a grid integration, an allocation test; only `Math` functions of API 1 and `System.arraycopy`.

## Validation

`ContactManifoldReferenceTest`, `ContactManifoldTest`, `ContactManifoldAllocationTest`, `MassDataTest`, `OrientedBoxTest` and `ConvexPolygonTest` in `lionengine-physics`; reviewed in the pull request of rigid-bodies batch 1.
