---
marp: true
theme: lionengine
size: 16:9
paginate: true
lang: en
title: Agentic coding on LionEngine
description: How LionEngine v11 is specified, built, checked and merged with coding agents
header: '![](../docs/logo/lionengine-badge.svg)'
footer: LionEngine v11 - agentic coding
---

<!-- _class: lead -->
<!-- _paginate: false -->

![w:480](../docs/logo/lionengine-vector.svg)

# Agentic coding on LionEngine

Specifications, acceptance gates, batches, CI and several agents
on one Java game engine

<!--
[0:00 - 1 min]
Hello. I am going to show how I set up agentic coding on LionEngine, my Java 2D game engine.
This is not a talk about one tool or one model. It is about the process around the agents:
how I write what I want, how the work is cut, what decides that a change is accepted,
and how several agents work at the same time without stepping on each other.
Everything I show is in the repository, on its default branch, main.
-->

---

# The project and the bet

- **LionEngine**: a Java 2D game engine, desktop and Android
- **Version 11**: a rewrite from an empty branch, today the default branch `main`
- One owner, who **decides**; agents that **propose, write and verify**

| On 2026-12-15, after about three and a half weeks | |
|---|---|
| Requirements (`REQ-*`) | about 350 |
| Architecture decisions (ADR) | about 380 |
| Feature pages (batches) | 58 |
| Maven modules | about 50 |
| Java files / test classes | about 3300 / more than 1000 |
| Showcase games | 6, plus a depth demo |

<!--
[1:00 - 1 min]
The context. LionEngine exists for years; version 11 is a full rewrite, started on an empty branch.
The first decision record is dated 21 November 2026. Three and a half weeks later the repository holds
about 350 requirements, 380 decision records, about 50 modules, more than a thousand test classes
and eight small complete games.
I did not type that code. My job moved: I decide, I review, and I maintain the process.
The bet is that a well-specified repository lets agents produce code I can trust, at that pace.
-->

---

# What goes wrong with "just prompt it"

- The agent **forgets**: a conversation is not a memory
- It **invents**: an API from another engine, a default value nobody chose
- It **decides silently**: an ambiguity becomes an implicit architecture choice
- It **reports optimistically**: "tests pass" for tests that never ran
- It **costs**: the same documents read again at every session
- Two agents **collide**: same file, same ADR number

> Every part of the setup answers one of these six failures.

<!--
[2:00 - 1 min]
Before the solution, the problems. I met all six.
An agent forgets, because a chat history is not shared and not durable.
It invents an API that looks plausible, often from an older LionEngine version.
It hides a decision: the document says nothing, so it picks a value and moves on.
It writes a nice report that says everything is green when the command was never run.
It burns tokens reading the whole documentation each time.
And when I run two agents, they edit the same table and take the same ADR number.
Keep these six in mind: each following slide answers one of them.
-->

---

# Principle 1: the repository is the shared memory

- No agent relies on a conversation history
- Everything an agent needs is **in the repository**:
  `AGENTS.md`, requirements, ADRs, open questions, feature pages, API index, examples
- A hand-off is **a commit plus a batch prompt**, never a chat summary
- The same rules for every agent and every tool

```text
AGENTS.md            the working rules, always in context
docs/requirements.md what must be verifiable         (REQ-*)
docs/decisions/      why and what was chosen         (ADR-NNNN)
docs/open-questions  what is not decided yet         (OQ-NNN)
docs/features/       everything a batch needs to implement
docs/api-index.md    how to use the engine, by task
lionengine-examples  compiled, run by the build
```

<!--
[3:00 - 1 min]
First principle, and the most important one: the repository is the memory.
When a session stops and another one starts, possibly another tool or another model,
it finds everything in files: the rules, the requirements, the decisions, the open questions,
and the page of the feature it has to implement.
The hand-off between two agents is a commit and a prompt of thirty lines that lists the exact files to read.
That answers the first failure: the agent forgets, the repository does not.
-->

---

# `AGENTS.md`: one entry point, every tool

- **Codex** reads `AGENTS.md`; **Claude Code** reads `CLAUDE.md`, which only imports it
- Ten short sections: language, source of truth, prohibitions, procedure, Java rules, tests, commits, end of task, building a game, architecture changes
- Nested files for what only one folder needs: `lionengine-showcase/AGENTS.md`, `website/AGENTS.md`
- **Token budget of the instructions**
  - a rule every task needs: one sentence in `AGENTS.md`
  - a step of one kind of task: its **skill**
  - a lesson met once: the pitfalls file of its platform

<!--
[4:00 - 1 min]
The entry point is one file, AGENTS.md. Codex reads it directly, Claude Code reads CLAUDE.md,
which is one line that imports it. So the contract is the same whatever the tool.
It holds prohibitions such as: do not invent an API, do not hide an ambiguity, do not treat a successful
compilation as a functional validation, never claim a test was run if it was not.
This file is in the context of every session and every subagent, so each line has a cost.
The rule is: what everyone needs goes here in one sentence, the rest goes to a skill or a pitfalls file
that is read only by the task that needs it.
-->

---

# Writing the specification

<div class="cols">
<div>

**One owner per fact**

| Fact | Owner |
|---|---|
| Why the choice was made | the ADR |
| What must be verifiable | `requirements.md` |
| The rules in force | the feature page |
| Overview | `how-the-engine-works.md` |

In a conflict: **the code and its test tell**; the document is fixed. Not built yet: **requirement, then feature page, then contracts**.

</div>
<div>

**Stable identifiers**

- `REQ-AUDIO-004`, `ADR-0218`, `OQ-170`
- never reused
- a traceability matrix: requirement, decision, test
- commits and pull requests carry a `Refs:` footer

</div>
</div>

<!--
[5:00 - 1 min 15]
Now the specification. It is layered, and each fact has exactly one owner.
The ADR owns the why of a choice, and is opened by its number only when a reason is needed. The requirements file owns what must be verifiable.
The feature page owns the rules in force, in the present tense: behaviors, default values, limits, order of operations.
The history stays in git: no document tells what the engine used to do.
Other documents only summarize and link.
When a document disagrees with the code and the test that proves it, the document is wrong and is fixed.
The one exception is a requirement: it is my contract, so the agent reports it and I say which side is wrong.
Where nothing is built yet, the order is fixed: requirement, feature page, contracts.
Everything has a stable identifier, and a traceability matrix links each requirement to its decision and its tests.
That is what lets an agent, and me, check consistency without reading everything.
-->

---

# Statuses: who is allowed to decide

| Status | Meaning for an agent |
|---|---|
| `VALIDATED` / `ACCEPTED` | contractual: implement it as written |
| `PROPOSED` | a working hypothesis, **not** an authorization |
| `TO BE DEFINED` | **stop and ask**; unattended: record an open question, state the assumption, stay reversible |

- An agent proposes, **the owner decides**, the ADR records it
- The body of an accepted ADR is never edited: a new ADR supersedes it
- No default value chosen by an agent: a missing value is a **gap to report**

<!--
[6:15 - 1 min]
The second failure was the silent decision. The answer is a status on every document.
Validated means contractual. Proposed means: this is an idea, do not build on it as a fact.
To be defined means: stop and ask me. If nobody is there, because the agent runs at night,
it writes the question in the open questions, states its assumption in its report, and keeps the work reversible.
An accepted decision is never rewritten: a new one supersedes it, so the history of choices stays readable.
And an agent never picks a default value by itself. It sounds strict; it is what keeps 380 decisions mine.
-->

---

# From an idea to a decision: the decision packet

1. **Discuss** in a chat with minimal context: options, trade-offs, impacts
2. **Write a decision packet**: options, recommendation, requirement changes, files expected
3. **Decide**: I answer in one line, `1B 2A 3ok`
4. **Propagate**: an agent with the whole repository edits every affected file and runs the checks

- Anything not stated as taken stays a proposal
- Works **from a phone**: the packet is a GitHub issue, the labels `claude-plan` then `claude-apply` start the workflow

<!--
[7:15 - 1 min 15]
How does an idea become a decision without me writing ADRs by hand?
I discuss in a plain chat, with only the few relevant files, so it is cheap.
The chat produces a decision packet: numbered decisions, each with options and a recommendation.
I answer in one line: one B, two A, three ok.
Then an agent that has the whole repository applies it: requirements, ADR, traceability, open questions,
and runs the documentation check.
I can do the whole loop from my phone: the packet is an issue, a label asks for the plan, another label applies it.
Decisions are cheap to take and expensive to forget, so the process makes them cheap to record.
-->

---

# Feature pages and batches

- A **feature page** (`docs/features/`) holds every rule and default value in force of an area
- The work is cut into **batches**: one batch = one reviewable change set, planned in its prompt
  - one module, one contract, its tests
  - its compiled example and its API-index row
  - its documentation, updated through its sources
- The head of the page gives its state, its section "Not done" what is left: no log, no date
- The page states its **Editor impact**: an engine change that breaks the editor fails the build

> Small batches are what make a smaller model, or a smaller context, effective.

<!--
[8:30 - 1 min]
The unit of work is the batch. A feature page describes an area, for instance audio or the tile map,
and states its rules as they are now. The work on it is cut into batches. A batch is one module, one contract, its tests, its example and its documentation.
It must be reviewable in one pull request.
The head of each page gives its state, and its last section what is not done; the global status
table is generated from these heads, so nobody maintains a status by hand.
The size matters: a batch must fit in the context of the model that implements it, with room to work.
-->

---

# The batch prompt: thirty lines, nothing implicit

```text
Model: <model>. Effort: <level> (<one reason>).
Implement <title of the batch> of docs/features/<feature>.md ...
Depends on: <batch or pull request | nothing>.
Files you may edit:      lionengine-<module>/**, docs/features/<feature>.md ...
Reserved IDs:            ADR-<NNNN> to ADR-<NNNN>; OQ-<NNN> ...
Build tier:              standard | full (reason)
Files to read (exact):   sections, closest classes, one example
Points to ask me first:  in one round, recommended option first
Scope / Tests / Acceptance: observable results
```

- Every batch report **ends with the prompt of the next batch**
- The standing rules are not repeated: they live in the skill

<!--
[9:30 - 1 min]
Each batch is started by a prompt that follows a template.
It names the model and the reasoning effort. It declares the files the batch may edit and the identifiers
it may take; I come back to that for parallel work.
It lists the exact files to read, with sections, not "the documentation".
It lists the points to ask me first, in one round, with the recommended option first.
And it gives acceptance as observable results: a test name, a measured value, a check that prints OK.
The nice part: each batch ends its report by writing the prompt of the next one. The chain feeds itself.
-->

---

# Skills: the checklists of each kind of task

| Skill | For |
|---|---|
| `project-orchestration` | turn a plain request into batches, coordinate them |
| `engine-batch` | an engine change: order of work, build loop, pre-push sequence |
| `showcase-creation` | a playable game from an informal idea |
| `graphics-improvement` | sprites, animation, rendering, checked with screenshots |
| `ci-improvement` | diagnose a failure, improve build time |

- One text in `.claude/skills/`, a linking entry in `.agents/skills/`: same name in both tools
- A skill costs only its description until it is used
- **Pitfalls files**: each lesson of an earlier batch, read only by the batch it concerns

<!--
[10:30 - 1 min]
Skills are the checklists. There are five, one per kind of task.
The most used is engine-batch: the order of the work, the fast build loop, the sequence before a push,
and links to pitfalls files: Java quality gates, Android, desktop, environment setup.
Each time an agent loses an hour on something, the lesson goes to a pitfalls file in the same pull request.
The next agent does not pay for it again.
A skill costs a line of description in the context until it is loaded, so I can have detailed checklists
without paying for them in every session. A check fails if a skill exists for one tool only.
-->

---

# Acceptance gate 1: before the push

A compilation is **not** a validation. Every change passes, locally:

- `mvn -B verify`: tests, b3dgs checkstyle, `-Xlint:all -Werror`, doclint on public APIs
- Structural checks, standard-library Python scripts:
  - `check-modules.py`: module boundaries, no frontend type in a core API
  - `check-api-index.py`: every public API is indexed, with an example
  - `check-provenance.py`: origin and license of every asset
  - `check-docs.py`: links, orphans, identifiers, statuses, generated regions
- `check-sonar.py`: a SonarCloud analysis of the last commit, **before** the first push

> "Never claim a test was run if it was not. Report each command run and its result."

<!--
[11:30 - 1 min 15]
Now the acceptance gate, in two levels. The first is local, before the push.
The build is strict: warnings are errors, Javadoc is checked on every public member, checkstyle runs.
Then scripts check what a compiler cannot: that no core module depends on AWT or OpenGL,
that every public API has a row in the API index and a compiled example,
that every sprite and sound has a recorded origin and license,
and that the documentation is consistent: no broken link, no undefined requirement, no stale generated table.
Sonar runs before the first push, so the pull request does not discover forty issues.
And the report must list each command and its real result. No skip flag, ever.
-->

---

# Acceptance gate 2: CI decides, not the agent

- The agent's report is **not** the acceptance: the checks of the pull request are

| Tier | When | Jobs |
|---|---|---|
| Documentation only | only Markdown changed | `docs-check` |
| **Standard** | any other change | `linux`, `desktop (windows)`, planned Android checks |
| **Full** | a path of `full-build-paths.txt`, or the label `full-build` | every suite, complete Android, macOS, JDK 25, one architecture (the four in the daily gate) |

- One check tells the result: `required (standard)` or `required (full)`
- `build-tier.py` tells the tier of a list of changed paths
- Tests are selected by impact; target: a standard median of ten minutes

<!--
[12:45 - 1 min 15]
Second level: the CI. The rule is written: CI results decide whether a batch is accepted,
not the agent's own report. That answers the optimistic report.
But with tens of pull requests a day, running everything everywhere is too slow and too expensive.
So there are tiers. A documentation change runs only the documentation check.
A normal change runs the standard build: Linux, Windows and the Android checks its files call for.
A change on a platform-sensitive path, or labeled full-build, runs everything: macOS, JDK 25,
Windows 32-bit, ARM64, the complete Android run on an emulator.
One required check summarizes the tier, so the merge rule stays simple.
-->

---

# The daily gate and the release rule

- Every day at 02:23 UTC: the **full build** of `main`, when it has new commits
- A red gate opens the issue `Full build gate failed on main`
- While it is open, **its fix comes before any other batch**
- **A release is made only from a commit whose gate is green**

Between two gates, the branch is known good on Linux x64, Windows x64 and Android only: a stated, accepted risk. A full-build job that gets **no runner** (macOS, Windows ARM64) passes with a warning; one that ran and failed blocks.

Never, to get green:

- skip, disable or quarantine a test
- remove a path from the full-build list
- merge over a red or missing check

<!--
[14:00 - 1 min]
The tiers have a price: between two full builds, the branch is only proven on three platforms.
So every night the full build runs on the main branch. If it fails, it opens an issue automatically,
with the jobs that failed and the commits since the last green run.
And the rule for agents is in AGENTS.md: while this issue is open, fixing it comes before any other batch.
A release needs a green gate on its exact commit.
It is a conscious trade: speed on each pull request, full proof once a day.
One practical detail: GitHub often has no macOS or Windows ARM64 runner. A job that never ran its build
passes with a warning, so the merge does not wait for a machine; a job that ran and failed still blocks.
And a short list of things that are never done to get a green check.
-->

---

# Auto-merge: the owner is not the bottleneck

- Eligible: branches `claude/*`, `codex/*`, `packet/*`, `ccr-*` of an allow-listed author
- **Every commit signed**; squash merge only, so GitHub signs the result
- Merged by a workflow once the required check passes **on the merge result**
- The code of the pull request runs in a read-only job without credentials; only the merge job holds the write token
- Behind or in conflict: `update-agent-branches.yml` merges the base, regenerates the documents and rebuilds
- Local-agent branches `local/*`: merged only after a cloud review adds `cloud-reviewed`; any push removes the label

**Only the owner validates decisions. The machines validate code.**

<!--
[15:00 - 1 min 15]
If I had to click merge on every pull request, I would be the bottleneck.
So during this tuning phase, agent pull requests merge themselves when their checks pass.
The safety is in the conditions: an allow-list of authors, known branch prefixes, every commit signed,
and the checks run on the result of the merge, not on the branch alone.
The pull request's code never sees a write token.
When a pull request falls behind, a workflow updates it and rebuilds it.
The split is clear: decisions are validated by me, through statuses; code is validated by machines.
And work from a local model needs one more step, a review by a cloud model or by me.
-->

---

# The mission flow

```text
request ──> plan ──> batch 1 ──> batch 2 ──> ... ──> pre-push ──> 1 PR ──> CI ──> merge
            ask me     │  build + test │                checks              watch   check the
          in one round └ 1 signed commit per batch ┘                        + fix   merge build
```

- One branch from `origin/main`, one **signed commit per batch**, each built and tested before the next
- A push before the end is a backup: it opens nothing
- **One pull request**, opened ready for review, when every batch is done and the pre-push checks pass
- The agent watches the checks, fixes a failure on the same branch, and sees it merged
- A request to plan or discuss changes no file

<!--
[16:15 - 1 min]
Put together, a mission looks like this, and it is the same for every agent and tool.
I describe what the user should be able to do, what must not change, and what a good result looks like.
The agent plans, asks me its open points in one round, then implements batch after batch on one branch,
one signed commit per batch, each built and tested.
One pull request at the end, when everything passes locally. Then it watches the CI, fixes what fails,
and checks the build of the merge commit.
I get one thing to review, with one commit per batch and a report per batch.
-->

---

# Optimizing: generated documents

**Problem**: every batch edited the same shared tables, so every pair of pull requests conflicted.

**ADR-0218**: a batch edits small **source files**; the shared tables are **generated**.

| Generated region | Source |
|---|---|
| state table of `features/README.md` | the head of each feature page |
| decision lists | one file per decision, `decisions/index/NNNN.txt` |
| "Open now" questions | one file per question |
| API index by task | one file per module part |
| traceability matrix | one file per requirement area |

`generate-docs.py` writes them, `check-docs.py` fails while one is stale, a merge driver resolves them.

<!--
[17:15 - 1 min]
Now the optimizations, which came from pain.
The first: shared documents. The decision list, the API index, the traceability matrix, the status table:
every batch added a line at the end of the same files. Two pull requests, one conflict, every time.
The fix: each batch writes a small source file of its own, and a script generates the shared tables.
The check fails when a generated region is stale or edited by hand, and a git merge driver
regenerates instead of conflicting.
One place per fact also saves tokens: a detail is written once and linked, never copied.
-->

---

# Optimizing: the right model, the right effort

| Model tier | Work |
|---|---|
| Small (Haiku) | documentation fixes, sweeps, running checks, reading CI logs |
| Medium (Sonnet) | a batch on a validated contract, tests, Sonar fixes |
| Large (Opus) | a first batch or new public API, ADRs, cross-module, performance, Android/DEX |
| Largest | the integrated review, unattended runs over several topics |

- Each prompt names its **model and effort** (`low` to `max`), chosen from the batch
- Subagents carry theirs: `docs-checker` (small, low), `test-writer` (medium, medium)
- A task harder than its tier **stops and goes up one tier** instead of being forced
- Reading scope: the showcase (about 900 files) and the website are excluded unless the task names them

<!--
[18:15 - 1 min 15]
Second optimization: cost. Not every task needs the strongest model.
A stale-mention sweep or reading a CI log goes to the smallest model.
A batch that applies a validated contract, with a previous batch to copy, goes to the medium one.
The large model is for the first public API of a module, decision records, and cross-module work.
The very largest is kept for the integrated review and long unattended runs, not for a single batch.
The prompt of each batch carries this recommendation, with one reason.
And a task that turns out harder than expected stops and is handed up, rather than forced.
Also: agents are told what not to read. The showcase is nine hundred files that no engine task needs.
-->

---

# Multi-agent 1: batches in parallel

- **Declared files**: each prompt lists the files its batch may edit
- **Dispatch rule**: two batches run together only if their sets are **disjoint**
- **Reserved identifiers**: each prompt reserves its ADR and `OQ-*` numbers, above the high-water mark
- `dispatch-check.py <prompts>`: fails on overlapping sets or ranges, before the batches start
- `dispatch-check.py --changed <prompt>`: checks a branch against its own prompt before the push
- `update-branch.py`: merges the base, regenerates, re-runs the checks; a human or agent resolves only a real conflict

<!--
[19:30 - 1 min 15]
Now several agents. First form: independent sessions in parallel, each on its batch.
The last failure was collisions. The answer has three parts.
Each prompt declares the files the batch may edit: a module folder, a section of a shared document.
Two batches start together only if these sets are disjoint; a script checks it from the prompts.
And each prompt reserves its ADR and open-question numbers, so two agents never write ADR 0398 twice.
Before the push, the same script compares what the branch really changed with what it declared.
With generated documents on top, parallel pull requests merge without me resolving anything.
-->

---

# Multi-agent 2: one session, several subagents

**ADR-0309**, for a list of related requests handled unattended:

- **One orchestrator, one branch, one pull request**
- It splits the request into batches and runs each as a **local subagent** on the smallest model that fits
- `Mode: sequential`, or `Mode: parallel (max N)` with one **git worktree** per subagent
- Subagents **commit, never push**; each returns a short report
- The orchestrator merges in a fixed order, rebuilds, runs the final pass, opens the pull request
- A **token log** per batch in the pull request description

Trade-off: one CI run and no branch-update churn, against one larger pull request to review.

<!--
[20:45 - 1 min]
Second form: one session that orchestrates subagents. This is what I use most now.
I give a list of related requests. The orchestrator, on a strong model, plans and splits.
Each batch is run by a subagent on a cheaper model, in sequence, or in parallel in separate worktrees
when the declared files are disjoint.
Subagents commit and report; only the orchestrator pushes and opens the single pull request.
It records the tokens of each batch, so I see what each part cost.
The gain: one CI run and one pre-push check instead of ten. The price: a bigger pull request,
which stays readable because it has one commit per batch.
-->

---

# Multi-agent 3: local models on my machines

- Three Windows PCs with consumer GPUs (8 to 16 GB of VRAM), open-weight models
- **What is delegated**: examples, API-index rows, Javadoc for an API that already landed; later, bounded batches
- **Criteria**: a described contract, every default stated, one module, an acceptance that is a list of commands
- **Hand-off**: a task file in, a `local/` branch and a report out
- **Escalation**: a `TO BE DEFINED` point stops the worker; it never decides
- **Merge gate**: a cloud model or the owner reviews, then the label `cloud-reviewed`

State today: the setup and the rules are validated; the benchmark that confirms the models (`OQ-170`) is the first local run.

<!--
[21:45 - 1 min]
Third form: local models on my own machines. Cloud agents reason well but cost tokens;
my three PCs have GPUs that are idle.
The idea is to give them the token-heavy, well-specified work: examples, Javadoc, index rows.
The rules are stricter: a closed scope, every value stated, and an acceptance a machine can run.
The result comes back on a branch with the prefix local, and it is never merged without a review
by a cloud model or by me.
I am honest about the state: the process, the task files and the merge gate are in place and validated;
the benchmark that will confirm which local model is good enough is still an open question.
-->

---

# Examples and API index: against invented APIs

- `lionengine-examples`: **one compiled example per capability**, built and run by the build
- `docs/api-index.md`: how to do a task, with the class and its example
- A public API change is **not complete** without its example and its index row
- Rules for writing a game with the engine:
  - use **only** what is in the code, the Javadoc or the API index
  - never rely on other engines or on earlier LionEngine versions
  - "A method that does not compile does not exist: search for the right one"
  - the engine lacks something: raise an **engine change request**, never work around it in the game

<!--
[22:45 - 45 s]
The invention problem. Models know older LionEngine versions and other engines; their APIs differ.
The answer is the compiled example. Every capability has one, small, built and run with the tests.
The API index is organized by task: play a sound, draw a tile map, and points to the class and the example.
An agent that writes a game copies the closest example.
And the compile loop after every change is the cheapest detector of invented methods there is.
-->

---

# The showcase: eight games as proof

<div class="shots">

![](../docs/images/showcase-bog-and-bone.png) ![](../docs/images/showcase-grim-hollow.png) ![](../docs/images/showcase-fox-hop.png)
![](../docs/images/showcase-star-moth.png) ![](../docs/images/showcase-pearl-puff.png) ![](../docs/images/showcase-neon-rally.png)

</div>

Real-time strategy, hack and slash, platform, shooter, maze chase, ball game,
road racer, duel:
all on the **public API** only, on desktop and Android from the same code.

<!--
[23:30 - 45 s]
Unit tests prove modules. They do not prove that the engine is usable.
So the showcase holds eight small complete games of eight genres, written by agents on the public API only:
Bog and Bone, Grim Hollow, Fox Hop, Star Moth, Pearl Puff, Neon Rally,
Copper Coast, Crimson Fell.
They have menus, music, settings, six languages, touch and gamepad, and they run on Android from the same code.
No engine module depends on them, but the full build compiles them: an engine change that breaks a game fails.
When a game needs something missing, it becomes an engine change request. The games drive the engine.
-->

---

# Agents that look at the game

- `scripts/screenshot-game.sh <game> <out.png> key:Return wait:4 down:Right ...`
  runs a game on a virtual display, plays keys, saves screenshots; the agent **reads the images**
- A baseline before the change, the same sequence after: a check, not a test
- Every text a player sees is in strings files, in **six languages**, written in the same change
- Sprites, tiles and sounds are **generated by Python scripts** kept in the repository: reproducible, reviewable as a diff, origin and license recorded per asset
- Packaging without Java or an IDE: manual workflows build a desktop or Android package
- The editor: every data file of the examples and the showcase round trips through it

<!--
[24:15 - 45 s]
For visual work, tests are not enough either. A script starts the game on a virtual display,
presses keys, and saves screenshots that the agent then looks at.
It takes a baseline before its change and compares after.
That is how sprites, animations and menus get reviewed by the agent itself before I see them.
One choice matters a lot here: the agent does not hand me image files. It writes a Python script that draws
the sprites and tiles and synthesizes the sounds, deterministically. Run it again, you get the same files.
So an asset is reproducible, a change to a sprite is a readable diff of code, and the origin and license are clear.
The other game rules are the same kind of gate, such as all player text in six languages in the same change.
-->

---

# The tutorial website

- For **people**, not a contract: `docs/` stays the source of truth
- VitePress, four chapters: the engine, the basics, a tic-tac-toe, a platform game
- English and French, the same paths; deployed to GitHub Pages by a workflow
- **No code written by hand**: every snippet is a `// #region` block of a compiled example
- `check-website.py`: an engine change that renames a region or an example reports the pages to fix
- Its own `website/AGENTS.md`: reader, tone, page layout; read only for a website task

<!--
[25:00 - 45 s]
Last piece: the website, the tutorial for humans.
It is also written by agents, with its own instruction file about the reader and the tone.
The important design choice: no code is typed in a page. Each snippet is a named region of a compiled example.
So the tutorial cannot show code that does not compile, and a check tells which pages to update
when an example changes.
It is the one place where French is allowed in the repository, as a translation of the English page.
-->

---

# What I would keep, on any project

1. **Write decisions down**, with statuses: an agent may propose anything, decide nothing
2. **Small batches with observable acceptance**: a test name, a value, a check that prints OK
3. **Machines accept code**: strict local gates, then CI; never the agent's own report
4. **Examples that compile** beat any amount of prose
5. **Every lesson becomes a file**: a rule, a skill step or a pitfall, in the same pull request
6. **Design for parallel work**: declared files, reserved identifiers, generated shared documents
7. **Spend where it matters**: the model and the effort follow the task
8. **Keep an integrated review**: a read-only pass by the strongest model, with a tag to revert to

<!--
[25:45 - 1 min]
To conclude, what I would take to any project.
Write decisions down and give them a status. Cut the work small, with acceptance a machine can observe.
Let machines accept code. Invest in compiled examples. Turn every lesson into a file the next agent reads.
Design for parallel work from the start. Route models by task.
And from time to time, run a full read-only review with the strongest model: on the first of December
one such night run reviewed the whole branch and wrote a report with findings by severity,
which became follow-up batches.
The process is itself a product: it is versioned, reviewed, and it improves in the same pull requests as the code.
-->

---

<!-- _class: lead -->
<!-- _paginate: false -->

# Questions?

`github.com/b3dgs/lionengine`, branch `main`

Start with `AGENTS.md`, then `docs/agent-workflow.md` and `docs/change-process.md`

<!--
[26:45]
Thank you. Everything is public in the repository. If you read three files: AGENTS.md,
docs/agent-workflow.md and docs/change-process.md.
I am happy to take questions.
-->
