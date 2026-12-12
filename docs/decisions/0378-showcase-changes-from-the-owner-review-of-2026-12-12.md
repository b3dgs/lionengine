# ADR-0378 — Showcase changes from the owner review of 2026-12-12

- Status: ACCEPTED
- Date: 2026-12-12
- Decision makers: project owner (the explicit request of 2026-12-12 listing the changes below); the values the request left open were chosen by the agent and are listed under "Assumptions", reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-DOC-001`, `REQ-PLATFORM-004`, `REQ-SAVE-006`, `REQ-DISPLAY-003`
- Open questions resolved: none
- Supersedes / superseded by: supersedes, in part, the points listed in "Decision" in [ADR-0104](0104-showcase-module-and-neon-rally.md), [ADR-0112](0112-pearl-puff-and-the-shared-showcase-package.md), [ADR-0193](0193-save-data-batch-4-showcase-games-keep-their-settings.md) and [ADR-0315](0315-star-moth-two-weapons-found-as-bonus-drops-and-the-best-score-hidden-on-the-options-page.md); their bodies are not modified

## Context

On 2026-12-12 the owner played the showcase games again and asked for: the system cursor hidden in Neon Rally, Pearl Puff and Fox Hop; a mode where the computer plays against itself in Neon Rally (an automatic demo) and a spectator side in Pearl Puff; the menu of Neon Rally lowered to the height of the one of Pearl Puff; a weapon taken in Star Moth shooting at the power the moth has, not at the largest one; and, for every game, the refresh rate in the resolution, a full window on the desktop when no settings were saved, and shorter translations of the settings that did not fit their row (such as `FENETRE SANS BORD`, accented in the game). No engine module changes: the platforms already offer every display mode with its refresh rate, select the mode of a request by its rate, and offer the `SystemCursor` capability (ADR-0272).

## Decision

1. **The cursor.** `ShowcaseGame.setCursorVisible(boolean)` (new, public, final) shows or hides the system cursor where the platform offers `SystemCursor`, and changes nothing elsewhere. Neon Rally and Pearl Puff hide it when their match scene starts and show it again when it ends; Fox Hop does the same with its play scene, except in its development build, where the mouse edits the level (ADR-0215). The menus keep the cursor, the mouse choosing their options. Star Moth uses the same method instead of its own.
2. **Neon Rally, the demo.** The mode option gains a fourth value after two players, `CPU VS CPU` (`Settings.Mode.CPU_VS_CPU`, kept in the settings file by its name): the computer plays both paddles, each with the skill of the difficulty, its own aim error and the serve delay of the computer (0.8 s), player 1 with no smoothness as player 2; the input moves no paddle; the scores are labeled `CPU 1` and `CPU 2`, and no serve hint is shown. A click, `ENTER`, the serve key or `ESCAPE` goes back to the menu at any time; a new match starts 4 s (`Tuning.DEMO_RESTART`) after the end of one. `Opponent` plays the paddle it is given, the side of the paddle (`Paddle.getDirection()`) telling it when the ball comes.
3. **Neon Rally, the menu.** The heading is at 66 pixels and the first row at 86, as in Pearl Puff (they were at 58 and 80); the rows keep their height of 23 pixels.
4. **Pearl Puff, the spectator.** The side option offers the puffer, the jelly and the spectator (`Side`, a new package enum, kept in the settings file as the member `side` by its name, which replaces the boolean `reverse`). As a spectator the game is the reverse mode without players: the computer plays the puffer and every jelly, nobody scores, the band shows no score, and the ready message says that the computer plays both sides (`hud.watch`). The rest follows the reverse mode: the puffer losing its lives gives the next level, the puffer clearing a maze ends the game.
5. **Star Moth, the power of a weapon.** The pattern of a found weapon follows the power of the moth, its full pattern of ADR-0315 at the largest power: the spread shoots 3 bullets at -12, 0 and 12 degrees at power 1, 4 at -18, -6, 6 and 18 degrees at power 2, and 5 at power 3; the all-round shoots ahead and behind at power 1, ahead and up and down ahead at 45 degrees at power 2, and its four bullets at power 3. A spark taken with a found weapon raises its pattern at once.
6. **Refresh rates.** In full screen the resolution option offers one choice per size and refresh rate of the display modes (the depths merged), the largest size first and the fastest rate of a size first, labeled as `1920X1080@60` (`@` is in `GameText.CHARACTERS`); a mode whose rate is unknown keeps the label of its size. The request carries the rate, so the platform sets that mode. The settings file keeps the rate of the full screen as the member `modeRate` of `display`; a file without it keeps the current rate. In a window the size is chosen alone: a window has the rate of the desktop.
7. **A full window first.** `DisplayOptions.desktopRequest(int, int)` (new, public) is the first request of `DesktopLauncher` on both desktop platforms: a full window, which covers the desktop at its size and rate, scaled by whole factors, with a window twice the frame for a later choice of a window. The settings file, read before the platform starts, replaces it when it holds a choice. `initialRequest(int, int)` keeps the start in a window, used by the tests of the games.
8. **Shorter labels.** The screen modes are `WINDOWED`, `BORDERLESS`, `FULL SCREEN` in English and, in the other languages, `FENETRE`, `SANS BORD`, `PLEIN ECRAN` (French, accented in the game); `VENTANA`, `SIN BORDES`, `COMPLETA` (Spanish, under the label `PANTALLA`); `FENSTER`, `RANDLOS`, `VOLLBILD`; `JANELA`, `SEM BORDAS`, `TELA CHEIA`; `FINESTRA`, `SENZA BORDI`, `INTERO` (Italian, under the label `SCHERMO`). The desktop resolution in Portuguese is `DESKTOP`. The menus of Grim Hollow and Bog and Bone are 40 pixels wider and the one of Fox Hop 20 pixels wider (rows from 160 to 480 pixels instead of 180 to 460 and 170 to 470), so that `RESOLUTION` and a resolution such as `3840X2160@240` fit in every language. `DisplayLabelsFitTest` checks the display rows of every game and language in the font of the game, with the markers around the chosen value.

## Options considered

- Hiding the cursor in the menus too (rejected): the mouse chooses the options of every menu, and Star Moth already shows it there.
- A demo started by itself after a time in the menu (rejected): the owner asked for a mode; a mode is chosen, kept and left as the others.
- The spectator as a value of the players (0 players) (rejected): the owner named the side option.
- A refresh rate in a window (rejected): a window cannot choose its rate.
- Keeping a weapon's full pattern and capping its damage by the power (rejected): the owner asked for the pattern of the current power.
- Smaller text for long values (rejected): one text scale per menu keeps the rows even; shorter words and wider menus suffice.

## Consequences

- Positive consequences: no cursor over the play of three games; two games can be watched without playing; the full screen can run at the fastest rate of the monitor; every display label fits.
- Costs / constraints: a settings file of Pearl Puff written before this change loses its side (the member `reverse` is ignored, the default puffer used); a file of any game keeps the fastest rate of its full-screen size until the player chooses another. A first start on the desktop covers the whole screen.
- Impact on modules and APIs: `showcase` only: `ShowcaseGame.setCursorVisible`, `DisplayOptions.desktopRequest`; package classes of `rally`, `reef`, `meadow`, `nebula`, the menu layouts of `meadow`, `hollow` and `bog`; the common strings and the strings of Neon Rally and Pearl Puff in the six languages.
- Impact on tests and documentation (including Android/DEX compatibility): `DisplayOptionsTest` (the full window first, the rates), `DisplayLabelsFitTest` (new), `MatchTest.testDemoPlaysAlone`, `RoundTest.testSpectator`, `StageTest.testWeaponFollowsThePower`, and the tests of the settings and of the games updated; Android: the shared showcase sources use no new Java API, and the Android activity keeps its own first request.

## Assumptions

- The cursor is hidden during play only, not in the menus (decision 1).
- The demo restarts after 4 s and any confirmation leaves it (decision 2); its labels are `CPU 1` and `CPU 2` and their translations.
- The spectator texts: `SPECTATOR`, `SPECTATEUR`, `ESPECTADOR`, `ZUSCHAUER`, `ESPECTADOR`, `SPETTATORE`; the demo mode `CPU VS CPU`, `ORDI CONTRE ORDI`, `CPU CONTRA CPU`, `CPU GEGEN CPU`, `CPU CONTRA CPU`, `CPU CONTRO CPU`.
- The patterns of the weapons at powers 1 and 2 (decision 5).

## Validation

`mvn -B verify` with the tests named above; `python3 -I scripts/check-docs.py`. The look of the menus and the cursor on a real desktop is left to the owner.
