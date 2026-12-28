# Multiplayer

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Replicate a world from a server to its clients with complete snapshots

- Module: `multiplayer`, `network`
- Types: `ReplicationSchemaBuilder`, `ReplicationSchema`, `ReplicatedTrait`, `TraitCodec`, `ReplicatedTypeFactory`, `ServerWorld`, `ClientWorld`, `Replicated`, `NetProxy`, `NetworkServer`
- Example: `ReplicationExample`
- Since: 11.0.0

Build the same schema on both sides (`new ReplicationSchemaBuilder().addTrait(POSITION).addObjectType("demo:ball", factory).build()`, a `ReplicatedTrait<T>` constant per trait with its codec) and create each session with `schema.configure(config)`; wrap each world (`new ServerWorld(world, server, schema)`, `new ClientWorld(world, client, schema)`), get the storages with `register(trait)`, call `update(stepSeconds)` instead of `world.update`, the step being the one `ServerConfig.withStepRate` announces (60 Hz by default; another one is refused on the server, ADR-0466). The server alone creates (`create`, `replicate`) and removes; a client's systems exclude `getProxies()`, and its game code never creates or removes a replicated object (`IllegalStateException` at the flush). Ticks as `int`; the snapshots are deltas against the last one each client acknowledged, cut into fragments (next row); runtime thread (REQ-MP-004, REQ-MP-005, REQ-MP-008, ADR-0113)

## Send each player only what changed and what matters to it, within a size limit; send a large game message where the newest wins

- Module: `multiplayer`, `network`
- Types: `ServerWorld`, `RelevanceFilter`, `OversizedSnapshotListener`, `ClientWorld`, `Delivery`, `MessageType`, `NetworkServer`
- Example: `RelevanceExample`
- Since: 11.0.0

Deltas need nothing from the game: each client acknowledges the snapshots it applies and receives only what changed since (a ball at rest costs nothing), a complete snapshot when it has no baseline among the last 64. Filter with `serverWorld.setRelevanceFilter((playerId, objectId) -> ...)` (the ECS object ID; `null` for every object): an object leaving a player's relevance is removed from that client and created again, its factory included, when back. `setMaxSnapshotFragments(fragments)` (64 by default, `[1, 255]`, and 65,536 bytes at most) limits a snapshot; a larger one is not sent, counted by `getOversizedSnapshots()` and reported once per player and snapshot to `setOversizedListener((playerId, tick, size, maxSize) -> ...)`, which may kick the player. A game message type of `Delivery.UNRELIABLE_FRAGMENTED` carries up to 65,536 bytes in fragments, newest wins, lost whole with one fragment; `NetworkServer.getMaxFragmentedSize(playerId, fragments)` gives the bytes of a number of fragments. `ClientWorld.getStats().getDroppedSnapshots()` counts the deltas a new client world could not use. Runtime thread (REQ-MP-006, REQ-MP-007, REQ-MP-012, REQ-NET-011, ADR-0115)

## Drive each player's objects on the server from the input of its client, read with the same code as a local game; send orders as commands

- Module: `multiplayer`, `input-api`, `network`
- Types: `ClientWorld`, `ServerWorld`, `InputFrame`, `InputState`, `ActionFrame`, `MessageType`, `Delivery`
- Example: `NetworkInputExample`
- Since: 11.0.0

List the actions in the schema (`builder.setActions(bindings.getActions())`, at most 64 digital and 16 analog). On the client, advance the device `InputState` once per step as in a local game and give it with `clientWorld.setInputSource(state)` (its bindings declare every schema action); the systems of the client read `clientWorld.getInput()`, driven by the decoded frames. On the server, a system reads `serverWorld.inputOf(playerId)` (an `InputState`, actions only: no pointer, no device edge), set from the frame of each tick before the world update; a missing frame repeats the held states, a late frame's presses come at the next tick, so a press is never lost; at the tick a player leaves its held actions are released, and the next update forgets it (`IllegalArgumentException`). `getFrame()` and `frameOf(playerId)` show the quantized frames (`InputFrame.quantize(v)` is `rint(v * 32767)`); `getDroppedFrames()` counts frames more than 64 ticks ahead. Commands: a game message type of `Delivery.RELIABLE` passed to `schema.configure(config, type)` on both sides, sent with `NetworkClient.send`; the server listener runs in the tick it applies to (`serverWorld.getTick()`). Runtime thread (REQ-MP-009, ADR-0118)

## Show replicated objects smoothly between snapshots, behind the server

- Module: `multiplayer`
- Types: `ClientWorld`, `TraitCodec`
- Example: `InterpolationExample`
- Since: 11.0.0

Nothing to call: each `clientWorld.update(stepSeconds)` ends by writing into every proxy's replicated traits its value at `getPresentationTick()`, the newest snapshot applied plus the updates since minus the delay, between the two snapshots around it, with the codec's `interpolate(from, to, ratio, out)` (`out` holds the older value; return `false` to keep it, the default); without a newer snapshot the newest values are held. `setInterpolationDelay(seconds)` in `[0, 1]` (default 2 snapshot intervals, 0.1 s at the defaults; `0` shows the newest snapshot exactly); a longer delay than the 32 newest snapshots shows the oldest of them. An object or trait that appeared waits at its first value; a removed one leaves at once. The systems of the update that applies a snapshot see its values, the others the presented ones. Runtime thread (REQ-MP-008, ADR-0123)

## Keep each client's inputs arriving just before the server needs them

- Module: `multiplayer`
- Types: `ClientWorld`, `ClientWorldStats`
- Example: `TickAlignmentExample`
- Since: 11.0.0

Nothing to call: with each snapshot the server reports the client's input lead, the smallest number of ticks by which its frames arrived early since the previous snapshot (`clientWorld.getStats().getInputLead()`, negative when late, `ClientWorldStats.NO_LEAD` before any); an update runs two world ticks when the lead is below 1 and none when it is above the target plus 3, at most once every 10 updates, and a client tick more than 60 ticks from its destination (snapshot tick + 1 + round trip in ticks + target) jumps there. `setTargetInputLead(ticks)` in `[0, 10]` (default `DEFAULT_TARGET_INPUT_LEAD`, 2) trades input latency for margin. A game system may run twice in one step or not at all, and a press in a step without tick reaches the next one; the interpolation still moves one update per step. `getDoubleUpdates()`, `getSkippedUpdates()` and `getJumps()` of the same `ClientWorldStats` count the adjustments. Runtime thread (REQ-MP-010, ADR-0125, ADR-0474)

## Tell a client whose loop runs at another step rate than its server

- Module: `multiplayer`
- Types: `ClientWorld`, `ServerWorld`
- Example: `StepRateExample`
- Since: 11.0.0

The alignment and the interpolation count in ticks of the server, so both loops run at the rate of `ServerConfig.withStepRate`. After an update, `clientWorld.hasStepRateMismatch()` is `true` while the client is connected and its step differs by more than 1 %: `networkClient.getStepRate()` gives the rate expected; the game tells its player and leaves (`networkClient.disconnect()`), the client going on otherwise. One warning per connection goes to the log of `new ClientWorld(world, client, schema, epoch, log)`, to `System.err` without one. The server refuses such a step with an exception (ADR-0466). Runtime thread (REQ-MP-010, ADR-0474)

## Make the local player's own objects respond at once, corrected by the server

- Module: `multiplayer`
- Types: `ReplicationSchemaBuilder`, `ClientWorld`, `NetProxy`, `InputState`
- Example: `PredictionExample`
- Since: 11.0.0

Declare the type with `builder.addPredictedObjectType("demo:sprinter", factory)`: on a client, its objects owned by the local player (`NetworkClient.getPlayerId()`) carry no `NetProxy`, so the client's systems (excluding `getProxies()`) simulate them with `clientWorld.getInput()`, the same game code as the server's system on `serverWorld.inputOf(owner)`; they are not interpolated. Nothing else to call: each snapshot of tick `T` is compared byte for byte with the state predicted at `T` (64 ticks kept, `ClientWorld.PREDICTION_HISTORY`); equal, nothing happens; different, the server values of `T` are written and the ticks after `T` run again with their recorded frames (`getStats().getCorrections()`); `T` outside the history, the server values are taken as they are (`getStats().getSnaps()`). A system that plays a sound or spawns an effect skips it while `clientWorld.isReplaying()`; during a replay `getFrame()` shows the replayed frame. Use exact codecs: a quantizing one makes the prediction differ. Runtime thread (REQ-MP-011, ADR-0128)

## Replicate the standard traits without writing codecs; check a codec of your own

- Module: `multiplayer`
- Types: `StandardCodecs`, `DynamicsCodecs`, `ReplicatedTrait`, `TraitCodec`, `ReplicationSchemaBuilder`, `RigidBody`
- Example: `PlatformerExample`
- Since: 11.0.0

Add the constants you replicate on both sides, in the same order, among your own traits: `builder.addTrait(StandardCodecs.TRANSFORMABLE).addTrait(StandardCodecs.MOVABLE)` (also `GRAVITY`, `JUMPABLE`, `COLLIDABLE`, `LIFETIME`; ids `lionengine:transformable` to `lionengine:lifetime`; and `DynamicsCodecs.RIGID_BODY`, id `lionengine:rigid-body`, for the bodies of `dynamics`, which the game then declares as a dependency itself, ADR-0466: every field but the vertices of a polygon, 107 bytes for a box, the angle interpolated along the shorter arc, ADR-0257). Every `double` is exact (8 bytes): `TRANSFORMABLE` writes position, previous position and size (48 bytes) and interpolates the positions linearly; `JUMPABLE` writes what its setters reach, not the countdowns of `JumpSystem`; a refused value fails the reader (`NetReader.fail()`), and the client then leaves its server with `PROTOCOL_ERROR`, its world unchanged and the trait named in its log, as for a length not read whole (ADR-0520). A game codec binds `TraitCodecContract<T>` of the `multiplayer` test JAR (samples, a move of its interpolated fields, invalid encodings). Stateless, runtime thread (REQ-MP-013, ADR-0130)

## Host a game: the server and the hosting player's own client in one program, levels numbered by world epoch

- Module: `multiplayer`, `network`, `platform-api`
- Types: `Host`, `ServerWorld`, `ClientWorld`, `MulticastLock`, `Platform`
- Example: `PlatformerExample`
- Since: 11.0.0

`new Host(schema.configure(serverConfig), playerName, UdpTransport.open(UdpTransport.DEFAULT_PORT), System::nanoTime, platform)`: the host player joins at once, the first player (`getPlayerId()`), an ordinary client; the host holds `platform.getCapability(MulticastLock.class)` (Android) until `close()`. Per level `attach(serverWorld, serverSchema, hostWorld, hostSchema)` (the previous worlds closed, the next epoch), then `getServerWorld()` and `getClientWorld()` for the game code, `update(stepSeconds)` once per step, `detach()` for a lobby. Send `getServerWorld().getEpoch()` in your level-change and join messages; a remote player creates `new ClientWorld(world, client, schema, epoch)`, and its snapshots of another epoch are dropped (`getStats().getForeignSnapshots()`). The session runs at time scale 1.0; a paused host stalls it. Runtime thread (REQ-MP-014, REQ-MP-015, ADR-0117, ADR-0130)

## Run a dedicated server and move many units with orders

- Module: `multiplayer`, `network`, `runtime`
- Types: `ServerWorld`, `StandardCodecs`, `MessageType`, `Delivery`, `Scene`
- Example: `OrdersExample`
- Since: 11.0.0

A dedicated server is a `ServerWorld` on its own `NetworkServer`, updated by a `Scene` of the game loop on a platform without rendering (the headless one in a test: `DedicatedServerTest`). Replicate only what the players see (the position with `StandardCodecs.TRANSFORMABLE`; velocities and targets stay server state); orders are game messages of `Delivery.RELIABLE`, applied in the tick received after checking the sender owns the units. 1,000 positions make a complete snapshot of 53,881 bytes (46 fragments of 1,173 bytes, within the default limit of 64); deltas then carry only the units that moved. Runtime thread (REQ-MP-004, REQ-MP-009, REQ-MP-014, ADR-0130)

## Judge a shot by what the shooter saw (lag compensation)

- Module: `multiplayer`
- Types: `PlayerViewReader`, `ServerWorld`
- Example: `ShootingExample`
- Since: 11.0.0

In a system of the server: `PlayerViewReader<Transformable> reader = serverWorld.createViewReader(trait)` once, with a `Transformable` of the game to read into; when `serverWorld.inputOf(playerId).wasPressed(fire)`, for each candidate target `reader.read(playerId, targetId, seen)`: `true`, test the shot against `seen`; `false`, against the present trait (an object the player predicts, no view yet). Apply the damage to the present object. Search the candidates in a grid of the present with a margin. `getViewTick(playerId)` is the tick seen, `NO_VIEW` if none; `setMaxRewind(seconds)`, `[0, 1]`, 0.5 by default, `0` for no compensation. Nothing to do on the client (REQ-MP-018, REQ-MP-019, ADR-0563)

## Play a match in lockstep, every machine running the same world from the inputs of all (many units, a fighting game)

- Module: `multiplayer`, `network`
- Types: `LockstepConfig`, `LockstepServer`, `LockstepClient`, `LockstepMatch`
- Example: `LockstepExample`
- Since: 11.0.0

Only for a deterministic world, on machines that give the same bits; otherwise `ServerWorld` and `ClientWorld`. One `new LockstepConfig(actions)` on both sides (`withInputDelay(steps)`, 4 by default), its `configure(config, gameTypes...)` given to the session. Server: `new LockstepServer(server, config)`, `server.update()` then `lockstep.update()` per step, `start(seed, setup)` for a match with the players there. Client: `client.update()`, build the world when `getMatch()` changes, then `if (lockstep.advance(devices))` read `getInput(slot)` for each `isPresent(slot)` and the commands, update the world, `endStep(hash)`; `false` means wait (`isWaitingFor(slot)`). `addCommand(bytes, offset, length)` for an order, checked by the game on arrival. `getDivergence()` is the first step where two worlds differ. `capture(recorder)` at each step, then `recorder.endStep()`, keeps the match (REQ-MP-016, REQ-MP-017, ADR-0562)
