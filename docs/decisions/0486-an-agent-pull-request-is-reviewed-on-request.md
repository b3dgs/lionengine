# ADR-0486 — An agent pull request is merged on green checks and reviewed on request

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "Apply all recommended" of 2026-12-22 to the options of `OQ-280` to `OQ-322`: option A of the question below) and agent (the wording, listed under "Details chosen by the batch" and left to the review of the pull request)
- Related requirements: kept: `REQ-AGENT-004`
- Open questions resolved: `OQ-316` (option A)
- Supersedes / superseded by: none; no earlier record asks for the review of every pull request, and [ADR-0053](0053-local-agent-escalation-branch-hand-off-and-merge-gate.md) (the review of a `local/*` pull request) is unchanged

## Context

[`../agent-workflow.md`](../agent-workflow.md) and [`../change-process.md`](../change-process.md) asked that every pull request be reviewed by a person or by an independent agent, while the workflows merge an eligible agent pull request once its checks pass, with no review step. An agent that followed the first text waited for a review that never comes (`OQ-316`, section 7 of the documents review of 2026-12-22).

## Decision

1. **During the tuning phase an eligible agent pull request is merged on green checks**, as the section "Auto-merge during the tuning phase" of `change-process.md` describes. No agent holds it or waits for a review.
2. **It is reviewed on request**: when the owner asks, or when the prompt of the batch does, by a person or by an independent session that did not write it.
3. **The review before a phase is the integrated review** of `change-process.md`, made on `main` after a few merges or before a roadmap phase starts.
4. **A `local/*` pull request still needs its cloud review**, the label `cloud-reviewed` ([ADR-0053](0053-local-agent-escalation-branch-hand-off-and-merge-gate.md)).
5. **The documents say this; no workflow changes.**

## Details chosen by the batch

- Four sentences are rewritten, not two: the rule of `agent-workflow.md` and the last line of the definition of done, which the question names, and the role "Review" and step 9 of flow A of `change-process.md`, which said the same.
- The points a decision record leaves "to the review of the pull request" do not hold the merge: the owner checks them when he reads the pull request or `main`, and a new record changes what he refuses.

## Options considered

- **A review step in the merge workflows** (`OQ-316`, B). Not chosen: the owner, or a second agent for each batch, would hold every merge during the tuning phase.

## Consequences

- **Positive consequences:** the documents and the workflows say one thing, and an agent no longer waits.
- **Costs / constraints:** a defect that the checks do not see reaches `main` until the integrated review or the owner finds it; each merge is one squash commit, reverted alone.
- **Impact on modules and APIs:** none.
- **Impact on tests and documentation (including Android/DEX compatibility):** `agent-workflow.md`, `change-process.md`. Editor impact: none.

## Validation

The option is decided by the owner's answer of 2026-12-22; the wording awaits his review in the pull request. It holds while the tuning phase lasts: when the auto-merge is stopped ("To stop" in `change-process.md`), this record is replaced with it.
