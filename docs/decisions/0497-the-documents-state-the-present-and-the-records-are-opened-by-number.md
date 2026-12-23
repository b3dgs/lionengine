# ADR-0497 — The documents state the present, and the records are opened by number

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (request of 2026-12-23: "Wouldn't be a good idea to shrink all outdated documents, trace of all previous choices and batches? The idea is to reduce agent reading complexity by defining the current state as present state, without the need of keeping all history. Choose best.") and agent (the model chosen and its details, left to the review of the pull request)
- Related requirements: none changed
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0218](0218-generated-shared-documents-reserved-ids-and-parallel-batches.md): in decision 1 the regions `batch-status`, `next-batch` and `resolution-log`, in decision 2 the "State" section of a feature page, the keys of its `batch-status` block and the tables made from them. The order of the documents in a disagreement and the reading of the decisions before a task are stated by no record, only by `AGENTS.md` sections 1 and 3 and [`../documentation.md`](../documentation.md): their text is replaced

## Context

An agent reads before it works, and most of what it reads is the past. Measured on `main` on the day of this decision: `docs/decisions` holds 5.1 MB in 474 records; `docs/features` 2.4 MB in 72 pages and their index, most of each page a dated log of batches where a later entry corrects an earlier one; `docs/open-questions.md` 299 KB, nearly all of it closed questions; `docs/requirements.md` opens with its validation history. To know one rule, an agent reads several entries and works out which one still holds.

The records cannot go: the Java sources cite them 9,962 times in 3,410 files (427 different records), as `ADR-NNNN`.

## Decision

1. **Three kinds of documents.**
   - **Present-state documents** say what is true now, in the present tense, with no date, no batch number and no account of how it came to be. They are the rules in force: `how-the-engine-works.md`, `engine-features.md`, the feature pages, `architecture/`, `requirements.md`, `conventions.md`, `implementation-guide.md`, `testing.md`, `android-compatibility.md`, `dependencies.md`, `game-development-guide.md`, the questions that are open, and the generated API index, traceability and agent pack.
   - **Decision records**, `decisions/NNNN-*.md`, keep their place and their number and are never edited. A record is opened by its number, from a reference, when the reason of a rule is needed. A new decision still gets its record and its index file. The generated lists of [`README.md`](README.md) and their "Superseded in part by" notes are the lookup.
   - **History** is not kept in the documents: dated logs of batches, closed questions, lists of batches done, validation histories, accounts of what a document said before. Git and the merged pull requests keep it. The two review reports at the root stay as they are, read only when asked.
2. **What an agent reads before a task**: `AGENTS.md`, `how-the-engine-works.md`, the area in `engine-features.md`, the feature page of the task, the documents its task names, and the open questions. Not the decision records.
3. **When documents disagree.** A present-state document that disagrees with another one, or with the code and its tests, is a defect to fix. The code tells what is in force, with the test that proves it; without such a test, the code may be the one that is wrong, so the disagreement is reported. A requirement of `requirements.md` is a contract of the owner: when tested code contradicts a requirement, neither is corrected silently, the disagreement is reported and the owner says which one is wrong. Where no code answers, the order is: requirement, feature page, `contracts.md` and `interfaces.md`, then the overviews. A record never wins over a present-state document: it gives the reason of a rule, and a rule its record does not explain is a question for the owner. This replaces the order "ADR, then requirement, then feature page, then `contracts.md`".
4. **A decision is applied when it is written.** The change that records a decision updates the rules of the present-state documents it changes. Without that, nobody would read it.
5. **One shape for a feature page**, that of [`../templates/FEATURE-TEMPLATE.md`](../templates/FEATURE-TEMPLATE.md): the state, the modules, the requirements and the records at its head, then what it does, its rules, its API, its files, its lifecycle, its platforms, its editor impact, its tests and what is not done. No plan of batches, no log, no acceptance boxes: the plan of a batch is its prompt.
6. **The end of a task updates the rules** of the feature page, its state and what is not done. It adds no dated entry.
7. **The generated tables hold the present.** `features/README.md` gives per page its state, its modules and its requirements, then what remains on the pages that are not *Available*. The resolution log of `open-questions.md` is no longer generated. The `resolution:` lines stay in the index files, new ones included: a closed question is found there by its number.
8. **The checks refuse the way back**: `scripts/check-docs.py` refuses in a feature page the sections of a log or of a plan, a date, a closed question and a missing "Editor impact".

## Details chosen by the batch

- The `batch-status` block of a page keeps `order`, and `next-rank` when the owner ranks what remains. The state, the modules and the requirements are read from the head of the page, so that each is written once.
- The pages are rewritten one after the other. `docs/features/.present-state-pending` names those not rewritten yet, which the checks read by the former rules. It is deleted with its last name.
- The `Status:` line of a feature page becomes its `State:` line. The other documents keep `Status:`.
- The `OQ-*` numbers of the frozen documents (the records, `batch-history.md`) are no longer checked: they stay, and the section of a closed question goes.
- Three rows of the supersession map (ADR-0038 over ADR-0024 and ADR-0031, ADR-0103 over ADR-0039) come from the prose of [`README.md`](README.md), which held them and is shortened.
- `batch-history.md` stays, frozen, because ADR-0218 links to it; no present-state document does.

## Options considered

- **Delete the decision records.** Rejected: ten thousand references of the code would lead nowhere, and the reasons would be lost.
- **Merge the records into a few digests by area.** Rejected: 5 MB to rewrite by hand, with the same dangling numbers.
- **An `archive/` folder for the history.** Rejected: every search would still find it, and nobody would keep it in step.
- **Keep the logs and add a summary above each.** Rejected: two texts of the same rule, one of them out of date.

## Consequences

- **Positive consequences:** one place and one tense per rule; the page of a feature is short enough to be read whole (the first one rewritten loses 44 % of its size).
- **Costs / constraints:** a reason is one more step away, behind its number. A present-state document can be wrong, and nothing but the code and its tests tells. A rule lost in a rewriting is found again only in git.
- **Impact on modules and APIs:** none.
- **Impact on tests and documentation (including Android/DEX compatibility):** `documentation.md`, the feature template, the batch and run templates, `agent-workflow.md`, `change-process.md`, `implementation-guide.md`, the engine-batch skill, `features/README.md`, the generator, the check and their tests in `scripts/test-ci.py`; `features/camera.md` rewritten first, as the example to follow. `AGENTS.md`, the other pages and the other documents follow. No Android impact. Editor impact: none; the section becomes mandatory on each page ([ADR-0330](0330-engine-editor-scope-and-organization.md) decision 9).

## Validation

The direction is the owner's request of 2026-12-23, who left the choice of the model to the agent ("Choose best"). The model and its details await his review in the pull request.
