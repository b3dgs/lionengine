# Change process: modifying a feature, adding a module

**Status: VALIDATED — the workflow for every change; amend it by a pull request like any other document.**

Two flows share the same skeleton: **discuss with minimal context, write a decision packet, then let an agent with the whole repository propagate the change and run the checks.** Consistency comes from stable identifiers (`REQ-*`, `OQ-*`, `ADR-*`), the traceability matrix and the automated check, not from showing every file to the discussion.

## 0. Which flow?

| Situation | Flow | ADR required? |
|---|---|---|
| Add behavior or fix/extend a feature **inside** an existing module, public contracts unchanged | A (light) | No |
| Change a public contract, a lifecycle strategy, a module boundary or a dependency between layers | A (full) | **Yes** |
| Add a new module, or split/merge modules | B | **Yes** |
| Answer an open question (`OQ-*`) | A, with a decision packet | Yes if it fixes an architecture choice |

If unsure, treat the change as requiring an ADR: it is cheaper than discovering later that an implicit decision was made (see `AGENTS.md`).

## Roles and tools

- **Discussion (chat):** explore options and trade-offs with only the directly relevant files (the feature page, the module's section in `contracts.md`/`modules.md`, `requirements.md`, `open-questions.md`; a decision record only for the reason of a rule). No file is edited here.
- **Propagation (Claude Code, or any agent with the whole repository):** edits all affected files, runs the check, opens the pull request.
- **Decision:** always the project owner. An agent proposes; the owner decides; the ADR records it, and the same change updates the rules it changes in the documents that state them ([`documentation.md`](documentation.md), ADR-0497).
- **Review:** on request during the tuning phase, by a person or by an independent session that did not write the pull request; before a phase, the integrated review ([ADR-0486](decisions/0486-an-agent-pull-request-is-reviewed-on-request.md)). Use a stronger model only for hard-to-reverse decisions (see `agent-workflow.md`).

## Flow A — complete or modify a feature of an existing module

1. **Frame it (chat).** State the change in one or two sentences. Ask for options, trade-offs, and impacts on the module's contract, units, lifecycle and Android/DEX compatibility.
2. **Write the decision packet.** Fill [`templates/DECISION-PACKET-TEMPLATE.md`](templates/DECISION-PACKET-TEMPLATE.md): options, decision taken, requirement changes (`add` / `modify` / `retire`), open questions resolved or created, whether an ADR is needed, expected files.
3. **Decide.** The owner fills "Decision taken". Anything not stated as taken stays a proposal.
4. **Plan the propagation (Claude Code, plan mode).** The agent lists every file to change and waits for approval. Typical set:
   - `requirements.md` and the sources of `traceability.md`, `traceability/NNN-<AREA>.txt` (new or changed `REQ-*`; never reuse an identifier);
   - `open-questions.md` and `open-questions/OQ-NNN.txt`: a new question is added, a closed one removed from both, its number kept in the `resolution:` line of the index file of the decision, or in the last table of `open-questions.md` when no record closes it, and never used again;
   - `architecture/contracts.md` (and `modules.md` if responsibilities or dependencies move);
   - `decisions/` (new ADR and its index file `decisions/index/NNNN.txt`) if the change alters a contract, lifecycle or boundary;
   - `glossary.md`, `roadmap.md`, `testing.md` if concepts, phases or test strategy change;
   - `engine-features.md` if what a game can do changes.
5. **Specify the batch.** Create or change the feature page from [`templates/FEATURE-TEMPLATE.md`](templates/FEATURE-TEMPLATE.md): state, rules, API, lifecycle, platforms, editor impact, tests, not done. The scope and the acceptance results of the batch go to its prompt ([`templates/BATCH-PROMPT-TEMPLATE.md`](templates/BATCH-PROMPT-TEMPLATE.md)).
6. **Implement in small batches.** Code, tests (unit, contract, integration as needed), complete Javadoc (units, ownership, thread, nullability), Android/DEX check ([`android-compatibility.md`](android-compatibility.md)).
7. **Make it usable.** Add or update the compiled example and the [`api-index.md`](api-index.md) entry (its row in `api-index/NNN-<part>.txt`) (REQ-DOC-001, REQ-DOC-002); update the game development guide if the usage path changes.
8. **Verify.** Run the tests, `python3 -I scripts/generate-docs.py` (the generated regions of the shared documents, [ADR-0218](decisions/0218-generated-shared-documents-reserved-ids-and-parallel-batches.md)) and `python3 -I scripts/check-docs.py`. Report real results only.
9. **Merge.** Pull request referencing the `REQ-*` and `ADR-*` identifiers; review when requested ([ADR-0486](decisions/0486-an-agent-pull-request-is-reviewed-on-request.md)); merge on green checks. Update the traceability test column.

## Flow B — add a new module and insert it into the architecture

A new module is an architecture change: it always goes through a proposal and an ADR.

1. **Justify it (chat).** Check the splitting principles in [`architecture/modules.md`](architecture/modules.md): coherent responsibility, small public API, a real boundary (several implementations or a platform) or a real isolation/test benefit. If it is just a class or a tiny feature, do not create a module.
2. **Define its place.** In the decision packet, state:
   - responsibility (one sentence) and what it explicitly does **not** do;
   - allowed dependencies (direction toward `core` and `*-api` modules only); no cycle, no dependency from `core` or an `*-api` module toward it;
   - whether it is API + implementations or a single module;
   - the contracts it exposes and the capabilities it may lack on some platforms;
   - Android impact: shared code or platform-specific, desugaring, new dependencies and their licenses;
   - which open questions it touches or creates (`open-questions.md`) and which decisions it completes or supersedes.
3. **Write the ADR.** From [`decisions/ADR-TEMPLATE.md`](decisions/ADR-TEMPLATE.md): context, decision, options (including "no new module"), consequences. It stays `PROPOSED` until the owner approves; then it becomes `ACCEPTED`.
4. **Plan the propagation (agent, plan mode).** Typical files:
   - [`architecture/modules.md`](architecture/modules.md): new table row, dependency-direction diagram, open points;
   - [`architecture/overview.md`](architecture/overview.md) if boundaries or the layer diagram change;
   - [`architecture/contracts.md`](architecture/contracts.md): the new cross-cutting contract section;
   - [`architecture/interfaces.md`](architecture/interfaces.md): the module's root package, the link to its public signatures and its seams (ADR-0049);
   - `requirements.md` and `traceability/NNN-<AREA>.txt` (the sources of `traceability.md`): new `REQ-*` for the module;
   - `open-questions.md` and `open-questions/OQ-NNN.txt`: new questions added, answered ones removed from both (flow A, step 4);
   - `decisions/` (ADR and its index file), `glossary.md`, `roadmap.md` (phase and ordering), `testing.md` (its contract suites, tags and budgets, when it adds one), `api-index/NNN-<part>.txt`;
   - build: Maven module declaration and the dependency-rule check (REQ-CORE-005, ADR-0012, ADR-0015);
   - [`dependencies.md`](dependencies.md) if the module adds a dependency (ADR-0032).
5. **Create the skeleton first.** Empty module, `package-info.java` describing its responsibility, dependencies as decided, build and dependency-rule check passing, Android/DEX job passing if the module is shared code. No behavior yet.
6. **Add the contract tests.** Reusable contract suites and fakes in the new module's test JAR before or with the first implementation (REQ-TEST-001, ADR-0045), so every future implementation is checked the same way.
7. **Implement by batches** as in Flow A, steps 5–8, starting with the minimal contract and a headless implementation.
8. **Add the example and index entries**, then verify (tests, dependency-rule check, Android/DEX job, `scripts/check-docs.py`).
9. **Merge** with the ADR set to `ACCEPTED`, referencing it in the pull request.

## Mobile flow (optional automation)

From a phone, the same process can run without a terminal. In a chat of the claude.ai project, describe the change; the chat answers with a compact packet ([`templates/DECISION-PACKET-COMPACT.md`](templates/DECISION-PACKET-COMPACT.md)) and a decision card to answer in one line. The chat instructions are kept in [`templates/PROJECT-INSTRUCTIONS.md`](templates/PROJECT-INSTRUCTIONS.md). Paste the final packet as a GitHub issue titled `[packet] ...`, add the label `claude-plan` to get the list of files to change (nothing is modified), then, once the plan is approved, comment the decisions if any (`1B 2A 3ok`: decision number then letter, or number then `ok` for the recommendation; anything not stated stays a proposal) and add the label `claude-apply`: the workflow `.github/workflows/claude-packet.yml` reads the decisions from the latest comment of the owner, applies the packet, runs `scripts/check-docs.py` and opens a pull request. The workflow removes the label at the end of its run, so adding it again starts a new run. It starts on a label added to an issue, not on a comment, so that the comments of the repository start no run ([ADR-0270](decisions/0270-ci-decision-packets-started-by-a-label.md)). The owner still decides and reviews; the agent never turns a proposal into a decision.

## Auto-merge during the tuning phase (optional)

During the tuning phase the owner should not be a bottleneck: the pull requests opened by the agents (branches `packet/*`, `claude/*`, `codex/*` and `ccr-*`, the branches of Claude Code and Codex sessions; authors in the allow-list) are squash-merged once the checks pass on the merge result. Two workflows decide when, and both merge through `.github/workflows/merge-agent-pr.yml`:

- **More than documentation**: the `merge` job of `build.yml` merges it, once the `required` job of the same run passed. The merge result is built once, and no job waits for another workflow.
- **Documentation only**: `.github/workflows/auto-merge-agent-prs.yml` merges it once `scripts/check-docs.py` and `scripts/check-website.py` pass on the merge result (and the website builds, when it changes). The same workflow merges on the two events that start no `build.yml` run, the label of a local-agent pull request (below) and a draft made ready: when such a pull request changes more than documentation, its `verify` job runs the module and provenance checks on the merge result of that moment, without a Maven build ([ADR-0530](decisions/0530-one-architecture-in-a-pull-request-and-no-build-made-twice.md)), and its `wait` job waits for the last `required` check (`required (fast)`, `required (standard)` or `required (full)`) started on the head commit.

"Documentation only" is the list `paths-ignore` of `build.yml`: `docs/`, `.claude/`, `.agents/`, `local-agents/`, `website/`, `presentation/`, the root Markdown files, and the `AGENTS.md` and `CLAUDE.md` of the showcase. Such a pull request starts no build, before or after its merge; `docs-check` covers it, and the daily gate deploys what it changes on the website.

**The tiers of the build** ([ADR-0395](decisions/0395-ci-standard-and-full-build-tiers-the-daily-gate-and-linux-x86.md)). The job `changes` chooses the tier once. The pull request of an agent, the one the `merge` job merges by itself, is **fast** ([ADR-0602](decisions/0602-a-fast-check-before-the-merge-and-a-gate-after-it.md)) unless it carries the label `full-build`, changes what every job builds with (the root `pom.xml`, `.mvn/`, `build.yml`, the local actions, `scripts/ci*.py`) or a path of unknown scope, or the gate of `main` is red. `python3 -I scripts/build-tier.py --fast < files` prints its plan. Any other pull request, and those exceptions, are full when the pull request carries the label `full-build` or matches a full rule of `scripts/build-tier.py` (`.github/full-build-paths.txt` with the instrumentation exception of ADR-0397), or when the scope is uncertain, which a path the script does not recognize is; standard otherwise. A check, a document generator, a tool of a batch, a workflow other than `build.yml` or an issue template is recognized and standard: only the Linux job runs it, or no job ([ADR-0526](decisions/0526-the-full-tier-follows-what-a-build-job-runs-and-a-gate-is-green-by-its-required-check.md)). Adding the label starts the build again as the full one.

- Fast: `linux` alone: every module compiled with its gates, the tests of the modules the change reaches, of the games it touches and the smoke tests of every game, the data files and the structural checks, without Sonar, Javadoc and the platform tests; and `android` with the scope `compile` (no browser, no emulator) when the change touches `android/`, `ios/` or `web/`, which Maven does not compile. The complete local build of the agent and the gate cover the rest.
- Standard: `linux`, `desktop (windows-latest)` and the [planned Android checks](testing.md#test-selection-and-ci-timings) (ADR-0397).
- Full: every suite, complete Android, `desktop (macos-latest)`, `jdk25` (the tests on JDK 25, ADR-0393) and the `architectures` jobs: Windows x86 alone in a pull request; Windows x86, Windows ARM64, Linux ARM64, Linux x86 and macOS x64 in the gate and in a build started by hand (ADR-0394, ADR-0395, ADR-0530, ADR-0552).
- `required` fails unless every job of the tier succeeded and every other job was skipped. `linux` fails with the build, the tests or a structural check, not with the Sonar analysis its build runs (below); `android` when the shared modules fail lint `NewApi`, D8, R8 or the API 26 emulator tests (ADR-0044).

**The gate** ([ADR-0602](decisions/0602-a-fast-check-before-the-merge-and-a-gate-after-it.md)): `build.yml` runs the full tier on `main` after each merge that changes more than documentation, every day at 02:23 UTC when `main` has a commit since the last green gate, and whenever it is started by hand on `main` (Actions, build, Run workflow). One gate runs at a time and is never cancelled half way; the merges made while it runs share the next one, which builds the last of them. So a set of pull requests ends with one gate of its last commit, and nobody has to start it. A gate is green when its check `required (full)` passed, also when a job that found no runner left its run failed ([ADR-0526](decisions/0526-the-full-tier-follows-what-a-build-job-runs-and-a-gate-is-green-by-its-required-check.md)).

**A red gate** opens the issue `Full build gate failed on main`, with the jobs that did not pass and the merges since the last green gate, each with the number of its pull request, or updates the one already open; the next green gate closes it. While it is open:

- no pull request has the fast tier: each one is built in its ordinary tier, standard or full;
- the fix comes before any other batch, in a pull request with the label `full-build`. The failing test and the list of merges tell which change broke it; when they do not, `build.yml` started by hand on a branch at one of the commits of the list does. When the fix is not at hand, revert that commit. When the failure is on an architecture a pull request does not build, `build.yml` is also started by hand on the branch of the fix, which proves it (ADR-0530);
- a failure of the runner or of a download is not a defect: re-run the failed jobs of the gate, which closes the issue when they pass.

**A Sonar analysis that does not pass** fails no build and holds no merge back: the `linux` job shows a warning, and the gate stays green, with the fast tier and the website. The gate opens the issue `Sonar quality gate failed on main`, or updates it, and the next clean analysis of `main` closes it. The findings are fixed in the next pull request, whatever its subject, in a commit of their own. Only a release waits for it.

**A release is made only from a commit of `main` whose gate is green, with no open Sonar issue**, and a game pins a commit whose gate is green: the check `required (full)` of the commit passed. Until its gate has run, a commit of `main` is known good on Linux x64 only.

**The website** (`website.yml`) is built and deployed when a green gate finds that what it shows (`website/`, the examples, the games, `web/`) changed since its last deployment, or when it is started by hand on `main`, to have it on line at once. The gate deploys the commit it proved, not the head of `main`. No pull request and no merge starts it. `python3 -I scripts/build-tier.py --site BASE HEAD` tells whether a range changes it.

**A check that did not pass.** A failed or skipped check leaves the pull request open until a new push or a re-run of the failed job. Three jobs of the full tier may get no runner from GitHub: `desktop (macos-latest)`, `architectures (windows-arm64)` (ADR-0394) and `architectures (macos-x64)` (ADR-0552), the last two never in a pull request. When one of them ends without running its step "Build and tests" (no runner, job cancelled by GitHub) and the other jobs of its matrix passed, the `required` check passes with a warning, so the merge needs no hand ([ADR-0399](decisions/0399-a-full-build-job-without-a-runner-is-optional.md)); one that ran its build and failed fails the check. When one of them has not even started 30 minutes after the other jobs ended, the agent squash-merges the pull request by hand and says so in a comment on it ([`../AGENTS.md`](../AGENTS.md) section 6).

**The merge and what follows.**

- Merges run one at a time (a concurrency group held by the merge job only, for a few seconds).
- The merge job deletes the head branch through the API: the repository setting "Automatically delete head branches" and `gh pr merge --delete-branch` delete nothing for a merge made with the workflow token. A failed deletion is a warning in the run log.
- A merge made by a workflow starts no push workflow on `main` (GitHub rule). For a change of more than documentation, the merge job starts `build.yml` on `main`: the gate, which also gives `main` its Sonar analysis. It starts `benchmark.yml` the same way, with the commit of the merge, and `presentation.yml` when the merge changes what it publishes.
- `benchmark.yml` is the benchmark trend job: it measures after a merge that changes a module it benchmarks, a module one of them depends on, the root `pom.xml` or what the workflow runs (`python3 -I scripts/build-tier.py --benchmark BASE HEAD` tells), and by hand on a branch to measure it, never on a pull request ([ADR-0269](decisions/0269-ci-the-benchmark-trend-job-in-a-workflow-of-its-own.md), [ADR-0530](decisions/0530-one-architecture-in-a-pull-request-and-no-build-made-twice.md)).
- A pull request merged by hand while its checks run is no longer open when the merge job reads its state: the job logs a notice and skips the merge and the dispatches, the push of that merge having started the gate, and the benchmarks when they are needed.
- `build.yml` cancels a running build only for a new push to the same pull request. The gates of `main` share one concurrency group, which holds one running and one pending run: a merge replaces the pending gate of the merge before it, shown as cancelled, never the running one. Started by hand on another branch, it runs the full tier.

Rules of the auto-merge:

- **Only the owner validates.** Packets stay `PROPOSED`. An agent opens a pull request that adds `Status: ACCEPTED` or a `| VALIDATED` cell only when the owner explicitly asks for it (in a session or on the issue); since the owner's request is the validation, such a pull request is merged automatically like the others. The run log flags it, and reverting the squash commit undoes it.
- **Why the workflow runs the check itself.** The branch ruleset requires signed commits (hence squash only: GitHub signs the squash commit) and has no required status check; without one, GitHub's own auto-merge would merge immediately. Adding `docs-check` and the `linux` job of `build.yml` as required checks is an optional second safety net. The pull request's code runs in a read-only job without stored credentials; only the merge job holds the write token.
- **Signed commits only.** GitHub refuses to merge into `main` a pull request that holds an unsigned commit, even as a squash ("the base branch policy prohibits the merge"): every commit of an agent branch must be signed. The cloud sessions sign their commits; a local agent or the owner signs theirs too, or rewrites an unsigned commit signed before the merge ([ADR-0261](decisions/0261-signed-merge-commit-for-the-ci-branch-update-of-agent-pull-requests.md)).
- **Number collisions.** ADR and `OQ-*` numbers are reserved per batch in its prompt, and parallel batches have disjoint declared files ([`agent-workflow.md`](agent-workflow.md), "Running batches in parallel", [ADR-0218](decisions/0218-generated-shared-documents-reserved-ids-and-parallel-batches.md)). The check still runs on the merge result computed when the pull request is pushed, so a duplicate number is caught when the second pull request is pushed after the first one is merged. A batch without a reservation checks the next free number right before its push.
- **Pull requests that are behind or conflict.** GitHub merges with its own text merge, without the merge driver of the documents with generated regions (`.gitattributes`): two pull requests that change the same or adjacent generated lines (two new decisions at the end of the list) conflict on GitHub, and the auto-merge waits. After each merge, the workflow `update-agent-branches.yml` runs `python3 -I scripts/update-branch.py` on every agent pull request left in conflict, puts the merge commit on the branch with the workflow token and starts `build.yml` on the branch for that pull request, whose `merge` job merges it ([ADR-0219](decisions/0219-ci-branch-update-of-agent-pull-requests-without-a-stored-token.md)). A merge commit pushed with git would be unsigned and block the merge, so the workflow recreates it through the Git data API (its new blobs, its tree, then the commit, with no author or committer), which GitHub signs, and moves the branch only if the ids match the merge and GitHub reports the commit verified ([ADR-0261](decisions/0261-signed-merge-commit-for-the-ci-branch-update-of-agent-pull-requests.md)). A real conflict (exit code 2), a source to fix (exit code 1), a commit that comes out unsigned or an update GitHub refuses is reported in one comment of the pull request. The agent then runs the same script, resolves by hand what it reports, and pushes; it may also run it first, before the workflow does.
- **Keep the integrated review.** After a few merges, or before a roadmap phase starts, run a read-only review of `main` with the strongest model (the "Cloud model routing" of [`agent-workflow.md`](agent-workflow.md) names it) and tag the commit beforehand so that reverting is easy.
- **Local-agent pull requests ([ADR-0053](decisions/0053-local-agent-escalation-branch-hand-off-and-merge-gate.md)).** A pull request that comes from a local agent (branch prefix `local/`, kept from the worker to the pull request, see [`local-agents.md`](local-agents.md)) is not auto-merged until a cloud review approves it: Claude Code with a cloud model (or the owner), not the worker, reviews it and adds the label `cloud-reviewed` from an allow-listed account. The label starts the workflow, which runs the same checks and squash-merges; any push to the pull request removes the label, so a new review is needed. Local work is never re-pushed under `claude/` or `packet/`.
- **To stop** (when the project matures): delete `auto-merge-agent-prs.yml` and the `merge` job of `build.yml`, or narrow the allow-lists in them.

## Prompts to give the agent

Propagation of a packet (both flows):

> Read `AGENTS.md` and this decision packet. In plan mode, list every file that must change to apply it consistently. Wait for my approval. Then apply it without turning any proposal into a decision the packet does not state as taken, and run `python3 -I scripts/check-docs.py`. Report files changed, checks run and points left `TO BE DEFINED`.

Independent review of an ADR (separate session):

> Read `AGENTS.md`, `docs/architecture/` and this ADR. Look for contradictions with the rules in force and the validated requirements, forbidden dependencies, hidden decisions, Android/DEX risks and missing consequences. Do not edit files; list findings with the file and identifier concerned.

## Definition of done (either flow)

- [ ] Decision recorded (ADR if required), open questions updated, and the rules of the feature page say what is in force, without a date nor a batch number ([`documentation.md`](documentation.md)).
- [ ] `REQ-*` added/changed/retired, the traceability sources in sync; `python3 -I scripts/generate-docs.py` run.
- [ ] Architecture documents consistent (`modules.md`, `contracts.md`, `overview.md` when relevant).
- [ ] Code, tests and complete Javadoc; no forbidden coupling.
- [ ] Android/DEX compatibility verified; new dependencies recorded in `dependencies.md`.
- [ ] Compiled example and `api-index.md` entry.
- [ ] [`engine-features.md`](engine-features.md) updated if a capability or an area's state changed.
- [ ] `scripts/check-docs.py` passes; test results reported honestly.
- [ ] Every required check of the pull request green; the review done when the owner or the prompt asked for one, by someone who did not write it, and the cloud review of a `local/*` pull request ([ADR-0486](decisions/0486-an-agent-pull-request-is-reviewed-on-request.md)).
