# ADR-0518 — A battle behind the duel of Crimson Fell

- Status: ACCEPTED
- Date: 2026-12-25
- Decision makers: owner (request of 2026-12-25: "add a distant army fighting each other (immersive battle background)", and its murmur in the same round); agent for the values and the rest below, the details reviewed in the pull request
- Related requirements: `REQ-DOC-001`, `REQ-RT-006`, `REQ-DET-003`
- Open questions resolved: none
- Supersedes / superseded by: completes [ADR-0504](0504-crimson-fell-the-medieval-duel-showcase-and-the-packages-of-its-application.md) (the stage), whose text is unchanged

## Context

The moor of Crimson Fell held two camps, and nobody but the two soldiers. The owner asked for two armies that fight behind them. A background must read at a glance, never repeat itself during a long match, and leave the eye on the duel.

## Decision

1. **Where it is.** Three rows between the standing stones and the forest, one of them on two low rises so that it is seen over the stones. The men are 9 to 13 pixels tall, a tenth of a soldier, and are drawn at their own size at every view, as the forest is. The crimson army is on the left, the azure one on the right, as the soldiers.
2. **How it lives.** `Battle` of `fell.app.stage` plays each row as two files of four companies on each side of a front: they stand apart, charge, clash, until a company gives way, leaves its fallen for 42 s and runs behind the others; the front moves, and they form again. An army tires as it goes forward, so the front comes back and no army ends. Riders charge across, and volleys of arrows go over the ranks, now and then. All of it is drawn from the seed of the match and advanced by its steps: the slow motions slow it.
3. **Its colors** are materials of the palette of the landscape, paler than those of the duel: the hours, the light of the weather and the lightnings reach it without a tint, and it is drawn under the fog and the dust, which hide it. Torches and the tips of the arrows burn at night by their color at that hour alone.
4. **What the scenes tell it.** One call, `Stage.setMood(crimson, azure)`, the ardour of each army in `[0, 1]`: both low, they stand apart; one higher, it gains ground, and cheers from 0.75; one at 0, it flees. A match starts at 0.5 for both, and the battle goes on evenly without a call.
5. **What is heard of it.** `Stage.getBattle()` gives the strength of its noise, which never jumps and which no weather changes, and `Stage.pollCry()` a cry, at least four seconds after the one before: riders who charge, or an army that cheers.
6. **What the scenes do with it** (`FarBattle` of `fell.app`). The mood is set before each step of the stage: 0.2 for both armies while the soldiers walk in; during the fight 0.5 plus or minus 0.15 times the health lead of each soldier, so 0.35 to 0.65; 1 for the army of the winner of a round and 0.2 for the other; 1 and 0 at the end of the match, the losers fleeing; 0.5 for both on a draw. A new match and the menu reset it. After each step the murmur takes `getBattle()` and one cry is read: a charge is a far horn, a cry of an army its cheer, at 0.6 plus 0.4 times the strength of the battle. The cheer of a round won is played by the scenes themselves, once, in place of a cry of that step, the stage keeping silent 4 s after a cry. Behind the menu the battle is even, its murmur and its cries at 0.6 of their level.

## Options considered

- **Taken**: companies of six men in one picture, moved by the rules of a front.
- Hundreds of men, each on his own. Rejected: the cost of a frame and of a step, for men too small to be followed.
- A picture of a battle that loops. Rejected: the loop is seen in a match, and nothing answers the duel.
- Men who shrink as the camera goes back. Rejected: pictures of ten pixels do not scale well, and the far layers around them do not shrink either.

## Consequences

- Positive: the duel is part of a war, and the end of a round is seen and heard behind it.
- Costs: about 0.1 ms a frame with the AWT renderer and about 30 entries; five sheets and one picture more to load.
- Modules and APIs: `showcase` only; no engine change, no dependency. A step and a frame allocate nothing. Android/DEX: nothing new.
- Tests: `BattleTest` (the seed, twenty minutes without an end, the band at each view, the light of each weather, the ardour, the noise), `StageTest`.

## Validation

ACCEPTED, asked by the project owner on 2026-12-25. Checked by the tests above and by captures of every hour and every weather.
