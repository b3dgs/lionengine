# ADR-0493 — The Swing editor keeps one package, with a map of its classes

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-23 to the seven open questions: the recommended option of the question below) and agent (the wording of this record, left to the review of the pull request)
- Related requirements: kept: `REQ-CORE-005`, `REQ-EDIT-012`
- Open questions resolved: `OQ-307` (option A of its second form)
- Supersedes / superseded by: none; closes the point [ADR-0480](0480-level-gestures-without-a-toolkit-one-inspector-and-views-of-the-edited-state.md) left open under "Validation", and keeps [ADR-0037](0037-package-tree-per-module-callbacks-and-canonical-names.md) section 1 and [ADR-0469](0469-unsaved-work-protected-in-the-workspace-and-the-agent-server.md) decision 13

## Context

`editor-swing` holds its 90 classes in one package. The owner first chose to split it, the launcher registering the tabs. [ADR-0480](0480-level-gestures-without-a-toolkit-one-inspector-and-views-of-the-edited-state.md) found that this cannot be done inside the module: a package may use itself and its ancestors only (ADR-0037 section 1), so no class of the module may register the tabs of sibling packages, and registering them in the `main` of each game would undo the one call per launcher of ADR-0469 decision 13. `OQ-307` was asked again with the options left.

## Decision

1. **`editor-swing` keeps one package**, `com.b3dgs.lionengine.editor.swing`.
2. **Its `package-info.java` holds the map of its classes by feature**: the window, a tab, the level tab, the inspector, a running game, the stage map and the imports. The map is there since ADR-0480; this record changes no code.

## Options considered

- **A small module that owns the launcher and registers the tabs** (B). Not chosen: a module more for every game editor to depend on, for the sake of the packages of another one.
- **An exception to the package rule for the shell of the window** (C). Not chosen: the rule is checked for every module by the build, and its value is that it has no exception.

## Consequences

- **Positive consequences:** no import of a game editor changes, and the package rule stays whole. The gestures of the level tab are already out of the module, in `editor.view.level`.
- **Costs / constraints:** the classes of a feature are found by the map, not by a package, and the build does not check the map: who adds, renames or removes a class updates it by hand.
- **Impact on modules and APIs:** none.
- **Impact on tests and documentation (including Android/DEX compatibility):** documents only; the module is desktop only.

## Validation

Decided by the owner's answer of 2026-12-23. Checked on the code: the classes the map names exist, in this module or, for `LevelTools` and `Workspace`, in `editor` as the map says. What would reopen it: a second module that has to give a tab to the window, which is option B, or a change of the package rule itself.
