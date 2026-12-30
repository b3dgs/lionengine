# Lockstep: a match where every machine runs the same world

The network carries what the players do, never the state of the world: every machine runs the same steps with the same inputs. A thousand units cost no more than ten. It is a choice beside the server-authoritative model of [`multiplayer.md`](multiplayer.md), for a strategy or a fighting game whose simulation is deterministic.

- State: Available
- Modules: `multiplayer` (`com.b3dgs.lionengine.multiplayer.lockstep`)
- Requirements: `REQ-MP-016`, `REQ-MP-017`, `REQ-DET-001`, `REQ-DET-002`
- Decision records (the reasons, opened by number): ADR-0562, ADR-0038, ADR-0560, ADR-0621

## What it does

- A `LockstepServer` gathers the inputs of a step from every player and sends them all to each one; it runs no world.
- A `LockstepClient` sends the inputs of its player and gives the steps, in order, the same on every machine.
- The hashes of the worlds are compared, and the first step where two machines differ is told.
- A match is recorded and played again without network ([`replay.md`](replay.md)).

## Rules

### Which model to take

| | Server-authoritative (`multiplayer`) | Lockstep |
|---|---|---|
| Sent | what changed of the objects | the inputs |
| Machines of different kinds | yes | only if their worlds stay the same, bit for bit (`REQ-DET-002`) |
| Join a match under way | yes | no |
| A slow player | delays itself | delays everyone |
| What a cheater can see | what the server sends it | the whole world |
| The answer to a key | at once, by the prediction | after the input delay |

### The match

- Both sides make one `LockstepConfig(actions)` and give their session its `configure(config, gameTypes...)`.
- `LockstepServer.start(seed, setup)` starts a match with the players of the session. `LockstepMatch` holds its number, its seed, its setup, a text of the game of 4,096 characters at most, and its players: the place of a player in this list is its slot. A client builds its world when `getMatch()` changes. A player who comes later waits for the next match.
- At each step of its loop a client calls `NetworkClient.update()`, then `advance(input)`. `true` gives a step: the world reads `getInput(slot)` and the commands, updates, and may give its hash with `endStep(hash)`. `false` means that the inputs of a player are on their way: the world does not move, and `isWaitingFor(slot)` tells who is late. What is pressed meanwhile is kept.
- The input of a player applies after the input delay, 4 steps by default (`withInputDelay`, 32 at most), on its own machine too. It covers the round trip: a shorter one answers sooner and waits more often. It is the same for the whole match.
- `addCommand(bytes)` sends what is not an action, 510 bytes at most; the commands of a step are applied on every machine in the same order. A command comes from the network: the game checks it, the same way on every machine.
- The analog values are those of an input frame, 16 bits (`InputFrame`): a machine reads its own input back from the match, never from its devices.
- A player who leaves is out at the same step everywhere (`isPresent(slot)`). One who stays silent holds the match until the timeout of the session; the game may kick it before.

### Divergence

- The world reads nothing but the match: not the input of the machine, its clock, its language nor the order of a hash map.
- `endStep(hash)` with a `StateHash`, at each step or every few steps: the server compares those of every machine, and `getDivergence()` tells the first step that differs, on the server and on the clients. The match has no meaning any more: the game ends it. The recordings of both machines show the step.

### On the wire

- The inputs and the steps go unreliably, each message repeating what was not acknowledged: a loss costs no wait of a retransmission. The start of a match is reliable.

## API

Signatures: [`lionengine-multiplayer.txt`](../agent-pack/api/lionengine-multiplayer.txt).

| Types | Example |
|---|---|
| `LockstepConfig`, `LockstepServer`, `LockstepClient`, `LockstepMatch` | `LockstepExample` |

In the showcase, two machines of a local network play Windfall Ridge in lockstep: the host waits in a room that the guest finds, each sends the commands of its crew over an encrypted session, and the hash of the match is compared at every step.

## Files and formats

No file; the layouts are documented byte by byte by `ClientMessage`, `ServerMessage`, `StepBlock` and `MatchCodec`.

## Lifecycle and threads

Runtime thread only. A server may serve several matches in a row on one session. `close()` stops listening; the game closes the session. A step allocates nothing but its commands.

## Platforms

The same code on the desktop and on Android. Two machines of different kinds agree only as far as their worlds give the same bits; the hashes tell it.

## Editor impact

None: no file format, no parameter schema and no view.

## Tests

- `LockstepTest`: three machines on bad networks, on fixed seeds, run the same world and lose no press; the input delay; the commands; a machine that does not answer, leaves or comes during a match; two worlds that differ, found at their first step; the recording of a match; the configurations; no allocation.
- `LockstepMessagesTest`: each layout, and the messages that are cut, too long or inconsistent.
- `LockstepExampleTest`, in `examples`.

## Not done

- No rollback: a step waits for the inputs of everyone, and the input delay hides the round trip (ADR-0562).
- No join of a match under way, no return after a loss of connection, no input delay that follows the connection.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 241
-->
