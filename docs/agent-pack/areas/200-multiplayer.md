# Multiplayer

**Status: VALIDATED — generated from the engine sources by scripts/generate-agent-pack.py: never edit, regenerate with `python3 -I scripts/generate-docs.py`.**

## Replicate a world from a server to its clients with complete snapshots

- Module: `multiplayer`, `network`
- Types: `ReplicationSchemaBuilder`, `ReplicationSchema`, `ReplicatedTrait`, `TraitCodec`, `ReplicatedTypeFactory`, `ServerWorld`, `ClientWorld`, `Replicated`, `NetProxy`, `NetworkServer`
- Example: `ReplicationExample`
- Since: 11.0.0

Build the same schema on both sides (`new ReplicationSchemaBuilder().addTrait(POSITION).addObjectType("demo:ball", factory).build()`, a `ReplicatedTrait<T>` constant per trait with its codec) and create each session with `schema.configure(config)`. Wrap each world (`new ServerWorld(world, server, schema)`, `new ClientWorld(world, client, schema)`), get the storages with `register(trait)`, and call its `update(stepSeconds)` instead of `world.update`, at the rate of `ServerConfig.withStepRate` (60 Hz by default). The server alone creates (`create`, `replicate`) and removes replicated objects; the systems of a client exclude `getProxies()`, and its game code never creates or removes one (`IllegalStateException` at the flush)

## Send each player only what changed and what matters to it, within a size limit; send a large game message where the newest wins

- Module: `multiplayer`, `network`
- Types: `ServerWorld`, `RelevanceFilter`, `OversizedSnapshotListener`, `ClientWorld`, `Delivery`, `MessageType`, `NetworkServer`
- Example: `RelevanceExample`
- Since: 11.0.0

Deltas need nothing from the game: each client receives only what changed since the last snapshot it acknowledged. `serverWorld.setRelevanceFilter((playerId, objectId) -> ...)` hides objects from a player: one that leaves its relevance is removed from that client and created again, its factory included, when back. `setMaxSnapshotFragments(fragments)` (64 by default) limits a snapshot; a larger one is not sent, and told to `setOversizedListener((playerId, tick, size, maxSize) -> ...)`. A message type of `Delivery.UNRELIABLE_FRAGMENTED` carries up to 65,536 bytes, the newest wins, lost whole with one fragment

## Drive each player's objects on the server from the input of its client, read with the same code as a local game; send orders as commands

- Module: `multiplayer`, `input-api`, `network`
- Types: `ClientWorld`, `ServerWorld`, `InputFrame`, `InputState`, `ActionFrame`, `MessageType`, `Delivery`
- Example: `NetworkInputExample`
- Since: 11.0.0

List the actions in the schema (`builder.setActions(bindings.getActions())`, at most 64 digital and 16 analog). Client: advance the device `InputState` as in a local game and give it with `clientWorld.setInputSource(state)`; its systems read `clientWorld.getInput()`. Server: a system reads `serverWorld.inputOf(playerId)`, an `InputState` of actions only, set before the world update; a missing frame repeats the held states and a late press comes at the next tick, so a press is never lost; after a player left it throws `IllegalArgumentException`. Orders: a message type of `Delivery.RELIABLE` given to `schema.configure(config, type)` on both sides, sent with `NetworkClient.send`; the server listener runs in the tick it applies to (`serverWorld.getTick()`)

## Show replicated objects smoothly between snapshots, behind the server

- Module: `multiplayer`
- Types: `ClientWorld`, `TraitCodec`
- Example: `InterpolationExample`
- Since: 11.0.0

Nothing to call: each `clientWorld.update(stepSeconds)` writes into the replicated traits of every proxy its value a little in the past (`getPresentationTick()`), between the two snapshots around it, with the codec's `interpolate(from, to, ratio, out)` (`out` holds the older value; return `false` to keep it, the default). `setInterpolationDelay(seconds)` in `[0, 1]` (2 snapshot intervals, 0.1 s, by default; `0` shows the newest snapshot). The systems of the update that applies a snapshot see its values, the others the presented ones

## Keep each client's inputs arriving just before the server needs them

- Module: `multiplayer`
- Types: `ClientWorld`, `ClientWorldStats`
- Example: `TickAlignmentExample`
- Since: 11.0.0

Nothing to call: the server reports how early the inputs of a client arrive, and the client runs two world ticks or none in an update to keep that lead near its target. So a game system may run twice in one step or not at all, and a press in a step without tick reaches the next one. `setTargetInputLead(ticks)` in `[0, 10]` (2 by default) trades input latency for margin. `clientWorld.getStats()`: `getInputLead()` (negative when late), `getDoubleUpdates()`, `getSkippedUpdates()`, `getJumps()`

## Tell a client whose loop runs at another step rate than its server

- Module: `multiplayer`
- Types: `ClientWorld`, `ServerWorld`
- Example: `StepRateExample`
- Since: 11.0.0

The alignment and the interpolation count in ticks of the server, so both loops run at the rate of `ServerConfig.withStepRate`. After an update, `clientWorld.hasStepRateMismatch()` is `true` while the client is connected and its step differs by more than 1 %: `networkClient.getStepRate()` gives the rate expected; the game tells its player and leaves (`networkClient.disconnect()`), the client going on otherwise. One warning per connection goes to the log of `new ClientWorld(world, client, schema, epoch, log)`, to `System.err` without one. The server refuses such a step with an exception. Runtime thread

## Make the local player's own objects respond at once, corrected by the server

- Module: `multiplayer`
- Types: `ReplicationSchemaBuilder`, `ClientWorld`, `NetProxy`, `InputState`
- Example: `PredictionExample`
- Since: 11.0.0

Declare the type with `builder.addPredictedObjectType("demo:sprinter", factory)`: on a client, its objects owned by the local player carry no `NetProxy`, so the client's systems simulate them with `clientWorld.getInput()`, the same game code as the server's on `serverWorld.inputOf(owner)`. Nothing else to call: a snapshot that differs from what was predicted writes the values of the server and runs the ticks after it again (64 kept). So a system that plays a sound or spawns an effect skips it while `clientWorld.isReplaying()`. Use exact codecs: a quantizing one makes the prediction differ. `getStats().getCorrections()`, `getSnaps()`

## Replicate the standard traits without writing codecs; check a codec of your own

- Module: `multiplayer`
- Types: `StandardCodecs`, `DynamicsCodecs`, `ReplicatedTrait`, `TraitCodec`, `ReplicationSchemaBuilder`, `RigidBody`, `ShapeParts`
- Example: `PlatformerExample`, `ThrownToolsExample`
- Since: 11.0.0

Add the constants you replicate on both sides, in the same order, among your own traits: `builder.addTrait(StandardCodecs.TRANSFORMABLE).addTrait(StandardCodecs.MOVABLE)` (also `GRAVITY`, `JUMPABLE`, `COLLIDABLE`, `LIFETIME`), and `DynamicsCodecs.RIGID_BODY` for the bodies of `dynamics`, which the game then declares as a dependency (every field, the shape included whatever it is; a codec of your own copies a polygon or a compound bit for bit with `ShapeParts.get(body)`, `edit(body)` and `apply(body)`, and sets a circle or a box without a shape to create with `setCircle` and `setBox`). Every `double` is exact; `TRANSFORMABLE` takes 48 bytes and interpolates its positions. In a codec of your own, `reader.fail()` refuses a value: the client then leaves its server with `PROTOCOL_ERROR`, the trait named in its log; test it with `TraitCodecContract<T>` of the `multiplayer` test JAR

## Host a game: the server and the hosting player's own client in one program, levels numbered by world epoch

- Module: `multiplayer`, `network`, `platform-api`
- Types: `Host`, `ServerWorld`, `ClientWorld`, `MulticastLock`, `Platform`
- Example: `PlatformerExample`
- Since: 11.0.0

`new Host(schema.configure(serverConfig), playerName, UdpTransport.open(UdpTransport.DEFAULT_PORT), System::nanoTime, platform)`: the host is the first player, an ordinary client. Per level `attach(serverWorld, serverSchema, hostWorld, hostSchema)` (the previous worlds closed), then `getServerWorld()` and `getClientWorld()` for the game code, `update(stepSeconds)` once per step, `detach()` for a lobby, `close()`. Send `getServerWorld().getEpoch()` in your level-change and join messages: a remote player creates `new ClientWorld(world, client, schema, epoch)`, and snapshots of another epoch are dropped. The session runs at time scale 1.0; a paused host stalls it

## Run a dedicated server and move many units with orders

- Module: `multiplayer`, `network`, `runtime`
- Types: `ServerWorld`, `StandardCodecs`, `MessageType`, `Delivery`, `Scene`
- Example: `OrdersExample`
- Since: 11.0.0

A dedicated server is a `ServerWorld` on its own `NetworkServer`, updated by a `Scene` of the game loop on a platform without rendering (the headless one in a test: `DedicatedServerTest`). Replicate only what the players see (the position with `StandardCodecs.TRANSFORMABLE`; velocities and targets stay server state); orders are game messages of `Delivery.RELIABLE`, applied in the tick received after checking the sender owns the units. 1,000 positions make a complete snapshot of 53,881 bytes (46 fragments of 1,173 bytes, within the default limit of 64); deltas then carry only the units that moved. Runtime thread

## Judge a shot by what the shooter saw (lag compensation)

- Module: `multiplayer`
- Types: `PlayerViewReader`, `ServerWorld`
- Example: `ShootingExample`
- Since: 11.0.0

In a system of the server: `PlayerViewReader<Transformable> reader = serverWorld.createViewReader(trait)` once, with a `Transformable` of the game to read into; when `serverWorld.inputOf(playerId).wasPressed(fire)`, for each candidate target `reader.read(playerId, targetId, seen)`: `true`, test the shot against `seen`; `false`, against the present trait (an object the player predicts, no view yet). Apply the damage to the present object. Search the candidates in a grid of the present with a margin. `getViewTick(playerId)` is the tick seen, `NO_VIEW` if none; `setMaxRewind(seconds)`, `[0, 1]`, 0.5 by default, `0` for no compensation. Nothing to do on the client

## Play a match in lockstep, every machine running the same world from the inputs of all (many units, a fighting game)

- Module: `multiplayer`, `network`
- Types: `LockstepConfig`, `LockstepServer`, `LockstepClient`, `LockstepMatch`
- Example: `LockstepExample`
- Since: 11.0.0

Only for a deterministic world, on machines that give the same bits; otherwise `ServerWorld` and `ClientWorld`. One `new LockstepConfig(actions)` on both sides (`withInputDelay(steps)`, 4 by default), its `configure(config, gameTypes...)` given to the session. Server: `new LockstepServer(server, config)`, `server.update()` then `lockstep.update()` per step, `start(seed, setup)` for a match with the players there. Client: `client.update()`, build the world when `getMatch()` changes, then `if (lockstep.advance(devices))` read `getInput(slot)` for each `isPresent(slot)` and the commands, update the world, `endStep(hash)`; `false` means wait (`isWaitingFor(slot)`). `addCommand(bytes, offset, length)` for an order, checked by the game on arrival. `getDivergence()` is the first step where two worlds differ. `capture(recorder)` at each step, then `recorder.endStep()`, keeps the match
