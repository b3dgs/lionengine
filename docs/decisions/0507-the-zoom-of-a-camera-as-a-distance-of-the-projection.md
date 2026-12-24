# ADR-0507 — The zoom of a camera as a distance of the projection

- Status: ACCEPTED
- Date: 2026-12-24
- Decision makers: owner (requests of 2026-12-24: a new showcase fighting game, "Zoom out if both players go left and right, and re zoom in if they are getting close", "add new Engine features as needed (avoid specific in showcase if it worth the effort)", then "add the two engine candidates in this run"); agent for everything below, the details reviewed in the pull request
- Related requirements: `REQ-DEPTH-006` (new), `REQ-DEPTH-001`, `REQ-CAM-011`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0250](0250-two-and-a-half-d-depth-a-shared-projection-depth-layers-and-parallax-by-depth.md) and [ADR-0502](0502-camera-framing-of-several-points.md)

## Context

`Projection.setCamera(camera, alpha, z)` follows the 2D camera of a game with its zoom as the zoom of a lens: every scale is multiplied by it, that of the mountains as much as that of the fighters. A camera that frames several points zooms out to keep them in view, and a scene in depth then shrinks as a flat picture. What is wanted is a camera that moves back: the plane of the game takes the scale of the zoom, the far things hardly change. The stage of a game had to read the scale of the view itself and turn it into a depth.

## Decision

1. **A second method, `setCameraDolly(camera, alpha, z)`**, beside `setCamera(camera, alpha, z)`, with the same arguments, the same reading of the camera (position, shake, zoom) and the same refusals.
2. **The law.** The camera of the projection goes to the depth `z + (zRef - zRef / zoom)`, and the zoom of the projection is `1`. The plane at `z + zRef`, which the plain call draws as the 2D camera does, is at the distance `zRef / zoom` and is drawn the same. `z` is the depth of the camera at a zoom of `1`, where both calls give the same bits.
3. **The reference depth of the pull back is that of the projection**, at the time of the call. It is what already ties the plane of a 2D camera to a depth; the field of view follows it.
4. **A zoom above `1` moves the camera forward**, toward the plane and never beyond it.
5. **The near and far limits do not follow.** They are distances from the camera, as everywhere. The plane is hidden when `zRef / zoom` leaves them, at a zoom of `16` or more and under `1 / 64` by default; a game with another range sets them. A depth beyond the range of `double` is refused.
6. **Nothing changes in the layers.** `DepthLayer` and `DepthFloor` read the depth of the camera. A `ParallaxLayer` is at a distance from the camera: it moves the same at every zoom; one that stands at a world depth is drawn at `projection.getDistance(depth)`.

## Options considered

### A mode of the projection

`setZoomMode(...)` read by `setCamera(camera, alpha, z)`. One more state, and a call whose effect is not seen where it is written. The choice belongs to the call that takes the camera, made once in a game.

### An argument for the reference depth

`setCameraDolly(camera, alpha, planeZ, distance)`. With a distance other than the reference depth, the plane is not drawn at the scale of the camera, unless the zoom of the projection corrects it, which is what `setReferenceDepth` does already.

### The depth of the plane as an argument, in place of that of the camera

Shorter to write for a plane at `0`, `-zRef` being then implicit. But the third argument of two methods that replace each other would have two meanings.

### A mix of both, a part of the zoom in the lens

The effect of a film camera that moves and zooms against its move. No game asks for it; `setCamera(x, y, z)` and `setZoom(zoom)` write any mix.

## Consequences

- Positive consequences: a game chooses between a lens and a distance by the name of a call; the camera framing gives a scene in depth the movement of a camera that pulls back, without a computation in the game.
- Costs / constraints: a sprite nearer than the plane grows fast when the camera moves forward, and disappears at the near limit.
- Impact on modules and APIs: `camera` only: `Projection.setCameraDolly`. No format, no dependency.
- Impact on tests and documentation (including Android/DEX compatibility): `ProjectionDollyTest`, `ProjectionAllocationTest`, `DepthDollyTest` of `scenery`, `DepthDollyExampleTest`, `DepthTest.testProjectionDolly` for a device; [`features/two-and-a-half-d.md`](../features/two-and-a-half-d.md), "Projection". `double` arithmetic, no JDK API.

## Validation

Accepted on the request of the owner of 2026-12-24, the details reviewed in the pull request.
