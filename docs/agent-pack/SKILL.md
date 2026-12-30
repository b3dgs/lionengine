---
name: lionengine
description: Use the LionEngine v11 API in a game - find the module, the types and the example for a task, check a signature, follow the engine conventions. Read it before writing, reviewing or planning any code that calls the engine, instead of cloning or reading the engine repository.
---

# LionEngine v11 for a game: the agent pack

**Status: VALIDATED — the entry of the agent pack, written by hand; the other files are generated.**

This folder is a copy of `docs/agent-pack/` of the LionEngine repository (`b3dgs/lionengine`), taken at the engine revision
the game is built with. When the copy was made by a script, the revision is in the file `ENGINE-REVISION` beside this
one. It replaces a checkout of the engine for reading: everything a game needs to choose and call the engine API is
here. Only this file is written by hand; the others are generated from the engine sources and are never edited in a
game repository: they are replaced as a whole when the pinned engine revision changes.

## Rules

- Use only types and members found in this pack (or in the engine JARs of the same revision). Nothing is carried over
  from other engines or from earlier LionEngine versions (10 and before): their names and their structure differ. A
  type or a method that is not here does not exist, and a call that does not compile is searched again here, never
  replaced by a guess.
- World in meters with Y up, time in seconds, speeds in meters per second, angles in degrees; pixels only when
  drawing. The state of the game changes only in the update step, at a fixed rate; rendering reads it.
- Randomness comes from the seeded generator of the world; input is read through actions, never raw keys in game
  rules.
- Shared game code depends on no platform, renderer, input or audio backend: only a launcher does (`modules.md`).
- Java 21 language and APIs only, whatever JDK runs the build: the same sources run on Android.
- Every text a player sees comes from strings files (`lionengine.strings`), one per language, never from the code.
- The engine ships no font, neither a default one nor a character set: a game brings its own font image (a grid
  sheet for `BitmapFont`, or a BMFont file for `FontLoader`) and the characters it draws, its own choice, and checks
  that its strings use only those characters.
- Data files are strict JSON with `format` and `version`; an unknown member is refused with its file, line and path.
- Unless the notes of a task say otherwise, engine objects are used on the runtime thread (updates, rendering, inbox
  events), and what runs at each step or frame allocates nothing in steady state: keep the objects it needs in fields.
- A capability the engine lacks is not worked around in the game: report it as an engine change request with the
  code that needs it and the pinned revision.

## Reading order

Read the least that answers the question; no file but this one is meant to be read whole up front.

| Step | File | Use |
|---|---|---|
| 1 | [`tasks.md`](tasks.md) | Search the task (a few words: "sprite", "collision", "save", "gamepad"). Each line gives the module, the entry-point types and the example to copy. Its headings name the area file of each group. |
| 2 | `areas/<part>.md`, linked from the headings of `tasks.md` | The notes of the task found: the calls in order, units, defaults, lifecycle, ownership, what is refused. Read the section of the task, not the file. |
| 3 | `api/<module>.txt` | The exact public signatures of the module: constructors, methods, constants, enum values. Search the type name. |
| 4 | `examples.txt` | The path of the example named by the task, to read that one file from the engine repository at the pinned revision when the notes are not enough. |
| - | [`guide.md`](guide.md) | First contact only: how the engine works (loop, scenes, world, rendering) and the path from nothing to a small game. |
| - | [`modules.md`](modules.md) | Which Maven module to depend on, and what it brings. |
| - | `areas/210-editor.md` | The editor launcher of a game (task "Give a game its editor launcher"): the window, `validate` in CI, the agent server `serve`, playtest scripts and their hook. |

Searching is cheaper than reading: `grep -n "Animator" tasks.md api/*.txt`, then open the lines around the match.

## Checking a signature

`api/<module>.txt` lists, under each public type, its public members as declared (`public` left out; a nested line
belongs to the type above it). Only public members are listed: the protected methods to override in a class made to be
extended (`CustomWidget`, `GameActivity`) are in its source and in its example. The notes of a task in `areas/` give
the order of the calls and the pitfalls; the full contract of a member (ranges, exceptions, ownership) is its Javadoc,
which is not in the pack. Read it in the one source file of the type, at the pinned revision:
`<engine>/<module>/src/main/java/com/b3dgs/lionengine/<package>/<Type>.java`, the modules of the phone and web
frontends being in `android/`, `ios/` and `web/`; `<engine>` is the checkout the game installs the engine from, else
`https://raw.githubusercontent.com/b3dgs/lionengine/<revision>`. The feature pages (`features/`) that notes name are in
`docs/` of the same place.

## Reading one example

The examples are compiled and tested with the engine, so they are the reference of a usage. `examples.txt` gives the
folder of each class. Read a single file at the pinned revision, from a local engine checkout when the build has one
(a game that installs the engine from sources does), else from
`https://raw.githubusercontent.com/b3dgs/lionengine/<revision>/<folder>/<Class>.java`. Do not read the examples
folder as a whole.

## Not in the pack

The showcase games, the engine's own decisions and requirements, and its build rules: a game does not need them. The
editor modules are in the pack (`api/lionengine-editor.txt`, `api/lionengine-editor-swing.txt`) for the editor
launcher of a game only; its game code never depends on them. The Android frontends are source modules of the engine's Gradle build (`modules.md`): their public
signatures are in `api/`, their sources come from an engine checkout at build time.
