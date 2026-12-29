# ADR-0588 — Nested states in the state machine, instead of behavior trees

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (request of 2026-12-29: behavior trees or nested states, the one that fits the state machine best); agent for everything below, reviewed in the pull request
- Related requirements: `REQ-FSM-002` (created by this decision); kept: `REQ-FSM-001`, `REQ-ANIM-004`, `REQ-PERF-001`
- Open questions resolved: none
- Supersedes / superseded by: none; adds to [ADR-0230](0230-game-ai-a-star-steering-and-state-machines.md) point 3

## Context

The states of a `StateMachine` are flat. What several states share, such as the gravity of a jump and of a fall, or the hit that interrupts everything on the ground, is written in each of them, and each needs its own transitions. Two known answers: states that hold states, or a tree of tasks evaluated at each step.

## Decision

1. **A state may hold others**: `StateMachineBuilder.nest(parent, child)`, at any depth. The states remain the constants of one enum, the machine remains shared and immutable, the track remains one small object per game object.
2. **The track is always in a state that holds no other.** A start, a change or a request that names a holder enters the first state nested in it, down to the last level. `StateMachine.isIn(track, state)` tells whether the state is the current one or holds it, and `getTime(track, state)` the time since a holder was entered.
3. **What is shared is written once.** The handler of a holder runs with those of the states in it; a transition declared from a holder is allowed from every state in it, but the re-entry of one of these, which it declares itself.
4. **The outer state decides first.** Handlers are updated from the outermost to the innermost; the first one that returns a state it is not in makes the change, and the others are not updated in that step. An update still makes at most one change.
5. **Only what changes is left and entered**: `exit` from the innermost, `enter` from the outermost, and the states that hold both ends keep their time.
6. **A machine without nesting is unchanged**, in its behavior and in its cost.

## Options considered

### Behavior trees

Rejected: a second model of behavior beside the first, with its own nodes, running state per object and rules of interruption. A tree is evaluated from its root at each step, so what runs is a result, when the animations, the sounds and the network of a game ask which state an object is in. The two needs behind the request, sharing and interruption, are met by nested states with the handlers, the tracks and the animation states that games use already. A game that scores its choices still does it in the handler of a holder.

### The last state remembered when a holder is entered again

Left out: a track would keep one more state per holder; a game that needs it requests the state it wants.

### Several states at once, one per region

Rejected: two tracks on two machines do it already.

## Consequences

- Positive consequences: a character with ground, air and hurt states, or a guard with calm and alert ones, writes each rule once.
- Costs / constraints: a track allocates the times of its holders at its first start on a machine that nests.
- Impact on modules and APIs: `core`: one method of the builder, two of the machine; `AnimationStates` is unchanged and plays the animation of the innermost state.
- Impact on tests and documentation (including Android/DEX compatibility): plain Java, the same on Android; the feature page of the game AI, the API index and an example.

## Validation

The request is the owner's; the details are reviewed in the pull request.
