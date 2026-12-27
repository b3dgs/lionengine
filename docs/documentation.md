# Documentation policy

**Status: VALIDATED**

## The three kinds of documents

The documents an agent reads say what is true now ([ADR-0497](decisions/0497-the-documents-state-the-present-and-the-records-are-opened-by-number.md)).

| Kind | Which | How it is written and read |
|---|---|---|
| **Present state**: the rules in force | the documents of the table below, the open questions, the generated API index, traceability and agent pack | present tense; no date, no batch number, no account of how it came to be; read before a task |
| **Decision records**: the reasons | `decisions/NNNN-*.md` | written once with a new decision, never edited after, but for a typo or a broken link; opened by number, from a reference, when a reason is needed; [`decisions/README.md`](decisions/README.md) is the lookup |
| **History** | git and the merged pull requests | never written into a document: no log of batches, no closed question, no list of what is done with its dates, no account of what a document said before |

Four documents are frozen and nobody reads them unless asked: the review reports `REVIEW_REPORT.md`, `REVIEW_REPORT_2026-12-22.md` and `REVIEW_REPORT_2026-12-27.md` at the root, and `docs/batch-history.md`.

## What goes where

Each fact has one owner. The other documents summarize it in one line and link to it.

| Fact | Owner |
|---|---|
| Overview for anybody, with diagrams | [`how-the-engine-works.md`](how-the-engine-works.md) |
| What a game can do, area by area, with the state of each area | [`engine-features.md`](engine-features.md) |
| The rules, default values, limits, order of operations and refusals of a feature, and what is not done | its feature page in [`features/`](features/README.md) |
| What must be verifiable | [`requirements.md`](requirements.md); requirement, decision and test: [`traceability.md`](traceability.md) |
| Modules, their dependencies, the contracts that cross them | [`architecture/`](architecture/overview.md) |
| How code is written, tested and checked; what Android allows | [`conventions.md`](conventions.md), [`implementation-guide.md`](implementation-guide.md), [`testing.md`](testing.md), [`android-compatibility.md`](android-compatibility.md) |
| Every dependency and its license | [`dependencies.md`](dependencies.md) (ADR-0032) |
| How to use the engine, by task | [`game-development-guide.md`](game-development-guide.md), [`api-index.md`](api-index.md) |
| A public type, a signature, a unit, an exception | its Javadoc; the generated signatures `agent-pack/api/<module>.txt` |
| What is not decided | [`open-questions.md`](open-questions.md), the open ones only |
| Why a choice was made, and what was rejected | its decision record |
| The phases and their order | [`roadmap.md`](roadmap.md) |
| How a change is made and merged, how the agents share the work | [`change-process.md`](change-process.md), [`agent-workflow.md`](agent-workflow.md) |
| Scope and words | [`vision.md`](vision.md), [`glossary.md`](glossary.md) |

`README.md` holds the getting started and the index of the documents, `AGENTS.md` the working rules of the agents (`CLAUDE.md` imports it). The examples are minimal, real uses of the engine, compiled and run by the build (REQ-DOC-001). They are the primary reference for newcomers and AI agents: a code snippet in a document is included from them, never written by hand.

## When documents disagree

A present-state document that disagrees with another one, or with the code and its tests, is a defect: whoever finds it fixes it in the same pull request.

1. The code tells what is in force, with the test that proves it. Correct the document. One exception: a requirement of `requirements.md` is a contract of the owner. When tested code contradicts a requirement, correct neither: report it, and the owner says which one is wrong.
2. Without such a test, the code may be the one that is wrong: report the disagreement, and record it in `open-questions.md` when nobody can answer.
3. Where no code answers (a feature not built), the order is: requirement, feature page, `contracts.md` and `interfaces.md`, then the overviews.

A decision record never wins over a present-state document: a later decision may have replaced it. It gives the reason of a rule. A change of an architecture choice needs a new record, and the change that adds the record updates the rules of the documents in the same pull request.

## A feature page

The shape is that of [`templates/FEATURE-TEMPLATE.md`](templates/FEATURE-TEMPLATE.md), and [`features/camera.md`](features/camera.md) is an example.

- Head: the title `# <Feature>`, one or two sentences, then the lines `- State:`, `- Modules:`, `- Requirements:` and `- Decision records (the reasons, opened by number):`, before the first section. The state is `Available`, `Specified` or `In progress: <what is missing>`; the generator reads the first three lines. A feature page has no `Status:` line.
- Sections, in this order: "What it does", "Rules", "API", "Files and formats", "Lifecycle and threads", "Platforms", "Editor impact", "Tests", "Not done". One with nothing to say is left out, but "Editor impact" (ADR-0330 decision 9). A page of a showcase game adds the sections its rules need.
- A rule is in force when the code does it. On a page that is `Specified` or `In progress`, the rules of what is not built are the contract of the coming batches, and "Not done" names them.
- No "Out of scope" (what is still true of it goes to "Not done"), "Envisaged APIs", "Batches", "State" nor "Acceptance criteria" section: the plan and the acceptance results of a batch are in its prompt ([`templates/BATCH-PROMPT-TEMPLATE.md`](templates/BATCH-PROMPT-TEMPLATE.md)).

## Rewriting a page to the present state

- **No rule in force is lost.** The sources of a page are its present sections, its log entries (the last entry on a point wins) and the records it cites. Verify each rule you keep against the code: the type, the constant, the message, the generated signatures, the test that proves it. A statement you cannot find in the code is not copied: list it in the report.
- **Present tense, no history.** No date, no batch number, no "since", "now", "no longer", "was", "used to" or "renamed from", no name of a removed type or call. A reader must not learn what the engine used to do.
- **Records as numbers.** A rule may end with `(ADR-NNNN)` as its reason. No sentence tells what a record decided at the time, nor which record replaced which.
- **Shorter, never at the cost of a rule.** A page whose log is most of it usually loses about half or more. A page of a showcase game keeps what the game is, what it proves of the engine and its rules.
- **Never touch** a decision record, a generated region or a Java file. A page is neither renamed nor deleted: the records link to it.

## Java Javadoc

Every public class, interface, enum, record, constructor and method must have useful Javadoc. The build runs doclint `all` on public and protected members and fails on any warning (REQ-CORE-003, ADR-0032). Add the relevant tags:
- `@param` for every parameter;
- `@return` for every returned value;
- `@throws` for contractual exceptions;
- `@since` for APIs introduced in a version, the public fixtures and contract suites of the test JARs included (ADR-0155);
- `@deprecated` with alternative and removal timeline where relevant;
- `@see` for related contracts.

Each package must have a `package-info.java` describing its responsibility and its place in the module breakdown. Public APIs of a module that has no Javadoc, or whose tags are incomplete, fail the documentation check (REQ-CORE-003).

Javadoc must state units, coordinates, allowed null values, side effects, resource ownership/closing, thread constraints and default values where they apply.

Do not copy the method name as documentation. Describe the observable behavior.

## Traceability

Requirements use stable `REQ-*` identifiers. Decisions use `ADR-NNNN`. Open questions use `OQ-NNN`. A feature page names the requirements it covers and the records that explain it. [`traceability.md`](traceability.md) must be kept in sync.

## Automated check

The check covers Markdown under `docs/`, the root README, AGENTS and CLAUDE files, the showcase instructions and each Markdown file one directory below `.agents/skills/` or `.claude/skills/`; a skill needs a `SKILL.md` named after its folder for both tools. Link new entry points from the [agent workflow](agent-workflow.md). Only pages under `docs/` require a status line.

`python3 -I scripts/check-docs.py` (also run by the `docs-check` workflow) verifies: relative links and their anchors, orphan files, undefined or duplicate `REQ-*`/`OQ-*`/`ADR-*`, consistency between `requirements.md` and `traceability.md`, the `Status:` line of each document, that every feature page is linked from `engine-features.md`, and that every generated region equals what its sources give (below). In a feature page it refuses a missing or wrong head, an unknown key of the `batch-status` block, a section of a log or of a plan of batches, a missing or empty "Editor impact", a date outside code, and a question that is not open. In any document of `docs/` but the decision records and `batch-history.md` it refuses a closed question. In `open-questions.md` it refuses a question marked resolved, a row of a question outside the last table, and an open question without its section or its file. It must pass before any documentation change is merged.

## Generated documents

The tables that every batch adds to are generated by `python3 -I scripts/generate-docs.py` from sources a batch edits without touching a shared line ([ADR-0218](decisions/0218-generated-shared-documents-reserved-ids-and-parallel-batches.md)). A generated region sits between `<!-- generated:begin <name> ... -->` and `<!-- generated:end <name> -->`; it is never edited by hand, and `check-docs.py` fails while it differs from its sources.

| Generated region | Source |
|---|---|
| table of the pages (state, modules, requirements) and list of what remains of [`features/README.md`](features/README.md) | the head of each feature page, and its `batch-status` block: `order`, its place in the table, and `next-rank`, the rank the owner gives to a page with work left |
| state table and summary of [`engine-features.md`](engine-features.md) | the `area-state` line under each area heading |
| decision lists and supersession map of [`decisions/README.md`](decisions/README.md) | one file per decision, [`decisions/index/NNNN.txt`](decisions/index/README.md), and the `Status` line of each ADR |
| "Open now" table of [`open-questions.md`](open-questions.md) | one file per open question, [`open-questions/OQ-NNN.txt`](open-questions/README.md) |
| index by task of [`api-index.md`](api-index.md) | one file per module part, [`api-index/NNN-<part>.txt`](api-index/README.md) |
| matrix of [`traceability.md`](traceability.md) | one file per requirement area, [`traceability/NNN-<AREA>.txt`](traceability/README.md), with addenda for the rows many batches extend |

The agent pack [`agent-pack/`](agent-pack/SKILL.md) is generated by the same command, as whole files ([ADR-0405](decisions/0405-agent-pack-for-game-repositories.md)): the tasks and notes of the API index, the guide, the modules and the public signatures of the sources, reshaped for an agent of a game repository, which copies the folder at its pinned engine revision. Only its `SKILL.md` is written by hand. A change of a public signature makes it stale, and `check-docs.py` fails until it is regenerated; its generated files carry `merge=lionengine-pack`.

A source line is written as it appears in the generated document, links relative to that document. The documents with generated regions carry the merge driver `merge=lionengine-docs` in `.gitattributes`; `python3 -I scripts/update-branch.py` merges `main` into a branch with it and regenerates the regions.

## Changing the documentation consistently

Discuss a change with only the directly relevant files, summarize it in a [decision packet](templates/DECISION-PACKET-TEMPLATE.md), then have an agent with access to the whole repository propagate it and run the check. The full step-by-step flows (existing feature, new module) are in [`change-process.md`](change-process.md).

## The end of a task

A change writes each fact once, in the document that owns it, as a rule in the present tense: the rules, the state and the "Not done" section of its feature page, the bullet of its area in [`engine-features.md`](engine-features.md) when what a game can do changes, its rows in `api-index/` and `traceability/`. It adds no dated entry and no line that says a batch was done: the pull request says it. `roadmap.md`, `agent-workflow.md`, `contracts.md`, `interfaces.md` and `testing.md` change only when a rule, a phase, a seam or a measured value they own changes. A question that is closed leaves `open-questions.md` with its file; the `resolution:` line of the index file of its decision keeps its number findable.

## Mandatory updates

Any change to a public contract must update:
1. the Javadoc;
2. the contract tests;
3. the rules of its feature page;
4. the relevant examples, the API index entry and the agent pack (`generate-docs.py`);
5. the architecture documentation if a seam, a responsibility or a dependency changes;
6. the traceability matrix, through its sources.

## Language and status headers

Documentation is written in English, whatever the language of the request that triggered the change ([`AGENTS.md`](../AGENTS.md), section 0). Every document under `docs/` starts with a `Status:` line using the vocabulary of the root `README.md`, but a feature page, whose head has a `State:` line.
