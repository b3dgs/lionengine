# ADR-0158 — Cached tile map chunks, baked into textures, as an opt-in

- Status: ACCEPTED
- Date: 2026-12-02
- Decision makers: project owner (answer to the open question `OQ-197` on 2026-12-02: option A of point 2, cached chunks; then, the same day, the three answers this ADR records: the requirement may be amended, a chunk is a baked texture, chunks are an opt-in with both values given by the game); agent, under those answers, for the names and details marked "agent", reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-MAP-005` (amended by this ADR), `REQ-SPRITE-007`, `REQ-SPRITE-010`, `REQ-PERF-002`, `REQ-DOC-001`
- Open questions resolved: `OQ-197`, point 2, which closes the question
- Supersedes / superseded by: none. It completes [ADR-0087](0087-tile-map-viewport-rendering.md) (the rendering of the map tile by tile), which stays as it is

## Context

`TileMap.render` adds one render command per visible tile, each frame (`REVIEW_REPORT.md`, finding P6): about 300 for a view of 320 by 240 pixels with 16-pixel tiles, several thousand for a large logical frame. Every command is 19 values written, sorted, read and turned into four vertices by the backend. The tiles of a map change rarely, so the same commands are rebuilt frame after frame.

The owner chose cached chunks. The first description of that option named a new render command for a prebuilt run of quads. The study found a smaller shape and two points that were the owner's, asked on 2026-12-02:

- `REQ-MAP-005` said that the rendering draws only the tiles that intersect the rectangle, and never mutates state; a chunk draws tiles outside the rectangle and is built by the first render that shows it;
- no document gives a chunk size or a limit of cached chunks.

## Decision

1. **A chunk is a texture** (owner). A square of tiles is baked once: the pixels of its tiles are copied from the tileset image into one array, an empty cell transparent, and given to `TextureStore.create`. The chunk is then drawn by the existing render command, one entry. `render-api` and the render backends do not change, so every backend, the recording backend included, draws chunks at once.
2. **`TileMapChunks`** (agent: the name), a public final class of `tilemap`: the factory `TileMapChunks.create(map, textures, chunkTiles, maxChunks)` (a factory, not a constructor, so that the chunks are attached to the map once fully built), `render(commands, x, y, width, height)` with the rectangle of `TileMap.render`, `getChunkTiles()`, `getMaxChunks()`, `getBakedCount()`, `isClosed()`, `close()`. The map is cut in squares of `chunkTiles` tiles from its bottom-left cell; the chunks of the right and top edges are smaller. `render` adds one command per chunk that intersects the rectangle and holds a tile, at the layer of the map, and draws the same pixels as `TileMap.render`; the render margin of the map is not used.
3. **An opt-in, with both values given by the game** (owner). `TileMap.render` keeps its contract and stays the default. No default chunk size and no default limit exist: both are arguments of `create`, positive, refused otherwise.
4. **Baking and changes.** A chunk is baked at the first frame that shows it. A cell changed by `set`, `clear` or `destroy` marks its chunk, baked again at the next frame that shows it (its previous texture released first). A chunk without tile takes no texture and adds no command.
5. **The limit.** At most `maxChunks` chunks are baked. When all are taken, the chunk drawn longest ago and not drawn by the current frame is dropped for the new one. When the current frame itself shows more chunks than the limit, the chunks beyond it are drawn tile by tile, as the map does: the picture is always complete, only slower.
6. **Memory and allocation.** A baked chunk holds 8 bytes per pixel: the texture of the backend and the array shared with it (kept for a lost context, ADR-0047). The arrays are allocated at the first bake of each of the `maxChunks` slots and reused, a texture being released before its array is written again; drawing baked chunks allocates nothing.
7. **Ownership.** One `TileMapChunks` per map, attached at creation (a second one is refused while the first is open). `close()` releases the textures and detaches; closing the map closes its chunks. Runtime thread only.
8. **`REQ-MAP-005` is amended** (owner): the default rendering keeps its words; a sentence allows the opt-in chunk rendering to draw whole chunks that intersect the rectangle and to keep its own cache, the map itself never changed by a rendering.

## Options considered

- A1, a chunk baked into a texture (chosen): no change of the render contract, the largest cut in commands (one per chunk), at 8 bytes per chunk pixel and a new bake for each changed chunk.
- A2, a new render command for a prebuilt run of quads: little memory and the tileset texture shared, but a change of `render-api`, of the OpenGL seam with its LWJGL and Android bindings, of `render-awt`, of the recording backend and of the backend contract suite, for a smaller gain per chunk on the CPU renderer.
- Chunks on by default with engine values: no line to write in a game, but a memory cost and two invented numbers for every map.
- Not now (the first recommendation): wait for the phone measure.

## Consequences

- Positive consequences: a view of 320 by 240 pixels with 16-pixel tiles and chunks of 16 tiles goes from about 300 commands to at most 6; the cost per frame no longer depends on the number of tiles shown.
- Costs / constraints: memory per baked chunk (8 bytes per pixel: 128 KiB for a chunk of 128 by 128 pixels), a bake and a texture upload at the first frame that shows a chunk and after each change in it, so a map whose tiles change every frame should keep the plain rendering; a chunk texture must fit the largest texture of the backend, which the game ensures by its chunk size.
- Impact on modules and APIs: `tilemap` (`TileMapChunks`; `TileMap` tells its chunks of a changed cell and closes them); no dependency between modules changes (`tilemap` already depends on `render-api` and `graphics`).
- Impact on tests and documentation (including Android/DEX compatibility): `TileMapChunksTest`, `TileMapChunksExampleTest`; `requirements.md` (`REQ-MAP-005`), `api-index.md`, `features/tile-map.md`, `engine-features.md`, `traceability.md`, `open-questions.md`. Android: arrays and loops only; the gain on a phone is read from the frame benchmark (ADR-0145) at the owner's next run, no number is claimed here.

## Validation

Owner answers of 2026-12-02. Tests: `TileMapChunksTest` (the same picture as the map for views inside, across and outside it; one command per chunk; changes; the limit, with the fallback tile by tile; refusals; closing; no allocation once baked), `TileMapChunksExampleTest`, and the unchanged tests of `TileMap`.
