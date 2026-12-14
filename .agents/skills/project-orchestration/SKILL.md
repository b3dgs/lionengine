---
name: project-orchestration
description: Turn a plain-language LionEngine request into a scoped plan, resolve decisions with the owner and coordinate related batches in one session.
---

# Plan and deliver a large request

1. Read [AGENTS.md](../../../AGENTS.md) and [the orchestration rules](../../../docs/agent-workflow.md#single-session-orchestration). Use the owner's words as the brief. If they ask for a plan or discussion, stop before editing.
2. Summarize the outcome, exclusions, constraints and observable acceptance criteria. Match them to existing contracts, requirements and examples. Separate what the owner specified from what the repository already decides and what remains a proposal.
3. Group consequential questions into one round, with a recommendation and its trade-off for each. Use the [change process](../../../docs/change-process.md) for missing contracts. Leave decisions requiring approval with the owner.
4. For approved work, fill the [run template](../../../docs/templates/ORCHESTRATION-RUN-TEMPLATE.md) yourself. Order batches by dependency. Give each a testable result, files to read and edit, reserved IDs, tests and a clear stopping point. Keep the first milestone small enough to run and review.
5. Follow [model routing](../../../docs/agent-workflow.md#cloud-model-routing) and the user's delegation instructions. Run sequentially by default. When delegation is unavailable or unrequested, perform the steps directly. Inspect each diff and test result before starting dependent work.
6. Reconcile shared documents, rerun integration checks, and report completed, blocked and untested items separately. For a handover, record the branch, commits, remaining decisions and next batch in the existing batch report. Only publish a branch or PR when authorized.
