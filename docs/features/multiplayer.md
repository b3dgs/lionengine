# Feature: multiplayer replication, prediction and interpolation

**Status: VALIDATED**

- Owner: project owner
- Roadmap phase: Phase 5, see `roadmap.md` (needs `network`, `ecs`, `traits`, `input-api`)
- Flow: B of [`change-process.md`](../change-process.md) (module `multiplayer` redefined); ADRs written and accepted
- Affected modules: `multiplayer`, `traits` (`REQ-STD-011`), `test-support`, `examples`
- Requirements: `REQ-MP-002`, `REQ-MP-004` to `REQ-MP-015`, `REQ-STD-011`, `REQ-DET-001`, `REQ-DET-002`
- Applicable ADRs: [`ADR-0017`](../decisions/0017-fixed-step-game-loop.md), [`ADR-0020`](../decisions/0020-no-reflection-factory-registry-and-capability-lookup.md), [`ADR-0024`](../decisions/0024-determinism-performance-budgets-and-desktop-support.md), [`ADR-0030`](../decisions/0030-ecs-details-ids-flush-scheduling-collision-and-traits.md), [`ADR-0035`](../decisions/0035-input-actions-devices-and-step-edges.md), [`ADR-0036`](../decisions/0036-scene-flow-ids-triggers-conditions-transitions.md), [`ADR-0038`](../decisions/0038-network-model-server-authority-snapshots-prediction.md), [`ADR-0039`](../decisions/0039-network-protocol-transport-sessions-and-defaults.md)
- Open questions involved: none open; `OQ-183` (the access of `multiplayer` to unreliable messages of more than one datagram) is resolved by [`ADR-0115`](../decisions/0115-multiplayer-deltas-fragments-relevance-and-convergence.md) (batch 2)

## Objective

Play the same game on several machines with the server as the single reference: the server simulates, clients receive the real values of the objects many times per second, the local player's own objects respond immediately, the other objects move smoothly, and no machine can stay out of sync. One model serves platformers, shoot'em ups (real-time input) and RTS (orders on many units).

## Out of scope

Transport, joining, players, chat and game messages (`network`, [`network.md`](network.md)); deterministic lockstep; lag compensation (rewinding hit boxes to what a shooter saw); predicted creation of objects on a client (a predicted bullet); visual smoothing of prediction corrections; host migration; reconnection to the same slot; several local players on one online client; recording of a session for replays. These are later candidates, each with its own ADR when a game needs it.

## Expected behavior

### Principle (`REQ-MP-004`, `REQ-MP-007`)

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

- Only the server creates and removes replicated objects and decides outcomes. Clients send **input frames** every tick and **commands** (game messages of `network`, reliable) when the player orders something; the server validates and applies them.
- **Convergence:** whatever the loss, duplication, reordering or delay, as soon as a client receives a snapshot of tick T, the replicated traits of its proxies hold the server's values of tick T exactly (standard codecs), before interpolation is applied for presentation.

### Schema (`REQ-MP-005`)

`ReplicationSchema` is built at startup, identically on both sides, then immutable:

- replicated object types: registry id `namespace:name` and a `ReplicatedTypeFactory` per side, which adds the traits that side needs (for example sprites on the client, AI state on the server); the replicated traits are added automatically if the factory did not;
- replicated trait types: the ECS trait type and a `TraitCodec<T>` with `write(T, NetWriter)`, `read(NetReader, T)` and optional `interpolate(T from, T to, double ratio, T out)`; at most 64 replicated trait types;
- the predicted object types (subset of the object types);
- the input action layout: the ordered digital and analog actions of the bindings (at most 64 digital and 16 analog).

`hash()` gives a 32-bit FNV-1a hash of these registrations (ids, kinds, order), passed as the extra content hash of `ClientConfig` and `ServerConfig`; `network` combines it with its message types into the content hash checked at join. Codecs write `double` values exactly unless the game chooses to quantize.

### Server world (`REQ-MP-004`, `REQ-MP-006`, `REQ-MP-012`)

`ServerWorld` wraps a `World` and a `NetworkServer`. Per loop step, `update(stepSeconds)`:

1. updates the session (receives frames, commands, chat; listeners run);
2. sets each player's `InputState` from its frame of the current tick;
3. runs `world.update(stepSeconds)` (systems, then flush);
4. if `tick % snapshotInterval == 0`, captures and sends one snapshot per client;
5. advances the tick.

- Marking: `replicate(objectId, typeId, ownerPlayerId)` adds the `Replicated` trait (network id, type, owner); network ids are `int` from 1, never reused in the session; owner `0` is the server.
- Snapshot interval: 3 ticks by default (20 Hz at 60 Hz), configurable in `[1, 60]`.
- A snapshot holds: world epoch, tick, last frame tick applied for this client, the client's input lead in ticks, and for each relevant replicated object: network id, type, owner and its replicated traits.
- **Delta:** the server keeps the encoded traits of the last 64 snapshots; for each client, the baseline is its last acknowledged snapshot; an object or trait whose bytes equal the baseline is skipped; an object of the baseline that is absent is sent as removed. A baseline older than the kept history (or none) gives a complete snapshot.
- Size: at most 64 fragments by default (configurable up to 255); a larger snapshot is not sent, the error is reported to a listener once per occurrence, and the game raises the limit or filters relevance.
- `RelevanceFilter` `(playerId, objectId) → boolean`, default every object is relevant.

### Client world (`REQ-MP-008`, `REQ-MP-010`, `REQ-MP-011`)

`ClientWorld` wraps a `World` and a `NetworkClient`. Per loop step, `update(stepSeconds)`:

1. updates the session (receives snapshots, messages, chat);
2. applies the newest complete snapshot not yet applied: creates and removes replicated objects (queued, then an explicit flush, ADR-0030), writes their replicated traits, reconciles predicted objects;
3. runs 1 world tick (0 or 2 when pacing adjusts, see below): samples the local input frame, quantizes it, drives the local `InputState` with it, sends the unacknowledged frames, runs `world.update(stepSeconds)`, stores the frame and the encoded predicted state in the history;
4. sets each proxy's replicated traits to their interpolated value at the presentation tick.

- **Proxies** carry `NetProxy`; the client's simulation systems exclude it (`REQ-STD-011`, and game systems add it to their exclusions).
- **Interpolation delay:** 2 snapshot intervals by default (0.1 s at the defaults), configurable in `[0, 1]` s. Presentation tick = newest server tick applied, plus the client updates since, minus the delay, never decreasing ([ADR-0123](../decisions/0123-multiplayer-interpolation-of-proxies.md)); values are interpolated between the two snapshots around it with the codec (without `interpolate`, the older value); with no newer snapshot, the last value is held. Snapshots are kept in a buffer of 32.
- **Client structural rule:** game code on a client must not create or remove replicated objects or remove their replicated traits; doing so fails at the flush with `IllegalStateException`. Client-only traits may be added to and removed from replicated objects. Client-only presentation objects live in another world.
- **Tick alignment:** target input lead 2 ticks, configurable in `[0, 10]`. If the reported lead is below 1, the next update runs 2 ticks; above target + 3, it runs 0 ticks; at most one adjustment every 10 ticks. If the client tick is more than 60 ticks away from server tick + target lead, it jumps there and clears the prediction history. The lead, the updates of 0 or 2 ticks and the jump destination are detailed in [ADR-0125](../decisions/0125-multiplayer-tick-alignment.md).
- **Prediction** (types declared predicted, objects owned by the local player only): history of 64 ticks of frames and encoded predicted state. On a snapshot of tick T: equal bytes → nothing; different → write the server state, re-run `world.update` for ticks T+1 to the current tick with the recorded frames while `isReplaying()` is `true` (game systems skip sounds and effects then); T outside the history → write the server state without replay. Corrections and snaps are counted.

### Input frames and commands (`REQ-MP-009`)

- `InputFrame` of one tick: per digital action 3 bits (`down`, `pressed`, `released`), per analog action a signed 16-bit value `q = round(v * 32767)` (sticks in `[-1, 1]`, triggers in `[0, 1]`), decoded as `q / 32767.0`. The client applies to its own simulation the frame as decoded, never the raw device values.
- Sent unreliably every client tick; each packet repeats every frame not yet acknowledged by a snapshot, up to the 32 newest.
- Server buffer: 64 ticks per player. At tick T the frame of T is applied. Missing: the held `down` and analog values of the previous frame are repeated with no edges. A frame arriving after its tick: its `pressed` and `released` edges are merged into the next applied frame. Frames more than 64 ticks ahead are dropped and counted.
- On the server, `inputOf(playerId)` returns that player's `InputState` (the `input-api` type), driven by frames; on the client, the local player's `InputState` is driven by its own frames, including during replay. A local game and a networked game read input with the same code.
- Commands: game messages of `network` (`RELIABLE`), applied by the server during step 1 of the tick in which they are received.

### Standard codecs (`REQ-MP-013`)

`StandardCodecs` registers codecs for `Transformable` (position and size; position interpolated linearly), `Movable`, `Gravity`, `Jumpable`, `Collidable` (its shape kind first, then the radius of a circle or the size of a box, since [`collision.md`](collision.md) batch 2, and the swept flag after the trigger flag, since its batch 3, then the byte of the role, since its batch 4) and `Lifetime`, writing every `double` exactly. The codec of `RigidBody` is apart, `DynamicsCodecs.RIGID_BODY`: a game that names it depends on `dynamics` itself ([ADR-0466](../decisions/0466-what-a-peer-can-make-a-server-do.md)).

### Host and dedicated server (`REQ-MP-014`)

- `Host` creates a `NetworkServer`, a `ServerWorld`, a `NetworkClient` on `LoopbackNetwork` and its `ClientWorld`; the host's player is an ordinary client (same interpolation delay, same prediction) and the host process holds two worlds.
- A dedicated server is a `ServerWorld` on the headless platform with no rendering.

### Levels and session constraints (`REQ-MP-015`)

- Each `ServerWorld` attached to a session gets the next world epoch; a client applies only snapshots of the epoch of its own `ClientWorld`. A level change is: server game message → each side closes its world and attaches a new one.
- The session runs at time scale 1.0. Pausing the server's loop stalls the session (clients time out after the timeout of `network`); a game pause in network play is a server state sent to clients.
- Steady state allocates nothing per step in snapshot capture, delta encoding, snapshot application, interpolation and input frames.

### Defaults

| Item | Default | Range |
|---|---|---|
| Snapshot interval | 3 ticks (20 Hz at 60 Hz) | `[1, 60]` |
| Snapshot history (server) | 64 snapshots | — |
| Snapshot buffer (client) | 32 snapshots | — |
| Snapshot size limit | 64 fragments | `[1, 255]` |
| Interpolation delay | 2 snapshot intervals (0.1 s) | `[0, 1]` s |
| Frames repeated per packet | up to 32 | — |
| Server frame buffer | 64 ticks per player | — |
| Target input lead | 2 ticks | `[0, 10]` |
| Pacing | 2 ticks if lead < 1; 0 ticks if lead > target + 3; at most once per 10 ticks; jump beyond 60 ticks | — |
| Prediction history | 64 ticks | — |
| Replicated trait types | at most 64 | — |
| Input actions | at most 64 digital, 16 analog | — |

## Envisaged APIs / contracts

Responsibilities in [`../architecture/contracts.md`](../architecture/contracts.md) (Network and multiplayer); canonical names in [ADR-0038](../decisions/0038-network-model-server-authority-snapshots-prediction.md) section 16: `ReplicationSchema`, `TraitCodec<T>`, `ReplicatedTypeFactory`, `RelevanceFilter`, `StandardCodecs`, `ServerWorld`, `ClientWorld`, `Host`, `Replicated`, `NetProxy`, `InputFrame`; since the review `DynamicsCodecs` (ADR-0466) and `ClientWorldStats`, the counters given by `ClientWorld.getStats()` (ADR-0474). Signatures are written by the batches under `conventions.md`.

## Batches (order)

1. Schema and content hash, `Replicated` and `NetProxy`, complete snapshots, client application with explicit flush, client structural rule, exclusion support in the standard systems (`REQ-MP-004`, `REQ-MP-005`, `REQ-MP-008` without interpolation, `REQ-STD-011`).
2. Delta against the acknowledged baseline, snapshot fragmentation and limit, relevance filter, convergence suite (`REQ-MP-006`, `REQ-MP-007`, `REQ-MP-012`).
3. Input frames, server buffer, missing and late rules, per-player `InputState`, commands (`REQ-MP-009`).
4. Interpolation of proxies (`REQ-MP-008`).
5. Tick alignment (`REQ-MP-010`).
6. Prediction, replay and snap (`REQ-MP-011`).
7. Standard codecs, `Host` (holding the platform's `MulticastLock` capability while it serves, which adds the dependency `multiplayer` → `platform-api`, ADR-0117), world epochs, allocation check; examples: a headless two-player platformer over loopback with simulated latency and loss, and an RTS-style order example (`REQ-MP-013` to `REQ-MP-015`).

## State (2026-12-01)

Batches 1 to 7 are done: the feature is complete.

Batch 1 (2026-12-01), schema and content hash, `Replicated` and `NetProxy`, complete snapshots, client application with explicit flush, the client structural rule and the exclusion of the proxies, with the example `ReplicationExample` and its API-index row. The signatures and details this page leaves to the batch follow [`ADR-0113`](../decisions/0113-multiplayer-schema-complete-snapshots-and-client-application.md) (owner answers and delegation of the batch):

- Module: `lionengine-multiplayer`, on `network`, `ecs`, `traits`, `input-api` and `core`; its test JAR holds the codec suite `TraitCodecContract` (batch 7).
- Schema: `ReplicationSchemaBuilder` with `addTrait(ReplicatedTrait<?>)`, `addObjectType(id, factory)`, `addPredictedObjectType(id, factory)` and `setActions(List<Action>)`, then `build()`; `ReplicatedTrait<T>` is a record of a registry id, the `TraitType<T>` and its `TraitCodec<T>`. `hash()` is the FNV-1a of the traits (kind byte `1`, UTF-8 id, `0`), then the object types (`2`, or `3` when predicted), then the actions (`4` digital or `5` analog, the id as one byte, the name, `0`); `configure(ServerConfig, ...)` and `configure(ClientConfig, ...)` set it as the extra content hash and register the snapshot type `lionengine:snapshot` before the game types. Two schemas of the same registrations have the same hash and equal snapshot types, so that a schema rebuilt with the factories of a new world serves the same sessions.
- `TraitCodec<T>`: `write(T, NetWriter)`, `read(NetReader, T)` into the pooled instance, `interpolate(from, to, ratio, out)` returning `false` by default; stateless, exact bytes, `NetReader.fail()` for a refused value. `ReplicatedTypeFactory.create(objectId, ownerId)` on a pending object: on a client for each object a snapshot brings, on the server by `ServerWorld.create(typeId, ownerId)`; `replicate(objectId, typeId, ownerId)` marks an object the game built without it.
- Storages: `ServerWorld.register(ReplicatedTrait<T>)` and `ClientWorld.register(ReplicatedTrait<T>)` register the trait type and return its typed storage; the first `update` registers those left. `Replicated` (network id, type id, owner) and the marker `NetProxy` are registered by the wrappers and read through `getReplicated()` and `getProxies()`.
- Snapshots: every snapshot interval of the server configuration, one complete snapshot per player: kind, tick, count, then per object by ascending network id its id, type rank, owner and trait mask, and per trait its length and codec bytes. At most one datagram of the player's connection (1,173 bytes at the default datagram size), read through `NetworkServer.getMaxFragmentedSize(playerId, 1)`; a larger one is not sent and is counted by `getOversizedSnapshots()`. Network ids start at `1` in each server world; the tick goes on from the session tick.
- Client: the newest snapshot received is kept; at the next update the game's pending changes are flushed, the structure is checked (an invalid snapshot is dropped before the world changes and the client leaves with `PROTOCOL_ERROR`, ADR-0466), absent objects are removed and new ones created with `Replicated`, `NetProxy` and their factory (one whose type changed is created again), a flush, then every replicated trait is read into its instance or added, the others removed, a flush; a codec reading back otherwise is an `IllegalStateException`. `getSnapshotTick()` and `findObject(networkId)` read the state.
- Structural rule: outside the flushes of `multiplayer`, adding or removing `Replicated` or `NetProxy`, removing a replicated object or one of its replicated traits fails at the flush with `IllegalStateException`; client-only traits and objects are free. The client systems pass `getProxies()` to the excluded storages of the standard systems (`REQ-STD-011`).
- Allocation: none in steady state for capture, sending, receiving and application, with objects created and removed each step (`ReplicationAllocationTest`).
- Tests: `ReplicationTest`, `StructuralRuleTest`, `ReplicationAllocationTest`, `ReplicationSchemaTest`, `ServerWorldTest`, `ClientWorldTest`, `SnapshotPartsTest`, `ReplicationExampleTest`; device test `MultiplayerTest` on API 21.

Batch 2 (2026-12-01), deltas against the acknowledged baseline, fragmented snapshots with their limit and its listener, the relevance filter and the convergence suite, with the example `RelevanceExample` and its API-index row. The details this page leaves to the batch follow [`ADR-0115`](../decisions/0115-multiplayer-deltas-fragments-relevance-and-convergence.md) (owner answers and delegation of the batch):

- Transport (`OQ-183`): `network` gains `Delivery.UNRELIABLE_FRAGMENTED` (unreliable, newest wins on its stream, up to 255 fragments of the target connection and 65,536 bytes written by the codec, lost whole when a fragment is lost) and `NetworkServer.getMaxFragmentedSize(playerId, fragments)`; `configure` registers `lionengine:snapshot` with it, then `lionengine:snapshot-ack` (`UNRELIABLE`, client to server) before the game types, and both worlds refuse a session without them.
- Acknowledgement: one varint, `0` for a reset or the tick plus one of the newest snapshot applied, sent once at each update that applied a snapshot, a reset at the first update of a client world and after a delta whose baseline it lacks, only while connected.
- Server: the captures of the last 64 snapshot ticks, the current one included (per object its id, type rank, owner, mask, object ID and trait bytes), shared by the players; per player the slots it was sent and a bit set of the objects relevant to it. A baseline moves forward only, to a kept tick that player was sent; a baseline no longer kept gives a complete snapshot.
- Delta wire layout: kind `1`, tick, distance to the baseline tick (at least `1`), the removed network ids ascending with their count, then the count of new or changed objects and for each by ascending network id its id, type rank, owner, trait mask, sent mask and the length and bytes of each sent trait; an object equal to its baseline is left out, a trait of the mask not sent keeps the bytes of the baseline. The complete layout of batch 1 is unchanged and limited to the relevant objects.
- Client: the last 64 applied snapshots in complete form; a delta is rebuilt from its baseline, checked (an invalid one ends the session as above, before the world changes), and applied in complete form by the applier of batch 1, so that every replicated trait of every proxy is written at each snapshot; a delta whose baseline is not kept is dropped and counted by `getDroppedSnapshots()` (on `ClientWorld.getStats()` since ADR-0474).
- Relevance: `RelevanceFilter.isRelevant(playerId, objectId)` set with `ServerWorld.setRelevanceFilter` (`null`, the default, for every object), called at each snapshot for each connected player and replicated object after the world update; an object no longer relevant is removed from that client and created again, its factory included, when relevant again.
- Size: `ServerWorld.setMaxSnapshotFragments(int)` in `[1, 255]`, `DEFAULT_SNAPSHOT_FRAGMENTS` 64; a snapshot larger than `getMaxFragmentedSize(playerId, limit)` is not sent, the player keeps its baseline, `getOversizedSnapshots()` counts it and `OversizedSnapshotListener.onOversizedSnapshot(playerId, tick, size, maxSize)` (set with `setOversizedListener`) is called once per player and snapshot not sent.
- Convergence suite (`ConvergenceTest`): a server and two clients over `ConditionedTransport` (latency 0.1 s, jitter 0.03 s, loss 0.2, duplication 0.05, reordering 0.1), five fixed seeds, 3,000 ticks of objects created, moved, given and deprived of a trait and removed, with and without a regional relevance for one client: after every applied snapshot each client equals the server values of that tick among its relevant objects; each client applies about two thirds of the snapshots, nearly all of them deltas.
- Allocation: none in steady state for capture, delta writing, sending, receiving, rebuilding, application and acknowledgement, with churn, with relevance changing every snapshot and under the conditions of the suite (`ReplicationAllocationTest`); memory about 64 captures on the server and 64 complete snapshots per client.
- Tests: `DeltaTest`, `BaselineTest`, `DeltaReplicationTest`, `ConvergenceTest`, `ReplicationAllocationTest`, `ServerWorldTest`, `ClientWorldTest`, `RelevanceExampleTest`, and in `network` `FragmentedMessageTest` and `MessageTypeTest.testHashFragmented`; no new JDK API, so the device test `MultiplayerTest` is unchanged.

Batch 3 (2026-12-01), input frames, the server frame buffer with the missing and late rules, the per-player `InputState` and commands, with the example `NetworkInputExample` and its API-index row. The details this page leaves to the batch follow [`ADR-0118`](../decisions/0118-multiplayer-input-frames-server-buffer-and-commands.md) (owner answers and delegation of the batch):

- `InputFrame` (public): `new InputFrame(schema.getActions())`, `set(tick, actionFrame)` quantizing with `Math.rint` (half to even, `-v` gives `-q`), `decode(actionFrame)`, the readers, `copy`, `quantize`, `NO_TICK` and `SCALE` (`32767`). Bytes of a frame: the digital actions in layout order, 3 bits each from the lowest bit, padded to a byte, then each analog value on two bytes, high byte first (6 bytes for 3 digital and 2 analog actions, 56 at most); a received frame with a padding bit set or a value of `-32768` is invalid. Views: `ClientWorld.getFrame()` and `ServerWorld.frameOf(playerId)`.
- Message: `configure` registers `lionengine:snapshot` then `lionengine:input` (`UNRELIABLE_FRAGMENTED`, client to server), which replaces `lionengine:snapshot-ack`: at every client update while connected, the snapshot acknowledgement (`0` for a reset, else the tick plus one; a reset before the first snapshot applied and after a delta without baseline, until the next snapshot applied), the newest frame tick plus one (`0` without frame), a count in `[1, 32]` and the frames of consecutive ticks, oldest first. A message breaking the layout ends the connection with `PROTOCOL_ERROR`.
- Snapshot header: each snapshot message starts with the newest frame tick the server took from its player plus one (`0` for none), a frame taken being buffered or merged late; the client stops repeating the frames up to it. The input lead comes with batch 5.
- Server: 64 frame slots per player (`ServerWorld.FRAME_BUFFER`); a frame newer than every frame taken is taken, late when its tick ran (its edges added to the next frame applied, its states held), buffered up to 63 ticks after the tick about to run, dropped beyond and counted by `getDroppedFrames()` each time it arrives; a missing frame repeats the held `down` bits and analog values of the newest frame taken for an earlier tick, without edges. `inputOf(playerId)` is an `InputState` over bindings declaring the schema actions without codes, created when the player appears, at rest until its first frame, released at the tick its player leaves and readable until the next update, then `IllegalArgumentException`.
- Client: `setInputSource(InputState)` takes the device state the game advances (its bindings declare every schema action, or `IllegalArgumentException`; a later rebinding lacking one is an `IllegalStateException` at the update; `null` releases then rests); `getInput()` is a separate `InputState` driven by the decoded frames, read by the systems. The client tick starts at the first update that applies a snapshot once a round trip is measured: that snapshot's tick plus one, plus the round trip in ticks rounded up, plus 2; it advances by one per update (no alignment before batch 5); frames before it are not sent; the last 32 frames are kept and repeated until acknowledged.
- Commands: game message types of `Delivery.RELIABLE` passed to `configure` on both sides; their listeners run in step 1 of the server update, where `getTick()` is the tick they apply to. No new API.
- Allocation: none in steady state for sampling, quantizing, sending, acknowledging, buffering, applying and driving the inputs, under the conditions of the convergence suite (`ReplicationAllocationTest.testInputFrames`).
- Tests: `InputFrameTest`, `InputCodecTest`, `PlayerInputTest`, `InputReplicationTest`, `InputConvergenceTest` (two scripted players, five seeds, the conditions of `ConvergenceTest`: every press and release seen once within 32 ticks, every inexact frame accounted for by a missing or late one, no frame dropped), `ReplicationAllocationTest`, `NetworkInputExampleTest`; no new JDK API, so the device test `MultiplayerTest` is unchanged. Until batch 5 aligns the tick, a client whose start estimate is low sends every frame late (one seed of the suite): its inputs arrive one or more ticks after their tick, nothing lost.

Batch 4 (2026-12-01), interpolation of the proxies, with the example `InterpolationExample` and its API-index row. The details this page leaves to the batch follow [`ADR-0123`](../decisions/0123-multiplayer-interpolation-of-proxies.md) (owner answers and delegation of the batch):

- Values: step 4, after the world update, writes the presented value into each proxy's replicated traits; the next snapshot applied writes every replicated trait again, so nothing is restored. The systems of an update that applies a snapshot see its values, the other updates and the rendering see the presented ones. The convergence suites set the delay to `0`, which presents the newest snapshot applied exactly.
- Presentation tick: `P = newest + updates - delayTicks`, `newest` the newest snapshot applied, `updates` the client updates since (not the world ticks), a fractional tick; `P` never decreases and stays in `[oldest, newest]` of the 32 newest applied snapshots, so a larger delay is reached by holding, a smaller one by jumping forward, and without a newer snapshot the proxies hold the newest values.
- Per proxy and replicated trait, with `A` the snapshot at or before `P` and `B` the next: a trait `A` holds is read from `A`, then interpolated by the codec with `(P - A) / (B - A)` when `B` holds it too (`out` holds the older value, `from` and `to` are two instances per trait owned by the client world); a trait `A` lacks takes the value of the oldest snapshot after `P` holding it. Removed objects leave at once, new ones exist at once.
- API: `ClientWorld.setInterpolationDelay(seconds)` in `[0, MAX_INTERPOLATION_DELAY]` (`1.0`), `getInterpolationDelay()` (the value set, else `DEFAULT_INTERPOLATION_INTERVALS` = 2 snapshot intervals of the session, `0` before the acceptance), `getPresentationTick()` (`NO_SNAPSHOT` before the first snapshot), `INTERPOLATION_BUFFER` (`32`); the buffer is the 32 newest of the 64 applied snapshots kept for the deltas, no copy.
- Allocation: none in steady state, every case of `ReplicationAllocationTest` now interpolating, plus a delay of 1 s with churn (`testLongDelay`).
- Tests: `InterpolationTest` (default and refused delays, linear position exact at the snapshot ticks, the older value of a non-interpolating codec, hold, objects and traits appearing, objects disappearing, delay changes, the buffer limit, three seeds of the convergence conditions), `ReplicationAllocationTest`, `InterpolationExampleTest`; the convergence tests run with the delay `0`. `Math.clamp` (verified on API 21, ADR-0044) is the only JDK API new to the module; the device test `MultiplayerTest` checks the interpolated proxy on API 21.
- Limitation: under jitter, a snapshot arriving a step earlier or later than the one before makes `P` hold for one update and then move two ticks (26 of 240 steps on the LAN of the example); a smoothed clock is not specified.

Batch 5 (2026-12-01), tick alignment, with the example `TickAlignmentExample` and its API-index row. The details this page leaves to the batch follow [`ADR-0125`](../decisions/0125-multiplayer-tick-alignment.md) (owner answers and delegation of the batch):

- Lead: per player, the margin of each frame the server takes is its tick less the tick about to run (`0` applied at once, negative late, at most `63`); the lead of a snapshot is the smallest margin since that player's previous snapshot, none when no frame was taken. Snapshot prefix: the frame acknowledgement, then the lead (varint, `0` for none, else its zigzag form plus one), then the snapshot bytes; a lead above `63` ends the connection.
- Client: the lead of the newest snapshot received is used once, at the next update; below `1` the update runs two world ticks, above the target plus `3` none, at most one update in 10 other than one tick, the leads arriving meanwhile discarded. The extra tick runs first and repeats the held states of the previous frame without edges; an update without tick runs no world update, keeps the edges of the source for the next frame and still sends its message.
- Start and jump: at each update applying a snapshot, the destination is that snapshot's tick plus one, plus the round trip in ticks rounded up, plus the target; the client tick starts there and, more than 60 ticks away, jumps there, either way: the frames kept are no longer sent, the leads of one round trip plus two snapshot intervals are ignored. The interpolation counts updates, so a two-tick update, an update without tick and a jump each move it by one update.
- API: `ClientWorld.setTargetInputLead(ticks)` in `[0, MAX_TARGET_INPUT_LEAD]` (`10`), `getTargetInputLead()` (`DEFAULT_TARGET_INPUT_LEAD`, `2`), `getInputLead()` (`NO_LEAD` before any), `getDoubleUpdates()`, `getSkippedUpdates()`, `getJumps()` (these four on `ClientWorld.getStats()` since ADR-0474).
- Allocation: none, the clients pacing during the measured rounds of `ReplicationAllocationTest.testInputFrames`.
- Tests: `TickAlignmentTest` (the pacing decisions and spacing, the jump, the frames of two-tick and no-tick updates, the inbox, latency changes from 0.05 s to 0.2 s and back on a link without loss with no late frame once realigned and the presentation tick counted in updates, a client and a server stalled 90 steps), `PlayerInputTest.testLead`, `BaselineTest.testSnapshotCodecLead`, `InputConvergenceTest` (after 300 ticks of alignment at most one tick in 100 with a late frame, at most 3 ticks in a row missing their frame; measured 0 to 9 late frames per player in 2,900 ticks, 46 to 3,215 over the run before this batch), `ReplicationAllocationTest`, `TickAlignmentExampleTest` (a guest on the LAN of `ReplicationExample` with a target of 10 ticks reported a lead of 10, then lowered to 0: 7 updates without tick, lead 2, no two-tick update, no jump); no new JDK API, so the device test `MultiplayerTest` is unchanged.
- Limitations: under loss and jitter late frames are bounded, not removed; the jump destination uses the smoothed round trip, which a stall inflates (a client stalled 90 steps lands about 50 ticks too early and skips back over some 400 steps); after a backward jump the server holds the player's input until the client tick passes the newest frame it took.

Batch 6 (2026-12-01), prediction, replay and snap, with the example `PredictionExample` and its API-index row. The details this page leaves to the batch follow [`ADR-0128`](../decisions/0128-multiplayer-prediction-replay-and-snap.md) (owner answers and delegation of the batch):

- Predicted objects: an object of a predicted type owned by the local player (`NetworkClient.getPlayerId()`) carries no `NetProxy`, so the client systems excluding `getProxies()` simulate it with `getInput()`; the interpolation leaves it out. The applier creates it without the marker and removes or adds the marker at a change of owner, within its flush; the object keeps its ECS ID.
- History: the package-private `PredictionHistory` of the client world, 64 slots (`ClientWorld.PREDICTION_HISTORY`): after each world update once the client tick started, the frame and, by ascending network id, the network id, trait mask and trait bytes of each predicted object (the layout of a snapshot object after its type and owner). A two-tick update records both ticks, an update without tick nothing; a start or a jump clears it; the ticks kept are consecutive.
- Snapshot: checked, then the client tick starts or jumps, then, `T` kept, every predicted object of the snapshot is compared with the state of `T` together (count, network ids, masks, bytes). Equal: the predicted objects are left as they are. Different: they take the server values of `T` (`getCorrections()`), then each tick from `T + 1` to the last tick run is updated again with its recorded frame as `getFrame()` driving `getInput()`, while `isReplaying()` is `true`, and recorded again; nothing is sent, the source is not read, the proxies hold the snapshot values. `T` not kept: the server values without replay (`getSnaps()`, when the snapshot holds a predicted object).
- API: `ClientWorld.isReplaying()`, `getCorrections()`, `getSnaps()` (both on `ClientWorld.getStats()` since ADR-0474), `PREDICTION_HISTORY`; a game system skips its sounds and effects while `isReplaying()`.
- Allocation: none in steady state for recording, comparing, correcting and replaying (`ReplicationAllocationTest.testPrediction`).
- Tests: `PredictionHistoryTest`, `PredictionTest` (the marker and the owner changes, no correction on a link without loss with the positions equal tick for tick, a push only the server applies corrected once with each later tick replayed once, a snap beyond the history after a 56-step server stall, the snap of a jump either way, a predicted avatar ending at the server position exactly on three seeds of the convergence conditions: 3 to 8 corrections and 54 to 145 replayed ticks in 1,800 steps), `ReplicationAllocationTest`, `PredictionExampleTest` (the sprinter moving on the client in the update its stick moves and on the server 7 steps later, 1 correction for a gust, 6 jump sounds for 6 jumps, both at 8.411603137302805 m); no new JDK API, so the device test `MultiplayerTest` is unchanged.
- Limitations: a correction moves the predicted object at once (visual smoothing is out of scope); prediction is exact with exact codecs only; a replay runs every client system for up to 63 ticks in one update.

Batch 7 (2026-12-01), the standard codecs, `Host`, world epochs and the allocation check of every per-step path, with the examples `PlatformerExample` and `OrdersExample` and their API-index rows. The details this page leaves to the batch follow [`ADR-0130`](../decisions/0130-multiplayer-standard-codecs-host-and-world-epochs.md) (owner answers and delegation of the batch):

- `StandardCodecs`: six public `ReplicatedTrait` constants, `TRANSFORMABLE` (position, previous position and size, 48 bytes, the positions interpolated linearly), `MOVABLE` (velocity and maximum speed), `GRAVITY` (acceleration and terminal velocity), `JUMPABLE` (impulse, coyote time, jump buffer, cut factor and one flag byte: variable height, grounded, jump held; the jump state `JumpSystem` counts down has no setter and is not replicated), `COLLIDABLE` (size, offset, layer, mask, trigger) and `LIFETIME` (remaining duration), ids `lionengine:transformable` to `lionengine:lifetime`; every `double` exact; a value the trait refuses or documents as finite and is not fails the reader. The `multiplayer` test JAR publishes the contract suite `TraitCodecContract<T>` (same bytes for the same values, exact round trip into another instance, invalid encodings failing the reader, interpolation at `0` and `1` giving the endpoints byte for byte), bound to each standard codec.
- `Host`: `new Host(serverConfig, playerName, transport, time, platform)`, the configuration of the host client derived with `ServerConfig.toClient` (ADR-0466); it creates the server on the transport, its own loopback link added as the host transport and the host player's client, connected at once (the first player, `getPlayerId()`); it holds `platform.getCapability(MulticastLock.class)`, when there is one, until `close()`. `attach(serverWorld, serverSchema, hostWorld, hostSchema)` starts a level with the next world epoch (the previous worlds closed), `detach()` ends it, `update(stepSeconds)` runs the server world then the host's client world (the sessions alone without a level); `getServerWorld()`, `getClientWorld()`, `getServer()`, `getClient()`. The module now depends on `platform-api` (ADR-0117).
- World epochs: a varint at the start of the snapshot prefix, before the frame acknowledgement and the lead; `ServerWorld(world, server, schema, epoch)` and `ClientWorld(world, client, schema, epoch)` (`ServerWorld.FIRST_EPOCH`, `0`, without one), `getEpoch()`; the game carries the epoch in its level-change and join messages; a snapshot of another epoch is dropped whole and counted by `getForeignSnapshots()` (on `ClientWorld.getStats()` since ADR-0474). A dedicated server is a `ServerWorld` updated by a scene of the game loop on the headless platform (`DedicatedServerTest`: a paused loop runs no tick and the player times out).
- Allocation: none in steady state for a host, a remote player under latency and loss and a player of another epoch, with the standard codecs, prediction and interpolation (`HostAllocationTest`); `ReplicationAllocationTest` unchanged.
- Tests: the codec suite on the six standard codecs, `HostTest`, `EpochTest`, `BaselineTest.testSnapshotCodecEpoch`, `HostAllocationTest`, `PlatformerExampleTest` (a host and a guest at 0.08 s and 10 % loss: the guest's jumper moving on its client in the update its stick moves and on the server 11 steps later, one correction per client, both clients at the server positions exactly at rest, the lock held then released), `OrdersExampleTest` (the RTS scenario: 1,000 units of two players, 10 orders applied as commands and 1 refused, every unit at the server position exactly once settled; the complete snapshot is 53,881 bytes, 46 fragments), `DedicatedServerTest`; the convergence suites unchanged. No new JDK API, so the device test `MultiplayerTest` is unchanged.
- Limitations: the `Jumpable` step state is not replicated, so a correction inside a coyote or buffer window replays with the client's own countdowns; the input messages carry no epoch, so frames of a client still in the previous level reach the new server world during a level change; the snapshot size and encode time of 1,000 objects are measured by `OrdersExample`, not reported by the trend job yet.

## Lifecycle and concurrency

The game builds the schema at startup, creates the session (`network`), then a `ServerWorld` or `ClientWorld` per level, calls its `update` once per step on the runtime thread, and closes it at the end of the level (the session stays open); a hosting game does the same through `Host` (`attach`, `update`, `detach`, `close`). Not thread-safe.

## Units and Android/DEX compatibility

World units of ADR-0013 (meters, seconds, m/s); ticks are `int`; interpolation ratios dimensionless. Pure Java on top of `network`, `ecs`, `traits`, `input-api` and `platform-api` (the `MulticastLock` capability held by `Host`); no new JDK API beyond those of `network`; no `java.util.function`, `Optional` or streams (ADR-0037). Verified with the Android job like every shared module (ADR-0044).

## Dependencies

`multiplayer` on `network`, `ecs`, `traits`, `input-api`, `platform-api` (batch 7, ADR-0117: the `MulticastLock` capability, no frontend type), `core`, and `dynamics` as an optional dependency for `DynamicsCodecs` alone (ADR-0466). Forbidden: `runtime`, any platform implementation, render or `camera` module; any dependency of another module on `multiplayer`.

## Tests

- Unit tests: codec round trips, content hash changes with any registration change, delta encoding and decoding against a baseline, baseline selection and fallback to complete, removal by absence, network id mapping, input frame encoding and quantization, missing and late frame rules, pacing decisions, prediction comparison, replay, snap, epoch filtering, the client structural rule.
- Contract tests (`multiplayer` test JAR, ADR-0045): a codec suite (write then read gives equal bytes; interpolation at 0 and 1 gives the endpoints) run on every standard codec.
- Integration tests: **convergence suite** — a server and two clients over `ConditionedTransport` (latency 0.1 s, jitter 0.03 s, loss 0.2, duplication 0.05, reordering 0.1, fixed seeds), 3,000 ticks with objects created, moved and removed: after every applied snapshot, each proxy's traits equal the server's values of that tick and no object exists on one side only; a predicted avatar under the same conditions ends at the server's position; an RTS scenario with 1,000 replicated units and orders as commands.
- Performance tests: allocation check of the per-step paths; snapshot size and encode time for 1,000 objects reported by the trend job.

2026-12-22, review ([ADR-0466](../decisions/0466-what-a-peer-can-make-a-server-do.md)): `ServerWorld.update` refuses a step more than 1 % away from the rate its configuration announces; an invalid snapshot makes the client leave with `PROTOCOL_ERROR`, its world kept, a codec that reads a wrong length still throwing; the listener of the oversized snapshots is called once every snapshot is sent, so it may kick; `Host` takes the name of its player; `RIGID_BODY` is in `DynamicsCodecs`, and `dynamics` is an optional dependency. A snapshot is sorted with `Sorts` of `core`, its order unchanged ([ADR-0471](../decisions/0471-shared-helpers-adopted-and-the-file-header-declared-once.md)). Tests: `ServerWorldTest.testStepRate`, `ClientWorldTest.testInvalidSnapshot` and `testInvalidDelta`, `DeltaReplicationTest.testKickFromListener`, `HostTest`.

2026-12-23, follow-up of the review ([ADR-0474](../decisions/0474-joins-challenged-with-a-cookie-and-one-address-per-stream-peer.md), owner answers to `OQ-285` and `OQ-318`): `ClientWorld.hasStepRateMismatch()` and one warning per connection tell a client whose loop runs more than 1 % away from the step rate of its server (example `StepRateExample`); the eight counters are in `ClientWorldStats`, given by `ClientWorld.getStats()`; the client step is measured by `ClientStepBenchmarkTest` (tag `benchmark`, about 120 µs for 500 moving objects), and the three readers of a snapshot stay. The pinned results of `InterpolationExample`, `PlatformerExample`, `PredictionExample` and `TickAlignmentExample` moved with the longer join. Tests: `StepRateTest`, `StepRateExampleTest`. Editor impact: none.

## Acceptance criteria

- [x] Requirements `REQ-MP-004` to `REQ-MP-015` and `REQ-STD-011` verified.
- [x] Automated tests added and passing, convergence suite included; complete Javadoc (units, thread, which side may call what).
- [x] Headless examples (platformer with prediction, RTS orders) and `api-index.md` entries.
- [x] No forbidden coupling; Android/DEX compatibility verified.

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 240
phase: 5
modules: `multiplayer`, `traits`
requirements: REQ-MP-004 to REQ-MP-015, REQ-STD-011
batches: 7
done: 1 (2026-12-01, ADR-0113), 2 (2026-12-01, ADR-0115), 3 (2026-12-01, ADR-0118), 4 (2026-12-01, ADR-0123), 5 (2026-12-01, ADR-0125), 6 (2026-12-01, ADR-0128), 7 (2026-12-01, ADR-0130)
remaining: none
-->
