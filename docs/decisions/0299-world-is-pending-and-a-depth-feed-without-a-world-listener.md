# ADR-0299 — A public `World.isPending`, and a depth feed without a listener of its world

- Status: ACCEPTED
- Date: 2026-12-09
- Decision makers: the owner for the new public method of `World` and its use by the feed (answer of 2026-12-09, "Fix 'A public World.isPending' as recommended"); the batch for the details, reviewed in its pull request
- Related requirements: `REQ-ECS-002`, `REQ-DEPTH-004`
- Open questions resolved: none
- Supersedes / superseded by: replaces three details of [ADR-0254](0254-two-and-a-half-d-batch-4-objects-of-a-world-and-examples-signatures-and-details.md), whose body is unchanged: the listener of the world in decision 4 (and the ID that names no object, which stayed attached until `detach`), the allocation of the listener's registration and removal in decision 6, and the closing rule of decision 7 ("a feed that is dropped while its world goes on is cleared first")

## Context

An object of a world is pending from `World.create()` to the flush that ends the step ([ADR-0074](0074-ecs-object-ids-world-creation-removal-and-flush.md) decisions 1 to 4); `World.isAlive(id)` is `false` for it. The world knew the state internally, but its public API did not tell it. To tell an object that waits for its flush from one that lived and is gone, the depth feed `DepthObjects` kept a state per object and registered an `ObjectListener` in its world from the first object attached before its flush until `clear()` (ADR-0254 decision 4). The consequences were an allocation at that registration and at `clear()` (the world replaces its array of listeners at each change), the rule that a feed dropped while its world goes on is cleared first, and one case left to the game: an ID that named no object when attached stayed attached until `detach`. ADR-0254, "Options considered", "A public `World.isPending`", named the direct answer and left it to the owner, who took it on 2026-12-09.

## Decision

1. **`World.isPending(long objectId)`**, public, `@since 11.0.0`: `true` from `create()` until the flush that ends the creation of the object, which makes it alive or, when its removal was recorded before, creates and removes it; `false` for an alive object, for a stale ID (removed by a flush, or of a reused index with an older generation), and for an ID that never named an object of the world (`NO_OBJECT`, a negative value, an index never given, the ID of another world beyond the objects of this one). It never throws and allocates nothing, as `isAlive`. An object whose removal is recorded before its flush is still pending until that flush, and never alive afterwards: the three states of an ID (pending, alive, neither) are exactly those of the object table, and the rule of ADR-0254 decision 4 stays exact. Nothing else of `World` or of the listeners of `ecs` changes.
2. **The feed reads the state from the world.** `DepthObjects` registers no listener. At each `update`, for each attached object: alive, it is placed as before (drawn with its two traits, gone when it was drawn and lost one, hidden otherwise); pending, it waits hidden; neither, it leaves the layer and the feed. Its states shrink to hidden, drawn and gone. The public signatures and the behavior of ADR-0254 decisions 3 and 5 are unchanged, and so is decision 4 for every object of the world, whenever it is removed: after several steps between two frames, or before the flush that would have made it alive.
3. **An ID that names no object when attached** (that of a removed object, or one that never named an object of the world) leaves at the first update, as any object that is neither alive nor pending: the world now tells it apart from a waiting object, so the game no longer has to detach it. `attach` still refuses an ID that is not positive.
4. **Memory and closing.** `attach` allocates only when the arrays of the feed grow; `clear()` allocates nothing; `update` allocates nothing. The feed registers nothing in the world, so it needs no closing whether its world goes on or not; `clear()` stays, to take every attached object out of the layer (and before `DepthLayer.clear()`, the handles belonging to the feed, ADR-0254 decision 5).

## Options considered

### Keeping the listener of ADR-0254

Rejected by the owner's answer: a public query is the direct answer, and the listener cost an allocation, a closing rule and a case left to the game.

### Keeping an ID that names no object attached until `detach`

Rejected: it was kept only because nothing told such an ID apart from a waiting object. With `isPending`, keeping it would be a special case with no reason, and a hidden object the game must remember to detach.

### A state enumeration on `World` (`getState(id)`)

Rejected: a new public type for three values, where a second boolean query beside `isAlive` answers the same, allocates nothing and reads like it.

## Consequences

- Positive consequences: a consumer that holds an ID (a feed, a camera, a network copy) can tell a waiting object from one that is gone without listening to the world; the depth feed costs nothing in its world and can be dropped at any time; an ID of no object leaves by itself.
- Costs / constraints: one more public method of `World`; the feed asks the world one more question per attached object that is not alive at an update.
- Impact on modules and APIs: `ecs`: `World.isPending(long)`; `composition`: `DepthObjects` no longer references `ObjectListener` nor `World.addObjectListener`, same signatures; no new dependency.
- Impact on tests and documentation (including Android/DEX compatibility): `WorldTest` (`isPending` over the life of an object, removed before its flush, a stale ID after reuse, beyond the capacity, foreign IDs), `StateAllocationTest` (no allocation), `DepthObjectsTest` (an ID of no object leaves at the first update, an object that lived several steps between two frames), `DepthObjectsAllocationTest` (attaching before the flush and clearing allocate nothing); the device test `DepthTest` and the depth examples unchanged; `ObjectLifecycleExample` logs the pending state; plain array reads only, native on the Android minimum; the pages `features/ecs.md` and `features/two-and-a-half-d.md`, the API index rows of `World` and of the depth feed, the depth recipe of the game guide.

## Validation

The owner, 2026-12-09, for the public method and its use by the feed; the details are reviewed in the pull request.
