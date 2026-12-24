# ADR-0502 — Camera framing of several points

- Status: ACCEPTED
- Date: 2026-12-24
- Decision makers: owner (request of 2026-12-24: a showcase fighting game whose view zooms out when both fighters go apart and back in when they come close, "add new Engine features as needed (avoid specific in showcase if it worth the effort)"); agent for everything below, the details reviewed in the pull request
- Related requirements: `REQ-CAM-011` (new), `REQ-CAM-002`, `REQ-CAM-004`, `REQ-CAM-005`, `REQ-CAM-008`, `REQ-CAM-010`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

The camera follows one object or one point, and zooms on request ([ADR-0029](0029-camera-details-view-transform-follow-shake-zoom.md), [ADR-0092](0092-camera-follow-and-smoothing.md), [ADR-0093](0093-camera-zoom-animation.md), [ADR-0461](0461-images-texts-and-scenery-drawn-through-one-shape.md)). A versus game, a game with several players on one screen or a fight against a boss needs several points in view: a game could compute their middle and give it to `CameraFollow.setTarget`, but the zoom would have to be asked with `CameraZoom.set`, which is not interpolated, or with a new `animate` at each step, whose curve starts again each time. The smoothing, the bounds and the interpolation belong to the camera, so the framing does too.

## Decision

1. **A part of the camera**, `CameraFraming`, given by `Camera.getFraming()`, created with the camera and never replaced, as the follow, the zoom, the bounds and the shake ([ADR-0484](0484-one-reader-of-the-camera-per-frame-and-the-parts-of-camera.md)). It runs in `Camera.update`, in the place of the follow.
2. **The points are given at each step**, `clear()` then `add(x, y)`. The framing keeps their box only, so there is no capacity, no index and no allocation. One point is allowed. Without point the framing runs and the camera keeps its view.
3. **The margin is in meters**, per axis, on each side of the box, as the offset, the bounds and the sizes of the objects.
4. **The desired zoom** is the largest one at which the view on the desired center shows the box and its margin on both axes. With an offset, it counts the side the offset takes the view away from. It is raised to the zoom at which the view is no larger than the bounds, then clamped to the range of the framing, `[0.25, 1]` by default, then to the range of the camera.
5. **The smoothing** is the law of the follow, `1 - exp(-step / timeConstant)` with `StrictMath.expm1`, on the center and on the zoom value, each with its time constant, `0` by default.
6. **The last start wins** between the follow and the framing. Starting one stops the other; stopping one starts nothing. `CameraFollow.setTarget` is a start, at each call.
7. **A zoom request is not refused while the framing runs.** The start of the framing stops a running animation; an animation asked afterwards plays to its end, the framing moving the center only, and the framing then takes the zoom back from there. An immediate zoom is where the framing goes on from. The anchor of a request is ignored, as while following.
8. **`Camera.snap()`** puts the center and the zoom on the desired ones, both without a sweep, but the zoom of a running animation.

## Options considered

### The margin as a fraction of the view

Rejected: the margin of a game is first the half size of its characters, known in meters, which would have to be turned into another fraction at each zoom. A margin in pixels for a heads-up display is a wider margin in meters or an offset.

### A list of points with a capacity, or keys sampled through the `FollowLookup`

Rejected: only the box counts, and the game has the positions at hand. A key per object would need a list, its removals and a rule for an absent object, where `clear()` and `add` say it all.

### The framing owns the zoom, a request refused or ignored

Rejected: an ignored request hides an error, and a refused one forbids the close-up of a last blow, which a game asks with one `animate`.

### A framing above the follow, both running

Rejected: two parts would move one center. A game that wants a follow gives its point alone to the framing.

### The bounds ignored by the zoom

Rejected: at a zoom where the view is larger than the bounds, the frame shows what lies outside the level, although the points inside the bounds can all be seen without it.

### The smoothing on the width of the view instead of the zoom

Not chosen: both are frame-rate independent; the zoom is the value the range, the animation and the readers use, and its closed form is that of the follow.

## Consequences

- Positive consequences: a game with two or more characters on one screen gives their points and writes no camera code; the depth of a `Projection` set from the camera follows with no change.
- Costs / constraints: a smoothed view is late on fast points, which the margin has to cover; bounds lower than the view keep the camera from zooming out, since both axes count.
- Impact on modules and APIs: `camera` gains the public class `CameraFraming` and `Camera.getFraming()`; no signature changes. A follow started, or given a point, stops the framing.
- Impact on tests and documentation (including Android/DEX compatibility): `CameraFramingTest`, `CameraAllocationTest`, `CameraFramingExample` with its test, the device test `CameraTest`; the page [`camera.md`](../features/camera.md), `REQ-CAM-011`, the API index. The code uses `double` arithmetic, `Math.clamp` and `StrictMath.expm1`, which the camera already uses on Android.

## Validation

The request is the owner's; the details are reviewed in the pull request.
