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
| `OQ-336` | A failed creation of the maps of a level (`LevelMaps.create`, `LevelPreload`): whether it leaves the sheet group unchanged | Open, option A recommended | No batch waits for it |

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

## OQ-336: The sheet group after a failed creation of the maps of a level

A failed load of a Tiled map or of an LDtk level leaves the sheet group unchanged ([ADR-0499](decisions/0499-a-failed-load-of-a-map-leaves-the-sheet-group-unchanged.md)). Two callers of `level` put several sheets into a group and do not promise it:

- `LevelMaps.create` checks the whole model and the existence of each image first, then loads one tileset after the other. When the image of a later one cannot be read or decoded, does not hold its grid or exceeds the limit of the cache, the sheets of the tilesets before it stay in the group.
- `LevelPreload` makes one sheet per step, by design, so that no step makes two textures. After a failure or `cancel()`, the sheets already made stay in the group.

In both cases a new try uses those sheets, and they are released with the group. Should they give the same guarantee?

- (A, recommended) `LevelMaps.create` gives it: the missing tilesets are loaded into `group.createEmpty()` first, then into the group, about ten lines and no new API, with a regression test. `LevelPreload` keeps its one sheet per step, and its page says so.
- (B) Both stay as they are, and their pages state it.

Assumption until the answer: the code as it is, which [`level-format.md`](features/level-format.md) and [`level-streaming.md`](features/level-streaming.md) state.

## Numbers used and closed without a record

These numbers are never given again. Every other closed number is in a `resolution:` line of [`decisions/index/`](decisions/index/README.md). A number in neither place, below the last one given, was reserved and never used: it is not given either.

| Number | How it ended |
|---|---|
| OQ-097 | Never a question: announced in a plan of issue #852 for the pixel-buffer abstraction, which is OQ-100 (ADR-0026) |
| OQ-098 | Never a question: announced in a plan of issue #852 for the image cache policy, which is OQ-101 (ADR-0026) |
| OQ-099 | Never a question: announced in a plan of issue #852 for the color-transform capability model, which is OQ-102 (ADR-0026) |
