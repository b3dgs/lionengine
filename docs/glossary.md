# Glossary

**Status: VALIDATED — terms used by the requirements, ADRs and code; a new term is added with the decision that introduces it.**

| Term | Meaning |
|---|---|
| Action | A game-level input (for example "jump") bound to one or more physical inputs; game logic reads actions, not devices (ADR-0035). |
| ADR | Architecture Decision Record: a documented architecture decision. |
| Alpha (presentation factor) | `accumulator / step`, in `[0, 1)`: how far the presentation is between the last two simulation steps (ADR-0017). |
| Anchor (joint) | A point of a body held by a joint of the `dynamics` module: given in world meters when the joint is created, then kept in the frame of its body, so that it moves and turns with it (ADR-0239). |
| Animated sprite | A sprite whose frame follows an animator (`AnimatedSprite`), advanced by the update step; rendering only reads it (ADR-0058). |
| Animated tile | A tile of a tileset that shows the frames of an `Animation` (`Tileset.setAnimation`), advanced in game time by `TileMap.update` so that a pause stops it; every cell of the tile shows the same frame with its own orientation, while the collision, the auto-tiling and `get` keep the placed tile (ADR-0229, ADR-0236). |
| Animator | Plays an animation (`Animator`): stopped, playing, paused or finished (`AnimatorState`), advanced by the update step with the time left over carried into the next frame (ADR-0058). |
| Animation | Ordered frames with durations in seconds and a loop mode (`once`, `loop`, `ping-pong`; `Animation` and `AnimationLoop`), built in code or read from a sheet definition; advanced from the simulation update step only (ADR-0003, ADR-0026). |
| Authority (network) | The server's exclusive right to create and remove replicated objects and decide outcomes; clients send only intentions (ADR-0038). |
| Auto-tiling | Rule-based update of a cell's tile from its neighborhood, applied to neighbors when a tile is destroyed; rules are ordered 8-neighbor bitmasks with a care mask (ADR-0028). |
| Backend | Concrete implementation of an abstract service (rendering, audio, resource...). |
| Baseline (snapshot) | The last snapshot a client acknowledged; the next snapshot to that client only carries what changed since it (ADR-0038). |
| Batch | A small, verifiable unit of work (one contract, its tests, its example), specified with the feature template before implementation. |
| Blend mode | How a render command entry is combined with the frame under it (`BlendMode`): `NORMAL` draws it over the frame, `ADDITIVE` adds its light, `MULTIPLY` darkens the frame by its color; `NORMAL` by default, the drawing order unchanged (ADR-0196). |
| Bullet (rigid body) | A dynamic body of the `dynamics` module flagged so that it does not cross a static or kinematic body or a solid tile in one step, however fast it moves: the step finds its time of impact by conservative advancement and moves it only to its first hit (ADR-0233). |
| Camera | Headless view onto the world: view rectangle in world units, zoom, translation, follow, smoothing and shake (ADR-0010). |
| Capability | A feature a platform may or may not provide (gamepad, shaders, audio...), found by a typed optional lookup rather than assumed (ADR-0020). |
| Collision role | What an object does to the movers in the push-out of `CollisionSystem` (`CollisionRole`): `NONE`, detection only, the default; `SOLID`, it blocks them from every side, carries its riders and pushes the movers in its way; `PLATFORM`, a one-way solid that blocks only from above; `PUSHABLE`, a mover that the movers of role `NONE` push on X and stand on, like a crate (ADR-0210). A mover is a non-trigger object of role `NONE` or `PUSHABLE` with a `Movable`. |
| Color matrix | 4 by 5 matrix over red, green, blue and alpha plus offsets (`ColorMatrix`), as Android `ColorMatrix`: the grading part of a color transform, baked on the CPU (ADR-0056). |
| Color transform | Backend-independent description of a sprite's colors (`ColorTransform`): color mapping, grading, mask (silhouette fill), tint and alpha, in that order; tint and alpha per frame when the backend supports them, the rest baked once and cached (ADR-0003, ADR-0056, ADR-0057). |
| Command (network) | A game-defined reliable message from a client expressing an order (for example an RTS move order), validated and applied by the server (ADR-0038). |
| Command buffer | List of deferred structural changes (object and trait add/remove) applied at the flush of a simulation step (ADR-0011). Also, in rendering, the preallocated buffer of render commands (ADR-0026). |
| Component | In ECS, a plain data holder attached to an entity. In this engine a component is called a trait (ADR-0011). |
| Composition module | Optional module `composition`: ready-made scene content (world, views, tile map, music) and the camera follow adapter (ADR-0031). |
| Contact manifold | The contact of two shapes found by `ContactManifold` of `physics`: a unit normal from the first shape toward the second and at most two points, each with its depth and an opaque feature key kept while the same edges touch (ADR-0224). |
| Contact side | The side of an object relative to another from their boxes at the previous positions (`ContactSide`: `ABOVE`, `BELOW`, `LEFT`, `RIGHT`, `INSIDE`), asked by the game in a collision listener or a system, above and below tested first so that a corner is a landing (ADR-0136). |
| Content hash | 32-bit hash of the replication schema and message registrations, compared when a client joins so that incompatible builds cannot play together (ADR-0038). |
| Contract skeleton | Phase 0 batch after the build skeleton that declares, with complete Javadoc and no behavior beyond value types, the cross-module contracts listed in `architecture/interfaces.md` (ADR-0049). |
| Core library desugaring | Android build feature that makes some newer Java library APIs available on older Android versions. |
| Coyote time | The short time, default 0.1 s, during which `JumpSystem` still accepts a jump after the last step an object was seen grounded, for example just after walking off a ledge; counted down by the step in `Jumpable.getCoyoteRemaining()` and consumed by the jump (ADR-0030, ADR-0084). |
| Custom filter | An output filter supplied by a game: `CustomFilter` of `render-api`, with its `OutputFilter` id and `FilterKind` (scaling or post), a fragment shader `ResourceKey`, with an optional vertex shader, and/or a `CpuFilter`, and its parameters (`FilterParameter`), or passes (`FilterPass`), registered explicitly on the render backend (ADR-0033, ADR-0047, ADR-0131, ADR-0135). |
| D8 / R8 | Android tools that convert Java bytecode to DEX (D8) and shrink/optimize it (R8). |
| Debug overlay | The panel of the `debug` module drawn last on the logical frame of a game in development (`DebugOverlay`): frame rate and times, a graph of the last frames against the frame budget, entries and draw calls, heap and allocation per frame, the last log lines; shown and hidden by the game (ADR-0215). |
| Definition file | A JSON data file declaring `"format"` and `"version"` (sprite sheet, tileset, object definition), read by the strict reader of `core` (ADR-0028, ADR-0032). |
| DEX | Dalvik Executable: the bytecode format run by Android. |
| Development profile, player profile | The two profiles of the in-game editor of the planned module `edit-live`: the development profile, in a development build, changes any parameter and places objects, its changes kept as a journal the attached desktop editor may write to the project; the player profile, in a release build, changes only what the game allows (the `player-editable` parameters and the level operations it declares), its changes kept as patches in user storage, never in the game's files (ADR-0335). |
| Display mode | A combination of width and height in pixels, refresh rate in Hz and color depth in bits supported by a display; `0` means unknown or multiple (ADR-0002, ADR-0022). |
| Distance joint | A joint of the `dynamics` module (`DistanceJoint`) that keeps two anchors at a length, rigid or as a spring of a frequency in hertz and a damping ratio: a rope, a rod or a spring (ADR-0239). |
| Distance map | The number of four-neighbour steps from every cell of a grid to a target cell, filled by a breadth-first search of `GridDistances` into an `int[]` of the caller, impassable and unreachable cells marked apart; the way a crowd of monsters walks to the player (ADR-0141). |
| Draw call | One drawing order a render backend gives for the entries of a frame (`RenderBackend.getDrawCalls()`): one `glDrawElements` per batch of quads on OpenGL, one per entry on the CPU renderer, `-1` when the backend does not count (ADR-0215). |
| Easing | A curve from `0` to `1` that shapes a change over time (`Easing`: 11 curves, linear, slow start, slow end, overshoot, bounce), used by tweens, the camera zoom and particles (ADR-0194). |
| ECS | Entity-Component-System: model that stores entities as sets of components processed by systems; the single object model of the engine (ADR-0021). |
| Edge (input) | `pressed` or `released` transition of a digital action, seen by exactly one update step (ADR-0035). |
| Edit document | A definition file or a level opened for editing in the planned module `edit`, with its resource key, format and version, schema, revision number and content hash; every change to it is a group of operations (ADR-0332). |
| Effective result | Immutable value reporting, per field, the requested and the actually applied value of a display or filter request, with a `degraded` flag and a reason (ADR-0006). |
| Engine change request | A need raised by a game that the engine does not cover; filed as a GitHub issue instead of being worked around inside the game (ADR-0023). |
| Entity | In ECS, an identifier grouping components. Called "object" in this engine. |
| Equipment | Named slots declared by the game (`Equipment`), each accepting a list of item categories and holding at most one item whatever its size (ADR-0170, ADR-0176). |
| Extrapolation | Presentation-only prediction of a visual state beyond the last known simulation state; opt-in, never fed back into the simulation (ADR-0017). |
| Filter pass | One pass of a custom filter made of several: `FilterPass` of `render-api`, with its shaders in the engine or the libretro format, its output size (`PassScale`, per axis relative to the source, to the output or absolute), its sampling, a frame-count modulo and an alias; it reads the previous pass and the original frame, the input of the filter (ADR-0135). |
| Flush | Single point at the end of each simulation step where the command buffer is applied and structural events are delivered (ADR-0011, ADR-0030). |
| Focus (interface) | The one widget of a page that directions, `confirm` and the look of the `FOCUSED` state apply to (`Page.getFocus()`): the first focusable widget at each opening of the page, moved by a direction along the axis of the page or by a link, none on a page without focusable widget (ADR-0198, ADR-0201). |
| Frame boundary | Point between two presentations, outside any simulation update; a display or filter change requested while presentations are skipped applies at the next presentation (ADR-0002). |
| Frameskipping | Dropping a presentation (render) when the machine cannot keep up, without dropping simulation computations. |
| Frontend | Adapter to a runtime environment (AWT, OpenGL, Android...). On desktop, `platform-awt` (ADR-0008) and `platform-lwjgl` (ADR-0124) implement `platform-api`; on Android, `platform-android` does (ADR-0114). |
| Game loop | Mechanism that paces updates and rendering: fixed step, accumulator, catch-up, lag cap (ADR-0017). |
| Grounded | The `Jumpable` flag telling that an object stands on solid ground: set by the tile push-out of `CollisionSystem` when a step pushed the object up out of a floor, cleared when it did not and by a jump of `JumpSystem`, which reads it at the next step; the game may set it too (ADR-0030, ADR-0083, ADR-0084). |
| Headless | Execution without a window or real graphics device. |
| Host | A process running the server and one ordinary client (its own player) connected in memory; no dedicated machine needed (ADR-0038). |
| Inbox | Thread-safe bounded FIFO through which platform threads and workers hand events to the runtime thread, delivered at the start of an iteration; a `core` contract, so producers never depend on `runtime` (ADR-0018, ADR-0031, ADR-0040). |
| Input frame | The `input-api` action states of one player for one tick (3 bits per digital action, 16 bits per analog action), sent to the server every tick (ADR-0038). |
| Input lead | How many ticks before its use a client's input frame reaches the server; the client keeps it near 2 ticks (ADR-0038). |
| Interpolation | Presentation-only blend between the last two simulation states with `alpha`; the default presentation (ADR-0017). |
| Interpolation delay | How far in the past a client shows proxies (default two snapshot intervals, 0.1 s), so that it can blend between two received snapshots (ADR-0038). |
| Inventory | A grid of cells holding items (`Inventory`): cell `(0, 0)` top-left, rows downward, at most 4,096 cells; an item covers a rectangle of cells from its top-left cell, two items never share a cell (ADR-0170). |
| Inventory panel | A panel layout placed on the frame (`InventoryPanel`), with an inventory bound to each grid area and an equipment to its slot areas; it owns the images it acquired until it is closed and draws as render commands on one layer (ADR-0171, ADR-0177). |
| Inventory screen | The screen of the inventory interface (`InventoryUi`): its panels in drawing order and the item held by the pointer, picked, placed, poured, exchanged or equipped from the pointer and the presses the game hands it each update, and the tooltip of the item under the pointer; it owns no panel (ADR-0171, ADR-0178, ADR-0179). |
| Island (rigid bodies) | A set of dynamic bodies of the `dynamics` module linked by their contacts (sensors, static and kinematic bodies and tiles never link two): it falls asleep and wakes as a whole (ADR-0233). |
| Item | One entry of an inventory (`Item`): a definition, a count from 1 to its maximum stack, and the attribute values it overrides; in at most one place at a time (ADR-0170). |
| Item definition | The immutable description shared by the items of one kind (`ItemDefinition`): id, name, category, size in cells, maximum stack, optional container grid, quality, attributes, description lines and icon (ADR-0170, ADR-0172). |
| Joint (rigid bodies) | A link between two rigid bodies of the `dynamics` module (`Joint`): a distance, revolute or weld joint, created and removed by the `DynamicsSystem`, solved with the contacts at each step; its two bodies do not collide unless allowed, and it is removed with either of them (ADR-0221, ADR-0239). |
| Jump buffer | The short time, default 0.1 s, during which `JumpSystem` keeps a jump pressed in the air, so that the object jumps at the first step it is seen grounded if that comes in time; counted down by the step in `Jumpable.getBufferRemaining()` and consumed by the jump (ADR-0030, ADR-0084). |
| Level (engine format) | A level in the engine's own format `lionengine.level` of the planned module `level`: size and tile size in meters, tile layers, object layers whose objects name a definition with values checked against its schema, shapes and paths, level properties and references to other engine data; it gives tile maps and data records and creates no object; Tiled and LDtk levels are imported into it (ADR-0333). |
| Lag cap | Maximum real time added to the accumulator in one iteration (default 0.25 s); the excess is dropped and reported (ADR-0017, ADR-0031). |
| Layer and mask (collision) | Two objects collide only if each one's mask includes the other's layer (ADR-0030); both are `int` bit sets, one bit per layer, 32 layers (ADR-0082). |
| LDtk level | A level of a project of the LDtk editor loaded by `LdtkMapLoader` as an `LdtkLevel`: one tile map per layer with tiles, from the bottom layer up, and the entities of its entity layers with their fields (ADR-0229, ADR-0264, ADR-0267). |
| Libretro shader, preset | A shader file of the libretro GLSL format, both stages in one file under `VERTEX` and `FRAGMENT`, with `#pragma parameter` lines, and a `.glslp` preset listing its passes; loaded as a custom filter by `LibretroShaders` of `render-libretro`. The engine ships none; a game records the license of each it uses (ADR-0023, ADR-0135). |
| Log console | A log sink of the `debug` module (`LogConsole`) placed in front of the sink of a log: it keeps the last lines for the debug overlay and gives every message to the next sink (ADR-0215). |
| Logical resolution | Resolution in pixels of the frame the game renders, independent of the output display mode. |
| Long sound | Music or ambient sound, streamed by default, released when no longer needed (ADR-0004, ADR-0027). |
| Network id | `int` identifying a replicated object in a session, assigned by the server from 1 and never reused; clients map it to their local object ID (ADR-0038). |
| Nine-slice image | An image cut by four borders into nine parts (`NineSlice`): the corners drawn at their size times the scale, the edges and the center stretched, so that one image frames a widget of any size (ADR-0222). |
| Normal map | A texture giving for each pixel of an image the direction its surface faces (OpenGL convention: red right, green up, blue toward the viewer), set on a render entry so that the point lights shade it (ADR-0209, ADR-0223). |
| Object ID | Opaque ID of an ECS object: a packed `long`, generation in the high 32 bits, index in the low 32 bits, `0` invalid (ADR-0030). |
| Operation, operation journal | An operation is a JSON Patch operation (RFC 6902: `add`, `remove`, `replace`, `move`, `copy`, `test`) on an edit document, with a JSON Pointer path; a gesture is one group of operations, checked against the schema and undone as one. The journal is a JSON list of groups, each with the key, revision and content hash of the document it applies to, replayed on a changed document only if its `test` operations pass; it carries the changes of an attached desktop editor, of a player and of agents (ADR-0332). |
| One-way platform | A tile of collision `ONE_WAY`, or an object of collision role `PLATFORM`: it holds a mover falling onto it from above and lets it pass from below and from the sides (ADR-0132, ADR-0210). |
| Output filter | Presentation-time image filter (`NONE`, bilinear, `HQ2X`, `HQ3X`, CRT, custom) applied from the logical frame to the output surface; `NONE` samples nearest-neighbor when the frame is scaled. |
| Page (interface) | An ordered list of widgets of one interface screen (`Page`), with an axis, a wrap flag, links and a focus; the screen holds a stack of pages, opened by a button or by the game and closed by `back`, and draws only the top one (ADR-0198, ADR-0201). |
| Panel layout | The areas of an inventory panel (`PanelLayout`): a size in pixels, an optional background image, grid areas (`GridArea`: the top-left corner of a grid, the size of a cell, an optional cell image), slot and button areas (`PanelArea`), ids unique in the panel; built in code or read from a `lionengine.panel` file (ADR-0171, ADR-0177). |
| Parameter schema | The list of the parameters a factory of a definition file declares (`Schema`, `Parameter`, `Unit` of `core`): each with its name, type, default or required, range and step, unit, description and the flags `basic` and `player-editable`; the same declaration reads the value, so the reader, the default, the check, the documentation and the fields of the editor cannot disagree (ADR-0331). A parameter may be a map, an object whose keys are data, and members that exclude each other form a group of alternatives (`Alternatives`), of which an object has one (ADR-0338). |
| Parallax layer | A background image (`ParallaxLayer`) that follows a part of the scroll of the view (its factor), may drift by itself and repeats to cover the frame, so that far layers seem to move slower than near ones (ADR-0136). |
| Particle emitter | A pool of particles of fixed capacity (`ParticleEmitter`), emitted at a rate or in bursts from an area and moved, aged, colored and drawn as its `ParticleDefinition` says, in meters and in game time, nothing allocated after its creation (ADR-0211, ADR-0214). |
| Pending object | An object created during a step and not yet flushed: not alive, but commands may be queued with its ID (ADR-0030). |
| Pivot | Internal location (origin) of a sprite, in pixels from the frame's top-left corner, default the frame center; used for placement, rotation and scaling (ADR-0026). |
| Playlist | Predefined sequence of long sounds; the next starts when the current terminates (ADR-0004). |
| Pocket | A container item: its definition has a grid of its own, and the item owns that `Inventory` (`Item.getContent()`), which never holds another pocket (ADR-0170, ADR-0176). |
| Prediction | A client simulating its own player's objects immediately, before the server confirms; checked against the server's state and corrected by replay (ADR-0038). |
| Presentation geometry | `PresentationGeometry` of `platform-api`: rectangle of the output surface, in device pixels, where the logical frame is presented, with the scale on each axis; computed by the platform from the effective scaling policy at a frame boundary, used by render backends and inverted by input adapters (ADR-0046). |
| Push-out (tile) | The blocking response of objects to solid tiles: each step, `CollisionSystem` moves a non-trigger object with `Movable` out of the overlapping solid boxes of its `ShapeQuery`, X then Y, against its displacement, leaving it exactly touching (ADR-0030, ADR-0083). |
| Provider | A resource source implementation (filesystem, archive, memory, Android assets, class path, stream), searched in a configured order (ADR-0032). |
| Proxy | On a client, a replicated object whose state comes only from snapshots; carries `NetProxy` and is never simulated locally (ADR-0038). |
| Query | Cached view of the objects having all of a set of trait types and none of an exclusion set (ADR-0011). |
| Ray cast | The first contact of a segment, from an origin along a displacement, with a shape (`Ray`, into a `RayHit`: the fraction of the segment, the point, the normal out of the shape met), or with the nearest shape of a `ShapeQuery` (`RayCaster`); touching a shape along its edge is not a contact, as for the strict overlap (ADR-0210). |
| Revolute joint | A joint of the `dynamics` module (`RevoluteJoint`) where two bodies share an anchor and turn about it, a hinge, with optional lower and upper angles in degrees and a motor of a speed in degrees per second and a maximum torque in N·m (ADR-0239). |
| Rider (collision) | A mover whose box at its previous position stood on a moving solid or platform object at its previous position (its bottom at the top within `1e-6` m, overlapping it on X): the object carries it by its displacement, one carrier per step, the first in ascending ID (ADR-0210). |
| Registry | Explicit instance mapping ids `namespace:name` to factories, used to create data-driven types without reflection (ADR-0020, ADR-0032). |
| Reliable-ordered channel | Messages delivered once and in order over UDP by resending until acknowledged (ADR-0039). |
| Repeat (held direction) | The moves of a direction held on an interface screen: one on the step it is first held, then one at the repeat delay (0.4 s) and one at each repeat interval (0.1 s) after it, counted in the seconds given to the updates; the last direction pressed wins (ADR-0198, ADR-0201). |
| Replay (network) | Re-running a client's recent ticks with its recorded input frames after writing the server's state, to correct a misprediction (ADR-0038). |
| Replicated object | An ECS object of the server world mirrored on clients through snapshots; has a network id, a type and an owner (ADR-0038). |
| Resource | Data identified logically, independently of its location. |
| Resource key | Normalized logical path string identifying a resource for every origin (`/` separator, case-sensitive, no leading `/`, no `.` or `..`); used by every module cache (ADR-0007). |
| Rigid body | An object of the optional `dynamics` module (`RigidBody` beside `Transformable`): a static, kinematic or dynamic body with a shape, a mass from a density, an angle in `[0, 360)`, velocities, friction and restitution, moved by the `DynamicsSystem` (ADR-0221, ADR-0227). |
| Round trip | Time for a packet to reach the other side and be acknowledged, in seconds; shown to players as ping (ADR-0039). |
| Runtime | Orchestration of the engine lifecycle and execution: loop, inbox, scenes. |
| Runtime thread | The single thread that owns the loop, the world, the caches and by default rendering (ADR-0018). |
| Save store | The saves of a game kept in one writable provider (`SaveStore`): each file written whole with a backup copy, read with a fallback to the backup, listed and deleted by slot (ADR-0189). |
| Scaling policy | How the logical frame is scaled to the output surface: `FIT` (aspect-preserving, default), `INTEGER` (integer factors only, opt-in) or `STRETCH` (ADR-0006). |
| Scene | Self-contained unit of the running game with a lifecycle (enter, update, render, exit, dispose), composing a world, cameras, a background and music (ADR-0021). |
| Scene flow | Validated state machine linking scene ids by named triggers, optional conditions and transitions `SWITCH`, `PUSH`, `POP`, `EXIT` (ADR-0036). |
| Screen flash | A color laid over the whole frame with a changing opacity (`ScreenFlash`): a flash on a hit, a fade to or from a color between two scenes, advanced by the unscaled frame time so that neither a pause nor a slow motion holds it (ADR-0142). |
| Screen mode | How the application occupies the screen: `WINDOWED`, `FULL_WINDOW` or `FULL_SCREEN`. |
| Seam (cross-module contract) | A contract defined in one module and implemented or used by another; listed per module in `architecture/interfaces.md` (ADR-0049). |
| Sensor (rigid body) | A body of the `dynamics` module whose contacts are reported to the contact listeners and never solved: it slows nothing and wakes nothing (ADR-0233). |
| Session | A network server or client connection set with its players, chat and messages (module `network`, ADR-0039). |
| Shapes | `Shapes` of `render-api`: draws lines, rectangles and circles, outlined or filled, as render command entries of one white pixel it owns, tinted with its color; a shape covers the pixels whose center is inside it (ADR-0197). |
| Sleeping (rigid body) | The state of a dynamic body of the `dynamics` module whose island stayed under the sleep speeds for the sleep time (default `0.01 m/s`, `2 degrees/s`, `0.5 s`): its velocities are `0` and its contacts are no longer solved until a contact, a force, an impulse or a new velocity wakes it (ADR-0233). |
| Slop | The depth of overlap, default `0.005 m`, that the position correction of the `dynamics` solver leaves between resting bodies, so that they keep touching from step to step (ADR-0221, ADR-0227). |
| Slope (tile) | A tile of collision `SLOPE`, a floor whose surface goes straight from a height at its left edge to a height at its right edge, fractions of the tile (`Tileset.setSlope`; the value `Slope` of `physics` in world units); the standard collision lands, climbs and descends movers on it from above only (ADR-0229, ADR-0240, ADR-0263). |
| Sound emitter | `SoundEmitter` of `audio-api`: the pan, the pitch and the optional position in meters of a game object that makes sounds; the voices played through it follow its changes, and a positional one takes its pan and a distance factor of its gain from the listener of the `Audio` (ADR-0213). |
| Short sound | Low-latency sound effect of at most 10 s, cached for heavy reuse; played individually and stopped (ADR-0004, ADR-0033). |
| Simulation step | Fixed duration, in seconds, by which the simulation advances in one update (default 1/60 s, ADR-0017). |
| Slot (system) | `int` giving a system's place in the update order, lower first (ADR-0030, ADR-0034). |
| Snapshot | The absolute values of the replicated objects at one tick, sent by the server to a client, delta-compressed against its baseline (ADR-0038). |
| Sparse set | Storage giving O(1) add, remove and membership and dense iteration; one per trait type (ADR-0011). |
| Spent item | An item whose whole count went into other stacks or was taken: count 0, nowhere, refused by every placement (ADR-0172). |
| Split-screen | Simultaneous presentation of several views/players on one screen. |
| Sprite | Lightweight instance (transform, color transform, pivot, alpha) over a shared immutable source (image + region) (ADR-0003). |
| Sprite sheet | Image grouping several sprite regions as a grid (cell size, columns, rows, optional margin/spacing), giving access to cells by index; sheets are grouped by unique id (ADR-0003). Also written "spritesheet". |
| Sheet group | Sprite sheets held under ids unique in the group (`SheetGroup`), acquired and released together; reference-counted through its handles, the last release frees every image (ADR-0026, REQ-SHEET-002). |
| Stack (item) | An item whose definition has a maximum stack above 1, holding a count of identical items; two items stack when they share the same definition object (ADR-0170, ADR-0172). |
| Standard pipeline | The standard systems in their fixed slot order within one step, `JumpSystem` (1000), `GravitySystem` (2000), `MovementSystem` (3000), `CollisionSystem` (4000), `LifetimeSystem` (5000), after the previous-position capture, with game systems in the ranges between them and the flush at the end (REQ-STD-008, ADR-0034, ADR-0085). |
| State machine | An immutable definition over the constants of an enum (`StateMachine`): the handlers of each state and the allowed transitions, shared by the objects of a kind, each object holding its own `StateTrack`; an update makes at most one change (ADR-0230, ADR-0235). |
| Steering | The movement of an object toward or away from points and neighbours (`Steering`: seek, flee, arrive, pursue, evade, wander, path following, separation, alignment, cohesion, obstacle avoidance), each behavior a wanted change of velocity, their weighted sum applied as an acceleration limited by the `Steerer` trait (ADR-0230, ADR-0255, ADR-0262). |
| String table | The texts of a game in one language by key (`StringTable`), with plural forms chosen by the CLDR rule of the language and placeholders `{0}` to `{9}` and `{n}`, read from a `lionengine.strings` file (ADR-0200). |
| Sweep (collision) | The first contact of a box or a circle moved along a displacement with another box or circle (`Ray.sweepBox`, `Ray.sweepCircle`): the fraction of the move and the center of the moving shape at the contact, so that a fast object cannot cross a thin shape between two steps (ADR-0210). A swept object (`Collidable.setSwept`) is moved by the tile push-out along its sweep and keeps the pairs it crossed during the step. |
| System | In ECS, logic that processes the objects of a query during the update phase, in slot order. |
| Template color mapping | Static transform mapping exact key colors to target colors (`ColorMapping`), producing a cached color variant of one sprite (e.g. team colors); the first part of a color transform, read from the `templates` of a sheet definition (ADR-0026, ADR-0057). |
| Test JAR | The published test sources of a module (Maven classifier `tests`): the fakes and abstract contract suites of its contracts, used in test scope by the modules that depend on it (ADR-0045). |
| Texture atlas | Images packed by the image cache into the shared textures of a few pages (`ImageCache.pack`, `ImageAtlas`), so that sprites of several images in one layer draw without a texture change (ADR-0228). |
| Texture store | `TextureStore` of `render-api`: creates textures from primitive ARGB data shared read-only, prepares and releases them by `int` handle (ADR-0047). |
| Tick | Number of a simulation step in a network session, counted as an `int` from 0 at session start (ADR-0038). |
| Tile | Cell or graphic element of a tileset. |
| Tile contact | A report of the tile push-out that a pass stopped an object against a shape (`TileContactListener.onTileContact`), with the side of the object that met it (`TileSide`: `LEFT`, `RIGHT`, `FLOOR`, `CEILING`) and the shape (ADR-0136). |
| Tile orientation | One of the eight ways a cell draws its tile (`TileOrientation`): a horizontal, a vertical and a diagonal flip, Tiled's three bits, which also give the rotations by 90, 180 and 270 degrees (ADR-0229, ADR-0231). |
| Tilemap | Map organized in cells (single layer first, ADR-0009). |
| Tileset | Sprite sheet whose cells are the tiles of a tile map (`REQ-SHEET-001`). |
| Time scale | Multiplier of elapsed time before it enters the accumulator, in `[0.1, 4.0]`, for slow or fast motion; the step never changes (ADR-0017, ADR-0031). |
| Timer | A delay, a repeating period or a cooldown (`Timer`) that counts the seconds the game gives it, firing once per elapsed period and keeping the remainder; it reads no clock (ADR-0194). |
| Trait | Composable data attached to an ECS object; its logic lives in systems (ADR-0011). |
| Transition (scene) | A link of the scene flow from a scene (or any scene) to a target, selected by a trigger and a condition and applied at the next frame boundary (ADR-0036). |
| Trigger (collision) | A `Collidable` with its trigger flag set: an area that reports the objects entering and leaving it and never blocks (ADR-0030, ADR-0082). |
| Trigger (scene) | Name (for example `finished`, `pause`) passed to the scene flow to request a transition (ADR-0036). |
| Tween | A value moved from one number to another over a duration along an `Easing` (`Tween`), advanced by the seconds the game gives it, reaching exactly its target whatever the split of the time into steps (ADR-0194). |
| UI screen | The object of the `ui` module that a game updates with its `UiInput` and draws (`UiScreen`): its stack of pages, the repeat, the capture of the pointer, the listener, the theme and the `Shapes` of its fills, which it owns until it is closed (ADR-0198, ADR-0201, ADR-0203). |
| Update and render callbacks | `UpdateCallback` (one fixed step, in seconds) and `RenderCallback` (one frame, with `alpha` and the unscaled delta) of `runtime`, wired to the game loop by the application or `composition` (ADR-0040). |
| Variant set | Group of short-sound files; playing it selects one variant or plays several at once (composed sound) (ADR-0027). |
| View | One camera paired with one viewport (ADR-0021); type provided by `composition`. |
| View transform | Per-frame immutable value (`scale`, `offsetX`, `offsetY`) converting world meters to logical-frame pixels (ADR-0029, ADR-0034). |
| Viewport | Rectangle of the logical frame, in pixels, in which a view is presented; it clips and offsets render commands (ADR-0021, ADR-0031). |
| Viewport culling | Drawing only the tiles that intersect the viewport rectangle (plus a margin). |
| Warm starting | Starting the solver of a step from the impulses of the same contact points at the previous step, matched by feature key or by the nearest anchor, so that a stack comes to rest in few iterations (ADR-0221, ADR-0227). |
| Weld joint | A joint of the `dynamics` module (`WeldJoint`) that keeps two bodies at their relative position and angle, as one piece (ADR-0239). |
| Widget | An entry of an interface page (`Widget`): an id unique in its screen, a rectangle in pixels of the frame, a label, a value text, enabled and visible; `Label` and `Button` in batch 1, the value widgets `Toggle`, `Choice` and `Slider` in batch 3, the list `ListBox` of the rows of a `ListRows` source in batch 4 (ADR-0198, ADR-0201, ADR-0207, ADR-0216). |
| Worker task | `WorkerTask` of `core`: one unit of read-and-decode work run by the platform's `WorkerPool`; it reports back through the inbox (ADR-0019, ADR-0040). |
| World | Container owning the objects, traits, queries, systems, flush and seeded random source; hosted by `ecs` (ADR-0021). |
| World epoch | The number of the server world of a level (`ServerWorld.getEpoch()`), carried by every snapshot, so that a client still in another level drops the snapshots of the new one (ADR-0130). |
