# ADR-0397 — Select standard CI tests by impact and measure build time per module

- Status: ACCEPTED
- Date: 2026-12-14
- Decision makers: project owner (approved the CI proposal including conditional Android verification on 2026-12-14), agent for implementation details
- Related requirements: `REQ-SUPPORT-001`, `REQ-TECH-006`, `REQ-TECH-007`, `REQ-EDIT-001`, `REQ-EDIT-003`, `REQ-EDIT-010`, `REQ-DOC-005`
- Open questions resolved: none
- Supersedes / superseded by: [ADR-0395](0395-ci-standard-and-full-build-tiers-the-daily-gate-and-linux-x86.md) decisions 1 to 4 in part, for the selection of tests and Android work within the standard tier and the Android instrumentation exception

## Context

On [PR 1349](https://github.com/b3dgs/lionengine/actions/runs/49157248961), the standard jobs took 20m25s on Linux, 15m20s on Windows and 9m59s on Android. They ran concurrently. Dropping Android alone would have saved runner minutes without shortening the wait. Across PRs 1347 to 1349 the second Maven invocation for the editor classpaths took 2m43s to 3m21s. Validation itself took about two seconds. Sonar ran once at the end and accounted for most of the apparent cost of Showcase Editor.

The three editor launchers together reach the whole reactor. Examples and Showcase exercise many engine modules. Gradle copies some sources and assets from both desktop projects and some test fixtures from engine projects. A module name or the size of the diff alone cannot establish that testing a change on Android or in a game is unnecessary.

## Decision

1. Keep the two tiers and the names of the required checks. Plan the complete change once in `changes`. Use the merge base for a pull request and the before and after commits for a push. Count both sides of renames and all deletions. Take the union of the work required by the paths. Unknown inputs, missing history or an invalid rollout setting require the full build. A planner failure blocks the build.
2. Keep Linux x64 and Windows x64 blocking on standard engine changes. Compile all main and test sources. Keep the existing platform tests, Sonar gate when available, structural checks, editor round trips, examples and data validation. Keep the AWT renderer suite. Its allocation failure on an unrelated game pull request exposed a defect of the base (ADR-0253 decision 12). Select ordinary suites from changed modules and their consumers, including contracts in test JARs. Select games only with evidence of isolation. Keep shared checks and launcher smoke tests. Shared game changes, unknown ownership or cross-game references require every game. Keep local Maven commands unchanged.
3. In the standard tier omit Android only for changes with no Android consumer. Run the compatibility checks for inputs used only by Android JVM tests. Run complete verification, including the API 26 emulator, for shipped inputs and device fixtures. Keep every full-build path of ADR-0395. The sole exception permits standard desktop coverage with complete Android when the only full triggers are files under `src/androidTest/` of Android verification or Showcase. Another trigger or the label `full-build` always wins.
4. Check the planned jobs and their results, Android step outcomes and the test reports of a selected run. Unexpected skips or an empty planned suite fail the build. The full tier always runs complete Android and unfiltered desktop suites. Keep the complete Linux build after automatic merge, the daily and manual gates, red gate issue and exact-commit release requirement of ADR-0395.
5. Produce the three editor classpaths during the Linux package phase and keep all eight validations, including explicitly named autotile rules. Report module and test timings separately from aggregate Sonar and workflow costs. Keep timing history advisory and independent of the engine benchmarks ([ADR-0269](0269-ci-the-benchmark-trend-job-in-a-workflow-of-its-own.md)).
6. Roll out selection in stages as described in [testing.md](../testing.md#test-selection-and-ci-timings). Begin with observation. Require repeated comparable trials, successful planned coverage and no known missed failure before advancing. Restore broader coverage if a defect escapes and require a regression test before enabling that rule again.

## Options considered

- Excluding Showcase entirely would lose compilation, editor and integration coverage. Of 23 standard changes in a 100-commit replay through `f038df999`, 14 touched Showcase directly and eight touched an upstream project.
- Treating all small or non-gameplay changes as Android-free would miss API, DEX, asset and device regressions. Use the actual Android inputs.

## Consequences

The complete candidate plan in that replay omits Android twice, runs compatibility alone once and moves nine expanded desktop matrices to standard with complete Android. These counts describe eligibility. Actual savings depend on runners, caches and which job finishes last. Between gates only the work selected on a particular revision is known to have passed. Keep the full-build override for platform risks invisible in paths.

## Validation

Run `python3 -I scripts/test-ci.py`, `python3 -I scripts/build-tier.py --check` and the checks in [testing.md](../testing.md#test-selection-and-ci-timings). A change to the planner, workflow or POMs itself selects full.
