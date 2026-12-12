# ADR-0367 — Game launchers open the desktop editor window: the showcase launchers and BombEditor on SwingLauncher, the inspector components of an extension, the guide

- Status: ACCEPTED
- Date: 2026-12-12
- Decision makers: project owner (2026-12-11: every recommended option of [`desktop-editor.md`](../features/desktop-editor.md), decisions 1 to 17, and every choice proposed by the batches of this run validated); agent for the names and the details below, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-012`, `REQ-DOC-001`
- Open questions resolved: none
- Supersedes / superseded by: none; applies decision 15 of [`desktop-editor.md`](../features/desktop-editor.md); amends [ADR-0342](0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md) decision 6 only as far as the word "headless" and the dependencies of `showcase-editor` go (decision 1 below); closes the gap of [ADR-0365](0365-desktop-editor-inspector-components-in-swing.md) on the components of an extension (decision 3 below)

## Context

Batches 1 to 7 of the page deliver the window, its views, its inspectors and the particle editor, behind the public `SwingLauncher` of `editor-swing`. The launchers of games stayed on the command line (`EditorLauncher`): `BombEditor` of `examples` and the six launchers of `showcase-editor`. [ADR-0342](0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md) decision 6 called `showcase-editor` headless and gave it no window dependency. `SwingLauncher.run` also had no way to receive the Swing components an extension binds to the inspectors it registers (the gap of ADR-0365), and the guide "Extending the editor for a game" promised by [ADR-0334](0334-desktop-editor-on-swing-and-flatlaf.md) did not exist.

## Decision

1. **`showcase-editor` depends on `editor-swing` (decision 15, option A; amends ADR-0342 decision 6).** The module is no longer "headless": it is a desktop module whose six `main`s (`NeonRallyEditor`, `PearlPuffEditor`, `FoxHopEditor`, `StarMothEditor`, `GrimHollowEditor`, `BogAndBoneEditor`) call `SwingLauncher.run(args, new EngineExtension(), new GameEditor())`. With no argument or only existing folders and a display, a launcher opens the window on those folders; given a command, or without a display, it runs the command line as before and exits with its code, so `validate` and `apply` are unchanged. The tests of the module stay headless and unchanged (they call `EditorLauncher.launch`). Nothing depends on `showcase-editor`, and no engine module on `editor-swing` (the rule of [ADR-0330](0330-engine-editor-scope-and-organization.md) decision 7 and `scripts/check-modules.py` hold).
2. **`BombEditor` opens the window.** `examples` gains the dependency on `editor-swing` (it may use every module); `BombEditor.main` calls `SwingLauncher.run(args, getInspectors(), new EngineExtension(), new BombEditor())`, its command line behavior and its tests unchanged.
3. **The components of the inspectors of an extension (closes the gap of ADR-0365).** `SwingLauncher.run(String[] args, Map<String, CustomInspector> inspectors, EditorExtension... extensions)` takes the components by the name given to `EditorRegistry.addInspector`; `run(args, extensions...)` is `run(args, Map.of(), extensions...)`. The map and its keys and values are checked (`IllegalArgumentException` for a `null`), the components are bound to the shell before the project is opened (`EditorWindow.open` with the map), and a command of the command line ignores them. A separate interface of the extension was not added: the Swing component stays out of `EditorExtension`, which `editor` keeps free of any toolkit. `BombEditor` registers `INSPECTOR` for its bindings file and gives a label as its component, the compiled example of the guide.
4. **The guide.** The recipe "Extending the editor for a game" is added to [`../game-development-guide.md`](../game-development-guide.md), from `BombEditor` and `BombEditorTest` (the extension, the one-line `main`, an inspector of the game, the headless checks and the platform test).

## Options considered

- A new module for the window launchers of the showcase (decision 15, option B, rejected by the owner): one more module for six `main`s, with no gain over a dependency nothing depends on.
- No window launcher in the showcase in this phase (option C, rejected by the owner): the showcase games are the proof of [ADR-0330](0330-engine-editor-scope-and-organization.md) decision 10.
- A `SwingExtension` interface of the extensions that carries its components (rejected): a second kind of extension for what a map of names expresses; the registry and the launcher already meet at the name of the inspector.
- A launcher that opens the window on the data folder of the game by itself (deferred): the data of a showcase game is packaged under a class path root, not always a folder; the launcher opens on the folders given, or none, and File > Open chooses one.

## Consequences

- Positive consequences: one `main` per game for the window and the command line; a game extends the inspector with a name and a component; the six games open in the editor as the proof of the editor-engine compatibility rule.
- Costs / constraints: `showcase-editor` and `examples` carry the FlatLaf and Swing dependencies of `editor-swing` (desktop only, excluded from the Android build, which never compiles them); a particle file whose frames go beyond the first cannot be previewed since the format names no sheet (an engine change request, recorded on the page).
- Impact on modules and APIs: `showcase-editor` and `examples` gain `editor-swing` ([`../architecture/modules.md`](../architecture/modules.md), its rows and diagram); new public signature `SwingLauncher.run(String[], Map<String, CustomInspector>, EditorExtension...)`; `BombEditor.INSPECTOR` and `BombEditor.getInspectors()`.
- Impact on tests and documentation (including Android/DEX compatibility): `SwingLauncherTest` (the components refused), `EditorWindowTest` (platform: a component given by name shown in a tab), `BombEditorTest` (the inspector), `ShowcaseDataTest` and `FoxHopApplyTest` unchanged; the guide, the api-index row of `SwingLauncher`, the diagrams and rows of `modules.md`, the page of the phase and the Editor area of `engine-features.md`. No shared module changes: the Android build is unchanged.

## Validation

Decision 15 taken by the owner on 2026-12-11 (the recommended option of the page); the signature of the components and the example by the agent under that delegation (owner decision of 2026-12-11), reviewed in the pull request; reversible by a superseding ADR.
