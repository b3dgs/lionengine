# Replay: record a run and play it again

The inputs of a run are written to a small file; played again from the same start, they give the same run: a ghost, an attract mode, a match to watch, a bug to reproduce, a test.

- State: Available
- Modules: `input-api` (`com.b3dgs.lionengine.input.replay`), `core` (`StateHash`)
- Requirements: `REQ-DET-004`, `REQ-DET-001`, `REQ-DET-002`
- Decision records (the reasons, opened by number): ADR-0560, ADR-0024, ADR-0099

## What it does

- Records per step the actions of each player and the commands that are not actions, with what the run started from.
- Writes them as bytes the game saves as it likes, and reads them back, refusing a damaged file.
- Plays them step by step in place of the devices, and tells the first step where the state is not the recorded one.

## Rules

### What the game does

- The simulation is fixed-step and deterministic: a `World` updated with the constant step of the loop, its random draws from the source of the world, seeded (`REQ-DET-001`). What a run reads beside its inputs (a wall clock, the language, an order of a hash map) breaks its replay.
- `ReplayInfo(game, version, setup, seed, stepSeconds, players, actions)` holds what a run starts from: `setup` is a text of the game (the level, the characters). A playback is started by the game from these values. The game compares `game` and `version` with its own: another version of the rules gives another run.
- Recording, at each step: the inputs advance, `capture(player, state)` for each player, `addCommand(player, bytes, offset, length)` for what is not an action (a unit sent to a place, the pointer where it matters, a text typed), the world updates, then `endStep()`, or `endStep(hash)`.
- Playing, at each step while `hasNext()`: `next()`, `advance(player, state)` in place of `InputState.advance()`, the commands in their order, the world, then `check(hash)`. Several steps per update go faster; to go back is to start again.

### The hash of a state

- `StateHash` mixes the values the game gives it, in order, into 64 bits: a `double` by its bits, so that the least difference counts. The game chooses the values: the positions, the lives, the state of the random source.
- `check(hash)` compares only at the steps recorded with a hash; `getDivergence()` keeps the first step that differed.
- The same bits are not promised between the JVM and Android (`REQ-DET-002`): a run recorded on one is checked on the other by its hashes, not assumed.

### Limits

- 64 players (`ReplayInfo.MAX_PLAYERS`), 65,536 bytes per command, 15 MiB of steps (`ReplayRecorder.MAX_BYTES`), hours of play. A recorder that is full leaves the later steps out, and `isFull()` tells it.

## API

Signatures: [`lionengine-input-api.txt`](../agent-pack/api/lionengine-input-api.txt), [`lionengine-core.txt`](../agent-pack/api/lionengine-core.txt).

| Types | Example |
|---|---|
| `ReplayInfo`, `ReplayRecorder`, `Replay`, `ReplayPlayback`, `StateHash` | `ReplayExample` |

In the showcase, Windfall Ridge keeps the last match that ended, its hash at each step, and shows it again from its menu, faster or paused.

## Files and formats

`Replay.encode()` gives the bytes, `Replay.decode(bytes)` reads them; the game stores them, in its `SaveStore` for instance. The format, documented byte by byte by `ReplayFormat`: the letters `LERP`, a version, the values of `ReplayInfo`, the steps, a CRC32. Only what changed since the step before is written, and a row of steps without change is a count. A wrong start, another version, a wrong checksum, a value out of its range or a length beyond the file is refused with an `IllegalArgumentException`.

## Lifecycle and threads

One thread at a time, usually the runtime thread. Recording allocates only when the array of the steps doubles; playing a step without command allocates nothing.

## Platforms

Shared code, the same on every platform.

## Editor impact

None: the file of a replay is binary, written by a game, and no schema or view reads it.

## Tests

- `StateHashTest`: the order, the bits, the values of reference.
- `ReplayTest`: a run recorded, written, read and played gives the same states; the first step that differs; the limits; the damaged files; no allocation.
- `ReplayExampleTest`, in `examples`.

## Not done

- No seek: going back starts again from the beginning, and no state of the world is kept on the way.
- No recording of a session of `multiplayer` as its server sees it; a match in lockstep is recorded ([`lockstep.md`](lockstep.md)).

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 191
-->
