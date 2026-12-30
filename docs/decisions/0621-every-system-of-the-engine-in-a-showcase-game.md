# ADR-0621 — Every system of the engine in a showcase game

- Status: ACCEPTED
- Date: 2026-12-30
- Decision makers: owner (request of 2026-12-30: use in the showcase each system no game uses, not all in every game, each game kept simple); agent for everything below, reviewed in the pull request
- Related requirements: `REQ-MAP-026`, `REQ-TEXT-007`, `REQ-L10N-002`, `REQ-AUDIO-002`, `REQ-DYN-006`, `REQ-TWEEN-004`, `REQ-FSM-002`, `REQ-DEBUG-006`, `REQ-NET-019`, `REQ-NET-022`, `REQ-MP-018`, `REQ-DOC-001`
- Open questions resolved: none
- Supersedes / superseded by: none. It replaces the music of Neon Rally in OGG (ADR-0104), the clear sessions of Windfall Ridge (ADR-0576) and the refusal of an attack on a unit that has just left the sight (ADR-0286, ADR-0288) for a distant player.

## Context

Ten systems were used by the examples only: isometric maps, shaped scripts, MP3, bodies of several shapes, sequences of tweens, nested states, the profiler, encrypted sessions, lag compensation and HTTP requests. A complete game shows what a system asks of the rest of a game, on every front-end.

## Decision

1. **One system goes to one game**, the one where it needs the least: no game gets a second menu, a second mode or a new rule to learn for it.
2. **Pearl Puff has an isometric view**, `VIEW` in its options, saved, from above by default. The rules and the keys are those of the view from above: only the maze view changes. A wall is raised by 16 pixels, low enough that no path hides behind it.
3. **Star Moth is played in Arabic, Hebrew and Hindi** beside the six languages. The nine languages are offered by the games that have the texts: the others keep six. The shared texts exist in the nine languages. A TrueType font cut to the characters of these texts (Noto Sans, OFL-1.1) draws them, the bitmap font the others. The menus keep their places: the values stay on the right.
4. **The engine has the plural rules of Hebrew and Hindi**, from CLDR as the others.
5. **The large messages of Star Moth are sequences of tweens**: they fall, hold and fade as one thing.
6. **The monsters of Grim Hollow hold their calm states in one**: resting, wandering and coming home are nested in a state that watches for the soldier.
7. **Fox Hop has a bench**, a body of three boards, on its first bricks, and its `--debug` overlay times each system of its world.
8. **The music of Neon Rally is an MP3 file** of 56 kbit/s. A game finds the decoder by the content of the file.
9. **Copper Coast asks a web server for the score to beat**: a file the website of the engine publishes, with the scores of the computer driver at each difficulty. The request goes when the player chooses the row, never by itself, and sends nothing about the player. Without an answer the row says so, and the game is the same.
10. **A match of Windfall Ridge over the network is encrypted.** The host makes a key when it hosts first and keeps it until the game closes. Both machines show the first characters of its fingerprint before the first turn, for the players to compare by voice: the guest cannot know the key before. Encryption needs the algorithms of the platform, so the launchers of the desktop and of Android open the network play, and a web page has none.
11. **An attack in a network match of Bog and Bone is judged as its player saw it.** A distant player sees the units about 0.1 s late and its order takes the time of the network: a unit clicked at the edge of the fog is often out of sight when the order arrives. The units then go fighting to the place where the player saw it. The place must be one the side still sees, so a modified client learns nothing by it.

## Options considered

### A new game for the ten systems

One more game to keep, and it would show each system alone, as the examples do.

### A table of scores the players write

It needs a service that receives, checks and keeps what players send, and personal data. A published file needs none.

### A bolt aimed at a point in Bog and Bone, judged in the past

A rule, a button, a sound and six texts for one system, in a game that has its orders.

### The key of the host of Windfall Ridge kept in the settings

The guest would recognize a host already met. It is a secret in a file read and changed by hand, for a game played in one room.

## Consequences

- Positive consequences: no system of the engine is used by the examples alone.
- Costs / constraints: two machines play Windfall Ridge together only with this version. The Arabic, Hebrew and Hindi texts were not read by a native speaker. The score to beat is a file: a change of the driver or of the road of Copper Coast that changes its scores changes the file, which a test compares.
- Impact on modules and APIs: `showcase` depends on `audio-codec-mp3`, on the desktop, on Android and in the page; `PluralRule` gives the rules of two more languages. No other engine API. One third-party file, the font, with its provenance.
- Impact on tests and documentation (including Android/DEX compatibility): the tests below; nothing the engine does not already ask of Android.

## Validation

`GameTest.testIsometric` of `reef.app`; `StringsTest.testScripts` and `GameTest.testMessage` of `nebula.app`; `PluralRuleTest`; `MindMachineTest` of `hollow`; `PhysicsTest.testBench` of `meadow` and `DebugTest.testProfiler` of `meadow.app`; the tests of `rally.app`; `TargetsTest` of `coast.app`; `DuelSceneTest` of `ridge.app`; `NetworkTest.testAttackAsSeen` of `bog.app`. Captures of Pearl Puff, Star Moth, Fox Hop and Copper Coast on software OpenGL.
