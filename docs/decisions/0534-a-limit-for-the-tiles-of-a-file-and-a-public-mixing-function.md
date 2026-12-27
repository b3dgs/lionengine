# ADR-0534 — A limit for the tiles of a tileset file, and a public mixing function

- Status: ACCEPTED
- Date: 2026-12-27
- Decision makers: owner (request of 2026-12-27: "Do all as recommended, ... and do all opened") and agent (the details, left to the review of the pull request)
- Related requirements: `REQ-MAP-004`, `REQ-DET-003`
- Open questions resolved: `OQ-338` (option A)
- Supersedes / superseded by: supersedes in part [ADR-0462](0462-map-loaders-hardened-level-lookups-and-loader.md) decision 2 (the number of tiles of a Tiled tileset)

## Context

The readers of the tilesets make about 32 bytes of properties by tile before the image is read. Checked against `TileMap.MAX_TILES` (2^28), a corrupt file of a few lines could ask for 8 GiB and end the game with an `OutOfMemoryError`.

A game that needs a stable number for an index or a cell, without a generator nor its order of calls, had no public function for it: `RandomSource` kept the one it expands its seed with private.

## Decision

1. **A tileset file asks for at most `TileMap.MAX_FILE_TILES` tiles, 2^20**: an image of 8,192 by 8,192 pixels in tiles of 8, about 32 MiB of properties. The Tiled, LDtk and engine readers refuse a larger number with a `DefinitionException` at its member (`tilecount`, `__cWid`, `rows`), before the memory of the tiles.
2. **`TileMap.MAX_TILES` stays the limit of a tile index**, in the cells of a map, the auto-tiling rules and the level files.
3. **`RandomSource.mix64(value)` is public**: the output function of SplitMix64, a bijection of the 64-bit values, `0` giving `0`. Its numbers never change from one version or platform to another, and a test pins seven of them. It is not meant for security.
4. **`BindingsBuilder` gains no method that exchanges the keys of two actions.** No showcase game holds a copy of one: `KeySlots` of the showcase exchanges the codes of two slots of its own array, so that no action loses its key, and the controls build new bindings from it.

## Options considered

### The properties made after the image is decoded

No new limit, but the reading of a tileset is split in two, and an image of tiles of one pixel still asks for much.

### `TileMap.MAX_TILES` lowered to 2^20

It is also the limit of the index in a cell, which costs no memory by tile.

### One mixing function for the shakes of the camera too

`CameraShake` uses another function, on 32 bits: with `mix64`, every shake would change.

## Consequences

- Positive consequences: a corrupt tileset is refused at its line; a game places its details by a hash whose numbers are a contract.
- Costs / constraints: `TilesetDefinition.of` can describe a sheet of more than 2^20 tiles, whose written file is then refused at its reading. The numbers of `mix64` can never be changed.
- Impact on modules and APIs: `tilemap`: `TileMap.MAX_FILE_TILES`; `core`: `RandomSource.mix64`.
- Impact on tests and documentation (including Android/DEX compatibility): `TiledMapLoaderTest`, `LdtkMapLoaderTest`, `TilesetLoaderTest`, `RandomSourceTest`; [`features/tile-map.md`](../features/tile-map.md), [`features/level-format.md`](../features/level-format.md), [`features/core-foundation.md`](../features/core-foundation.md). No JDK API is added.

## Validation

The test classes above. Accepted on the request of the owner of 2026-12-27.
