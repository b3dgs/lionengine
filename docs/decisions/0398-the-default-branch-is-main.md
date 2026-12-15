# ADR-0398 — The default branch is `main`

- Status: ACCEPTED
- Date: 2026-12-15
- Decision makers: project owner (asked for the move on 2026-12-11, chose on 2026-12-12 to remove `master` and to update the earlier ADRs as an editorial fix, started it on 2026-12-15), agent for the changes to the files
- Related requirements: none
- Open questions resolved: none
- Supersedes / superseded by: none; the branch name `rewrite/v11` in the earlier ADRs is replaced by `main` as an editorial fix

## Context

Version 11 was developed on the branch `rewrite/v11`, the default branch of the repository, beside `master`, which held the previous engine line. Every document, workflow and script named `rewrite/v11`, and the rules warned agents never to target `master`, since a squash merge of a v11 branch into it replaces its whole tree. The previous engine line is kept by the tag `v10.0.0`, so `master` holds nothing more. `main` is the usual name of a default branch, and the one the owner adopts for this repository. SonarCloud treated `master` as its main branch and `rewrite/v11` as a short-lived branch, for which it serves no badge.

## Decision

1. The default branch is `main`: the owner renames `rewrite/v11` to `main` on GitHub, which keeps its history, its rules and its pull requests.
2. The branch `master` is deleted. The previous engine line is the tag `v10.0.0`.
3. Every document, workflow, script and website page names `main` where it named `rewrite/v11`, the earlier ADRs included, as an editorial fix; the rules that warned against `master` are removed.
4. The owner renames the main branch of the SonarCloud project from `master` to `main`, and lets the environment `github-pages` deploy from `main`. The README badges of SonarCloud then name no branch.

## Options considered

- Keep `rewrite/v11`: no change, but a name of the rewrite period that every new contributor and agent must learn, and badges that SonarCloud does not serve.
- Keep `master` beside `main`: nothing to keep, since the tag holds the previous line, and a branch that a merge may still target by mistake.
- Leave the earlier ADRs as they are: faithful to their text, but they would name a branch that no longer exists.

## Consequences

- A local clone renames its branch: `git branch -m rewrite/v11 main`, `git fetch origin`, `git branch -u origin/main main`.
- Between the rename and the merge of the pull request that applies decision 3, the workflows still name `rewrite/v11` and do not run on `main`: the two are done together.
- A session or a scheduled task whose instructions name `rewrite/v11` is updated by the owner.
