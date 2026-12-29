# ADR-0581 — Shaders of the game on single entries

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (a shader on one sprite, 2026-12-29) and agent (its shape, left to the review of the pull request)
- Related requirements: added: `REQ-SPRITE-020`; kept: `REQ-SPRITE-010`, `REQ-SPRITE-014`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: completes [ADR-0033](0033-media-defaults-module-names-filters-graphics-data-audio.md)

## Context

A game could add a shader to the whole frame (`CustomFilter`), not to one sprite: a hit flash needed a second, white copy of every sheet, and a dissolve or an outline was not possible. Three renderers must agree: OpenGL ES 2.0 shaders, desktop OpenGL 2.1 ones, and Java2D without any.

## Decision

1. **A shader is one function of the game, `shade(pixel, color)`, inside a program of the engine.** The engine writes the vertex stage, the reading of the texture inside its source rectangle, the tint, the opacity and the output, so that the file never deals with an atlas, a blend mode or a version of the language.
2. **The CPU renderer runs a `CpuShader`, given beside the file.** Both are optional, one is needed. `ShaderInput` mirrors the functions of the file.
3. **A shader that cannot run changes nothing but its effect**: the entry is drawn plain and the error of the driver is logged once. `prepareShader` tells it while loading.
4. **A `Material` holds the values, copied by each entry.** One object serves many sprites in one frame, and the game may change it at any time.
5. **A second texture, no more**: a noise, a mask or a ramp covers the effects of a two-dimensional game, and every device has the two units.
6. **The raster of an entry gives way to its shader.** The palette per line is a program of its own, whose cost and precision limits would be those of every shader; the normal map stays, the shader not changing the shape.
7. **The time is a parameter.** The engine gives no clock to a shader: it would run during a pause.

## Options considered

### A whole fragment shader written by the game

As for a filter. Every file would repeat the rectangle of the atlas, the tint and the straight alpha, and each would get one of them wrong.

### A fixed list of effects in the engine

Flash, outline, dissolve: no Java counterpart to write, but the next idea of a game waits for the engine.

### A translation of the GLSL to Java

It removes the second implementation, at the price of an interpreter that draws a sprite in seconds.

## Consequences

- Positive consequences: an effect on one sprite, on every platform, without a baked copy.
- Costs / constraints: a game that runs on `render-awt` writes its effect twice. An entry with a material breaks the batch of the sprites around it.
- Impact on modules and APIs: `render-api` gets `CustomShader`, `CpuShader`, `ShaderInput`, `Material`, `ShaderRegistry`, `EntryTriangles` and two methods with a default in `RenderBackend`; `graphics` gets `Sprite.setMaterial` and `Skeleton.setMaterial`. No dependency.
- Impact on tests and documentation (including Android/DEX compatibility): [`features/materials-and-meshes.md`](../features/materials-and-meshes.md); APIs of Android 26 only.

## Validation

`MaterialBackendContract` on `render-awt` and on desktop OpenGL, and the panel of the examples on both, on an Android emulator and in a browser.
