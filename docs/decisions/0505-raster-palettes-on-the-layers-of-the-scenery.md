# ADR-0505 — Raster palettes on the layers of the scenery

- Status: ACCEPTED
- Date: 2026-12-24
- Decision makers: owner (request of 2026-12-24: a new showcase fighting game with a background that uses "copper capabilities (dawn, day, dusk, night)" and "add new Engine features as needed (avoid specific in showcase if it worth the effort)"); agent for everything below, the details reviewed in the pull request
- Related requirements: `REQ-RASTER-010` (new), `REQ-RASTER-004`, `REQ-SPRITE-012`, `REQ-DEPTH-002`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0249](0249-raster-effects-batch-4-the-opt-in-of-sprites-and-tile-maps-and-the-example.md) (the raster of sprites and tile maps)

## Context

A sprite and a tile map are recolored line by line by an index map and a line palette. A `ParallaxLayer` was not, nor the layers of a background file. The classic use of the raster, a background whose colors change with the hour, so forced a game to draw its background with plain sprites and to write the parallax and the copies again. Nothing said either whether a `DepthLayer` draws the raster of its sprites.

## Decision

1. **`ParallaxLayer.setRaster(indexMap, linePalette)`** has the meaning of `Sprite.setRaster`: the same refusals, both `null` to remove it, the same reads `getIndexMap()` and `getLinePalette()`. Every copy and every band takes it, in both renderings. The layer keeps a sprite of its image that is never drawn, which checks and holds the raster, so that one rule is written once.
2. **`ParallaxLayer.getImage()`** gives the image, from which the index map is baked. The images of a `Background` belong to it: without this read, a game would load each of them again by its key.
3. **The layers of a background are reached by their names**, `getParallax(name)`, as for the tint of [ADR-0503](0503-themes-in-a-ring-the-theme-cycle.md) decision 7. The raster is not a value of the file: a new definition keeps it.
4. **A `DepthLayer` draws each sprite with the raster the sprite has.** It writes the command the sprite writes for itself, so the raster is there; it becomes a rule, with its test.
5. **The line of the palette is the line of the frame**, as everywhere. A background that moves vertically passes under the colors of its lines; a game that wants them to follow gives the camera line to `ThemeView.apply`.
6. **What is drawn through a line table stays without raster.** `PerspectiveLayer` has a tint only.

## Options considered

### A palette named by the background file

The file could name a palette image and the layers that take it. A line palette is a resource of the texture store, resolved each frame from a line program: the background would own both, and a theme, which has a palette and a program of its own, would then conflict with the background it names. A member that says which layers take the palette of the theme is possible later; the line of code it saves is one per layer.

### `Background.setRaster(cache, palette, linePalette)` on every layer

One call in place of one per layer. It bakes an index map for the images that have none of the colors, and the background would own index maps whose line palette it does not own. Left out.

### The raster on the entries of a line table

`CommandBuffer.lines` ignores the raster of its entry in every backend and in their contract suite. Lifting it is a change of the render contract, of the CPU loops and of the shaders. A ground is tinted meanwhile.

## Consequences

- Positive consequences: a stage changes every color of its background and of its props with the hour through one palette, without a copy of an image and without its own parallax.
- Costs / constraints: one byte per pixel for the index map of each image; the art of the recolored layers uses at most 255 colors, those of the palette. A `ParallaxLayer` cannot be made over a released image, which it refused at its first rendering before.
- Impact on modules and APIs: `scenery` only: `ParallaxLayer.setRaster`, `getIndexMap`, `getLinePalette` and `getImage`. No format, no dependency.
- Impact on tests and documentation (including Android/DEX compatibility): `LayerRasterTest`, `RasterBackgroundExampleTest`; [`features/raster-effects.md`](../features/raster-effects.md), "The raster of the scenery". No JDK API. The pixels are those of the raster of an entry, checked on every backend.

## Validation

Accepted on the request of the owner of 2026-12-24, the details reviewed in the pull request.
