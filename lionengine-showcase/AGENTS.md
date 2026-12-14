# Working on showcase games

Read the [repository rules](../AGENTS.md), especially sections 1, 3 and 8. This file applies to work on the showcase. Limit searches to the game and shared code the task involves.

## From brief to first level

- Start from the [game development guide](../docs/game-development-guide.md) and [API index](../docs/api-index.md). For a new game use the [showcase checklist](../.agents/skills/showcase-creation/SKILL.md). For a change to an existing game, read its feature page and decisions first.
- Define a short path the player can complete. Include the starting screen, actions, feedback, objective and restart. Keep deterministic simulation and tests independent of the window, sound device and artwork.
- Use the existing game launchers and resource conventions. Verify each engine capability against the code or a compiled example. Record a gap using the [engine change request](../.github/ISSUE_TEMPLATE/engine_change_request.md) if needed.
- Check every changed menu and HUD in all six languages. Preserve placeholder keys and font coverage. If a target moves, check the tap coordinates in `ShowcaseActivityTest` on Android. Report whether its device tests ran.

## Art, animation and sound

- Preserve logical size, sprite origins, collision bounds and animation timing unless the brief changes them. Check silhouettes against the background, layer order, seams during scrolling, readable HUD margins and the transition between the last and first animation frames.
- Match music loops and sound cues to scene transitions. Check pause, resume, mute and restart. A silent fallback checks that play can continue without an audio device. It cannot establish that the mix sounds right.
- Record authorship, source, license and date for every asset, including sounds and generated art. Follow [the provenance format](../scripts/check-provenance.py) for tool, model and source URL fields. Folder entries cover only that folder. Run `python3 -I scripts/check-provenance.py`.

## Verify from the repository root

Run `mvn -B -pl lionengine-showcase -am verify` and check the game tests and `ShowcaseStringsTest`. For definition changes also follow [the editor checks](../docs/agent-workflow.md#running-the-editor-commands). For visual changes, follow [Looking at a game](../docs/testing.md#looking-at-a-game) and inspect the captures. Keep captures and logs outside the source tree. Report the game, renderer, input sequence, observed result and untested platforms.
