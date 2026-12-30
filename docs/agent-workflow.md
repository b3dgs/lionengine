# Working with local and cloud agents

**Status: VALIDATED — the division of work between agents; the rules of "Rules that never depend on the agent", "Running batches in parallel" and "Landing parallel branches" are binding, the split table is a recommendation.**

Both the engine and the game are built with the same two kinds of agents:

- **Cloud agents** (Codex, Claude Code in the cloud): strong reasoning, large context, no access to local hardware.
- **Local agents**: run on the owner's machines, possibly smaller models and smaller context, access to local GPUs and files (for example local sprite generation).

## Principle: the repository is the shared memory

No agent relies on a conversation history. Everything an agent needs is in the repository: `AGENTS.md`, the documents that state the present ([`documentation.md`](documentation.md)), the open questions, the API index and the examples, with the decision records for the reasons. When one agent stops and another continues, the hand-off is a commit plus a batch prompt, not a chat summary.

## Starting from a brief

Describe what the user should be able to do, what must stay unchanged and what a good result looks like. The agent turns that into the existing batch or run template. Here is one possible request.

> Plan a horizontal shooter for the showcase. Start with one playable encounter, an animated menu, music that loops and a restart after defeat. Show me the first scene before adding stages.

The first response should distinguish the owner's choices from proposals. In this example, ask about unresolved controls and art direction together, recommend options, and describe a test for defeat and restart. Respect the requested review point. A planning request alone does not authorize implementation; a request to implement follows the mission flow of [`../AGENTS.md`](../AGENTS.md) section 6, whatever the tool: local batches on one branch, one pull request when they are done and tested, merged when green.

| Task | Skill | Text |
|---|---|---|
| Divide a large request into reviewable batches | `project-orchestration` | [checklist](../.claude/skills/project-orchestration/SKILL.md), [Codex entry](../.agents/skills/project-orchestration/SKILL.md) |
| Change engine code and examples | `engine-batch` | [checklist](../.claude/skills/engine-batch/SKILL.md), [Codex entry](../.agents/skills/engine-batch/SKILL.md) |
| Build a playable showcase from a game idea | `showcase-creation` | [checklist](../.claude/skills/showcase-creation/SKILL.md), [Codex entry](../.agents/skills/showcase-creation/SKILL.md) |
| Review sprites, animation, HUD or renderer output | `graphics-improvement` | [checklist](../.claude/skills/graphics-improvement/SKILL.md), [Codex entry](../.agents/skills/graphics-improvement/SKILL.md) |
| Diagnose a build or change CI | `ci-improvement` | [checklist](../.claude/skills/ci-improvement/SKILL.md), [Codex entry](../.agents/skills/ci-improvement/SKILL.md) |
| Make or fix the trailer of a game | `trailer-creation` | [checklist](../.claude/skills/trailer-creation/SKILL.md), [Codex entry](../.agents/skills/trailer-creation/SKILL.md) |

Each skill has the same name in both tools: `$showcase-creation` in Codex (`.agents/skills/`), `/showcase-creation` in Claude Code (`.claude/skills/`), and both tools also load one from its description. A skill has one text, in `.claude/skills/`; its Codex entry in `.agents/skills/` only links to it, and `scripts/check-docs.py` fails when a skill has no entry for one tool. In any other client, open the checklist directly. Keep one session for related batches. For a handover use the [batch prompt](templates/BATCH-PROMPT-TEMPLATE.md) and the committed state.

Token cost of the instructions: `AGENTS.md` is in the context of every session and subagent, a skill only costs its description until it is used, and a file a skill links is read only by the task it names. So a rule every task needs goes to `AGENTS.md` in one sentence, a step of one kind of task to its skill, a lesson of one platform to the pitfalls file of its platform (`.claude/skills/engine-batch/`), and no instruction asks an agent to read `AGENTS.md` again. A nested `AGENTS.md` (`lionengine-showcase/`, `website/`) holds what only its folder needs; a `CLAUDE.md` beside it imports it, so that Claude Code loads it when it reads a file of the folder, as Codex does when started there.

To delegate a large approved task, the owner can add a sentence such as "Use subagents sequentially, choose the strongest available model for the initial review and cheaper models for routine work, and leave the PR open for me." The lead reports which models actually ran.

## Suggested split

| Work | Preferred agent | Why |
|---|---|---|
| Settling open questions, drafting and reviewing ADRs, challenging the architecture | Cloud | Needs broad reasoning and the whole documentation |
| Defining batches (feature page and batch prompt), reviewing pull requests, cross-module consistency checks | Cloud | Needs a global view |
| Implementing a small, well-specified batch (one module, clear contract and tests) | Local or cloud | Bounded scope fits a smaller context |
| Writing examples, recipes, API-index entries after an API lands | Local or cloud | Mechanical once the code exists |
| Asset generation (sprites) and anything needing local GPUs | Local | Hardware is local; provenance and licensing recorded per asset (ADR-0023) |
| Android/DEX verification, long builds and device tests | Wherever the pipeline runs | CI is the arbiter, not the agent |

## Cloud model routing

Choose by responsibility and available capabilities. A recommendation in a batch prompt does not change the running session's model. Respect the owner's model, budget and delegation choices.

### Codex

For a large, open-ended brief use the strongest available reasoning model for planning and critical review when requested. Delegate only when authorized. If the owner explicitly requests model selection, choose from the models and effort levels the session actually offers. Otherwise keep the inherited model.

| Assignment | Suggested capability and effort |
|---|---|
| Known edits, checks, localization, bounded tests | Efficient model, low or medium |
| Implement a validated contract or investigate a CI failure | Coding model, medium or high |
| Compare captures and evaluate animation | Vision-capable model, high |
| Resolve cross-module risks or review a difficult change | Strong reasoning model, high or higher |

Give each worker the exact files, constraints and acceptance checks. When evidence contradicts the plan, return the problem to the lead for investigation. Escalating model capability cannot settle an owner decision. If the host lacks delegation, the lead can execute the plan directly.

### Claude Code

Claude Code work is routed to the smallest Claude model that fits the task. The session model is chosen when the session starts, so each next-batch prompt names its recommended model, and a session delegates sub-tasks to the subagents of `.claude/agents/` (`docs-checker` on Haiku, `test-writer` on Sonnet). A task that turns out harder than its tier (an unstated decision, a new public API, a failing check it cannot explain) stops and is handed to the next tier up instead of being forced.

| Model | Tasks |
|---|---|
| Haiku | Documentation-only fixes, stale-mention sweeps, renames, running the structural checks and reporting, reading CI logs, filling API-index or traceability rows from merged code |
| Sonnet | A batch that applies a `VALIDATED` contract with no new public API decision, adding tests to existing code, fixing Sonar issues, extending device tests |
| Opus | The first batch of a module or any new public API, ADRs and decision packets, cross-module or architecture changes, determinism, performance and Android/DEX investigations, reviewing local-agent pull requests |
| Fable | The integrated review before a phase ([`change-process.md`](change-process.md), "Keep the integrated review") and any unattended run over several topics, where one session must hold the whole repository, plan its own work and split it between subagents; an investigation an Opus `xhigh` session could not close, instead of `max`. Not for a single batch: Opus does those at a lower cost |

Prompts follow [`templates/BATCH-PROMPT-TEMPLATE.md`](templates/BATCH-PROMPT-TEMPLATE.md): the standing rules live in the engine-batch skill, the prompt holds only what is specific to the batch. Each prompt also names its reasoning effort (`low`, `medium`, `high`, `xhigh`, `max`), chosen from the batch, not from the model alone:

| Effort | When |
|---|---|
| `low` | Mechanical work with a known result: a sweep, a rename, a row to fill, a check to run and report (Haiku) |
| `medium` | One module, a `VALIDATED` contract and the patterns of existing code to copy; tests or Sonar fixes on existing code (Sonnet) |
| `high` | A batch with a few details the documents leave open, several modules touched, or exact numeric behavior to derive (step numbers, floating-point edges); the default for an Opus batch |
| `xhigh` | The first public API of a module, an ADR with several options, resource ownership, threading or determinism rules, or a cross-module change |
| `max` | Only when the owner asks, or for an investigation a `high` or `xhigh` session could not close (a failure it cannot explain) |

The Claude Code subagents carry their effort in their definition: `docs-checker` `low`, `test-writer` `medium`.

## Delegation to local agents

Claude Code can delegate token-heavy, well-specified work to local models and review the result. Machines, model profiles, machine setup, delegation criteria, task files, escalation and the merge gate are in [`local-agents.md`](local-agents.md) (ADR-0053). The hand-off is a task file in, a `local/` branch and a report out; the compact entry file of a local worker is [`local-agent-entry.md`](local-agent-entry.md). No work is delegated to a local model before the benchmark of `OQ-170` has passed.

## Making smaller-context agents effective

- Keep batches small: one module, one contract, its tests (see [`templates/BATCH-PROMPT-TEMPLATE.md`](templates/BATCH-PROMPT-TEMPLATE.md)).
- Give the agent the exact files to read: each next-batch prompt lists them (the sections of the feature page, the closest classes, one example, and a decision record only when its reason is needed), rather than "the documentation" or the whole code base.
- Every default value an implementation needs is in the feature page; an agent that cannot find one stops and asks instead of choosing.
- Keep `AGENTS.md` short and link to the details.
- For an engine batch Claude Code loads the [engine-batch skill](../.claude/skills/engine-batch/SKILL.md) and other agents read the same file. It covers the order of the work, the build loop and the pre-push sequence, and links to the pitfalls notes (Java code, showcase, Android, desktop, environment setup), each read only by a batch it concerns. Update the checklist in the same pull request when its instructions change.
- Require the compile/test loop after every change; the compiler catches invented APIs cheaply.

## Rules that never depend on the agent

- Architecture decisions are made by the owner, recorded as ADRs, whichever agent proposed them.
- A local agent that hits a `TO BE DEFINED` point (see [`open-questions.md`](open-questions.md); a gap it finds) records it in `open-questions.md` and stops that part of the work; it does not decide.
- CI results (build, tests, dependency rules, Android/DEX, compiled examples) decide whether a batch is accepted, not the agent's own report. A pull request runs the standard build, or the full build when it changes a platform-sensitive path or carries the label `full-build` ([ADR-0395](decisions/0395-ci-standard-and-full-build-tiers-the-daily-gate-and-linux-x86.md), [test selection](testing.md#test-selection-and-ci-timings), [`../AGENTS.md`](../AGENTS.md) section 6): a prompt whose scope is platform related says so on its line "Build tier", and the agent adds the label. An open issue `Full build gate failed on main` is fixed before any other batch starts.
- During the tuning phase an eligible agent pull request is merged on green checks ([`change-process.md`](change-process.md#auto-merge-during-the-tuning-phase-optional)), and no agent waits for a review: it is reviewed when the owner or the prompt of the batch asks for it, by a person or by an independent agent that did not write it. The review before a phase is the integrated review, and a `local/*` pull request still needs its cloud review ([ADR-0486](decisions/0486-an-agent-pull-request-is-reviewed-on-request.md)).
- Every branch starts from `origin/main` and every pull request targets `main`, the default branch ([`../AGENTS.md`](../AGENTS.md) section 6).
- Before the first push of a pull request, the agent runs the structural checks and `python3 -I scripts/check-sonar.py` (the build of `mvn -B verify` with a SonarCloud branch analysis of the last commit, which it requires, compared with the open issues of `main`, [`implementation-guide.md`](implementation-guide.md) section 5) and fixes what they report. The script gives the scanner the token in its environment variable `SONAR_TOKEN`, never on the command line: the variable of the shell, or a placeholder that the proxy of a cloud session replaces with its network secret. Report a blocked analysis separately from a clean result. When the analysis is blocked before the build ran, run `mvn -B verify`.
- The auto-merge workflow merges eligible agent pull requests and deletes their head branch ([`change-process.md`](change-process.md)); an agent asked to let it merge does not merge by hand. A pull request merged by hand while the workflow waits is detected: the workflow then neither merges nor starts a second build of `main`.

## Codex pull requests

Codex follows the mission flow of [`../AGENTS.md`](../AGENTS.md) section 6, as Claude Code does: a `codex/<topic>` branch from `origin/main`, the batches committed and tested locally, one pull request against `main` when they are done, merged when its checks are green.

- Sign each commit ([signing rules](change-process.md#auto-merge-during-the-tuning-phase-optional)) and verify the signature on GitHub: one unsigned commit blocks the merge.
- The workflows and the branch ruleset treat `codex/*` as `claude/*`: [build](../.github/workflows/build.yml) and its merge job, the [merge of a documentation pull request](../.github/workflows/auto-merge-agent-prs.yml), the [merge workflow](../.github/workflows/merge-agent-pr.yml) and the [branch update](../.github/workflows/update-agent-branches.yml). They act on a pull request opened by an allow-listed account (the owner's, which Codex uses). Check the expected tier with [build-tier.py](../scripts/build-tier.py).
- When every check is green and no workflow merged (an author outside the allow-list, a client that cannot wait for the checks), report the checks of the latest revision and leave the merge to the owner; never change the prefix or merge over a red or missing check. The runner exception of `AGENTS.md` section 6 applies as for any agent. The label `cloud-reviewed` stays for `local/*` only (REQ-AGENT-004).

## Running batches in parallel

Rules of [ADR-0218](decisions/0218-generated-shared-documents-reserved-ids-and-parallel-batches.md), so that parallel batches do not edit the same lines:

- **Declared files.** Every batch prompt declares the files the batch may edit ("Files you may edit", [`templates/BATCH-PROMPT-TEMPLATE.md`](templates/BATCH-PROMPT-TEMPLATE.md)): code as module or package folders (`lionengine-ui/**`, `lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/ui/`); documents as files, or `file#section` for one section of a shared document (`docs/requirements.md#audio`, `docs/engine-features.md#audio`: the anchor of its heading); and the sources of the generated documents (its feature page, `docs/api-index/NNN-<part>.txt`, `docs/traceability/NNN-<AREA>.txt`, `docs/decisions/NNNN-*.md` with `docs/decisions/index/NNNN.txt`, `docs/open-questions/OQ-NNN.txt`). A generated region is never declared, nor a generated file of the agent pack `docs/agent-pack/` (every file but its `SKILL.md`, [ADR-0405](decisions/0405-agent-pack-for-game-repositories.md)): every batch regenerates them with `python3 -I scripts/generate-docs.py`.
- **Dispatch rule.** Two batches run at the same time only if their declared sets are disjoint. Shared build files count: the aggregator `pom.xml`, `lionengine-examples/pom.xml`, `android/settings.gradle.kts` and the Gradle files of an Android project are declared by the batch that changes them.
- **Reserved identifiers.** The prompt reserves the ADR and `OQ-*` numbers of the batch ("Reserved IDs"), above the high-water mark: the highest number merged or reserved by a batch still running (its session active or its pull request open). A batch takes no other number; a reserved number left unused stays unused. `REQ-*` numbers are per area: the batch that declares the section of its area in `requirements.md` takes them. When one batch runs at a time, the prompt written at the end of a batch reserves the numbers that follow its own.
- **How the dispatcher checks.** The dispatcher is whoever starts several batches at once: the owner, or a session that starts them. It keeps the prompt of every running batch and, before starting new ones, runs `python3 -I scripts/dispatch-check.py <prompts of the running batches> <new prompts>`. The script fails on overlapping declared sets (a folder and a file in it, two globs whose fixed parts overlap, the same file unless both name different sections), on overlapping ranges, on a range at or below the last merged number, and on a document with generated regions declared whole or a generated file or folder of the agent pack declared; it prints the high-water mark from which the next ranges start. A batch whose set overlaps a running one waits for that batch's merge.
- **During the batch.** A batch that must edit a file outside its set stops that part and asks the dispatcher; unattended, it edits the file only if no running batch declares it, and names it in its pull request. Before its push it runs `python3 -I scripts/dispatch-check.py --changed <its prompt file>`, which lists the files changed outside the set and the new numbers outside the ranges; a document changed in its generated regions only and the generated files of the agent pack are not listed (`check-docs.py` checks that they match their sources).
- **Behind or conflicting.** `python3 -I scripts/update-branch.py` merges `main` into the branch, regenerates the generated regions and re-runs the structural checks; an agent resolves by hand only what it reports as a real conflict (exit code 2). After each merge, the workflow `update-agent-branches.yml` does the same for every agent pull request left in conflict, puts the merge on the branch as a commit signed by GitHub and starts its build, or reports a real conflict in one comment ([ADR-0219](decisions/0219-ci-branch-update-of-agent-pull-requests-without-a-stored-token.md), [ADR-0261](decisions/0261-signed-merge-commit-for-the-ci-branch-update-of-agent-pull-requests.md)). Every commit of a pull request must be signed: GitHub refuses to merge one that holds an unsigned commit.

## Landing parallel branches

Parallel branches tend to finish together, and each merge then makes the others stale. As soon as two or more branches of separate sessions target `main` of this repository, one coordinator (the owner, or the session that started them) gives the turns, and one pull request lands at a time.

- **At the start.** Compare each new task with those in progress. Tasks that change the same code go in one branch, one after the other; the others run in parallel, each on its own branch, told which others run and what they touch. Files and numbers are declared and reserved as in "Running batches in parallel" above.
- **During the work.** Announce early an interface change that another branch depends on; the coordinator passes it on. Edit shared lists, indexes, the README and generated files last.
- **Ready.** A finished branch says that it is ready, names the shared files and interfaces it touches, and holds its pull request (an open agent pull request may be merged at any time) until its turn.
- **Order.** The branch closest to done first, a small documentation change early, then the branches others depend on; branches of the same module one after the other.
- **Before its turn.** The complete local build and the Sonar check ([`../AGENTS.md`](../AGENTS.md) section 6) run once, when the branch is finished, not again at each merge of `main`.
- **On its turn.** Merge `main` in once (`python3 -I scripts/update-branch.py`, which runs the structural checks), run the tests of the modules both sides changed, open the pull request, see it merged, and say that it landed. The fast check builds the merge result ([`change-process.md`](change-process.md), "The tiers of the build"). The coordinator gives the next turn at once. Generated files are regenerated, never resolved by hand.
- **Several at once.** Branches whose declared files are disjoint, but for the generated regions, may have their turn together: `update-agent-branches.yml` merges `main` into the one the other leaves in conflict.
- **The gate follows.** The merges start the gate of `main` by themselves, one gate for those made while another runs. The next turn does not wait for it. When it is red, only its fix lands (`change-process.md`, "A red gate"). A set is finished when the gate of its last commit is green: the coordinator checks it, and says it with that commit.
- **One pull request for a whole set** is for one session with subagents (below), whose batches share a subject. Branches of separate sessions keep a pull request each, so that each feature has its commit on `main`, which one can revert or bisect.
- **A stuck job** (no runner) does not hold the queue: apply "Merging" of [`../AGENTS.md`](../AGENTS.md) section 6, or let another branch go first.
- **Game repositories.** When an engine change affects them, one branch per game repository owns the update, and it lands after the engine change, on a commit of `main` whose gate is green (its check `required (full)` passed).

One session with subagents needs no queue: its batches share one branch and one pull request ("Single-session orchestration" below).

## Single-session orchestration

Rules of [ADR-0309](decisions/0309-single-session-orchestration-with-local-subagents.md), for a list of related requests handled unattended in one session. The prompt blocks are in [`templates/ORCHESTRATION-RUN-TEMPLATE.md`](templates/ORCHESTRATION-RUN-TEMPLATE.md).

- **One orchestrator, one branch, one pull request.** The orchestrator owns one branch (`claude/...` for Claude Code or `codex/...` for Codex) and one final pull request against `main`. It splits the request into batches and runs each as a local subagent on the smallest model that fits (Cloud model routing above), one after the other by default. Child cloud sessions are not used: their replies wait on a permission prompt with nobody there.
- **Mode.** The run starts with `Mode: sequential` or `Mode: parallel (max N)`, chosen by the owner from the daily token budget. In parallel mode each subagent runs in its own git worktree (subagent isolation `worktree`), only when the declared sets are disjoint and the IDs reserved (`python3 -I scripts/dispatch-check.py`, "Running batches in parallel"); the orchestrator merges the commits into the branch one at a time, in a fixed order, and re-runs the module build after each merge.
- **Subagents commit, never push.** Each returns a short report. The orchestrator reads it, pushes the branch as a backup (no pull request yet; CI does not run on branch pushes), sends a gap to a later batch and a disagreement between documents to a documentation batch. A subagent may iterate with `-o` (offline) and `-Dtest` filters, but the final build of each batch is the full command.
- **Final pass.** `python3 -I scripts/generate-docs.py` if documents changed, the five structural checks, `python3 -I scripts/check-sonar.py` (it runs `mvn -B verify`; and a Sonar fix batch if it reports issues), then one pull request and its CI watch; a CI failure is fixed on the same branch.
- **Token log.** Record per-batch token counts from completion notices and the total in the pull request description. Mark missing counts as unknown and any partial total as incomplete.
- **Manual mode.** The owner can paste the same prompt blocks into any session; the orchestrator only automates the chaining.
- **Trade-off.** One CI run, no update-branch churn on the generated documents and one pre-push and watch cost, against one larger pull request to review: keep one commit per batch and a report per batch in the description. It complements the one-batch-per-pull-request flow and the local agents; it does not replace them.

For a host where workers share a checkout, use sequential mode. Parallel implementation under ADR-0309 requires isolated worktrees and a successful dispatch check. In Codex Cloud, use the existing checkout unless the user explicitly requests worktrees. If the requested isolation or signing is unavailable, tell the owner and propose sequential implementation by the lead. Do not have workers change branches or run competing builds in a shared checkout.

Pitfalls:

- The proxy port changes when the worker restarts: `~/.mavenrc` follows it at each `mvn` start ([`setup.md`](../.claude/skills/engine-batch/setup.md) step 2).
- After a pull request merges, the remote branch is deleted: `git fetch --prune`, then recreate the branch from `origin/main`.
- When a batch moves a menu row, update the fixed tap coordinates of `android/showcase/src/androidTest/java/com/b3dgs/lionengine/showcase/android/ShowcaseActivityTest.java`; only the CI Android job runs it.
- Worktrees share the local Maven repository: a batch that runs `mvn install` replaces the snapshots the other worktrees resolve, and those of a game repository of the same machine, which pins another revision. In parallel mode give each worktree its own repository, a copy of `~/.m2/repository` passed with `-Dmaven.repo.local=<folder>` by a wrapper script the prompt names; a batch never calls `mvn` without it.
- Batches that build share the processors: at most half as many building batches at once as the machine has processors. More of them slow every build by more than the parallelism saves, and a test that measures a time then fails for no defect; such a test is run again alone before it is read as one.
- A review run reads first and changes after: read-only reviewers, one area each, each ending with one line per finding (identifier, severity, kind, `file:line`, the fix) that the orchestrator keeps in one file per reviewer in the scratchpad. The batches are written from those files, which also outlive a summary of the orchestrator's context. A defect batch writes the failing test first and reports a finding it cannot make fail as not a defect.
- A code batch of a run edits no document. Its report gives the exact new signatures, each rule as a present-tense sentence and the sentences of documents it made false; a documentation batch writes the documents from it, with the reserved numbers, after the code is merged into its worktree.
- A subagent may sign its commit with other attribution lines than the session's: the orchestrator takes each commit with `git cherry-pick`, reads its diff, and gives it the attribution lines of the session before the next one.

## Running the editor commands

An agent that changes a definition file, a schema or an engine reader checks its data files with the editor command line ([`features/editor-command-line.md`](features/editor-command-line.md)); the `linux` job of the CI runs `validate` on the data files of `examples` and `showcase`. The exact commands and the class paths are in [`testing.md`](testing.md), "Running the editor commands".

1. Build the class path once.
2. Choose the launcher: `EditorLauncher` for the engine formats, the launcher of a game for its own files (`com.b3dgs.lionengine.showcase.editor.<Game>Editor` for a showcase game, `BombEditor` in `examples` for a game of your own: its `main` is `SwingLauncher.run(args, new GameEditor())`).
3. `schema <folder>` writes the JSON Schemas; `validate <path>...` checks the files or folders changed; `apply <journal> <folder>...` applies an operation journal with the same checks ([`features/edit-documents.md`](features/edit-documents.md)).
4. Read the exit code: `0` everything passed, `1` a file is invalid or a group was skipped or refused, `2` a usage, input or output error. `validate` prints one line per invalid file: fix the file named, never the command. A group `apply` skipped or refused has its line too: read it.

## Editing data with the editor

An agent that changes the data files of a game (a level, an object, a sprite sheet, a particle file) changes them through the editor, with the checks and the undo of a person, rather than by writing the JSON text. The commands, the tools and their rules are in [`features/editor-agents.md`](features/editor-agents.md) (ADR-0337). Build the class path as above, with the launcher of the game.

- **`render <file> <out.png> [--size <width>x<height>] [--steps <count>] <folder>...`** draws a data file into a PNG as the window of the editor shows it, without a display: read the image to see a change. It exits `0` (written), `1` (the file is invalid) or `2` (a usage, input or output error).
- **`serve <folder>...`** is the agent server: the Model Context Protocol over the standard input and output, until the end of its input. Declare it to the agent client as a server of the stdio transport whose command starts the launcher of the game with `serve` and the folders of its data, for example in the `.mcp.json` of a Claude Code project:

```json
{
  "mcpServers": {
    "fox-hop-data": {
      "command": "sh",
      "args": ["-c", "java -cp \"lionengine-showcase-editor/target/classes:$(cat lionengine-showcase-editor/target/classpath.txt)\" com.b3dgs.lionengine.showcase.editor.FoxHopEditor serve lionengine-showcase/src/main/resources/com/b3dgs/lionengine/showcase/meadow"]
    }
  }
}
```

and in `~/.codex/config.toml` for Codex, the same command under `[mcp_servers.fox-hop-data]` (`command = "sh"`, `args = [...]`). A copy of the data of a game keeps the path of its resource root (`com/b3dgs/lionengine/showcase/meadow` for Fox Hop), so that the files a file names are found.

How to work with the tools:

1. **Read**: `list_files`, `read_file`, `get_schema` (a format or a trait), `level_objects` (each object with its JSON Pointer, `/layers/<layer>/objects/<index>`).
2. **Change**: `apply` a group of RFC 6902 operations with a `label`. The engine reader of the format checks it; a refused group changes nothing and names its field. `undo` and `redo` take groups back and again.
3. **Check**: `validate` reads every file as edited, while the command `validate` reads the disk; `render` gives the picture of the edited state.
4. **Save**: nothing is written until `save`, and the changes not saved when the input ends are lost. A `save` without `path` writes every changed file: prefer it when files depend on each other. When its result has a member `problems`, save the files listed in `unsaved` next; when `unsaved` is empty, change the file named first (ADR-0495, ADR-0496).
5. **Show the diff** of the data files (`git diff`): the review reads it as it reads a person's change.

When a person or another agent changed a file under your edits, the result says `Changed on the disk since it was read: <path>`, and the `save` that finds it writes nothing: read the file, then `reload` it to take its version (your edits and their undo history are dropped), or `save` again to write over it.

**Playtesting a level** ([`features/playtest-bots.md`](features/playtest-bots.md)): when the launcher of the game gives a playtest hook, `playtest_probes` lists the actions of the game and the probes a script reads, and `playtest` runs a script headless on its level as edited. To check a change of a level:

1. write a script holding the actions that cross it and an expectation on the outcome (for example `state` equals the cleared state `by` the last step);
2. run it before the change, `apply` the change, run it again: a failed expectation gives the step where the play went wrong;
3. `save` or `undo`.

The command `playtest <script> [--report <file>] [--frames <folder>] <folder>...` runs the same scripts on the saved files; it exits `1` when an expectation failed or the script is invalid, `2` on any other error.

## Where the work stands

The state of each feature and what remains to be built are in [`features/README.md`](features/README.md), generated from the head of each feature page, and in the "Not done" section of the page. What a batch delivered is in its pull request.

The open questions are the "Open now" table of [`open-questions.md`](open-questions.md), generated from one file per open question in `open-questions/`. The parent POM is a snapshot (ADR-0051): a build that starts failing after a parent update is fixed in the engine code or reported to the owner.
