# ADR-0182 — Several tile layers of a Tiled map, one tile map per layer

- Status: ACCEPTED
- Date: 2026-12-05
- Decision makers: project owner (the request of 2026-12-05 for the Grim Hollow game of the showcase: "add engine feature is missing during this showcase development", the undefined decisions left to the agent); agent, under that delegation, for every choice below, reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-MAP-011` (new), `REQ-MAP-001`, `REQ-MAP-004`, `REQ-MAP-008`, `REQ-MAP-010`
- Open questions resolved: none
- Supersedes / superseded by: supersedes, for `TiledMapLoader.loadLayers` only, the refusal of a second tile layer by the Tiled subset of [ADR-0032](0032-definition-files-registry-ids-resource-providers-dependency-policy.md) and [ADR-0088](0088-tile-map-loader-contract-and-tiled-json-loader.md); `load` and `loadLevel` keep it. Follows [ADR-0009](0009-tile-map-contracts-in-tilemap.md) decision 6A, unchanged: a tile map is a single-layer grid

## Context

A map seen from above needs more than one layer of tiles: the ground, the things standing on it (trunks, rocks, walls), and the tops of the tall things (canopies, the upper part of a wall), drawn over whoever walks behind them. The Tiled loader accepted exactly one tile layer and refused a second one (`Several tile layers are not supported`). A game had to cut its map into one file per layer, each naming the same tileset, and to keep them the same size by hand, or to place every thing and every top as an object in code: Tiled could no longer show the map as the game draws it. Grim Hollow, the hack and slash of the showcase ([ADR-0183](0183-grim-hollow-the-hack-and-slash-showcase.md)), is such a map.

ADR-0009 decision 6A keeps a `TileMap` a single-layer grid: its cell access, its rendering, its auto-tiling and its collision stay simple. Nothing in it prevents a game from holding several tile maps.

## Decision

1. **One tile map per tile layer.** `TiledMapLoader.loadLayers(SheetGroup group, ResourceKey key)` reads a Tiled map with one or more `tilelayer` at its top level and returns `TiledLayers(names, maps, objects)`, a record: the name of each tile layer, its `TileMap`, in the order of the file (the first one is the layer Tiled draws at the bottom), and the objects of the object layers as `loadLevel` gives them (`REQ-MAP-010`). `TileMap` does not change.
2. **What the tile maps share.** Every layer has the size and the tile size of the map. The tileset sheet enters the sheet group once; each tile map takes its own handle on it and has its own cells and its own `Tileset` (collision of each tile, auto-tiling rules of the Tiled tileset), so a change of one layer changes no other. The last map closed releases the sheet; `TiledLayers.close()` closes them all.
3. **What the game decides.** The render layer of each map (`TileMap.setLayer`), so that its objects are drawn between two of them; which maps collide, by the shape queries it gives to its collision (`map::query`); the scroll of each map, by the rectangle it renders. The fields `visible`, `opacity`, `tintcolor`, the offsets, the parallax factors and the properties of a Tiled layer are ignored.
4. **Names.** `names` holds the field `name` of each layer, empty when absent; names may repeat. `hasMap(name)` and `getMap(name)` find the first layer of a name; `getMap` throws an `IllegalArgumentException` for an unknown one, so a level missing a layer fails at load time and not at the first frame.
5. **Errors.** As `load`: a map without tile layer, a layer of another size, an unknown layer type, flip flags, a tile id outside the tileset are refused with a `DefinitionException` naming the place. Every layer and every object is read and checked before the tileset enters the group, so a failed load leaves the group unchanged. `imagelayer` and `group` layers stay ignored with their content.
6. **`load` and `loadLevel` unchanged.** They still refuse a second tile layer: a game that expects one tile map is told when its file has two, instead of silently losing one.

## Options considered

- **A (taken): one `TileMap` per layer, returned together.** No change to the grid, its rendering, its collision or its chunks; the game composes them; small public surface (one method, one record).
- B: layers inside `TileMap` (`get(layer, tx, ty)`). Contradicts ADR-0009 decision 6A and changes every signature of the grid, the listener, the auto-tiling, the collision query and the cached chunks.
- C: `loadLevel` returning the first layer and a list of the others. Changes the meaning of an accepted record (`TiledLevel(map, objects)`) and hides the layers behind one privileged map.
- D: nothing in the engine, one file per layer in the game. Works, but the map is no longer one Tiled document and the sizes are kept in step by hand.

## Consequences

- Positive consequences: a map drawn in Tiled with a ground, things and tops loads as it is drawn; objects of the game are drawn between the layers and collide with the layers the game chooses.
- Costs / constraints: one more public method and one public record (`@since 11.0.0`); each layer is a full grid of `int` cells, even when it is mostly empty (the tops of a map); a layer property cannot yet say "this layer collides": the game names its layers.
- Impact on modules and APIs: `tilemap` only: `TiledMapLoader.loadLayers`, `TiledLayers`; package-private `TiledMap` (several tile layers on request), `TiledLayer.decode`, `TiledObjects.layers`. No new dependency.
- Impact on tests and documentation (including Android/DEX compatibility): `TiledLayersTest`, `TiledLayersExample` and its test, the Grim Hollow `LevelTest`, the device test `TileMapTest.testLoadLayers`; `requirements.md` (`REQ-MAP-011`), `features/tile-map.md`, `api-index.md`, `traceability.md`, `engine-features.md`. Plain Java already used by the loader (`ArrayList`, `List.copyOf`, a record): no new Android concern.

## Validation

Owner request of 2026-12-05, the choice under its delegation, reviewed in the pull request. Tests: `TiledLayersTest` (the order and the names of the layers, the cells of each, the shared sheet entered once and released by the last close, the own tileset of each map, a map of one layer, the objects, a layer of another size, no tile layer, a failed load leaving the group unchanged, `load` and `loadLevel` still refusing two layers, `getMap` of an unknown name), `TiledLayersExampleTest`, and the level of Grim Hollow loaded and played by its tests.
