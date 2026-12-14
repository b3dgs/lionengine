---
name: engine-batch
description: Implement, build and verify a change in the LionEngine v11 repository - a feature batch of docs/features/, a Java change in a lionengine-* module, an engine example, or the pull request that carries it. Gives the fast build loop, the quality-gate pitfalls met in earlier batches and the pre-push sequence. Not for games written with the engine (they follow docs/templates/GAME-AGENTS-TEMPLATE.md).
---

# Engine batch: checklists and fast loop

Order of the work and what saved time in earlier batches. The rules live in [`AGENTS.md`](../../../AGENTS.md) and the
documents it links; if this file and a document disagree, the document wins: fix this file in the same pull request.
Every step below is a checklist item: do it, do not restate it in the report.

## 0. What to read (and what not to)

- [ ] The batch prompt: its "Files to read" list is exact. Read those files and sections, nothing else up front.
- [ ] The batch's page in `docs/features/` (the sections the prompt names), the ADRs it names.
- [ ] [`docs/implementation-guide.md`](../../../docs/implementation-guide.md) sections 2 to 5 and 9 (commands, checkstyle limits, Sonar
  rules, definition of done) for a Java batch; [`docs/testing.md`](../../../docs/testing.md) only for the kind of test the batch writes.
- [ ] The closest existing classes and their tests: copy their shape (constants, constructors, Javadoc layout).
- [ ] Only when the batch touches them: [`pitfalls-android.md`](pitfalls-android.md) (anything under `android/`, device tests, `AudioTrack`),
  [`pitfalls-desktop.md`](pitfalls-desktop.md) (`render-opengl`, `platform-lwjgl`, `input-glfw`, `input-sdl`, AWT window tests, shaders, golden images).
- Before the first edit, look for the batch already pushed by an earlier session whose pull request was never opened:
  `git ls-remote origin` lists the branches, and an unknown one is read with `git log origin/rewrite/v11..<branch>`
  (collision batch 6, 2026-12-07: the Fox Hop part waited on `claude/beautiful-johnson-7qd9l2`, its pull request refused
  by the auto-mode check; merged, then fixed for an ADR merged meanwhile).
- Not needed for a batch: the whole of `engine-features.md`, `requirements.md`, `traceability.md`, `open-questions.md` and `api-index.md`.
  Grep them for the identifiers of the batch, then edit the lines found in their sources, never in a generated region
  (`<!-- generated:begin ... -->`, ADR-0218): `docs/api-index/NNN-<part>.txt`, `docs/traceability/NNN-<AREA>.txt`, the
  `batch-status` block of the feature page, `docs/decisions/index/NNNN.txt`, `docs/open-questions/OQ-NNN.txt`, and the
  `area-state` line of an area of `engine-features.md`.
- The history before 2026-12-02 is one squashed root commit, so `git log` cannot show "the commit that declared" an old
  module: grep its name instead (`grep -rln "<module>" --exclude-dir=target .`). A new module touched (inventory batch 1,
  2026-12-04): the aggregator `pom.xml`, the `examples` POM, `modules.md` (row, status line, diagram), `overview.md`,
  `interfaces.md`, `testing.md`, `android-compatibility.md`, `api-index.md`, the glossary and the root `README.md`; the
  Android Gradle build reads its shared modules from the aggregator by itself.

## 1. Session setup (cloud container)

Use the active environment's startup instructions first. In a prepared environment verify `javac -version` and
`mvn -v`, keep its working JDK and managed proxy settings, and reuse current installed artifacts.
The setup below is specific to the Claude cloud image.

1. `export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 PATH=/usr/lib/jvm/java-21-openjdk-amd64/bin:$PATH`: JDK 21 is the
   minimum and what the CI jobs build on (ADR-0393). A JDK 25 builds and tests too, and the CI job `jdk25` does: a batch
   that changes the build, a JVM option or the LWJGL modules runs `mvn -B verify` and the platform tests on both.
2. If `~/.mavenrc` is missing, write it and `~/.m2/settings.xml`: the port of the agent proxy changes during a session
   (three ports in one session, 2026-12-11), and a port fixed in `settings.xml` then fails every download and the
   Sonar scanner ("Call to URL [https://api.sonarcloud.io/analysis/engine] failed: null"). Maven 3.9 reads `<port>`
   as a number before it substitutes `${env.*}`, so `~/.mavenrc`, run by `mvn` at each start, copies the port of
   `HTTPS_PROXY` into the file:

   ```bash
   mkdir -p ~/.m2; cat > ~/.mavenrc <<'RC'
   if [ -n "$HTTPS_PROXY" ] && [ -f "$HOME/.m2/settings.xml" ]; then
     MAVEN_PROXY_PORT=${HTTPS_PROXY##*:}; MAVEN_PROXY_PORT=${MAVEN_PROXY_PORT%%/*}
     sed -i "s|<port>[^<]*</port>|<port>$MAVEN_PROXY_PORT</port>|g" "$HOME/.m2/settings.xml"
   fi
   RC
   cat > ~/.m2/settings.xml <<'XML'
   <settings><proxies>
   <proxy><id>https</id><active>true</active><protocol>https</protocol><host>127.0.0.1</host><port>1</port></proxy>
   <proxy><id>http</id><active>true</active><protocol>http</protocol><host>127.0.0.1</host><port>1</port></proxy>
   </proxies></settings>
   XML
   ```

   Gradle needs nothing: it reads the proxy of `JAVA_TOOL_OPTIONS`, kept current. After a run on a stale port, delete
   the failures Maven cached (`grep -rl "Connection refused" ~/.m2/repository --include=resolver-status.properties
   --include=*.lastUpdated`), or it does not retry them before their update interval. A 429 from Maven Central is
   transient: retry after a minute.
3. Install the reactor once without tests, so that `-pl` builds of one module resolve their siblings:
   `mvn -B -q -T 1C install -DskipTests`. This is a cache warm-up only, never a check (see section 3).
4. Run step 3 before the first edit: it compiles the working tree, and stops at a module left half-edited, the modules
   after it (`examples`, `showcase`) then not being installed.

## 2. Before writing code

- [ ] List the points the documents leave open (AGENTS.md section 3) and ask them in **one** question round, each
  with the recommended option first. Record the answers and every detail left to the batch in the batch's new ADR.
- [ ] Take ADR and `OQ-*` numbers only from the "Reserved IDs" of the prompt, and edit only the files of its "Files you
  may edit" (ADR-0218, `docs/agent-workflow.md` "Running batches in parallel"). A file outside the set may be held by a
  running batch: ask; unattended, name it in the pull request. A prompt without reserved numbers, with other batches
  running: ask. Alone: check the next free ADR and `OQ-*` numbers right before writing them (`git fetch`, then `git
  ls-tree --name-only origin/rewrite/v11 docs/decisions/` and `git show origin/rewrite/v11:docs/open-questions.md | grep
  -o "OQ-[0-9][0-9]*" | sort -Vu | tail -1`; debug-overlay batch 1, 2026-12-06, renumbered from `ADR-0209` and `OQ-215` to
  `ADR-0215` and `OQ-219` while six other pull requests merged) and say in the pull request that they were not
  reserved. The Javadoc written before then cites the number too: renumber it in the batch's own files only (`git
  status --short` lists them; the merged batch keeps its number), then fast-forward onto the new base before the full
  build (output-filtering batch 5, 2026-12-01).

Code pitfalls met before (all modules):

- Design for the checkstyle limits of implementation-guide section 3 from the start; the ones hit most often:
  an anonymous class over 20 lines (move its body to a private method of the outer class), cyclomatic
  complexity over 10 (split into private helpers), more than 7 instantiated types in a class (data abstraction
  coupling: drop a convenience type such as a config object), more than 3 boolean operators in one expression
  (a small private predicate; a bitwise `&` or `|` inside the expression counts too, so name such a test in a local
  `final boolean`).
- Class fan-out and data abstraction coupling (composition batch 1, 2026-12-02): fan-out counts the types of fields,
  parameters, locals and return values, not a class literal (`GlContext.class`) nor the class of a static call; data
  abstraction coupling counts each `new X[0]` too. A platform near the limits moves its shared support objects to a holder
  class (`AwtSupport`) and its capability lookup to the class that owns the capabilities.
- An example drawing images reaches the data abstraction coupling of 7 quickly (`SheetGroup`, `BitmapFont`, the loader,
  the panel, the style, the model): take the game's `ImageCache` as an argument and build the `Resources` and the cache in
  its test, as a game owns them (inventory-ui batch 1, 2026-12-04).
- An example that encodes and decodes its documents (`JsonReader`, `Configuration`) besides its wiring (a store, a
  provider, the writer, the `Log` of `main`) passes the data abstraction coupling of 7: put each document's `encode` and
  `decode` in its nested record, which counts its own instantiations (save-data batch 2, 2026-12-05).
- Start each new Java file from the first 16 lines of an existing one: the license header has lines ending in
  `" * "` with a trailing space, which a generated file easily loses (checkstyle `HeaderCheck` then fails on line 3).
- An allocation test measures with `AllocationMeasure.steadyState(round, tolerance)` of the `core` test JAR
  (testing.md), never one warm-up run then one measured run: a late JIT compilation lands in the measure.
- Before the flush an object is pending: `storage.get(id)` throws for it, so set up a trait through the instance
  `storage.add(id)` returned.
- A cache belongs to the thread of its first use (ADR-0055) and passes to another thread only once that thread has ended
  (ADR-0119): a test that uses a cache on a second thread keeps the first one alive, or the refusal it expects does not
  happen. A failure on a thread the test started goes unseen: run the game on the test thread (platform tests).
- A list a game returns may be immutable: `List.of(...).contains(null)` throws a `NullPointerException`, so check
  its elements for `null` with an indexed loop (output-filtering batch 6). On a shared module, `Map.putIfAbsent`
  and `Map.getOrDefault` (API 24) and `String.join` (API 26) are native on the Android minimum, API 26 (ADR-0162, 2026-12-03); an API above 26 is used only once `android-compatibility.md` lists it as verified.
- The Write tool turns a `\uXXXX` escape of a Java source into the character itself: write a special character as
  `(char) 0xFEFF`, and check new files for non-ASCII characters before the build.
- A text resource is checked out with CRLF line endings on the Windows `desktop` job (`.gitattributes` fixes `*.sh` only):
  a test that searches its text for a `\n` normalizes it first (inventory batch 2, 2026-12-04).
- Generated images of a desktop example whose keys are fixed by shared data files (the catalog, a layout): put them in a
  sub-folder with its own `provenance.json` and serve it first, `new Resources(new ClassPathProvider(loader, sub), new
  ClassPathProvider(loader, root))`; a folder record covers one source, so generated PNG files beside hand-made JSON
  files would each need a `<file>.provenance.json` (inventory-ui batch 3, 2026-12-04).
- On Windows `File.getCanonicalPath()` resolves no symbolic link on a JDK 21, the minimum of the engine (it does from
  Java 24 only): a check that a file stays under a root compares real paths (`Path.toRealPath()` of the file, or of
  its nearest existing parent, against the real path of the root, as `FileRoot.isUnderRoot`), never canonical paths
  (ADR-0393, 2026-12-13: two tests of `resources-file` failed on the Windows job only).
- A test of an object that holds a file open (`ArchiveProvider`, a `URLClassLoader` over a JAR) closes it in an
  `@AfterEach`: on the Windows `desktop` job the `@TempDir` that holds the file cannot be deleted otherwise, and the
  test fails (resources batch 4, 2026-12-06).
- The getters of `CommandBuffer` take the submission index; `getEntry(rank)` gives the entry of a presentation rank (by
  layer, then submission): a widget that interleaves fills and texts (a list fills its selected row just before its
  text) submits its later fills after earlier texts (ui-widgets batch 4, 2026-12-06).
- Name a new example after a search of `lionengine-examples`: a simple name already used in another package
  (`examples.input.PlayersExample`) makes the API index ambiguous.

## 3. Inner loop

Measured in a 4-processor cloud container (2026-11-28):

| Goal | Command | Time |
|---|---|---|
| Install everything, no tests (warm-up) | `mvn -B -q -T 1C install -DskipTests` | 14 s (22 s without `-T 1C`) |
| One module, one test class, offline | `mvn -B -q -o -pl lionengine-<module> verify -Dtest='<Class>*' -Dsurefire.failIfNoSpecifiedTests=false` | 16 s |
| Full gate, parallel modules (while iterating) | `mvn -B -T 1C verify` | 47 s |
| Full gate, as documented (before the push) | `mvn -B verify` | 74 s |

- `-T 1C` passed the whole reactor once, but the CI and the documents run the build serially: use it to
  iterate, and run the documented serial `mvn -B verify` before the push. A failure seen only with `-T 1C` is
  investigated, not ignored.
- The warm-up with `-DskipTests` downloads no test provider: the first offline test run fails on
  `surefire-junit-platform` (absent); run that first one without `-o` (save-data batch 2, 2026-12-05).
- `-o` and `-Dtest` are for the loop only. The final check is the full gate of section 4, with no skip flag
  (implementation-guide section 2). Drop `-o` when a plugin artifact is missing.
- A module that depends on a changed sibling needs it installed first: `mvn -B -q install -DskipTests -pl
  lionengine-<sibling>`.
- Read failures from files, not from the console: checkstyle in `target/checkstyle-result.xml`
  (`grep "<error" lionengine-<module>/target/checkstyle-result.xml`), tests in
  `target/surefire-reports/TEST-*.xml`. With `-q`, a successful run prints nothing.
- To read a value a test measures (an allocation per round), print it and run the `test` phase with `-Dtest`: the bare
  `surefire:test` goal runs no test of the module (inventory-ui batch 3, 2026-12-04); the printed line is in the
  `<system-err>` or `<system-out>` of `target/surefire-reports/TEST-<class>.xml`, so a loop of runs greps it there
  (ui-widgets batch 3, 2026-12-06).
- To find exact step numbers or values for an example or a test, write a temporary probe test that dumps the
  state per step into the scratchpad, read it, then delete the probe before committing.
- A showcase game (Star Moth, 2026-12-02): run only its tests with `-Dtest='**/<package>/*Test'` (a class name alone also
  matches the other games); in a test, read nothing from a trait after its object was removed (the trait is recycled and
  reset), flush pending objects with one step before counting them, and give a tap more frames under a time scale below 1
  (fewer steps per frame). To look at the game, a temporary probe test opens the AWT platform under `xvfb-run -a -s
  "-screen 0 1400x900x24"`, posts key events to the inbox and saves `java.awt.Robot` screen captures; the pointer of
  Xvfb sits in the middle of the window and chooses the menu option under it. A new game also needs its launcher in the
  `desktop` list and its folder in `showcaseAssets` of `android/showcase/build.gradle.kts`.
- A showcase game with engine modules the others do not use (Grim Hollow, 2026-12-05): add them to `gameModules` of
  `android/showcase/build.gradle.kts` too, its sources being compiled there even without an activity. Its `Assets` class
  passes the data abstraction coupling of 7 at once: load the catalog, the style and the panels in a second holder
  through a static factory.
- A showcase game played by touch with virtual buttons and a pointer play (Grim Hollow on Android, 2026-12-05): on
  Android pointer `0` is whichever finger touched first, often the one on a button, so read the aiming finger from every
  pointer (the first one that did not touch down on a button), not from `PointerButton.LEFT`; `InventoryUi` has no hit
  test for the game, so a press that must become a tap, a long press or a carry is decided at the release, the screen
  telling at the touch down (`update` with no press) whether the finger is its own. Run the tests of a game delegated to `test-writer` only once it has finished: both builds
  share the `target` folder of the module.
- A showcase game that builds something from the sheets during play (a `TileMap` of a generated level) passes its headless
  `GameTest` and fails in a real window: the loop of a desktop platform runs on another thread than the one that loaded
  the cache (ADR-0018). Create such objects with the assets and draw over them, and start that path from the game's
  `LaunchTest`. `jacoco.exec` appends: delete `target/jacoco*.exec` after a probe run, before reading the coverage
  (Grim Hollow update, 2026-12-05).
- A batch that adds a property to the aggregator `pom.xml` (a dependency version such as `lwjgl.version`) installs
  it with `mvn -B -q -N install` before a `-pl` build of a module that depends on a sibling using it: the parent
  POM in the local repository is otherwise stale and the property unresolved (input batch 7, 2026-12-01).
- A change of the parent POM or of the checkstyle rules is tried before it is published (parent rewrite, 2026-12-07):
  `mvn -B -q install` in a checkout of `b3dgs-buildtools`, then of `b3dgs-parent`; the engine build then reads both from
  `~/.m2`, a local install being newer than the published snapshot. The Gradle build of `android/` and the CI still read
  the published parent, so the parent is published before the engine pull request that needs it.
- After merging a newer `origin/rewrite/v11`, install the reactor again (`mvn -B -q -o -T 1C install -DskipTests`):
  a `-pl` build otherwise compiles a module against the stale JARs of the siblings another pull request changed.
- A window test of a `ui` menu under `xvfb-run` (ui-widgets batch 5, 2026-12-07): the pointer of Xvfb rests in the middle
  of the window and its hover focuses the button under it, so keys sent from there navigate from that button (to Quit,
  stopping the loop); drive such a test by a mouse event sent to the canvas, its position mapped through the scaling of
  the window, and take its capture with `RenderBackend.capture` right after a present.
- After a Maven Central 429, `-o` may refuse a POM first downloaded as a plugin dependency ("present, but
  unavailable": its `_remote.repositories` names `central-plugins` only); append the line `<file>>central=` to that file
  (the same file of Maven Central) instead of waiting.

## 4. Pre-push sequence

Run in this order; each step must pass before the next. Push once, when everything passes. Local commits may be amended
until the first push; later pushes only fix CI, grouped into one push.

- [ ] 1. `mvn -B verify` on the whole reactor (serial, no skip flag).
- [ ] 2. `python3 -I scripts/generate-docs.py` (its result is committed with the sources), then `python3 -I
  scripts/check-modules.py`, `check-api-index.py`, `check-provenance.py`, `check-docs.py`; with a prompt that declares its files,
  `python3 -I scripts/dispatch-check.py --changed <prompt file>` (the prompt saved in the scratchpad).
- [ ] 3. Coverage of the new classes at least 80 %: the build writes only `jacoco.xml`; for the CSV run
  `mvn -B -q org.jacoco:jacoco-maven-plugin:report -pl lionengine-<module>` after the tests ran, then read
  `lionengine-<module>/target/site/jacoco/jacoco.csv`.
- [ ] 4. `git add -A`, then `python3 -I scripts/check-sonar.py` in the background (several minutes). It may report issues in
  files the batch did not touch: fix them too, and run it again until it prints `No issue beyond those of rewrite/v11`.
- [ ] 5. Commit as a Conventional Commit (`feat(inventory): ...`, `docs/conventions.md` "Commits and pull requests"; the pull request title follows the same format, it becomes the squash commit), with a `Refs: REQ-*, ADR-NNNN` footer and the attribution lines of the session.

Sonar rules missed in earlier batches, beyond the table of implementation-guide section 5:

- restricted names (`record`, `var`, `yield`); wildcard return types; fields differing only by case (S1845, a record's
  `LEVEL` constant beside its `level` component too);
- `int` arithmetic widened to `long`; negated ternaries; floating-point equality (S1244: `Double.compare(a, b) == 0`);
- more than 7 constructor parameters (S107); more than one throwing call in an `assertThrows` lambda (S5778,
  an argument built inside the lambda counts: build it in a local first);
  `throws` clauses a method cannot throw (S1130);
- `this` exposed from a constructor (S3366: register listeners in a static factory);
- an `int` sum passed as a `float` render position: compute it in an `int` local and pass `(float) local` (casting the sum,
  float arithmetic and no cast each raise one of S1905, S2164, S2184, S9395);
- a private helper of the outer class used only by a nested record (S3398: make it package-private);
- `CopyOnWriteArrayList.add`/`remove` (S2250: an array replaced at each change), `ArrayList.contains` and `remove(Object)`
  (S2250 too: a private indexed `indexOf` loop and `remove(int)`, inventory-ui batch 2); a getter returning a field of
  another name, such as an unmodifiable view (S4275: name the view after the getter); POM lines over 120 characters.

## 5. Documents to update

AGENTS.md section 7 and implementation-guide section 9 are the rule; in practice a batch edits:

- [ ] its feature page: "State", the acceptance boxes and the `batch-status` block at its end (`done`, `remaining`, and
  `next-rank` dropped when nothing is left); never the tables or the "Next batch" pointer of `docs/features/README.md`;
- [ ] its `REQ-*` rows in `docs/traceability/NNN-<AREA>.txt` (a row many batches extend, such as `REQ-DOC-001` or
  `REQ-RT-006`, through an addendum line `+ REQ-<ID> | Tests | <text>` in the file of its own area), its row and example
  in `docs/api-index/NNN-<part>.txt`, its ADR with `docs/decisions/index/NNNN.txt`; `docs/roadmap.md` only when a phase,
  its content or the order changes;
- [ ] `docs/engine-features.md` only when what a game can do changes: the section of its area and its `area-state` line;
- [ ] then `python3 -I scripts/generate-docs.py`: the generated regions are committed with their sources;
- [ ] the others (`contracts.md`, `interfaces.md`, `testing.md`, `android-compatibility.md`, `dependencies.md`, `glossary.md`) only
  when a rule, seam, type list, measured value or dependency changes ([`docs/documentation.md`](../../../docs/documentation.md), "One place per fact").

Write each fact once, in the document that owns it, and link it from the others: do not copy a batch description into
several documents. To find the stale mentions, grep before editing, for example
`grep -rn -i "batch <n>\|next batch\|<old value>" docs`. Run `python3 -I scripts/check-docs.py` after the last edit.

- `check-api-index.py` accepts only public compiled main types in the "Entry-point types" column of `api-index.md`: name a contract suite or a fake of a test JAR in the "Notes" column instead (multiplayer batch 7).

## 6. Pull request and merge

- [ ] Branch from `origin/rewrite/v11`, never `master`; one pull request against `rewrite/v11`, opened once, ready for review,
  when the batch is complete, with the headings of `PULL_REQUEST_TEMPLATE.md`; then subscribe to its activity.
- [ ] Behind `rewrite/v11` or conflicting: `python3 -I scripts/update-branch.py` merges the base, regenerates the generated
  regions and re-runs the structural checks; then `mvn -B verify` when it says the merge brought code, and push. Only
  its exit code 2 (a real conflict, listed) needs a hand resolution.
- [ ] For [Codex branches](../../../docs/agent-workflow.md#codex-pull-requests), report the checks and leave the pull request open for manual merge. The automatic merge and runner exceptions below apply only to eligible branches.
- [ ] The `merge` job of `build.yml` merges it (branches `claude/*`, `packet/*`, `ccr-*`) once the check `required` of the
  same run passes: every job of the tier of the build (ADR-0395). Standard tier: the `linux` job (build, tests, Sonar
  quality gate, documentation and structural checks), `desktop (windows-latest)` and [Android as planned](../../../docs/testing.md#test-selection-and-ci-timings) (ADR-0397). Full tier, when
  the pull request matches a full rule, has uncertain impact or carries the label `full-build`, runs all suites, complete Android,
  `desktop (macos-latest)`, `jdk25` and the four `architectures` jobs (Windows x86 and Linux x86 on a 32-bit JDK,
  Windows ARM64, Linux ARM64). Check the tier before the push with
  `git diff --name-only origin/rewrite/v11... | python3 -I scripts/build-tier.py`; add the label `full-build` when the
  scope is platform related (timing, memory, file paths, natives, a JVM option, a fix of the gate) and the tier comes
  out standard. The benchmarks do not run on a pull request: a batch that
  touches a benchmarked path starts the workflow `benchmark.yml` by hand on its branch to read them (ADR-0269). A pull request of
  documentation only (`docs/`, `.claude/`, `local-agents/`, root Markdown files) runs no `build.yml`:
  `.github/workflows/auto-merge-agent-prs.yml` merges it after `check-docs.py`. Merge by hand only if the CI cannot
  (a macOS runner that GitHub does not provide, with every other job green: `AGENTS.md` section 6);
  close only if the pull request must not be merged.
- [ ] After the merge: the head branch is gone, and the `build` run of `rewrite/v11` for the merge commit is green with no
  cancelled job (it runs `linux` only; the other jobs of the tier ran on the pull request), and the `benchmark` run of
  that commit (`benchmark.yml`) has its report. A Maven Central
  429 in a setup step is not a code failure: re-run the failed jobs once. A branch ruleset can refuse the deletion (HTTP
  422 "Cannot delete this branch" in the merge job log, a warning only): report it, do not work around it.
- [ ] Open points: asked in one round before coding; without an answer, `open-questions.md`, the assumption in the report, the
  work reversible.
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
  raw output.
- Once the pull request is open, let CI events wake the session; do not poll. The pull request being merged by the CI
  itself, only the post-merge build needs one check.
- A lesson of the batch goes in one bullet here or in a pitfalls file, dated, in the section it belongs to; replace a
  bullet that is no longer true instead of adding one beside it.
