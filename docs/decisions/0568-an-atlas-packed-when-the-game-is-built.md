# ADR-0568 — An atlas packed when the game is built

- Status: ACCEPTED
- Date: 2026-12-28
- Decision makers: owner (an optional build step, with trimming, chosen among three scopes) and agent (the formats, the command and the shape of the API)
- Related requirements: new: `REQ-ATLAS-005`, `REQ-ATLAS-006`; kept: `REQ-ATLAS-001` to `REQ-ATLAS-004`, `REQ-SHEET-001`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0228](0228-texture-atlas-packed-in-the-image-cache-frame-sheets-and-aseprite-import.md) and [ADR-0337](0337-agent-surface-of-the-editor.md)

## Context

The image cache packs images while a scene loads, whole. Measured with a new Java machine for each run, packing the same images earlier saves less than a tenth of a second. The empty borders of the sprites cost more: in the two games made with the engine, more than half of the pixels of the sprite sheets are in the transparent borders of their cells, and they fill texture memory for nothing. Trimming them needs an analysis of every pixel, which belongs to a build, and a sheet drawn at an offset, which the engine has with its frame sheets.

## Decision

1. **The step is optional.** A game that writes no packing file builds and runs as before. No engine module needs an atlas file.
2. **The engine gives a command, not a build plugin**: `pack` in the headless editor. Maven, Gradle and a shell run it alike.
3. **The game lists what a scene packs** in a `lionengine.packing` file: images whole, sheets trimmed, folders of sheets.
4. **The atlas file `lionengine.atlas` keeps the keys of its sources.** Once it is loaded, the sheets and the images are loaded by their usual keys and definition files: the atlas is one line in the code of a scene.
5. **A trimmed sheet is a compact image of its cells, placed on the page as one image**, and not cells spread over the pages. Color variants, index maps and the frame sheets then work on it unchanged, for a little more room.
6. **A sheet takes its trimmed form only for the grid it was packed with.** Otherwise, and for `ImageCache.load`, the image file is read: no caller gets a trimmed image it did not expect.
7. **Trimming that does not make the image smaller is not kept**: the sheet is packed whole and stays a grid.

## Options considered

- **Packing at load in the games only.** Rejected: it keeps the empty borders, and costs time at each load.
- **Trimming at load.** Rejected: every pixel of every sheet read at each start, on each device.
- **Maven and Gradle plugins.** Not now: two more artifacts to publish and keep compatible, for one command line in a build file.
- **Each cell placed alone on the pages.** Rejected: a sheet could be on several textures, which breaks the variants, the index maps and `SpriteSheet.getImage`.
- **Compressed textures.** Not now: a format per family of devices, with a visible loss on pixel art.

## Consequences

- Positive consequences: on copies of the two games, the textures of the sprite sheets fall from 96.9 to 56.6 MB in one, whose sheets load in 0.40 s instead of 0.64 s, and from 12.4 to 4.1 MB for the first stage of the other, with the same loading time. Every cell is drawn with the same pixels.
- Costs / constraints: a build step to add and to run again after a change of an image; the pages may take more room in the package than the images they replace. Code of a game that adds the cells to the commands itself must add the offset of a cell.
- Impact on modules and APIs: `AtlasLoader`, `AtlasBuilder` and `BuiltAtlas` in `graphics`; the command and two formats in `editor`.
- Impact on tests and documentation (including Android/DEX compatibility): [`../features/texture-atlas.md`](../features/texture-atlas.md); the loader uses the classes of the other loaders, nothing new for Android.
