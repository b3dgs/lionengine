# ADR-0516 — Combinations and counterattacks in Crimson Fell

- Status: ACCEPTED
- Date: 2026-12-25
- Decision makers: owner (requests of 2026-12-25: a few basic combinations, attacks in a row such as up, horizontal, down that trigger a special attack, with a slow motion and a flash; a basic counterattack, an attack at the right time after a block, that also gives some endurance back); agent for the sequences, the values and the rest below, the details reviewed in the pull request
- Related requirements: `REQ-DOC-001`, `REQ-RT-006`, `REQ-DET-003`
- Open questions resolved: none
- Supersedes / superseded by: supersedes decision 14 of [ADR-0504](0504-crimson-fell-the-medieval-duel-showcase-and-the-packages-of-its-application.md) in part, "No special move nor combination"; completes its decisions 3 (the rules) and 4 (the computer), whose numbers stand

## Context

In Crimson Fell each attack stood alone: nothing rewarded a player who varied the zones on purpose, nor one who answered at once a blow it had stopped. The rules hold the state of a duel and tell each step what happened (`DuelEvent`); the application draws, sounds and slows the time from them.

## Decision

1. **A combination** (`Combo`) is three zones struck in a row, the third of which becomes a **special attack**. Every weapon has the same four. The first two zones of no two of them are the same, so the third is always known, to the one who strikes and to the one who defends. The factors are those of a plain attack of the same zone.

   | Combination | Zones | Damage | Windup | Endurance | What it does more | Stopped by |
   |---|---|---|---|---|---|---|
   | `SCYTHE` | high, front, low | 1.6 | 1 | 1.4 | the soldier hit staggers for 0.45 s more | a low guard, a hop |
   | `SPLITTER` | low, low, high | 1.15 | 0.95 | 1.3 | breaks a guard, whatever endurance is behind it | a parry only |
   | `LUNGE` | front, low, front | 1.3 | 0.95 | 1.3 | carries the soldier 0.8 m forward during its windup | a front guard |
   | `CRUSHER` | low, front, high | 1.25 | 1 | 1.4 | takes 25 of endurance, from a soldier hit as from its guard | a high guard |

2. **The sequence.** A blow counts when it lands, on the opponent or on its guard. The next attack starts within **0.7 s** of the end of the one before, whose own time is not counted. A miss, a parry, a clash, a hit taken, a guard broken or the end of that time loses the sequence. A third blow that ends no combination leaves the last two as the start of another one.
3. **The special attack** may start as soon as the second blow is over, without waiting for the weapon to come back: a plain attack waits. Without the endurance it costs, the attack is a plain one. It is parried, and clashes, as any other.
4. **A counterattack** is any attack, not a special one, that starts within **0.45 s** of a blow blocked, of which the guard holds the soldier for the first 0.2 s, or within **0.65 s** of a blow parried. Its windup is 0.75 of the plain one, its damage 1.2 times, and it gives **15 of endurance** back when it lands, on the opponent or on its guard. A guard that breaks and a hit taken give no such moment. On an opponent parried, its damage is multiplied with that of a soldier off balance (1.25). It counts as a blow of a sequence.
5. **What the application reads.** `Soldier.getTechnique()` gives the blows landed, how far each combination is, the one that is ready, the time left, the special attack or the counterattack that goes on, and the part left of the moment for a counterattack. `Duel.getFeat` lists the feats of a step (`Feat`, `FeatKind`): a combination ready, a special attack that starts, lands and ends, a counterattack that starts and lands. They are a list beside the events of the blows, which stay as they were, since a feat has a combination and always belongs to the attacker.
6. **The computer.** One number a difficulty, 0.1, 0.4 and 0.75, is its chance to go on with a combination, to take the moment for a counterattack, and to await the special attack of an opponent one blow from it, behind the guard of its zone or a step back from `SPLITTER`. That chance also makes a special attack up to 11 points likelier to be read, and parried.
7. **The balance** is that of the duels of the computer against itself, 1,500 matches for each pair of weapons, a shield with a one-hand weapon. No number of a weapon changed. No weapon wins more than 60 % of its matches against another (63 % before), at each of the three armors. A round of `NORMAL` in leather lasts from 11.6 s with the greataxe to 22.8 s with the sword (13.3 and 26.3 s before). `HARD` beats `NORMAL` in 75 to 94 % of the matches (76 to 94 %). With swords, a round sees about 0.4, 1.2 and 1.5 special attacks start and 1.1, 3 and 5.4 counterattacks (easy, normal, hard); with greataxes 0.1 to 0.3 and 0.5 to 1.6, the rounds being short.
8. **What the scenes make of it.** A special attack that lands flashes the frame in the color of its soldier and slows the time to 0.3 for 0.3 s, which then comes back in 0.25 s, on the curve of [ADR-0515](0515-a-slow-motion-on-the-cuts-of-crimson-fell.md), without a hit stop; in the duel behind the menu too, without the flash. When its blow cuts a part or wins the match, the slow motion of that is played instead. Parried or missed, it has none. A counterattack that lands has a flash of 0.4 and keeps the hit stop of its blow, without a slow motion: there are several a round. The name of the special attack is shouted as it starts, the counterattack as it lands.
9. **Where it is taught.** A page of the menu, "Special moves", lists the zones of each combination and the moment of the counterattack, with what each does; the pause of a match recalls them.

## Options considered

- **Taken**: hits and blocks count, a special attack that changes one thing, a counterattack that is quicker and stronger.
- Only the hits count. Rejected: against a good guard no combination would ever end, and pressing a guard is what `SPLITTER` and `CRUSHER` are for.
- Front, front, front as a combination. Rejected: it rewards the key pressed again and again, the one plan the computer is meant to beat.
- A special attack that waits for the weapon to come back. Tried: the opponent struck first most of the time, and the sequence did not read as one move.
- Windups 1.1 to 1.2 times longer for the special attacks. Tried: a quarter to a third of them landed, too few to be worth learning.
- A combination of its own for each weapon. Left out: four sequences are learned once.
- A counterattack only after a parry. Rejected: the request speaks of a block. The parry keeps a longer moment and an opponent off balance.
- New kinds in `EventKind`. Rejected: they would carry a combination that no other event has.

## Consequences

- Positive: varying the zones has an aim, and a guard an answer; a player sees both come.
- Costs: the rounds are about 13 % shorter. A player who blocks well was already hard to beat for the computer, and is a little more so with the sword.
- Modules and APIs: `showcase` only, the rules of the game; no engine change, no dependency. A step still allocates nothing and the same inputs give the same match. Android/DEX: nothing new.
- Tests: `TechniqueTest` (the sequences, each special attack, the counterattack), `CpuTest` (the balance, the feats by difficulty), `FeatsTest` (what the scenes show, and the slow motion), `MeleeTest`, `DuelTest` and `DuelAllocationTest`.

## Validation

ACCEPTED, asked by the project owner on 2026-12-25. Checked by the tests above and the duels of decision 7.
