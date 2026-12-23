# Feature: playtest bots of the editor (the later phase of the editor)

**Status: VALIDATED** (written on 2026-12-16; the owner chose the same day the four options marked "Decided" in "Decisions of the owner": a game hook run by the editor, a JSON timeline of actions, probes and expectations in the report, Fox Hop's meadow first). What [ADR-0337](../decisions/0337-agent-surface-of-the-editor.md) decision 3, [ADR-0024](../decisions/0024-determinism-performance-budgets-and-desktop-support.md) decision 1, the ADRs of the editor this page reuses and `REQ-EDIT-013` state is contractual; the other choices are listed with their options in "Decisions of the owner", taken by the agent from the accepted ADRs, reviewed in the pull request and reversible. The batch that implements a choice records its final names in its ADR, the first one the script format and the report that ADR-0337 decision 3 leaves to a later ADR ([`../../AGENTS.md`](../../AGENTS.md) section 3, point 6).

- Owner: project owner
- Roadmap phase: the later phase of the editor ([`../roadmap.md`](../roadmap.md), "Editor phases E0 to E7", line "later"); the area and its phases are in [`editor.md`](editor.md); it builds on the command line of phase E1 ([`editor-command-line.md`](editor-command-line.md)), the views and pictures of phases E3 and E7 ([`desktop-editor.md`](desktop-editor.md), [`editor-agents.md`](editor-agents.md)) and the level format of phase E5 ([`level-format.md`](level-format.md))
- Affected modules: `editor` (batches 1 and 2); `examples` (batch 1); `showcase` and `showcase-editor` (batch 3); `docs/agent-workflow.md` (batch 2)
- Requirements: `REQ-EDIT-013` (new, validated with this page); kept: `REQ-EDIT-010` (the command line and the agent server), `REQ-EDIT-009` (the editor uses only public engine APIs), `REQ-EDIT-001` (a script is a file of the project, never read by the game)
- Applicable ADRs: [ADR-0337](../decisions/0337-agent-surface-of-the-editor.md) decision 3 (the whole page) and decisions 1 and 2 (the command line and the agent server it extends); [ADR-0024](../decisions/0024-determinism-performance-budgets-and-desktop-support.md) decision 1 (deterministic for a sequence of inputs and steps, a seeded generator owned by the world, inputs through the actions of `input-api`; bit-exact equality between the JVM and Android not promised); [ADR-0017](../decisions/0017-fixed-step-game-loop.md) (the fixed step, 60 updates per second); [ADR-0078](../decisions/0078-ecs-world-random-source-seed-and-reseeding.md) (the seed of a world and `World.reseed`); [ADR-0341](../decisions/0341-command-line-of-the-editor-schema-export-and-validate.md) (the commands, their exit codes, the formats `validate` reads); [ADR-0342](../decisions/0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md) (the game data a launcher gives the registry, among them the actions); [ADR-0199](../decisions/0199-frame-capture-and-png-encoder.md) and [ADR-0414](../decisions/0414-the-command-render-of-the-editor.md) (a frame drawn off screen and written as a PNG); [ADR-0415](../decisions/0415-the-agent-server-of-the-editor.md) and [ADR-0416](../decisions/0416-the-changes-of-the-agent-server.md) (the tools of the agent server)
- Open questions involved: none
- Editor impact: this is the editor; it adds the format `lionengine.playtest` (its schema exported by `schema`, its files checked by `validate`) and no parameter to an engine format

## Objective

An agent building a game checks that a level plays as intended without a person at the controls: it writes an input script (a timeline of the game's actions by step, a seed, the expectations), the editor runs the level of the game headless at the fixed step with that script, and reports each expectation passed or failed with the step and the values of the game, with pictures of the steps asked. Example: in Fox Hop's meadow, holding `runRight` and pressing `jump` at the right steps brings the fox to the den; a gap made one tile wider makes the same script fail at the step the fox falls ([ADR-0337](../decisions/0337-agent-surface-of-the-editor.md) decision 3).

## Out of scope

- Bots that decide by themselves (path search, reinforcement learning, rules reacting to the game, the option "timeline plus rules" of decision 2): a script is a fixed timeline; an agent that needs a reaction runs, reads the report and writes the next script.
- Recording a person's play into a script (the option "recorded sessions" of decision 2): a later batch may add it over `InputState.capture(ActionFrame)` if a game needs it.
- Driving a game already running in a window (the session of phase E6, option C of decision 1).
- The pointer, text input and gamepad connection events: a script holds the actions of the game, digital and analog, nothing else (a game whose play needs the pointer is not covered by this page).
- Equality of a report between the JVM and Android, or between two builds of a game: the same report is promised for the same script, the same build of the game and the same JVM only ([ADR-0024](../decisions/0024-determinism-performance-budgets-and-desktop-support.md) decision 1).
- Sound: a playtest runs without audio.
- A playtest step of the CI: the scripts of a game run in its tests (batch 3), as the other checks of the showcase.

## Expected behavior

### What is fixed already (VALIDATED, ADR-0337 decision 3, ADR-0024 decision 1, REQ-EDIT-013)

- With a fixed step and seeded randomness, an agent runs a level headless with an input script, for example to check that a gap is within reach of the jump.
- The simulation is deterministic for a given sequence of inputs and steps; randomness comes from a seeded generator owned by the world; inputs go through the actions of `input-api`, so they can be recorded and replayed (`ActionFrame`, `InputState.advance(ActionFrame)`).
- The editor uses only public engine APIs and no engine module depends on it (`REQ-EDIT-009`): what the game must give, it gives through its own launcher of the editor, as its formats, actions and pictures today ([ADR-0342](../decisions/0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md)).

### Where a bot runs (decision 1, decided: the game's hook in the editor)

- The editor cannot build the scene of a game: its views run no system of the game ([`level-format.md`](level-format.md) decision 20). A game that can be playtested gives a **playtest hook** to the registry of its launcher (`EditorRegistry`, beside its formats, actions and pictures): from a level file, a seed, a platform and a render backend given by the editor, the hook builds the game's play scene at that level, as the game starts it after its menu, and answers the step, the input and the probes below.
- The editor runs the hook on the platform of its pictures, off screen with `java.awt.headless=true` (the `ViewPlatform` and the AWT renderer of the command `render`, [ADR-0414](../decisions/0414-the-command-render-of-the-editor.md)), on a clock it advances itself: one update step of `1/60` s per step of the script ([ADR-0017](../decisions/0017-fixed-step-game-loop.md)), never the wall clock, and no frame drawn except the steps whose picture is asked.
- The seed: the hook reseeds the random sources the game's play depends on with the seed of the script (`World.reseed`, [ADR-0078](../decisions/0078-ecs-world-random-source-seed-and-reseeding.md)) before the first step; with no seed in the script, the game's own default seed.
- A launcher that gives no hook: the command and the tool answer that the game cannot be playtested (exit code `2`, a tool result marked `isError`).

### The script (decision 2, decided: a JSON timeline; format `lionengine.playtest`, version 1)

A JSON file of the project, written with the formatting of the editor's files, never loaded by the game (`REQ-EDIT-001`); its schema is registered by `editor` as an engine format, so that `schema` exports it and `validate` checks every script of a project with file, line and field ([ADR-0341](../decisions/0341-command-line-of-the-editor-schema-export-and-validate.md)). Example:

```json
{
  "format": "lionengine.playtest",
  "version": 1,
  "level": "levels/meadow.json",
  "seed": 7,
  "steps": 3600,
  "input": [
    { "step": 0, "action": "runRight", "down": true },
    { "step": 95, "action": "jump", "down": true },
    { "step": 125, "action": "jump", "down": false },
    { "step": 300, "action": "stick", "value": 0.5 }
  ],
  "expect": [
    { "probe": "state", "equals": "CLEARED", "by": 3600 },
    { "probe": "x", "atLeast": 12.0, "at": 600 },
    { "probe": "lives", "equals": 3, "always": true }
  ],
  "frames": [ 0, 600 ]
}
```

| Field | Required | Meaning |
|---|---|---|
| `format`, `version` | yes | `"lionengine.playtest"`, `1`; another version is refused (`REQ-DEF-002`) |
| `level` | yes | the resource key of the level, a file of the project the hook builds its scene from |
| `seed` | no | a whole number, the seed of the run (default: the game's own seed) |
| `steps` | yes | the most steps the run takes, in `[1, 216000]` (one hour at 60 steps per second) |
| `input` | no | the events of the timeline, in order of step (default: none, nothing pressed) |
| `expect` | no | the expectations (default: none, the run only reports) |
| `frames` | no | the steps whose picture is drawn, each in `[0, steps]`, at most 16 |

- **An event** has `step` (in `[0, steps)`), `action` (the id of an action the launcher registered, `EditorRegistry.getActions()`), and either `down` (`true` or `false`, a digital action) or `value` (in `[-1, 1]`, an analog action), or `tap: true` (a digital action pressed and released in that step). It applies at the start of its step, before the update, and holds until another event changes it. Two events of one step and one action, a `down` on an analog action or a `value` on a digital one, an unknown action, a step out of range or out of order: the script is invalid, with its field.
- **The input of a step** is built from the timeline as an `ActionFrame` of the game's actions: an action is down from its `down: true` step to its `down: false` step, pressed in the first and released in the second; a `tap` is pressed and released in its step with `isDown` false, as two edges before one step ([`input.md`](input.md)); an analog action keeps its last value. The hook drives the input state of its player with it (`InputState.advance(ActionFrame)`): no device of the platform is read.
- **An expectation** names a `probe` of the game, one comparison (`equals`, a number, a boolean or a text; `atLeast` or `atMost`, a number) and one moment: `at` a step (checked after that step), `by` a step (passed at the first step where it holds, failed after that step if it never held), or `always` (checked after every step, failed at the first step where it does not hold). A probe the game does not declare, or a comparison its type does not allow: the script is invalid.

### The run

1. The script is read and checked against its schema, the actions and the probes of the game; an invalid script runs nothing.
2. The hook builds the play scene of the level with the seed; step `0` is the state before the first update (frames and `at: 0` expectations are taken there).
3. For each step `1` to `steps`: the input of the step (the events of step `n - 1` applied), one update of the game, then the expectations checked and the frames of that step drawn.
4. The run stops after `steps`, or earlier when every expectation is decided (passed or failed, `always` decided only at the end) and no frame remains to draw, or when the hook reports the play ended (the game over or the level left, its probe `ended`, decision 4).
5. The report is written.

### The report (decision 3, decided: probes and expectations)

- **Probes** are the values of the game a script reads, declared by the hook: a name, a type (number, boolean or text), a unit for a number (those of [`../how-the-engine-works.md`](../how-the-engine-works.md) section 10, a position in meters as the level) and a description; their values are written by the run after each step, by the method of their type (`PlaytestRun.read(PlaytestValues)`, [ADR-0469](../decisions/0469-unsaved-work-protected-in-the-workspace-and-the-agent-server.md)); a declared probe the first state does not write is an error naming it, but for an event, `false` until written. A probe may be an **event**, a boolean true in the step it happened (a jump, a coin taken, a life lost), listed in the report with its step. The probe `ended` (boolean) is declared by every hook (decision 4).
- **The report** is a JSON object (format `lionengine.playtest-report`, version 1): the script, the level, the seed, the steps run and why the run stopped (`steps`, `decided`, `ended`), the result (`passed` when every expectation passed, `failed` otherwise), each expectation with its result, the step it was decided at and the value of its probe then, the events with their steps, the value of every probe after the last step, and the pictures written.
- **Pictures**: the frame of the game at each step of `frames`, as `render` draws it (the logical frame of the game, an 8-bit RGBA PNG, [ADR-0199](../decisions/0199-frame-capture-and-png-encoder.md)).
- The same script, build of the game and JVM give the same report, byte for byte (the test of batch 1 runs a script twice).

### The command `playtest` (batch 1)

- Usage: `playtest <script> [--report <file>] [--frames <folder>] <folder>...`: the script found in the project of the folders as `validate` finds its files, run through the hook of the launcher; the report written to `<file>` (default: the standard output), the pictures to `<folder>` as `<script name>-<step>.png` (default: next to the report; none drawn without `--frames` when the report goes to the standard output).
- Exit codes ([ADR-0341](../decisions/0341-command-line-of-the-editor-schema-export-and-validate.md)): `0` every expectation passed; `1` an expectation failed, or the script is invalid (its problems printed as by `validate`, nothing run); `2` a usage, input or output error, or a launcher with no hook, nothing written.

### The agent server (batch 2)

- Two tools join those of [`editor-agents.md`](editor-agents.md): `playtest_probes` (no argument: the actions of the game with their kind, and its probes with their type, unit and description; or the refusal when the launcher gives no hook) and `playtest` (`path` of a script, or `script` the JSON object of a script not saved; the report as a text content, then the pictures as image contents). A script given inline is checked as a file; the level it names is read in its edited state when it is opened in the server, so an agent changes a level, runs a playtest on it, then saves.
- [`../agent-workflow.md`](../agent-workflow.md), "Editing data with the editor", gains how an agent checks a level with a script.

### Fox Hop's meadow (batch 3)

- Fox Hop gives its hook through `FoxHopEditor`: its play scene at a level file, reseeded; the actions it registers already (`runLeft`, `runRight`, `jump`, `stick` and the others).
- Its probes: `x`, `y` (the fox, meters), `grounded` (boolean), `state` (text: `READY`, `PLAYING`, `DYING`, `CLEARED`, `OVER`), `lives`, `health`, `coins`, `score`, `time` (seconds), the events `jump`, `coin`, `stomp`, `hurt`, `bump`, `heart`, `life`, `die`, `clear`, `over`, `splash`, and `ended` (the state `CLEARED` or `OVER`).
- Scripts of the meadow in the data of Fox Hop (`playtests/`): one reaching the den (`state` equals `CLEARED` by its last step), one checking the first gap within reach of the jump (`lives` unchanged and `x` past the gap at a step). The meadow made with a gap one tile wider (a copy, in the test) fails the second script at the step the fox falls.

## Envisaged APIs / contracts

- `editor`: a public interface of the playtest hook and its run, given by a launcher to the registry (`EditorRegistry.setPlaytest`, `getPlaytest`, as `setPictures`); the reader of the script format with its schema; the command `playtest` and the tools `playtest_probes` and `playtest` (package-private, as the other commands and tools). Names and signatures are proposed by batch 1 and reviewed in its pull request.
- `showcase`: Fox Hop's play scene reachable by its editor launcher through a public entry of its package `meadow` (the game's code, not an engine API).

## Batches (order)

1. **The script, the run and the command** (`editor`, `examples`, decisions 1 to 4; `REQ-EDIT-013`). The hook interface and its registration; the format `lionengine.playtest` (reader, schema, registered for `schema` and `validate`); the run (fixed step on a controlled clock, the timeline to `ActionFrame`, the seed, the expectations, the stop, the pictures); the report; the command `playtest`; the ADR that records the script format and the report (ADR-0337 decision 3). Example `PlaytestExample` in `examples` (a small scene of the examples given as a hook: a body moving right and jumping over a gap) with its API-index row. Tests: each field and refusal of the script; the input of a step (held, pressed, released, tap, analog); each expectation kind and moment; each stop; the report of a script twice the same, byte for byte; a picture of a step; each exit code. Depends on: none. Read: this page; ADR-0337, ADR-0024 decision 1, ADR-0078, ADR-0341, ADR-0414; `ActionFrame`, `InputState`, `RandomSource`, `World.reseed`; `RenderCommand`, `ViewPlatform`, `EditorPictures`, `EditorRegistry`; `LevelPictureExample` to copy. Acceptance: `editor playtest` runs the example's script, passing, and a changed script failing with its step. Model Opus, effort `high`.
2. **The agent tools** (`editor`, docs, decision 5). `playtest_probes` and `playtest` in the agent server, the inline script, the level in its edited state, the pictures as image contents; [`../agent-workflow.md`](../agent-workflow.md). Tests over a fake standard input and output: the probes listed, a script run from a file and inline, an edited level run before its save, the refusals (no hook, an invalid script). Depends on: batch 1. Read: this page; ADR-0415, ADR-0416; `AgentTools`, `AgentChanges`, `AgentServerTest`. Acceptance: an agent changes a level and sees a playtest fail through the server. Model Opus, effort `high`.
3. **Fox Hop's meadow** (`showcase`, `showcase-editor`, docs). The hook of Fox Hop and its probes, registered by `FoxHopEditor`; the scripts of the meadow; the Editor area of [`../engine-features.md`](../engine-features.md) and [`../game-development-guide.md`](../game-development-guide.md). Tests in `showcase-editor`: the den reached, the gap within reach, the wider gap failing at its step, the report the same twice; the scripts checked by `validate`. Depends on: batches 1 and 2. Read: this page ("Fox Hop's meadow"); [`../../lionengine-showcase/AGENTS.md`](../../lionengine-showcase/AGENTS.md); Fox Hop's `Game`, `PlayScene`, `Stage`, `LevelTest.testFeasible` (the bot of its tests, whose inputs give the steps of the scripts); `FoxHopEditor`, `FoxHopServeTest`. Acceptance: `FoxHopEditor playtest playtests/meadow-den.json <data>` exits `0`; the wider gap exits `1` with its step. Model Opus, effort `high`.

## Lifecycle and concurrency

- The run is on the thread of the command or of the server, one step after another (no timer, no loop thread): the clock of the platform is advanced by the run, and the hook's scene is updated on that thread as the runtime thread of the game.
- The hook builds a new scene for each run and closes it at the end (its resources, the platform and the backend released), whatever the result; nothing of a run survives into the next one.
- A run never writes a file of the project; the report and the pictures go where the command or the tool says.

## Units and Android/DEX compatibility

- Steps of `1/60` s; probes in the units of [`../how-the-engine-works.md`](../how-the-engine-works.md) section 10 (positions in meters as the level, [ADR-0333](../decisions/0333-engine-native-level-format.md)); analog values in `[-1, 1]`.
- `editor` and `showcase-editor` are desktop only: no Android impact. The game's entry used by its hook is in its shared code but called only by the desktop editor.

## Dependencies

- No new library and no new engine module for `editor` (it has `input-api`, `render-awt` and `platform-api` already).
- Forbidden: an engine module depending on `editor`; a game's release build depending on `editor` (the hook is given by the game's editor launcher, `showcase-editor` for the showcase).

## Tests

- Unit tests: the script reader and its refusals, the timeline to `ActionFrame`, the expectations, the stops, the report, the command (batch 1); the tools over a fake standard input and output (batch 2).
- Integration tests: the example's hook run by the command (batch 1); Fox Hop's meadow scripts in `showcase-editor` (batch 3).
- Determinism: each integration test runs its script twice and compares the reports byte for byte.
- No platform test: everything runs headless.

## Decisions of the owner

Decisions 1 to 3 and the first game were taken by the owner on 2026-12-16; decisions 4 and 5 are taken by the agent from the accepted ADRs, reviewed in the pull request and reversible. The ADR of the batch named records the decision.

1. **Where a bot runs (batch 1).** A: the game gives a playtest hook to its editor launcher; the editor runs it headless with the command `playtest` and the agent tool `playtest`. B: a runner in `test-support` only, agents writing JUnit tests. C: through the session of phase E6, driving a game running in a window. **Decided (owner decision of 2026-12-16): A.**
2. **The script (batch 1).** A: a JSON timeline (`lionengine.playtest`, version 1): level, seed, steps, action events by step, expectations. B: the timeline plus rules reacting to the game's values. C: sessions recorded from a person's play. **Decided (owner decision of 2026-12-16): A.**
3. **The report (batch 1).** A: probes declared by the game, expectations in the script, each passed or failed with its step, exit code `1` on a failure, pictures at the steps asked. B: the final values and the pictures only. C: every probe at every step. **Decided (owner decision of 2026-12-16): A.**
4. **The end of a run (batch 1).** A: the step limit, every expectation decided, or the probe `ended` the hook declares. B: the step limit only. **Taken by the agent (A), reviewed in the pull request and reversible.** an agent does not wait for an hour of steps after the den is reached.
5. **The agent tools (batch 2).** A: `playtest_probes` and `playtest`, a script from a file or inline, the level in its edited state. B: `playtest` on saved files only. **Taken by the agent (A), reviewed in the pull request and reversible.** an agent tries a level change before saving it, as with `render`.
6. **The first game (batch 3).** A: Fox Hop's meadow, whose tests already hold a bot reaching the den. B: an example of `examples` only. **Decided (owner decision of 2026-12-16): A**, with the example of batch 1 for the API index.

## State

Validated on 2026-12-16. Each batch records here what it delivered, with its date, ADR and the gaps it found.

- **Batch 1, done (2026-12-16, [ADR-0420](../decisions/0420-the-playtest-scripts-and-report-of-the-editor.md)).** In `editor`: the public hook `PlaytestGame` (`getProbes`, `start`), its run `PlaytestRun` (`step(ActionFrame)`, `getValue`, `isEnded`, `draw`, `close`), the records `PlaytestContext` and `PlaytestProbe`, `EditorRegistry.setPlaytest` and `getPlaytest`; the format `lionengine.playtest` registered by `EngineExtension` (its schema exported by `schema`, its scripts checked by `validate`); the run, the report `lionengine.playtest-report` and the command `playtest` (package-private). `ViewPlatform` moved from `editor.view` to the root package of `editor`, asked by the owner, so the command line draws the pictures on it. Example `PlaytestExample` in `examples`: a box running and jumping in the meadow of the examples, its scripts `playtest/meadow-exit.json` (passed) and `playtest/meadow-gap.json` (failed at its last step). Tests: `PlaytestCommandTest`, `PlaytestProbeTest`, `PlaytestExampleTest`. Details the page left open and ADR-0420 fixes: the actions of an event and the probes of an expectation are checked only when the launcher gives a hook (`validate` without one checks the form of a script, since the launcher of `ecs` registers actions of its own); a run with no expectation runs every step (the early stop needs at least one expectation); an `at` or `by` not decided when the play ends fails at the last step run; a picture of a step after the end of the run is not drawn; a value of a probe of another type than declared stops the command with exit `2`.
- **Batch 2, done (2026-12-16, [ADR-0421](../decisions/0421-the-playtest-tools-of-the-agent-server.md)).** The tools `playtest_probes` and `playtest` of the agent server (`AgentPlaytest`, package-private): a script from a file of the project, in its edited state, or given inline as `script`; the level and the files it names read with the documents opened in the server as edited (`EditedProvider`, `Workspace.getEditedResources`), the disk never written; the report as a text then the pictures as image contents (a tool result is now a text and images, `ToolResult`). `PlaytestExample.serve` serves the meadow with its hook. [`../agent-workflow.md`](../agent-workflow.md), "Editing data with the editor", gains "Playtesting a level". Tests: `AgentPlaytestTest`, `PlaytestExampleTest.testServe` (the gap of the meadow widened through `apply`: the script reaching the exit fails, the runner fallen, the level on the disk unchanged). Details the page left open and ADR-0421 fixes: an inline script reads its level from the data file of the project whose key it names; its problems name their field under the request (`$.params.arguments.script...`); the report of the server has `script` `null` inline and the `file` of each picture `null`.
- **Batch 3, done (2026-12-16, [ADR-0422](../decisions/0422-fox-hop-playtest-hook-and-meadow-scripts.md)).** In `showcase`: `ScriptedPlay`, the public entry of the package `meadow` (the play scene of the meadow as the game enters it, stepped with an `ActionFrame` given to the input of the game, `MenuInput.advance`, read through its values, drawn on demand), its files read from the resources of the run then from the folder `common` of the showcase. In `showcase-editor`: the hook `FoxHopPlaytest` with the probes of the page, registered by `FoxHopEditor`. In the data of Fox Hop, `playtests/meadow-den.json` (the den reached at step 2113, `CLEARED` expected by step 2400, the picture of step 2100) and `playtests/meadow-gap.json` (a short hop over the first gap, `lives` 3 always and `x` at least 39 at step 420), their steps taken from the bot of `LevelTest.testFeasible` made to jump over the monsters. Tests: `ScriptedPlayTest`, `FoxHopPlaytestTest` (the den reached and its report the same twice, the gap within reach, the meadow with the gap one tile wider failing the gap script at step 388 where the fox dies in the water, the scripts checked by `validate`). Details the page left open and ADR-0422 fixes: the hook refuses a level other than `levels/meadow.json`; the seed changes nothing, since the rules of the meadow draw no random number; the start of a life is not an event probe; the script of the gap makes a short hop (`jump` held 9 steps), since the full jump of the bot also clears a gap of three tiles.
- 2026-12-22, review ([ADR-0469](../decisions/0469-unsaved-work-protected-in-the-workspace-and-the-agent-server.md)): `PlaytestRun.read(PlaytestValues values)` replaces `getValue(probe)`: the run writes `values.number(name, value)`, `flag` or `text`, without a boxed value or a `switch`. An undeclared name or another type is refused at once, a declared probe missing from the first state ends the run with an error naming it, and an event is `false` unless written in the step, from the first state on ([ADR-0471](../decisions/0471-shared-helpers-adopted-and-the-file-header-declared-once.md): before, a run had to write each event in its first state). Tests `PlaytestValuesTest`.

## Acceptance criteria

- [x] `REQ-EDIT-013` covered (batches 1 to 3).
- [ ] API reviewed in the pull request.
- [x] Automated tests added and passing (`PlaytestCommandTest`, `PlaytestProbeTest`, `PlaytestValuesTest`, `AgentPlaytestTest`, `PlaytestExampleTest`, `ScriptedPlayTest`, `FoxHopPlaytestTest`; full build of pull request #1412, 2026-12-22).
- [x] Complete Javadoc (doclint `all` of the aggregator `pom.xml`, which fails the build).
- [x] Headless example `PlaytestExample`, its rows in `docs/api-index/` and `docs/traceability/`, the `batch-status` block of this page, the area of `docs/engine-features.md` and `docs/agent-workflow.md` updated, then `python3 -I scripts/generate-docs.py` run (ADR-0218).
- [x] No forbidden coupling (`scripts/check-modules.py`).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 498
phase: later (editor)
modules: `editor`, `examples`; batch 3 `showcase`, `showcase-editor`
requirements: REQ-EDIT-013, REQ-EDIT-010
batches: 3
done: 1 to 3
remaining: none
-->
