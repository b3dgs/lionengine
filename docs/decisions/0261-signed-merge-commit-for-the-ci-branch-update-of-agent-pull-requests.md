# ADR-0261 — Signed merge commit for the CI branch update of agent pull requests

- Status: ACCEPTED
- Date: 2026-12-07
- Decision makers: project owner (2026-12-07: the request to make the automatic branch update leave the pull request mergeable under the signed-commit rule, choosing between a merge commit created through the GitHub API and a comment only, and to record the choice in an ADR); the choice and the workflow details by the agent
- Related requirements: none of its own (the CI process of [ADR-0218](0218-generated-shared-documents-reserved-ids-and-parallel-batches.md) and [ADR-0219](0219-ci-branch-update-of-agent-pull-requests-without-a-stored-token.md))
- Open questions resolved: none
- Supersedes / superseded by: amends [ADR-0219](0219-ci-branch-update-of-agent-pull-requests-without-a-stored-token.md) decision 4 (the push of the merge commit); the rest of ADR-0219 is unchanged

## Context

The ruleset of `rewrite/v11` has four rules: deletion, non-fast-forward, creation and required signatures. The notes of `merge-agent-pr.yml` and [`change-process.md`](../change-process.md) assumed that a squash merge is always allowed, GitHub signing the squash commit. It is not: GitHub refuses to merge a pull request that holds an unsigned commit. On pull request #1246 (branch `ccr-2b64b0b4-0fcbna`) the `merge / merge` job of `build.yml` failed at `gh pr merge --squash --match-head-commit` with "the base branch policy prohibits the merge"; its only unsigned commit was `df523e4ab`, the merge of `rewrite/v11` that `update-agent-branches.yml` had pushed (author and committer `github-actions[bot]`, GitHub verification `unsigned`). Every agent pull request merged until then (#1237, #1238, #1241, #1243, #1244) held signed commits only: the cloud sessions sign theirs.

The "push" job of [ADR-0219](0219-ci-branch-update-of-agent-pull-requests-without-a-stored-token.md) pushes with git the merge commit made by the "update" job. The runner has no signing key, so that commit is unsigned and blocks the merge it was meant to allow.

GitHub signs the commits it creates itself: those made in the web interface, and those created through the API by a GitHub App or a bot when the request gives no author, committer or signature of its own (GitHub documentation, "About commit signature verification", section "Signature verification for bots"). The workflow token is an installation token of the GitHub Actions app.

## Decision

1. **The merge commit is created through the Git data API.** The "push" job still receives the merge commit of the "update" job as a bundle and checks it as before (a merge of exactly two parents, the unchanged head of the pull request and a commit of `rewrite/v11`), but does not push it. With the workflow token it recreates it on GitHub:
   - each blob of the merge that is in neither parent (a merged text, a regenerated region) is sent (`POST /repos/{owner}/{repo}/git/blobs`), the others being already on GitHub;
   - the tree is created (`POST .../git/trees`) as the changes from the tree of the parent it differs least from (`base_tree`, files added, changed or deleted);
   - the commit is created (`POST .../git/commits`) with the message, the tree and the two parents of the merge commit, and no author, committer or signature, so GitHub signs it as `github-actions[bot]`.
2. **Same content, checked.** The job moves the branch only if each blob and the tree come back with the ids of the local merge commit, and the created commit holds that tree and those two parents and is reported `verified` by GitHub. The branch then holds exactly the merge that `update-branch.py` produced and checked, signed.
3. **The branch moves without force** (`PATCH .../git/refs/heads/{branch}`, `force` false): GitHub refuses the update if the branch moved meanwhile, and the job then pushes nothing, as before. The build of the branch is then started as in ADR-0219.
4. **Otherwise, a comment.** If the created commit is not verified, or GitHub refuses the update of an unmoved branch (for example a merge that brings a change of a workflow file, which the workflow token may not be allowed to write), nothing is pushed: the job posts one comment on the pull request, once per head commit, as for a real conflict, and fails so that the run shows it. The agent of the pull request then runs `python3 -I scripts/update-branch.py` and pushes from its session, which signs its commits.
5. **Every commit of an agent branch is signed.** A pull request that holds an unsigned commit cannot be merged into `rewrite/v11`, squash or not. The notes of `merge-agent-pr.yml` and `auto-merge-agent-prs.yml`, and [`change-process.md`](../change-process.md), say so; an unsigned commit already pushed is rewritten signed (or replaced by a signed one) by its author.

## Options considered

### A commit created through the Git data API (chosen)

GitHub signs it, so the update stays automatic with no stored key or token. The content is the one the "update" job produced, recreated object by object and checked by id; the job still runs no code of the pull request. Costs: one request per new blob, plus the tree, the commit and the reference (a handful per update, far below the 1,000 requests per hour per repository of the workflow token); the branch shows a commit of `github-actions[bot]`.

### Stop pushing: only comment, the agent session updates

Simple and certain to sign (the sessions sign their commits), but every conflict, even one that lies only in generated regions, wakes the session of the pull request: the work that step 2 of [ADR-0218](0218-generated-shared-documents-reserved-ids-and-parallel-batches.md) decision 6 moved to CI comes back to the agents. Kept as the fallback (decision 4).

### GitHub's own branch update (`PUT /repos/{owner}/{repo}/pulls/{n}/update-branch`)

GitHub merges and signs, but the endpoint refuses a pull request in conflict, which is the only kind this workflow updates, and it cannot run the merge driver and the regeneration of `update-branch.py`. Not applicable.

### A signing key stored as a secret

`claude-packet.yml` already signs with an SSH key of the owner's account (`SSH_SIGNING_KEY`). Reusing it would put the owner's key in one more job, next to content produced by the code of a pull request, and the merge commits would be attributed to the owner's account. Rejected for the same reason as the stored tokens of ADR-0219.

## Consequences

- Positive: a pull request updated by the workflow holds signed commits only and squash-merges automatically, as before; a conflict that lies only in generated regions still wakes no session.
- Costs and constraints: the "push" job is longer (it rebuilds the tree through the API); only regular files, executables and symbolic links are recreated (a submodule, which the repository does not have, stops the job with an error and nothing pushed); an update GitHub refuses becomes a comment for the agent instead of a failed push.
- Unchanged: the "find" and "update" jobs, `scripts/update-branch.py`, the dispatched build and the merge rules of [ADR-0219](0219-ci-branch-update-of-agent-pull-requests-without-a-stored-token.md), the allow-lists.

## Validation

Requested by the owner on 2026-12-07; the choice was left to the agent. `actionlint` (with `shellcheck`) passes on the workflows. The "push" step, taken from the workflow file, was run outside GitHub against a stub of the API backed by a local bare repository: a merge with a regenerated text, a changed file whose path holds spaces, a deleted file, a new executable and a mode change was recreated with the tree id of the local merge, with either parent as the base tree, and only the blobs of neither parent were sent; a commit reported unsigned, a branch moved meanwhile and a refused update left the branch unchanged, the first and the last with one comment.

On GitHub, a temporary workflow of the branch of this decision (run 47921707121, removed before its pull request) ran `update-branch.py` of the branch, which merged `rewrite/v11` (#1247) and regenerated `docs/decisions/README.md`, then the "push" step taken from `update-agent-branches.yml` with the workflow token; only the reads of the pull request, the comments and the build dispatch were answered by a wrapper, there being no pull request yet. The commit it created, `8c267b5` (parents the head of the branch and `b7e39c2` of `rewrite/v11`, the tree of the local merge), is reported by GitHub `verified` (reason `valid`, a PGP signature of GitHub), author `github-actions[bot]`, committer `GitHub`, and the branch moved to it. The pull request of this decision holds that commit between two commits of its session, so its automatic squash merge into `rewrite/v11` is the last check: a pull request updated this way is merged only if GitHub accepts that commit under the signed-commit rule.
