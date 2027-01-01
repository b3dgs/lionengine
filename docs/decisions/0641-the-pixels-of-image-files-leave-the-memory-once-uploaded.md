# ADR-0641 — The pixels of image files leave the memory once uploaded

- Status: ACCEPTED
- Date: 2027-01-01
- Decision makers: project owner (asked that a game may drop the pixels of the images read from a file after the upload, that the upload buffers are released or limited, and that `AwtTextures` uses again the number of a released texture, on 2027-01-01), agent for the details below
- Related requirements: `REQ-SPRITE-024`, `REQ-SPRITE-002`, `REQ-PERF-002`
- Open questions resolved: none
- Supersedes / superseded by: completes [ADR-0047](0047-render-api-texture-pixel-data-and-shader-resource-keys.md), decision 2 (the store keeps the pixels), which stays the default

## Context

A renderer over OpenGL keeps the array of every texture, its copy for a lost context: each image is in memory twice, about 70 MB more in one session of Swell Window. Its upload also keeps an array and a buffer outside of the heap as large as the largest texture drawn, 16 MB each for a page of 2048 by 2048 pixels. The tables of the AWT renderer grow with the number of textures ever made.

## Decision

1. `ImageCache.setPixelsDropped(boolean)`, `false` by default, holds for the images read from a file that enter the cache after the call, pages of an atlas file included. The images made by code keep their pixels, and so does a page of an atlas file once one of its images was reloaded, since no file holds it any more.
2. `TextureStore.createFrom(width, height, source)` makes a texture whose pixels a `PixelSource` gives: asked when the store needs them, told when it no longer does. By default it creates the texture from the pixels at once and keeps them, which suits a renderer that draws from them.
3. Pixels dropped and read by the game are decoded again and stay until the next upload of their texture, so that reading an image pixel by pixel decodes it once.
4. A file that can no longer be read after a lost context throws its exception out of the frame: it is a defect of the installation, and no wrong picture hides it. An image whose size changed is refused too.
5. A texture of more than 262,144 pixels is uploaded by bands of whole rows: the array and the buffer of the upload never pass 1 MiB each, unless one row is longer. A smaller texture is uploaded at once.
6. A handle of the AWT renderer holds the place of its texture in the tables and how often that place was given. The place is used again, the handle never, so that releasing a handle twice stays harmless. A place given 2,047 times is left out.

## Options considered

- **Drop the pixels of every image file by default.** The largest saving without a line of code, but a game that reads the pixels of an image while it plays would decode files in the middle of a frame.
- **Read the pixels back from the graphics card.** OpenGL ES 2.0 reads a texture through a framebuffer only, and nothing can be read once the context is lost.
- **Weak references to the pixels.** Excluded by ADR-0019: the moment of a decoding would depend on the garbage collector.
- **Release the upload buffers after each upload.** The peak stays twice the size of the largest texture, and a buffer outside of the heap is freed only by the garbage collector.
- **Use the same number again in the AWT renderer.** A handle released twice would release the texture of somebody else.

## Consequences

- Positive: with the option, an image file takes its texture only; the buffers of the upload take 2 MiB at most on any renderer over OpenGL, without the option.
- Costs / constraints: after a lost context, every image drawn is decoded again on the runtime thread, at the first frame that draws it: a long first frame on a phone. A game reads the pixels of its images while it loads.
- Impact on modules and APIs: `PixelSource`, `TextureStore.createFrom` (`render-api`), `ImageCache.setPixelsDropped` (`graphics`), `Gl.glTexSubImage2D` (`render-opengl`), which every platform binding implements; `Gl.glDeleteBuffers`, which nothing called, is removed. No dependency, no data format changed.
- Impact on tests and documentation: [`features/sprite-sheet.md`](../features/sprite-sheet.md), [`features/platform-and-rendering.md`](../features/platform-and-rendering.md), [`features/android-frontend.md`](../features/android-frontend.md). Android/DEX: `glTexSubImage2D` is an OpenGL ES 2.0 function.

## Validation

`ImagePixelsTest` (`graphics`), `GlTexturesTest` (`render-opengl`), `AwtHandlesTest`, `AwtRenderBackendTest.testSlotsGivenAgain` (`render-awt`), `RenderBackendContract` (`testTextureFromSource`, `testLargeTexture`, `testReleasedHandles`) on every backend, the real driver of the desktop included, `PackedAtlasExampleTest`.
