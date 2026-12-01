# Working with local and cloud agents

**Status: VALIDATED — the division of work between agents; the rules in the last section are binding, the split table is a recommendation.**

Both the engine and the game are built with the same two kinds of agents:

- **Cloud agents** (chat, Claude Code in the cloud): strong reasoning, large context, no access to local hardware.
- **Local agents**: run on the owner's machines, possibly smaller models and smaller context, access to local GPUs and files (for example local sprite generation).

## Principle: the repository is the shared memory

No agent relies on a conversation history. Everything an agent needs is in the repository: `AGENTS.md`, requirements, ADRs, `open-questions.md`, batch files, the API index and the examples. When one agent stops and another continues, the hand-off is a commit plus a batch file, not a chat summary.

## Suggested split

| Work | Preferred agent | Why |
|---|---|---|
| Settling open questions, drafting and reviewing ADRs, challenging the architecture | Cloud | Needs broad reasoning and the whole documentation |
| Defining batches (feature files), reviewing pull requests, cross-module consistency checks | Cloud | Needs a global view |
| Implementing a small, well-specified batch (one module, clear contract and tests) | Local or cloud | Bounded scope fits a smaller context |
| Writing examples, recipes, API-index entries after an API lands | Local or cloud | Mechanical once the code exists |
| Asset generation (sprites) and anything needing local GPUs | Local | Hardware is local; provenance and licensing recorded per asset (ADR-0023) |
| Android/DEX verification, long builds and device tests | Wherever the pipeline runs | CI is the arbiter, not the agent |

## Cloud model routing

Cloud work is routed to the smallest Claude model that fits the task (owner request of 2026-11-28). The session model is chosen when the session starts, so each next-batch prompt names its recommended model, and a session delegates sub-tasks to the subagents of `.claude/agents/` (`docs-checker` on Haiku, `test-writer` on Sonnet). A task that turns out harder than its tier (an unstated decision, a new public API, a failing check it cannot explain) stops and is handed to the next tier up instead of being forced.

| Model | Tasks |
|---|---|
| Haiku | Documentation-only fixes, stale-mention sweeps, renames, running the structural checks and reporting, reading CI logs, filling API-index or traceability rows from merged code |
| Sonnet | A batch that applies a `VALIDATED` contract with no new public API decision, adding tests to existing code, fixing Sonar issues, extending device tests |
| Opus | The first batch of a module or any new public API, ADRs and decision packets, cross-module or architecture changes, determinism, performance and Android/DEX investigations, reviewing local-agent pull requests |
| Fable | The integrated review before a phase ([`change-process.md`](change-process.md), "Keep the integrated review") and any unattended run over several topics, where one session must hold the whole repository, plan its own work and split it between subagents; an investigation an Opus `xhigh` session could not close, instead of `max`. Not for a single batch: Opus does those at a lower cost (recommended by the review of 2026-12-01, which ran on it) |

Prompts follow [`templates/BATCH-PROMPT-TEMPLATE.md`](templates/BATCH-PROMPT-TEMPLATE.md): the standing rules live in the engine-batch skill, the prompt holds only what is specific to the batch. Each prompt also names its reasoning effort (`low`, `medium`, `high`, `xhigh`, `max`), chosen from the batch, not from the model alone:

| Effort | When |
|---|---|
| `low` | Mechanical work with a known result: a sweep, a rename, a row to fill, a check to run and report (Haiku) |
| `medium` | One module, a `VALIDATED` contract and the patterns of an earlier batch to copy; tests or Sonar fixes on existing code (Sonnet) |
| `high` | A batch with a few details the documents leave open, several modules touched, or exact numeric behavior to derive (step numbers, floating-point edges); the default for an Opus batch |
| `xhigh` | The first public API of a module, an ADR with several options, resource ownership, threading or determinism rules, or a cross-module change |
| `max` | Only when the owner asks, or for an investigation a `high` or `xhigh` session could not close (a failure it cannot explain) |

The subagents carry their effort in their definition: `docs-checker` `low`, `test-writer` `medium`.

## Delegation to local agents

Claude Code can delegate token-heavy, well-specified work to local models and review the result. Machines, model profiles, machine setup, delegation criteria, task files, escalation and the merge gate are in [`local-agents.md`](local-agents.md) (VALIDATED, issue #910; escalation, hand-off and merge gate in ADR-0053). The hand-off is a task file in, a `local/` branch and a report out; the compact entry file of a local worker is [`local-agent-entry.md`](local-agent-entry.md). The first local run is the benchmark of `OQ-170`.

## Making smaller-context agents effective

- Keep batches small: one module, one contract, its tests (see `templates/FEATURE-TEMPLATE.md`).
- Give the agent the exact files to read: each batch of a feature page and each next-batch prompt lists them (the sections of the feature page, the ADRs, the closest classes, one example), rather than "the documentation" or the whole code base.
- Every default value an implementation needs is in an ADR and in the feature file; an agent that cannot find one stops and asks instead of choosing.
- Keep `AGENTS.md` short and link to the details.
- Claude Code agents load the project skill `.claude/skills/engine-batch/SKILL.md` for a batch: checklists for the order of the work, the fast build loop with measured times, the pre-push sequence and the pitfalls met in earlier batches (those of the Android and of the OpenGL and window code in two files read only by the batches that touch them). It links to the documents instead of restating them; when they change, update it in the same pull request.
- Require the compile/test loop after every change; the compiler catches invented APIs cheaply.

## Rules that never depend on the agent

- Architecture decisions are made by the owner, recorded as ADRs, whichever agent proposed them.
- A local agent that hits a `TO BE DEFINED` point (see [`open-questions.md`](open-questions.md); a gap it finds) records it in `open-questions.md` and stops that part of the work; it does not decide.
- CI results (build, tests, dependency rules, Android/DEX, compiled examples) decide whether a batch is accepted, not the agent's own report.
- Every pull request is reviewed by a person or by an independent agent that did not write it.
- Every branch starts from `origin/rewrite/v11` and every pull request targets `rewrite/v11`, the default branch; never `master`, the previous engine line ([`../AGENTS.md`](../AGENTS.md) section 6).
- Before the first push of a pull request, the agent runs `mvn -B verify`, the structural checks and `python3 -I scripts/check-sonar.py` (a SonarCloud branch analysis of the working tree compared with the open issues of `rewrite/v11`, [`implementation-guide.md`](implementation-guide.md) section 5) and fixes what they report, so that Sonar findings never need a second push; every push starts the full CI. In a cloud session the SonarCloud token is a network secret of the environment, injected by the proxy (the script sends a placeholder).
- The auto-merge workflow merges agent pull requests and deletes their head branch ([`change-process.md`](change-process.md)); an agent asked to let it merge does not merge by hand. A pull request merged by hand while the workflow waits is detected: the workflow then neither merges nor starts a second build of `rewrite/v11`.

## Where the work stands

The state of every batch, and the next one to take, is the batch status table of [`features/README.md`](features/README.md); each batch updates its row, and the "State" section of its feature page holds what it delivered. Nothing else records progress: the hand-off list this section held from 2026-11-25 to 2026-12-01 repeated those pages (the git history keeps it).

The open questions are the "Open now" table of [`open-questions.md`](open-questions.md). The parent POM is a snapshot (ADR-0051): a build that starts failing after a parent update is fixed in the engine code or reported to the owner.
