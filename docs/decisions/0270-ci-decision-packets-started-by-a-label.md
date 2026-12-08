# ADR-0270 — CI: decision packets started by a label, not by a comment

- Status: ACCEPTED
- Date: 2026-12-08
- Decision makers: project owner (finding C11 of the review, answered on 2026-12-08: "For C11, do the cleaner way")
- Related requirements: none
- Open questions resolved: none
- Supersedes / superseded by: none (the comment trigger of `claude-packet.yml` was set by the workflow and `change-process.md`, not by an ADR)

## Context

`.github/workflows/claude-packet.yml` applies a decision packet written as an issue: the owner commented `@claude plan`, then `@claude apply` with the decisions. It started on the `issue_comment` event, which GitHub cannot filter before the workflow starts (no filter on the author, the text, or an issue against a pull request), so every comment of the repository, the Sonar bot's on each pull request included, started a run that its condition then skipped: 111 of 600 runs in the review (`REVIEW_REPORT.md`, finding C11). They cost nothing but hid the real runs.

## Decision

1. **A label starts the workflow.** `claude-packet.yml` starts on the `issues` event of type `labeled`, which fires only when a label is added to an issue, never for a pull request. The label `claude-plan` runs the plan (nothing modified), the label `claude-apply` applies the packet; any other label is skipped. The allow-lists stay: the login that adds the label and the author of the issue.
2. **The decisions come from a comment.** Before adding `claude-apply` the owner comments the decisions (`1B 2A 3ok`, the same format); the workflow reads the latest comment of an allowed login on the issue and gives it to the prompt in place of the comment that started the run. A packet whose "Taken" column is already filled needs no comment.
3. **The label is removed at the end of the run**, whatever its result, so that adding it again starts a new run.

## Options considered

- A label (chosen): one more tap on a phone, and a run only for a real request.
- The comment trigger as before (a skipped run for every comment of the repository).
- A manual run (`workflow_dispatch`) with the issue number as input: no stray run, but harder from the phone than a label.

## Consequences

- Positive consequences: the workflow runs only for a request; the list of its runs shows the real ones.
- Costs / constraints: the two labels `claude-plan` and `claude-apply` must exist in the repository; the decisions are read from the latest comment of an allowed login, so a later comment of the owner on the issue replaces them; the project instructions of the claude.ai project (copied from `templates/PROJECT-INSTRUCTIONS.md`) must be updated by the owner.
- Impact on modules and APIs: none.
- Impact on tests and documentation (including Android/DEX compatibility): `.github/workflows/claude-packet.yml`, the issue template `decision-packet.md`, `change-process.md`, `templates/PROJECT-INSTRUCTIONS.md`, `templates/DECISION-PACKET-COMPACT.md`. No Android impact.

## Validation

Owner decision of 2026-12-08, in the session that reviewed the findings of `REVIEW_REPORT.md`.
