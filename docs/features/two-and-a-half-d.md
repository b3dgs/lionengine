# Feature: 2.5D depth (sprites and layers placed in depth, one shared projection)

**Status: VALIDATED** (written on 2026-12-07 at the owner's request: ordinary 2D sprites and background layers placed in a world with a depth, a camera with a depth, and the engine computing the position, the scale, the draw order, the culling and the parallax of each through one shared projection, with the same pixels on every renderer; decided the same day by the owner's answer to `OQ-238`, "all recommended", option A of each of its 15 points, recorded in [ADR-0250](../decisions/0250-two-and-a-half-d-depth-a-shared-projection-depth-layers-and-parallax-by-depth.md) with `REQ-DEPTH-001` to `REQ-DEPTH-005`). The point numbers below are those of `OQ-238` and the decision numbers those of ADR-0250.

- Owner: project owner
- Roadmap phase: before Phase 6, driven by the first game's needs ([`../roadmap.md`](../roadmap.md))
- Affected modules: `camera` (the projection), `graphics` (the depth layer, the parallax layer by depth; a new dependency of `graphics` on `camera`), `traits` (the depth trait), `composition` (the feed of a depth layer from the objects of a world), `examples`; `render-awt` (a pixel loop for the entries that are not rotated); the tests of `render-awt`, `examples` and `android/verification`
- Requirements: `REQ-DEPTH-001` to `REQ-DEPTH-005`; keeps `REQ-CAM-007`, `REQ-CAM-009`, `REQ-SPRITE-003`, `REQ-SPRITE-010`, `REQ-SPRITE-012`, `REQ-STD-001`, `REQ-RT-006` and `REQ-PERF-001`
- Applicable ADRs: [`ADR-0250`](../decisions/0250-two-and-a-half-d-depth-a-shared-projection-depth-layers-and-parallax-by-depth.md) (the decision of this page), [`ADR-0010`](../decisions/0010-camera-system-in-camera.md) (decision 6A: no `Camera` type is passed to rendering), [`ADR-0013`](../decisions/0013-world-coordinates-and-angles.md) and [`ADR-0014`](../decisions/0014-meters-to-pixels-numeric-type-and-rotation.md) (world in meters, Y up; the conversion to pixels and the Y flip in the camera only; `double` for the world, `float` at the render boundary), [`ADR-0015`](../decisions/0015-single-version-and-package-dependency-rule.md) and [`ADR-0037`](../decisions/0037-package-tree-per-module-callbacks-and-canonical-names.md) (package rule, one root package per module), [`ADR-0026`](../decisions/0026-graphics-pixels-cache-transforms-animation-and-commands.md) (render commands: scale, then rotation, then translation about the pivot), [`ADR-0029`](../decisions/0029-camera-details-view-transform-follow-shake-zoom.md) (decisions 2, 5, 6 and 7: the view transform, the shake, the zoom, parallax as a background-layer feature, rotation deferred), [`ADR-0079`](../decisions/0079-ecs-benchmark-harness-stand-in-scene-and-trend-job.md) (benchmarks and their trend job), [`ADR-0136`](../decisions/0136-tile-contacts-contact-side-parallax-layers-and-tiled-objects.md) (parallax layers), [`ADR-0162`](../decisions/0162-android-minimum-api-26.md) (Android minimum), [`ADR-0194`](../decisions/0194-tweens-timers-and-easing-in-core.md) (tweens and easing), [`ADR-0218`](../decisions/0218-generated-shared-documents-reserved-ids-and-parallel-batches.md) (declared files, reserved identifiers)
- Open questions involved: `OQ-239` (picking in depth while the 2D camera shakes, raised by batch 1) resolved by [ADR-0271](../decisions/0271-owner-answers-on-the-assumptions-of-oq-239-oq-241-and-oq-242.md) on 2026-12-08: no new API, the behavior stated in the Javadoc; `OQ-238` (points 1 to 15) resolved on 2026-12-07, option A of each point
- Reserved identifiers of the whole feature (dispatch check of 2026-12-07; ADR-0245 and `OQ-235` were then the highest numbers merged, the decision 0249 and the question 237 the highest reserved by a running batch, those of [`raster-effects.md`](raster-effects.md)): the decision numbers 0250 to 0254 (ADR-0250 is the decision of this page, 0251 to 0254 those of the batches 1 to 4) and the question numbers 238 and 239 (`OQ-238` is this proposal, 239 the gaps the batches find)

## Objective

Make 2.5D, the "sprite scaling" look of the arcade and Amiga games, a simple and standard capability of the engine. A game places ordinary 2D sprites and background layers in a world with three coordinates, moves a camera that has a depth, and the engine does the rest through **one shared projection**: where each sprite is on screen, how large it is, which is drawn first, which is not drawn at all, and how far each background layer moves. The game computes nothing by hand.

In order of importance:

1. **Simple.** A scene with depth takes about ten lines. The defaults look right (vanishing point at the center of the view, a reference depth that gives a natural field of view, a near and a far limit). A recipe of [`../game-development-guide.md`](../game-development-guide.md) is enough to write one, and the Javadoc of the main types holds code examples.
2. **Correct.** The perspective is true: the scale and the parallax follow `1 / depth` exactly, the same law for every object, with nothing fitted per object and no clamp.
3. **Generic.** A corridor of pillars with a door at its end and a camera moving forward; objects flying toward the player; a star field; a pseudo-3D road with its roadside objects; menus and title screens with depth; backgrounds whose parallax comes from their distance; later, objects standing on a perspective floor.
4. **The same on every renderer.** `render-awt`, `render-opengl` on the desktop (LWJGL) and on Android (OpenGL ES 2.0) show the same pixels, and nothing is allocated per frame.

Today a game that wants this computes a scale and a position per object with its own formulas, sorts its sprites itself and gives each parallax layer a factor chosen by eye. The scale of a sprite is already a field of its render command (ADR-0026), so no image is resized: only the mathematics, the order and the culling are missing.

## Out of scope

3D meshes and textured polygons; a depth buffer (the order is the order of drawing); rotation of the view about its X or Y axis (looking up, down or sideways: the view always looks along +Z); roll of the view about its Z axis (point 12: later, with the camera rotation that ADR-0029 defers); the perspective floor itself (a ground plane drawn line by line: its own feature page, which does not exist yet; the mapping it needs is in "Perspective floor and raster effects" below); sprites that intersect or sort by parts (one depth per object); interleaving the objects of two depth layers by depth (objects that must sort against each other belong to one depth layer); collision along Z (a game compares depths itself); a velocity along Z in the standard movement (a game system or a tween moves `z`); resized copies of images (never made, at any scale); filtered scaling (nearest-neighbor sampling only, `REQ-SPRITE-010`).

## Target usage

The scene code of a game, as it will look (`pillar` is a `Sprite`, `mountains` an existing `ParallaxLayer`, `commands` the `CommandBuffer` of the frame):

```java
Projection projection = new Projection(320, 180, 20.0);   // logical frame in pixels; 20 m wide at the reference depth
DepthLayer scene = new DepthLayer(projection, 256);       // capacity, preallocated
scene.add(pillar, -3.0, 0.0, 20.0);                       // sprite, world x, y, z; its bottom center stands on that point
scene.add(pillar, 3.0, 0.0, 26.0);
mountains.setDepth(400.0);                                // its parallax now comes from its distance

// each frame (the camera position set by the game, a tween or the 2D camera):
projection.setCamera(0.0, 1.5, cameraZ);
mountains.render(commands, projection);
scene.render(commands);                                   // projects, culls, sorts far to near, writes the render commands
```

With the 2D camera of the game (`camera` is a `Camera`, `alpha` the interpolation factor of the frame): `projection.setCamera(camera, alpha, cameraZ)` takes its position, its shake and its zoom. With the objects of a world, each object that has a `Transformable` takes a `Depth` trait, and a feed writes them into the depth layer:

```java
DepthObjects objects = new DepthObjects(world, transformables, depths, scene);
objects.attach(asteroid, asteroidSprite);                 // an object ID of the world and the sprite that draws it

// each frame:
objects.update(alpha);                                    // interpolated positions; dead objects leave the layer
scene.render(commands);
```

## Expected behavior

### Units and conventions

- **World** (ADR-0013, ADR-0014, point 2): meters, `double`, X to the right, Y up, and a third axis **Z away from the viewer**. A larger `z` is farther.
- **Screen**: pixels of the logical frame, origin at the top left, Y down; `float` only when a value is written into a render command.
- **Pixels per unit**: `pixelsPerUnit = frameWidth / viewWidth`, as the camera (ADR-0014): the view width is the width of the world shown by the frame at the reference depth with a zoom of `1`. A game that thinks in pixels gives its frame width as the view width: one unit is then one pixel at the reference depth.
- **Reference depth** `zRef` (point 3): the distance from the camera at which a sprite is drawn at its authored size, and at which the projection shows exactly what the 2D camera shows. The horizontal field of view is `2 * atan(viewWidth / (2 * zRef))`.
- **Distance** of a point: `d = z - cameraZ`. **Depth of a background layer**: its distance from the camera, constant (a far background does not get nearer when the camera moves forward).
- Angles, time and colors as elsewhere: degrees counter-clockwise on screen, seconds, `0xAARRGGBB` tints (`CommandBuffer.NO_TINT` for none).

### The model

One law for every object. With the camera at `(cameraX, cameraY, cameraZ)`, the vanishing point `(vx, vy)` in pixels of the logical frame, the zoom, the reference depth `zRef` and the limits `near` and `far`:

- a point is **visible** when `near < d <= far`;
- its **scale** is `s = zoom * zRef / d`;
- its **screen position** is `x' = vx + (x - cameraX) * s * pixelsPerUnit` and `y' = vy - (y - cameraY) * s * pixelsPerUnit` (the minus sign is the Y flip of ADR-0013);
- a **sprite** is drawn with its own scale multiplied by `s`, its anchor (by default the bottom center of its frame) at `(x', y')`;
- a **background layer** at the distance `D` moves by `zoom * zRef / D` times the movement of the camera in pixels, and keeps its authored size;
- the **order** is far to near; two objects at the same depth are drawn in the order they were added (point 11);
- the **inverse** gives the world point of a screen point at a given depth: `x = cameraX + (x' - vx) / (s * pixelsPerUnit)`, `y = cameraY - (y' - vy) / (s * pixelsPerUnit)`.

What follows, and what the tests check:

- the points of a world line parallel to Z are drawn on one screen line through the vanishing point;
- halving the distance doubles the scale; a sprite has its authored size at `zRef` and twice that size at `zRef / 2`;
- a camera moving forward at a constant speed makes the scale of an object grow as `1 / d`, with no clamp, until the object passes the near limit and disappears;
- objects of the same size at the same world X keep a constant ratio of (distance from the vanishing point) to (drawn height), whatever their depth;
- objects standing on the same floor (the same world Y) have their anchors on screen lines through the vanishing point, with the camera at any height;
- a background layer at the distance `D` and a sprite at the distance `D` move together when the camera moves sideways or up and down;
- with the vanishing point at the center of the frame, a point at the reference depth is drawn where the view transform of the 2D camera draws it (`REQ-CAM-009`): a 2D scene and a depth layer line up on that plane.

### Projection (`camera`, batch 1, `REQ-DEPTH-001`)

- **Creation**: `new Projection(frameWidth, frameHeight, viewWidth)`, the arguments of `Camera`: the size of the logical frame (or of the view the projection draws into) in pixels, positive, and the view width in meters, positive and finite.
- **Defaults** (point 14): camera at `(0, 0, 0)`; zoom `1`; reference depth equal to the view width (a horizontal field of view of about 53 degrees); near limit `viewWidth / 16` (a sprite is at most 16 times its authored size with the default reference depth and zoom); far limit `viewWidth * 64` (at least 1/64 of it); vanishing point at the center of the frame, `(frameWidth / 2, frameHeight / 2)`.
- **Settings**: the reference depth (positive, finite; the limits do not move with it); the limits (`0 < near < far`, finite); the vanishing point (finite, may lie outside the frame: a horizon above the screen); the zoom (positive, finite: a zoom of `2` doubles every scale, as the zoom of the camera, ADR-0029 decision 6).
- **Camera of the projection**: `setCamera(x, y, z)`, any finite position; or `setCamera(camera, alpha, z)` (point 4), which takes the center of the view of a `Camera` interpolated with `alpha`, its shake included as in its view transform (ADR-0029 decision 5), and its zoom (the scale of its view divided by the pixels per unit of the projection). The projection keeps no reference to the camera and reads it only during that call. The camera of a projection is a presentation value: the game sets it each frame before drawing; the projection holds no previous state and interpolates nothing itself.
- **Reads**: `getDistance(z)`; `isVisible(z)`; `getScale(z)`, the scale of a point at that world depth, `0` when it is not visible (so that a hidden point never gives a huge, negative or undefined value, and a sprite given that scale is hidden, as a sprite of scale zero is); `getScaleAtDistance(distance)`, the scale at a distance from the camera whatever the limits, for the layers kept at a constant distance; `toScreenX(x, z)` and `toScreenY(y, z)` (the vanishing point for a point that is not visible); `toWorldX(screenX, z)` and `toWorldY(screenY, z)`, refused when `z` is not visible; the getters of every setting.
- Every refusal is an `IllegalArgumentException` and changes nothing. Pure `double` arithmetic, the same results on the JVM and on Android; no allocation; no dependency beyond `core`.

### Depth layer (`graphics`, batch 2, `REQ-DEPTH-002`)

- **Creation**: `new DepthLayer(projection, capacity)`. The layer keeps the projection (several layers may share one) and preallocates room for `capacity` objects; when full, it doubles at the next `add` (the only allocation, never in a frame that adds nothing).
- **An object** is a `Sprite` at a world position. `add(sprite, x, y, z)` returns its handle, a plain `int`; `remove(handle)` frees it; a removed handle is refused until a later `add` gives it again; `clear()` removes every object. Per object, by its handle: the position; the sprite; a scale (`1` by default on each axis, multiplied with the scale of the sprite; negative mirrors); the anchor, as fractions of the frame from its top-left corner (`(0.5, 1.0)` by default, the bottom center, point 5; any finite value, outside the frame too); a tint and an alpha (none and `1` by default, multiplied with those of the sprite); a visibility flag.
- **The sprite is read when the layer is drawn**: its current frame, its own scale (a negative one mirrors), its rotation and pivot, its tint, alpha and normal map. Several objects may share one sprite; objects that show different frames at the same time use one sprite each (sprites share their image and cost a few fields). The layer owns neither the sprites nor their images.
- **Each frame**, `render(commands)` walks the objects from the farthest to the nearest and writes one render command entry per object drawn, all at the render layer of the depth layer (`setLayer`, `0` by default; the layer of the sprite is not used):
  - the scale of the entry is the scale of the sprite, times the scale of the object, times `s`;
  - the entry is placed so that the anchor of the scaled, unrotated frame is at `(x', y')`; a rotated sprite turns about its own pivot from there;
  - the tint and the alpha are those of the sprite, of the object and of the depth cue multiplied together;
  - everything else (texture, source rectangle of the frame, trimmed frames, normal map) is what the sprite writes for itself, so that what a sprite gains later is drawn in depth too.
- **Not drawn** (culled before any entry is written): an object whose visibility flag is off; behind the near limit or beyond the far limit; whose frame is empty or whose scale is zero; whose drawn size (the larger side of its scaled frame) is under the minimum size, `0.5` pixel by default (`setMinimumSize`); whose drawn bounds lie entirely outside the frame of the projection (the bounds of a rotated sprite are those of the circle about its pivot through its farthest corner, so that no visible pixel is ever culled).
- **Order** (point 11): by decreasing `z`, then by order of addition. The order does not depend on the camera, so it is kept from frame to frame and changes only when an object is added, removed or moved in depth. Sorting is stable and allocates nothing; an order that is already right, or nearly, costs a linear pass, and any order at most `n log n` steps.
- **Pixel art** (point 6): the scale is continuous by default. `setScaleStep(step)` rounds the drawn scale `s` to the nearest multiple of the step (never under one step), for example `1 / 16`; the position stays exact, so the anchors stay on their lines. No image is ever resized or copied.
- **Depth cue** (point 7): `setDepthCue(start, end, tint, alpha)` fades the objects with the distance: unchanged up to `start`, the given tint and alpha from `end` on, linearly in between (`0 <= start < end`, finite; the tint multiplies the colors, so it darkens toward a color; the alpha fades toward the background). `clearDepthCue()` removes it. None by default.
- `getDrawn()` gives the number of entries written by the last `render`. Rendering and every setter allocate nothing.

### Parallax layer by depth (`graphics`, batch 2, `REQ-DEPTH-003`, point 9)

Added to `ParallaxLayer`; everything it does today is unchanged (ADR-0136).

- `setDepth(distance)` places the layer at a distance from the camera, positive and finite. `getDepth()` returns it, `0` when none was set.
- `render(commands, projection)` draws the layer for the camera of a projection: on both axes it follows the camera by the factor `f = projection.getScaleAtDistance(distance)`, that is `zoom * zRef / distance`, in place of the factors of `setFactor`. Its top-left corner is at `x = offsetX + (vx - frameWidth / 2) - cameraX * pixelsPerUnit * f + driftX` and `y = offsetY + (vy - frameHeight / 2) + cameraY * pixelsPerUnit * f - driftY`, each rounded down to a whole pixel as today: with the camera at the world origin and the vanishing point at the center, the layer is where its offset puts it, and it follows the vanishing point (a horizon that moves on screen takes the far layers with it). The image keeps its authored size, repeats on its axes and drifts as today, over the frame of the projection.
- Calling it on a layer without depth is refused (`IllegalStateException`): the factors of `setFactor` belong to the existing `render(commands, scrollX, scrollY, width, height)`.
- A layer at the distance `D` and a sprite of a depth layer at the distance `D` move by the same number of pixels, up to the rounding of the layer to a whole pixel.

### Objects of a world (`traits` and `composition`, batch 4, `REQ-DEPTH-004`, point 8)

- **`Depth` trait** (`traits`): the depth `z` of an object in meters (`0` by default), its previous depth (captured at the start of each step by `DepthCaptureSystem`, at the slot of `TransformCaptureSystem`, so that drawing interpolates it as the position, `REQ-STD-001`), and the anchor of its sprite (`(0.5, 0.5)` by default: the position of a `Transformable` is the center of the object). Its type, its reset and its factory for object definition files (`lionengine:depth`, parameters `z`, `anchorX`, `anchorY`) follow the standard traits.
- **`DepthObjects`** (`composition`, the module that already joins `ecs`, `traits`, `camera` and `graphics`; `traits` does not depend on `graphics`): the feed of one depth layer from one world. `attach(objectId, sprite)` gives an object its sprite in the layer; `detach(objectId)` takes it out. Each frame `update(alpha)` writes, for every attached object, its position interpolated between the previous and the current step (`x`, `y` of its `Transformable`, `z` and the anchor of its `Depth`) into the layer; an object that is no longer alive, or has lost one of the two traits, leaves the layer. An object may be attached as soon as it is created, before the flush that makes it alive with its traits: it is hidden until the first update that finds it alive with both, and the rule above then applies to it whenever the world removes it ([ADR-0254](../decisions/0254-two-and-a-half-d-batch-4-objects-of-a-world-and-examples-signatures-and-details.md) decision 4: the feed listens to its world from the first object attached before its flush). The handle `attach` returns gives the game the scale, the tint and the alpha of the object in the layer; it is good as long as the object is attached (the layer gives it to another object afterwards) and belongs to the feed: the game takes an object out with `detach`, never through the layer, and clears the feed before the layer. Preallocated like the layer; no allocation per frame. Called on the runtime thread in the render phase, before `DepthLayer.render`.
- Moving `z` is the game's: a tween (ADR-0194), or a system of its own between the capture and the collision slots.

### Renderers (batch 3, `REQ-DEPTH-005`)

No new primitive and no change of the renderer contract: a depth layer writes ordinary entries with a scale.

- **Parity.** A test in the style of `DesktopRendererParityTest` draws the entries a depth layer writes (scaled up and down by non-integer factors, mirrored, at fractional positions, cut by the edges of the frame, with a tint and an alpha) on `render-awt` and on `render-opengl`, and compares the pixels within the tolerance of the existing parity test (2 units per channel); the same scene is drawn by a device test on Android. Rule of both renderers: a pixel shows the texel that holds the inverse image of its center (nearest neighbor). A pixel center that falls exactly on a texel boundary or on an edge of an entry may take either side in each renderer, as documented for rotated entries ([`platform-lwjgl.md`](platform-lwjgl.md)); the batch measures how often a depth layer produces such centers and records the tolerance. A difference it cannot explain after one focused investigation, or a fix that would change the renderer contract, is asked to the owner first.
- **CPU renderer.** `render-awt` draws scaled entries through Java2D. Measured on 2026-12-07 with a probe (not committed) in a 4-processor cloud container, 200 sprites of 48 by 96 pixels spread in depth in a corridor, logical frame of 640 by 360: about 1.5 ms per frame (median; 90th percentile 1.7 ms), under the budget of 2 ms with little margin, but about 70 KB allocated per frame inside Java2D (about 350 bytes per scaled entry), against the rule of `REQ-RT-006`. Java2D matched the pixel-center rule in 1,999 of 2,000 random scales and positions (the last one differs by texels inside the entry, to be explained by the batch). Batch 3 therefore adds a pixel loop for the entries that are not rotated (scaled, mirrored, tinted or faded, `NORMAL` blend) into the `int` array of the logical frame, with the same pixels as today, and keeps Java2D for the rotated ones. It builds on the pixel loops that the raster-effects batches add to `render-awt`, so it starts after them (point 15).
- **GPU renderers.** Nothing is expected to change; the batch records the time of the same 200 sprites.

### Perspective floor and raster effects

Recorded here so that the features agree (point 10); nothing of it is implemented by this feature.

- A ground plane at the world height `floorY`, seen by a camera at the height `h = cameraY - floorY` above it (`h > 0`), is drawn below the line `y = vy`, the horizon. The row `r` pixels below the horizon shows the points of the floor at the distance `d = h * zoom * zRef * pixelsPerUnit / r`, at the scale `s = r / (h * pixelsPerUnit)`; rows below `r = h * zoom * zRef * pixelsPerUnit / near` are nearer than the near limit.
- A sprite of a depth layer standing on that floor (its anchor at `y = floorY`) is drawn with its anchor on the row of its distance: objects and floor agree without any other setting when they share one projection.
- A future perspective floor takes a `Projection` (its page does not exist yet; a floor drawn line by line is a natural use of the line scroll of [`raster-effects.md`](raster-effects.md): the horizontal shift of the row `r` for a road whose center is at the world X `roadX(d)` is `(roadX(d) - cameraX) * s * pixelsPerUnit`).

### Examples (batch 4)

In the package `depth` of `lionengine-examples`, each with its headless test, an AWT launcher and an LWJGL launcher, and art drawn by a deterministic script with its `provenance.json` (no AI model, no third-party material):

- `ProjectionExample` (batch 1): the mathematics alone, headless.
- `DepthSceneExample` (batch 2 headless, its launchers in batch 4): the scene of "Target usage", the camera moved with the keys by `DepthSceneWalk` (6 m/s on the three axes); launchers `DepthSceneDesktop` and `DepthSceneLwjgl`.
- `DepthCorridorExample`: the corridor the request started from, built as a world. Pillars at a constant world X on each side, alternating, regularly spaced in Z, standing on the floor; a door at the end and a far background at their own depths; a camera moving forward through tweens, with a fade. No law per object and no clamp. Keys change the reference depth, the camera height and the half-width of the corridor while it runs, their values drawn on screen. Its test checks, at every frame, that the pillars of each side lie on two screen lines through the vanishing point and that the ratio of (distance from the vanishing point) to (drawn height) is constant within one logical pixel for every visible pillar of a side, from the positions written into the render commands. Its default values are those of batch 4 ([ADR-0254](../decisions/0254-two-and-a-half-d-batch-4-objects-of-a-world-and-examples-signatures-and-details.md) decision 10), until the owner provides frames of the original scene to fit them to (decision 13): a frame of 320 by 180 pixels showing 20 m at the reference depth; 24 pillars, the first at 8 m and one every 4 m, 3 m from the axis; the door at 104 m; mountains 400 m from the camera; the camera 1.5 m above the floor, walking to 96 m in two legs of 6 s eased in and out, a fade to black of 1 s, then again from the entrance. Keys: the half-width from 1 to 8 m, the camera height from 0.25 to 6 m, the reference depth from 5 to 60 m. Launchers `DepthCorridorDesktop` and `DepthCorridorLwjgl`.
- `DepthFlightExample`: objects of a world flying toward the player through a star field, with the `Depth` trait and `DepthObjects`: 160 stars that come back to the far end of a field of 240 m, an asteroid every half second with the lifetime of its flight, attached where it is created and gone when the world removes it; a depth cue over the far half; the keys move the player, whom the camera follows. Launchers `DepthFlightDesktop` and `DepthFlightLwjgl`.

The launchers share their wiring per platform (`DepthDesktop`, `DepthLwjgl`) and their keys (`DepthKeys`: the arrows or `A`, `D`, `W`, `S`, and page-up and page-down or `E` and `Q`); the scenes are the same objects on both renderers (`DepthPlay`). The art is drawn by `lionengine-examples/src/assets/generate-depth.py`. Frames of the AWT launchers, read through the frame capture and enlarged twice: [the scene](../images/example-depth-scene-desktop.png) after two seconds forward; the corridor [at its entrance](../images/example-depth-corridor-entrance-desktop.png) (1.5 s), [halfway](../images/example-depth-corridor-desktop.png) (6 s) and [at the door](../images/example-depth-corridor-door-desktop.png) (11.5 s); [the flight](../images/example-depth-flight-desktop.png) after ten seconds.

## Envisaged APIs / contracts

The Java signatures are fixed by each batch in its decision record and reviewed in its pull request.

- `camera`: `Projection` (batch 1, available: [ADR-0251](../decisions/0251-two-and-a-half-d-batch-1-projection-signatures-and-details.md)).
- `graphics`: `DepthLayer`; `ParallaxLayer.setDepth`, `getDepth` and `render(CommandBuffer, Projection)` (batch 2, available: [ADR-0252](../decisions/0252-two-and-a-half-d-batch-2-depth-layer-and-parallax-by-depth-signatures-and-details.md)). `graphics` gains a dependency on `camera` (point 1): the projection is the plain value object of the third dimension, as `ViewTransform` is for two; no `Camera` reaches `graphics` (ADR-0010 decision 6A, ADR-0029 decision 2), and the conversion from the world to pixels stays in `camera` (ADR-0013, ADR-0014).
- `traits`: `Depth`, `DepthCaptureSystem` (batch 4, available: [ADR-0254](../decisions/0254-two-and-a-half-d-batch-4-objects-of-a-world-and-examples-signatures-and-details.md)).
- `composition`: `DepthObjects` (batch 4, available: the same decision).
- `examples`: `ProjectionExample` (batch 1, available), `DepthSceneExample` (batch 2, available), `DepthSceneWalk`, `DepthCorridorExample`, `DepthFlightExample` and the launchers of the three scenes (batch 4, available).

Placements considered (point 1):

| Option | Where | Cost | Simplicity for a game | Consistency |
|---|---|---|---|---|
| A (taken) | `Projection` in `camera`, `DepthLayer` and the parallax by depth in `graphics`, `Depth` in `traits`, the feed in `composition` | One new dependency, `graphics` on `camera` (the row and the diagram of [`../architecture/modules.md`](../architecture/modules.md), the POM of `graphics`); no new module | One line for everything: `setCamera(camera, alpha, z)`, `mountains.render(commands, projection)` | The conversion from the world to pixels and its Y flip stay in `camera` (ADR-0013, ADR-0014); `graphics` sees a value object, never a `Camera` |
| B | `Projection` in `graphics` too | No new dependency | The 2D camera is followed through its plain values, one longer line or a helper in `composition` | A second place converts the world to pixels, outside `camera`, against the wording of ADR-0013 and ADR-0014: a new decision would have to state the exception |
| C | A new module `lionengine-depth` (on `camera`, `graphics`, `render-api`) | A new module in every list (aggregator, examples, Android build, six documents) | One more module to add to a game; the parallax by depth cannot be a method of `ParallaxLayer` | Clean edges; heavy for a standard capability |

## Batches (order)

Each batch is one pull request against `rewrite/v11`, started from the merged result of the previous one, and records its details in the decision reserved for it (0251 to 0254 in order). The rows of the API index of the whole feature live in one new source, `docs/api-index/155-depth.txt`, and its requirements in `docs/traceability/384-DEPTH.txt`, so that no batch edits a source another feature edits. The batches of [`raster-effects.md`](raster-effects.md), running at the same time, declare whole modules this feature also touches: decision 15 gives the order (batch 1 at once; batches 2 and 4 without waiting, with new files, `ParallaxLayer.java` and the POM of `graphics` only in those modules, asking before any file a raster batch really changes; batch 3 after the batches 2 and 3 of raster effects).

1. **Projection** (`REQ-DEPTH-001`; decision 0251). `Projection` in `camera` with its tests, `ProjectionExample`. Depends on: nothing. Files it may edit: `lionengine-camera/**`, the package `depth` of `lionengine-examples` (main and test), this page, `docs/api-index/155-depth.txt`, `docs/traceability/384-DEPTH.txt`, `docs/engine-features.md#depth-25d`, `docs/decisions/0251-*.md` with its index file. Read: this page ("Units and conventions", "The model", "Projection"); the decision of this page; `Camera`, `CameraView`, `ViewTransform`, `CameraMath` and their tests; `ParallaxExample` and its test. Tests: the formulas against values computed by hand; the collinearity with the vanishing point; halving the distance doubles the scale; the near and far boundaries (`d = near` hidden, `d = far` visible); the defaults; the inverse round trip; huge and negative coordinates; every refusal changing nothing; the camera of a `Camera` (position, shake, zoom, the reference plane on its view transform); determinism; an allocation test. Acceptance: the unit tests; coverage of the new class at least 80 %. Model Opus, effort `high`.
2. **Depth layer and parallax by depth** (`REQ-DEPTH-002`, `REQ-DEPTH-003`; decision 0252). `DepthLayer`; the depth of `ParallaxLayer`; the dependency of `graphics` on `camera`; `DepthSceneExample` (headless). Depends on: batch 1. Files it may edit: `lionengine-graphics/pom.xml`, `lionengine-graphics/src/main/java/com/b3dgs/lionengine/graphics/Depth*.java`, `lionengine-graphics/src/main/java/com/b3dgs/lionengine/graphics/ParallaxLayer.java`, `lionengine-graphics/src/test/java/com/b3dgs/lionengine/graphics/Depth*.java`, `lionengine-graphics/src/test/java/com/b3dgs/lionengine/graphics/ParallaxLayerDepthTest.java`, `docs/architecture/modules.md`, `docs/architecture/interfaces.md` (the rows of `camera` and `graphics`), the package `depth` of `lionengine-examples`, this page, `docs/api-index/155-depth.txt`, `docs/traceability/384-DEPTH.txt`, `docs/engine-features.md#depth-25d`, `docs/decisions/0252-*.md` with its index file. Read: this page ("The model", "Depth layer", "Parallax layer by depth", "Budgets"); the decisions of this page and of batch 1; `Sprite`, `ParallaxLayer`, `ParticleEmitter`, `CommandBuffer`, `RecordingBackend` and their tests; `StepBenchmarkTest` and `TileMapRenderBenchmarkTest` (the benchmark harness); `AllocationMeasure`. Tests: the draw order and the ties; each culling case at its boundary; the anchor, the scale and the position written (trimmed frames, mirrored and rotated sprites, shared sprites); handles (reuse, refusals), growth; the scale step; the depth cue at its two distances and between; the parallax layer by depth at each camera position, and a layer and a sprite at the same distance moving together; allocation tests of `render` and of the setters; the benchmark of 2,000 objects with its budget, steady and reshuffled. Acceptance: the tests; the budget met and its measure recorded here; coverage at least 80 %. Model Opus, effort `high`.
3. **Renderers** (`REQ-DEPTH-005`; decision 0253). The parity test of scaled entries on the desktop, the device test, the time and the allocation of 200 scaled sprites on `render-awt` and `render-opengl`, the pixel loop of `render-awt`. Depends on: batch 2, and the batches 2 and 3 of `raster-effects.md` merged (they rewrite the entry paths of both renderers). Files it may edit: `lionengine-render-awt/**`, `lionengine-examples/src/test/java/com/b3dgs/lionengine/examples/render/DepthRendererParityTest.java`, `android/verification/src/androidTest/**`, `.github/workflows/build.yml` (the benchmark job), this page, `docs/traceability/384-DEPTH.txt`, `docs/testing.md`, `docs/android-compatibility.md`, `docs/decisions/0253-*.md` with its index file. Read: this page ("Renderers", "Budgets"); the decisions of this page and of batch 2; `AwtFrame`, `AwtSampler`, `AwtFrameAllocationTest`, `GlSprites`, `GlQuads`, `DesktopRendererParityTest`, `AndroidRenderParityTest`; the two pitfalls files of the engine-batch skill. Tests: the parity cases above; the pixel loop against Java2D on the cases of the contract (`RenderBackendContract`) and on random entries; the allocation test and the benchmark of 200 scaled sprites. Acceptance: parity within the stated tolerance on the Linux CI build; no allocation per frame on `render-awt`; the budget met and recorded; the Android job green (the CI job is the arbiter when no SDK is available to the session). Model Opus, effort `xhigh`.
4. **Objects of a world, examples and documentation** (`REQ-DEPTH-004`; decision 0254). `Depth`, `DepthCaptureSystem`, `DepthObjects`; the launchers of `DepthSceneExample`, `DepthCorridorExample`, `DepthFlightExample`, their generated art; the recipe of the game guide; the area of [`../engine-features.md`](../engine-features.md). Depends on: batches 1 and 2; it does not wait for batch 3 (decision 15), and the one of the two that comes last closes the acceptance criteria. Files it may edit: `lionengine-traits/**`, `lionengine-composition/**`, the package `depth` of `lionengine-examples` (main, test and resources), `lionengine-examples/src/assets/generate-depth.py`, `android/verification/src/androidTest/**`, this page, `docs/api-index/155-depth.txt`, `docs/traceability/384-DEPTH.txt`, `docs/engine-features.md#depth-25d`, `docs/game-development-guide.md`, `docs/testing.md`, `docs/images/example-depth-*.png` (the captures of the examples), `docs/decisions/0254-*.md` with its index file. Read: this page ("Objects of a world", "Examples", "Acceptance criteria"); the decisions of this page and of batches 1 to 3; `Transformable`, `TransformCaptureSystem`, `WorldFollowLookup`, `ViewRenderer` and their tests; `LightsExample` with its launchers and its test; an example with generated art and its `provenance.json`; `Tween` and its example. Tests: the trait, its capture and its factory; the feed (interpolation, a dead object, a lost trait, growth), its allocation test; the tests of the three examples, with the checks of the corridor. Acceptance: the examples run on AWT and on LWJGL, frames captured through the frame-capture feature (each example, the corridor at three moments); every acceptance criterion below. Model Opus, effort `high`.

## Budgets

Measured by the benchmark tests of batches 2 and 3 (tag `benchmark`, ADR-0079) and recorded here and in [`../testing.md`](../testing.md):

| What | Budget | Measured |
|---|---|---|
| `DepthLayer.render` of 2,000 objects (project, cull, sort, write), desktop | 0.5 ms (median) | `DepthLayerBenchmarkTest`, 2026-12-07, 4-processor cloud container, every object drawn, over several runs: 0.08 to 0.16 ms when the order is kept (objects that do not move in depth, the camera moving), 0.09 to 0.17 ms when every object moves in depth and the order is nearly kept, 0.22 to 0.36 ms when every depth changes at each frame (the worst case of the sort) |
| Allocation of `DepthLayer.render`, of its setters and of `DepthObjects.update` | none in steady state | the layer: none (`DepthLayerAllocationTest`, batch 2); the feed: none (`DepthObjectsAllocationTest`, batch 4: 256 objects fed and drawn, and objects leaving and coming at each step, each under 1 KiB over 100 frames) |
| 200 scaled sprites, logical frame of 640 by 360, `render-awt` | 2 ms (median), no allocation | probe of 2026-12-07: 1.5 ms, about 70 KB per frame through Java2D; batch 3 |
| The same on `render-opengl` | recorded, no budget | batch 3 |
| Memory | no resized copy of any image; a depth layer costs its arrays (a few tens of bytes per object) | batch 2: about 94 bytes per object of capacity (nine `double` or `long` values, four `int`, the reference of the sprite and two flags, the order and the scratch of its sort included), no image created |

A budget missed by more than 20 % after one optimization attempt is asked to the owner.

## Lifecycle and concurrency

Plain objects created by the game, with no resource of their own: a `Projection`, a `DepthLayer` and a `DepthObjects` need no closing. One note for the feed: it listens to its world from the first object attached before its flush, so a feed that is dropped while its world goes on is cleared first (`clear()`, [ADR-0254](../decisions/0254-two-and-a-half-d-batch-4-objects-of-a-world-and-examples-signatures-and-details.md) decision 7). A depth layer refers to its sprites and a sprite to its image, owned by whoever acquired it (the image cache, a sheet group): the game keeps them loaded while the layer draws. Runtime thread only: the camera of the projection is set, the feed updated and the layers drawn in the render phase; objects are added, removed and moved in the update or the render phase, never from another thread. Nothing is thread-safe and nothing needs to be.

## Units and Android/DEX compatibility

Meters, pixels of the logical frame, `double` in the world and `float` at the render boundary (ADR-0014). The feature uses `double` and `int` arithmetic, arrays, `System.arraycopy`, `Arrays.copyOf`, `Arrays.fill` and `Math.floor`, `Math.sqrt`, `Math.abs`, `Math.max`, `Math.min`, `Math.round`, all present on the Android minimum (API 26, ADR-0162): no `java.util.function`, no stream, no `Optional`, no reflection, no new dependency. To verify by the batches: the lint `NewApi` and the DEX build of the shared modules; the device test `DepthTest` of batch 4 (the projection, a depth layer, the parallax by depth, the trait, the feed, and the corridor and the flight of the examples built from the engine classes, on the device); the device test of batch 3 (the pixels of scaled entries).

## Dependencies

`camera` on `core` (unchanged). `graphics` on `core`, `resources`, `render-api` and, new, `camera` (point 1). `traits` and `composition` unchanged. Forbidden: a `Camera` in an API of `graphics`; a dependency of `camera` on `graphics`, `ecs` or a frontend; a dependency of `traits` on `graphics`; a platform or renderer type in any of these APIs; a new third-party dependency.

## Tests

- Unit tests: the projection (batch 1); the depth layer and the parallax by depth (batch 2); the trait and its capture (batch 4).
- Contract tests: none new (no new abstraction with several implementations); the renderer contract `RenderBackendContract` keeps passing unchanged on every backend.
- Integration tests: the feed over a world (batch 4); the examples, with the geometric checks of the corridor from the render commands (batch 4).
- Platform/performance tests: the window tests of the launchers (`DepthDesktopTest`, tag `platform`; `DepthLwjglTest`, tags `platform` and `lwjgl`; batch 4); the desktop parity test (tags `platform` and `lwjgl`, batch 3); the Android device tests (`DepthTest`, batch 4; the pixels, batch 3); the benchmarks and allocation tests of batches 2 and 3.

## State

Proposal written and decided on 2026-12-07 (`OQ-238`, [ADR-0250](../decisions/0250-two-and-a-half-d-depth-a-shared-projection-depth-layers-and-parallax-by-depth.md)). Batch 1 done on 2026-12-07 ([ADR-0251](../decisions/0251-two-and-a-half-d-batch-1-projection-signatures-and-details.md)): `Projection` in `camera` with `ProjectionTest`, `ProjectionAllocationTest` and the headless example `ProjectionExample`; the coverage of the class is given in its pull request. Batch 2 done on 2026-12-07 ([ADR-0252](../decisions/0252-two-and-a-half-d-batch-2-depth-layer-and-parallax-by-depth-signatures-and-details.md)): `DepthLayer` in `graphics` and the depth of `ParallaxLayer`, the dependency of `graphics` on `camera`, with `DepthLayerTest`, `DepthLayerSheetTest`, `DepthLayerEdgeTest`, `DepthOrderTest`, `DepthLayerAllocationTest`, `ParallaxLayerDepthTest`, the benchmark `DepthLayerBenchmarkTest` (its budget met, the measure in "Budgets") and the headless example `DepthSceneExample`. Batch 4 done on 2026-12-07 ([ADR-0254](../decisions/0254-two-and-a-half-d-batch-4-objects-of-a-world-and-examples-signatures-and-details.md)): `Depth` and `DepthCaptureSystem` in `traits`, `DepthObjects` in `composition`, with `DepthTest`, `DepthFactoryContractTest`, `DepthCaptureSystemTest`, `DepthObjectsTest` and `DepthObjectsAllocationTest`; the examples `DepthSceneWalk`, `DepthCorridorExample` and `DepthFlightExample` with their headless tests, their AWT and LWJGL launchers and the window tests `DepthDesktopTest` and `DepthLwjglTest`; their art drawn by `generate-depth.py`; the device test `DepthTest`; the recipe of the game guide. On Android the device test builds the corridor and the flight from the engine classes: the classes of the examples are not compiled into the verification application (the module `examples` is not shared, and copying their sources into an Android application is the work of a Gradle build file outside the files of batch 4). Whether that device test is the Android run the acceptance criterion on the examples asks for, or whether the scenes themselves must be compiled for Android, is the owner's call, asked in the pull request of batch 4: the criterion is left as written. Frames of each scene were captured on both desktop renderers through the frame capture (the walk after 2 s, the corridor at 1.5 s, 6 s and 11.5 s, the flight after 10 s): two of the five are equal pixel for pixel, and the others differ on the columns and rows of a few scaled sprites (11, 350 and 727 of 57,600 pixels), where Java2D and OpenGL do not choose the same texel; that is the subject of batch 3. Batch 3 remains: it waits for the batches 2 and 3 of [`raster-effects.md`](raster-effects.md) (decision 15), and closes the acceptance criteria below, which stay open until then. Of these, batch 4 brings what "Simple" asks (the recipe, the code examples of the Javadoc, the defaults), what "Correct" asks (the checks of `ProjectionTest`, `DepthLayerTest`, `ParallaxLayerDepthTest` and, at every frame of the walk, of `DepthCorridorExampleTest`), the Javadoc of the APIs of batches 1, 2 and 4, and the desktop runs and the documentation rows of the criterion on the examples.

## Acceptance criteria

- [ ] Simple: a scene with depth in about ten lines of scene code; the recipe of the game guide is enough to write one without the decision record; the Javadoc of `Projection`, `DepthLayer` and `Depth` holds a code example; the defaults give a right-looking picture.
- [ ] Correct: the screen positions converge to the vanishing point; the scale is exactly `zoom * zRef / d` (authored size at `zRef`, twice at `zRef / 2`); objects of different heights on the same floor line up, with the camera at any height; a parallax layer and a sprite at the same distance move together; the corridor checks hold at every frame.
- [ ] Robust: the nearer object is drawn over the farther one, ties in order of addition; an object disappears cleanly at the near limit; the same pixels on `render-awt` and `render-opengl` for scaled entries within the stated tolerance; the budgets met and reported; no allocation per frame; no resized copy of an image.
- [x] Integration: the mapping between the projection, the depth of a parallax layer and the rows of a perspective floor is in the decision record (ADR-0250, decision 10).
- [ ] API reviewed in the pull request of each batch.
- [ ] Automated tests added and passing.
- [ ] Complete Javadoc (units, conventions, ownership, thread).
- [ ] The examples run on desktop AWT, on LWJGL and in the Android verification application; their rows in the sources of the API index (`docs/api-index/`) and of the traceability matrix (`docs/traceability/`), the `batch-status` block of this page and the area of `docs/engine-features.md` (capability sentence and `area-state` line) updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [ ] No forbidden coupling.
- [ ] Android/DEX compatibility verified (the device test of batch 3).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 385
phase: 5–6
modules: `camera`, `graphics`, `traits`, `composition`, `render-awt`, `examples`
requirements: REQ-DEPTH-001 to REQ-DEPTH-005
batches: 4
done: 1, 2, 4
remaining: 3 (renderers), once the batches 2 and 3 of raster effects are merged
-->
