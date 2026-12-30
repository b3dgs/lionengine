# Instructions for AI agents

## 0. Language

- All repository content is written in English: documentation, Javadoc, code comments, identifiers, file and branch names, commit messages, pull request titles and descriptions, issue and review comments, test names and data, exception and log messages, decision packets and templates.
- The language of the user's message does not change this. A request in French (or any other language) may be answered in that language, but what is written into the repository is English: translate the request before writing it. Keep non-English text only when it is literal data that must stay as is (for example a quoted string under test), and explain it in English around it.
- Never mix languages in one file, one sentence or one label, and never leave a French label in a template or a workflow prompt.
- One exception ([ADR-0350](docs/decisions/0350-tutorial-website.md)): the translated pages and interface labels of the tutorial website (`website/src/fr/`, `website/.vitepress/locales/fr.json`, and any later language) are written in their language, translated from the English page of the same path; their code, file names and front-matter keys stay English.
- Before committing documentation, run `python3 -I scripts/check-docs.py`: it rejects French accented characters in the Markdown files it checks. It does not catch unaccented French, so review the diff too.

## 1. Source of truth

Before any task:
1. read this file;
2. read [`docs/how-the-engine-works.md`](docs/how-the-engine-works.md) and, in [`docs/engine-features.md`](docs/engine-features.md), the state table and the section of the area concerned, then the feature page of the task in [`docs/features/`](docs/features/README.md) and the documents listed in `README.md` that concern the task (a batch prompt lists them exactly: read those);
3. check the open questions in the table "Open now" of `docs/open-questions.md`;
4. inspect the existing code before proposing a change.

These documents state the present: they are the rules in force ([ADR-0497](docs/decisions/0497-the-documents-state-the-present-and-the-records-are-opened-by-number.md)). A decision record of `docs/decisions/` is not read before a task: open it by its number, from a reference, when you need the reason of a rule.

`VALIDATED` documents are contractual. `PROPOSED` items are working hypotheses, not authorizations to implement them as established facts.

For an implementation batch, start from its page in [`docs/features/`](docs/features/README.md): it holds every rule and default value the batch needs. A document that disagrees with another one, or with the code and the test that proves it, is a defect: fix it in the same pull request, or report it when no test tells which is right, or when the code contradicts a requirement (a requirement is a contract: the owner says which one is wrong). Where no code answers: requirement, then feature page, then `contracts.md` ([`docs/documentation.md`](docs/documentation.md), "When documents disagree").

Before writing Java, read [`docs/implementation-guide.md`](docs/implementation-guide.md): the quality gates every change must pass (b3dgs checkstyle, `-Xlint:all -Werror`, doclint, package and module rules, Sonar) and the Android/DEX and performance constraints.

### Agent entry points

Codex reads this file directly, Claude Code through [CLAUDE.md](CLAUDE.md): it is already in your context, do not read it again. The same contracts, approval rules and checks hold in either tool, and both offer the same skills by name (entries in `.agents/skills/` for Codex, the one text of each in `.claude/skills/`): [`engine-batch`](.claude/skills/engine-batch/SKILL.md) for an engine change, with the active environment's toolchain, and those of the [task guide](docs/agent-workflow.md#starting-from-a-brief) for a plain-language request, a showcase game, graphics or CI.

### Scope of reading and searching

- `lionengine-showcase/` holds full games (more than 1,100 files, mostly assets and game code). No engine module depends on it. Do not read or search it, and exclude it from repository-wide searches (for example `--glob '!lionengine-showcase/**'`), unless the task names the showcase, one of its games, or a change that must keep it compiling (an API change that a showcase game uses).
- `website/` holds the tutorial website for people ([ADR-0350](docs/decisions/0350-tutorial-website.md)); it is not a contract. Do not read or search it unless the task is about the website: then read [`website/AGENTS.md`](website/AGENTS.md) first. Its code snippets are the `// #region <name>` blocks of `lionengine-examples`: an engine change that renames or removes such a region, or an example a page names, runs `python3 -I scripts/check-website.py` (a few seconds, no Node.js) and fixes the pages it reports; any other engine change leaves the website alone.
- When an engine API changes, the compiled example in `lionengine-examples/` is the reference, not the showcase. Build it with `mvn -B -pl lionengine-examples -am verify`, which never builds the showcase; the full `mvn -B verify` still does, in CI.
- The documents that describe individual showcase games (ADRs about a game, `docs/features/` pages of a game) are read only for a task on that game.

## 2. Prohibitions

- Do not invent a responsibility, a public API, a dependency or an unspecified behavior.
- Do not couple engine logic to a concrete frontend or library (AWT, OpenGL, Android, a concrete audio library). No core module may depend on one, and no frontend type may appear in a core API.
- Do not add a cross-cutting feature to a module without checking its boundaries.
- Do not change a public contract without updating the corresponding tests and documentation.
- Do not hide an ambiguity behind an implicit decision. If a point is `TO BE DEFINED`, ask; when no human is available, record it in `docs/open-questions.md`, state the assumption you made in your report, and keep the work reversible.
- Do not create backward compatibility without an explicit requirement.
- Do not treat a successful compilation as a functional validation.
- Do not assume that a Java 21 feature, a Java API or a dependency works on Android/DEX. Verify it first with [`docs/android-compatibility.md`](docs/android-compatibility.md), including when the *core library desugaring* is required (its support and configuration must be verified and documented).
- Do not add a dependency (library, plugin, codec) without recording its purpose, its license and its Android compatibility in [`docs/dependencies.md`](docs/dependencies.md) (ADR-0032).
- Do not break the engine-editor compatibility rule ([ADR-0330](docs/decisions/0330-engine-editor-scope-and-organization.md) decision 9): an engine change that breaks the editor fails `mvn -B verify`; the editor modules use only public engine APIs and no engine module depends on them (`scripts/check-modules.py`); a factory of a definition file declares every parameter it reads in its schema, and reads none it does not declare (the completeness suite); every data file of `examples` and `showcase` round trips through the editor and an editor view draws the same as the game; every feature page states its "Editor impact". When the editor needs what the engine lacks, raise an engine change request; never work around the engine in the editor.
- Do not modify the body of an `ACCEPTED` ADR. Only editorial fixes (typos, broken links) are allowed; anything else requires a new ADR that supersedes it.
- Do not write history into a document: no date, no batch number, no log of what was done, no account of what the engine or the document did before. State the rule in force, in the present tense; git and the pull requests keep the rest ([`docs/documentation.md`](docs/documentation.md)). Only a decision record carries its date.

## 3. Procedure before implementation

For each task:
1. identify the relevant requirements (`REQ-*`);
2. identify the relevant modules and contracts;
3. check the applicable rules (feature page, requirements, contracts) and open questions;
4. list ambiguities and dependencies;
5. propose a limited, testable plan;
6. wait for human validation if the task involves a `TO BE DEFINED` decision, an architecture change, or a public API that no `VALIDATED` contract describes (or a change to an existing public API). New Java signatures that implement a `VALIDATED` contract of a feature file are proposed in the batch and reviewed in its pull request when a review is requested ([ADR-0486](docs/decisions/0486-an-agent-pull-request-is-reviewed-on-request.md)).

For an already scoped task, implement only the requested scope. Use the default values stated in the feature pages; never choose a value that a document leaves unstated: report it as a gap.

## 4. Java code requirements

- Use Java 21 in every module: Java 21 is the minimum of the build, of the tests and of a game, a later JDK builds and runs them too, and the CI tests JDK 21 and JDK 25 ([ADR-0393](docs/decisions/0393-java-21-for-the-whole-engine-and-its-desktop-systems.md)): no language feature or API of Java 22 or later (unnamed variables `_`, statements before `super(...)`, a `main` without `String[]`, `java.lang.foreign`), subject to the Android/DEX compatibility constraints defined in ADR-0001 and ADR-0044.
- Provide complete Javadoc for public APIs: description, `@param`, `@return`, `@throws`, `@since`, and `@deprecated` where relevant (see `docs/documentation.md`).
- Document invariants, units, coordinate conventions, resource ownership and lifecycle rules.
- Avoid public classes without a clear responsibility.
- Prefer explicit contracts over implicit behavior.
- Follow [`docs/conventions.md`](docs/conventions.md) and the conventions of the existing code; do not massively reorganize code in a functional task.
- Split code into packages by responsibility, each with its `package-info.java`: never write a module, a game or a tool as one package ([`docs/conventions.md`](docs/conventions.md), "Packages, names and callbacks"). A new class goes to the package of its subject; a package that mixes subjects is split in the change that adds to it.
- For shared code, favor the APIs available on the targeted Android versions; isolate Android-specific adaptations.

## 5. Mandatory tests

Every feature must include the appropriate tests:
- unit tests for deterministic logic;
- contract tests for implementations of the same abstraction;
- integration tests at module boundaries;
- regression tests for defect fixes.

Tests must not depend on a real display, a physical audio device or a native window when a headless test is possible. Tests requiring hardware or a frontend must be identified separately. Details: [`docs/testing.md`](docs/testing.md).

## 6. Commits and batches

- One batch (see `docs/templates/BATCH-PROMPT-TEMPLATE.md`) corresponds to one reviewable change set.
- Write commit messages and pull request titles as [Conventional Commits 1.0.0](https://www.conventionalcommits.org/en/v1.0.0/) (`type(scope): description`, English, imperative; a squash merge turns the pull request title into the commit message): types, scopes, breaking changes and footers are in [`docs/conventions.md`](docs/conventions.md), "Commits and pull requests".
- Reference the relevant `REQ-*` and `ADR-NNNN` identifiers in a `Refs:` footer of commit messages and in pull requests.
- Do not mix a functional change with a mass reformatting or reorganization.
- Parallel batches: a batch edits only the files its prompt declares ("Files you may edit") and takes ADR and `OQ-*` numbers only from its "Reserved IDs"; two batches run at the same time only when their declared sets are disjoint ([`docs/agent-workflow.md`](docs/agent-workflow.md), "Running batches in parallel", ADR-0218). When branches of several sessions target `main` at once, they land one at a time: a finished branch says it is ready and holds its pull request until the coordinator gives it the turn (same document, "Landing parallel branches").
- Branches and pull requests: `main` is the default branch. Start every branch from `origin/main` and open every pull request against `main`. The previous engine line is the tag `v10.0.0`; there is no branch `master` ([ADR-0398](docs/decisions/0398-the-default-branch-is-main.md)). Check the base of a pull request before merging it.
- Flow of a mission (the same for every agent and tool): a request to implement something is developed locally on one branch started from `origin/main` (`claude/<topic>` or the branch the session was given, `codex/<topic>` for Codex), one signed commit per batch, each batch built and tested before the next. The pull request is opened once, ready for review, only when every batch is done and the pre-push checks pass locally (the structural checks, then `scripts/check-sonar.py`, whose build is `mvn -B verify` with the analysis: run it instead of the plain command, which stays the check when no token is available); a push before that is a backup and opens nothing. Then watch its checks, fix a failure on the same branch, and see it merged when everything is green ("Merging" below), with the gate that holds the merge commit checked. A request to plan or discuss changes no file.
- Build tiers ([`docs/change-process.md`](docs/change-process.md), "The tiers of the build", [ADR-0602](docs/decisions/0602-a-fast-check-before-the-merge-and-a-gate-after-it.md)): the pull request of an agent that changes more than documentation runs the *fast* build: Linux, the modules it reaches, without Sonar, plus the compilation of `android/`, `ios/` and `web/` when it touches them. It relies on the complete local build above, never skipped. The *gate* is the full build of `main` (every suite, system and JDK, complete Android, Sonar), started by the merges, one for those made while another runs, and every day. The label `full-build` gives a pull request the *full* build before its merge, and a change of the root `pom.xml`, `.mvn/`, `build.yml`, the local actions or `scripts/ci*.py` has it by itself: add the label when a defect of another system is likely (timing, memory, file paths, natives, a JVM option) and to a fix of the gate. The check `required (fast)`, `required (standard)` or `required (full)` tells the build passed: every job of its tier blocks. When the issue `Full build gate failed on main` is open, no build is fast, and fixing it or reverting its cause comes before any other batch. The Sonar analysis fails no build: when the issue `Sonar quality gate failed on main` is open, the next pull request fixes its findings, and no merge waits for them. A release, and the engine revision a game pins, need a green gate on their commit, and a release a clean Sonar analysis too. The website is deployed by a green gate, or by hand (`website.yml`).
- Merging: the auto-merge workflows squash-merge an eligible agent pull request once its checks pass ([`docs/change-process.md`](docs/change-process.md), "Auto-merge during the tuning phase"): let them. Eligible: a branch `claude/*`, `codex/*`, `packet/*` or `ccr-*` of an allow-listed author, every commit signed ([Codex notes](docs/agent-workflow.md#codex-pull-requests)). Three jobs of the full build only, `desktop (macos-latest)`, `architectures (windows-arm64)` and `architectures (macos-x64)` (the last two never in a pull request) often get no runner from GitHub ([ADR-0394](docs/decisions/0394-ci-jobs-and-packages-of-windows-x86-windows-arm64-and-linux-arm64.md)): when one ends without running its step "Build and tests" (no runner, job cancelled by GitHub), the `required` check passes with a warning and the auto-merge goes on ([ADR-0399](docs/decisions/0399-a-full-build-job-without-a-runner-is-optional.md)). One of these jobs that ran its build and failed (compilation, test) is a failure to fix, and no other red or missing check is ever merged over. When such a job has not even started 30 minutes after the other jobs ended, and every other job is green, squash-merge the pull request by hand and say so in a comment on it. After any merge, the gate that holds the commit is checked when it ends.

## 7. End of task

At the end, provide:
- a summary of the changes;
- the requirements covered;
- the files and APIs added/modified;
- the tests run and their results;
- known limitations;
- the documentation updated through its sources, never in a generated region (`<!-- generated:begin ... -->`, [ADR-0218](docs/decisions/0218-generated-shared-documents-reserved-ids-and-parallel-batches.md)): the rules of the feature page, its `- State:` line, its "Tests" and "Not done" sections, in the present tense and without a dated entry, not the tables of [`docs/features/README.md`](docs/features/README.md); the section of its area in [`docs/engine-features.md`](docs/engine-features.md) with its `area-state` line, whenever the change adds, removes or changes what a game can do, or moves the area to another state (*Specified*, *In progress*, *Available*); its rows in `docs/api-index/` and `docs/traceability/` (an addendum line for a row many batches extend); a new ADR with its index file `docs/decisions/index/NNNN.txt`, and the rules it changes in the documents that state them; an opened question with its section and its file in `docs/open-questions/`, a closed one removed from both, its number kept in the `resolution:` line of the index file; then `python3 -I scripts/generate-docs.py`, its result committed with the sources;
- the decisions or questions remaining to be settled.
- the prompt for the next batch, from [`docs/templates/BATCH-PROMPT-TEMPLATE.md`](docs/templates/BATCH-PROMPT-TEMPLATE.md), with a model and effort recommendation for the receiving tool ([`docs/agent-workflow.md`](docs/agent-workflow.md), "Cloud model routing").

When documentation was changed, run `python3 -I scripts/check-docs.py` and report its result. A change coming from a decision packet ([`docs/templates/DECISION-PACKET-TEMPLATE.md`](docs/templates/DECISION-PACKET-TEMPLATE.md)) is applied only as far as the packet states decisions as taken.

Never claim a test was run if it was not. Report each command run and its result; never use a skip flag to make a change pass, and never invent another command. Build and test commands (ADR-0042, ADR-0393, JDK 21 or later and Maven 3.9; the CI runs them on JDK 21, and the tests again on JDK 25):

| Goal | Command |
|---|---|
| Build and test everything but the tests tagged `platform`, `audio-device`, `gamepad-device` and `benchmark` | `mvn -B verify` |
| One module | `mvn -B -pl lionengine-<module> -am verify` |
| With the platform tests (they need a display: `xvfb-run -a` on Linux) | `mvn -B verify -Pplatform-tests` |
| With the tests that need a sound device (a desktop only, never CI, ADR-0070) | `mvn -B verify -Paudio-device-tests` |
| With the tests that need a physical gamepad (a desktop only, never CI, ADR-0121) | `mvn -B verify -Pgamepad-device-tests` |
| Only the benchmarks, with their time budgets (the non-blocking trend job, ADR-0079) | `mvn -B -pl lionengine-traits,lionengine-tilemap,lionengine-dynamics,lionengine-multiplayer,lionengine-scenery -am verify -Pbenchmark` |
| Structural checks | `python3 -I scripts/check-modules.py`, `python3 -I scripts/check-api-index.py`, `python3 -I scripts/check-provenance.py`, `python3 -I scripts/check-docs.py`, `python3 -I scripts/check-website.py` |
| Build the tutorial website (Node.js 22; only for a website change, never for an engine change) | `npm ci` then `npm run build` in `website/` |
| Regenerate the generated regions of the shared documents from their sources (ADR-0218) and the agent pack `docs/agent-pack/` from the API index, the guide and the public signatures (ADR-0405); `check-docs.py` fails while one is stale, so run it after any change of a public signature too | `python3 -I scripts/generate-docs.py` |
| Merge `main` into a branch that is behind or conflicts, regenerate, re-run the structural checks; resolve by hand only what it reports as a real conflict (exit code 2) | `python3 -I scripts/update-branch.py` |
| Check the declared files and reserved IDs of batches before running them in parallel; check a branch against its prompt before the push | `python3 -I scripts/dispatch-check.py <prompt files>`, `python3 -I scripts/dispatch-check.py --changed <prompt file>` |
| Look at a showcase game after a visual change: run it on a virtual display, play keys, save screenshots, then read the images (needs `xvfb-run`, `xdotool`, ImageMagick; a check, not a test, [`docs/testing.md`](docs/testing.md), "Looking at a game") | `scripts/screenshot-game.sh <game> <out.png> [key:Return wait:4 down:Right ...]` |
| Draw the trailer of a game from an edit list and recorded takes, or a part, a sheet or pictures of it (needs numpy, Pillow, ffmpeg; a tool, not a test, [`docs/trailer.md`](docs/trailer.md)) | `python3 -I scripts/trailer.py <edit.json> <out.mp4> [--plan --proof --stills <times> --from <s> --to <s>]` |
| Sonar check before the first push of a pull request (needs a token, [`docs/implementation-guide.md`](docs/implementation-guide.md) section 5); it runs the whole `mvn -B verify`, do not run both | `python3 -I scripts/check-sonar.py` |
| Android/DEX verification (ADR-0044, ADR-0114, Android SDK needed) | `mvn -B install`, then the Gradle tasks, the API index check `--android` and the emulator run of [`docs/android-compatibility.md`](docs/android-compatibility.md), "Android verification job", line "Commands": the one place that lists them |
| iOS verification (ADR-0543; the simulator needs macOS with Xcode) | `mvn -B install`, then the commands of [`docs/features/ios-frontend.md`](docs/features/ios-frontend.md), "Tests" |
| Web verification in a browser (ADR-0545) | `mvn -B install`, then the commands of [`docs/features/web-frontend.md`](docs/features/web-frontend.md), "Tests" |

## 8. Building a game with the engine

These rules apply when writing code that uses the engine (examples, demonstrators, games). For showcase work also read [lionengine-showcase/AGENTS.md](lionengine-showcase/AGENTS.md), which adds the rules of its games (their strings classes and tests). A game lives in its own repository, a copy of `b3dgs/sample-project`, whose `AGENTS.md` states them ([ADR-0540](docs/decisions/0540-a-game-lives-in-its-own-repository.md), [`docs/templates/GAME-AGENTS-TEMPLATE.md`](docs/templates/GAME-AGENTS-TEMPLATE.md)); the steps are in the guide, "Starting a game in its own repository".

- Use **only** classes and methods found in this repository's code, Javadoc or [`docs/api-index.md`](docs/api-index.md). Never rely on knowledge of other engines or of earlier LionEngine versions: their APIs differ.
- Start from [`docs/game-development-guide.md`](docs/game-development-guide.md) and the closest example in `examples`; copy its structure.
- Write a game in several packages named after what the code does (for example `scene`, `world`, `view`, `input`, `audio`, `save`), each with its `package-info.java`, never in one package: an example is small and may hold one, a game grows.
- Compile and run the tests after each change. A method that does not compile does not exist: search for the right one instead of inventing it.
- A game repository pins the engine at a revision (`scripts/engine.env`). An agent that starts a task there first compares the pin with the head of `main` of this repository, by reading only, and moves the pin when the engine is ahead, to a commit whose gate is green ([`docs/templates/GAME-AGENTS-TEMPLATE.md`](docs/templates/GAME-AGENTS-TEMPLATE.md)).
- A public API change is not complete without its compiled example, its API-index entry (REQ-DOC-001, REQ-DOC-002) and the regenerated agent pack (`python3 -I scripts/generate-docs.py`; [`docs/agent-pack/`](docs/agent-pack/SKILL.md) is what the agents of a game repository read instead of this repository, [ADR-0405](docs/decisions/0405-agent-pack-for-game-repositories.md)).
- If the engine lacks a needed capability, raise an engine change request instead of working around it inside the game.
- Every text a player sees (menus, option values, help lines, heads-up display, banners, subtitles, item names and descriptions) goes to strings files (`lionengine.strings`, ADR-0200), never into the code, in English, French, Spanish, German, Portuguese and Italian, and a new or changed text is written in the six files in the same change. A text that holds a game value takes it as a placeholder (`{0}`, `{n}`), never by concatenation. Stay in English: game names, key names, logs, exception messages and the engine examples.
- Work split between local and cloud agents: [`docs/agent-workflow.md`](docs/agent-workflow.md).

## 9. Changing the architecture

Any change to a module boundary, a public contract, a lifecycle strategy or a dependency between layers must:
1. be described in a proposal;
2. be assessed for its impacts;
3. be approved;
4. be recorded in `docs/decisions/`;
5. trigger the update of the affected diagrams, requirements and tests, and of the rules it changes in the documents that state them, in the same change.
