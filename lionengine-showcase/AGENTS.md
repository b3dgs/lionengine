# Working on showcase games

The [repository rules](../AGENTS.md) apply, especially sections 1, 3 and 8: they are already in your context, do not read them again. This file adds the rules of work on the showcase. Limit searches to the game and shared code the task involves; the known traps are in the [showcase notes](../.claude/skills/engine-batch/pitfalls-showcase.md).

## From brief to first level

- Start from the [game development guide](../docs/game-development-guide.md) and [API index](../docs/api-index.md). For a new game use the [showcase checklist](../.claude/skills/showcase-creation/SKILL.md). For a change to an existing game, read its feature page first.
- Define a short path the player can complete. Include the starting screen, actions, feedback, objective and restart. Keep deterministic simulation and tests independent of the window, sound device and artwork.
- Write a game in two packages ([ADR-0456](../docs/decisions/0456-showcase-games-in-two-packages-rules-and-application.md)): `com.b3dgs.lionengine.showcase.<game>` for its rules (the simulation and its data, no drawing, sound, input or scene) and `com.b3dgs.lionengine.showcase.<game>.app` for what plays them (`Game`, the launcher, the scenes, the menu, the views, the images, the sounds, the input). The build refuses a rules class, main or test, that names a class of `app`; a rules member is `public` only where the application reads it; the tests of the rules stay beside them over a fixture of their own. Each of the two packages is split into subpackages by subject when it grows ([conventions](../docs/conventions.md), "Packages, names and callbacks"): several packages over one. The files of the game stay in the resource folder of its package, which `PackagedResources.create` finds from a class of either package.
- Use the existing game launchers and resource conventions. Verify each engine capability against the code or a compiled example. Record a gap using the [engine change request](../.github/ISSUE_TEMPLATE/engine_change_request.md) if needed.
- Texts (root section 8, ADR-0204): the games use `GameStrings` and the characters of `GameText.CHARACTERS` (capitals, with the accented capitals of the six languages), and offer the language in their options, kept in their settings, the language of the system on a first run. Their tests check that every language has every key of English with the same placeholders and only font characters (`ShowcaseStringsTest`), and that each label of the game has its text.
- Check every changed menu and HUD in all six languages. If a target moves, check the tap coordinates in `ShowcaseActivityTest` on Android. Report whether its device tests ran.

## Art, animation and sound

- Preserve logical size, sprite origins, collision bounds and animation timing unless the brief changes them. Check silhouettes against the background, layer order, seams during scrolling, readable HUD margins and the transition between the last and first animation frames.
- Match music loops and sound cues to scene transitions. Check pause, resume, mute and restart. A silent fallback checks that play can continue without an audio device. It cannot establish that the mix sounds right.
- Record authorship, source, license and date for every asset, including sounds and generated art. Follow [the provenance format](../scripts/check-provenance.py) for tool, model and source URL fields. Folder entries cover only that folder. Run `python3 -I scripts/check-provenance.py`.

## Verify from the repository root

Run `mvn -B -pl lionengine-showcase -am verify` and check the game tests and `ShowcaseStringsTest`. For definition changes also follow [the editor checks](../docs/agent-workflow.md#running-the-editor-commands). For visual changes, follow [Looking at a game](../docs/testing.md#looking-at-a-game) and inspect the captures. Keep captures and logs outside the source tree. Report the game, renderer, input sequence, observed result and untested platforms.
