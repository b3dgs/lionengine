# ADR-0308 — Bog and Bone: posts for every close combat unit

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: the owner (request of 2026-12-10: extend the attack posts to the units that choose their own targets, keep the balance test in its band, record any change of a unit value as [ADR-0272](0272-bog-and-bone-the-real-time-strategy-showcase-and-its-engine-changes.md) decision 15 requires); the rules and values below are the batch's, measured by the tests named, reviewed in its pull request
- Related requirements: `REQ-PATH-003`, `REQ-STD-021`; kept: `REQ-DET-001`
- Open questions resolved: none; opened: none
- Supersedes / superseded by: supersedes, in part, [ADR-0305](0305-showcase-tuning-from-the-owner-review-of-2026-12-09.md) decision 18 (the targets a unit chose itself keep the previous behavior) and decision 19 (for the units on a target they chose), and [ADR-0286](0286-bog-and-bone-batch-4-combat-fog-and-the-end-of-a-match.md) decision 6 (the target chosen and the way to reach a unit, for the close combat units); amends [ADR-0284](0284-bog-and-bone-batch-2-the-economy-and-the-buildings.md) decision 16 only as decision 3 below says

## Context

[ADR-0305](0305-showcase-tuning-from-the-owner-review-of-2026-12-09.md) decision 18 gave a post around its target to every close combat unit ordered to attack (`Posts`: 5 first posts at 0.8 m and 12 waiting posts at 1.6 m around a unit, the cells beside a building), so that a group spreads around its target instead of stacking in its middle; the targets a unit chose itself (a look, an answer, an attack-move) kept their walk to the middle of the target, because the same posts there moved the balance test of the close combat (`BalanceTest.testMelee`, 15 raiders against 12 guards, 100 seeded skirmishes) from 51 / 49 to about 30 / 70. The owner asked on 2026-12-10 for the posts on every fight, the cause of that asymmetry first, a fix of the posts preferred to a change of the units.

Measured on the 100 skirmishes of each set, the share of the time the close combat units of each side spend striking (`ProbeTest` of the batch, not kept):

| Rules | Melee goblins / skeletons | Mix | Strike, raiders / guards |
|---|---|---|---|
| ADR-0305 (no post on a chosen target) | 51 / 49 | 51 / 49 | 54 % / 57 % |
| The ordered rules on every target | 34 / 66 | 43 / 56 (1 draw) | 40 % / 45 % |
| and a strike as soon as in range | 33 / 67 | 36 / 64 | 41 % / 48 % |
| and a turn to a target with a first post left | 34 / 66 | 41 / 59 | 42 % / 46 % |
| and a straight walk to the post | 29 / 70 (1 draw) | 36 / 64 | 43 % / 48 % |
| and a striker on a chosen target stepping aside (this decision) | **50 / 50** | **49 / 51** | 44 % / 47 % |

The cause of the asymmetry is the number of units, not their speed, range or size. The goblins field 15 raiders against 12 guards: more attackers by target, so the raiders are the ones that fill the first posts and wait on the waiting ring (15 % of their time against 9 % for the guards, once they strike as soon as in range), and the ones that must pass the units striking from their posts to reach their own. A striker holding its post does not step aside (ADR-0305 decision 19): it blocks the larger side more; the raiders struck with fewer others on the same target (2.2 against 3.2 before the posts, the guards 1.9 against 2.5), and a side that wins by its numbers loses most when its blows are spread. The speed is not the cause: each side lands the same damage for each step it strikes (110 hit points for 1,000 striking steps on both sides), and the first blows of both come within two steps of each other. The range (0.9 m) and the separation radius (0.8 m) are the same for both.

## Decision

1. **A post for every close combat unit.** Every close combat unit fighting holds a post around its target (`Posts.keep`), on a target given by an order and on a target it chose itself (a look, an answer, an attack-move, a defender). The posts, their values (5 at 0.8 m, 12 at 1.6 m, the cells around a building), their choice (the nearest open post, a margin of 0.5 m) and their order (the order of the minds) are those of ADR-0305 decision 18. A distant unit holds no post.
2. **On a target it chose itself** a unit walks straight to its post when near its target (within 3 m, `Fights.DIRECT`, not round the target as a unit ordered to attack does), and strikes as soon as it is within its range on the way, wherever it stands (the conditions of ADR-0305 decision 18, at its post, alone or held for 0.5 s, stay for the units ordered to attack).
3. **A striker on a target it chose steps aside.** The push of a unit at rest striking a target it chose itself is turned by 45 degrees as for any unit at rest (ADR-0284 decision 16); only a unit ordered to attack striking with a post does not step aside (ADR-0305 decision 19, kept for it).
4. **A unit without a first post turns to another target.** At its look (every 6 steps, `Minds.SCAN`), a close combat soldier, or a unit on an attack-move, fighting a target it chose itself, with no first post, whose target has as many other close combat units alive fighting it as first posts (`Posts.isFull`), turns to the nearest enemy unit it sees within its sight with a first post left, if one; the chase still counts from where it started (`Fight.retarget`). A close combat unit looking for a target takes the nearest enemy with a first post left before the others (units before buildings, ties by the lower id, as ADR-0286 decision 6). A worker fighting the unit that hurt it does not turn.
5. **The paths walk round the posts taken around a building.** At the start of each update of the minds (`Minds.update`, `Fights.markPosts`), the cell of each post a unit alive took around a standing building is noted in the passability; a path search reads such a cell at a cost of 2 instead of 1 (`Ground.POST`, `Ground.FREE`), so that a unit walking to its post goes round the posts of the others instead of through the units standing there. Nine thralls ordered on a crypt from one side (the setting of `SurroundTest.testSurroundBuilding`): the last first blow from 4.75 s to 4.10 s, all still from 4.78 s to 4.27 s; twelve: 7.13 s to 5.77 s; sixteen: 6.95 s to 5.72 s.
6. **No unit value changes.** With decisions 1 to 5 the balance test gives 50 / 50 (melee), 53 / 47 (distant, unchanged) and 49 / 51 (mix), within the band of 40 % to 60 % of ADR-0272 decision 15; every value of the units and buildings stays as [ADR-0286](0286-bog-and-bone-batch-4-combat-fog-and-the-end-of-a-match.md) decision 1 and ADR-0305 set it.
7. **Determinism.** The posts, the turns and the costs are chosen in the order of the units in the minds and in the queries of the board, with no randomness and no iteration of a hash: two runs from the same seed give the same posts and positions (`AutoPostsTest.testPostsOnAttackMove`), as the lockstep of the network play needs.
8. **Tests.** `AutoPostsTest`: six raiders on an attack-move meet a guard, each holds its own post, five on the first posts, the same posts and positions in two runs; a second guard coming near takes the sixth raider, which waited (it fails without decision 4). `GroundTest.testPosts`: the cost of a cell holding a post, and of a free cell. `BalanceTest`, `SurroundTest` and every other test of the showcase pass unchanged.

## Options considered

### The cause and the fix of the asymmetry

- **A fix of the posts** (chosen): decisions 2 to 4, each measured above; together they bring the three sets back to their values without the posts.
- A change of the units (the health of the raider or the guard, within 15 % as ADR-0272 decision 15 allows): it would pay the goblins for a rule that blocks the larger army, and leave the defect for any army that outnumbers its enemy.
- More first posts around a unit (6 or 7): measured 25 / 75 and 28 / 72 in melee, the units fighting the same target barely changed (2.2); the first posts are not the limit.
- Posts taken but the walk to the middle of the target kept: 34 / 66 with the strikers holding their posts, 46 / 54 with them stepping aside; the group then still stacks in the middle of its target.
- A walk to the post only when another unit fighting the target is near, or in front, the strikers holding their posts: 39 / 60 and 34 / 66.
- Only a striker at its post (within 0.25 m) holding it, the others stepping aside: 42 / 58 in melee but 38 / 62 in the mix.

### The time to settle around a building

- **A higher cost of the cells of the posts taken** (chosen): one pass over the units a step, one array of the size of the map, cleared each step.
- A higher cost of the cells where a unit strikes: no gain (the paths are asked before anyone strikes).

## Consequences

- Positive consequences: a group spreads around its target in every fight, as in an attack ordered; a unit that would wait turns to an enemy it can strike; the balance test stays as it was; a crowd settles around a building in less time.
- Costs / constraints: a unit fighting a target it chose itself does not hold its post against a push, as a unit ordered to attack does; a close combat unit looking for a target counts the units fighting each candidate (a pass over the units for each enemy nearer than the best one so far, every 6 steps); one pass over the units and one clear of an array of the map each step for the posts around the buildings.
- Impact on modules and APIs: `showcase` only (`Fights`, `Fight`, `Posts`, `Steer`, `Minds`, `Ground`, package-private); no engine change.
- Impact on tests and documentation (including Android/DEX compatibility): `Math` and `Arrays.fill` only, DEX safe; `features/real-time-strategy.md` and `engine-features.md` change with the batch.

## Assumptions

- The defenders (a soldier at rest answering an attacker, ADR-0286 decision 6) follow the rules of a target chosen itself, a worker included for decisions 1 to 3; a worker answering an attack does not turn to another target (decision 4), since it fights only the unit that hurt it.
- The cost of a cell holding a post, 2, is the smallest whole cost that makes a path go one cell round rather than through; it is not a value of the page.

## Validation

Requested by the owner on 2026-12-10; the measures and the tests above, reviewed in the pull request of the batch.
