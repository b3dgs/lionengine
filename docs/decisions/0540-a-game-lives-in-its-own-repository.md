# ADR-0540 — A game lives in its own repository, started from the sample project

- Status: ACCEPTED
- Date: 2026-12-27
- Decision makers: owner (request of 2026-12-27: "you can also update the specification about doing a game using the engine in an external repository (one of the latest remaining unclose)") and agent (the wording of the contract)
- Related requirements: `REQ-DOC-002`, `REQ-DOC-006`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0023](0023-game-repository-change-requests-assets-and-api-index-check.md) decision 1 (a game pins a published Maven version, its agents read the sources and Javadoc JARs, its `AGENTS.md` is copied from the template); completes ADR-0023 decision 2 (the engine change requests), [ADR-0405](0405-agent-pack-for-game-repositories.md) decision 6 (the copy of the agent pack) and [ADR-0536](0536-one-launcher-for-the-desktop-and-a-list-of-versions.md) (the desktop launcher and the list of versions)

## Context

The roadmap ended with a phase 6, "the first game", to be started from an empty repository and a template of `AGENTS.md`. Two games exist, Lionheart Remake (`b3dgs/lionheart-remake`) and Swell Window (`b3dgs/swell-window`), each in its repository on the public API of the engine, and what they lacked came back as engine change requests (#1435, #1441 to #1447). Both have the shape of `b3dgs/sample-project`. The contract between the two sides was written in the game repositories, and in the engine by fragments.

## Decision

1. **A game lives in its own repository and uses the public API of the engine alone.** `lionengine-showcase` holds the games that show the engine, not the others.
2. **It starts as a copy of the template repository `b3dgs/sample-project`**, then `python3 -I scripts/rename-project.py <name> <package> "<Title>" [--repository OWNER/REPO]`. The `AGENTS.md` of that repository is the filled form of [`GAME-AGENTS-TEMPLATE.md`](../templates/GAME-AGENTS-TEMPLATE.md), which states the rules.
3. **The engine is pinned at a revision**, `ENGINE_REF` of `scripts/engine.env`, and installed from its sources by `scripts/install-engine.sh`. An agent compares the pin with the head of the engine at the start of each task, and moves it in a commit of its own.
4. **The agent pack of that revision is the skill `lionengine` of the game**, copied by `scripts/engine-pack.py`, never edited; the build fails while the pack and the pin disagree.
5. **The modules**: `game` (the shared logic), `desktop` (its launcher) and `editor` (the editor launcher of the game data, never shipped) in Maven, and the Gradle build `android/`, which compiles the sources of `game` with its own launcher.
6. **The versions and the launch come from the engine** (ADR-0536): `lionengine-bom` imported once in each build, the desktop launch through `lionengine-launcher-desktop`, the Android one through `launcher-android`.
7. **The checks**: a documents-only pull request starts no build; any other one runs a short build; the long one (JDK 21 and 25, Windows, the screen test, Android lint, the emulator check and the packages) runs when a platform path changes, on a label, by hand and daily. The Sonar check runs before the first push. An admin starts the merge of an agent pull request.
8. **A capability the engine lacks is an issue "Engine change request" of the engine repository**, never a workaround first (ADR-0023 decision 2 kept).
9. **Phase 6 has its expected output, and no phase is left in the roadmap.** What remains is what waits for a device, a game or an answer, and the conditions of a release.

## Options considered

- **An empty repository and the template of `AGENTS.md`.** Rejected: each game would write its builds, its checks and its packaging again.
- **The games in the engine repository.** Rejected: a game follows its own pace and holds assets the engine does not need; the showcase already proves the API from inside.
- **A published version instead of a revision.** Not possible while the engine publishes no artifact. The pin of a revision becomes a version when it does (ADR-0023).

## Consequences

- Positive consequences: a new game starts with a scene that runs on the desktop and on Android, and with its checks; the two sides read the same contract.
- Costs / constraints: a change of the shape of a game repository is made in `sample-project` and in each game. The import of `lionengine-bom` and the call of `lionengine-launcher-desktop` reach the template and the two games by a move of their pin.
- Impact on modules and APIs: none.
- Impact on tests and documentation (including Android/DEX compatibility): [`../game-development-guide.md`](../game-development-guide.md), "Starting a game in its own repository", [`../roadmap.md`](../roadmap.md), [`../templates/GAME-AGENTS-TEMPLATE.md`](../templates/GAME-AGENTS-TEMPLATE.md), `AGENTS.md` and `README.md`.

## Validation

The names and the steps were read in `sample-project`; nothing was built for this record.
