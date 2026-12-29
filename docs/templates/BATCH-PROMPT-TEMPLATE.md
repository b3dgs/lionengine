# Template: next-batch prompt

**Status: VALIDATED — the format of the prompt that ends every batch report (AGENTS.md section 7). The standing rules (branch, merge, pre-push sequence, Sonar pitfalls, documents to update, token economy) are in `.claude/skills/engine-batch/SKILL.md`; the prompt never repeats them.**

Copy the block, fill the angle brackets, delete the empty lines. Keep it short: every line costs tokens at each read. "Files to read" is exact (paths, and sections for a long document) and complete: the session reads those and the skill, not the documentation at large; write `none beyond the skill` rather than leaving a vague list. "Depends on" names the batches or pull requests that must be merged first, or `nothing`. "Files you may edit" and "Reserved IDs" follow [`../agent-workflow.md`](../agent-workflow.md), "Running batches in parallel" ([ADR-0218](../decisions/0218-generated-shared-documents-reserved-ids-and-parallel-batches.md)): the set lists sources only (folders, files, or `file#section` of a shared document), never a generated region or a generated file of the agent pack; the IDs are given by whoever dispatches the batch, above the high-water mark that `python3 -I scripts/dispatch-check.py` prints, or `none`. When one batch runs at a time, reserve the numbers that follow the last one merged or reserved.

```text
Model: <available model or inherited>. Effort: <supported level or default> (<one reason>, docs/agent-workflow.md "Cloud model routing").

Implement <title of the batch> (<REQ-*>) of docs/features/<feature>.md and open a PR against main. Follow AGENTS.md (read it only if it is not in your context) and the engine-batch skill (.claude/skills/engine-batch/SKILL.md).

Depends on: <batch or pull request that must be merged first | nothing>.

Files you may edit (declared set, docs/agent-workflow.md "Running batches in parallel"; sources only):
• lionengine-<module>/**, <package folder of lionengine-examples>
• docs/features/<feature>.md (its rules, state, tests and "Not done")
• docs/api-index/<NNN-part>.txt, docs/traceability/<NNN-AREA>.txt
• docs/engine-features.md#<area anchor>, <other shared document>#<section anchor>
• docs/decisions/<NNNN>-*.md, docs/decisions/index/<NNNN>.txt, docs/open-questions/OQ-<NNN>.txt

Reserved IDs: ADR-<NNNN> to ADR-<NNNN>; OQ-<NNN> to OQ-<NNN> | none.

Build tier: <fast, the one of an agent pull request | full: add the label full-build to the pull request (<the platform-related reason: timing, memory, file paths, natives, a JVM option, a fix of the gate>)> (AGENTS.md section 6).

Files to read (exact; nothing else up front):
• docs/features/<feature>.md: <sections>
• docs/decisions/<NNNN-title>.md: <decision numbers; only when the batch needs the reason of a rule>
• <module>/src/main/java/<path of the closest classes>, <path of their tests>
• <one example to copy>, <the pitfalls file of the skill, if the batch touches Android or OpenGL/window code>

Context:
• <what is built and what is not, as the rules and the "Not done" section of the feature page say>
• <the types and modules the batch builds on, with their real names>
• <entries of "Not done" or open questions that this batch closes>

Points to ask me first, in one round (each with the recommended option first):
• <point the documents leave open>

Scope:
• <what the batch delivers; what it explicitly leaves to later batches>
• New ADR: <ADR-<NNNN>, the first reserved number | none: no contract, lifecycle, boundary nor dependency changes>.

Tests:
• <the tests specific to this batch>

Acceptance (checked before the report):
• <observable result 1: a test name, a measured value, a check that prints OK>
• <observable result 2>

Docs beyond the skill's standard list:
• <only the documents specific to this batch>
```
