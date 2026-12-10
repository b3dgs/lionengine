# ADR-0315 — Star Moth: two weapons found as bonus drops and the best score hidden on the options page

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: project owner (the explicit request of the review of 2026-12-10, third round: two more player weapons found as a bonus, and the best score no longer overlapping the options); the values the request left open were chosen by the batch and are listed under "Assumptions"
- Related requirements: `REQ-DOC-001`, `REQ-DET-001`, `REQ-ECS-001`, `REQ-UI-001`
- Open questions resolved: none; raised: none
- Supersedes / superseded by: supersedes, in part, decisions 2, 3 and 4 of [ADR-0148](0148-star-moth-the-shooter-showcase.md) as listed in "Decision"; its body is not modified

## Context

The owner played Star Moth again and asked for two more weapons for the moth, obtained as a bonus that foes shot down drop at random, and for the best score not to be drawn over the rows of the options page. [ADR-0148](0148-star-moth-the-shooter-showcase.md) gives the moth one weapon only, the bolts, whose number follows its power, and [ADR-0305](0305-showcase-tuning-from-the-owner-review-of-2026-12-09.md) gave the game an options page of nine rows, the last of which reaches the line of the best score drawn at the bottom of the screen.

## Decision

1. **Three weapons.** The moth has a weapon: the bolts, its base weapon, which are the shot of ADR-0148 unchanged (one, two side by side, or three, by the power; reload 0.2 s; speed 24 m/s; life 0.9 s; one damage), or one of two found weapons, each with a fixed pattern that does not follow the power (the power still counts, and a spark still raises it, for the bolts). Every number is in `Weapon`.
   - The spread: five short orange bullets in a fan ahead, at -24, -12, 0, 12 and 24 degrees, speed 20 m/s, life 0.5 s (a range of 10 m against 21.6 m for the bolts), box 0.5 by 0.2 m, reload 0.32 s, one damage each.
   - The all-round: four green bullets, ahead, up and down ahead at 45 degrees, and straight behind, speed 18 m/s, life 0.8 s, box 0.5 by 0.2 m, reload 0.4 s, two damage each (a rock takes two bullets, a wasp one).
   Each weapon has its own bullet cell and its own icon in the effects sheet (`generate-nebula-assets.py`: cells 15 and 16 for the bullets, 17 to 19 for the icons), a bullet turning to where it flies as the bolts do. The damage of a bullet is the one of its weapon (`Foe.hit(int)`): a foe has the same number of bolts as before, a bullet takes one or two.
2. **Pickups.** A foe shot down drops, with a chance of 12 percent (`Tuning.DROP_CHANCE`), the pickup of the spread or of the all-round, equally likely: the icon of the weapon in a round badge, which drifts to the left at 2.4 m/s and is gone after 10 s (`Sky.addPickup`, collision layer 32, met by the moth only, a `Shot` game trait holding the weapon). When a spark drops at the same place (every eighth foe) the pickup leaves 0.9 m above it. A pickup taken by touching it, even while the moth is safe, switches its weapon at once (the reload is cleared) and is heard (event `EVENT_PICKUP`, the sound of the spark); the same weapon taken again gives 100 points.
3. **Lasting.** A weapon lasts until the moth is hurt: a shield lost brings the bolts back, with the power lost, and so does a new flight. A weapon does not run out with time or ammunition, so the player is never told of a countdown; losing it is the price of a hit, as for the power.
4. **Seeded and deterministic drops.** The drops are drawn from their own generator, `RandomSource(seed + n + salt)` for flight `n` of the stage, never from the generator of the world that draws the waves: the waves of a seed are the same whatever the player shoots down. Two numbers are drawn for every foe shot down, the chance and the weapon (even when nothing drops), so the sequence of drops depends on the seed and on the number of foes shot down only: the same seed drops the same weapons after the same foes on every platform.
5. **Display.** The display shows the icon of the current weapon (24 pixels) and its name under the power, in the language of the player (`weapon.bolt`, `weapon.spread`, `weapon.around` in the six strings files; the name of the all-round being `ALL-ROUND`, `TOUS SENS`, `RADIAL`, `RUNDUM`, `RADIAL`, `RADIALE`).
6. **Best score.** The line of the best score is drawn on the main page only; on the options page, where its rows reach it, it is hidden (`MenuScene.isBestShown`). The best score of the session is kept as before.

Amends: ADR-0148 decision 2 (a moth that has the bolts only: a flight now also has two weapons found), decision 3 (collision layers: the moth meets the foes, the orbs and the sparks, a bolt meets the foes; a fifth layer holds the pickups, 32, and the moth meets it too; the game trait `Shot`) and decision 4 (the display shows the shields, the power, the part of the flight done and the score; it also shows the weapon).

## Assumptions

Values the request left open, taken by the batch and reversible in `Weapon` and `Tuning`:

- Which weapons: a spread and an all-round (ahead, diagonals and behind), the two suggested by the request; their reloads, ranges, bullet speeds and damages.
- A weapon lasts until the moth is hurt, not for a time (the request left the choice).
- The chance of a drop, 12 percent, about one foe in eight, which gives about eight pickups in a flight of 75 s; the weapons equally likely.
- The same weapon taken again gives 100 points, so that a pickup is never wasted; a pickup is also taken while the moth is safe.
- The pickup uses the sound of a spark, there being no sound of its own.
- The power keeps counting for the bolts only: a spark taken with a found weapon raises the power for when the bolts come back.

## Options considered

- A weapon for a time (rejected: a countdown to show, and a weapon lost with no fault of the player; losing it on a hit matches the power).
- A weapon replacing the power of the bolts (rejected: sparks would mean nothing while a found weapon is held).
- Drawing the drops from the generator of the waves (rejected: the waves of a seed would then depend on what the player shoots down).
- Moving the best score on the options page (rejected: the page has nine rows and the request asked to hide it).

## Consequences

- Positive consequences: the shooter has three ways to fight, found in play, and the options page no longer draws two lines over each other.
- Costs / constraints: the effects sheet has a third row; a bullet of the all-round flies behind the moth, so a foe passing it can be hit from behind; the damage of a bullet is read from its weapon, a bullet overlapping two foes in one step still hits both (ADR-0148).
- Impact on modules and APIs: `lionengine-showcase`, package `nebula` only (`Weapon`, `Shot` new; `Sky.addBolt`, `Foe.hit` and `Stage` changed; no public API); no engine module changes.
- Impact on tests and documentation (including Android/DEX compatibility): `StageTest` (patterns, reload, damage, pickup and its loss on a hit, the drift of a pickup, the drops of a seed), `GameTest` (the weapon shown and shot in a flight, the best score hidden on the options page), `StringsTest` and `ShowcaseStringsTest` for the new texts; `docs/engine-features.md`; the menu rows do not move, so the Android test of the menu keeps its coordinates; the code uses no API beyond those already verified on Android.

## Validation

Owner request of the review of 2026-12-10. The tests above run headless; the game was not looked at in a window by this batch (no probe produces an image), the two icons and the bullets were looked at in their sheet.
