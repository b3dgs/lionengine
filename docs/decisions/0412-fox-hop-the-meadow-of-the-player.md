# ADR-0412 — Fox Hop: the meadow of the player

- Status: ACCEPTED
- Date: 2026-12-16
- Decision makers: project owner (2026-12-16: decision 7 of [`player-editor.md`](../features/player-editor.md), option A: Fox Hop, a meadow of the player built from the shipped meadow; decision 8 taken by the agent from the accepted ADRs, option A: the player editor in every build); agent for the names and the details below that the page leaves to its batch 4, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-005`, `REQ-EDIT-004`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

Batches 1 to 3 of [`player-editor.md`](../features/player-editor.md) give the scope of a player ([ADR-0409](0409-the-scope-of-a-player.md)), the patches ([ADR-0410](0410-the-patches-of-a-player.md)) and the player profile of the in-game editor ([ADR-0411](0411-the-player-profile-of-the-in-game-editor.md)). Batch 4 lets the players of Fox Hop change a meadow of their own.

## Decision

1. **The level of the player**: `levels/my-meadow.json`, a level of the player built from `levels/meadow.json`, its patch in the writable storage of the game (`edit/player/levels/my-meadow.json`), never in the files of the game. The scope allows `PLACE`, `MOVE`, `REMOVE` and `VALUES` on it for the definitions the in-game editor of the development build offers (a monster of each kind, `foxhop:monster`, and the files `levels/post.json` and `levels/light-crate.json`); the value `kind` of a monster is `player-editable`, labelled `level.monster.kind`.
2. **The menu**: the main page holds, after `OPTIONS`, "Play my meadow", "Edit my meadow" and "Reset my meadow" (`option.my_play`, `option.my_edit`, `option.my_reset`), dimmed while the game has no writable storage; `OPTIONS` keeps its row, so that the keys, the taps and the tests that reach it are unchanged.
3. **Playing**: the play scene gives the level of the game the meadow of its mode before it starts the stage (`MyMeadow.prepare`): the meadow of the player read with the level reader through the provider of the patches, followed as the in-game editor follows a changed level (`Level.follow`), or the shipped meadow. The cells never change, so no tile map is built during play. The development editor runs with the shipped meadow only.
4. **Editing**: "Edit my meadow" starts the play scene with the player editor (`PlayerEditing`), whose interface opens at once over the paused meadow; it lists every monster and rigid body of the level under its key, and offers the definitions to place, labelled by the strings `edit.object.<name>` of the game. Its close button or the back key goes back to the menu, and closing the editor with the scene saves the patch. The pointer is the mouse, or a finger once the game plays by touch.
5. **The report**: the groups of the patch that the last load skipped or refused are counted (`MyMeadow.getLost`) and shown under the ready message by the plural string `edit.skipped`; they are dropped at the next save of the editor.
6. **Builds**: the player editor is in every build of Fox Hop, release and packaged ones included; `edit-live` is linked and `edit-session` is not, so the packaging check of [ADR-0408](0408-the-packaging-check-of-the-session-of-the-desktop-editor.md) stays green.
7. **Strings**: the three entries, the controls of the editor, the definitions, the label of the kind and the report, in the six languages of the game.

## Options considered

- **The three entries above `OPTIONS`.** Rejected: every test, tap and key sequence reaching `OPTIONS` would move.
- **A tile map built for the meadow of the player.** Rejected: the cells cannot change in the scope, and a map built during play would be on another thread than the image cache (the showcase notes).
- **The report as one line per group.** Rejected for a count: the player cannot act on a group, only learn that some changes were lost.

## Consequences

- **Positive consequences:** a player of a release build changes their meadow and finds it after a restart; the shipped meadow and the files of the game never change; a reset brings the shipped meadow back.
- **Costs / constraints:** the kind of a monster is not shown by the level mode of a player (no in-game edit of `VALUES`, [ADR-0411](0411-the-player-profile-of-the-in-game-editor.md)); the patch is stored under `edit/player/` of the storage the showcase games share; the game reads its files for the patches through a read-only adapter of its resources (`ShippedFiles`), since `Resources` does not give its providers.
- **Impact on modules and APIs:** `showcase` only: `MyMeadow`, `PlayerEditing`, `ShippedFiles`, `SoundEvents` (the sounds moved out of `Game`), `LiveLevel` for any level key; no engine API changes.
- **Impact on tests and documentation (including Android/DEX compatibility):** `PlayerMeadowTest` (4 tests); the menu panel of `RasterTest` three rows higher; the other tests of Fox Hop unchanged; the Android menu and editor follow in batch 5.

## Validation

Accepted with the page by the owner on 2026-12-16. Batch 4 of [`player-editor.md`](../features/player-editor.md).
