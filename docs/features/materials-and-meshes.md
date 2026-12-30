# Shaders of a sprite, meshes and textures drawn into

A shader of the game on single sprites, pictures drawn on moving triangles, and a scene drawn into a texture instead of the screen, with the same look on every renderer.

- State: Available
- Modules: `render-api`, `render-awt`, `render-opengl`, `graphics`, `test-support`, `examples`
- Requirements: `REQ-SPRITE-020`, `REQ-SPRITE-021`, `REQ-SPRITE-022`; with a raster, `REQ-RASTER-001`
- Decision records (the reasons, opened by number): ADR-0581, ADR-0582, ADR-0583, ADR-0599 (the showcase games), ADR-0618 (with a raster)

## What it does

- **A shader on one sprite.** One enemy dissolves, flashes or gets an outline while the others are drawn as usual. The game writes a short fragment shader, and its counterpart in Java for the renderer without a graphics card.
- **A mesh.** A picture is drawn on triangles whose corners the game moves: a flag, a cape, water, a rope, a road that bends.
- **A texture drawn into.** Entries are drawn once into a texture, which is then drawn as any picture: a minimap, a background baked from many tiles, a mirror, tracks left on the ground.

The three combine: a texture drawn into takes a shader or a mesh, and its own entries too. A sprite or a ground whose colors come from a palette per line ([`raster-effects.md`](raster-effects.md)) takes a shader and a mesh as any other.

## Rules

### Shaders and materials

- A `CustomShader` names a fragment shader, a `CpuShader`, or both, and its parameters (`FilterParameter`: name, default, minimum, maximum). `RenderBackend.registerShader(shader)` registers it once, at startup; the object is its identity. Refused with an `IllegalArgumentException`: a shader registered twice, one without implementation, two parameters of the same name, and a parameter named `shade`, `texel`, `detail`, `pictureSize` or `main`.
- The launch options give the files: `LaunchOptions.withShaders(resources)`.
- The file is GLSL ES 1.00 without `#version`, `main` nor precision line, 1 MiB at most. It defines `vec4 shade(vec2 pixel, vec4 color)`, called for each pixel drawn. Colors have straight alpha, in `[0, 1]`.

| In the file | In a `ShaderInput` | Meaning |
|---|---|---|
| `pixel` | `getX()`, `getY()` | the point read, in texels from the top left corner of the source rectangle, `y` down |
| `color` | `getColor()` | the color of the texture there |
| `texel(point)` | `getTexel(x, y)` | the color at another point of the source rectangle, transparent outside it, or repeated for a mesh with `WrapMode.REPEAT` |
| `pictureSize()` | `getWidth()`, `getHeight()` | the size of the source rectangle |
| `detail(coord)` | `getDetail(u, v)` | the color of the second texture, `1` being its whole width or height, repeated; opaque white without one |
| the name of a parameter | `getValue(index)` | its value, `index` in the order declared |

- The tint, the opacity and the blend mode of the entry apply to the color returned. A shader draws only the pixels of its entry: an outline needs an empty border in the picture.
- A `Material` is a shader with values (`setValue(name, value)`, refused outside the range of the parameter) and a second texture (`setDetail(texture)`). `CommandBuffer.material(material)` copies them into the last entry, so that one material draws several entries with different values. `Sprite.setMaterial(material)` and `Skeleton.setMaterial(material)` keep it and give it to each entry they draw; `null` takes it back.
- The time is a parameter that the game writes: the effect stops with the pause.
- An entry whose shader cannot run (not registered, no implementation for this renderer, refused by the graphics driver) is drawn without it, with everything else it has. `RenderBackend.prepareShader(shader)` compiles it while loading and tells whether it runs; the error of the driver is written once to the log, as a warning.
- The raster of an entry comes first: `color` and `texel(point)` give the colors of the line palette, all those of the line of the frame being drawn, wherever the texel read is. The colors of `detail(coord)` are not replaced. A raster that does not apply leaves the shader, and a shader that cannot run leaves the raster.
- The normal map of the entry is used. The material of an entry with a line table is not.

### Meshes

- `new Mesh(vertices, triangles)` is empty, its capacities growing when needed; `addVertex(x, y, u, v)` gives the index of a vertex and `addTriangle(first, second, third)` joins three of them, in any order of turning. `Mesh.grid(columns, rows, width, height)` covers a rectangle with cells of two triangles, its vertices row by row.
- `x` and `y` are pixels from the top left corner of the source rectangle, `y` down, `u` and `v` the point of the picture shown there. `setPosition`, `setPicture` and `setColor` change a vertex at each frame. The colors, opaque white by default, multiply the picture between the vertices.
- `CommandBuffer.mesh(mesh, wrap)` draws the last entry on the mesh. The pivot, the scale, the rotation, the viewport, the tint, the opacity, the layer, the blend mode, the material and the raster apply as for its rectangle. A point outside the source rectangle shows the picture repeated (`WrapMode.REPEAT`) or its edge (`WrapMode.CLAMP`).
- A pixel is drawn when its center is inside a triangle. Two triangles that share an edge leave no gap and draw no pixel twice.
- The buffer refers to the mesh until its next `clear()`: two shapes in one frame are two meshes, and a mesh changes before the entries of a frame are given, or after the present.
- With a raster, a pixel takes the color of its texel on the line of the frame where it is drawn, then the colors of the vertices apply. A ground in perspective with a palette per line is so one entry: a strip of the mesh for each line, two triangles whose points of the picture give the zoom of the line, with the index map of the picture and one line palette.
- The normal map of the entry is not used. Under a lighting stage, a pixel covered by a mesh with an opacity of at least one half is lit evenly.
- With a line table, the entry is drawn through it and the mesh is not used.

### Textures drawn into

- `TextureStore.createTarget(width, height)` gives the handle of a transparent texture, drawn, prepared and released as any other.
- `RenderBackend.draw(target, commands)` replaces what it holds, `drawOver(target, commands)` adds to it. Both are done at once, on the runtime thread, in the render callback before the present, or while loading. The buffer has the logical size of the texture; a stage, a guard band, a raster or a line table is an `IllegalArgumentException`, and nothing is drawn.
- The opacity is built by the entries: `NORMAL` covers, `ADDITIVE` adds its color and its opacity, `MULTIPLY` darkens and keeps the opacity. Normal maps are not used.
- An entry may draw the texture into itself: it reads what it held before the call.
- `RenderBackend.isDrawn(target)` is `false` until the first drawing and after a loss of the graphics context, as on a phone, since the pixels exist nowhere else. A game that draws once asks at each frame and draws again.

## API

| Type | Module | Role | Example |
|---|---|---|---|
| `CustomShader`, `CpuShader`, `ShaderInput`, `Material` | `render-api` | a shader and its values | `DissolveExample` |
| `CommandBuffer.material`, `Sprite.setMaterial`, `Skeleton.setMaterial` | `render-api`, `graphics` | what is drawn with it | `DissolveExample` |
| `Mesh`, `CommandBuffer.mesh` | `render-api` | triangles that move, or strips with a palette per line | `FlagExample`, `GroundExample` |
| `TextureStore.createTarget`, `RenderBackend.draw`, `drawOver`, `isDrawn` | `render-api` | a texture drawn into | `MinimapExample` |
| `RecordedMaterial`, `RecordedCommand.getMaterial`, `getMesh`, `RecordingBackend.getDrawing`, `refuseShader` | `test-support` | what a test reads | `MaterialExamplesTest` |

Signatures: [`lionengine-render-api.txt`](../agent-pack/api/lionengine-render-api.txt), [`lionengine-graphics.txt`](../agent-pack/api/lionengine-graphics.txt), [`lionengine-test-support.txt`](../agent-pack/api/lionengine-test-support.txt). `MaterialPanel` draws the four examples together.

The showcase games use the three in complete scenes: `GameShader` holds a flash, an outline and a dissolve, and [ADR-0599](../decisions/0599-shaders-meshes-and-textures-in-the-showcase-games.md) lists what each game draws.

### For a render backend

- `registerShader` and `prepareShader` have a default that runs no shader; `createTarget`, `draw` and `drawOver` one that throws `UnsupportedOperationException`. `ShaderRegistry` holds the refusals of the shaders, `TargetCommands` those of the commands of a texture.
- `RenderCommand` gives the mesh, the shader, the second texture and the values of an entry; `getMaterial()` is a number that changes with each material given, to group the entries. `EntryTriangles` gives the triangles of an entry, placed on the frame, with their colors.
- `render-opengl` compiles each shader twice, for the entries without and with a raster; `prepareShader` is `true` when both run. It draws the entries of the same shader, texture, raster and values in one call, in batches of 512 triangles. An entry with a shader or a mesh between two sprites splits their batch.

## Lifecycle and threads

- Runtime thread only. A shader stays registered while the backend lives; it is compiled at its first use, or at `prepareShader`, and again after a loss of the context.
- The code that creates a texture drawn into releases it. A `Material` and a `Mesh` are plain memory.
- Nothing is allocated in a steady frame.

## Platforms

Every front-end draws the three: `render-opengl` on the desktop, on Android, on iOS and in a web page, `render-awt` on the desktop, on the CPU, with the `CpuShader`. OpenGL ES 2.0 is enough. The renderers agree within 2 units per channel, as far as the two implementations of a shader do. A device whose fragment stage has only medium precision places the points of a picture larger than 512 pixels less exactly.

## Editor impact

None: shaders, meshes and textures drawn into are given by code, no data file names them.

## Tests

- `MaterialBackendContract` (test JAR of `render-api`): the pixels of the shaders, of the meshes and of the textures drawn into, their combinations between them and with a raster, a ground of one strip per line, and their refusals; bound by `render-awt`, `render-opengl` over a fake OpenGL (pixels skipped) and on desktop OpenGL (platform tests).
- `MeshTest`, `MaterialTest`, `EntryTrianglesTest` (`render-api`), `SpriteMaterialTest`, `SkeletonTest.testMaterial` (`graphics`), `RecordingMaterialTest` (`test-support`), `GlShapesTest` (`render-opengl`: the batches, the rasters, a refused shader, a lost context).
- `AwtFrameAllocationTest`, `LwjglFrameAllocationTest`: no allocation.
- `MaterialExamplesTest`, and `DesktopRendererParityTest.testMaterials` (platform test): the panel of the examples on both desktop renderers.
- `GameShaderTest` and `GameShaderParityTest` (platform test) of `showcase`: its three shaders on the CPU and on both desktop renderers.
- The same panel is checked by `AndroidMaterialTest` on a device, before and after the activity was stopped, and by the verification applications of the web page and of iOS.

## Not done

- Rasters, line tables, stages, lights and normal maps in a texture drawn into.
- A vertex shader of the game: the game moves the vertices.
- Shaders supplied by the engine: the examples hold one to copy.
- Skeletons whose pictures bend: they are not a feature of the engine, which gives the pieces to build them.
- A cell trimmed by the asset pipeline has no empty border for an outline.
- A check on a hardware GPU: the tests run on software OpenGL.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 106
-->
