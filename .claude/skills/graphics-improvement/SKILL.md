---
name: graphics-improvement
description: Improve LionEngine sprites, animation, scenery, menus or rendering and verify the result with repeatable screenshots and relevant renderer tests.
---

# Graphics changes

Read [Looking at a game](../../../docs/testing.md#looking-at-a-game). For showcase work also read [the game instructions](../../../lionengine-showcase/AGENTS.md).

- Define the visual defect or goal, the scene and the gameplay invariants. Record a baseline at the intended resolution with reproducible inputs. For an engine-only change use a compiled example or renderer test in scope.
- Inspect transparent edges, sprite anchors, frame timing, layer order, camera motion and HUD legibility as relevant. Check translated labels at the longest expected width. Verify asset provenance.
- Repeat the same sequence after the change. Inspect both captures and describe the visible difference. For motion, inspect several frames or a recording. Use deterministic tests for exact pixels and behavior.
- For backend changes use the [desktop renderer notes](../../../.claude/skills/engine-batch/pitfalls-desktop.md), for a game the [showcase notes](../../../.claude/skills/engine-batch/pitfalls-showcase.md), and the applicable platform tests. Distinguish software rendering from measurements on a GPU or Android device.
