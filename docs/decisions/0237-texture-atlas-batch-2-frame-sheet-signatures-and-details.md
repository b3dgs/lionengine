# ADR-0237 — Texture atlas batch 2: frame sheet signatures and details

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: the batch, within [ADR-0228](0228-texture-atlas-packed-in-the-image-cache-frame-sheets-and-aseprite-import.md) decision 4; owner answers of 2026-12-07 to the four questions of the batch (the recommended option of each); reviewed in its pull request
- Related requirements: `REQ-ATLAS-003`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

Batch 2 of [`../features/texture-atlas.md`](../features/texture-atlas.md) implements the frame sheets of ADR-0228 decision 4: a sprite sheet that is a list of frames, each a rectangle anywhere in the image, possibly trimmed, with its offset inside a frame size common to the sheet. The ADR fixes the rule (the cell index is the order of the list; sprites, animated sprites and particles draw the trimmed rectangle at its offset under the pivot of the full frame; tile maps and grid fonts refuse a frame sheet with `IllegalArgumentException`) and leaves the signatures to this batch. Four points were asked to the owner before the code: the form of the frame list, what the existing cell getters return on a frame sheet, whether the sheet definition file (`SheetLoader`) reads frames, and whether a frame may be empty.

## Decision

1. **Frame list as records, like `SheetGrid`** (owner answer 1). `record SheetFrame(int x, int y, int width, int height, int offsetX, int offsetY)` (a rectangle of the image and its offset in the frame size, every value zero or positive; a short constructor without offset) and `record SheetFrames(int frameWidth, int frameHeight, List<SheetFrame> frames)` (a positive frame size, a list not empty, without `null`, copied unmodifiable, each frame fitting in the frame size: offset plus size at most the frame size on each axis; `size()`). Both validate at construction with `IllegalArgumentException` naming the value or the index of the frame.
2. **Adding a frame sheet.** `SheetGroup.add(id, image, frames)` and `add(id, image, frames, pivotX, pivotY)`, beside the grid forms; the default pivot is the center of the frame size. A frame outside the image is refused with `IllegalArgumentException` naming the sheet and the index of the frame, nothing added and the image released, as for a grid that does not fit. A frame sheet has no animation and no template: the sheet definition file stays grid-only (owner answer 3); the Aseprite loader of batch 3 is the data path of frame sheets and their animations.
3. **Getters** (owner answer 2). `SpriteSheet.isGrid()` tells the form. `getCellWidth()` and `getCellHeight()` give the frame size, the size of a sprite of the sheet; `getCellWidth(index)`, `getCellHeight(index)`, `getCellOffsetX(index)` and `getCellOffsetY(index)` give the rectangle of a cell and its offset in the frame size (the cell size and `0` on a grid sheet); `getCellX(index)` and `getCellY(index)` give its left and top edges in the texture, as for a grid (ADR-0228 decision 2). `getColumns`, `getRows`, `getMargin` and `getSpacing` give `0` on a frame sheet. A cell index outside `[0, getCellCount())` is refused with `IndexOutOfBoundsException` by every per-cell getter.
4. **Drawing.** An entry reads the rectangle of the frame and its pivot is the pivot of the full frame less the offset of the frame: since the scale, the rotation and the flip are applied about the pivot (ADR-0026), the trimmed rectangle covers the pixels of the untrimmed frame exactly. `Sprite` keeps the rectangle and offset of its current frame, read at `setFrame`; `AnimatedSprite` draws through its sprite. `ParticleEmitter` copies the rectangles and offsets of the frames of its definition once, at construction (the cells of a sheet never change), and draws each particle about the center of the frame size less the offset, scaled so that the width of the frame size spans the size of the particle. Nothing allocates per frame.
5. **Empty frames** (owner answer 4). A frame of width or height `0` is allowed, for a blank frame of an animation: `Sprite`, `AnimatedSprite` and `ParticleEmitter` add no entry while it is shown; a released image is still refused at the render.
6. **Grid users refuse a frame sheet.** The constructor of `TileMap` refuses a frame sheet tileset with `IllegalArgumentException` (`Frame sheet not a tileset: <id>`) before acquiring its handle on the group; the grid constructor of `BitmapFont` refuses one with `IllegalArgumentException` (`Frame sheet not a font grid: <id>`). The proportional constructor of `BitmapFont`, which reads its own glyph rectangles from the image, accepts any sheet.
7. **Source change.** With the new overloads, a call `group.add(id, image, null)` no longer compiles (ambiguous): a test that passes a `null` grid casts it. No backward compatibility is kept (version 11 is not released).
8. **Number.** The batch prompt reserved `ADR-0231`, taken before the batch started; `ADR-0235` merged meanwhile and an open pull request also claims it, so this batch takes `ADR-0237`.

## Options considered

### Per-cell getters only, the existing ones refused on a frame sheet

Rejected (owner answer 2, option B): every drawer and game reading `getCellWidth()` would fail on a frame sheet instead of reading its frame size, which is the size a sprite of the sheet has.

### Frames in the sheet definition file

Rejected (owner answer 3): a second data path for what the Aseprite export already describes; a hand-written frame sheet is built in code with `SheetFrames`.

### Refusing empty frames

Rejected (owner answer 4): Aseprite exports a blank frame of an animation as a frame of size `0` once trimmed, and an animation keeps its timing with it.

### A class with a builder for the frame list

Rejected: the grid is a record validated at construction; the same form keeps the two sheet forms alike and immutable.

## Consequences

- Positive consequences: a packed or trimmed sheet draws exactly as its untrimmed grid, so batch 3 only reads the Aseprite data into `SheetFrames` and animations; the trimmed rectangles save the pixels of transparent borders in the texture.
- Costs / constraints: one `int` array of six values per frame in a frame sheet and in an emitter of one; tile maps and grid fonts still need a grid.
- Impact on modules and APIs: `graphics` gains `SheetFrame`, `SheetFrames`, the two `SheetGroup.add` overloads, `SpriteSheet.isGrid` and the four per-cell getters; `Sprite`, `ParticleEmitter` and `BitmapFont` change inside; `tilemap` refuses a frame sheet in the `TileMap` constructor; example `FrameSheetExample`.
- Impact on tests and documentation (including Android/DEX compatibility): `SheetFramesTest`, `FrameSheetTest` and `FrameSheetDrawingTest` (the pictures of a trimmed frame sheet and of the untrimmed grid sheet compared pixel by pixel under scales, rotations, flips and pivots, packed or not; empty frames; no allocation), `TileMapTest.testFrameSheetTileset`; records, `List.copyOf` (from core library desugaring on API 26, verified, [`../android-compatibility.md`](../android-compatibility.md)) and arrays only: nothing new for Android.

## Validation

Within ADR-0228, the four points answered by the owner on 2026-12-07; the signatures are reviewed in the pull request of the batch.
