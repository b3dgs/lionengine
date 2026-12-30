# Template: `AGENTS.md` for a game repository built on LionEngine

**Status: VALIDATED — the rules of the `AGENTS.md` of a game repository. A game starts as a copy of the template repository `b3dgs/sample-project`, whose `AGENTS.md` is the filled form of this text with the commands of that repository; copy the text below only into a repository that starts another way, then fill the placeholders (ADR-0540).**

The steps from nothing to a first scene are in [`../game-development-guide.md`](../game-development-guide.md), "Starting a game in its own repository".

---

# Instructions for AI agents — `<game name>`

This repository is a game built on LionEngine `<engine version>`. The engine lives in `<engine repository>`; its architecture rules are in that repository's `AGENTS.md` and `docs/`. This repository follows the same conventions (English, status vocabulary, `REQ-*`/`ADR-*` traceability), with its own requirements and decisions.

## 1. Source of truth

1. This file.
2. The game design document: `<path>` (scope, rules, content).
3. `docs/decisions/` of this repository.
4. For anything about the engine: the **agent pack** of the pinned engine revision, copied into this repository as the skill `lionengine` (`.claude/skills/lionengine/`, entry `SKILL.md`; engine ADR-0405): its rules, the tasks with their module, types and example, the notes of each task, the public signatures of each module and the guide. Read it instead of cloning or browsing the engine repository; read one example file of the engine, at the pinned revision, only when the pack names it and its notes are not enough. The copy is never edited: the change that moves the pinned revision replaces it (`python3 -I scripts/engine-pack.py`, copied from `sample-project`), and the build checks that the two agree.

## 2. Using the engine

- Use **only** classes and methods you found in the agent pack, or in the engine's code and sources/Javadoc artifacts of the pinned revision (`scripts/engine.env`). Never rely on your knowledge of other engines or of earlier LionEngine versions; their APIs differ.
- At the start of a task, check the engine pin: compare `ENGINE_REF` of `scripts/engine.env` with the head of `main` of the engine repository (`git ls-remote <engine repository URL> refs/heads/main`). It is a read: nothing is written on the engine side. When the engine is ahead, move the pin first, in its own commit (`scripts/engine.env`, the engine installed at that revision, `python3 -I scripts/engine-pack.py`), build, and follow an API change of the engine before the task itself. Say in the report whether the pin moved, and report a move the task cannot absorb instead of staying behind silently. When several branches run in parallel, one of them owns the pin move and the others take it from `main`.
- Start from the closest engine example and copy its structure.
- For a trailer of the game, use `scripts/trailer.py` of the engine checkout at the pinned revision and follow its skill `trailer-creation` (`.claude/skills/trailer-creation/SKILL.md` there): the game keeps its recorder, its takes and its edit list.
- Take the versions of the engine modules from `lionengine-bom`, imported once in each build (scope `import` in Maven, `platform(...)` in Gradle), and declare each engine module without a version (engine ADR-0536).
- Launch the game through the launcher modules of its front-ends: `launcher-desktop` (the OpenGL window where the machine gives it, else the AWT one, the argument `--awt` to force the second), `launcher-android`, `launcher-ios` and `launcher-web`, or `launcher-awt` or `launcher-lwjgl` alone for a game with one desktop window, with one `LaunchOptions` and one `GameFactory` (engine ADR-0487, ADR-0490, ADR-0536). The options also take the shader files of the game (`withShaders`), the largest size of a save (`withStorage(name, limit)`), a game without gamepads (`withGamepads(false)`: no class of SDL is loaded; in the AWT window alone, the game then excludes the group `org.lwjgl` from its dependency on `launcher-awt`, engine ADR-0542) and the entries of its busiest frame (`withCommandCapacity`). What the game draws over every scene, or around each step and frame, is a `LoopHook` of the wiring of its context. A game whose launch needs what they do not give (an audio system with other settings) writes its launch with `GameWiring`. Either way, only the launcher classes of the game name a platform, a renderer, an input adapter or an audio backend.
- Compile the game for Java 21, the minimum of the engine, and build and run it on a JDK 21 or later (engine ADR-0393; a 32-bit system has no later runtime): no Java 22 or later construct (an unnamed variable `_`, a statement before `super(...)`, `java.lang.foreign`), and a `public static void main(String[] args)`, which a JDK 21 needs to start the game.
- After each change: compile, run the headless tests, and run the game scenario if one exists. A method that does not compile does not exist: search for the right one, do not invent a replacement.
- Respect engine conventions: world in meters with Y up, time in seconds, speeds in m/s, angles in degrees; pixels only at presentation; game state changes only in the update step; randomness from the world's seeded generator; input through actions.
- If the engine lacks a needed capability, **do not patch around it in the game and do not edit the engine from a game task**. Stop that part of the work and open an *engine change request*: a GitHub issue in the engine repository with the template `engine_change_request.md` (need, triggering code, pinned revision) (ADR-0023). A temporary workaround is written only if the owner asks for one, and it is marked in the code with the issue link.

## 3. Game rules

- One batch per change set; commit messages and pull request titles follow [Conventional Commits 1.0.0](https://www.conventionalcommits.org/en/v1.0.0/) (`type(scope): description`) and reference the requirement or design item in a `Refs:` footer.
- Game logic is testable headless (no window, no audio device) whenever possible.
- Several packages over one: the code is split into packages named after what it does (for example `scene`, `world`, `view`, `input`, `audio`, `save`), each with its `package-info.java`. A new class goes to the package of its subject; a package that mixes subjects is split in the change that adds to it. Never write a module as one package.
- Assets: lowercase names with hyphens; a `provenance.json` per folder or `<asset>.provenance.json` per file (source, author, SPDX license, tool and model if generated, URL if third-party), checked by CI (ADR-0023, ADR-0032).
- Data files (sprite sheets, maps, object definitions) are strict JSON with `format` and `version`; levels use the engine level format, edited with the editor; Tiled and LDtk maps are read or imported (ADR-0032, ADR-0333).
- Every text a player sees (menus, option values, help lines, heads-up display, banners, subtitles, item names and descriptions) is read from strings files (`lionengine.strings`, one per language, loaded with `StringTableLoader`, ADR-0200), never written in the code: English, French, Spanish, German, Portuguese and Italian, a new or changed text written in every file in the same change, a game value given as a placeholder (`{0}`, `{n}` for a plural count), never concatenated. The player chooses the language in the options, kept in the settings, the language of the system on a first run; the font draws every character the texts use. A test checks that each language has every key of English with the same placeholders and only characters of the font. Game names, key names, logs and exception messages stay in English.
- The modules: `game`, the shared logic; `desktop`, its desktop launcher; `editor`, the editor launcher of the game data, never shipped; the Gradle builds `android/`, `ios/` and `web/`, which compile the sources of `game` with their own launcher. Never a dependency of `game` on a launcher or a frontend module.
- Do not decide game design questions silently; record them in the design document as `TO BE DEFINED`.

## 4. Checks and merge

- A pull request that changes only documents starts no build. Every other one runs the short build (Linux, JDK 21, with the web page in a browser and the iOS compilation). The iOS application is built and run in a simulator by hand, on a Mac. The long build (JDK 21 and 25, Windows, the screen test, Android lint, the emulator check, the packages) runs when a platform path changes, on the label `full-build`, by hand, for a tag, and daily when the main branch changed.
- Before the first push of a pull request that changes more than documents, commit, then run `python3 -I scripts/check-sonar.py` and fix what it reports.
- When branches of several sessions target the main branch at once, they land one at a time: a finished branch says it is ready and holds its pull request until the coordinator gives it the turn (`docs/agent-workflow.md` of `sample-project`, "Landing parallel branches").
- Once the checks `required` and `docs` pass, the workflow `merge-agent-pr.yml` squash-merges an agent pull request by itself: an open one, not a draft, from a `claude/*`, `codex/*` or `packet/*` branch of the repository, opened by an account of its list. A pull request of anyone else, or of a fork, is merged only when an administrator starts the workflow.

## 5. End of task

Same report as the engine `AGENTS.md`: summary, requirements/design items covered, files changed, tests run and results, limits, engine change requests raised, questions remaining.
