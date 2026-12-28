# ADR-0560 — A run recorded into a file and played again

- Status: ACCEPTED
- Date: 2026-12-28
- Decision makers: owner (the point to add, 2026-12-28) and agent (its shape, left to the review of the pull request)
- Related requirements: added: `REQ-DET-004`; kept: `REQ-DET-001`, `REQ-DET-002`
- Open questions resolved: none
- Supersedes / superseded by: completes [ADR-0099](0099-input-focus-loss-hot-plug-players-and-recording.md), whose `ActionFrame` holds one step

## Context

The loop is fixed-step, the random source of a world is seeded and an `ActionFrame` holds the actions of a step. A game that wants a replay still writes the rest itself: the start of the run, the commands that are not actions, a file, its checks, and a way to know that a run played again is not the one recorded.

## Decision

1. **A package `input.replay` of `input-api`** holds the recorder, the file and the playback. It records inputs, not states: `ReplayInfo` (the game, its version, a setup text, the seed, the step, the players, the actions), then per step the frames that changed, the commands as bytes of the game, and a hash when the game gives one.
2. **`StateHash` in `core`** mixes the values a game gives it into 64 bits, a `double` by its bits. The game chooses the values: the engine does not know which ones matter. `ReplayPlayback.check` keeps the first step that differs.
3. **A file is bytes**: `Replay.encode` and `decode`, a version and a CRC32, big-endian, analog values exact. The game stores them. A damaged file is refused when it is read, so that a playback never fails.
4. **The version of the rules is the game's**: a run recorded with other rules is another run, and no tool can tell it but the game.

## Options considered

### Snapshots of the world in the file

They would allow a seek, and a replay after a change of the rules. They need a codec for every trait of every game, and megabytes for a run that takes some kilobytes.

### In `multiplayer`

It would hold the lockstep and the replay together, but a game for one player would take the network to record a run.

### JSON, as the files of the engine

A replay is written by a program and read by a program, and an hour at 60 steps per second has 216,000 steps.

## Consequences

- Positive consequences: a run is a test, a bug report, a ghost or an attract mode, in a small file.
- Costs / constraints: the simulation of the game must be deterministic; the same bits are not promised between the JVM and Android. No seek but from the start.
- Impact on modules and APIs: `core` (`StateHash`), `input-api` (a sub-package). No dependency.
- Impact on tests and documentation (including Android/DEX compatibility): [`features/replay.md`](../features/replay.md); APIs of Android 26 only.

## Validation

`StateHashTest`, `ReplayTest`, `ReplayExampleTest`.
