# ADR-0557 — Rotation of the view of a camera

- Status: ACCEPTED
- Date: 2026-12-28
- Decision makers: project owner (the request of 2026-12-28 for cameras with "zoom, rotation, parallax layers, and several viewports at once (split screen)"); agent, under the delegation of the request, for the details
- Related requirements: `REQ-CAM-012`, `REQ-SPRITE-019` (added, VALIDATED); keeps `REQ-CAM-001` to `REQ-CAM-011`, `REQ-SPRITE-018` and `REQ-MP-001`
- Open questions resolved: none
- Supersedes / superseded by: completes [ADR-0029](0029-camera-details-view-transform-follow-shake-zoom.md) decision 7, which deferred the rotation, and [ADR-0351](0351-zoomed-world-view-mouse-wheel-and-zoom-keys.md), whose zoomed viewport may now be turned

## Context

A camera moves, zooms and frames, several of them share a frame, and parallax layers follow each. It could not turn: a game seen from above, where the car always points up, had to turn every tile and every sprite by itself, and the layers that fill the frame left its corners empty.

## Decision

1. **The camera turns, the viewport carries the angle, the renderers apply it.** `Camera.getRotation()` holds the angle; `CommandBuffer.setViewport(viewport, rotation)` takes that of the frame; the entries keep the positions of a view that is not turned. So every drawer of the engine and every game turns without a change, and the views of a split screen turn on their own.
2. **Degrees, counter-clockwise, of the camera.** The world turns the other way on the screen. A camera given the heading of a vehicle keeps it pointing up.
3. **About the center of the viewport, after the zoom.** The center is where the camera looks. The clip stays the rectangle of the viewport.
4. **The rotation is an argument, not a component of `Viewport`.** It changes at each frame of a turning view; a new record at each frame would allocate.
5. **`render-api` computes the placement once.** `RenderCommand.getPlacedX()`, `getPlacedY()`, `getPlacedRotation()`, `RenderStage.getPlacedLightX(index)` and `getPlacedLightY(index)` apply the viewport, the zoom and the rotation, in `double`. The backends draw there, each with its own scale. Without rotation the values are those of before, bit for bit.
6. **Margins cover the corners.** `CameraView` gives the whole pixels shown beside the frame on each axis; the tile maps, the parallax layers and the backgrounds take them. The places do not move, so a view that starts to turn does not jump.
7. **Two kinds of conversions.** Those of one coordinate give the place of drawing, before the rotation; those of two coordinates include it, for a pointer and for what is drawn over the view. One coordinate cannot be converted alone through a rotation.
8. **The rules of the camera hold for the turned view**: the bounds hold its upright box, the dead zone turns with it, the framing fits its box in it.
9. **The angle is not brought back in one turn**, so that an animation may make several turns and a step past `360` goes on. `turnTo` and `getNearest` take the shorter way.
10. **What works by lines of the frame does not turn**: planes and floors in perspective, line tables, effects and line scrolls, as they are not zoomed.

## Options considered

- **The game turns its entries.** No change of the renderers, but every drawer needs the angle, and tiles turned one by one open seams.
- **Draw the view in a texture, then turn the texture.** Also turns the effects by line, but asks each backend for a render target by view and samples the picture twice.
- **An angle in `Viewport`.** One argument less, but an allocation at each frame of a turning view.

## Consequences

- One viewport call turns a world: sprites, tiles, text, shapes, particles, lights and normal maps.
- At an angle that is not a quarter of a turn, pixel art is sampled at the nearest texel and its edges are jagged; nothing smooths them.
- A turned view draws more tiles: up to the box of the turned frame.
- A game that places a marker over a turned view, or reads a pointer, must use the conversions of two coordinates.
- No new JDK API: shared code runs on Android as on the desktop.

## Validation

Accepted on 2026-12-28 from the request of the owner; the details are the agent's, reviewed in its pull request.
