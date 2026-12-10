# ADR-0335 — In-game editor: live editing in development builds, player changes in user storage

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: project owner (choices of 2026-12-10: live editing wished on Android too, with a simplified touch front-end; changes made on a phone stay in user storage, for players, not developers; only the desktop editor updates the project); agent, for the design, reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-DEF-002`, `REQ-RT-007`, the save data requirements (`REQ-SAVE-*`)
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

The owner wants to change elements of a running game: objects, the background. A finger on a phone cannot do the work of a mouse and a keyboard, and nobody edits a level for hours on a phone. Two users result:
- a developer tuning a running game;
- a player customizing a game that allows it.

The runtime thread owns the game state, and other threads post messages to its inbox ([ADR-0018](0018-runtime-thread-events-and-cache-thread-safety.md), [ADR-0040](0040-thread-hand-off-contracts-in-core-and-loop-wiring.md)).

## Decision

1. **One in-game editor, two profiles,** in the shared module `edit-live` ([ADR-0330](0330-engine-editor-scope-and-organization.md)):
   - **Development profile:**
     - **What it does:** in a development build, on the desktop or a device, the developer selects any object, inspects and changes any parameter, pauses, steps, changes the time scale, places and removes objects, undoes.
     - **What it writes:** nothing in the project. Its changes are kept as a journal ([ADR-0332](0332-edit-documents-operations-and-journal.md)) that the desktop editor attached to the game can apply to the project files.
   - **Player profile:**
     - **What it does:** in a release build, a player changes what the game allows: the parameters a schema flags `player-editable` ([ADR-0331](0331-parameter-schemas-of-definition-factories.md)), and the level operations the game declares (for example place, move and remove objects of a given list).
     - **What it writes:** its changes go to user storage only, never to the game's assets or the project.
2. **Changes are applied between two steps.** An operation reaches the game through the inbox and is applied at the start of a turn, never during a step. The objects concerned are updated by a live reloader for each format: particles, sprite sheets, object definitions (applied to the living objects built from them), levels (their objects rebuilt). A game registers the reloaders of its own formats.
3. **Front-ends sized to the device.** The interface is drawn with the engine's `ui` module, so it runs on every platform:
   - **with a mouse:** a panel inspector;
   - **on touch:**
     - tap to select, drag to move, pinch to zoom the camera;
     - sliders and steppers built from the range and step of each parameter;
     - only the `basic` parameters, or only the `player-editable` ones for a player.
4. **The desktop editor attaches to a running game, in development builds only:**
   - through a session of the `network` transports: loopback, or UDP over Wi-Fi, or USB through `adb forward`;
   - the session is off unless the game enables it, and asks for a pairing code shown by the game;
   - it is absent from release builds: the release build of a game does not link the session, and a check of the packaging fails if it does.
5. **Player changes are patches over the shipped data.**
   - **Storage:** a player's changes are an operation journal kept in the writable storage of the platform ([ADR-0189](0189-save-data-writable-storage-json-writer-and-save-store.md), [ADR-0192](0192-save-data-batch-3-android-application-storage.md)), one file per changed document or per player level.
   - **Loading:** when the game loads a document, it applies the patch over the shipped data.
   - **After a game update:** each group records the hash of the document it was made on. When a game update changed that document, the groups whose `test` operations pass are applied, and the others are skipped and reported to the game.
   - **Safety:** a patch is data only. It names registry ids, never classes ([ADR-0020](0020-no-reflection-factory-registry-and-capability-lookup.md)), and only the parameters and operations the game allows are accepted when it is read.
6. **The game decides.** The in-game editor is off unless the game creates it. The game also chooses the profile, the scope a player may change and the key or gesture that opens it.

## Options considered

### A: one editor with two profiles, changes as operations (chosen)

One implementation for the desktop and the phone, a developer and a player; changes kept safe and reversible. Cost: the scope rules of the player profile.

### B: a separate Android editor application

A full touch editor. Rejected: duplicated work, and nobody edits a level for hours on a phone (owner).

### C: development builds only, no player editing

Simpler. Rejected: the owner wants player customization on the phone.

### D: phone changes written back to the project

Rejected by the owner: only the desktop editor updates the project tree.

## Consequences

- **Positive consequences:**
  - live tuning of a running game on the desktop and on a device;
  - player customization without a second application;
  - safe patches that survive game updates where they still apply.
- **Costs / constraints:**
  - a live reloader per format;
  - a scope model for the player profile;
  - a pairing and the exclusion of the session from release builds.
- **Impact on modules and APIs:**
  - new module `edit-live`, which depends on `network` ([ADR-0330](0330-engine-editor-scope-and-organization.md) decision 7);
  - `ui` may need widgets for touch editing (a slider, a stepper), raised as engine changes of `ui`.
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - headless tests of the application between steps, of each reloader, of the scope of the player profile and of the replay of a patch after a changed base;
  - a showcase game with the in-game editor;
  - shared code at the Java 21 level, verified by the Android job.

## Validation

Accepted by the owner on 2026-12-10 (answers 2ok 3ok 7ok 8ok 9ok to the packet of PR #1317, after the choices of 2026-12-08 and 2026-12-10). Points left to the batches:
- the format of the session messages;
- the pairing details;
- the list of widgets `ui` lacks.
