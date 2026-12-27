# Template: single-session orchestration run

**Status: VALIDATED — the prompt of a run where one orchestrator session runs several batches as local subagents and opens one pull request ([ADR-0309](../decisions/0309-single-session-orchestration-with-local-subagents.md), [`../agent-workflow.md`](../agent-workflow.md), "Single-session orchestration").**

Copy the blocks, fill the angle brackets, delete the empty lines. The per-batch block follows [`BATCH-PROMPT-TEMPLATE.md`](BATCH-PROMPT-TEMPLATE.md) (same fields, same rules for the declared set and the reserved IDs); this file only adds the mode line, the shared header and the final pass. The owner can paste a header and one batch block into any session (manual mode); the orchestrator then only automates the chaining.

When starting from a description, the lead fills these blocks after [clarifying the brief](../agent-workflow.md#starting-from-a-brief). Preserve any review milestones. Honor the user's delegation and model instructions when assigning batches. Use the same blocks as a checklist when working alone.

## 1. Mode line (first line of the run)

```text
Mode: <sequential | parallel (max <N>)>
```

`sequential` is the default. Choose `parallel` from the daily token budget; it needs disjoint declared sets and reserved IDs, checked with `python3 -I scripts/dispatch-check.py <prompt files>`, and one git worktree per subagent.

## 2. Shared header (put it at the top of every subagent prompt)

```text
You work unattended in <repository folder> on branch <branch assigned by the lead>, started from origin/main. Send decisions and blockers to the lead and continue independent work. Earlier batches of this run may already have committed on this branch; build on them.
AGENTS.md is binding (read it only if it is not in your context). Skim docs/game-development-guide.md, then read only the code you need; for an engine module also .claude/skills/engine-batch/SKILL.md. For a showcase game also read lionengine-showcase/AGENTS.md and follow AGENTS.md section 8: every player-visible text goes to the strings files in the six languages with placeholders, only font characters; ShowcaseStringsTest must pass.
Rules: smallest change that fixes each item; existing code style (b3dgs checkstyle, -Xlint:all -Werror, complete Javadoc); unit tests for each deterministic change (headless); never skip or disable a test, never use a skip flag in the final run. Avoid new Sonar issues (more than 50 methods per class, cognitive complexity over 15, nesting over 3, more than 25 assertions per test, float arithmetic). Everything written into the repository is in English.
Build: export JAVA_HOME=<folder of a JDK 21 or later>; mvn -B -pl <module>[,<module>...] -am verify (add every engine module you touch to -pl). For fast iteration you may add -o (offline) and -Dtest=... -Dsurefire.failIfNoSpecifiedTests=false; the final run of the batch is the full command and must end in BUILD SUCCESS before you commit. Documents: python3 -I scripts/generate-docs.py, then python3 -I scripts/check-docs.py; never edit a generated region. Documents state the present (docs/documentation.md): update the rule of the feature page, add no dated entry and no list of batches; open a decision record only by its number, for a reason.
Android: if you change the menu of a game or move a menu row, also update the hard-coded tap coordinates of android/showcase/src/androidTest/java/com/b3dgs/lionengine/showcase/android/ShowcaseActivityTest.java (it cannot run here; compute the new coordinates from the widget bounds).
For a visual change to a showcase game, look at it before the report: build, then scripts/screenshot-game.sh <game> <out.png> [steps] (docs/testing.md, "Looking at a game"), read the images and say in the report what they show; a gap if the screen cannot show it.
If a decision is missing, report the gap to the lead and pause that item until settled under AGENTS.md section 3. Use only approved APIs. Report any remaining gap.
Make one signed Conventional Commit in English at the end. Include the items, relevant Refs: footer and session attribution. Do not push.
Final report (short): per item done / partial / gap (with the reason), assumptions, files changed, the commands run with their result, the commit hash. The lead logs usage from the completion notice when available and marks unknown counts explicitly.
```

## 3. Batch block (one per batch)

```text
Model: <available model or inherited>. Effort: <supported level or default> (<one reason>, docs/agent-workflow.md "Cloud model routing").
Depends on: <batch of this run | nothing>.

Files you may edit (declared set; sources only, never a generated region):
• <folders, files, or file#section>

Reserved IDs: ADR-<NNNN> to ADR-<NNNN>; OQ-<NNN> to OQ-<NNN> | none.

Task:
• <item 1, with the files and documents to read>
• <item 2>

Tests:
• <the tests specific to the batch>

Acceptance (checked before the report):
• <observable result: a test name, a measured value, a check that prints OK>
```

## 4. Final pass of the orchestrator (checklist)

- [ ] Every batch reported; each gap routed to a later batch, each disagreement between documents to a documentation batch; the branch pushed after each batch as a backup (no pull request yet).
- [ ] `git fetch --prune`; the branch is not behind `origin/main` (`python3 -I scripts/update-branch.py` if it is).
- [ ] `python3 -I scripts/check-modules.py`, `check-api-index.py`, `check-provenance.py`, `check-docs.py` and `check-website.py` report OK; `python3 -I scripts/generate-docs.py` was run if documents changed.
- [ ] `python3 -I scripts/check-sonar.py`, which runs `mvn -B verify` in full, ends its build in BUILD SUCCESS and reports nothing new, or a Sonar fix batch ran and the checks above were repeated. Without a token: `mvn -B verify`, no skip flag, ends in BUILD SUCCESS.
- [ ] One pull request against `main`; its description holds a report per batch and the token log (batch, model, tokens; total).
- [ ] CI watched until green, a failure fixed on the same branch; the pull request is merged by the workflows ([Codex notes](../agent-workflow.md#codex-pull-requests)) and the `build` run of `main` for the merge commit is green.
