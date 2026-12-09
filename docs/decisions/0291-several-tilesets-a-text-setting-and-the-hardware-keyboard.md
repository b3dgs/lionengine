# ADR-0291 — Owner answers to OQ-249, OQ-254 and OQ-255: several tilesets in a Tiled map, a text setting and the hardware keyboard

- Status: ACCEPTED
- Date: 2026-12-09
- Decision makers: project owner (decision packet of 2026-12-09 on the three questions Bog and Bone left open, "apply recommended for all three, then start the batches": the recommended option of each); agent, for the details the packet left to the batches, reviewed in their pull requests
- Related requirements: `REQ-MAP-004` and `REQ-MAP-011` (modified), `REQ-PLATFORM-005` (new), `REQ-SAVE-007`, `REQ-IN-008`
- Open questions resolved: `OQ-249`, `OQ-254`, `OQ-255`
- Supersedes / superseded by: supersedes in part the one tileset per Tiled map of [ADR-0032](0032-definition-files-registry-ids-resource-providers-dependency-policy.md) (its Tiled subset), [ADR-0088](0088-tile-map-loader-contract-and-tiled-json-loader.md) decision 5 (`tilesets`, exactly one) and [ADR-0182](0182-several-tile-layers-of-a-tiled-map.md) decision 2 (the sheet of the one tileset); from Bog and Bone batch 8, [ADR-0283](0283-bog-and-bone-batch-1-the-world-the-selection-and-the-moves.md) decision 4 (the shared tileset), [ADR-0288](0288-bog-and-bone-batch-6-network-play.md) decision 12 (the name as code points) and [ADR-0290](0290-bog-and-bone-batch-7-touch-play-on-android.md) decision 11 (the typed lines offered without a keyboard), in part; follows [ADR-0272](0272-bog-and-bone-the-real-time-strategy-showcase-and-its-engine-changes.md)

## Context

The seven game batches of Bog and Bone ([ADR-0283](0283-bog-and-bone-batch-1-the-world-the-selection-and-the-moves.md) to [ADR-0290](0290-bog-and-bone-batch-7-touch-play-on-android.md)) are merged. A game batch makes no engine change, so three batches met a limit, took an assumption and asked the owner:

- `OQ-249` (batch 1): the page gives each tile layer its own tileset, but the Tiled loader takes exactly one tileset per map (`TiledMap` refuses a second one). The four layers share one tileset of 320 tiles (ADR-0283 decision 4).
- `OQ-254` (batch 6): the name of the player is kept in the settings, but the shared `SettingsReader` of the showcase reads no text. The name is an object of its length and its code points (ADR-0288 decision 12).
- `OQ-255` (batch 7): the page offers `JOIN BY ADDRESS`, `NAME` and the chat on Android "only with a hardware keyboard", but no engine API tells a game whether one is attached. The lines stay offered on every touch screen, left by the back key (ADR-0290 decision 11).

The LDtk loader already gives each layer its own tileset (`__tilesetDefUid`, [ADR-0264](0264-tile-map-extensions-batch-5-ldtk-tile-layers-and-tilesets.md)). The engine reads text members (`Configuration.getString`) and writes them (`JsonWriter.value(String)`). The platform has optional capabilities looked up by type ([ADR-0020](0020-no-reflection-factory-registry-and-capability-lookup.md)); the latest one is the system cursor ([ADR-0277](0277-platform-and-rendering-batch-9-the-system-cursor-capability.md)). [ADR-0205](0205-typed-text-stream.md) decision 7 reads the Android hardware keyboard only and leaves the on-screen keyboard to a later batch.

A decision packet put a recommended answer to each question to the owner on 2026-12-09. The owner took the three.

## Decision

1. **Several tilesets in one Tiled map (`OQ-249`).** The Tiled loader reads every entry of `tilesets`, embedded or an external `.tsj` with its `firstgid`. The rules:
   - Each tile layer takes its tiles from the one tileset whose range of global ids holds its non-empty cells.
   - A layer whose cells use two tilesets is refused with a `DefinitionException` naming the layer and the two tilesets.
   - An empty layer takes the first tileset of the file.
   - Every tileset has the tile size of the map; a map with a tileset of another tile size is refused.
   - Inside a layer, a cell's tile is its global id minus the `firstgid` of its tileset, as today. Collision, animations, slopes and auto-tiling rules stay attached to their tileset.
   - The sheet of each tileset used by a layer enters the sheet group once, however many layers use it. Each tile map takes its own handle and its own `Tileset`, as ADR-0182 decision 2 states for one tileset. A tileset no layer uses is checked but does not enter the group.
   - Every layer, object and tileset is checked before any sheet enters the group, so a failed load leaves the group unchanged.
   - `load`, `loadLevel` and `loadLayers` follow the same rule. `load` and `loadLevel` keep refusing a second tile layer (ADR-0182 decision 6).

   `TileMap` does not change: a map keeps one tileset. Mixing tilesets inside one layer stays refused. Delivered by [`../features/tile-map-extensions.md`](../features/tile-map-extensions.md) batch 10, in `tilemap`. `REQ-MAP-004` and `REQ-MAP-011` are modified.

2. **Bog and Bone splits its tileset (`OQ-249`).** Bog and Bone batch 8 replaces `levels/marsh.png` and `marsh.tsj` by the four tilesets of its page, `ground`, `water`, `mountains` and `forest`, each a `.tsj` file and its image. The rules files name the tiles of their own tileset. The random map builds its layers from the four tilesets. The asset table of [`../features/real-time-strategy.md`](../features/real-time-strategy.md) then holds again as written, and ADR-0283 decision 4 ends.

3. **A text member of the shared settings reader (`OQ-254`).** `SettingsReader` of the showcase gains `getText(String name, String defaultValue, int maxLength)`. The rules:
   - A missing member gives the default without a word.
   - A member that is not a string, is empty after trimming, is longer than `maxLength` characters, or holds a character the showcase font does not have (`GameText.CHARACTERS`) gives the default with a logged warning, as the other members do (`REQ-SAVE-007`, ADR-0193).
   - It returns the text as stored, trimmed.

   Bog and Bone batch 8 writes the name as a string member (`"name": "PLAYER"`) with `JsonWriter.value(String)`. A file of the old form gives the default name once, with a warning. There is no conversion of the old form: no requirement asks for backward compatibility (AGENTS.md section 2). The format version of the settings stays.

4. **Whether a hardware keyboard is attached (`OQ-255`).** A new optional capability of `platform-api`, `HardwareKeyboard` (the name proposed; the batch may change it in its ADR), in `com.b3dgs.lionengine.platform`, with `boolean isAttached()`. The rules:
   - **Lookup.** The game looks it up with `Platform.getCapability(HardwareKeyboard.class)`; no method is added to `Platform`.
   - **Android.** `platform-android` gives it. It is attached when the configuration reports a typing keyboard (`Configuration.keyboard` is `KEYBOARD_QWERTY`) that is not hidden (`hardKeyboardHidden` is `HARDKEYBOARDHIDDEN_NO`). It is updated on each configuration change: the activities list `keyboard|keyboardHidden` in `configChanges`, so they are not made again.
   - **Threads.** The value is written on the user interface thread and read on the runtime thread, without allocation.
   - **Other platforms.** AWT, LWJGL, libretro and the headless platform do not give it, as the system cursor is absent where it means nothing. A game takes an absent capability as a keyboard being there. A test sets a fake one on the headless platform.

   Delivered by [`../features/platform-and-rendering.md`](../features/platform-and-rendering.md) batch 10. `REQ-PLATFORM-005` is added.

5. **Bog and Bone hides the typed lines without a keyboard (`OQ-255`).** From batch 8, while the capability says no keyboard is attached:
   - the network page does not offer `JOIN BY ADDRESS` and `NAME`;
   - a match does not open the chat;
   - a line already open is left as before, by the back key.

   They are offered again as soon as a keyboard is attached. Joining by the list of the local network is unchanged.

6. **What stays out.** The on-screen keyboard stays the later batch of ADR-0205 decision 7: when it comes, it may add its methods to the same capability. A tile layer that mixes tilesets stays refused.

7. **Order.** Tile-map-extensions batch 10 (next rank 1), platform-and-rendering batch 10 (next rank 2), then Bog and Bone batch 8 (next rank 3), which uses both. The two engine batches share no code file, but each edits the shared documents, so they run one after the other unless their declared files are disjoint ([ADR-0218](0218-generated-shared-documents-reserved-ids-and-parallel-batches.md)).

## Options considered

- `OQ-249`:
  - (A, chosen) One tileset per tile layer, several per map.
  - (B) Tilesets mixed inside a layer: `TileMap` would hold several sheets, so its cells, rendering, chunks, auto-tiling, collision and overview would all change.
  - (C) The tilesets merged into one sheet at load: the tiles would be renumbered behind the game's rules files, and the load would need pixel access.
  - (D) One tileset per map kept, the question closed as not planned.
- `OQ-254`:
  - (A, chosen) `getText` with its checks.
  - (B) The code points kept.
  - (C) A plain `getString`, each game checking the length and the font itself.
- `OQ-255`:
  - (A) The keyboard question and the on-screen keyboard together: an input-capable Android view and the characters of the input method into `TypedText`, about three times the size, with a fragile emulator test.
  - (B, chosen) The question only, as the page specifies.
  - (C) An on-screen keyboard drawn by each game, which still could not tell when to offer it.
  - (D) The assumption kept.

## Consequences

- **Positive consequences:**
  - A Tiled map draws each layer from its own tileset, as LDtk maps already do.
  - The settings of the showcase read and write text.
  - An Android game knows when typing is possible, and Bog and Bone offers only what a player can use.
- **Costs / constraints:**
  - The text of the loader errors grows by one case (a layer using two tilesets).
  - A saved name of Bog and Bone written in the old form is lost once.
  - Without a keyboard, an Android player cannot join by address or chat until the on-screen keyboard batch.
- **Impact on modules and APIs:**
  - `tilemap`: `TiledMap` and `TiledMapLoader`; no new public type.
  - `platform-api`: one new public interface, with its contract suite and fake in the test JAR.
  - `platform-android`: its implementation.
  - `showcase`: one public method of `SettingsReader`, and Bog and Bone's assets, settings and network page.
  - No new dependency.
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - `TiledLayersTest` and the tests of `load` and `loadLevel`; `TiledLayersExample`; the device test `TileMapTest.testLoadLayers`.
  - The contract suite, the fake and the JVM test of the Android mapping; an emulator test.
  - `SettingsReaderTest`; Bog and Bone's `SettingsSaveTest` and touch tests.
  - Documents: `requirements.md`, the traceability, `contracts.md`, the three feature pages, `engine-features.md`, `roadmap.md`, `open-questions.md`.
  - Android: `android.content.res.Configuration.keyboard` and `hardKeyboardHidden` exist far below API 26; no desugaring.

## Validation

Owner decision of 2026-12-09 on the decision packet of the three questions: the recommended option of each, then the batches started. The details of decisions 1, 3 and 4 marked as proposals are reviewed in the pull request of the batch that builds them.
