# ADR-0225 — Normal maps batch 4: the normal map of `Sprite`, `AnimatedSprite`, `TileMap` and `TileMapChunks`, and the lights example

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: project owner (answers of 2026-12-07 in the batch session to the three questions of decisions 1 to 3: the recommended option of each); the other points by the agent, under the delegation of lights-and-layer-effects batch 4 (helpers writing the normal map of the VALIDATED [`features/lights-and-layer-effects.md`](../features/lights-and-layer-effects.md), `AGENTS.md` section 3), reviewed in the pull request of the batch and reversible by a superseding ADR
- Related requirements: `REQ-SPRITE-017`; keeps `REQ-SPRITE-016`, `REQ-FILTER-009`, `REQ-MAP-005`, `REQ-SPRITE-007` and `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: none. It applies decision 4 of [ADR-0209](0209-lights-normal-maps-and-effects-after-a-layer.md) and [ADR-0223](0223-normal-maps-batch-3-signatures-light-height-and-backend-details.md) to the helpers, and extends the chunks of [ADR-0158](0158-cached-tile-map-chunks-baked-into-textures.md)

## Context

The feature page ("Helpers and example") says that `Sprite` and `AnimatedSprite` take a normal-map image of the size of their image or sheet, that a `TileMap` takes one of the size of its tileset, and that `TileMapChunks` bakes a normal chunk beside each chunk. It leaves open how each takes it (a setter or a constructor argument), what a size mismatch or a released image does, how the normal chunk is baked, released and refreshed, and what the example is made of.

## Decision

1. **Sprite (owner answer).** `Sprite.setNormalMap(Image)` and `getNormalMap()`; `AnimatedSprite.setNormalMap(Image)` and `getNormalMap()` delegate to its sprite. `null` clears it; none by default, and the constructors do not change. `render` writes `normalMap(texture)` on its entry, `NO_NORMAL_MAP` without a normal map, so the entry is unchanged for a game that never sets one.
2. **Size and release (owner answer).** The image must be of the size of the image the frames are drawn from (the image of the sprite, so the variant of `new Sprite(sheet, image)`): another size is an `IllegalArgumentException` and a released image an `IllegalStateException`, nothing changed. The sprite releases nothing, as for its image: once the normal map is released, `render` adds nothing and throws an `IllegalStateException`. A normal map is read with the source rectangle of the frame, so it follows the cells of the sheet.
3. **Tile map (owner answer).** `TileMap.setNormalMap(Image)` and `getNormalMap()`, with the rules of decision 2 against the tileset image, and an `IllegalStateException` on a closed map. Every tile entry carries the texture of the image. The map does not release the image.
4. **Chunks (owner answer).** While the map has a normal map, `TileMapChunks` bakes in the same step as a chunk a normal chunk of the same size from the same cells of the normal image, into a second texture of the store, an empty cell left `0` (it has no coverage in the color chunk, so it writes no normal); the command of the chunk carries it. The normal chunk is released with its chunk (a rebake after a change, a drop for another chunk, `close()`). `TileMap.setNormalMap` marks every baked chunk to be baked again at the next frame that shows it, so adding, replacing or removing the normal map takes effect without a call on the chunks. The per-tile path of a chunk beyond the limit writes the normal map like `TileMap.render`. A normal map released after it was set throws an `IllegalStateException` at the next bake, before any texture is created, and leaves the chunks usable once the map has another normal map or none.
5. **Memory.** A baked chunk with a normal map holds two more pixel arrays of the chunk size (the texture of the backend and the array shared with it), allocated at the first bake that needs it, reused afterwards and dropped at the first bake without a normal map; once the limit of chunks is reached, baking and drawing allocate nothing.
6. **Example.** `LightsExample` (`examples.render`, headless, with `LightsArt` for its pixels): a floor, five walls and a ball at the world layer `0`, the wall and the ball being sprites with normal maps drawn in code and added to the `ImageCache`; at the same layer the effect (`ScanlinesExample`, when its key is on) then the lighting with an ambient color and one light, the torch at the pointer with its height; the glow of the torch at layer `1` and a heads-up display at layer `2`, both over the lighting. Its inputs are the pointer position and the flag of its key, so that one frame is checked on `RecordingBackend`; it owns its images and textures and releases them in `close()`. No window launcher: the tile map has no example of its own, the chunk example being unchanged, and `TileMapNormalMapTest` checks it.

## Options considered

- **Taken**: decisions 1 to 4 as answered by the owner (the recommended option of each); the others as stated.
- Decision 1: constructor overloads `Sprite(Image, Image)` and `Sprite(SpriteSheet, Image, Image)` (immutable, more overloads, no change at runtime).
- Decision 2: no size check, a smaller normal map reading as no normal beyond it (hides a mistake; ADR-0223 keeps that read for the backends).
- Decision 3: a constructor argument of `TileMap` (immutable; the loaders would need it).
- Decision 4: baking the normal chunk only on the first bake of a chunk (a normal map set later would not show); one texture holding both images (a double-size texture and a changed source rectangle).
- Decision 5: sharing the pixel array between the two textures (the store keeps the array it is given).

## Consequences

- Positive: a game gives sprites and tiles relief without writing the entries; the chunks keep one command per chunk with a normal map; a game that never sets one pays nothing more than one `normalMap(0)` call per entry.
- Costs: two textures per baked chunk while a normal map is set; `Sprite` and `TileMap` each gain two methods, `AnimatedSprite` two, `TileMapChunks` a package-private `invalidateAll()`.
- Modules and APIs: `graphics` (`Sprite`, `AnimatedSprite`), `tilemap` (`TileMap`, `TileMapChunks`), `examples` (`LightsExample`, `LightsArt`). No new dependency; Java APIs already used (`Math.sqrt`, `Math.round`, `Arrays.fill`).
- Tests and documentation: `SpriteNormalMapTest`, `TileMapNormalMapTest`, `LightsExampleTest`; the feature page, `engine-features.md`, the API index, the traceability matrix.

## Validation

ACCEPTED on 2026-12-07: decisions 1 to 4 from the owner's answers in the batch session; the others under the delegation stated above, reviewed in the pull request of the batch.
