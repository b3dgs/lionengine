# ADR-0500 — The thread rule of the engine holds for its shared modules

- Status: ACCEPTED
- Date: 2026-12-23
- Decision makers: owner (answer "REQ-RT-001: shared modules only; keep lights and extension tools out" of 2026-12-23) and agent (the wording of the row)
- Related requirements: changed: `REQ-RT-001`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

`REQ-RT-001` said that the engine starts no thread by itself but the decoder of the streamed sounds. Read for the whole engine, the code contradicts it: a platform provides the workers, an audio backend starts its mixing thread, the SDL input adapter starts its gamepad thread. `docs/conventions.md` already states the rule for the shared modules only, and gives the frontends the threads their Javadoc documents (ADR-0155). The owner was asked which reading is meant.

The same list of rows had left two capabilities without a requirement ([ADR-0498](0498-the-requirements-follow-the-tested-code-where-they-disagreed.md)): a light named by a level, and tools, panels and commands contributed by an editor extension. Neither exists in the code.

## Decision

1. **`REQ-RT-001` states the rule for the shared modules.** A shared module starts no thread by itself but the decoder of the streamed sounds, while one plays (ADR-0473). A platform, an audio backend and an input adapter start only the threads their Javadoc documents, and these never touch the state of the game (ADR-0155). The code does not change. The row keeps its identifier, its priority and its status.
2. **`docs/architecture/overview.md` says the same**, in the sentence that repeated the former wording.
3. **Lights in a level and the tools, panels and commands of an editor extension stay out of the requirements.** The rows stay as ADR-0498 wrote them; no batch is planned for them.

## Consequences

- The requirement, the conventions, the contracts and the overview state one rule.
- A frontend that starts a thread documents it in its Javadoc, as before.
- A game that needs a light in a level, or an editor tool of its own, raises an engine change request.
