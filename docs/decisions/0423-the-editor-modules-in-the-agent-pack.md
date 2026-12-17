# ADR-0423 — The editor modules in the agent pack

- Status: ACCEPTED
- Date: 2026-12-17
- Decision makers: project owner (engine change request of `sample-project`, issue b3dgs/lionengine#1375, "Agent pack: add lionengine-editor and the default font", asked to be done on 2026-12-17), agent for the details below, reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-DOC-001`, `REQ-DOC-002`, `REQ-DOC-005`, `REQ-EDIT-010`, `REQ-EDIT-013`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part decision 5 of [ADR-0405](0405-agent-pack-for-game-repositories.md) (the editor modules and the editor part of the API index were left out of the pack); the rest of ADR-0405 is kept

## Context

[ADR-0405](0405-agent-pack-for-game-repositories.md) left the editor out of the agent pack: a game was thought not to need it. A game repository does need it: [ADR-0341](0341-command-line-of-the-editor-schema-export-and-validate.md) and [ADR-0342](0342-game-data-of-the-editor-registry-and-the-showcase-editor-launchers.md) give each game an editor launcher of its own, which runs `validate` on its data in CI, serves them to an agent (`serve`, [ADR-0415](0415-the-agent-server-of-the-editor.md)) and runs its playtest scripts through a hook ([ADR-0420](0420-the-playtest-scripts-and-report-of-the-editor.md)). `sample-project` wrote its launcher from the engine's feature pages and the showcase editor, read in an engine checkout, which its rules forbid for the API, and asked for the editor in the pack. It also asked for the default bitmap font of the engine and its character set: the engine has none.

## Decision

1. The pack holds the two editor modules like the modules of a game: `api/lionengine-editor.txt` and `api/lionengine-editor-swing.txt` (their public signatures), their rows in `modules.md` with the scope `editor launcher`, and the editor part of the API index (`docs/api-index/210-editor.txt`) as `areas/210-editor.md` and its tasks in `tasks.md`. `scripts/generate-agent-pack.py` no longer excludes them. `lionengine-examples`, `lionengine-showcase` and `lionengine-showcase-editor` stay out.
2. The API index gains the task "Give a game its editor launcher", first row of the editor part: the desktop module of the game, its `main` over `SwingLauncher` (or `EditorLauncher` without Swing), what its `EditorExtension` registers, the commands `validate`, `serve` and `playtest` with their exit codes, and how a test runs them (`EditorLauncher.launch`).
3. The editor modules stay desktop tools: `modules.md` and `SKILL.md` say that only the editor launcher of a game depends on them, never its game code or an Android build.
4. The engine ships no font: no default bitmap font and no character set. `SKILL.md` says so; a game brings its font image and chooses its characters (the strings test of [`GAME-AGENTS-TEMPLATE.md`](../templates/GAME-AGENTS-TEMPLATE.md) checks its texts against them). Adding a default font to the engine is not decided here.

## Options considered

- **Keep the editor out, and send a game to the engine sources for its launcher.** The cost ADR-0405 removed, paid again by every game for one module.
- **Only `lionengine-editor`, as the request listed.** Every launcher of the engine (`BombEditor`, the showcase editors) calls `SwingLauncher` of `lionengine-editor-swing`: a pack without it names a type it does not list, while the pack's rule is that a type not in it does not exist.
- **A default font in the engine.** A new asset and a new public API, which no requirement asks for; it can be requested on its own.

## Consequences

- Positive: an agent of a game repository writes and tests the editor launcher of its game from the pack alone.
- Costs / constraints: the pack grows by the signatures of two modules and the notes of the editor part (about a quarter more); a change of a public signature of an editor module now regenerates the pack, as for the other modules.
- Impact on modules and APIs: none. No Java code changes.
- Impact on tests and documentation: `scripts/check-docs.py` checks the larger pack the same way. Android/DEX: not concerned (the editor modules are desktop only).

## Validation

Requested by the project owner through the engine change request; the pack generated from these rules is reviewed in the pull request that adds this decision.
