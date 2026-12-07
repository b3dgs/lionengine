# ADR-0238 — Game AI batch 3: animation states signatures and details

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: the batch, within [ADR-0230](0230-game-ai-a-star-steering-and-state-machines.md) decision 3; reviewed in its pull request
- Related requirements: `REQ-ANIM-004`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

Batch 3 of [`../features/game-ai.md`](../features/game-ai.md) adds to `graphics` the animations of the states of a state machine (ADR-0230 decision 3), over the `StateMachine` and `StateTrack` of batch 2 ([ADR-0235](0235-game-ai-batch-2-state-machine-signatures-and-details.md)) and the `Animator` and `AnimatedSprite` of [ADR-0058](0058-animator-transitions-finish-and-frame-advance.md), neither changed. The feature page fixes the rules (one immutable definition per kind of object, an animation per state, a next state for a `ONCE` animation only, the play on entry, the request on `FINISHED`, the order of the calls in a step) and leaves the signatures and a few details to the batch.

## Decision

1. **Types.** `AnimationStates<S extends Enum<S>>` (final class: `update(machine, track, animator)` and `update(machine, track, sprite)` over a `StateMachine<S, ?>`, a `StateTrack<S>` and an `Animator` or an `AnimatedSprite`; `getAnimation(state)` and `getNext(state)`, `null` when the state has none); `AnimationStatesBuilder<S extends Enum<S>>` (final class, constructor `(Class<S> type)`, `animation(state, animation)`, `animation(state, animation, next)`, `build()`), a top-level builder as `StateMachineBuilder`. The machine is a wildcard on its context: the animation states only request.
2. **Refusals at build.** A state has at most one animation (a second one is refused); a next state is given only with its animation, which must be `ONCE`, and a `LOOP` or `PING_PONG` animation with a next state is refused when given to the builder, which is then unchanged. A next state may be the state itself: the machine decides whether the re-entry is allowed. The builder may go on after `build()`; each `AnimationStates` copies what was given.
3. **The play on entry.** When the track entered its state in the last call of the machine, the animation of that state is played from its first frame, also when the animator plays it already (a re-entry, or two states sharing an animation). The game calls `update` once after `start` too, so that the initial state is played.
4. **The request of the next state.** When the track did not just enter its state, the state has a next state and the animator is `FINISHED`, the next state is requested; a request already pending is kept, so that a request of the game (a hit, an order) wins over the default return of the animation whatever the order of the calls in the step. The next state is entered two updates of the machine after the update of the animator that finished, its last frame shown one more step. A next state the machine does not allow from the current state is refused by the machine (`IllegalStateException`), with nothing requested.
5. **Checks.** A `null` argument is refused with `IllegalArgumentException`, a track not started with `IllegalStateException`, before anything changes; the `AnimatedSprite` form also refuses, through `AnimatedSprite.play`, an animation whose frames are not frames of the sprite.

## Options considered

### Replace a pending request with the next state

Rejected: the last request wins in the machine, so a request of the game made earlier in the step (a hit on an attacker whose attack just finished) would be lost to the return to idle; keeping it costs one test of `getRequest()`.

### Refuse a next state that is not `ONCE` at `build()`

Rejected: the builder would hold an invalid entry until then and report it far from the call that gave it; the call that gives the next state is refused and leaves the builder unchanged.

### Request the next state in the step the animator finishes

Rejected: the feature page calls the animation states before the update of the animator, which finishes the animation; a game that wants the return one step earlier calls the animation states after the animator, and the play on entry then starts one step later.

## Consequences

- Positive consequences: an object's animation follows its state with no code in the handlers; one immutable definition per kind of object, no allocation in the updates; a state without an animation lets the animation of the state left go on (a short pause, a stun).
- Costs / constraints: the next state is entered two machine updates after the finish; the game keeps the order machine, animation states, animator in each step.
- Impact on modules and APIs: `graphics` gains `AnimationStates` and `AnimationStatesBuilder` (`graphics` → `core`, already a dependency); example `AnimationStatesExample`.
- Impact on tests and documentation (including Android/DEX compatibility): `AnimationStatesTest`, `AnimationStatesAllocationTest`, `AnimationStatesExampleTest`; `EnumMap` only, shared code on API 26.

## Validation

Within ADR-0230, accepted by the owner on 2026-12-07; the signatures are reviewed in the pull request of the batch.
