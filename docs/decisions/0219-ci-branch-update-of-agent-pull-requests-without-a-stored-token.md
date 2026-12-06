# ADR-0219 — CI branch update of agent pull requests without a stored token

- Status: ACCEPTED
- Date: 2026-12-06
- Decision makers: project owner (2026-12-06: "1", the option without any token, after the agent explained that the GitHub App of Claude cannot lend its token to a workflow); the workflow details by the agent
- Related requirements: `REQ-DOC-002`, `REQ-AGENT-002`
- Open questions resolved: `OQ-221` point 2 answered again (B instead of A)
- Supersedes / superseded by: amends [ADR-0218](0218-generated-shared-documents-reserved-ids-and-parallel-batches.md) decision 6, step 2 (the GitHub App token); the rest of ADR-0218 is unchanged

## Context

[ADR-0218](0218-generated-shared-documents-reserved-ids-and-parallel-batches.md) decision 6 lets an agent update a conflicting pull request with `python3 -I scripts/update-branch.py`, and plans a step 2: a workflow that runs the script on every conflicting agent pull request, so that no session is woken for a conflict that is only in generated regions. A push made with the workflow token starts no workflow (GitHub rule), so the pushed merge commit would get no `build.yml` run and the auto-merge would never see it. The owner first chose a GitHub App token kept as a repository secret (`OQ-221`, 2A). Creating and keeping such an App is work the owner does not want; the GitHub App of Claude already installed on the repository cannot serve: a workflow uses an App token only with the App's private key, which belongs to its publisher, and `anthropics/claude-code-action` uses it only inside a Claude session.

## Decision

1. **No stored token.** The workflow `update-agent-branches.yml` pushes the merge commit with the workflow token, then starts `build.yml` on the branch by `workflow_dispatch` (the one event the workflow token may start, already used after each merge by `merge-agent-pr.yml`), with the new input `pull_request`, the number of the pull request.
2. **When.** It runs after each merge into `rewrite/v11`: dispatched by `merge-agent-pr.yml` (a merge made with the workflow token starts no push event), on a push to `rewrite/v11` (a merge by hand), and by hand. It lists the open agent pull requests (branches `packet/*`, `claude/*`, `ccr-*`, authors of the allow-list, not drafts, from this repository) that GitHub reports in conflict (`mergeable` false); a pull request that is only behind is left as it is.
3. **The update.** A read-only job with no stored credentials checks out the head of each such pull request and runs `scripts/update-branch.py` of that branch. On exit code 0 it hands the merge commit to the next job as a git bundle. On exit code 2 (a real conflict) or 1 (a source or a check to fix after the merge), nothing is pushed: the next job posts one comment on the pull request, once per head commit, with the report, for its agent.
4. **The push.** A job with write permissions that runs no code of the pull request (no checkout: git on the bundle and the GitHub API) checks that the pull request is still open with the same head, and that the commit is a merge of exactly two parents, that head and a commit of `rewrite/v11`; it then pushes it without force (GitHub refuses it if the branch moved) and starts `build.yml` on the branch with `pull_request` set.
5. **The dispatched build.** It runs every job but the benchmark; Sonar analyses it as that pull request (`sonar.pullrequest.key`, `.branch`, `.base`), as on its `pull_request` event. Its `merge` job calls `merge-agent-pr.yml` with the number: a new `resolve` job reads the pull request and checks the rules the callers check on the event (same repository, author of the allow-list, agent branch, not a draft, open, base `rewrite/v11`) and that its head is the commit built, then the merge proceeds as before. A pull request of documentation only gets this full build too, the dispatched build having no path filter.

## Options considered

### Workflow token and a dispatched build (chosen)

Nothing to create or renew; the dispatch already starts the build after each merge. Costs: `build.yml` and `merge-agent-pr.yml` learn a second way in (the input `pull_request`, the `resolve` job), and the pushes are made by `github-actions[bot]`.

### A GitHub App of the owner, its key as a repository secret (`OQ-221` 2A)

A dedicated bot identity whose pushes start `build.yml` with no change to it. Rejected by the owner: an App to create, install and keep, and a private key to store.

### A fine-grained personal access token as a secret

One secret, but the pushes appear as the owner's and the token expires. Not chosen.

### No CI step: the agent runs the script

Kept as the fallback: a session still runs `update-branch.py` when it sees a conflict before the workflow does, and resolves by hand what the workflow reports.

## Consequences

- Positive: a conflict that lies only in generated regions is merged, built and auto-merged with no session woken; a real conflict reaches the agent as one comment with the files to resolve.
- Costs and constraints: an updated pull request gets a full build (desktop, Android and Sonar) on the dispatch; the code of the pull request runs only in a read-only job, and the write job pushes only a merge of the unchanged head with a commit of `rewrite/v11`, to that pull request's own branch, whose content then goes through the same build and merge gate as any push.
- Unchanged: the merge rules (`merge-agent-pr.yml` still squash-merges only, without running code of the pull request), the allow-lists (to keep the same in `build.yml`, `auto-merge-agent-prs.yml` and `update-agent-branches.yml`), and `scripts/update-branch.py`.

## Validation

`actionlint` (with `shellcheck`) passes on the three workflows. The steps were run outside GitHub on a local copy of the repository: a pull request whose only conflict lay in a generated region was merged with exit code 0, handed over as a bundle and pushed as a merge of its head and the base, with the build dispatched; a head that moved meanwhile, a commit that is not a merge of the head with the base and a malformed commit id were not pushed; a conflict in a Java file gave exit code 2 and one comment, not repeated on the next run; the `resolve` job accepted the eligible pull request and refused a moved head, an author outside the allow-list, a branch outside the agent prefixes, a draft and a malformed number. The first real run on GitHub is the next agent pull request left in conflict by a merge.
