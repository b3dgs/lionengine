# ADR-0309 — Single-session orchestration with local subagents

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: the owner (request of 2026-12-10: document the process of the night run of 2026-12-09 and of the second round of 2026-12-10, to reuse it)
- Related requirements: none
- Open questions resolved: none; opened: none
- Supersedes / superseded by: none; complements [ADR-0218](0218-generated-shared-documents-reserved-ids-and-parallel-batches.md), which it keeps as the rule for parallel batches

## Context

The night run of 2026-12-09 and its second round of 2026-12-10 handled a list of owner requests in one unattended session. One orchestrator session split the list into batches and ran each as a local subagent, on the smallest model that fits, one after the other, on one branch, with one pull request at the end (#1313 for the night run). Child cloud sessions had been tried first and rejected: their replies wait on a permission prompt, and nobody is there to answer it.

The one-batch-per-pull-request flow costs, for each batch, a full CI run, an `update-branch.py` merge of the generated documents when another pull request lands first, a pre-push run (`mvn -B verify`, structural checks, `check-sonar.py`) and a CI watch. For a list of small related requests that cost exceeds the work.

## Decision

1. **One orchestrator, one branch, one pull request.** One orchestrator session owns one branch (`claude/...`, or as the session is told) and one final pull request against `rewrite/v11`. It splits the request into batches and runs each as a local subagent, on the smallest model that fits the batch (the Cloud model routing table of [`agent-workflow.md`](../agent-workflow.md)), sequentially by default.
2. **Subagents commit, never push.** A subagent builds, commits once and returns a short report. The orchestrator reads each report, pushes the branch as a backup (no pull request yet; CI does not run on branch pushes), routes a gap to a later batch and an ADR conflict to a documentation batch.
3. **Final pass by the orchestrator.** `mvn -B verify`, the four structural checks, `python3 -I scripts/generate-docs.py` if documents changed, `python3 -I scripts/check-sonar.py` and a Sonar fix batch if it reports issues, then one pull request and its CI watch; a CI failure is fixed on the same branch.
4. **Mode line.** The run starts with `Mode: sequential` or `Mode: parallel (max N)`, chosen by the owner from the daily token budget. In parallel mode the subagents run in separate git worktrees (subagent isolation `worktree`), only when their declared file sets are disjoint and their IDs reserved, checked with `python3 -I scripts/dispatch-check.py` as ADR-0218 requires. The orchestrator merges their commits into the branch one at a time, in a fixed order, and re-runs the module build after each merge.
5. **Manual mode.** The prompt blocks of the run template ([`templates/ORCHESTRATION-RUN-TEMPLATE.md`](../templates/ORCHESTRATION-RUN-TEMPLATE.md)) can be pasted by the owner into any session; the orchestrator only automates the chaining.
6. **Token log.** The orchestrator records the token count of each subagent, taken from its completion notice, and puts the per-batch list and the total in the pull request description, to compare with the one-pull-request-per-batch flow.
7. **Scope.** This complements the one-batch-per-pull-request flow and the local agents; it does not replace them. A batch that touches a module boundary or needs an owner decision still follows [`AGENTS.md`](../../AGENTS.md) sections 3 and 9.

## Options considered

### Option A: one pull request per batch

Each batch is reviewed alone and is easy to revert. One CI run, one update-branch merge and one pre-push run per batch; the generated documents conflict between the pull requests.

### Option B: child cloud sessions, one per batch

Parallel by nature. Rejected: a child session that needs a permission answer waits for it with nobody there, so the orchestrator never gets its report.

### Option C: one session, local subagents (chosen)

One CI run, no churn on the generated documents, no per-pull-request pre-push and watch cost. One larger pull request to review.

## Consequences

- Positive consequences: one CI run instead of one per batch; no `update-branch.py` churn between pull requests; the cost of the pre-push sequence and of the watch is paid once.
- Costs / constraints: one larger pull request to review, mitigated by one commit per batch and one report per batch in the pull request description; a failing batch blocks the pull request until it is fixed or removed from the branch.
- Impact on modules and APIs: none.
- Impact on tests and documentation: [`agent-workflow.md`](../agent-workflow.md) gains the section "Single-session orchestration"; the template [`ORCHESTRATION-RUN-TEMPLATE.md`](../templates/ORCHESTRATION-RUN-TEMPLATE.md) is added and listed in `README.md`. No Android/DEX impact.

## Validation

Accepted by the owner on 2026-12-10.
