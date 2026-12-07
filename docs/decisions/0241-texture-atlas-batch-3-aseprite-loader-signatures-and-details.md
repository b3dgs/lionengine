# ADR-0241 — Texture atlas batch 3: Aseprite loader signatures and details

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: the batch, within [ADR-0228](0228-texture-atlas-packed-in-the-image-cache-frame-sheets-and-aseprite-import.md) decision 5; owner answers of 2026-12-07 to the four questions of the batch (the recommended option of each); reviewed in its pull request
- Related requirements: `REQ-ATLAS-004`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

Batch 3 of [`../features/texture-atlas.md`](../features/texture-atlas.md) implements the Aseprite import of ADR-0228 decision 5: the JSON data Aseprite exports beside its sheet image, in the hash and the array forms, read into a frame sheet ([ADR-0237](0237-texture-atlas-batch-2-frame-sheet-signatures-and-details.md)) with its tags as animations, the pivot of a slice, and every mistake reported with the file, the line and the field ([ADR-0032](0032-definition-files-registry-ids-resource-providers-dependency-policy.md)). The ADR fixes what is read and leaves the signatures to this batch. Four points were asked before the code: the shape of the loader, a tag with a repeat count, the example data, and the fields the loader does not read. The format was checked against the exporter and the player of Aseprite (`doc_exporter.cpp`, `playback.cpp`, `anidir.cpp`): the frame keys, the direction strings `forward`, `reverse`, `pingpong` and `pingpong_reverse`, a `repeat` written as a JSON string only when positive, and each pass of a ping-pong counting one repetition.

## Decision

1. **A loader like `SheetLoader`** (owner answer 1). `public final class AsepriteLoader` with `AsepriteLoader(Resources)` and `AsepriteLoader(Resources, JsonReader)` (the limits of the reader); `SpriteSheet load(SheetGroup group, ResourceKey key)` reads the data file and adds the frame sheet to the group under the key of the data file, its tags as the named animations of the sheet (`getAnimationNames`, `getAnimation`); no template. The same refusals as `SheetLoader`: `IllegalArgumentException` for a `null` argument, `IllegalStateException` for an id already in the group, a released group or another thread, `ResourceException` for a missing or unreadable data file or image, `DefinitionException` for a mistake, `ImageDecodingException` for an image that cannot be decoded. A failed load adds nothing and caches nothing.
2. **The frames.** In the order of the file, frame `i` being cell `i`: `frames` an object (hash form, the frames keyed by file name) or an array (array form, the `filename` of each ignored), at least one. Each frame reads `frame` (`x`, `y`, `w`, `h`: zero or positive, inside `meta.size`), `spriteSourceSize` (`x`, `y`: its offset in the full frame; `w`, `h`: equal to those of `frame`, and the rectangle inside the full frame), `sourceSize` (`w`, `h`: positive, the same for every frame: the frame size of the sheet), `duration` (an integer of milliseconds, positive, read as seconds) and `rotated` (optional, `false`; `true` refused: export without rotation). A frame of size `0` is a blank frame (ADR-0237 decision 5).
3. **The image.** `meta.image` (required, not empty) is resolved beside the data file: the folder of the data key followed by the file name, as the page of a BMFont file (ADR-0195); a name that is not a valid resource key once resolved (`../`) is a `DefinitionException` at the field. `meta.size` (`w`, `h`, positive, required) is the size the loaded image must have: another size is a `DefinitionException` at `meta.size`, the image released.
4. **The tags** (owner answer 2). `meta.frameTags` (optional) gives one animation per tag, in the order of the file: `name` (not empty, unique), `from` and `to` (frame indices, `from` not after `to`), `direction` (required). Without `repeat`, or with `0` (endless in Aseprite), `forward` plays `from` to `to` and `reverse` `to` to `from`, both `AnimationLoop.LOOP`; `pingpong` plays `from` to `to` and `pingpong_reverse` `to` to `from`, both `AnimationLoop.PING_PONG`, which turns without playing an end frame twice as Aseprite does (ADR-0058). With a positive `repeat`, the passes Aseprite plays are unrolled into one `AnimationLoop.ONCE` animation, so the `Animator` is unchanged: each pass in the direction of the tag, a ping-pong pass after the first starting after the frame where the previous one turned (`pingpong` 0 to 2: `repeat` 1 plays 0 1 2, 2 plays 0 1 2 1 0, 3 plays 0 1 2 1 0 1 2; `pingpong_reverse` 0 to 2, `repeat` 2: 2 1 0 1 2); a tag of one frame plays it once per pass. Each frame of an animation keeps the duration of its frame in the file. `repeat` is read as Aseprite writes it, a string of an integer, or as an integer; negative or not an integer is refused, and so is a count whose unrolled frames would exceed `65535` (the largest repeat count Aseprite stores for a tag of one frame): a short file cannot make the loader allocate without bound.
5. **The pivot.** The `pivot` of the first slice key that has one, in the order of `meta.slices` then of the `keys` of each slice, plus the top-left corner of the `bounds` of that key: a point in pixels from the top-left corner of the full frame, the pivot of every frame of the sheet. Without one, the center of the frame size. The slice keys before it are read only as far as their kind (each slice an object with a `keys` array).
6. **Unknown fields ignored** (owner answer 4). The loader reads only the fields above and checks the type and range of each one it reads; any other field (`trimmed`, `filename`, `meta.app`, `meta.version`, `meta.format`, `meta.scale`, `meta.layers`, the colors and user data of tags and slices) is ignored, so the exports of later Aseprite versions are read too. Every mistake is a `DefinitionException` with the key of the file, the line, the column, the JSON path and the field.
7. **The sheet carries the animations.** `SheetGroup` gains a package-private `add` of a frame sheet with a `SheetContent` (the check of the image and the animations), the package-private `AsepriteDefinition` implementing it; `SpriteSheet` gains a package-private frame constructor with animations and templates. The public `SheetGroup.add` with frames is unchanged: a frame sheet added in code still has no animation.
8. **Example data** (owner answer 3). The example `AsepriteExample` reads `aseprite/slime.json` and `aseprite/slime.png`: four frames of 16 by 16 pixels, trimmed and packed in an image of 26 by 20, a ping-pong tag `idle`, a tag `hop` (ping-pong, `repeat` 2) and a pivot slice `feet`. The image is drawn and the data written, in the layout of an Aseprite 1.3 export, by the standard-library script `lionengine-examples/src/assets/generate-aseprite-assets.py`, which also writes the array form of the same data in the test resources; their `provenance.json` records them as generated for the engine, not exported by Aseprite.
9. **Number.** The batch prompt reserved `ADR-0238`, taken by another batch before this one started, and open pull requests claim the next two numbers, so this batch takes `ADR-0241`, which was not reserved.

## Options considered

### A static parser returning a definition the game adds itself

Rejected (owner answer 1, option B): a second shape for the same job as `SheetLoader`, and the game would have to keep the frames and animations together itself.

### A looping animation with a play count

Rejected (owner answer 2, option B): it needs a play count in `Animation` and `Animator` for one importer, where the unrolled frames give the same playback with the existing types.

### A sheet exported by Aseprite itself

Rejected (owner answer 3): the export needs the tool on the machine that regenerates the asset; a script writing the same layout keeps the asset reproducible from the repository and its license that of the project.

### Unknown fields refused, as in the engine definition files

Rejected (owner answer 4): the file is written by another tool whose versions add fields; refusing them would break a game at each Aseprite update for fields the engine does not use.

## Consequences

- Positive consequences: a sheet exported by Aseprite, packed and trimmed, plays its tags as animations with no hand-written definition, drawn exactly as its untrimmed frames.
- Costs / constraints: one pivot per sheet (the first slice key with one); a tag with a repeat count costs one `int` and one `double` per unrolled frame; the image must keep the size written in the data file.
- Impact on modules and APIs: `graphics` gains `AsepriteLoader` and the package-private `AsepriteDefinition`, `AsepriteFrames` and `AsepriteTags`; a package-private frame form of `SheetGroup.add` and of the `SpriteSheet` constructor with animations; example `AsepriteExample` with its generated asset.
- Impact on tests and documentation (including Android/DEX compatibility): `AsepriteLoaderTest` (the hash and array forms, each direction and repeat count, the durations, the pivot, the pictures of a trimmed export and of an untrimmed one compared through `Sprite` and `AnimatedSprite`, every mistake with its path and field, the unknown fields ignored), `AsepriteExampleTest`; `LinkedHashMap`, `Integer.parseInt` and arrays only: nothing new for Android.

## Validation

Within ADR-0228, the four points answered by the owner on 2026-12-07; the signatures are reviewed in the pull request of the batch.
