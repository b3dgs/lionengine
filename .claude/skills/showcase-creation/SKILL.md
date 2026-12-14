---
name: showcase-creation
description: Plan or build an original LionEngine showcase game from an informal game idea, including gameplay, art, menus, music, sound and platform integration.
---

# From game idea to playable showcase

Read the [showcase guidance](../../../lionengine-showcase/AGENTS.md) and the [notes of earlier games](../../../.claude/skills/engine-batch/pitfalls-showcase.md). Apply the [project planning steps](../project-orchestration/SKILL.md) to the brief.

1. Extract the theme, player actions, win and loss conditions, progression, controls, screens, sprite animations, music cues, effects and target platforms. Preserve supplied constraints. Ask together about missing design choices that change the first playable level.
2. Map each mechanic to a documented API and a reference example. Identify the closest existing game and the launch, packaging and editor entry points in scope. Raise an engine change request for any missing capability.
3. Propose a short playable sequence with an observable end, such as menu, play, encounter, loss and restart. Specify deterministic tests for the transitions. Establish one representative scene and its art direction before expanding content.
4. Implement approved batches. Check resource loading, input, settings, localization and sound behavior. Record provenance for new assets. Use the [visual checks](../graphics-improvement/SKILL.md) and report which platforms and devices were actually exercised.
