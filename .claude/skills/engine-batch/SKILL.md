---
name: engine-batch
description: Implement, build and verify a change in the LionEngine v11 repository - a feature batch of docs/features/, a Java change in a lionengine-* module, an engine example, or the pull request that carries it. Gives the fast build loop, the quality-gate pitfalls met in earlier batches and the pre-push sequence. Not for games written with the engine (they follow docs/templates/GAME-AGENTS-TEMPLATE.md).
---

# Engine batch: fast loop and pre-push sequence

This skill only orders the work and records what saved time in earlier batches. The rules live in
[`AGENTS.md`](../../../AGENTS.md) and the documents it links; this file never restates them. If this file and
a document disagree, the document wins: fix this file in the same pull request.

Read first, always: [`AGENTS.md`](../../../AGENTS.md), the batch's page in `docs/features/`, the ADRs it names,
[`docs/implementation-guide.md`](../../../docs/implementation-guide.md) (commands, checkstyle limits, Sonar rules,
Android constraints, definition of done) and [`docs/testing.md`](../../../docs/testing.md).

## 1. Session setup (cloud container)

1. `export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64`.
2. If `~/.m2/settings.xml` has no proxy, write one from `HTTPS_PROXY` (its port changes between sessions, even
   after a restart in one session):

   ```bash
   p=${HTTPS_PROXY##*:}; p=${p%%/*}; mkdir -p ~/.m2; cat > ~/.m2/settings.xml <<EOF
   <settings><proxies>
   <proxy><id>https</id><active>true</active><protocol>https</protocol><host>127.0.0.1</host><port>$p</port></proxy>
   <proxy><id>http</id><active>true</active><protocol>http</protocol><host>127.0.0.1</host><port>$p</port></proxy>
   </proxies></settings>
   EOF
   ```

   A 429 from Maven Central is transient: retry after a minute.
3. Install the reactor once without tests, so that `-pl` builds of one module resolve their siblings:
   `mvn -B -q -T 1C install -DskipTests`. This is a cache warm-up only, never a check (see section 3).

## 2. Before writing code

- List the points the documents leave open (AGENTS.md section 3) and ask them in **one** question round, each
  with the recommended option first. Record the answers and every detail left to the batch in the batch's new ADR.
- Read the closest existing classes and copy their shape (constants, constructors, Javadoc layout, tests).
- Design for the checkstyle limits of implementation-guide section 3 from the start; the ones hit most often:
  an anonymous class over 20 lines (move its body to a private method of the outer class), cyclomatic
  complexity over 10 (split into private helpers), more than 7 instantiated types in a class (data abstraction
  coupling: drop a convenience type such as a config object), more than 3 boolean operators in one expression
  (a small private predicate; a bitwise `&` or `|` inside the expression counts too, so name such a test in a local
  `final boolean`).
- Start each new Java file from the first 16 lines of an existing one: the license header has lines ending in
  `" * "` with a trailing space, which a generated file easily loses (checkstyle `HeaderCheck` then fails on line 3).
- An allocation test measures with `AllocationMeasure.steadyState(round, tolerance)` of the `core` test JAR
  (testing.md), never one warm-up run then one measured run: a late JIT compilation lands in the measure.
- Before the flush an object is pending: `storage.get(id)` throws for it, so set up a trait through the instance
  `storage.add(id)` returned.
- A cache belongs to the thread of its first use (ADR-0055) and passes to another thread only once that thread has ended
  (ADR-0119): a test that uses a cache on a second thread keeps the first one alive, or the refusal it expects does not
  happen. A failure on a thread the test started goes unseen: run the game on the test thread (platform tests).
- Check the next free ADR number again right before writing the ADR (`git fetch` then `git ls-tree --name-only
  origin/rewrite/v11 docs/decisions/`): another pull request may have taken it while the batch ran. The Javadoc
  written before then cites the number too: renumber it in the batch's own files only (`git status --short` lists
  them; the merged batch keeps its number), then fast-forward onto the new base before the full build (output-filtering
  batch 5, 2026-12-01).
- A list a game returns may be immutable: `List.of(...).contains(null)` throws a `NullPointerException`, so check
  its elements for `null` with an indexed loop (output-filtering batch 6). On a shared module, `Map.putIfAbsent`
  (API 24) and `String.join` (API 26) fail the lint `NewApi` of API 21: use `get` then `put`, and a `StringBuilder`.
- The Write tool turns a `\uXXXX` escape of a Java source into the character itself: write a special character as
  `(char) 0xFEFF`, and check new files for non-ASCII characters before the build.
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
- `-o` and `-Dtest` are for the loop only. The final check is the full gate of section 4, with no skip flag
  (implementation-guide section 2). Drop `-o` when a plugin artifact is missing.
- A module that depends on a changed sibling needs it installed first: `mvn -B -q install -DskipTests -pl
  lionengine-<sibling>`.
- Read failures from files, not from the console: checkstyle in `target/checkstyle-result.xml`
  (`grep "<error" lionengine-<module>/target/checkstyle-result.xml`), tests in
  `target/surefire-reports/TEST-*.xml`. With `-q`, a successful run prints nothing.
- To find exact step numbers or values for an example or a test, write a temporary probe test that dumps the
  state per step into the scratchpad, read it, then delete the probe before committing.
- Device tests under `android/` need an emulator, which the container cannot start (no `/dev/kvm`). Check their logic
  on the JVM with a temporary JUnit 5 copy in the module's test sources, run it, delete it, and say so in the pull
  request. The rest of the Android build runs locally (network batch 7, 2026-12-01): unzip the latest
  `commandlinetools-linux-*_latest.zip` of `dl.google.com/android/repository` into
  `<scratchpad>/android-sdk/cmdline-tools/latest`, accept the licenses (`yes | sdkmanager --sdk_root=... --licenses`),
  install `"platforms;android-37.0" platform-tools` (the package is `android-37.0`; `android-37` is not found), then
  after `mvn -B -q install -DskipTests` run in `android/` `ANDROID_HOME=<sdk> ./gradlew --no-daemon :api-lint:lintDebug
  :platform-android:testDebugUnitTest :input-android:testDebugUnitTest :audio-android:testDebugUnitTest
  :verification:verifyDebugDex
  :verification:verifyReleaseDex :verification:assembleDebugAndroidTest :examples:assembleDebug` (lint, the JVM tests
  of the Android modules, D8, R8,
  test APK, examples APK; a few minutes the first time, the Gradle plugin downloading the build tools itself), then
  `python3 -I scripts/check-api-index.py --android`. The proxy port changes when the worker restarts: write
  `~/.m2/settings.xml` again (section 1) before the next Maven run.
- A batch that adds a property to the aggregator `pom.xml` (a dependency version such as `lwjgl.version`) installs
  it with `mvn -B -q -N install` before a `-pl` build of a module that depends on a sibling using it: the parent
  POM in the local repository is otherwise stale and the property unresolved (input batch 7, 2026-12-01).
- A device test whose clock is an Android `AudioTrack` (Android batch 4, 2026-12-01): the track takes its frames in
  periods of the platform mixer, so the mixed position jumps by a period; drive the time of such a test by a timeline
  that does not follow the jumps (each target the previous one plus the frames), never by the current position plus
  the frames, or the excess adds up and breaks the "not before" checks. Check the logic on the JVM against a fake device
  consuming at the pace of a track in periods of 240 to 2,048 frames, then delete the copy.
- `AudioTrack.pause()` and `stop()` interrupt a blocked `write`, which then returns a negative status on API 21 and 22
  when it wrote nothing (`-EINTR`), and a resumed streaming track waits for a full buffer before it plays (Android
  batch 4): a writer must treat a failed write during a pause as a wait, not as a dead track. A JVM fake cannot show it;
  only the device test did.
- SDL virtual gamepads (`VirtualGamepad` of the `input-sdl` test JAR) are sampled when SDL updates its gamepads, about
  every millisecond: a press and release set back to back are one unseen state, so a test waits for each change to
  reach the game before the next one (input batch 7).
- GL code of `render-opengl` cannot be trusted from `FakeGl` alone (Android batch 1, 2026-12-01): since LWJGL platform
  batch 1 (ADR-0124) it runs on a real driver in the repository, Mesa llvmpipe under `xvfb-run -a` (an OpenGL 4.5
  compatibility context compiling the `#version 120` shaders): `LwjglRenderWindowTest` of `platform-lwjgl` reads the
  pixels back, and `DesktopRendererParityTest` of `examples` compares every pixel with `render-awt` (tag `platform`,
  `xvfb-run -a mvn -B -pl lionengine-examples -am verify -Pplatform-tests -Dtest=DesktopRendererParityTest
  -Dsurefire.failIfNoSpecifiedTests=false`). Extend them for new GL code; a pixel center exactly on a texel boundary
  of a rotated entry may take either texel in each renderer, so keep test pivots off the boundaries. Read a frame
  where its renderer draws it, never from the screen: under Xvfb without a window manager, AWT may report a window at
  the origin of the screen (every `Robot` capture then black) and `Robot.waitForIdle()` may block for seconds; a test
  that needs the screen (robot input, the on-screen check of `render-awt`) follows the rule of `docs/testing.md`. The
  parity test hands `render-awt` a canvas whose buffer strategy draws into a `VolatileImage` of the window's graphics
  configuration (the same Java2D pipeline, XRender) and keeps each frame shown. A Java2D result can depend on the
  images drawn before in the same JVM (the XRender scratch surface, fixed for `BILINEAR` on 2026-12-01): reproduce a
  CI failure with the test classes that ran before it in its log, in the same JVM (`-Dtest=<previous>,<failing>` with
  `-Dsurefire.runOrder=alphabetical` or `reversealphabetical`, whichever runs `<previous>` first).
- A golden-image test proves something only if it fails on a wrong image: invert one expectation once (the orientation
  of a pass, for example), see it fail under `xvfb-run -a`, then restore it (output-filtering batch 6).
- A shader must compile as `#version 100` too, which Mesa on the desktop does not check: install `glslang-tools`
  (`apt-get install -y glslang-tools`) and run `glslangValidator` on the shader with each header (`GlShaders.fragmentHeader(100)`
  or `(120)` plus the body, dumped by a scratch class in the package); it prints nothing and exits `0` when the
  shader compiles (LWJGL platform batch 2, 2026-12-01).
- In the tests of `platform-lwjgl`, the package-private constructor `LwjglPlatform(..., glfw, true)` runs the frames by
  hand (`iterate()`); the public one runs the loop inside `start` and blocks. A probe built on the public one never
  returns. Under Xvfb, GLFW lists one video mode (the screen of the server, unknown refresh rate).
- An AWT `Robot` reaches a GLFW window under Xvfb through XTest (LWJGL platform batch 3, 2026-12-01): keys (the left
  modifiers only: the robot has no key location), buttons 1 to 3, moves in screen coordinates (`glfwGetWindowPos` gives
  the content origin), and the window is focused once shown, without window manager. To take the focus away, create a
  second GLFW window on the loop thread (`glfwDefaultWindowHints`, `glfwCreateWindow`, `glfwFocusWindow`; GLFW destroys
  it at its termination). Create the robot after the platform, so that GLFW initializes Xlib first.
- After merging a newer `origin/rewrite/v11`, install the reactor again (`mvn -B -q -o -T 1C install -DskipTests`):
  a `-pl` build otherwise compiles a module against the stale JARs of the siblings another pull request changed.
- After a Maven Central 429, `-o` may refuse a POM first downloaded as a plugin dependency ("present, but
  unavailable": its `_remote.repositories` names `central-plugins` only); append the line `<file>>central=` to that file
  (the same file of Maven Central) instead of waiting.
- The LWJGL platform runs the loop on the thread that starts it: a test of a game on it runs `start` on the test
  thread and stops the loop from another thread through `LoopControl.stop()`, or sets the GLFW close flag from the
  loop thread (`GLFW.glfwSetWindowShouldClose`). Only one LWJGL platform may exist at a time: close each one
  (`LwjglPlatform.close()` in the package tests) before the next.

## 4. Pre-push sequence

Run in this order; each step must pass before the next. Push once, when everything passes.

1. `mvn -B verify` on the whole reactor.
2. `python3 -I scripts/check-modules.py`, `check-api-index.py`, `check-provenance.py`, `check-docs.py`.
3. Coverage of the new classes (at least 80 %): the build writes only `jacoco.xml`; for the CSV run
   `mvn -B -q org.jacoco:jacoco-maven-plugin:report -pl lionengine-<module>` after the tests ran, then read
   `lionengine-<module>/target/site/jacoco/jacoco.csv`.
4. `python3 -I scripts/check-sonar.py`: it takes several minutes, so run it in the background and keep working.
   Stage the changes first (`git add -A`). It may report issues in files the batch did not touch: fix them too,
   then run it again until it reports `No issue beyond those of rewrite/v11`.
5. Commit with the attribution lines of the session; reference the `REQ-*` and `ADR-NNNN` identifiers.

Sonar rules missed most often in earlier batches, beyond the table of implementation-guide section 5:
floating-point equality (S1244: `Double.compare(a, b) == 0`), a lambda with more than one throwing call inside
`assertThrows` (S5778), `throws` clauses a method cannot throw (S1130), a render position computed from `int` values
(S2184 on the `int` sum, then S1905 on a cast of it, S2164 on `float` arithmetic: compute in `double` and cast the
result to `float`, as `MovingRectangle` does).

## 5. Documentation

AGENTS.md section 7 and implementation-guide section 9 list what a batch updates. To find the stale mentions,
grep before editing, for example `grep -rn -i "batch <n>\|next batch\|<old value>" docs` and the placeholder
row of `docs/api-index.md`. Run `python3 -I scripts/check-docs.py` after the last edit.

- `check-api-index.py` accepts only public compiled main types in the "Entry-point types" column of `api-index.md`: name a contract suite or a fake of a test JAR in the "Notes" column instead (multiplayer batch 7).
- The warm-up install of section 1 compiles the working tree: run it before the first edit, or it stops at a module left half-edited and the modules after it (`examples`, `showcase`) are not installed (multiplayer batch 7).

## 6. Pull request and merge

- Branch from `origin/rewrite/v11`, open the pull request against `rewrite/v11`, ready for review, with the
  headings of `PULL_REQUEST_TEMPLATE.md`; then subscribe to its activity.
- The `merge` job of `build.yml` merges it (branches `claude/*`, `packet/*`, `ccr-*`) once the `linux` job (build, tests, Sonar quality gate,
  documentation and structural checks) and the `android` job of the same run pass; merge by hand only if it cannot. A
  pull request of documentation only (`docs/`, `.claude/`, `local-agents/`, root Markdown files) runs no `build.yml`:
  `.github/workflows/auto-merge-agent-prs.yml` merges it after `check-docs.py`.
- After the merge, check that the head branch is gone and that the `build` run of `rewrite/v11` for the merge
  commit is green with no cancelled job (it runs `linux` and `benchmark` only; `desktop` and `android` ran on the
  pull request). A Maven Central 429 in a setup step is not a code failure: re-run the failed jobs once. A branch ruleset can refuse the deletion (HTTP 422 "Cannot delete this
  branch" in the merge job log, a warning only): report it, do not work around it.

## 7. Standing batch rules (not repeated in the prompts)

The next-batch prompts ([`docs/templates/BATCH-PROMPT-TEMPLATE.md`](../../../docs/templates/BATCH-PROMPT-TEMPLATE.md)) hold only what is specific to a batch; these rules always apply:

- Branch from `origin/rewrite/v11`, never `master`; one pull request against `rewrite/v11`, opened once, ready for review, when the batch is complete. Local commits may be amended until the first push; later pushes only fix CI, grouped into one push.
- Before the first push: section 4 in full, with `check-sonar.py` reporting nothing (fix issues in untouched files too) and coverage of the new classes at least 80 %.
- Ask the open points in one round; record the answers and every detail left to the batch in the batch's new ADR. Without an answer: `open-questions.md`, the assumption in the report, the work reversible.
- Merge: the `merge` job of `build.yml` merges branches `claude/*`, `packet/*` and `ccr-*` once `linux` and `android` pass (a documentation-only pull request: `auto-merge-agent-prs.yml`, after `check-docs.py`); merge by hand only if it cannot, close only if the PR must not be merged. After the merge: the head branch deleted, the `rewrite/v11` build of the merge green with no cancelled job; a Maven Central 429 in a setup step gets one re-run.
- Documents: the feature page "State" and acceptance boxes, the batch status row and the next batch, traceability, `api-index.md`, `engine-features.md` when a capability changes, `roadmap.md`, and the others only when a rule, seam, type list or measured value changes ([`docs/documentation.md`](../../../docs/documentation.md), "One place per fact"). Then `check-docs.py`.
- Sonar rules met before: restricted names (`record`, `var`, `yield`), wildcard return types, fields differing only by case, `int` arithmetic widened to `long`, negated ternaries, floating-point equality (S1244), more than 7 constructor parameters (S107), more than one throwing call in an `assertThrows` lambda (S5778), impossible `throws` (S1130), `this` exposed from a constructor (S3366, register listeners in a static factory), POM lines over 120 characters, an `int` sum passed as a `float` render position (compute it in an `int` local and pass `(float) local`: casting the sum, float arithmetic and no cast each raise one of S1905, S2164, S2184, S9395), a private helper of the outer class used only by a nested record (S3398: make it package-private), `CopyOnWriteArrayList.add`/`remove` (S2250: an array replaced at each change).
- End with the AGENTS.md section 7 report and the next prompt from the template, with its model and effort.

## 8. Token economy

- Read the batch page, the ADRs it builds on and the closest existing classes; not every listed document. Grep a long document for the lines to change instead of reading it whole.
- Send build, Sonar and probe output to the scratchpad and read only the failing lines (`grep "<error"`, `Tests run:.*Fail`, `tail`); use `mvn -q`.
- Edit each document once, from one read, with exact-text replacements batched in one script.
- Delegate (`docs/agent-workflow.md`, "Cloud model routing"): the stale-mention sweep and the structural checks to `docs-checker` (Haiku), unit tests for a settled API to `test-writer` (Sonnet); read their short reports, not their raw output.
- Once the PR is open, let CI events wake the session; do not poll. The pull request being merged by the CI itself, only the post-merge build needs one check.
