# ADR-0506 — The floor of a projection

- Status: ACCEPTED
- Date: 2026-12-24
- Decision makers: owner (request of 2026-12-24: a new showcase fighting game whose view moves and zooms out with the fighters over a 2.5D scene, and "add new Engine features as needed (avoid specific in showcase if it worth the effort)"); agent for everything below, the details reviewed in the pull request
- Related requirements: `REQ-FLOOR-004` (new), `REQ-DEPTH-001`, `REQ-DEPTH-002`, `REQ-FLOOR-002`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0250](0250-two-and-a-half-d-depth-a-shared-projection-depth-layers-and-parallax-by-depth.md) and [ADR-0256](0256-perspective-floor-a-line-table-with-two-sources-an-exact-walk-and-a-perspective-layer.md)

## Context

A `DepthLayer` places sprites by a `Projection` whose camera moves on three axes. The ground under them had two ways. `PerspectiveLayer` shows an image already drawn in perspective, each row at a scale set by hand: it agrees with a projection only while its camera keeps its height and its depth, and a camera that pulls back makes the sprites slide on it. Otherwise the game writes the `LineTable` of its ground, with the formulas of the projection turned over.

## Decision

1. **A type of its own, `DepthFloor` of `scenery`**, beside `DepthLayer`: `new DepthFloor(projection, image, texelsPerUnit)`, then `render(commands)` each frame, once the camera of the projection is set.
2. **The image is a map of the plane seen from above**: columns along X, rows along Z, the bottom row the nearest, as an artist draws a map. `setDensity(x, z)` gives the texels per meter of each axis, `setOrigin(x, z)` the world point of its bottom-left corner, `setHeight(y)` the height of the plane.
3. **Each line is the inverse of the projection at the center of the line**: the distance `d = (cameraY - height) * f / (y + 0.5 - vanishingY)`, `f = zoom * referenceDepth * pixelsPerUnit`, the row at `cameraZ + d`, and a start and a step of the line table from `cameraX` and `d / f`. The renderers draw it by their existing exact walk, without a change.
4. **Every line under the horizon is drawn.** The near and far limits of the projection hide sprites. Applied to the plane, the default far limit left one empty line between the foot of the mountains and the ground.
5. **`setWrap(x, z)` takes the `WrapMode` of the line tables on each axis**, `REPEAT` by default. `CLAMP` holds the edge of the image: a line has one width, so nothing can be left out left and right of an image but by its transparent border, and the rule is the same along Z.
6. **A plane above the camera is a ceiling**, by the same formula, on the lines above the horizon.
7. **A tint, no raster**: the entry is drawn through a line table ([ADR-0505](0505-raster-palettes-on-the-layers-of-the-scenery.md) decision 6).

## Options considered

### A mode of `PerspectiveLayer`

`render(commands, projection)` on the existing layer, as `ParallaxLayer` has. But its table has one line per row of the image and moves as a block, where a projected ground has one line per line of the frame; its scales, factors, drift, offsets, orientation, width and vanishing point would all be ignored; and the image differs: drawn in perspective for one, seen from above for the other. The type would have two meanings with nothing in common but the word floor.

### An image already drawn in perspective for one place of the camera, shown again for the others

It keeps the far lines smooth, as the artist drew them. Its rows depend on the camera the image was drawn for, which becomes one more parameter, and a camera that moves forward shows ground the image does not have. A game may still write that table itself.

### Smaller images for the far lines

The nearest texel of a map flickers far away. A chain of halved images would cure it, at the cost of one entry per level, or of a new kind of source in every renderer. The density along Z and soft colors are enough for a ground seen low; left as not done.

## Consequences

- Positive consequences: the ground, the sprites and the far layers follow one camera; a game writes no scroll, no scale and no line table.
- Costs / constraints: the image covers the ground in texels per meter, so a large ground without repetition is a large image; fine contrasts flicker near the horizon; one floor per view in a split screen.
- Impact on modules and APIs: `scenery` only: `DepthFloor`. `scenery` depends on `camera` for the `Projection` already. No format, no dependency.
- Impact on tests and documentation (including Android/DEX compatibility): `DepthFloorTest`, `DepthFloorExampleTest`, `DepthTest.testDepthFloor` for a device; [`features/perspective-floor.md`](../features/perspective-floor.md), "The floor of a projection". `double` arithmetic, no JDK API.

## Validation

Accepted on the request of the owner of 2026-12-24, the details reviewed in the pull request.
