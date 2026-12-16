# Feature: the player editor (phase E7 of the editor)

**Status: VALIDATED** (written on 2026-12-16; the owner chose the same day one pull request for the whole of phase E7, Fox Hop as the showcase game, the patched documents served by a provider placed first and a group that no longer applies dropped at the next save; the other choices restate the accepted ADRs and are taken by the agent, reviewed in the pull request). What [ADR-0335](../decisions/0335-in-game-editor-for-developers-and-players.md), [ADR-0331](../decisions/0331-parameter-schemas-of-definition-factories.md), [ADR-0332](../decisions/0332-edit-documents-operations-and-journal.md), the ADRs of phases E2 to E6 that this page reuses and `REQ-EDIT-005` state is contractual and marked VALIDATED below; every other choice was a proposal of this page, listed with its options in "Decisions of the owner", marked as the owner's decision or the agent's. The batch that implements a choice records its final names in its ADR ([`../../AGENTS.md`](../../AGENTS.md) section 3, point 6).

- Owner: project owner
- Roadmap phase: E7 of the editor ([`../roadmap.md`](../roadmap.md), "Editor phases E0 to E7"); the area and its phases are in [`editor.md`](editor.md); it builds on the edit documents and the in-game editor of phase E2 ([`edit-documents.md`](edit-documents.md), [`in-game-editor.md`](in-game-editor.md)) and on the level format and the level mode of phase E5 ([`level-format.md`](level-format.md)); the other pages of phase E7 are [`editor-agents.md`](editor-agents.md) and [`editor-distribution.md`](editor-distribution.md)
- Affected modules: `edit-live` (batches 1 to 3), `examples` (batches 1 to 3), `showcase` (batch 4), `android/showcase` (batch 5)
- Requirements: `REQ-EDIT-005` (the player profile: what the game allows only, an operation journal in the writable storage of the platform, applied over the shipped data when a document loads, a group made on a changed document applied only if its `test` operations pass, otherwise skipped and reported, data only, off unless the game creates it); kept: `REQ-EDIT-004` (a change applied between two steps), `REQ-EDIT-007` (every change a group of an edit document, the journal and its replay with a changed base), `REQ-EDIT-002` (the `player-editable` flag and its label key), `REQ-SAVE-005` (the save store), `REQ-I18N-*` (the labels of a player in the strings files of the game); unchanged: `REQ-RT-001`, `REQ-RT-002`
- Applicable ADRs: [ADR-0335](../decisions/0335-in-game-editor-for-developers-and-players.md) decisions 1, 2, 3, 5 and 6 (the whole page), [ADR-0331](../decisions/0331-parameter-schemas-of-definition-factories.md) (the `player-editable` flag, its label key, the ranges and steps of the widgets), [ADR-0332](../decisions/0332-edit-documents-operations-and-journal.md), [ADR-0344](../decisions/0344-edit-formats-checks-recorded-groups-undo-and-redo.md) and [ADR-0345](../decisions/0345-edit-journal-and-its-replay.md) (groups, checks, journal, replay with a changed base), [ADR-0349](../decisions/0349-edit-live-module-and-changes-between-steps.md) and [ADR-0354](../decisions/0354-in-game-editor-selection-inspector-and-controls.md) (the in-game editor), [ADR-0385](../decisions/0385-live-reloader-of-levels-and-level-mode-of-the-in-game-editor.md) and [ADR-0392](../decisions/0392-fox-hop-level-in-the-game-editor-and-in-the-window.md) (the level mode and the level of Fox Hop), [ADR-0189](../decisions/0189-save-data-writable-storage-json-writer-and-save-store.md) and [ADR-0192](../decisions/0192-save-data-batch-3-android-application-storage.md) (the save store and the storage of Android), [ADR-0200](../decisions/0200-localization-string-tables-and-plural-rules.md) (the strings files), [ADR-0020](../decisions/0020-no-reflection-factory-registry-and-capability-lookup.md) (no reflection, registry ids), [ADR-0018](../decisions/0018-runtime-thread-events-and-cache-thread-safety.md) and [ADR-0040](../decisions/0040-thread-hand-off-contracts-in-core-and-loop-wiring.md) (the runtime thread and its inbox), [ADR-0408](../decisions/0408-the-packaging-check-of-the-session-of-the-desktop-editor.md) (a release build may link `edit-live`, never `edit-session`), [ADR-0044](../decisions/0044-java-21-shared-level-and-api-21-constraints.md) (shared code at Java 21). New ADRs: batches 1 to 5 each write one (the orchestrator gives their numbers).
- Open questions involved: none
- Editor impact: this is the editor; it adds no format. Fox Hop flags one parameter of its own schema `player-editable` (the kind of a monster placed in a level, batch 4); no engine schema changes

## Objective

A player of a released game changes what the game allows, on the desktop or a phone: in Fox Hop, a meadow of their own, built from the shipped meadow, where they place, move and remove the objects the game lists and choose the kind of each monster. The changes are kept in the player's storage as an operation journal, never in the game's files; the next time the game loads the level, the journal is applied over the shipped level; after a game update that changed the level, what still applies is kept, and what no longer applies is skipped and reported to the player ([ADR-0335](../decisions/0335-in-game-editor-for-developers-and-players.md) decisions 1, 5 and 6, phase E7).

## Out of scope

- The development profile, the session of the desktop editor and the command `apply` (phases E2 and E6): a player's changes never reach the project.
- Sharing a player's level with other players (an export, a code, a server): the patch stays in the storage of the device.
- Images, sounds and any file that is not an edit document of a registered format.
- Object definition files changed by a player: a player changes the values of the objects of a level and the files the game names, through the `player-editable` parameters of their schemas; the pages of the traits of an object definition stay with the development profile (decision 3).
- A new widget of `ui`: the player front-end uses the widgets of phase E2 (decision 5).
- The agent server and the distribution of the editor ([`editor-agents.md`](editor-agents.md), [`editor-distribution.md`](editor-distribution.md)).

## Expected behavior

### What is fixed already (VALIDATED, ADR-0335 decisions 1, 2, 3, 5 and 6, REQ-EDIT-005)

- In a release build, a player changes what the game allows: the parameters a schema flags `player-editable` ([ADR-0331](../decisions/0331-parameter-schemas-of-definition-factories.md)), and the level operations the game declares (for example place, move and remove objects of a given list).
- The changes go to user storage only, never to the game's assets or the project: an operation journal kept in the writable storage of the platform, one file per changed document or per player level.
- When the game loads a document, it applies the patch over the shipped data.
- Each group records the hash of the document it was made on. When a game update changed that document, the groups whose `test` operations pass are applied, the others are skipped and reported to the game.
- A patch is data only: it names registry ids, never classes, and only the parameters and operations the game allows are accepted when it is read.
- A change is applied between two steps, through the inbox ([ADR-0335](../decisions/0335-in-game-editor-for-developers-and-players.md) decision 2); on touch, only the `player-editable` parameters are shown for a player (decision 3); the labels of the player profile come from the label keys of its parameters in the strings files of the game ([`in-game-editor.md`](in-game-editor.md), "Texts").
- The in-game editor is off unless the game creates it; the game chooses the profile, the scope a player may change and the key or gesture that opens it (decision 6).

### The scope of a player (decision 2)

- `PlayerScope` (new, `edit-live`, batch 1): what the game allows, built by the game before the editor and the patches, then closed (read only).
  - **Files**: `allowFile(ResourceKey file)`: the player may change the `player-editable` parameters of the schema of the file's format (the members of the root the schema flags, their sub-members by the rules of the pointers of [`in-game-editor.md`](in-game-editor.md), "Inspector").
  - **Levels**: `allowLevel(ResourceKey level, List<ResourceKey> definitions, Set<LevelOperation> operations)`: the operations the game declares on that level, among `PLACE` (add an object whose definition is one of the list, in an object layer), `MOVE` (move such an object), `REMOVE` (remove such an object), `VALUES` (change the `player-editable` values of such an object, read through the schema of its kind in the registry of the level). An object whose definition is not in the list is never changed, even if the operation is declared. The cells, the shapes and the layers are never in the scope of a player.
  - **Player levels**: `addPlayerLevel(ResourceKey key, ResourceKey template)`: a level of the player, served under `key` (a key of the game that no packaged file holds, such as `levels/my-meadow.json`), built from the shipped level `template`, then changed by the player within the scope given to `key` by `allowLevel`.
- A group is in scope when each of its operations is: its pointer reaches a `player-editable` parameter of a file allowed, or it is one of the shapes a declared level operation makes (decision 2, "the shapes of a level operation": an `add` of an object of a listed definition at the end of the objects of an object layer, a `replace` of `x` and `y` of such an object, a `remove` of such an object, a `replace`, `add` or `remove` of a `player-editable` value of such an object, and the `test` operations the editor adds before them); any other group is out of scope. `PlayerScope.check(EditDocument document, OperationGroup group)` throws an `IllegalArgumentException` naming the first operation out of scope (`Not allowed for a player: <op> <path>`), with no change.
- The scope is checked twice: when the player makes a change (the editor refuses it, as any refused group) and when a patch is read (the group is refused and reported, decision 4); so a patch file changed by hand cannot reach what the game does not allow.

### Patches and their storage (decisions 3 and 4)

- `PlayerPatches` (new, `edit-live`, batch 2): over the `SaveStore` of the game (its writable storage, [ADR-0189](../decisions/0189-save-data-writable-storage-json-writer-and-save-store.md)), the resources of the shipped data, the edit formats of the documents and the `PlayerScope`.
- **One file per document**: the patch of a document of key `k` is the journal file (`lionengine.journal`, version 1, [ADR-0345](../decisions/0345-edit-journal-and-its-replay.md)) holding only the groups of `k`, stored under `edit/player/<k>` (the key of the document under the folder `edit/player/`), written whole with its backup copy by the save store; a player level of key `k` is a patch of key `k` too, its base the template.
- **Loading** (decision 3): `PlayerPatches.getProvider()` gives a `ResourceProvider` that the game places first in the `Resources` it reads its data with: for a key with a patch (or a player level), `has` answers `true` and `open` serves the bytes of the shipped document (the template for a player level) with the patch replayed over it; any other key is left to the next providers. The game's readers load the patched document as they load any file, with no change of their own. The bytes served are computed at each `open` from the store, never cached between two opens.
- **Replay** (VALIDATED rule of [ADR-0345](../decisions/0345-edit-journal-and-its-replay.md)): each group is applied in order when its base is the hash of the document before it; otherwise only if all its `test` operations pass on the document; a group refused by the document (its check by the engine reader of the format) or by the scope is refused. The outcome of the last replay of each document is kept: `PlayerPatches.getReport(ResourceKey)` gives its `ReplayResult` (applied, skipped, refused, each entry with its reason), and `getReports()` every document replayed since the game started; the game shows the skipped and refused ones to the player (decision 4).
- **Writing**: the player editor adds the groups the player made to the patch of their document at each save; a patch rewritten keeps only the groups of the last replay that applied, then the new ones, so a group skipped after a game update is dropped at the next save of its document, never before (the player sees the report first). `reset(ResourceKey)` deletes the patch of a document (its backup too): the game goes back to the shipped data at the next load (a menu "Reset my level" uses it).
- **Data only**: a patch is read by `Journal.read` (operations and pointers, no class name); an operation that the scope refuses is never applied, whatever the file says.

### The player profile of `LiveEditor` (decisions 5 and 6)

- `LiveEditor` accepts `EditProfile.PLAYER` (batch 3) through a constructor given the `PlayerPatches` instead of a store of the journal of the run; the development profile is unchanged.
- **Changes**: every post is checked by the scope at its delivery, before the document applies it; a group out of scope is refused as any refused group (the line of the controls bar shows `Not allowed`). The documents are opened from the resources of the game, which serve them patched.
- **Save**: `save()` and `closeInterface()` write the groups made since the last save to the patches of their documents (one file each); the reloaders follow every change at once, as for the development profile.
- **Interface** (on [`in-game-editor.md`](in-game-editor.md), "Interface"): the inspector shows only the `player-editable` parameters of the file shown, labelled by the strings of the game (their label key read in the `StringTable` the game gives); a file with none shows nothing and its selection is ignored. The level mode works as for the development profile, its buttons limited to the operations the game declared on the level and its place list to the listed definitions. The controls bar of a player holds undo, redo and close only (no pause, step or slowdown: the world stays paused while the interface is open, as it does for the development profile); its labels are strings of the game too, under the keys `edit.undo`, `edit.redo`, `edit.close` and `edit.refused`, which the game provides in its six languages (decision 6).
- **No session, no journal of the run**: a player editor never writes `edit/journal.json` and has no listener of a session ([ADR-0408](../decisions/0408-the-packaging-check-of-the-session-of-the-desktop-editor.md)).

### Fox Hop (decisions 7 and 8)

- **My meadow** (batch 4): a player level `levels/my-meadow.json` built from `levels/meadow.json`; the menu offers "Play my meadow", "Edit my meadow" and "Reset my meadow" (strings in the six languages). The scope: `PLACE`, `MOVE`, `REMOVE` and `VALUES` on `levels/my-meadow.json` for the definitions the in-game editor of the development build already offers (`light-crate`, `post` and the monster kind `foxhop:monster`); the value `kind` of a monster flagged `player-editable` with the label key `level.monster.kind` in the schema of `LevelKinds`. "Edit my meadow" opens the level with the player editor over it (mouse or touch by the platform, as the development build chooses); closing it saves; "Play my meadow" plays it as the shipped meadow is played. A report with groups skipped or refused shows one line per group (`edit.skipped` with its count) when the level loads.
- **Release builds**: the player editor is in every build of Fox Hop, release included (`edit-live` is linked, `edit-session` is not; the packaging check of [ADR-0408](../decisions/0408-the-packaging-check-of-the-session-of-the-desktop-editor.md) stays green). The development profile stays in development builds only.
- **Android** (batch 5): the same menu and player editor on touch, the patch in the application storage ([ADR-0192](../decisions/0192-save-data-batch-3-android-application-storage.md)); a device test places a crate with a tap, closes the editor, restarts the activity and finds the crate in the level.

## Envisaged APIs / contracts

Canonical names of [ADR-0037](../decisions/0037-package-tree-per-module-callbacks-and-canonical-names.md) where they apply; the batch proposes the final signatures under [`../conventions.md`](../conventions.md).

- `edit-live` (batch 1): `PlayerScope` (`allowFile`, `allowLevel`, `addPlayerLevel`, `close`, `check`, `isAllowed`, `getPlayerLevels`), `LevelOperation` (`PLACE`, `MOVE`, `REMOVE`, `VALUES`).
- `edit-live` (batch 2): `PlayerPatches` (created over a `SaveStore`, the shipped `Resources`, the `EditFormat`s and a closed `PlayerScope`; `getProvider()`, `getReport(key)`, `getReports()`, `hasPatch(key)`, `reset(key)`, and the package-private writing the editor uses), `PATCH_FOLDER` = `edit/player/`.
- `edit-live` (batch 3): `LiveEditor(Inbox, Resources, List<EditFormat>, PlayerPatches, StringTable, Log)` for the player profile; the interface of the player.
- `showcase` (batch 4): package-private classes of Fox Hop only.

## Batches (order)

1. **The scope of a player** (`edit-live`, decision 2). `PlayerScope` and `LevelOperation`: files, levels, player levels, the check of a group against the schema of its document (the `player-editable` parameters of a file, the shapes of the declared level operations, the values of a kind read through the schema of its registry id). Tests over the particles of the examples (one parameter flagged in a test schema) and over a level of the examples (each operation allowed and refused, a definition not listed, a cell, a layer, a value not flagged, a path made by hand). Example `PlayerScopeExample` (headless). Depends on: none. Read: this page ("The scope of a player"); ADR-0335 decisions 1 and 5; ADR-0331; `LevelEdits`, `LevelJson`, `Inspector`, `MemberPath`, `Schema`, `Parameter`, `EditDocument`; [`level-format.md`](level-format.md) ("The level file"); `LevelEditExample` to copy. Acceptance: every allowed shape accepted and every other one refused with the operation named. Model Opus, effort `high`.
2. **The patches of a player** (`edit-live`, decisions 3 and 4). `PlayerPatches`: a patch per document in the save store, the provider served first, the replay with a changed base, the scope checked when reading, the reports, the rewrite at a save, `reset`, a player level from its template. Tests: a patched particle file read by `ParticleLoader` through the provider; a level patched and read by the reader of the level format; a base changed (a `test` passing, one failing: applied, skipped, reported); a group out of scope in a file written by hand: refused, reported, never applied; the backup of the store; a player level read before any change (the template). Example `PlayerPatchExample`. Depends on: batch 1. Read: this page ("Patches and their storage"); ADR-0335 decision 5; ADR-0345; ADR-0189; `Journal`, `ReplayResult`, `SaveStore`, `Resources`, `ResourceProvider`, `StreamProvider`; `SaveStoreExample` to copy. Acceptance: the replay after a changed base applies and skips as the rule says, and a refused group never changes the data served. Model Opus, effort `high`.
3. **The player profile of the in-game editor** (`edit-live`, decisions 5 and 6). `LiveEditor` with `EditProfile.PLAYER`: posts checked by the scope, the save into the patches, the inspector limited to the `player-editable` parameters with the labels of the game's strings, the level mode limited to the declared operations and definitions, the controls bar of a player. Tests headless (`LiveEditorTest` style): a change out of scope refused, a value changed and saved, the patch read again by a new `PlayerPatches`, undo and redo, the level mode (place, move, remove of a listed object; a crate not listed left alone), the labels from a `StringTable`. Example `PlayerEditExample`. Depends on: batches 1 and 2. Read: this page ("The player profile of `LiveEditor`"); [`in-game-editor.md`](in-game-editor.md) ("Interface", "Texts"); ADR-0349, ADR-0354, ADR-0385; `LiveEditor`, `LiveInterface`, `Inspector`, `LevelMode`, `ControlsBar`; `LiveEditExample` and `LevelEditExample` to copy. Acceptance: a player changes only what the scope allows, and what they changed is there after a restart. Model Opus, effort `high`.
4. **Fox Hop: my meadow** (`showcase`, decisions 7 and 8). The player level, the three menu entries, the scope, the `player-editable` kind of a monster, the report shown, the strings in six languages; the player editor in every build. Tests: `PlayerMeadowTest` (headless: edit, place a crate, close, a new game reads the crate; a reset; a report after a changed template); the tests of Fox Hop unchanged; `package-showcase.sh fox-hop` still clean; the game looked at under `xvfb-run` with `scripts/screenshot-game.sh`. Depends on: batch 3. Read: this page ("Fox Hop"); [`../../lionengine-showcase/AGENTS.md`](../../lionengine-showcase/AGENTS.md); ADR-0392; `MenuScene`, `Option`, `LiveEditing`, `LiveLevel`, `LevelKinds`, `Level`, `Game`; the strings files of Fox Hop. Acceptance: a player's meadow survives a restart and a reset brings the shipped one back. Model Opus, effort `high`.
5. **Fox Hop: my meadow on Android, and the guide** (`android/showcase`, docs, decision 8). The menu and the player editor on touch in the standard (release) build; a device test (`PlayerDeviceTest`: tap "Edit my meadow", place a crate, close, recreate the activity, the crate is there) added to the Android job; the recipe "Letting players change a game" of [`../game-development-guide.md`](../game-development-guide.md); the Editor area of [`../engine-features.md`](../engine-features.md). Depends on: batch 4. Read: this page ("Fox Hop"); [`../android-compatibility.md`](../android-compatibility.md) ("Android verification job"); ADR-0192, ADR-0407; `ShowcaseActivityTest`, `AttachDeviceTest`. Acceptance: the device test passes on the emulator; a standard APK still holds no class of `edit-session`. Model Opus, effort `medium`.

## Lifecycle and concurrency

- `PlayerScope` is built and closed on the runtime thread before the patches and the editor; read only afterwards.
- `PlayerPatches` runs on the runtime thread with the loop, as the save store does ([ADR-0189](../decisions/0189-save-data-writable-storage-json-writer-and-save-store.md)): its provider is read where the game loads its data, its writes at a save. A patch is read whole at each load of its document and allocates at that rate only.
- The player editor posts as the development profile does (from any thread), and applies on the runtime thread between two steps.

## Units and Android/DEX compatibility

- No new unit: pointers, positions of objects in pixels of the level as in [`level-format.md`](level-format.md).
- `edit-live` is shared code at the Java 21 level with the Android constraints ([ADR-0044](../decisions/0044-java-21-shared-level-and-api-21-constraints.md)), built and run by the Android verification job; no new dependency.

## Dependencies

- No new library. `edit-live` keeps its dependencies (`edit`, `ecs`, `camera`, `graphics`, `render-api`, `ui`, `core`, `resources`, `runtime`, `level`).

## Tests

- Unit tests: `PlayerScopeTest` (batch 1), `PlayerPatchesTest` (batch 2), `PlayerEditorTest` (batch 3).
- Integration tests: the patched files read by the engine readers of their formats through the provider (batch 2); `PlayerMeadowTest` of Fox Hop (batch 4); the headless examples `PlayerScopeExample`, `PlayerPatchExample` and `PlayerEditExample` run by their tests.
- Platform tests: the device test of Fox Hop on the emulator (batch 5); the game looked at under `xvfb-run` (batch 4, a check, not a test).

## Decisions of the owner

Decisions 1, 3, 4 and 7 were taken by the owner on 2026-12-16; decisions 2, 5, 6 and 8 restate the accepted ADRs and were taken by the agent, reviewed in the pull request. The ADR of the batch named records the decision.

1. **The pages of phase E7.** A: three pages, the player editor (this page), the agents ([`editor-agents.md`](editor-agents.md)) and the distribution ([`editor-distribution.md`](editor-distribution.md)), as [`editor.md`](editor.md) planned, built on one branch and merged by one pull request. B: one pull request per page. **Decided (owner decision of 2026-12-16): A.**
2. **The scope (batch 1).** A: a `PlayerScope` built by the game, files by key and levels by key with their operations and definitions, checked when a change is made and when a patch is read. B: the `player-editable` flags only, no level operations (a player would only change values). **Taken by the agent (A), from the accepted ADRs, reviewed in the pull request and reversible.** [ADR-0335](../decisions/0335-in-game-editor-for-developers-and-players.md) decision 1 names the level operations the game declares.
3. **How the game reads a patched document (batch 2).** A: a provider placed first in the game's `Resources`, serving the patched bytes, so every reader of the engine loads them unchanged. B: the game calls the patches for each file it loads. **Decided (owner decision of 2026-12-16): A.** no reader changes, and a game cannot forget a file.
4. **A group that no longer applies (batch 2).** A: skipped and reported at each load, dropped from the patch at the next save of its document. B: dropped at once when it is skipped. C: kept forever. **Decided (owner decision of 2026-12-16): A.** the player sees what was lost before it is gone, and the patch does not grow with groups that never apply.
5. **The player front-end (batch 3).** A: the in-game editor of phase E2 with the inspector limited to the `player-editable` parameters, the level mode limited to the declared operations, and a controls bar of undo, redo and close; no new widget. B: a separate player interface. **Taken by the agent (A), from the accepted ADRs, reviewed in the pull request and reversible.** one interface ([ADR-0335](../decisions/0335-in-game-editor-for-developers-and-players.md) decision 1, option A).
6. **The labels of a player (batch 3).** A: the label keys of the parameters and four keys of the controls (`edit.undo`, `edit.redo`, `edit.close`, `edit.refused`) read in the game's `StringTable`. B: English constants as for the development profile. **Taken by the agent (A), from the accepted ADRs, reviewed in the pull request and reversible.** a player sees the game's language ([`../../AGENTS.md`](../../AGENTS.md) section 8).
7. **The showcase game (batch 4).** A: Fox Hop, a meadow of the player built from the shipped meadow. B: an engine example only. **Decided (owner decision of 2026-12-16): A.**
8. **The player editor in release builds (batches 4 and 5).** A: in every build of Fox Hop, desktop and Android, the development profile and the session staying in development builds. B: development builds only. **Taken by the agent (A), from the accepted ADRs, reviewed in the pull request and reversible.** a player profile exists for release builds ([ADR-0335](../decisions/0335-in-game-editor-for-developers-and-players.md) decision 1).

## State

Validated on 2026-12-16. Each batch records here what it delivered, with its date, ADR and the gaps it found.

## Acceptance criteria

- [ ] `REQ-EDIT-005` covered for the player profile: the scope, the patches in the writable storage, the replay after a changed base with its report, data only, off unless the game creates it (batches 1 to 4).
- [ ] API reviewed in the pull request.
- [ ] Automated tests added and passing, the device test in the Android job.
- [ ] Complete Javadoc.
- [ ] Headless examples, their rows in the sources of the API index (`docs/api-index/`) and of the traceability matrix (`docs/traceability/`), the `batch-status` block of this page and the area of `docs/engine-features.md` updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [ ] No forbidden coupling (`scripts/check-modules.py`); a release build of Fox Hop still links no session.
- [ ] Android/DEX compatibility: `edit-live` built and run by the Android verification job.

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 490
phase: E7
modules: `edit-live`; `examples`; batch 4 `showcase`; batch 5 `android/showcase`
requirements: REQ-EDIT-005, REQ-EDIT-004, REQ-EDIT-007, REQ-EDIT-002
batches: 5
done: none
remaining: 1 to 5
-->
