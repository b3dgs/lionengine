# ADR-0590 — Bodies of several shapes

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (request of 2026-12-29: bodies of several shapes or concave, and bodies that no longer fall through slopes and one-way tiles); agent for the details below, reviewed in the pull request
- Related requirements: `REQ-PHYS-004`, `REQ-DYN-006`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

A rigid body has one convex shape. A hammer, a cup or a cart needs several bodies welded together, which costs joints, gives several contacts for one object and bends under a load.

## Decision

1. **`CompoundShape` of `physics` holds the parts**, circles and convex polygons, placed by one pose. A box is kept as a polygon of four corners. The body takes a copy (`RigidBody.setShape(CompoundShape)`), shifted so that its center of mass is the position of the body.
2. **A concave shape is an outline cut into convex parts** when it is added (`addOutline`): triangles joined while they stay convex and within 8 vertices. An outline that crosses itself or turns clockwise is refused, as a polygon is.
3. **An overlap of two parts counts twice in the mass.** The union of any two shapes is not computed: a game that wants an exact mass gives parts that do not overlap.
4. **The parts share the properties of the body**: density, friction, restitution, layer, mask, flags.
5. **The narrow phase meets each part on its own, the events see one body.** The solver has a manifold per pair of parts; a listener receives one contact per pair of bodies, whose impulse is the sum and whose normal and point are those of the strongest part. The movers of the kinematic collision receive one solid per part.
6. **A definition file gives `outline` or `parts`.** The network codec does not replicate a compound, as it does not replicate a polygon.

## Options considered

### Welded bodies

Rejected: a weld is solved by iterations, so it bends, and the object is several bodies for the contacts, the rays and the sleep.

### A concave shape in the narrow phase

Rejected: a manifold of two concave shapes has no single normal; the convex parts reuse the manifolds and their tests as they are.

### Properties for each part

Not done: no game needs it, and it can be added later without a change of this contract.

## Consequences

- Positive consequences: any solid shape is one body, with one contact, one mass and one sleep.
- Costs / constraints: a body costs a manifold per part that touches; adding a part allocates, a step does not.
- Impact on modules and APIs: `physics` (`CompoundShape`, `MassData.compute`), `dynamics` (`RigidBody.setShape`, `isCompound`, `getCompoundShape`, the parameters `outline` and `parts`), `debug` (each part drawn), `traits` (consecutive solids of one body share its ID). A body of one shape gives the same bits as before.
- Impact on tests and documentation (including Android/DEX compatibility): `CompoundShapeTest`, `DynamicsCompoundTest`, the example `SledgeHillExample`; no API beyond those the modules already use.

## Validation

The request is the owner's; the details are reviewed in the pull request.
