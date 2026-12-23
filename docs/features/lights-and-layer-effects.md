# Lights, normal maps and effects per layer

A game lights its world and changes the look of part of its frame, with the same pixels on every renderer: a filter applied after a layer, an ambient color with point lights, and normal maps that give relief under a light. What is drawn after stays untouched, such as the heads-up display.

- State: Available
- Modules: `render-api`, `render-awt`, `render-opengl`, `graphics` and `tilemap` (the helpers), `test-support` (the recording)
- Requirements: `REQ-FILTER-009`, `REQ-SPRITE-016`, `REQ-SPRITE-017`
- Decision records (the reasons, opened by number): ADR-0026, ADR-0131, ADR-0135, ADR-0156, ADR-0158, ADR-0196, ADR-0199, ADR-0209, ADR-0223, ADR-0226, ADR-0228, ADR-0256, ADR-0460, ADR-0461

## What it does

- `effect` runs a custom filter on the frame drawn so far: a blur or a distortion of the world under a sharp heads-up display.
- `lighting` and `light` darken the frame and light it with torches that follow the player.
- `normalMap` and `lightHeight` light a surface by its direction.

## Rules

Positions, radii and heights are in pixels of the logical frame; colors are `0xRRGGBB`, the alpha byte ignored.

### Stages

- An effect and a lighting are stages of the `CommandBuffer`, added at a layer in the current viewport, the whole frame by default, and removed by `clear()`. The line scroll of [`raster-effects.md`](raster-effects.md) is another one.
- A stage runs after every entry of a layer lower than or equal to its own, and before every entry of a higher one. The stages of one layer run in the order they were added, whatever their kind. The output filters run on the final frame, after them all.
- A stage reads the whole frame and writes inside its viewport only, clipped to the frame: each view of a split screen has its own effects and lights.
- Every renderer presents every stage. The recording backend of `test-support` records them and draws nothing.

### Effect

- `effect(layer, filter)` takes a custom filter of the kind `FilterKind.POST`; another one is refused: `Not a custom post filter: <filter>`.
- The filter runs at the logical size, on its input and its output. On the GPU it is its shader or its passes with the standard uniforms, a scale of a pass being relative to the logical size; on `render-awt` its `CpuFilter`, called once per use. `u_time` and `u_frameCount` have the values the output chain gets in the same frame.
- A filter that the renderer does not support (`RenderBackend.isSupported`) is skipped without an error.
- A filter has one set of parameters, those of `RenderBackend.setParameter`, shared with its use in the output chain.

### Lights

- `lighting(layer, ambient)` adds a stage; `light(x, y, radius, color, intensity)` adds a point light to the last one. The position is relative to the viewport of the stage and scaled by its zoom, with the radius and the height. The radius is finite and positive, the intensity finite and not negative.
- A light without a lighting is an `IllegalStateException`, a value out of range an `IllegalArgumentException`; nothing is added then. The number of lights is not limited.
- At a pixel whose center is at the distance `d` of a light, each channel of the light map gains `round(C * intensity * f(d / radius) * D)`, with `f(t) = (1 - t)²` below `1` and `0` beyond, `C` the channel of the color, and `D` the diffuse factor below. The map starts at the ambient color and stops at `255`.
- Each channel of the frame becomes `d * L / 255`, rounded half up on the CPU, within 2 units of it on a GPU. An ambient of `0xFFFFFF` changes nothing where no light reaches; `0x000000` is darkness.
- Each lighting has its own lights and its own map.

### Normal maps

- `normalMap(texture)` gives the last entry a texture of normals, read with the same source rectangle and transform; none by default (`CommandBuffer.NO_NORMAL_MAP`). An entry drawn line by line (`lines`) does not use its own.
- The texture has the OpenGL convention: red to the right, green up, blue toward the viewer, each channel `(n + 1) / 2 * 255`, the alpha ignored. A texel that decodes to zero is no normal.
- Each entry of the blend mode `NORMAL` writes, on the pixels it covers with an opacity of at least one half (texel, tint and alpha multiplied), its normal, turned and flipped with it, or no normal when it has no map. An entry of another blend mode writes none.
- `lightHeight(height)` sets the height of the last light above the frame, finite and not negative, half its radius by default.
- The diffuse factor is `max(0, n · normalize(l))`, with `l` from the pixel to the light, its vertical axis up and its height as the third component; it is `1` where there is no normal, and at the light itself when its height is `0`.
- The normals are drawn only in a frame that has a normal-mapped entry under a lighting.

### Helpers

- `Sprite.setNormalMap(image)` and `TileMap.setNormalMap(image)` write the map on every entry they add, `null` for none; an `AnimatedSprite` through `getSprite()`. `TileMapChunks` bakes a chunk of normals beside each chunk, again when the map changes.
- The image has the size of the image it goes with, and the same place in its texture when they are packed: an `IllegalArgumentException` otherwise. A released image is an `IllegalStateException`. Its owner releases it.
- The engine imposes no name on the file of a normal map.

## API

Signatures: [`lionengine-render-api.txt`](../agent-pack/api/lionengine-render-api.txt), [`lionengine-graphics.txt`](../agent-pack/api/lionengine-graphics.txt), [`lionengine-tilemap.txt`](../agent-pack/api/lionengine-tilemap.txt). The calls are on `CommandBuffer`; a renderer reads the stages with `getStageCount`, `readStage` and `RenderStage` (`StageKind`), and the entries that write normals with `LitEntries`. Example: `LightsExample`, a dark room with a torch at the pointer, a normal-mapped wall and ball, a filter and a heads-up display.

## Lifecycle and threads

- The stages are written on the runtime thread with the entries and read in `present`.
- Once the buffer fits the busiest frame, adding stages and lights allocates nothing.
- A renderer owns its extra targets and arrays, made at the first frame that needs them and again after the loss of a context.
- Cost: an effect is its filter and one copy of the frame, two on the CPU; a light is the area of its square; the normals are a second draw of the entries under the last lighting.

## Platforms

The GPU paths use OpenGL ES 2.0 only, the same on the desktop and on Android.

## Editor impact

None: no file format and no parameter schema. A light has no file, so a level cannot hold one ([`level-format.md`](level-format.md)).

## Tests

- `RenderBackendContract`, on `render-awt`, on `render-opengl` over a fake and on desktop OpenGL (tag `platform`): the pixels of each stage, the viewport, the order, the formulas.
- `DesktopRendererParityTest` compares AWT and OpenGL; `AndroidRenderParityTest` compares the emulator with the formulas.
- `CommandBufferTest`, `AwtFrameAllocationTest`; `SpriteNormalMapTest`, `TileMapNormalMapTest`; `LightsExampleTest`.

## Not done

- No shadow, cone light, directional light, specular term, light texture nor high dynamic range (ADR-0209).
- A standard filter (`BILINEAR`, `HQ2X`, `CRT` and the others) is an output filter only.
- No range of layers drawn apart then laid over the frame, as an outline of one layer would need.
- A light is in pixels of the frame, not in meters: the game converts with its camera.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 330
-->
