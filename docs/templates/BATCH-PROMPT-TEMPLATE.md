# Template: next-batch prompt

**Status: VALIDATED — the format of the prompt that ends every batch report (AGENTS.md section 7). The standing rules (branch, merge, pre-push sequence, Sonar pitfalls, documents to update, token economy) are in `.claude/skills/engine-batch/SKILL.md`; the prompt never repeats them.**

Copy the block, fill the angle brackets, delete the empty lines. Keep it short: every line costs tokens at each read.

```text
Model: <Haiku | Sonnet | Opus>. Effort: <low | medium | high | xhigh | max> (<one reason>, docs/agent-workflow.md "Cloud model routing").

Implement <feature> batch <n> (<title>; <REQ-*>) of docs/features/<feature>.md and open a PR against rewrite/v11. Follow the engine-batch skill (.claude/skills/engine-batch/SKILL.md) for everything not stated here.

Context:
• <state of the earlier batches, with their ADR and PR numbers>
• <the types and modules the batch builds on, with their real names>
• <gaps left by earlier batches that this batch closes>
• Rules to read first: <feature page sections>, <REQ-*>, <ADR-NNNN with decision numbers>.

Points to ask me first, in one round (each with the recommended option first):
• <point the documents leave open>

Scope:
• <what the batch delivers; what it explicitly leaves to later batches>
• New ADR: ADR-<NNNN>.

Tests:
• <the tests specific to this batch>

Docs beyond the skill's standard list:
• <only the documents specific to this batch>
```
