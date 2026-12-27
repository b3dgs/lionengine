# ADR-0528 — Small operations shared by the games, and what a saved document keeps

- Status: ACCEPTED
- Date: 2026-12-27
- Decision makers: owner (request of 2026-12-27: "Check also for code duplication and maximize sharing (lionheart effect, rain...)") and agent (the shape of the API, left to the review of the pull request)
- Related requirements: `REQ-CORE-007`, `REQ-IN-017`, `REQ-SAVE-008` (new), `REQ-SAVE-006`, `REQ-PLATFORM-003`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0481](0481-a-saved-document-parameters-that-write-and-a-scene-of-a-whole-level.md) decision 1 (the warning of a missing file); completes [ADR-0483](0483-the-scenery-of-a-level-in-a-module-of-its-own.md) (`Argb`) and [ADR-0487](0487-a-game-launched-on-each-front-end-from-one-set-of-options.md) (the icon of the options)

## Context

The games built on the engine, and the showcase, each hold the same few lines: a value between two others, a value that goes toward a target by a step, a value brought back into a period, a color between two others, the label of a key in a menu, the window icon read from an image. The copies differ by a rounding or by an edge, which nobody chose.

A `SavedDocument` warns at the first start of a game, where there is nothing wrong. `save()` throws for a content longer than the read limit of the store, although it answers `false` for the other failures. And the first save after a refused file, such as the one of a newer version of the game, replaces the only good copy the player has.

## Decision

### Shared operations

1. **`Values` of `core`** has three operations: `lerp(from, to, part)`, computed as `from + (to - from) * part`; `approach(value, target, step)`, which gives the target to the bit once the step reaches it; `wrap(value, period)`, in `[0, period)`, `0` when it cannot be computed. They check nothing and allocate nothing, as they run in loops. The camera and the perspective layer use them, with the same bits as before.
2. **`Argb.mix(from, to, weight)` of `graphics`** mixes the red, the green and the blue, each rounded to the nearest, a half up. It ignores the alpha of both and gives `0xRRGGBB`; the weight is brought back into `[0, 1]`.
3. **`InputCodes.getLabel(code)` of `input-api`** is the label of a code in a menu of the keys: its short name with spaces, but `+`, `-`, `NUMPAD +`, `NUMPAD -`, `LB`, `RB`, `LT`, `RT`, `LS` and `RS`. One text for every language, in capitals.
4. **`WindowIcons.load(resources, key)` of `composition`** reads a PNG image into a `WindowIcon`. It is there because `platform-api` does not depend on `graphics`, which decodes the images.

### The saved document

5. **A missing file is an information, not a warning** (`No file, defaults used: <key>`): it is the first start of a game. A file whose codec misses another file still warns.
6. **`save()` never stops the game**: every failure, of the storage, of the read limit or of the codec, is logged once until a save succeeds, and gives `false`.
7. **A document may be given a `refusedKey`**: the first save that replaces a refused file writes the refused content there before. Nothing is written at the read. The first content kept stays; a different one refused later is lost, with a warning. While the content cannot be written, the save fails and the file is not replaced. Without a key, nothing is kept.

## Options considered

### Operations left to each game

No new type, but each copy has its own edge: a target missed by a rounding, a period returned instead of `0`.

### A `lerp` that gives `to` exactly at `1`

`from * (1 - part) + to * part` gives it, but a value between two equal ones may be off by a rounding, and it would change the bits of the camera. The simple formula is the one every copy used; its edge is documented.

### `Argb.mix` with the alpha

A game mixes the colors of a light or of a sky, which have none. Mixing the alpha as well needs a choice, straight or premultiplied, that no caller asked for.

### Labels in the strings of each game

The names of the keys stay in English, as those written on the keys. A game that wants others writes its own.

### The refused content kept at the read

It writes at the start of the game, even when the player changes nothing, and fails there. The file is in danger only when it is replaced.

### The last refused content kept instead of the first

The first is the one the player had before anything went wrong; the next one was written after.

### A refused content always kept, under a key the engine chooses

It adds a file to the folder of every game, which the game would not know nor delete.

## Consequences

- Positive consequences: one definition of each edge; a first start without a warning; a player who comes back to a newer version of a game can find the save it wrote.
- Costs / constraints: `lerp` may miss its end by a rounding: a game compares the part with `1`. The document does not tell the game that a content was kept, but by its log. A file that cannot be read whole, or is over the read limit, has no content to keep.
- `REQ-SAVE-006` asks for a warning for a missing file: its wording is a contract of the owner, and stays until he confirms decision 5.
- Impact on modules and APIs: `core`: `Values`; `graphics`: `Argb.mix`; `input-api`: `InputCodes.getLabel`; `composition`: `WindowIcons`, and a constructor of `SavedDocument` with a `refusedKey`. No dependency between modules is added.
- Impact on tests and documentation (including Android/DEX compatibility): `ValuesTest`, `ArgbTest`, `InputCodesTest`, `WindowIconsTest`, `SavedDocumentTest`, `ValuesExampleTest`, `WindowIconExampleTest`, `KeyCaptureExampleTest`, `SaveOnBackgroundExampleTest`; the pages [`core-foundation.md`](../features/core-foundation.md), [`sprite.md`](../features/sprite.md), [`input.md`](../features/input.md), [`composition.md`](../features/composition.md) and [`save-data.md`](../features/save-data.md).

## Validation

The test classes above. Accepted on the request of the owner of 2026-12-27, the shape of the API reviewed in the pull request.
