# Kinematic collision

Collision without forces: boxes and circles, ray casts, swept objects, solid objects that block, carry and push, pushable objects, and tracks that hold an object on walls and ceilings. There is no mass, rotation, friction nor bounce; those are the rigid bodies of [`rigid-bodies.md`](rigid-bodies.md).

- State: Available
- Modules: `physics`, `traits`, `multiplayer`
- Requirements: `REQ-PHYS-001`, `REQ-PHYS-002`, `REQ-STD-005`, `REQ-STD-009` to `REQ-STD-012`, `REQ-STD-014` to `REQ-STD-017`, `REQ-STD-022`, `REQ-MAP-008`, `REQ-MAP-009`, `REQ-DET-001`, `REQ-PERF-001`
- Decision records (the reasons, opened by number): ADR-0030, ADR-0034, ADR-0082, ADR-0083, ADR-0132, ADR-0136, ADR-0137, ADR-0210, ADR-0220, ADR-0257, ADR-0263, ADR-0292, ADR-0307, ADR-0312, ADR-0424, ADR-0463, ADR-0471, ADR-0476, ADR-0489, ADR-0494

## What it does

- Tells which objects overlap, by their exact shapes, and when they start and stop.
- Stops an object against the tiles and the solid objects, and slides it along them.
- Finds the first tile or object on a line, for a sight, an aim or a shot.
- Stops a fast object along its path instead of letting it cross a wall.
- Makes lifts, moving planks, doors and crates from a role on an object.
- Runs an object round a loop.

The shape, the layers, the pairs and the tile push-out of the plain objects are in [`standard-traits.md`](standard-traits.md); the slopes in [`tile-map-extensions.md`](tile-map-extensions.md); the sided cells in [`tile-sides-and-steep-slopes.md`](tile-sides-and-steep-slopes.md).

## Rules

Meters, Y up, finite `double` values.

### Shapes

- `Circle`: a center and a radius, zero or positive. The overlap is strict, as for boxes: two circles when `dx² + dy² < (rA + rB)²`, a circle and a box when the distance from its center to the nearest point of the box is under the radius. Shapes that only touch do not overlap. A circle of radius `0` overlaps only what strictly contains its center.
- `Collidable.setRadius` makes the shape a circle, its width and height both twice the radius; `setSize` makes it a box again. The offset is that of the center.
- A pair is kept by the exact test of the two shapes.
- A circle meets the tiles, the platforms and the solid objects as its bounding box, without a round corner.

### Rays and sweeps

- A ray goes from its origin along a displacement; the fraction `t` is in `[0, 1]`. A `RayHit` receives the fraction, the point, and the unit normal out of the shape met.
- An origin strictly inside a shape meets it at `0`, with the normal `(0, 0)`, and so does a sweep that starts overlapping. A ray without displacement meets only a shape that strictly contains its origin. A ray that only grazes a shape, along an edge, through a corner or along the seam of two tiles, meets nothing. A ray that enters a box exactly at a corner has the vertical normal.
- `Ray` tests a ray against a box, a circle or a convex shape, and sweeps a box or a circle against a still box or circle: the point is then the center of the moving shape at the contact. Two shapes that slide along each other do not meet.
- `RayCaster` casts over a `ShapeQuery`, such as a map, piece by piece, nearest first: 1 m a piece by default, about the size of a tile, at most 65,536 pieces. On a tie, the first shape of the query.
- `CollisionSystem.castRay(x, y, dx, dy, mask, hit)` returns the nearest object whose layer is in the mask, or `World.NO_OBJECT` and the hit unchanged. It never meets a trigger. On a tie, the lower ID. The objects are as they were at the end of the last step of the system: cast from a system after the slot 4000 or between two steps.

### Roles

| `CollisionRole` | What it does |
|---|---|
| `NONE` (default) | with a `Movable` and no trigger flag, a mover: stopped by the tiles and by the objects of the other roles |
| `SOLID` | blocks the movers on every side, is never moved by the collision, carries what stands on it, pushes what is in its way: a wall, a door, a lift |
| `PLATFORM` | blocks only a mover that falls onto its top, carries its riders, lifts what it meets moving up: a moving plank |
| `PUSHABLE` | with a `Movable`, a mover the others push on X, stand on and bump under: a crate; without one it does nothing |

- The roles act between objects whose layers and masks accept each other. A trigger never blocks nor is blocked.
- An object at rest on a solid one touches it without overlapping: it makes no pair.
- The roles and the swept objects act when the world has registered `Movable` before the system is created. Without it, the system only finds the pairs, and `setTiles` refuses tiles.

### Order of a step

`CollisionSystem`, slot 4000. In a step with an object of a role other than `NONE`, every loop goes in ascending ID.

1. **Solids.** For each `SOLID` or `PLATFORM` object that moved since the start of the step, by its `Movable` or placed by the game before the slot 4000:
   - a rider, a mover whose bottom stood on its top at the previous positions (within `1e-6` m, overlapping on X), is moved by its displacement, by one object per step, the one of the lowest ID; a wall in 2 still stops it;
   - another mover in its way is put against the side that moves, on X then on Y, only if it was beyond that side at the previous positions, or inside. A `PLATFORM` pushes only up, a mover that was at or above its top.
2. **Pushables**, then the **other movers**. Each is stopped on X, then on Y, by the solid tiles, the solid objects at their end positions, the platforms by the one-way rule, and the pushables. A swept one is moved along its path instead.
   - A mover of role `NONE` that walks into a pushable puts it against its side, if the pushable was ahead of it at the start of the step; else it is stopped as by a solid object. The pushable is itself stopped by the solid tiles, the solid objects, the other pushables and the other movers of role `NONE`, and never goes behind its place: no chain. The mover is then stopped against it. The mover that stops a pushable is neither moved nor told.
   - On Y nothing pushes a pushable; a mover that stands on one is not carried when it moves; a swept mover is stopped by it.
3. **Crush.** A mover carried or pushed in 1 that still overlaps a solid tile, a solid object or a pushable stays where it is and is reported, once per step while it lasts.
4. **Pairs**, then the exits, then the enters.

- The velocity of a stopped mover toward what stops it is set to `0`. A carried or pushed mover keeps its velocity, and so do a pushable and the mover that pushes it freely.
- A contact below grounds the `Jumpable` of the mover, a lift under it included.

### Swept objects

- `Collidable.setSwept(true)`, off by default. An object that is not swept must move by less than half of the smallest box in a step.
- Its box goes along its displacement and stops touching the first solid shape, or the platform met from above. The rest of its displacement on the other axis is swept again, so it slides: at most two contacts per step, one per axis. A corner is a contact below or above.
- The flag of a `SOLID` or `PLATFORM` object counts for its pairs only: nothing stops it.
- A swept object that overlaps a solid shape at its previous position, or that is carried, is resolved by the two passes.
- Its pairs are those of its end position and those it crossed, both objects moving: a target crossed in one step gives an enter, then an exit at the next step.
- At the edge of a floor, the sweep differs from the two passes: an object that walks off stays on it one step longer, and a diagonal move may land on the corner of a platform.

### Tracks

- `Track`, in `physics`: lines and arcs joined without a corner from a start and an angle in degrees, counter-clockwise; a positive sweep turns left, at most a full turn. Its up side is on its left. At a distance, clamped to its length, it gives a point, an angle and a direction. `cross` gives the first place a segment crosses from the up side, or `NO_CROSSING`.
- `TrackRider`: a gravity along the track (negative down, `0` by default) and a grip speed (`0` by default, never falling off).
- `TrackSystem`, slot 3100, after `Movement` and before `Collision`, for the objects with a `Transformable`, a `Movable`, a `Collidable` and a `TrackRider`; one change of state per step.
- The point of a rider is the middle of the bottom of its box. It enters a track when this point passes the start line forward, no farther from the start than its move plus `1e-6` m, or lands on it when it crosses, from the up side, a place whose up side faces up.
- Its speed at the entry is that of its velocity along the start, at the landing along the place crossed. Then, at each step, `speed += gravity * directionY * step`, within its maximum speed, and `distance += speed * step`.
- Past an end it leaves the track, moved beyond it by the distance left. Where the up side faces down, it falls off under the grip speed.
- Its box stays upright, its center at half its height along the up vector; its velocity is the direction times the speed. It is grounded by the collision from the step after it left. A loop left is not entered again, since it is entered only at its start, going forward.
- `removeTrack` makes its riders leave.

### Contacts

- `TileContactListener`: a tile stopped a mover. `SolidContactListener.onSolidContact(object, solid, side)`: a solid, platform or pushable object pushed, lifted or stopped a mover, or was pushed by it, at most one contact per axis; `onCrushed(object, solid)`: step 3 above, with the last object that pushed or carried the mover.
- The two passes tell X, then Y; a sweep tells its contacts in the order met. A pushable that is stopped is told with its own ID. A tile and an object that share the bound are told both, each to its listeners, except by a sweep, which tells the first met.
- `side` is the `MoverSide` of the mover that touches. When several objects stop it, the one whose center is the nearest on the other axis is told, the lower ID on a tie.
- A listener runs inside the step: it changes trait data and records structural changes, never updates the world.

### Tolerance

- A shape that enters the rows of a mover by at most `1e-6` m at its top or its bottom is no wall and does not crush it. On Y, a shape stops a mover only within its box less `1e-6` m at each side, and a bottom at most `1e-6` m under a top lands on it (ADR-0476, ADR-0489).
- Three narrow cases stay as they are (ADR-0494):
  1. a swept object that starts a step one rounding error inside a solid is resolved by the two passes until it moves on X: a very fast fall along a wall could cross a thin floor;
  2. an object at most `1e-6` m inside a wall that moves away on X by less than that depth is put on the other side of it;
  3. a swept object one rounding error under a row of sided cells with solid sides, without a move down, meets the side of the next cell.

### Determinism

The results depend only on the IDs, the positions, the shapes, the layers and the flags, never on the order of a query; the arithmetic is the same on every platform.

## API

Signatures: [`lionengine-physics.txt`](../agent-pack/api/lionengine-physics.txt), [`lionengine-traits.txt`](../agent-pack/api/lionengine-traits.txt).

| Type | Module | Example |
|---|---|---|
| `Circle`, `Ray`, `RayHit`, `RayCaster` | `physics` | `LineOfSightExample` |
| `Collidable`, `CollisionSystem` | `traits` | `RayCastExample`, `BulletExample` (swept) |
| `CollisionRole`, `SolidContactListener` | `traits` | `MovingPlatformExample`, `CrateExample` |
| `Track` (`physics`), `TrackRider`, `TrackSystem` | `traits` | `LoopExample` |

Fox Hop uses the three moving roles and a loop, Star Moth swept bolts, Grim Hollow rays for its arrows.

## Files and formats

In an object definition ([`ecs.md`](ecs.md)):

- `lionengine:collidable`: `width` and `height`, or `radius`, required, never both forms; `offsetX`, `offsetY` (`0`), `layer` (`1`), `mask` (`-1`, every layer), `trigger` and `swept` (`false`), `role` (`none`, `solid`, `platform`, `pushable`; `none` by default).
- `lionengine:track-rider`: `gravity` (`0`), `gripSpeed` (`0`, zero or positive). The members of every trait, with their units, are listed in [`parameter-schemas.md`](parameter-schemas.md), "Files and formats".

The codec of `Collidable` in `multiplayer` sends the shape, the swept flag and the role with the rest, exactly.

## Lifecycle and threads

- Runtime thread, in the update phase. The shapes, hits and casters belong to their caller, who uses them again.
- A new or reset `Collidable` is a box of size `0`, neither a trigger nor swept, of role `NONE`.
- A step costs in proportion to the pairs of boxes that share a cell: objects spread over the map cost little, objects gathered in one place make as many pairs as half the square of their number, whatever the order they are in. A group of 100 objects in one place costs about 0.4 ms, one of 250 about 2.5 ms, one of 500 about 10 ms and one of 1,000 about 45 ms, with its pairs reported (container); a mask that leaves the objects of the group out of each other's pairs halves it. A game that gathers hundreds of them gives them separate layers, or spreads them (`Flock`).
- Nothing allocates per step or per cast once the buffers fit the busiest one. A cast costs the cells it crosses, the push-out the objects near each other.

## Platforms

The same results on Android; no API to check beyond [`android-compatibility.md`](../android-compatibility.md).

## Editor impact

The schemas of the two traits above; the collision preview of the editor draws the shapes ([`object-editors.md`](object-editors.md)).

## Tests

- `physics`: `CircleTest`, `RayTest`, `RayShapeTest`, `RayCasterTest` and `TrackTest`, against brute force on seeded shapes; `ShapeQueryContract` for every query.
- `traits`: `CollisionSystemTest`, `CollisionRayCastTest`, `SweptCollisionTest`, `SweptPairTest`, `SolidCollisionTest`, `PlatformCollisionTest`, `PushableCollisionTest`, `PushOutRoundingTest`, `TrackSystemTest`, at 30, 60 and 120 steps per second; `CollisionAllocationTest`, `TileCollisionAllocationTest`, `TrackAllocationTest`; the factory contract tests.
- One test per example. On Android: `PhysicsTest` and `TraitsTest` of `android/verification`.

## Not done

- A circle pushed out of the tiles as a circle; a chain of pushed objects.
- A platform gives no speed to an object that leaves it: the game adds it.
- A mover pushed by two objects in one step may be left inside the first one, then reported as crushed.
- An area query of objects: the pairs and the listeners tell them.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 340
-->
