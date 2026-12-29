# ADR-0602 — A fast check before the merge of an agent pull request, and a gate after it

- Status: ACCEPTED
- Date: 2026-12-29
- Decision makers: owner (request of 2026-12-29: a fast build on the fastest platform and without Sonar, to raise the capacity of the merge queue, a full gate once a set of pull requests is done, the website with the gate, at the end of the day or on demand; "do best depending of what is done and what is gonna be implemented"; then: "The sonar issue is not a major issue, simply fix in the next PR") and agent (the form of each rule, left to the review of the pull request)
- Related requirements: `REQ-SUPPORT-001`, `REQ-TEST-001`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0395](0395-ci-standard-and-full-build-tiers-the-daily-gate-and-linux-x86.md) decisions 1, 2 and 5, [ADR-0397](0397-ci-test-selection-and-build-timings.md) decisions 2 and 4, [ADR-0530](0530-one-architecture-in-a-pull-request-and-no-build-made-twice.md) decision 1, and [ADR-0350](0350-tutorial-website.md) decision 3 (when the website is built)

## Context

Branches prepared in parallel land one at a time. A pull request of an agent waits 22 to 36 minutes for its checks: almost every one touches a path of the full tier, whose slowest job, Windows x86, takes 22 to 34 minutes, and whose macOS job waits 5 to 10 minutes for a runner. Seven branches ready together need more than three hours.

The agent has already run the complete build, its tests and the Sonar analysis on Linux before the push. The `linux` job repeats them on the pull request, and the build of `main` repeats them once more after the merge. From 2026-12-14 to 2026-12-29, the last build of two pull requests failed on a test, with the `linux` job green: on Windows, Windows x86, Windows ARM64 and the Android emulator. So a failure is rare, and what finds it is another system, not a second run of the Linux suites.

## Decision

1. **A tier `fast` for the pull requests the auto-merge merges by itself** (a branch of an agent, an author of the allow-list, this repository). One job, `linux`: every module compiled with its gates (`-Werror`, checkstyle, package rule), the tests of the modules the change reaches, the data files and the structural checks. The modules build in parallel, without Sonar, Javadoc and the platform tests. The tests of a showcase game run when the change touches that game or what the games share; the smoke tests of every game always run.
2. **The front-ends are compiled when the change touches them.** No Maven build compiles `android/`, `ios/` and `web/`: a change of one of them runs the `android` job beside `linux`, with the scope `compile`: lint, D8, R8, the iOS checks and the web pages, without a browser and an emulator.
3. **What every job builds with keeps the full tier**: the root `pom.xml` (the versions of the natives), `.mvn/`, `build.yml`, the local actions and the scripts that run Maven in every job (`EVERY_JOB` of `scripts/build-tier.py`), and a change of unknown scope. So do the label `full-build` and, with their ordinary tier, the pull requests of a person, a fork or a local agent.
4. **The gate runs after each merge that changes more than documentation**, beside the daily one and the one started by hand. One gate runs at a time, never cancelled half way; the merges made meanwhile share the next one. The gate thus follows a set of pull requests without anyone declaring the set, and the last merge of a set always has one. It replaces the tier `after-merge`.
5. **A red gate suspends the fast tier.** While the issue `Full build gate failed on main` is open, every pull request has its ordinary tier, so nothing more lands on `main` without the systems that fail. The issue lists the merges since the last green gate, each with its pull request. The cause is fixed in a pull request with the label `full-build`, or the commit is reverted; the next green gate closes the issue.
6. **A Sonar analysis that does not pass fails no build**, in any tier: it holds back no merge, no fast tier and no deployment of the website. The gate reports it in an issue of its own, `Sonar quality gate failed on main`, and the next pull request fixes it.
7. **A release, and the engine revision a game pins, come from a commit whose gate is green**; a release needs a clean Sonar analysis too.
8. **The website is built and deployed by a green gate, when what it shows changed since its last deployment**, or by hand. No pull request and no merge starts it. `scripts/check-website.py` stays in the `linux` job, and `auto-merge-agent-prs.yml` still builds the pages of a pull request that changes them.
9. **On its turn, a branch does not repeat the complete local build.** It ran when the branch was finished; after the merge of `main`, the structural checks and the tests of what the merge brought together are enough, the fast check building the merge result. Branches whose files are disjoint may take their turn together.

## Options considered

### One integration branch that collects the finished branches, one full build and one pull request

`main` stays proved on every system. But the repository allows only squash merges, and `main` only signed commits: a set becomes one commit, without a commit to revert or to bisect for each feature. One broken branch holds the others back until it is taken out and the set is built again, and a branch that needs another one waits for the whole set. This way of working stays the rule for one session that splits a request between subagents ([ADR-0309](0309-single-session-orchestration-with-local-subagents.md)), where the set is one subject.

### The merge queue of GitHub

It builds the merge result of several pull requests and keeps one commit for each. It merges as GitHub does, without the merge driver of the documents with generated regions: two pull requests that each add a decision conflict, and leave the queue. It would replace the merge workflows by settings only the owner changes.

### The gate started when a set is declared finished

Someone has to declare it, and a failure is then searched among all the merges of the set. The gates that follow each other cost no waiting time and leave a few merges to search.

### Every job of a pull request in parallel, without waiting for the slow ones

A merge that does not wait for a job is a merge without it, and the runners are taken twice, by the pull request and by the gate.

## Consequences

- Positive consequences: a pull request waits for one job instead of seven. The jobs of the full tier run once for several merges instead of once for each. The website is deployed once for a set.
- Costs / constraints: `main` may hold a defect of Windows, macOS, Android, a browser, JDK 25 or an architecture, or a Sonar issue, until the gate that follows ends, about 40 minutes after the merge, or after the gate already running. A gate waits for the runner of its macOS jobs. A change of the website alone is on line after the daily gate, unless `website.yml` is started by hand.
- Impact on modules and APIs: none.
- Impact on tests and documentation (including Android/DEX compatibility): `scripts/test-ci.py` (`FastTierTest`, `WorkflowTest`); [`change-process.md`](../change-process.md), [`testing.md`](../testing.md), [`agent-workflow.md`](../agent-workflow.md), `AGENTS.md` section 6. The Android rules are unchanged; the emulator and lint run in the gate for a change that touches no front-end.

## Validation

`python3 -I scripts/test-ci.py`, `python3 -I scripts/build-tier.py --check`, and the command of the fast job run locally. The workflows run only on GitHub, from the merge of this decision on.
