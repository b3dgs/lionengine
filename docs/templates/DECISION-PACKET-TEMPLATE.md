# Decision packet: title

- Status: PROPOSED
- Date: YYYY-MM-DD
- Kind: new feature / change to an existing feature / architecture change / clarification of an open question

> Purpose: fill this in during a discussion (chat), with only the files that directly concern the topic. Once the content is clear, hand the packet to Claude Code to propagate the change across the whole repository and keep it consistent. The packet is a working note: it is not stored as a decision; the ADR, the requirements and the rules of the feature page derived from it are.

## 1. Summary

One or two sentences: what is added or changed, and why.

## 2. Files consulted during the discussion

List the documents that were provided (for example `contracts.md`, `requirements.md`, `open-questions.md`, `ADR-0001`). Anything not listed was not seen: Claude Code must check it.

## 3. Options and recommendation

| Option | Advantages | Drawbacks | Impact on modules / contracts |
|---|---|---|---|
| A | | | |
| B | | | |

Recommendation and reason:

Decision taken (to be filled by the owner): `A` / `B` / other — date:

## 4. Requirement changes

| Action | ID | Text | Priority | Status |
|---|---|---|---|---|
| add / modify / retire | `REQ-...` | | Must / Should / Could | PROPOSED |

## 5. Open questions

- Resolved by this packet: `OQ-...` (each removed from `docs/open-questions.md` with its file; its number stays in the `resolution:` line of the index file of the ADR)
- Created by this packet (with the phase that needs them): `OQ-...` (numbers of the range reserved for the batch that applies the packet, ADR-0218)

## 6. Architecture decision needed?

- [ ] Yes — proposed ADR title: `ADR-NNNN — ...` (a reserved number) (module boundary, public contract, lifecycle strategy or inter-layer dependency changes require one; see `AGENTS.md`).
- [ ] No — reason:

## 7. Checks specific to this engine

- Units involved (meters, seconds, m/s, m/s²):
- Android/DEX impact (Java APIs, dependencies, desugaring; see `docs/android-compatibility.md`):
- Frontend or platform types leaking into the core? (must be no):
- Effect on the game loop invariant (extrapolated state never reused as simulation input):
- Tests expected (unit / contract / integration / platform):
- Example and API-index entry needed (REQ-DOC-001, REQ-DOC-002):

## 8. Files expected to change

Check those that apply; Claude Code must confirm the list before writing.

- [ ] `docs/requirements.md`
- [ ] `docs/traceability/` (the sources of `docs/traceability.md`)
- [ ] `docs/open-questions.md` and `docs/open-questions/` (the "Open now" table)
- [ ] `docs/architecture/modules.md`
- [ ] `docs/architecture/contracts.md`
- [ ] `docs/architecture/overview.md`
- [ ] `docs/decisions/` (new ADR and its index file `index/NNNN.txt`)
- [ ] `docs/glossary.md`
- [ ] `docs/roadmap.md`
- [ ] `docs/testing.md`
- [ ] `docs/api-index/` (the sources of `docs/api-index.md`) and `docs/game-development-guide.md`
- [ ] `docs/engine-features.md` (what a game can do, the `area-state` line of the area)
- [ ] feature page (`docs/features/<feature>.md`, a new one from `docs/templates/FEATURE-TEMPLATE.md`): the rules, the state, "Not done"

## 9. Instruction for Claude Code

Copy the following, with this packet attached or pasted:

> Read `AGENTS.md` and this decision packet. In plan mode, list every file that must change to apply it consistently (feature page, requirements, traceability, open questions, engine features summary, modules, contracts, ADR and its index file, glossary, roadmap, tests, API index), editing the sources of the generated documents, never a generated region. Wait for my approval. Then apply it, without turning any proposal into a decision that the packet does not state as taken, stating each decision taken as a rule in the present tense in the documents it changes, and run `python3 -I scripts/generate-docs.py` then `python3 -I scripts/check-docs.py`. Report the files changed, the checks run and any point left `TO BE DEFINED`.
