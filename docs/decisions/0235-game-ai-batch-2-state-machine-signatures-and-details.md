# ADR-0235 — Game AI batch 2: state machine signatures and details

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: the batch, within [ADR-0230](0230-game-ai-a-star-steering-and-state-machines.md) decision 3; reviewed in its pull request
- Related requirements: `REQ-FSM-001`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

Batch 2 of [`../features/game-ai.md`](../features/game-ai.md) adds the state machine to `core` (ADR-0230 decision 3). The feature page fixes the rules (one shared definition, a track per object, one change per update, a pending request applied first, exit before enter, the refusals) and leaves the signatures and a few details to the batch.

## Decision

1. **Types.** `StateMachine<S extends Enum<S>, C>` (final class: `start(track, context, initial)`, `update(track, context, stepSeconds)`, `request(track, next)`, `isAllowed(from, to)`); `StateMachineBuilder<S extends Enum<S>, C>` (final class, constructor `(Class<S> type)`, `handler(state, handler)`, `allow(from, to)`, `allowAll()`, `build()`), a top-level builder as `StringTableBuilder`; `StateHandler<S extends Enum<S>, C>` (interface of three default methods: `enter(track, context)`, `update(track, context, stepSeconds)` returning the state to have, `exit(track, context)`); `StateTrack<S extends Enum<S>>` (final class, public constructor, `getState`, `getPrevious`, `getRequest`, `getTime` in seconds, `isEntered`, `isStarted`, `clear`; its setters package-private, so that a handler reads the track and only the machine changes it).
2. **Handlers.** A handler receives the track and the context; it requests a change through the machine, which the game holds (a static constant of the kind of object). A state has at most one handler (a second one is refused); a state without one does nothing and keeps itself, as the default methods do. An update handler that returns its current state stays, so re-entry comes only from a request; one that returns `null` is refused as a transition not allowed.
3. **Transitions.** Stored as one `boolean` per pair of states, indexed by the ordinals. `allowAll()` allows every change between two different states, not re-entry, which a game declares with `allow(state, state)` since it runs the exit and the entry again. The builder may go on after `build()`; each machine copies what was declared.
4. **Checks.** A request is checked against the current state when it is made, and again when it is applied: a change returned by a handler in the update where the request was made comes in between. A refusal at either point changes nothing: the request made earlier stays pending, and a change returned by a handler restores the time and the entered flag the update had already advanced. The context may not be `null`, as the feature page says of every argument.
5. **Order of a change.** The request is taken before the exit, so a request made by the exit or the entry handler stays pending for the next update; the exit sees the state left with its time, the entry sees the new state, its previous state, a time of `0` and the entered flag. A handler that throws leaves the track as it was at the throw.
6. **A track started again** by `start` leaves its state without calling its exit, as a new object would; the game calls `clear()` when the trait is recycled.

## Options considered

### The handler requests through the track

Rejected: the track would need the definition to check the transition, or a request not checked until applied, which reports a mistake far from the call that made it.

### A nested `StateMachine.Builder`

Rejected: a call `StateMachine.<Mode, Guard>builder(Mode.class)` needs explicit type arguments in a chain; a top-level builder takes them from `new StateMachineBuilder<Mode, Guard>(Mode.class)` or the diamond, as the other builders of the engine.

## Consequences

- Positive consequences: one immutable definition per kind of object, a few fields per object, no allocation in `start`, `update` and `request`; the order of the calls is tested.
- Costs / constraints: a handler is a class or an anonymous class (three methods), not a lambda.
- Impact on modules and APIs: `core` gains `StateMachine`, `StateMachineBuilder`, `StateHandler` and `StateTrack`; example `StateMachineExample`.
- Impact on tests and documentation (including Android/DEX compatibility): `StateMachineTest` and `StateMachineAllocationTest`; `EnumMap`, arrays and `Math` only, shared code on API 26.

## Validation

Within ADR-0230, accepted by the owner on 2026-12-07; the signatures are reviewed in the pull request of the batch.
