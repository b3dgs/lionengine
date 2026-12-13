---
name: engine-development
description: Implement or repair LionEngine v11 engine modules, compiled examples and their tests under the existing Java and Android contracts.
---

# Engine development

Read [AGENTS.md](../../../AGENTS.md). Use the [shared engine batch checklist](../../../.claude/skills/engine-batch/SKILL.md) as a document even if the host cannot load Claude skills. Follow the active environment's JDK and network setup.

- Trace the requested behavior to its feature page, requirements, ADRs, module boundaries and closest test. For a defect, reproduce it and add a regression case. For a new contract, follow the approval rules before writing it.
- Run the module and its dependencies with `mvn -B -pl lionengine-<module> -am verify`. Check the compiled example and API index when a public API changes. Apply the checklist's platform notes only to affected backends.
- Review the diff against the declared files and run the [pre-push checks](../../../docs/agent-workflow.md#rules-that-never-depend-on-the-agent) before delivery. Use the [showcase instructions](../../../lionengine-showcase/AGENTS.md) only for a task in their scope.
