# ADR-0422 — Fox Hop's playtest hook and the scripts of its meadow

- Status: ACCEPTED
- Date: 2026-12-16
- Decision makers: agent (decision 6 of [`playtest-bots.md`](../features/playtest-bots.md), taken by the owner on 2026-12-16, and the details below that the page leaves to its batch 3), reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-013`, `REQ-EDIT-012`
- Open questions resolved: none
- Supersedes / superseded by: applies [ADR-0420](0420-the-playtest-scripts-and-report-of-the-editor.md) and [ADR-0421](0421-the-playtest-tools-of-the-agent-server.md) to the showcase game Fox Hop

## Context

[`playtest-bots.md`](../features/playtest-bots.md) batch 3 gives Fox Hop a playtest hook through its editor launcher `FoxHopEditor`, the probes of its meadow, and two scripts in its data: one reaching the den, one checking the first gap within reach of the jump. The game module `showcase` does not depend on `editor` (only `showcase-editor` does), its play scene, controls and rules are package-private in `meadow`, and the meadow reads its files from two folders: its own and the folder `common` shared by the games of the showcase (`PackagedResources`).

## Decision

1. **The entry of the game**: `ScriptedPlay`, a public class of the package `meadow` (the game's code, not an engine API, no `@since`): `start(platform, renderer, resources, level, log)` builds the game over the platform of the run and its play scene as the game enters it after its menu (`PlayScene.enter`, the lives and health of the default settings), `step(ActionFrame)` gives the frame to the input of the game (`MenuInput.advance`, through `Controls.advance`) and updates the scene once by `STEP_TIME` (`1/60` s); its values are read by getters, `hasEvent(name)` for the events of `EVENTS`, `draw()` renders the scene and presents it, `close()` releases the game. The hook itself, `FoxHopPlaytest`, is package-private in `showcase-editor` and registered by `FoxHopEditor.register` with `registry.setPlaytest`.
2. **The files of a run**: the level and every file the game reads are read through the resources of the context first (the project as edited, ADR-0421), then the folder `common` of the showcase from the class path, as the game reads them; nothing is written.
3. **The level**: the meadow plays its one level, `levels/meadow.json`; a script naming another level is refused by the hook (`IllegalArgumentException`, exit `2` of the command, an error of the tool).
4. **The seed**: the rules of the meadow draw no random number, and its dust and sparkles have fixed seeds and are drawn only; the seed of a script changes nothing, and the scripts of the meadow give none.
5. **The probes**: `x`, `y` (the center of the fox, meters from the left and the bottom of the level), `grounded`, `state` (`READY`, `PLAYING`, `DYING`, `CLEARED`, `OVER`), `lives`, `health`, `coins`, `score`, `time` (seconds), the events `jump`, `coin`, `stomp`, `hurt`, `bump`, `heart`, `life`, `die`, `clear`, `over`, `splash`, and `ended` (the state `CLEARED` or `OVER`). The event of the start of a life (`Stage.EVENT_START`) is not a probe: the page does not list it.
6. **The scripts**: in `playtests/` of the data of Fox Hop, with a `provenance.json`; their input steps were taken once from a bot over the play scene of the game (the one of `LevelTest.testFeasible`, jumping over the monsters too) and written by hand as JSON. `meadow-den.json` holds `runRight` from step `0`, the jumps and the brakes of the bot, and expects `state` `CLEARED` by step `2400` (the den is reached at step `2113`, the run stops there), with the picture of step `2100`. `meadow-gap.json` runs right, jumps over the first hedgehog, and makes a short hop over the first gap (columns 36 and 37): `jump` held from step `340` to `349`; it expects `lives` equal to `3` always and `x` at least `39.0` at step `420`. The hop clears a gap of two tiles and not one of three: on the meadow with the gap one tile wider the fox falls into the water and the script fails at step `388`, where `die` happens.

## Options considered

- **The hook in the game module.** Rejected: the game would depend on `editor` (`playtest-bots.md`, "Dependencies").
- **Scripts with the full jump of the bot over the gap.** Rejected: its jump also clears a gap of three tiles, so a gap made one tile wider would not fail; the short hop of the gap script is the jump the gap is designed for.
- **Read the common files from the project only.** Rejected: the data folder of the meadow does not hold them, and `FoxHopEditor playtest playtests/meadow-den.json <data>` names one folder.

## Consequences

- **Positive consequences:** an agent changes the meadow through the agent server and sees whether the fox still reaches the den, with the step and the values where it does not.
- **Costs / constraints:** the steps of a script follow the rules of the meadow; a change of the rules or of the level that moves the fox makes the den script fail and its steps are taken again.
- **Impact on modules and APIs:** `showcase`: `ScriptedPlay` (public, game code), `MenuInput.advance` (public, the input of the games), `Controls.advance` (package-private); `showcase-editor`: `FoxHopPlaytest`, the registration in `FoxHopEditor`. No engine API.
- **Impact on tests and documentation (including Android/DEX compatibility):** `ScriptedPlayTest` of `showcase`, `FoxHopPlaytestTest` of `showcase-editor` (the den reached, the gap within reach, the wider gap failing at its step, the report the same twice, the scripts checked by `validate`); [`../engine-features.md`](../engine-features.md), Editor; [`../game-development-guide.md`](../game-development-guide.md), "Recipe: extending the editor for a game". `ScriptedPlay` is in the shared code of the game but called only by the desktop editor; it uses no API beyond those of the game (no Android impact).

## Validation

Batch 3 of [`playtest-bots.md`](../features/playtest-bots.md).
