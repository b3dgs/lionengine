---
name: engine-batch
description: Implement, build and verify a change in the LionEngine v11 repository - a feature batch of docs/features/, a Java change in a lionengine-* module, an engine example, or the pull request that carries it. Gives the fast build loop, the known pitfalls of the quality gates and the pre-push sequence. Not for games written with the engine (they follow docs/templates/GAME-AGENTS-TEMPLATE.md).
---

# Engine batch: checklists and fast loop

Order of the work and what saves time. The rules live in [`AGENTS.md`](../../../AGENTS.md) and the
documents it links; if this file and a document disagree, the document wins: fix this file in the same pull request.
Every step below is a checklist item: do it, do not restate it in the report.

## 0. What to read (and what not to)

- [ ] The batch prompt: its "Files to read" list is exact. Read those files and sections, nothing else up front.
- [ ] The batch's page in `docs/features/` (the sections the prompt names): it holds the rules in force. A decision record is
  opened by its number, only when the reason of a rule is needed.
- [ ] [`docs/implementation-guide.md`](../../../docs/implementation-guide.md) sections 2 to 5 and 9 (commands, checkstyle limits, Sonar
  rules, definition of done) for a Java batch; [`docs/testing.md`](../../../docs/testing.md) only for the kind of test the batch writes.
- [ ] The closest existing classes and their tests: copy their shape (constants, constructors, Javadoc layout).
- [ ] Only when the batch concerns them, the pitfalls notes:

  | File | Read when |
  |---|---|
  | [`pitfalls-java.md`](pitfalls-java.md) | Before writing Java: checkstyle limits, Sonar rules, engine traps, a new module |
  | [`pitfalls-showcase.md`](pitfalls-showcase.md) | A showcase game, a `ui` menu in a window |
  | [`pitfalls-android.md`](pitfalls-android.md) | Anything under `android/`, device tests, `AudioTrack` |
  | [`pitfalls-desktop.md`](pitfalls-desktop.md) | `render-opengl`, `platform-lwjgl`, `input-glfw`, `input-sdl`, AWT window tests, shaders, golden images |
  | [`setup.md`](setup.md) | `javac` or `mvn` missing, a failing Maven download, a change of the parent POM |
- Before the first edit, look for the work already pushed by another session whose pull request was never opened:
  `git ls-remote origin` lists the branches, and an unknown one is read with `git log origin/main..<branch>`.
- Not needed for a batch: the whole of `engine-features.md`, `requirements.md`, `traceability.md`, `open-questions.md` and `api-index.md`.
  Grep them for the identifiers of the batch, then edit the lines found in their sources, never in a generated region
  (`<!-- generated:begin ... -->`, ADR-0218): `docs/api-index/NNN-<part>.txt`, `docs/traceability/NNN-<AREA>.txt`, the
  head of the feature page, `docs/decisions/index/NNNN.txt`, `docs/open-questions/OQ-NNN.txt`, and the
  `area-state` line of an area of `engine-features.md`.

## 1. Session setup

- [ ] Follow the startup instructions of the environment, check `javac -version` (21 or later, ADR-0393) and `mvn -v`,
  and keep its JDK and proxy settings. Something missing or a failing download: [`setup.md`](setup.md).
- [ ] Before the first edit, install the reactor once without tests, so that `-pl` builds of one module resolve their
  siblings: `mvn -B -q -T 1C install -DskipTests`. A cache warm-up only, never a check (section 3); it stops at a module
  left half-edited, the modules after it (`examples`, `showcase`) then not being installed.
- A batch that changes the build, a JVM option or the LWJGL modules runs `mvn -B verify` and the platform tests on
  JDK 21 and on JDK 25, as the CI job `jdk25` does.

## 2. Before writing code

- [ ] List the points the documents leave open (AGENTS.md section 3) and ask them in **one** question round, each
  with the recommended option first. State each answer and each detail left to the batch as a rule of the
  feature page, its reason in a new ADR when it fixes a contract, a lifecycle, a boundary or a dependency.
- [ ] Take ADR and `OQ-*` numbers only from the "Reserved IDs" of the prompt, and edit only the files of its "Files you
  may edit" (ADR-0218, `docs/agent-workflow.md` "Running batches in parallel"). A file outside the set may be held by a
  running batch: ask; unattended, name it in the pull request. A prompt without reserved numbers, with other batches
  running: ask. Alone: check the next free ADR and `OQ-*` numbers right before writing them (`git fetch`, then `git
  ls-tree --name-only origin/main docs/decisions/` and `git grep -hoE "OQ-[0-9]+" origin/main --
  docs/open-questions.md docs/open-questions docs/decisions/index | sort -Vu | tail -1`) and say in the pull request that they were not
  reserved. The Javadoc written before then cites the number too: renumber it in the batch's own files only (`git
  status --short` lists them; the merged batch keeps its number), then fast-forward onto the new base before the full
  build.

For a Java batch, read [`pitfalls-java.md`](pitfalls-java.md) now: designing for the checkstyle limits from the start
is cheaper than splitting a class after the build.

## 3. Inner loop

The times are orders of magnitude in a 4-processor cloud container with nothing else running:

| Goal | Command | About |
|---|---|---|
| Install everything, no tests (warm-up) | `mvn -B -q -T 1C install -DskipTests` | 1 to 3 min |
| One module, one test class, offline | `mvn -B -q -o -pl lionengine-<module> verify -Dtest='<Class>*' -Dsurefire.failIfNoSpecifiedTests=false` | under a minute |
| Full gate, parallel modules (while iterating) | `mvn -B -T 1C verify` | 5 min |
| Full gate, as documented (before the push; `scripts/check-sonar.py` runs it) | `mvn -B verify` | 8 min |
| Full gate with the platform tests, under Xvfb | `xvfb-run -a -s "-screen 0 1280x1024x24 -noreset" mvn -B verify -Pplatform-tests` | 11 min and more |

- Offline (`-o`) with `-pl`, Maven may refuse an artifact it downloaded from another repository ("present, but
  unavailable"): add `-Daether.enhancedLocalRepository.trackingFilename=_offline.repositories`.
- Under Xvfb, keep the option `-noreset` of the CI: without it GLFW sometimes fails to start ("GLFW not initialized").

- The CI and the documents run the build serially: use `-T 1C` to iterate, and the serial `mvn -B verify` runs before the push, inside `scripts/check-sonar.py`. A failure seen only with `-T 1C` is
  investigated, not ignored.
- The warm-up with `-DskipTests` downloads no test provider: the first offline test run fails on
  `surefire-junit-platform` (absent); run that first one without `-o`.
- `-o` and `-Dtest` are for the loop only. The final check is the full gate of section 4, with no skip flag
  (implementation-guide section 2). Drop `-o` when a plugin artifact is missing.
- A module that depends on a changed sibling needs it installed first: `mvn -B -q install -DskipTests -pl
  lionengine-<sibling>`.
- In a worktree of a parallel run, call Maven only through the wrapper your prompt names: it passes a local
  repository of its own, so that an `install` does not replace the snapshots of the other worktrees and of the games
  pinned on the machine (`docs/agent-workflow.md`, "Single-session orchestration", pitfalls).
- Read failures from files, not from the console: checkstyle in `target/checkstyle-result.xml`
  (`grep "<error" lionengine-<module>/target/checkstyle-result.xml`), tests in
  `target/surefire-reports/TEST-*.xml`. With `-q`, a successful run prints nothing.
- To read a value a test measures (an allocation per round), print it and run the `test` phase with `-Dtest`: the bare
  `surefire:test` goal runs no test of the module; the printed line is in the
  `<system-err>` or `<system-out>` of `target/surefire-reports/TEST-<class>.xml`, so a loop of runs greps it there.
- To find exact step numbers or values for an example or a test, write a temporary probe test that dumps the
  state per step into the scratchpad, read it, then delete the probe before committing.
- A batch that adds a property to the aggregator `pom.xml` (a dependency version such as `lwjgl.version`) installs
  it with `mvn -B -q -N install` before a `-pl` build of a module that depends on a sibling using it: the parent
  POM in the local repository is otherwise stale and the property unresolved.
- After merging a newer `origin/main`, install the reactor again (`mvn -B -q -o -T 1C install -DskipTests`):
  a `-pl` build otherwise compiles a module against the stale JARs of the siblings another pull request changed.

## 4. Pre-push sequence

Run in this order; each step must pass before the next. Push once, when everything passes. Local commits may be amended
until the first push; later pushes only fix CI, grouped into one push.

- [ ] 1. `python3 -I scripts/generate-docs.py` (its result is committed with the sources; it also regenerates
  `docs/agent-pack/`, stale after any change of a public signature, an API index row or the guide, ADR-0405), then `python3 -I
  scripts/check-modules.py`, `check-api-index.py`, `check-provenance.py`, `check-docs.py`, `check-website.py` (the API index check reads the compiled classes of the loop build); with a prompt that declares its files,
  `python3 -I scripts/dispatch-check.py --changed <prompt file>` (the prompt saved in the scratchpad).
- [ ] 2. Commit as a Conventional Commit (`feat(inventory): ...`, `docs/conventions.md` "Commits and pull requests"; the pull request title follows the same format, it becomes the squash commit), with a `Refs: REQ-*, ADR-NNNN` footer and the attribution lines of the session.
- [ ] 3. `python3 -I scripts/check-sonar.py` in the background, on the commit: it is the `mvn -B verify` of the whole
  reactor, then the analysis (about 20 minutes), so do not run the plain command too. It refuses an uncommitted
  file, since SonarCloud would leave its issues unreported. It may report issues in files the batch did not touch: fix
  them too, amend the commit, and run it again until it prints `No issue beyond those of main`. Without a Sonar token,
  run `mvn -B verify` on the whole reactor instead (serial, no skip flag), and report the analysis as not run.
- [ ] 4. Coverage of the new classes at least 80 %: the build writes only `jacoco.xml`; for the CSV run
  `mvn -B -q org.jacoco:jacoco-maven-plugin:report -pl lionengine-<module>` after the tests ran, then read
  `lionengine-<module>/target/site/jacoco/jacoco.csv`.

- A Sonar issue the table of implementation-guide section 5 does not explain: [`pitfalls-java.md`](pitfalls-java.md).

## 5. Documents to update

AGENTS.md section 7 and implementation-guide section 9 are the rule; in practice a batch edits:

- [ ] its feature page, in the present tense (`docs/documentation.md`, "A feature page"): the rules it changed, the
  `- State:` line, "Tests" and "Not done"; no dated entry, no batch number, never the tables of `docs/features/README.md`;
- [ ] its `REQ-*` rows in `docs/traceability/NNN-<AREA>.txt` (a row many batches extend, such as `REQ-DOC-001` or
  `REQ-RT-006`, through an addendum line `+ REQ-<ID> | Tests | <text>` in the file of its own area), its row and example
  in `docs/api-index/NNN-<part>.txt`, its ADR with `docs/decisions/index/NNNN.txt`, and the rules this decision changes in the documents that state them;
  a question it answers removed from `docs/open-questions.md` with its file, its number kept in the `resolution:` line of
  that index file; `docs/roadmap.md` only when a phase, its content or the order changes;
- [ ] `docs/engine-features.md` only when what a game can do changes: the section of its area and its `area-state` line;
- [ ] then `python3 -I scripts/generate-docs.py`: the generated regions are committed with their sources;
- [ ] the others (`contracts.md`, `interfaces.md`, `testing.md`, `android-compatibility.md`, `dependencies.md`, `glossary.md`) only
  when a rule, seam, measured value or dependency changes ([`docs/documentation.md`](../../../docs/documentation.md), "The end of a task").

Write each fact once, in the document that owns it, and link it from the others: do not copy a batch description into
several documents. To find the stale mentions, grep before editing, for example
`grep -rn -i "<old value>\|<old name>" docs --exclude-dir=decisions`. Run `python3 -I scripts/check-docs.py` after the last edit.

- `check-api-index.py` accepts only public compiled main types in the "Entry-point types" column of `api-index.md`: name a contract suite or a fake of a test JAR in the "Notes" column instead.

## 6. Pull request and merge

- [ ] Branch from `origin/main`; one pull request against `main`, opened once, ready for review,
  when the batch is complete, with the headings of `PULL_REQUEST_TEMPLATE.md`; then subscribe to its activity.
- [ ] Behind `main` or conflicting: `python3 -I scripts/update-branch.py` merges the base, regenerates the generated
  regions and re-runs the structural checks; then the tests of the modules both sides changed when it says the merge brought code, and push. Only
  its exit code 2 (a real conflict, listed) needs a hand resolution.
- [ ] Tier (`AGENTS.md` section 6, ADR-0602): fast, Linux only. Read its plan before the push with
  `git diff --no-renames --name-only origin/main... | python3 -I scripts/build-tier.py --fast`, and add the label `full-build`
  when a defect of another system is likely (timing, memory, file paths, natives, a JVM option) or for a fix of the gate.
  The full tier of a pull request builds one architecture, Windows x86: a fix for Windows ARM64, Linux ARM64,
  Linux x86 or macOS x64 is proved by `build.yml` started by hand on its branch (ADR-0530, ADR-0552).
  The benchmarks do not run on a pull request: a batch that touches a benchmarked path starts the
  workflow `benchmark.yml` by hand on its branch to read them (ADR-0269).
- [ ] Merge: the `merge` job of `build.yml` merges a `claude/*`, `codex/*`, `packet/*` or `ccr-*` branch once the check
  `required` of the same run passes. A pull request of documentation only (`docs/`, `.claude/`, `.agents/`,
  `local-agents/`, `website/`, `presentation/`, root Markdown files, the `AGENTS.md` and `CLAUDE.md` of the showcase)
  runs no
  `build.yml`: `.github/workflows/auto-merge-agent-prs.yml` merges it after `check-docs.py`. Merge by hand only in the
  runner case of `AGENTS.md` section 6; close only if the pull request must not be merged.
- [ ] After the merge: the head branch is gone, the gate of `main` (the `build` run named `full build gate`) that
  holds the merge commit is running or pending, and is looked at when it ends (the coordinator does for a set of
  branches; a pending gate cancelled by a later merge is normal, the later one holds the commit), and the `benchmark` run of
  that commit (`benchmark.yml`) has its report when the merge changed a benchmarked module or one of its dependencies
  (its job is skipped otherwise, ADR-0530). A Maven Central
  429 in a setup step is not a code failure: re-run the failed jobs once. A branch ruleset can refuse the deletion (HTTP
  422 "Cannot delete this branch" in the merge job log, a warning only): report it, do not work around it.
- [ ] End with the AGENTS.md section 7 report and the next prompt from
  [`docs/templates/BATCH-PROMPT-TEMPLATE.md`](../../../docs/templates/BATCH-PROMPT-TEMPLATE.md), with its model, effort and exact files to read.

## 7. Token economy

- Read the files the prompt lists and the closest existing classes; grep a long document for the lines to change instead
  of reading it whole.
- Send build, Sonar and probe output to the scratchpad and read only the failing lines (`grep "<error"`,
  `Tests run:.*Fail`, `tail`); use `mvn -q`.
- Edit each document once, from one read, with exact-text replacements batched in one script.
- Delegate (`docs/agent-workflow.md`, "Cloud model routing"): the stale-mention sweep and the structural checks to
  `docs-checker` (Haiku), unit tests for a settled API to `test-writer` (Sonnet); read their short reports, not their
  raw output. A subagent reads `AGENTS.md` and the sections of this file its task names, not the pitfalls of other
  platforms.
- Once the pull request is open, let CI events wake the session; do not poll. The pull request being merged by the CI
  itself, only the post-merge build needs one check.
- A lesson of the batch goes in one bullet of the pitfalls file it belongs to, stated as a rule without a date nor a
  batch, or here when it changes the order of the work; replace a bullet that is false instead of adding one beside it.
  Keep this file under 16 KB:
  every engine session reads it whole.
