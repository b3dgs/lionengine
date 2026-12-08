# ADR-0264 — Game AI batch 6: the showcase on the state machine and the steering

- Status: ACCEPTED
- Date: 2026-12-08
- Decision makers: the owner (answers of 2026-12-08 on the timing of the changes and the crowd of the monsters), the batch within [ADR-0230](0230-game-ai-a-star-steering-and-state-machines.md); reviewed in its pull request
- Related requirements: `REQ-FSM-001`, `REQ-STD-019`, `REQ-STD-020`
- Open questions resolved: none; opened: none
- Supersedes / superseded by: none

## Context

Batch 6 of [`../features/game-ai.md`](../features/game-ai.md), the optional showcase, moves two games onto the types of batches 2, 4 and 5 ([ADR-0235](0235-game-ai-batch-2-state-machine-signatures-and-details.md), [ADR-0255](0255-game-ai-batch-4-steering-signatures-and-details.md), [ADR-0262](0262-game-ai-batch-5-flocking-and-avoidance-signatures-and-details.md)). Grim Hollow's monsters ([ADR-0183](0183-grim-hollow-the-hack-and-slash-showcase.md)) kept a `Mind` with a timer and an if/else chain, walked with `Math.hypot` and pushed each other apart by a velocity of their own; Pearl Puff's jellies ([ADR-0112](0112-pearl-puff-and-the-shared-showcase-package.md)) switched over a `HunterMode` that any rule could set at once. The engine machine applies a change asked from outside at the next update of the track, and its separation fades to nothing at its radius, so both games would change a little. Two points were asked in one round: whether a game keeps its exact behavior or takes the engine's, and the crowd of the monsters. The avoidance of `OQ-242` was not asked: the monsters walk from free cell to free cell along the distances of the grid and do not use `Steering.avoid`.

## Decision

1. **Timing: the engine's (owner, 2026-12-08).** A mind or a mode asked from outside the system of the objects is a `StateMachine.request`, entered at the next update of the track: in Grim Hollow the chase of a monster hit and the death of a monster slain (`Battle`), in Pearl Puff a sea star, the end of its power, a new phase and a jelly eaten (`Round`, `Cast`). The changes of the handlers happen in the update, as before. `Monster.getMind()` and `Hunter.getMode()` tell the request first, so that the rules (`Battle`, `Round`, `EaterSystem`, `Board`) read at once the state the object is about to have. Visible effects, one step of 1/60 s later than before: a heavy monster woken by a blow starts its chase; a jelly whose mode is changed from outside chooses its wish (old `setMode` chose again at once).
2. **Start of the track.** Each object holds its `StateTrack` and the state it starts in; the system starts the track at its first update of the object and updates it in the same step. Before that start, `Monster.ask` and `Hunter.ask` set the state it starts in, so the rules may ask before the system ever ran (`BattleTest` runs without `MonsterSystem`). `Monster.spawn` and `Hunter.restart(mode)` (a new life, the start of a round) clear the track: the object starts again in its state at the next update, a request not yet entered forgotten.
3. **One machine per game, shared.** `MindMachine.MINDS` (`REST`, `WANDER`, `CHASE`, `STRIKE`, `RECOVER`, `DEAD`) and `HunterMachine.MODES` (`HOME`, `LEAVING`, `ACTIVE`, `SCARED`, `RETURNING`) are static constants built once by `StateMachineBuilder`, each in its own class so that the system keeps within the data abstraction coupling of 7. The context of the handlers is the system, which selects the object before each call and gives the moves through package methods. Changes allowed: `REST` to `REST`, `WANDER`, `CHASE`; `WANDER` to `REST`, `CHASE`; `CHASE` to `REST`, `CHASE`, `STRIKE`; `STRIKE` to `RECOVER`, `CHASE`; `RECOVER` to `CHASE`; every mind but `DEAD` to `DEAD`, and nothing out of `DEAD`. `HOME` to `LEAVING`; `LEAVING` to `ACTIVE`, `SCARED`; `ACTIVE` to `ACTIVE`, `SCARED`, `RETURNING`; `SCARED` to `ACTIVE`, `RETURNING`; `RETURNING` to `LEAVING`. `ACTIVE` to `RETURNING` covers a jelly eaten in the step a sea star scared it, its `SCARED` request replaced (the last request wins); `CHASE` to `CHASE` and `ACTIVE` to `ACTIVE` the request of a second blow and of a new phase. A handler that returns its own state stays in it, its time running on.
4. **The time of a mind is the time of its track.** `StateTrack.getTime()` replaces the timer of `Monster`, which keeps only the duration of the current mind, set when it is entered (the rest given at the spawn, the time of a wander, the strike and recovery times of the kind, a random rest at the end of a walk). A mind that goes on is not entered again, so a rest made longer when no place is free to wander to lasts 0.3 s more from the time already spent. The release of a jelly is the time of its `HOME` mode, from the start of its wait, instead of a countdown. The time of a track runs while a monster is stunned, as the old timer did: its handlers return their own state at once while thrown back.
5. **The walk of a monster: the engine steering, the engine separation (owner, 2026-12-08).** Each monster has a `Steerer` with the default settings; its walk is `Steering.arrive` at the place it walks to (the place of a wander, the next cell of its way, or the soldier within 1.6 m), slowing down within 0.12 m (`MonsterSystem.REACHED`, the distance at which a place is reached), plus `Steering.separate` over a `TraitReader` of a query of the living monsters (their `Transformable` and `Monster`, without `Lifetime`, which a slain monster gets), created once with the system. The maximum speed of its `Movable` is the pace of its mind (its walk or its run), and the knock speed while thrown back, so that the clamp of the movement keeps the blow. A corpse stops pushing one step after its burial, its `Lifetime` pending until the flush. The way stays the field of distances over the grid of ADR-0183 (one search from the cell of the soldier serves every monster): no `GridPathFinder`, no avoidance.
6. **The crowd: 1.0 m and a weight of 1.5, not 0.6 m.** The question round proposed the old crowd distance, 0.6 m, as the radius. A separation fades to nothing at its radius, so with 0.6 m it can never hold two monsters 0.6 m apart against their walk toward the soldier. `Tuning.CROWD` is the separation radius, 1.0 m, and `Tuning.CROWD_WEIGHT` its weight against the walk, 1.5: two monsters 0.3 m apart are more than 0.6 m apart a fifth of a second later, and stay within the radius (`MonsterSystemTest.testCrowd`).
7. **The jellies keep their moves on the tiles.** Their wishes chosen once per tile, `Walker` and the distances of the `Maze` are unchanged: a jelly turns only at the center of a tile, which a steering force does not model. The game code that repeats the engine is removed: the timer, `think` and `tick` of `Monster`, the if/else chain of `MonsterSystem`, its walk by hand and its push of the crowd (`CROWD_PUSH`), the `setMode` of `Hunter`, the `switch` of `HunterSystem` and its `rest`, `leave` and `goHome`.

## Options considered

### Timing of a change asked from outside

- **A — the engine's (chosen by the owner).** A request entered at the next update; the rules read the request first. Benefits: the games use the machine as any game does, every change checked against the table. Costs: the steps of decision 1.
- **B — the exact behavior of the games.** A change asked from outside entered at once. Costs: the engine has no call that changes a state outside an update; an extra update would run the handler of the step twice. Rejected.

### Crowd of the monsters

- **A — the engine separation (chosen by the owner).** `Steering.separate` over the living monsters, summed with the walk. Benefits: no push by hand. Costs: the spacing changes a little (decision 6).
- **B — the game's push kept beside the steering.** A velocity of 1.4 m/s added under 0.6 m. Benefits: the exact spacing. Costs: repeats the engine and fights the clamp of the steering. Rejected.

### Radius of the separation

- **0.6 m (proposed in the question round).** Cannot keep two monsters 0.6 m apart (decision 6). Rejected.
- **1.0 m with a weight of 1.5 (chosen).** Keeps them past 0.6 m around the soldier.

## Consequences

- Positive consequences: the minds of the monsters and the modes of the jellies are tables of changes and handlers, a change that does not follow refused; two games show the state machine and the steering of the engine at work.
- Costs / constraints: the one-step delays of decisions 1 and 5; the spacing of a crowd differs a little from the old push.
- Impact on modules and APIs: no engine API changed. Showcase classes `MindMachine` and `HunterMachine` added; `Monster`, `Hunter`, `MonsterSystem`, `HunterSystem`, `Realm` (a `Steerer` storage), `Battle`, `Cast`, `Round` and `Tuning` changed.
- Impact on tests and documentation (including Android/DEX compatibility): `MindMachineTest` (the minds of a goblin in order and their durations: rest, chase, a strike with one blow, recovery, chase, strike; the rest and the wander; a death asked), `HunterMachineTest` (a jelly from the house to the hunt, scared, eaten, back home and out; a mode told at once and entered at the next update; a refused mode; a restart); `MonsterTest`, `BattleTest`, `MonsterSystemTest` and `RoundTest` adapted. The showcase has no allocation test; the machine and the steering allocate nothing (ADR-0235, ADR-0255, ADR-0262). Shared code only, on the APIs of the engine already verified for API 26.

## Validation

Within ADR-0230, the two points answered by the owner on 2026-12-08; the code is reviewed in the pull request of the batch.
