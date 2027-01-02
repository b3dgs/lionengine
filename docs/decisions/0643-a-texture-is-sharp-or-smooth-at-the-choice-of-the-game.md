# ADR-0643 — A texture is sharp or smooth, at the choice of the game

- Status: ACCEPTED
- Date: 2027-01-02
- Decision makers: project owner (accepted the engine change request of issue 1534 on 2027-01-02: a smooth sampling chosen for each texture, the sharp one staying the default), agent for the details below
- Related requirements: `REQ-SPRITE-025`, `REQ-SPRITE-010`, `REQ-SPRITE-017`, `REQ-SPRITE-018`, `REQ-SPRITE-022`
- Open questions resolved: none
- Supersedes / superseded by: completes [ADR-0047](0047-render-api-texture-pixel-data-and-shader-resource-keys.md) and [ADR-0351](0351-zoomed-world-view-mouse-wheel-and-zoom-keys.md), whose nearest-neighbor sampling stays the default

## Context

Every texture was read at its nearest texel. That suits pixel art, but a detailed drawing under a zoom such as 0.75 loses a part of its fine lines, which flicker when the zoom moves. A game cannot correct it: the output filters apply to the whole frame, and a second drawing of each size costs memory and work.

## Decision

1. `TextureSampling` has two values, `SHARP` and `SMOOTH`, given as last argument of `TextureStore.create`, `createFrom` and `createTarget`. The methods without it make sharp textures. The sampling of a texture never changes. A store that does not know it makes a sharp texture.
2. `ImageCache.setSmooth(boolean)`, `false` by default, holds for the images that enter the cache after the call: a game draws mostly images of files, whose textures it does not create itself.
3. Each texture has its own sampling, the normal map and the second texture of a material too. A normal map does not follow its picture by itself: the store does not know which textures go together.
4. The colors of a smooth texture are multiplied by their alpha before they are mixed, on every renderer. Mixed as they are, the color of the transparent texels would draw a dark line around each picture.
5. An entry mixes only the texels of its source rectangle. The entries of a smooth texture are drawn by the program of the meshes, which knows the rectangle; the program of the sprites, its vertices and its cost for sharp textures do not change.
6. Drawn smaller, a smooth texture reads its mipmaps, the two around its size being mixed. OpenGL ES 2.0 and WebGL 1 make them for sides that are powers of two; `GlContext.hasMipmapsOfAnySize()` tells when a context does more. Without mipmaps, the texture is still mixed.
7. A raster that applies and a line table keep the nearest texel. A picture repeated by a mesh, and the second texture of a material, are mixed without mipmaps: their point jumps from one side to the other, which a graphics card would take for a picture drawn very small.
8. `render-awt` computes the same mix and the same copies on the processor, within 6 units per channel.
9. The texture functions of `Gl` move to `GlTextureFunctions`, which `Gl` extends: with `glGenerateMipmap`, the interface would pass the 50 methods the Sonar rules allow. A binding implements `Gl` as before.

## Options considered

- **A sampling for each entry, or for each viewport.** The same texture could be sharp and smooth, but a graphics card holds the filter in the texture, and mipmaps and premultiplied colors are made once for it: each entry would pay for the choice.
- **Smooth textures for the whole game.** The pixel art of the other games and of the menus would blur.
- **The sampling of a normal map taken from its picture.** One texture could be the map of two pictures of different samplings.
- **Borders around the pictures of a page instead of decision 5.** A border of one pixel is enough at the size of the picture, but the pages of a game made by other tools have none.
- **A mipmap without mixing of two copies.** Cheaper, but a visible step crosses the picture when the zoom moves.

## Consequences

- Positive: detailed art is drawn under any zoom by one argument at its creation, and nothing changes for the other games.
- Costs / constraints: a smooth texture takes a third more memory on the graphics card, and its entries six vertices of the meshes rather than four. On `render-awt` a smooth entry costs many times a sharp one, which suits a fallback renderer and the tools, not a large view made of smooth art. The reduced copies mix the neighbors of a page. A texture whose sides are not powers of two is not reduced on WebGL 1 nor on a phone without OpenGL ES 3.
- Impact on modules and APIs: `TextureSampling`, `TextureStore` (`render-api`), `ImageCache.setSmooth` (`graphics`), `GlTextureFunctions`, `Gl.glGenerateMipmap`, `GlContext.hasMipmapsOfAnySize` (`render-opengl`), which every platform binding implements; `RecordingBackend.getSampling` (`test-support`). No dependency, no data format changed.
- Impact on tests and documentation: [`features/platform-and-rendering.md`](../features/platform-and-rendering.md), [`features/sprite-sheet.md`](../features/sprite-sheet.md). Android/DEX: `glGenerateMipmap` is an OpenGL ES 2.0 function.

## Validation

`SamplingBackendContract` on the AWT renderer and on the real driver of the desktop, `MaterialBackendContract.testShaderSmooth`, `GlSamplingTest`, `AwtSmoothTest`, `ImagePixelsTest.testSmooth`, `RecordingMaterialTest.testSampling`, `DesktopRendererParityTest.testSmooth`, `SmoothTextureExampleTest`.
