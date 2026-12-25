# ADR-0515 — A slow motion on the cuts of Crimson Fell

- Status: ACCEPTED
- Date: 2026-12-25
- Decision makers: owner (request of 2026-12-25: a "bullet time" effect when a limb is cut or a head flies, by a lower time scale that makes the cut stronger and is restored after about one second); agent for the values and the rest below, the details reviewed in the pull request
- Related requirements: `REQ-DOC-001`, `REQ-RT-006`, `REQ-DET-003`
- Open questions resolved: none
- Supersedes / superseded by: completes decision 8 of [ADR-0504](0504-crimson-fell-the-medieval-duel-showcase-and-the-packages-of-its-application.md) (the slow motion of the last blow of a match, the hit stop on each blow), whose text is unchanged

## Context

In Crimson Fell the blow that kills a soldier ends the round, and with the gore `FULL` it cuts the head, the weapon arm or a leg. The part left in a few frames: only the last blow of a match was slowed, at a scale of 0.3 for 1.6 s, and the time jumped back to its speed. The owner asked for a slow motion on every cut.

The game loop has a time scale, `LoopControl.setTimeScale`, in `[0.1, 4]`: it multiplies the real time it gives to its fixed steps, and is taken at the start of the next frame. A step keeps its length, so a scale of 0.25 runs 15 steps in a second instead of 60, and the frames between them are drawn from the interpolation of the views. The time given to `Scene.render` stays the real one.

## Decision

1. **The effect** (`SlowMotion` of `fell.app`). At the step that cuts a part, the time scale drops at once to **0.25**, holds for **0.65 s**, then comes back to exactly 1 in **0.35 s** along a smooth step: one second of real time, in which the game advances by about 0.38 s, the time a head takes to rise over its body. Another cut during the effect starts it again.
2. **The scale is that of the loop**, not a factor on the seconds the scene gives to the rules and to the views. Everything a step moves slows by the same scale without a line in each view, and each step stays the same: a match of a seed has the same events at the same steps with the effect and without it.
3. **Its length is counted in real time**, from the time between two frames that `Scene.render` receives, which the scale does not stretch.
4. **What slows**: the soldiers, the parts, the blood and the other particles, the camera and its shakes, the weather, the hours, the bars and the notices, which wait for the cut to be seen, the sounds that a step starts later (the spurt of the wound), and the clock of the round, which is game time; the clock stands anyway, since a cut ends its round. The input is read once in a step: a player still acts, at the pace of the game.
5. **What does not slow**: the music and the loops of the weather, and an effect already started, that of the cut included, which is heard at its first step. No pitch is changed.
6. **A cut has no hit stop.** At this scale a hit stop of 0.14 s lasted three steps, a fifth of a second in which the part did not leave. The other blows keep theirs, a kill without a cut included.
7. **The last blow of a match** uses the same curve, held for 1.25 s, 1.6 s in all as before, with the camera close to the fallen; it stays at every setting of the gore, cut or not, as before.
8. **When there is none.** With the gore `BLOOD` or `OFF` nothing is cut, and the end of a round that is not the last one plays at the normal speed. A pause, a new match and leaving the scene give the scale 1 back at once. The effect is over long before the next round, which opens 3 s of game time after the cut.
9. **The duel behind the menu** has the effect too, since it shows the game. Any action of the player in the menu ends it at once, so that the menu answers at its own speed.

## Options considered

- **Taken**: the time scale of the loop.
- A factor on the seconds the scene gives to the rules and to the views. Rejected: a shorter step is another match, since the rules compare times and places at each step, and the same seed would no longer give the same events; every view and every timer of the scene would need the right seconds.
- Fewer steps chosen by the scene, one in four. Rejected: it is what the loop does, without the interpolation of the frames between two steps.
- The scale of 0.3 that the last blow had, and its jump back to 1. The hold of a cut is less than half as long, so it takes a lower scale to be felt; a return that is eased never shows where it ends.
- The effect on every kill, cut or not. Rejected: the request is about the cuts, and the settings without them are for a player who wants less of it.
- A setting to turn it off. Left out: the setting of the gore already does it.

## Consequences

- Positive: a cut is seen, in a match and behind the menu; the slow motion of the last blow comes back to the normal speed without a jump.
- Costs: each round that ends by a cut lasts about half a second longer.
- Modules and APIs: `showcase` only, one class; no engine change, no dependency. Android/DEX: `java.util.function.DoubleConsumer`, already used by the games.
- Tests: `SlowMotionTest` (the curve, a second cut, the pause, the way out, the settings of the gore, the same events with and without the effect, the menu, no allocation), `PlaySceneTest`.

## Validation

ACCEPTED, asked by the project owner on 2026-12-25. Looked at in a window, matches of the computer against itself: a leg and an arm leave at the first images of the effect and are followed until they fall, a head turns over its body until the time is back, and the notice of the winner comes after it.
