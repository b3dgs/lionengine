# Playtest scripts

A game level run headless by the editor with an input script: a JSON timeline of the game's actions, expectations on the values the game declares, and a report that says which passed, at which step, with pictures of the steps asked. An agent uses it to check that a level plays as intended without a person at the controls.

- State: Available
- Modules: `editor`, `examples`; `showcase`, `showcase-editor` (the scripts of Fox Hop)
- Requirements: `REQ-EDIT-013`, `REQ-EDIT-010`
- Decision records (the reasons, opened by number): ADR-0017, ADR-0024, ADR-0078, ADR-0199, ADR-0337, ADR-0341, ADR-0342, ADR-0414, ADR-0415, ADR-0416, ADR-0420, ADR-0421, ADR-0422, ADR-0433, ADR-0469, ADR-0471

## What it does

- Runs a level of a game off screen, step by step at the fixed step of the game, with the input and the seed of a script.
- Checks each expectation of the script and reports it passed or failed, with the step it was decided at and the value read.
- Draws the frame of the game at the steps asked, as PNG files or as images for an agent.
- Is reached by the command `playtest` of a game's editor launcher, and by the tools `playtest_probes` and `playtest` of the agent server.

## Rules

### The hook of the game

- The editor cannot build the scene of a game. A game that can be playtested gives a `PlaytestGame` to the registry of its launcher: `EditorRegistry.setPlaytest(game)`, never `null`. Without one, the command and the tools refuse.
- `getUpdateRate()` is the number of steps per second of the game's loop, `LoopConfig.DEFAULT_UPDATE_RATE` (`60`) by default. A rate outside `[1, 1000]` refuses the run: `Update rate of the game out of range [1, 1000]: <rate>`. A step of a script is one step of the game at that rate (ADR-0433).
- `getProbes()` declares the values a script reads. `start(context)` builds the play scene at the level of the script, as the game starts it after its menu, and returns a `PlaytestRun`.
- `PlaytestContext` gives the level key, the resources of the project, the seed (`null` when the script has none: the game's own seed), the platform, the render backend and the log. The hook reseeds the random sources its play depends on with the seed (`World.reseed`) before the first step.
- The editor calls `read(values)` and `isEnded()` for the state before the first step, then for each step `step(input)` and the same reads, `draw()` at the steps whose picture is asked, and `close()` once at the end, whatever the result. `step` drives the input state of the player with the frame (`InputState.advance(ActionFrame)`): no device is read.
- A run closes its scene, not the platform nor the backend, which the editor owns. It writes no file of the project.

### Probes

- A probe has a name (an ASCII letter, then letters, digits, `_` or `.`), a type (`NUMBER`, `BOOLEAN`, `TEXT`), a unit for a number (positions in meters, as the level) and a description. An event is a boolean probe, true in the step it happened.
- `ended` is the probe of the editor, from `isEnded()`; a game never declares it.
- `PlaytestValues` receives the values by type: `number`, `flag`, `text`. A probe keeps its last value until written again, but an event, which is `false` in each step unless written in it, from the first state on (ADR-0471).
- Refused with an `IllegalStateException`: `Probe <name> not declared by the game`, `Probe <name> declared as a <TYPE>, given as a <TYPE>`, `Probe <name> given null`, and, after the first state, `Probe <name> declared by the game and not given by its run` for a declared probe that is not an event.

### The input of a step

- An event of step `n` applies before the update that follows the state of step `n`, and holds until another event changes it.
- A digital action is down from its `down: true` to its `down: false`, pressed in the first step and released in the second. A `down` that changes nothing gives no edge. A `tap` is pressed and released in its step, `isDown` false.
- An analog action keeps its last value; `0` before the first event.

### The run

1. The script is checked against its schema, the actions and the probes of the game. An invalid script runs nothing.
2. Step `0` is the state before the first update: its expectations are checked and its picture drawn.
3. For each step: the input, one update, the values read, the events noted, the expectations checked, the picture drawn if asked.
4. The run stops, in this order of priority, when the play ended (`ended`), when every expectation is decided and no picture remains to draw (`decided`), or after `steps` steps (`steps`). A script without an expectation never stops on `decided`.

Expectations:

- `at` a step: decided after that step. `by` a step: passed at the first step where it holds, failed after that step otherwise. `always`: failed at the first step where it does not hold, passed at the end of the run.
- An `at` or a `by` not decided when the run ends fails at the last step run. A picture asked for a later step is not drawn.
- Numbers are compared exactly.

The same script, build of the game and JVM give the same report, byte for byte (ADR-0024). Equality between the JVM and Android, or between two builds of a game, is not promised.

### The command `playtest`

`playtest <script> [--report <file>] [--frames <folder>] <folder>...`

- The script is a data file of the project of the folders. The report goes to `<file>`, else to the standard output.
- The pictures are named `<script name>-<step>.png`, in the folder of `--frames`, else beside the report. Without `--frames` and `--report`, none is drawn.
- Exit codes: `0` every expectation passed; `1` an expectation failed, or the script is invalid (its problem printed as `validate` does, nothing run); `2` a usage, input or output error, a level the game refuses, a value of a probe refused, or a launcher without a hook.

### The agent server

- `playtest_probes`, without an argument: the actions of the game (name, kind) and its probes (name, type, unit, description, event), `ended` last.
- `playtest`, with either `path`, a script of the project, or `script`, the JSON object of a script not saved: the report as a text, then the pictures as PNG images. Both or none is an invalid parameter.
- The script, the level and the files it names are read in their edited state when they are open in the server, and nothing is written: an agent changes a level, plays it, then saves (ADR-0421).
- An inline script reads its level from the data file of the project of that key, else `Level not a data file of the project: <key>`. Its report has `script` `null`; the `file` of every picture is `null`.
- Without a hook, both answer an error result: `The launcher gives no playtest hook`.

How an agent uses it: [`../agent-workflow.md`](../agent-workflow.md), "Playtesting a level".

### Fox Hop's meadow

- `FoxHopEditor` registers the hook `FoxHopPlaytest`, over `ScriptedPlay`, the public entry of the game to its play scene. It refuses a level other than `levels/meadow.json`. The files are read from the resources of the run, then from the folder `common` of the showcase.
- Probes: `x`, `y` (the center of the fox, meters), `grounded`, `state` (`READY`, `PLAYING`, `DYING`, `CLEARED`, `OVER`), `lives`, `health`, `coins`, `score`, `time` (seconds); the events `jump`, `coin`, `stomp`, `hurt`, `bump`, `heart`, `life`, `die`, `clear`, `over`, `splash`. The play ends in the state `CLEARED` or `OVER`.
- The seed changes nothing: the rules of the meadow draw no random number.
- `playtests/meadow-den.json` reaches the den before step `2400`. `playtests/meadow-gap.json` jumps the first gap with a short hop, `jump` held 9 steps: a gap one tile wider makes it fail at the step the fox dies.
- The steps of a script follow the rules of the game: a change of the level or of the movement of the fox may make its scripts fail, and their steps are then taken again (ADR-0422).

## API

Module `editor`; signatures: [`lionengine-editor.txt`](../agent-pack/api/lionengine-editor.txt).

| Type | Role | Example |
|---|---|---|
| `PlaytestGame` | hook of a game: rate, probes, start of a run | `PlaytestExample` |
| `PlaytestContext` | what a run is built from | `PlaytestExample` |
| `PlaytestRun` | the run: step, read, end, draw, close | `PlaytestExample` |
| `PlaytestProbe`, `PlaytestValues` | a declared value, and the values of a state | `PlaytestExample` |

The script reader, the report, the command and the tools are package-private. `PlaytestExample` runs a box jumping over a gap, at 60 and at 50 steps per second (`runAt50`), and serves it to an agent (`serve`).

## Files and formats

### `lionengine.playtest`, version 1

A JSON file of the project, never read by the game. Its schema is exported by the command `schema`, and `validate` checks every script; without a hook, it checks their form only, not the actions and the probes.

```json
{
  "format": "lionengine.playtest",
  "version": 1,
  "level": "levels/meadow.json",
  "seed": 7,
  "steps": 3600,
  "input": [
    { "step": 0, "action": "runRight", "down": true },
    { "step": 95, "action": "jump", "tap": true },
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

| Member | Required | Meaning |
|---|---|---|
| `format`, `version` | yes | `lionengine.playtest`, `1` |
| `level` | yes | resource key of the level |
| `seed` | no | whole number; the game's own seed when absent |
| `steps` | yes | the most steps of the run, from `1` to one hour at the rate of the game: 216,000 at 60, 180,000 at 50 (`Steps above one hour at <rate> steps per second: <steps>`) |
| `input` | no | the events, in order of step |
| `expect` | no | the expectations; without one the run only reports |
| `frames` | no | the steps whose picture is drawn, each in `[0, steps]`, at most 16 |

- An event has a `step` in `[0, steps)`, an `action` (the id of an action of the registry) and one of `down` (`true` or `false`, digital), `tap` (`true` only, digital) or `value` (in `[-1, 1]`, analog).
- An expectation has a `probe`, one of `equals` (a number, a boolean or a text, of the type of the probe), `atLeast` or `atMost` (a number probe), and one of `at` or `by` (a step in `[0, steps]`) or `always` (`true` only).
- Refused, with the file, the line and the field: an unknown member, action or probe; a change that is not of the kind of the action; a comparison that is not of the type of the probe; two events of one action in one step; steps out of range or out of order.

### `lionengine.playtest-report`, version 1

A JSON object: `format`, `version`, `script`, `level`, `seed` (or `null`), `rate`, `steps` (the steps run), `stop` (`steps`, `decided`, `ended`), `result` (`passed` or `failed`), `expectations` (the expectation, its `result`, the `step` it was decided at and the `value` then), `events` (`step`, `probe`), `values` (every probe after the last step) and `frames` (`step`, `file`). A picture is the logical frame of the game, an 8-bit RGBA PNG.

## Lifecycle and threads

- One run at a time, on the thread of the command or of the server: no timer, no loop thread, and the wall clock is never read.
- The platform and the AWT backend are created off screen for each run and closed with it; nothing survives into the next run.

## Platforms

Desktop only, headless (`java.awt.headless=true`). A run has no sound and reads no pointer, text input nor gamepad connection.

## Editor impact

This is a tool of the editor. It adds the format `lionengine.playtest` and no parameter to an engine format. The game gives its hook in its editor launcher: neither the game nor an engine module depends on `editor`.

## Tests

- `PlaytestCommandTest`, `PlaytestProbeTest`, `PlaytestValuesTest` (`editor`): the fields and refusals of a script, the input of a step, the expectations, each stop, the pictures, the rate, the exit codes, the same report twice.
- `AgentPlaytestTest`: the tools, an edited level played with the disk unchanged, the refusals.
- `PlaytestExampleTest` (`examples`): the scripts of the example, by the command and by the server.
- `ScriptedPlayTest` (`showcase`), `FoxHopPlaytestTest` (`showcase-editor`): the den reached, the gap jumped, the wider gap failing, the scripts valid.

## Not done

- A bot that decides by itself, a script with rules that react to the game, the recording of a person's play into a script.
- Driving a game that runs in a window.
- A script with pointer events or text input.
- The comparison of the pictures of a script with references ([`reference-checks.md`](reference-checks.md) compares two pictures).

<!-- batch-status (read by scripts/generate-docs.py for the tables of README.md)
order: 498
-->
