# ADR-0470 — The public types of a module are read from the generated signatures

- Status: ACCEPTED
- Date: 2026-12-22
- Decision makers: owner (the review request of 2026-12-22, which leaves each change to this run) and agent (the decisions below), reviewed in the pull request
- Related requirements: kept: `REQ-DOC-001`, `REQ-DOC-002`, `REQ-CORE-003`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0049](0049-interface-catalog-and-contract-skeleton.md) decision 1 (the catalog no longer lists the public types of each module; it keeps the seams); completes [ADR-0405](0405-agent-pack-for-game-repositories.md) (the generated signatures become the one list of the public types) and [ADR-0218](0218-generated-shared-documents-reserved-ids-and-parallel-batches.md) (a list that many batches extend is generated)

## Context

Section 3 of [`../architecture/interfaces.md`](../architecture/interfaces.md) listed by hand the public types of each module ([ADR-0049](0049-interface-catalog-and-contract-skeleton.md) decision 1). The review of 2026-12-22 compared it with the sources: 130 public types were missing, among them every type of the batches of the last weeks, some listed types no longer existed, and nothing checked the list. Since [ADR-0405](0405-agent-pack-for-game-repositories.md), `scripts/generate-docs.py` writes the public signatures of every module into [`../agent-pack/api/`](../agent-pack/SKILL.md) from the sources, and `scripts/check-docs.py` fails while one is stale: the same fact was kept twice, once by a script and once by hand, and the hand-kept copy was the wrong one. The same review found three other places where a count or a list was repeated by hand and had drifted (the number of modules, of showcase games and of decision records).

## Decision

1. **One list of the public types, generated.** The public types and signatures of a module are read in its file of [`../agent-pack/api/`](../agent-pack/SKILL.md), generated from the sources. Section 3 of the catalog keeps one row per module: its root package, the link to that file, the notes no signature can tell (for example "`TextureHandle` is an `int`, no wrapper type", or which types are for the authors of a platform) and its feature pages. A batch no longer adds its types to that section.
2. **The seams stay written by hand.** Section 2 of the catalog, the contracts that cross a module boundary with who defines, implements and uses each, cannot be generated and is still updated by every batch that adds or changes a seam ([ADR-0049](0049-interface-catalog-and-contract-skeleton.md) decision 1, unchanged for that part).
3. **A count or a list the repository can give is not repeated in prose.** A document that needs the number of modules, games, decision records or requirement rows links to the generated place that gives it, or leaves the number out; the review removed the stale ones it found. Where a number is the subject of a sentence (a measured time, a limit), it stays with its date.
4. **The generator ignores test-only dependencies.** `scripts/generate-agent-pack.py` lists the dependencies of an Android module without its test-only ones, so that the pack states what a game gets.

## Options considered

- Generated signatures as the one list (chosen): nothing to keep by hand, checked at every build of the documents.
- Keep the list and add a check that compares it with the sources (rejected): two places for one fact, and every batch pays an edit that carries no information.
- Generate section 3 into the catalog itself (rejected): it would repeat about 1,500 names that the pack already holds, in a document people read for its seams.

## Consequences

- Positive consequences: the list of the public types cannot be stale; a batch has one document less to edit; the catalog reads as what it is used for, the seams.
- Costs / constraints: the reason a type exists is no longer beside its name in the catalog; it is in its Javadoc, which the generated file quotes by its first sentence, and in its feature page.
- Impact on modules and APIs: none.
- Impact on tests and documentation (including Android/DEX compatibility): `architecture/interfaces.md` section 3 rewritten; `scripts/generate-agent-pack.py`; the stale counts of `README.md`, `AGENTS.md`, `roadmap.md` and the status documents corrected by the same review ([`../../REVIEW_REPORT_2026-12-22.md`](../../REVIEW_REPORT_2026-12-22.md), section 4, "Documents").

## Validation

Decided under the review request of the owner of 2026-12-22 and reviewed in its pull request. This record was written after the owner accepted the thirteen records of the review ([ADR-0457](0457-provider-modules-merged-into-resources.md) to [ADR-0469](0469-unsaved-work-protected-in-the-workspace-and-the-agent-server.md)) in the session, so his answer does not name it: it is accepted under the same request, as [ADR-0451](0451-logical-frame-size-switched-between-scenes.md) was, and the report of the review lists it among the decisions to check.
