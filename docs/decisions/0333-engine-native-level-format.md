# ADR-0333 — Engine-native level format, Tiled and LDtk as importers

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: project owner (choice of 2026-12-10: an engine-native level format, Tiled and LDtk kept as importers); agent, for the content of the format and its module, reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-DEF-001`, `REQ-DEF-002`, `REQ-RT-007`, `REQ-MAP-*`
- Open questions resolved: none
- Supersedes / superseded by: none; completes [ADR-0028](0028-tile-map-collision-json-definitions-and-storage.md) and [ADR-0229](0229-tile-map-orientations-animated-tiles-slopes-and-ldtk.md) (the Tiled and LDtk loaders stay)

## Context

A level of a game is drawn in Tiled ([ADR-0028](0028-tile-map-collision-json-definitions-and-storage.md)) or LDtk ([ADR-0229](0229-tile-map-orientations-animated-tiles-slopes-and-ldtk.md)). Their objects carry properties as texts the game parses ([ADR-0267](0267-tile-map-extensions-batch-6-ldtk-entities-fields-and-slopes.md)): no type, no default, no check against the object the game builds. An editor that writes Tiled or LDtk files is bound to their model and cannot express what the engine knows (registry ids, schemas, units).

## Decision

1. **A level format of the engine,** `"format": "lionengine.level"`, version 1, read and written by the engine (`REQ-DEF-002`). Its content (agent):
   - **Size and tile size,** with the coordinates of the engine: meters, Y up, tiles from the bottom-left ([ADR-0013](0013-world-coordinates-and-angles.md)).
   - **Tile layers:** the tile sets by resource key, the cells with their orientation ([ADR-0229](0229-tile-map-orientations-animated-tiles-slopes-and-ldtk.md)), the collision of the tile sets.
   - **Object layers:** each object names a definition (an object definition file by resource key, or a registry id). It has a position in meters, and values that override the parameters of its definition, checked against their schemas ([ADR-0331](0331-parameter-schemas-of-definition-factories.md)).
   - **Shapes and paths:** named points, rectangles, polygons and polylines, for triggers, areas and patrols.
   - **Level properties:** the values of a schema the game registers for its levels.
   - **References to other engine data:** particle emitters, lights, parallax backgrounds and music, by resource key.
2. **Module (agent).** The model, loader and writer are the shared, optional module `level` (`core`, `resources`, `tilemap`). A level gives tile maps and data records of its objects. It creates no object: the game, or `composition`, builds the objects of a level through its registry, as for a Tiled object layer today.
3. **Tiled and LDtk become importers.** Their loaders stay, and a game can keep loading them. The editor imports a Tiled or LDtk level into the engine format once. Their custom properties become values when a schema names them, otherwise texts reported for review.
4. **Diff-friendly.** The level is written as an edit document ([ADR-0332](0332-edit-documents-operations-and-journal.md)): stable order, one object per line group, a small diff for a small change.

## Options considered

### A: an engine-native format, Tiled and LDtk imported (chosen by the owner)

Typed objects checked against their schemas, every engine feature expressible, one format for the editor and the player changes. Cost: one more format to maintain.

### B: keep Tiled and LDtk as the level formats, edit only objects on top

No new format. Rejected: the editor would be bound to the model and the limits of another tool, and properties stay untyped.

### C: write Tiled JSON from the editor

Files still open in Tiled. Rejected: engine data hidden in text properties, and two tools editing the same file.

## Consequences

- **Positive consequences:**
  - levels with typed, checked objects;
  - every engine feature placeable in a level;
  - small diffs;
  - player changes expressible as operations.
- **Costs / constraints:**
  - a new format, its loader, writer and tests;
  - importers to keep in step with Tiled and LDtk.
- **Impact on modules and APIs:**
  - new module `level`;
  - `composition` may gain the building of a level's objects (decided by the batch that specifies the format).
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - loader and writer tests with every error named by file, line and field;
  - a showcase level converted and played the same;
  - shared code at the Java 21 level.

## Validation

Accepted by the owner on 2026-12-10 (answers 2ok 3ok 7ok 8ok 9ok to the packet of PR #1317, after the choices of 2026-12-08 and 2026-12-10). Points left to the batch that specifies the format:
- the encoding of large tile layers (an array of numbers, or a compact text that keeps diffs readable);
- the size limits.
