# Open questions

**Status: VALIDATED — the registry of every `TO BE DEFINED` item, and of the open ones only. The table "Open now" is generated from one file per question, `open-questions/OQ-NNN.txt`; each question has its section below.**

Rules:
- Do not guess the answer to an open question in code or documentation. Ask, or record the assumption you made and keep it reversible.
- A new question is added only when a gap is found: its file `open-questions/OQ-NNN.txt`, and its section `## OQ-NNN: <subject>` here, with the options, the recommended one and the assumption made meanwhile ([`open-questions/README.md`](open-questions/README.md)).
- A new question takes a number of the range reserved for the batch in its prompt (ADR-0218), never the next number read from this file. `python3 -I scripts/dispatch-check.py` gives the first free one.
- When a question is answered, write the decision record, change the rules it changes in the documents, and remove the question here and its file. Its number stays in the `resolution:` line of the index file of the record ([`decisions/index/`](decisions/index/README.md)) and is never used again. A question that ends without a record goes to the last table of this document.
- A closed question is found by its number: `grep -r OQ-NNN docs/decisions/index`, or the last table of this document when no record closed it. A document cites the record, never a closed question.
- "Needed by" is the moment before which the question must be settled.

## Open now

<!-- generated:begin open-now (do not edit: the sources are the files docs/open-questions/OQ-NNN.txt; run python3 -I scripts/generate-docs.py) -->

| ID | Subject | State | Needed by |
|---|---|---|---|
| `OQ-170` | Local model benchmark results | Postponed by the owner: no local agent in use yet | The first use of local agents |
| `OQ-174` | Unit of the AWT and GLFW display modes on a scaled macOS display | Postponed by the owner: unverified on a Retina Mac | Before a macOS release of a game using display modes |
| `OQ-189` | Physical gamepads on macOS beside AWT | Postponed by the owner: macOS unverified | Before a macOS release of a game played with gamepads |
| `OQ-190` | `LwjglPlatform` and `input-glfw` on macOS | Postponed by the owner: macOS unverified | Before a macOS release of a game on the LWJGL platform |
| `OQ-278` | Linux ARM32: how it is verified and what is claimed for it; Linux x86 (32-bit): its package | Open, answered by the owner before the batch that adds the Linux ARM32 job or one of the two packages | Before a game is distributed for Linux ARM32, or packaged for Linux x86 |
| `OQ-337` | What a closing game does with the work still running | Open | Before a game on Android that prepares its sounds on a worker is released |
| `OQ-338` | The number of tiles a tileset file may ask for | Open | Before a game loads the maps of its players |
| `OQ-339` | One desktop launcher with its fallback, and a list of versions for the games | Open | Before the release of version 11 |
| `OQ-340` | What a pull request and a merge pay in continuous integration | Open | When the time of the builds is felt again |
| `OQ-341` | The gamepad of the second player of Crimson Fell against a keyboard | Open | Before Crimson Fell is changed again |

<!-- generated:end open-now -->

`OQ-174`, `OQ-189` and `OQ-190` are gates of a macOS release: [`roadmap.md`](roadmap.md) lists them under "Release gate", and the runs that answer them under "Mac run checklist" (ADR-0164).

## OQ-170: Local model benchmark results

Which local model runs on which machine? The profiles of [`local-agents.md`](local-agents.md) section 1 are a starting point, confirmed by a benchmark on each machine: [`local-tasks/benchmark-random-example.md`](local-tasks/benchmark-random-example.md), 3 runs, a model being confirmed by 2 passing runs under 30 minutes each (ADR-0053).

- Postponed by the owner: no local agent is in use. The benchmark runs when the owner starts using them, by [`../local-agents/README.md`](../local-agents/README.md), and its results go to [`local-agents.md`](local-agents.md) section 8.
- Until then: no work is delegated to a local model.

## OQ-174: Unit of the AWT and GLFW display modes on a scaled macOS display

Display modes are in device pixels (ADR-0043). `AwtDisplay` takes the sizes of `GraphicsDevice.getDisplayModes()` as they are, and `LwjglPlatform` those of `glfwGetVideoModes`. Windows and X11 report physical pixels. macOS may report a scaled (Retina) display in points, and GLFW gives screen coordinates, which are points there: the sizes would be half the device pixels at a scale of 2.

- To check on a Retina Mac: the width of `getDisplayMode()` against the width of `getDefaultConfiguration().getBounds()` times the scale of its default transform; for GLFW, the video mode against the ratio of the framebuffer to the window size.
- Recommended when they differ: multiply each mode by that scale (`AwtDisplay.convert`, the conversion of `LwjglGlfw`), and convert back when a mode is set.
- Postponed by the owner: no Retina Mac is available, and the display of the GitHub-hosted macOS runner has the scale 1 (ADR-0166). Answered by `scripts/mac-run.sh`, steps 2 and 3b of the checklist.
- Assumption until then: the sizes as AWT and GLFW report them, which is right on Windows and Linux.

## OQ-189: Physical gamepads on macOS beside AWT

Do physical gamepads work on macOS when SDL pumps its events on the thread `lionengine-gamepad`, beside AWT, which runs the AppKit loop on the main thread? SDL documents event pumping on the main thread. The virtual gamepads of the tests run on macOS too, but they do not use its drivers (IOKit HID, GameController).

- To check on a Mac with a gamepad plugged in: `scripts/mac-run.sh --interactive --gamepad`, step 4 of the checklist.
- Options if the gamepads stay unseen, or if SDL complains about the thread: (A) SDL pumped on the main thread through the platform, a capability of `platform-awt` that runs a task on the AppKit thread (a new public API); (B) desktop gamepads beside AWT documented as unsupported on macOS. The owner chooses with the results.
- Postponed by the owner: no Mac with a gamepad is available, and the GitHub-hosted macOS runner has no USB device (ADR-0166).
- Assumption until then: the adapter is documented for Linux, macOS and Windows, physical gamepads on macOS being called unverified.

## OQ-190: `LwjglPlatform` and `input-glfw` on macOS

Does a game on the LWJGL platform work on macOS? The points to see:

- the GLFW window on the first thread, with `-XstartOnFirstThread`, and its close, iconify and focus events;
- the legacy OpenGL 2.1 context: framebuffer objects through `ARB_framebuffer_object`, the `#version 120` shaders;
- the sizes on a Retina screen, and the list of the video modes (`OQ-174`);
- the exclusive full screen through `glfwSetWindowMonitor`, with the desktop mode back when the window leaves it or closes;
- `input-glfw`: the key tokens by position on a non-US layout, and the cursor, in points times the Retina scale;
- `SdlGamepads` beside it, SDL pumping its events on the gamepad thread while GLFW owns the main thread (`OQ-189`).

The answer:

- To check on a Mac with a GPU: `scripts/mac-run.sh --interactive`, step 3 of the checklist.
- Postponed by the owner: no Mac with a GPU is available, and the GitHub-hosted macOS runner has no OpenGL renderer (ADR-0166).
- Assumption until then: it works as on Linux, and the documentation calls macOS unverified for games on the LWJGL platform. A failure is fixed inside `platform-lwjgl` or `input-glfw`, without a change of their contracts.

## OQ-278: Linux ARM32, and the package of Linux x86

Linux ARM32 is wanted by the owner, Linux x86 "only if possible" (ADR-0393).

**1. Linux ARM32: how is it verified, and what is claimed for it?** BellSoft Liberica JDK 21 and the natives of LWJGL and of the codecs exist for it, and the build carries those natives. GitHub hosts no 32-bit ARM runner, so no job runs the headless tests there and `REQ-SUPPORT-001` does not claim it.

- (A, recommended) *targeted*, not claimed, until a run on a device (a Raspberry Pi with a 32-bit system) is recorded as the Mac runs are;
- (B) a job in a 32-bit ARM container under QEMU on the hosted Linux ARM64 runner: slow, without a display driver;
- (C) the target dropped.

**2. Linux x86: does it get a package, and more than AWT?** The job `architectures (linux-x86)` runs the headless build on a 32-bit JDK 21 of a 64-bit system, and Linux x86 is claimed for the AWT platform only (ADR-0395), LWJGL publishing no natives for it.

- (A, recommended) no package until someone asks for one;
- (B) an AWT-only package of `showcase-desktop.yml`, with a 32-bit Liberica runtime to embed, after a run on a 32-bit Linux installation;
- (C) GLFW, SDL and the LWJGL natives built for Linux x86 in a repository of the project, as the codecs are.

Assumption until the answer: neither system has a package, Linux ARM32 is not claimed, and nothing in the build depends on them.

## OQ-337: What a closing game does with the work still running

**1. An asynchronous load whose result arrives when the loop has ended.** The platform closes its worker pool: the queued tasks are dropped and the running ones interrupted. A work that ends all the same posts its result to an inbox that nobody delivers any more, and so do the results that already waited there. Neither the `AsyncCompletion` nor the `AsyncDiscard` is called: what the result opened outside the Java memory, such as the player of a native codec, is never closed. On Android the process outlives the activity, so each game created again may lose some more.

- (A, recommended) the inbox is closed at the end of the loop: it refuses the events posted after, and gives each result that still waits to the `AsyncDiscard` of its request; a worker whose result is refused discards it, as it does today when it is interrupted. The contracts of `Inbox` and `WorkerPool` change;
- (B) the platform waits for its workers, for a bounded time, then delivers the inbox a last time: the completions of a game that has left its scenes would run;
- (C) nothing changes, and the documents tell a game to wait for its loads before it closes.

**2. `AwtPlatform.start` interrupted.** The thread that started the platform waits for the runtime thread. When it is interrupted, it asks the loop to stop and returns at once, so `AwtLauncher` closes the launch while the runtime thread may still run a step.

- (A, recommended) it waits for the end of the runtime thread after the request, then restores the interruption and throws the failure of the loop, if any;
- (B) nothing changes: a game does not interrupt the thread that launches it.

Assumption until the answer: both stay as they are. A game that prepares sounds on a worker waits for them before it lets its loop end.

What waits on it: no code.

## OQ-338: The number of tiles a tileset file may ask for

The readers of the Tiled, LDtk and engine tilesets (`TiledTileset`, `LdtkTileset`, `TilesetReader`) check the number of tiles of the file against `TileMap.MAX_TILES` (2^28), then make the properties of the tiles, about 32 bytes each, before the image is read and its grid compared with that number. A corrupt file of a few lines can ask for 8 GiB and end the game with an `OutOfMemoryError`, where `REQ-MAP-004` asks for a refusal at the place of the mistake.

- (A, recommended) a limit of its own for the tiles of a tileset, 2^20 (1,048,576 tiles, an image of 8,192 by 8,192 pixels in tiles of 8; about 32 MiB of properties), checked at the same place;
- (B) the properties made after the image is decoded and its grid checked: no new limit, but the reading of a tileset is split in two, and an image of tiles of one pixel still asks for much;
- (C) nothing changes: the maps of a game come with the game.

Assumption until the answer: the limit stays `TileMap.MAX_TILES`; a game loads only the maps it ships.

What waits on it: no code.

## OQ-339: One desktop launcher with its fallback, and a list of versions for the games

**1. "OpenGL, else AWT".** The showcase (`DesktopLauncher`) and Lionheart Remake each write the choice between `LwjglLauncher` and `AwtLauncher`: the LWJGL platform when `LwjglPlatform.isAvailable` says yes, the AWT one otherwise or with the argument `--awt`.

- (A, recommended) a leaf module `lionengine-launcher-desktop`, over `launcher-lwjgl` and `launcher-awt`, with one call that takes the options, the factory and the launch arguments;
- (B) each game keeps its lines, and the game development guide shows them.

**2. The versions of the engine modules.** A game declares each engine module it uses with its version, in its Maven build and again in its Gradle build.

- (A, recommended) a `lionengine-bom` artifact, which lists every module of the engine and which a game imports once in each build;
- (B) nothing changes: a game keeps one property for the version, repeated on each module.

Assumption until the answer: neither module exists; a game writes the choice itself, as the showcase does.

What waits on it: the removal of these lines from the games.

## OQ-340: What a pull request and a merge pay in continuous integration

Measured on the runs of five days: a pull request takes 16.5 minutes in the *standard* tier (35.9 minutes of jobs) and 23.9 in the *full* one (126.2). A merged pull request costs about 153 minutes of jobs in 2.6 runs, and 12 more for the benchmarks. The three points below are rules of the owner or of an accepted record.

**1. The four `architectures` jobs of a full build of a pull request** (ADR-0394, ADR-0395): about 62 of its 126 minutes of jobs, `windows-x86` being the slowest job of all, 20.3 minutes. The daily gate runs them too.

- (A, recommended) only `windows-x86` in a pull request, the one whose virtual machine and natives differ most; the three others in the gate, which a release needs green;
- (B) nothing changes: a defect of one architecture is found before the merge;
- (C) none in a pull request.

**2. The benchmarks after every merge that changes more than documentation** (ADR-0269 decision 2): 8 to 14 minutes each time, blocking nothing.

- (A, recommended) after a merge that changes a module the benchmarks measure, or a module it depends on, and by hand;
- (B) nothing changes: one point of the trend for each merge;
- (C) once a day, with the gate.

**3. The whole Maven build in the `verify` job of `auto-merge-agent-prs.yml`**, for a pull request of a local agent that is approved or a draft made ready: it runs before the job that waits for the `required` check, which has built the same change.

- (A, recommended) the Maven steps leave that job: the `required` check is the proof;
- (B) nothing changes: the merge result of that moment is built, with what `main` received since.

Assumption until the answer: the three stay as they are.

What waits on it: `build.yml`, `benchmark.yml`, `merge-agent-pr.yml` and `auto-merge-agent-prs.yml`, with a record that supersedes the decisions named.

## OQ-341: The gamepad of the second player of Crimson Fell against a keyboard

With "Plays with" on `AUTO`, a player has its keys and the gamepad of its rank ([ADR-0521](decisions/0521-what-each-player-of-crimson-fell-plays-with.md) decision 1). When the crimson player chose `KEYBOARD` and one gamepad is plugged in, the first one, it plays for nobody: the azure player on `AUTO` waits for the second.

- (A, recommended) a player on `AUTO` takes any gamepad when its opponent chose `KEYBOARD`;
- (B) nothing changes: the azure player chooses `PAD_1` in the menu.

Assumption until the answer: the rule of ADR-0521 stays.

What waits on it: `Seating` of the showcase package `fell.app.input`, with a record that supersedes that decision in part.

## Numbers used and closed without a record

These numbers are never given again. Every other closed number is in a `resolution:` line of [`decisions/index/`](decisions/index/README.md). A number in neither place, below the last one given, was reserved and never used: it is not given either.

| Number | How it ended |
|---|---|
| OQ-097 | Never a question: announced in a plan of issue #852 for the pixel-buffer abstraction, which is OQ-100 (ADR-0026) |
| OQ-098 | Never a question: announced in a plan of issue #852 for the image cache policy, which is OQ-101 (ADR-0026) |
| OQ-099 | Never a question: announced in a plan of issue #852 for the color-transform capability model, which is OQ-102 (ADR-0026) |
