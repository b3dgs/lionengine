# ADR-0499 — A failed load of a map leaves the sheet group unchanged

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "do all recommended" of 2026-12-23 to the list of the requirement rows that disagreed with the code: for the failed loads, the code changes) and agent (the details the batch chose, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: `REQ-MAP-015` (unchanged, now true), `REQ-MAP-011` (extended), `REQ-MAP-010` and `REQ-MAP-019` (read, unchanged), `REQ-SHEET-002`
- Open questions resolved: none; opened: `OQ-336`
- Supersedes / superseded by: supersedes in part [ADR-0264](0264-tile-map-extensions-batch-5-ldtk-tile-layers-and-tilesets.md) decision 8 (the known limit of an image that fails while the sheets enter) and [ADR-0295](0295-tile-map-extensions-batch-10-several-tilesets-in-one-tiled-map.md) decision 6 (the same limit for Tiled)

## Context

`REQ-MAP-015` promises that a failed load of an LDtk level leaves the group unchanged. The loaders checked the files and the existence of each image first, then added the sheets one tileset after the other. A failure of the image of a later tileset therefore left the sheets of the tilesets before it in the group, for LDtk as for Tiled: ADR-0264 and ADR-0295 had kept this as a known limit, `SheetGroup` having no removal.

Five failures came after a sheet had entered:

| Failure | Exception | Tiled | LDtk |
|---|---|---|---|
| image of a later tileset that cannot be decoded | `ImageDecodingException` | yes | yes |
| image of a later tileset that exists and cannot be read | `ResourceException`, `INACCESSIBLE` | yes | yes |
| image of a later tileset that does not hold its grid | `DefinitionException` at the image of the tileset | yes | yes |
| image of a later tileset above the limit of the cache | `IllegalStateException` | yes | yes |
| `name` of a tile layer that is not a text | `DefinitionException` at `$.layers[n].name` | `loadLayers` | no, read before |

No document told the last one. It also left the tile maps open, each with its handle on the group, so the images stayed in the cache even after the release of the group.

The list given to the owner named `REQ-MAP-015` and `REQ-MAP-019`. What the four rows of the loaders state:

| Row | Subject | What it says of a failed load |
|---|---|---|
| `REQ-MAP-010` | the objects of a Tiled map | nothing of the group; unsupported shapes are refused with their place |
| `REQ-MAP-011` | the tile layers and the several tilesets of a Tiled map | nothing before this record |
| `REQ-MAP-015` | an LDtk level | "a failed load leaves the group unchanged", whatever the failure |
| `REQ-MAP-019` | the wang sets of a Tiled tileset | the group unchanged when a set or its property is refused, which the code already did; nothing of an image |

So no row stated the guarantee for the image of a Tiled map.

## Decision

1. **A failed load leaves the sheet group as it was before the call**, for `LdtkMapLoader.load`, `TiledMapLoader.load` and `TiledMapLoader.loadLayers`: the same sheets, the same instances, their images not released; no map stays open, and no image read by the call stays in the cache. The code changes, not the requirement.
2. **`REQ-MAP-011` states it for Tiled**: "a failed load leaves the group unchanged". `REQ-MAP-015` keeps its words.

## Details chosen by the batch

- **One public method, `SheetGroup.createEmpty()`** of `graphics`: the first handle of another group, empty, over the image cache of this one, released by the caller. The two groups are independent: neither sees the ids of the other, and the release of one releases nothing of the other. An `IllegalStateException` for a released handle or another thread than the owner of the cache. A loader receives the group only, and nothing gave it the cache of that group, with its decoders and its limit.
- **The sheets are made in the empty group first.** Each sheet the group of the caller does not hold is added there, where a faulty image fails. When all are in, they are added to the group of the caller, which finds the images in the cache: each image is read once, and none of these failures can happen then. The empty group is released in both cases.
- **The names of the Tiled layers are read before a sheet enters the group**, and before a map is created.
- **Which error is reported.** The exceptions keep their types and messages. One order changes: a Tiled map with both a layer name that is not a text and an image that cannot be read, decoded or cut reports the name; it reported the image. A missing image is still reported before the name.
- **A test asserted the former behavior**, `LdtkMapLoaderTest.testImageFailureAfterAnotherSheet` (one sheet left in the group). It is corrected to an unchanged group and cache.
- **Not undone:** an `OutOfMemoryError` while the maps are allocated, after the sheets entered the group.

## Options considered

- **The code changes (chosen).**
- **The requirement follows the code:** `REQ-MAP-015` with the exception of the images, as for the other rows of [ADR-0498](0498-the-requirements-follow-the-tested-code-where-they-disagreed.md). Not chosen: a game that tries a load again, or falls back to another map, would keep sheets it did not ask for.
- **A removal of one sheet, `SheetGroup.remove(id)`:** rejected by the batch. It would release the image of a sheet that a sprite or a map may use, against the rule that the sheets of a group are released together.
- **The images tried in a new `ImageCache` over the resources of the loader:** rejected by the batch. It would miss the decoders the game registered and the limit of its cache.

## Consequences

- **Positive consequences:** a game may try a load again in the same group, or go on without the map, with nothing to clean.
- **Costs / constraints:** a second group for the time of a load; no image is read twice.
- **Impact on modules and APIs:** `graphics`: `SheetGroup.createEmpty()`, public. `tilemap`: no public signature. No file format changes. `TilesetLoader.load` adds one sheet per call and already added nothing when it failed. `LevelMaps.create` and `LevelPreload` of `level` put several sheets into a group without this guarantee ([ADR-0381](0381-tile-maps-of-a-level.md) decision 4 stays in force): `OQ-336`.
- **Impact on tests and documentation (including Android/DEX compatibility):** the tests below; `requirements.md` and its traceability, `tile-map.md`, `tile-map-extensions.md`, `sprite-sheet.md`, `contracts.md`, the API index. No example: the method is for the author of a loader. The change uses only plain Java these modules already use; no Android build was run.

## Validation

The option is decided by the owner's answer of 2026-12-23; the details above, and the words added to `REQ-MAP-011`, await his review in the pull request.

`MapLoaderFailureTest` (new) loads a map of three tilesets: a new valid one, one whose sheet the group already holds, and a faulty one. Each test checks the exception, that the group holds only the sheet of before, the same and usable, that the cache holds only its image, and that no stream is open:

| Test | Proves the group unchanged for |
|---|---|
| `testTiledUndecodable`, `testLdtkUndecodable` | an image that cannot be decoded; the image repaired, the same load into the same group succeeds |
| `testTiledSmallImage`, `testLdtkSmallImage` | an image smaller than its grid, refused at the image of its tileset |
| `testTiledUnreadable`, `testLdtkUnreadable` | an image that exists and cannot be read |
| `testTiledLimit`, `testLdtkLimit` | an image above the limit of the cache |
| `testTiledLayerName` | a layer name that is not a text; the cache is empty once the group is released |

- Before the fix, the nine tests failed on the same assertion, at `MapLoaderFailureTest.assertUnchanged:255`: `Sheet of the failed load left in the group ==> expected: <false> but was: <true>`.
- The corrected `LdtkMapLoaderTest.testImageFailureAfterAnotherSheet` failed on the former code: `:857 expected: <0> but was: <1>`.
- `SheetGroupTest.testCreateEmpty` (new) and `testOtherThread` (one line more) check the contract of the new method; they had nothing to fail on before it.
- `mvn verify` passed on the whole build of the batch: 13,302 tests, no failure, 178 skipped.
- Not run by the batch: the Android build and its device tests, the structural checks and the Sonar check.
- Not covered by a test: the error reported for a map with both a faulty layer name and a faulty image, and the behavior of `LevelMaps.create` on an image that fails, read in the code only.
