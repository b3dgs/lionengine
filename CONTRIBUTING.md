# Contributing

Version 11 of the engine is developed on the branch `rewrite/v11`: start every branch from it and open every pull request against it. Never target `master`, which holds the previous engine line.

Before a change:

1. Read [`AGENTS.md`](AGENTS.md): the rules of the repository, for people and for AI agents alike.
2. Discuss the change in an issue first when it adds a feature or changes a public contract ([`docs/change-process.md`](docs/change-process.md)); a missing engine capability met while writing a game is an engine change request (issue template).
3. Read [`docs/implementation-guide.md`](docs/implementation-guide.md) before writing Java: the quality gates every change must pass.

A pull request references the requirements (`REQ-*`) and decisions (`ADR-NNNN`) it implements, lists the commands run with their results, and updates the documents its change makes stale ([`AGENTS.md`](AGENTS.md) section 7).

Please follow the [code of conduct](CODE_OF_CONDUCT.md) in all your interactions with the project.
