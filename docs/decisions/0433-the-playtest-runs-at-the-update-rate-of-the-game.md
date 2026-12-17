# ADR-0433 — The playtest runs at the update rate of the game

- Status: ACCEPTED
- Date: 2026-12-17
- Decision makers: project owner (2026-12-17: option A of every decision of [`reference-checks.md`](../features/reference-checks.md), answer "Accept all A")
- Related requirements: `REQ-EDIT-013` (amended), `REQ-DET-001`
- Open questions resolved: none
- Supersedes / superseded by: amends [ADR-0420](0420-the-playtest-scripts-and-report-of-the-editor.md) (the step of `1/60` s, the limit of `216000` steps, the members of the report); supersedes none

## Context

[ADR-0420](0420-the-playtest-scripts-and-report-of-the-editor.md) fixes a step of a playtest script at `1/60` s. A game whose loop runs at another rate (50 steps per second for a game remade from an older one) plays its scripts at its own rate, or its physics are not those of the game ([ADR-0017](0017-fixed-step-game-loop.md): the rate is a setting of the loop).

## Decision

1. **The rate**: `PlaytestGame.getUpdateRate()`, a default method returning `LoopConfig.DEFAULT_UPDATE_RATE` (60). A rate outside `[LoopConfig.MIN_UPDATE_RATE, LoopConfig.MAX_UPDATE_RATE]` refuses the run with an `IllegalArgumentException`, which the command reports as exit code `2` (the usage, input and output errors) and the agent tool as a refusal. A step of a script is one step of the game at that rate; the editor still never reads the wall clock.
2. **The limit of steps** is one hour at the rate: `3600 * rate` (180,000 at 50, 216,000 at 60). The schema, which has no game, bounds `steps` and the steps it names by `3600 * LoopConfig.MAX_UPDATE_RATE` (3,600,000), the widest; `PlaytestReader` refuses a script of a launcher with a hook whose `steps` exceeds the limit of the rate of the hook (a `DefinitionException` on `steps`, exit code `1`, nothing run). The descriptions speak of a step of the game, not of `1/60` s.
3. **The report** gains the member `rate` (steps per second, an integer), written just before `steps`; the other members and their order are unchanged. The same script, build of the game and JVM give the same report byte for byte at any rate ([ADR-0024](0024-determinism-performance-budgets-and-desktop-support.md) decision 1).
4. **A hook that declares nothing** runs at 60 steps per second as before; its report differs from before only by `"rate": 60`.
5. **The example**: `PlaytestExample.runAt50` runs `playtest/meadow-exit-50.json` on a second game, `MeadowRunner(50)`, whose run steps `1/50` s.

## Options considered

- **A `rate` member in the script.** Rejected: the rate is a property of the game, which the script cannot choose; a script and a game that disagree would silently test another physics.
- **A schema per rate.** Rejected: the schema is static and exported by the command `schema` without a game; the reader applies the exact limit when it has the hook.

## Consequences

- **Positive consequences:** a script of a game at 50 steps per second counts its steps in the game's own steps, and the report tells at which rate it was played.
- **Costs / constraints:** the exported schema allows `steps` up to 3,600,000 though a game at 60 steps per second stops at 216,000: the reader reports the exact limit.
- **Impact on modules and APIs:** `editor`: `PlaytestGame.getUpdateRate()` (a default method, no change for an existing hook), `PlaytestResult` gains `rate`, `PlaytestSchema.getMaxSteps`; `examples`: `MeadowRunner(int)`, `PlaytestExample.runAt50`.
- **Impact on tests and documentation (including Android/DEX compatibility):** `PlaytestCommandTest.testUpdateRate` (a hook at 50 run twice with the same report, `rate` 50, the limit `180000` accepted and `180001` refused, a hook at 60 accepting `180001`, the rates `0`, `-1` and `1001` refused) and `PlaytestExampleTest.testRate50`; desktop only, no Android impact.

## Validation

Batch 1 of [`reference-checks.md`](../features/reference-checks.md).
