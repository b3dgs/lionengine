# Multiplayer: replication, prediction and interpolation

The same game played on several machines with the server as the only reference: the clients receive the values of the objects many times per second, the objects of the local player answer at once, the others move smoothly, and no machine stays out of sync. One model serves platform games, shooters and strategy games.

- State: Available
- Modules: `multiplayer`, `traits` (the exclusion of the proxies)
- Requirements: `REQ-MP-002`, `REQ-MP-004` to `REQ-MP-015`, `REQ-MP-018`, `REQ-MP-019`, `REQ-STD-011`, `REQ-DET-001`, `REQ-DET-002`
- Decision records (the reasons, opened by number): ADR-0024, ADR-0035, ADR-0038, ADR-0039, ADR-0113, ADR-0115, ADR-0117, ADR-0118, ADR-0123, ADR-0125, ADR-0128, ADR-0130, ADR-0257, ADR-0466, ADR-0474, ADR-0485, ADR-0520, ADR-0563, ADR-0621

## What it does

- A `ServerWorld` runs the world and sends snapshots of its replicated objects; a `ClientWorld` applies them, interpolates the objects of the others and predicts those of its player.
- The systems of a game read an `InputState` per player with the same code on the server, on a client and in a local game.
- A shot is judged by what the shooter saw, without moving the world.
- A `Host` plays and serves in one process; a dedicated server is a `ServerWorld` on the headless platform.
- Transport, joining, players, chat and game messages are in [`network.md`](network.md); a match where every machine runs the world is in [`lockstep.md`](lockstep.md).

## Rules

```mermaid
sequenceDiagram
  participant C as Client (ahead of the server)
  participant S as Server (the reference)
  C->>C: tick 53: sample input, predict own avatar
  C->>S: input frames 50..53 (unacknowledged ones repeated)
  S->>S: tick 51: apply each player's frame 51, run the world
  S-->>C: snapshot of tick 51 (changes since the client's baseline)
  C->>C: proxies: shown at tick 45 (0.1 s behind), interpolated between snapshots 45 and 48
  C->>C: own avatar: compare with its prediction of tick 51; if different, replay 52 and 53
```

### Authority and convergence

- Only the server creates and removes replicated objects and decides the outcomes. A client sends an input frame per tick, and commands: game messages of the delivery `RELIABLE`, whose listeners run at the start of the server update, where `getTick()` is the tick they apply to.
- Whatever the loss, the duplication, the order or the delay, once a client has applied the snapshot of the tick `T`, the replicated traits of its proxies hold the values of the server at `T` exactly, before the interpolation, with codecs that are exact.

### Schema

- `ReplicationSchemaBuilder` registers, in the same order on both sides:
  - the replicated traits, a `ReplicatedTrait` each: a registry id, the trait type and its `TraitCodec`; at most 64;
  - the types of objects, a registry id and a `ReplicatedTypeFactory`, which adds what its side needs (sprites on a client, the mind of a unit on the server), on a client before the traits of the snapshot are written; predicted or not;
  - the actions of the input, at most 64 digital and 16 analog.
- `hash()` covers these registrations. `configure(config, gameTypes...)` puts it into the `ServerConfig` or the `ClientConfig` and registers the two message types of the module before those of the game; a world refuses a session without them.
- A `TraitCodec` is stateless and writes the same bytes for the same values. It refuses a value with `NetReader.fail()`, and its `read` changes the instance given only. `interpolate` returns `false` by default: the older value is shown.

### Server

- `ServerWorld.update(stepSeconds)`, once per step in place of `world.update`: the session, the inputs of the players, the world, the snapshots when the tick is a multiple of the interval, then the next tick. A step more than 1 % away from the rate of the configuration is refused: the clients are told that rate.
- `create(typeId, ownerId)` makes a replicated object with its factory; `replicate(objectId, typeId, ownerId)` marks one the game made. A network id counts from `1` and is never reused in a world; the owner `0` is the server.
- A snapshot is sent every 3 ticks by default (`ServerConfig.withSnapshotInterval`, `[1, 60]`), per player. It holds the epoch, the newest input frame taken, the lead of the inputs, the tick, and per object its id, type, owner and traits.
- It is a difference from the last snapshot the player acknowledged: an object or a trait with the same bytes is left out, a missing object is listed as removed. Without a baseline among the last 64 snapshots, it is complete.
- `setRelevanceFilter`: `isRelevant(playerId, objectId)`, asked for each player and object at each snapshot; everything is relevant by default. An object that stops being relevant is removed from this client, and made again when it is relevant again.
- A snapshot larger than 64 fragments (`setMaxSnapshotFragments`, `[1, 255]`) is not sent: `getOversizedSnapshots()` counts it and the `OversizedSnapshotListener` hears it once every player is served, so it may kick.

### Client

- `ClientWorld.update(stepSeconds)`, once per step: the session; the newest snapshot; one world tick, or zero or two while it aligns; then the proxies are set to the values to show.
- Applying a snapshot flushes the pending changes of the game, creates and removes the objects, then writes every replicated trait. An object whose type changed is removed and made again. A `Replicated` trait tells the network id, the type and the owner. `findObject(networkId)` finds an object.
- Every object that is not predicted carries `NetProxy`. The systems of a client exclude `getProxies()`: the standard systems take it as an excluded storage (`REQ-STD-011`), and those of the game do the same.
- A game that adds or removes `Replicated` or `NetProxy`, removes a replicated object or one of its replicated traits on a client fails at the flush with an `IllegalStateException`. The traits and objects of the client alone are free.
- An invalid snapshot is dropped before the world changes, and the client leaves with `PROTOCOL_ERROR`, its world kept. A value that its codec refuses, or does not read whole, makes the snapshot invalid too, with a warning in the log that names the trait: each trait is read once outside the world before it is written. So does a tick above `Integer.MAX_VALUE - 2^20`, which leaves room for the client tick ahead of it.

### Interpolation

- The tick shown is the newest snapshot applied, plus the updates since, less the delay: 2 snapshot intervals by default, 0.1 s at the defaults, `setInterpolationDelay` in `[0, 1]` s. It never goes back and stays within the 32 newest snapshots.
- A trait is read from the snapshot at or before this tick, then interpolated toward the next one when both hold it. A trait the older one lacks takes the value of the first later one that holds it. Without a newer snapshot, the last values are held. A delay of `0` shows the newest snapshot exactly.
- An object removed leaves at once, a new one is there at once.
- The systems of the update that applies a snapshot see its values; those of the other updates, and the rendering, see the values shown.

### Inputs

- An `InputFrame` holds per tick 3 bits per digital action (down, pressed, released) and 16 bits per analog value, `round(value * 32767)`. The client plays the frame as decoded, never the raw values.
- `setInputSource(state)` takes the `InputState` of the devices, whose bindings must declare every action of the schema; the game advances it. The systems read `getInput()`.
- Each update sends the frames that no snapshot has acknowledged, up to the 32 newest, each with the view of the player ([lag compensation](#lag-compensation)).
- The server keeps 64 ticks per player and applies the frame `T` at the tick `T`; the systems read `inputOf(playerId)`. A missing frame repeats the held states and values without edges. The edges of a late one join the next frame applied, so no press is lost. A frame 64 ticks ahead or more is dropped and counted (`getDroppedFrames()`).
- When a player leaves, its inputs are released at that tick and readable until the next update.

### Alignment of the ticks

- Each snapshot carries the lead of the inputs: the smallest margin, in ticks, with which the frames of this player arrived. The client aims at 2 ticks (`setTargetInputLead`, `[0, 10]`).
- A lead below 1 makes the next update run two ticks, the extra one first, with the held states and no edge; a lead above the target plus 3 makes it run none: the world does not advance, and the edges of the input go to the next frame. At most one such update in 10.
- The client tick starts once a round trip is measured, and jumps when it is more than 60 ticks away, at the tick of the snapshot, plus one, plus the round trip rounded up, plus the target. A jump clears the prediction history, and the leads of the next round trip plus two snapshot intervals are ignored.
- `hasStepRateMismatch()`, with one warning in the log per connection, tells a client whose loop runs more than 1 % away from the step rate of its server.

### Prediction

- An object of a predicted type owned by the local player has no `NetProxy`: the systems of the client simulate it with `getInput()`. The marker follows a change of owner.
- The client keeps 64 ticks of frames and of the encoded state of these objects. At the snapshot of a tick it holds, equal bytes change nothing. The predicted objects are compared together: one difference writes the state of the server into all of them, then replay every later tick with its frame; `isReplaying()` is then `true`, and the systems of a game skip their sounds and effects.
- For a tick that is not kept, the state of the server is written without a replay.
- `getStats()` gives `ClientWorldStats`: corrections, snaps, lead, updates of two ticks and of none, jumps, snapshots dropped for lack of a baseline, snapshots of another epoch.

### Lag compensation

- A client shows the proxies in the past, and its inputs reach the server later still. Each input frame carries the view delay: its tick less the tick shown (`getPresentationTick()`) when the player made it.
- `ServerWorld.getViewTick(playerId)` gives, during a tick, the tick the player saw at the input applied. A missing frame keeps the delay of the previous one. A tick that receives the edges of late frames takes the view of the newest of them, the moment of the press.
- `createViewReader(trait)` gives a `PlayerViewReader`, created once with the system that uses it. `read(playerId, objectId, out)` writes into `out`, an instance of the game, the value the trait had on the screen of the player: read from the 64 captures kept for the differences, and interpolated by the codec as the client does. The world does not move.
- `false` means that the present value is the one to use: an object the player predicts, a view unknown, an object that is not replicated.
- The view is at most `setMaxRewind(seconds)` old, 0.5 s by default, `[0, 1]`, and within the captures; `0` turns the compensation off. A client that lies about its view gains no more than this. A longer rewind lets a target be hit longer after it took cover.
- The candidates are chosen by the game: a grid or a tree of the present holds the present positions, and is searched with a margin of the distance a target covers during the longest rewind.

In the showcase, the host of Bog and Bone reads where a distant player saw the unit it attacks, when this unit has left the sight of its side meanwhile ([`real-time-strategy.md`](real-time-strategy.md#network-play)).

### Codecs of the engine

- `StandardCodecs`: `Transformable` (position, previous position and size, the positions interpolated linearly), `Movable`, `Gravity`, `Jumpable`, `Collidable` (shape, offset, layer, mask, trigger, swept, role) and `Lifetime`, every `double` exact. A value the trait refuses fails the reader.
- `DynamicsCodecs.RIGID_BODY` for a game that depends on `dynamics` itself: every field of a body, its shape included, whatever it is ([`rigid-bodies.md`](rigid-bodies.md), "In multiplayer").

### Host, levels and time

- `new Host(serverConfig, playerName, transport, clock, platform)` makes the server and the client of the host over a `LoopbackNetwork`, joined at once. The host is an ordinary client, with the same delay and prediction. It holds the `MulticastLock` of the platform, when there is one, until `close()`.
- `attach(serverWorld, serverSchema, hostWorld, hostSchema)` starts a level with the next epoch and closes the worlds of the one before; `detach()` ends it; `update` runs the sessions alone without a level.
- Without a `Host`, the game gives the epoch to the constructors, `0` by default, and carries it in its own message of a change of level. A snapshot of another epoch is dropped and counted.
- A session runs at the time scale 1. A server whose loop is paused stalls it, and the clients time out: a pause is a state of the game sent to the clients.

## API

Signatures: [`lionengine-multiplayer.txt`](../agent-pack/api/lionengine-multiplayer.txt).

| Types | Example |
|---|---|
| `ReplicationSchema`, `ReplicationSchemaBuilder`, `ReplicatedTrait`, `TraitCodec`, `ReplicatedTypeFactory`, `ServerWorld`, `ClientWorld` | `ReplicationExample` |
| `RelevanceFilter`, `OversizedSnapshotListener` | `RelevanceExample` |
| `InputFrame` | `NetworkInputExample` |
| `PlayerViewReader` | `ShootingExample` |
| `ClientWorldStats` | `TickAlignmentExample`, `StepRateExample` |
| interpolation, prediction | `InterpolationExample`, `PredictionExample` |
| `DynamicsCodecs` | `ThrownToolsExample` |
| `Host`, `StandardCodecs` | `PlatformerExample`, `OrdersExample` (1,000 units and commands) |

## Files and formats

No file. The layouts of the wire, documented byte by byte by the classes named:

- `SnapshotMessage`: the epoch, the newest frame tick taken plus one, the lead in zigzag plus one, then a complete snapshot or a difference: the tick, the distance to the baseline tick, the ids removed, and per object by ascending id its type, owner, mask of traits and mask of the traits sent, each with its length and bytes.
- `InputMessage`: the tick of the snapshot applied plus one (`0` asks for a complete one), the newest frame tick plus one, a count, the frames of consecutive ticks, oldest first, then the view delay of each, 16 bits in 1/128 of a tick, `65535` for none.
- The hash of a schema is the 32-bit FNV-1a of a byte and an id per registration, in order: `1` for a trait, `2` for a type, `3` for a predicted one, `4` for a digital action and `5` for an analog one, followed by the id of the action and its name.

## Lifecycle and threads

- Runtime thread only. The game builds the schema at startup, makes the session, then a `ServerWorld` or a `ClientWorld` per level, and closes it at the end of the level; the session stays open.
- `register(trait)` gives the storage of a replicated trait; the first update registers those left.
- In steady state the capture, the differences, the application, the interpolation, the prediction and the inputs allocate nothing, but for the replicated rigid bodies that are circles or boxes, whose shape is created at each reading.
- `multiplayer` depends on `core`, `network`, `ecs`, `traits`, `input-api` and `platform-api`, and optionally on `dynamics`; no module depends on it but the examples and the games.

## Platforms

The same code on the desktop and on Android.

## Editor impact

None: no file format, no parameter schema and no view.

## Tests

- `ConvergenceTest`: a server and two clients under latency, jitter, loss, duplication and reordering, on fixed seeds: after each snapshot applied, each client equals the server. `InputConvergenceTest`: every press seen once.
- `ReplicationTest`, `DeltaTest`, `BaselineTest`, `DeltaReplicationTest`, `StructuralRuleTest`, `InterpolationTest`, `PlayerInputTest`, `InputReplicationTest`, `TickAlignmentTest`, `StepRateTest`, `PredictionTest`, `PredictionHistoryTest`, `LagCompensationTest`, `EpochTest`, `HostTest`, `ServerWorldTest`, `ClientWorldTest`: each rule above.
- `TraitCodecContract`, in the test JAR: exact bytes, round trip, refused values, interpolation at both ends; bound to each codec of the engine and to be bound by a game to its own.
- `ReplicationAllocationTest`, `HostAllocationTest`; `ClientStepBenchmarkTest`, tag `benchmark`.
- `DedicatedServerTest` and one test per example, in `examples`; `MultiplayerTest` of the Android verification job.

## Not done

- No predicted creation of an object, migration of the host, return to the same slot, several players on one online client, recording of a session (ADR-0038).
- The lag compensation gives values of traits: a ray cast against past bodies or tiles is up to the game, and the shape of a target is the one of its past `Collidable` when this trait is replicated.
- A correction moves a predicted object at once: it is not smoothed. A replay runs every system of the client for up to 63 ticks in one update.
- Under jitter, the tick shown may hold for one update then move by two.
- The countdowns of a jump (`JumpSystem`) are not replicated: a correction inside a coyote time or a jump buffer replays with those of the client.
- An input message carries no epoch: during a change of level, frames of the level before may reach the new server world.

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 240
-->
