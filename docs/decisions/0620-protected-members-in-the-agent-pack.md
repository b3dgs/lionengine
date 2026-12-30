# ADR-0620 — Protected members in the agent pack

- Status: ACCEPTED
- Date: 2026-12-30
- Decision makers: project owner (asked for it if it is worth it, on 2026-12-30), agent for the details below
- Related requirements: `REQ-DOC-002`, `REQ-DOC-005`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part decision 2 of [ADR-0405](0405-agent-pack-for-game-repositories.md) (the content of `api/<module>.txt`); the rest of ADR-0405 is kept

## Context

The files `api/<module>.txt` of the agent pack list the public members of the public types. A game also extends a few classes of the engine: `GameActivity`, `GameApplication` and `CustomWidget`, and an adapter of a platform or of a sound output extends `AbstractPlatform`, `AdapterDevice` or `MixedBackend`. What such a class gives to override or to call is protected, so it was missing, while the rule of the pack is that a member not in it does not exist.

## Decision

1. `api/<module>.txt` also lists the protected constructors, methods, fields and nested types of a public class that is neither final nor sealed, with the word `protected` in front.
2. Package-private and private members stay out, and so do the protected members of a final or sealed class, which a game cannot use.

## Options considered

- **Send the agent to the source of the class.** It works, at the cost of a file read from an engine checkout for each such class.
- **Repeat the signatures in the notes of the tasks.** Written by hand, they would drift from the code.

## Consequences

- Positive: the pack is enough to write a widget, an activity or an adapter.
- Costs / constraints: about 2 KB more in a pack of 840 KB, in six files. A change of a protected signature regenerates the pack.
- Impact on modules and APIs: none. No Java code changes.
- Impact on tests and documentation: `AgentPackTest` of `scripts/test-ci.py`; `SKILL.md` of the pack. Android/DEX: not concerned.

## Validation

`AgentPackTest` reads a class with members of each visibility, and `scripts/check-docs.py` checks the generated files.
