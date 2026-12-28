# Contributing

Version 11 of the engine is developed on the branch `main`: start every branch from it and open every pull request against it. The previous engine line is the tag `v10.0.0`.

Before a change:

1. Read [`AGENTS.md`](AGENTS.md): the rules of the repository, for people and for AI agents alike.
2. Discuss the change in an issue first when it adds a feature or changes a public contract ([`docs/change-process.md`](docs/change-process.md)); a missing engine capability met while writing a game is an engine change request (issue template).
3. Read [`docs/implementation-guide.md`](docs/implementation-guide.md) before writing Java: the quality gates every change must pass.

A pull request references the requirements (`REQ-*`) and decisions (`ADR-NNNN`) it implements, lists the commands run with their results, and updates the documents its change makes stale ([`AGENTS.md`](AGENTS.md) section 7).

## License of a contribution

By submitting a contribution, you state that you have the right to submit it, and you license it under the GNU General Public License, version 3 or later ([`LICENSE`](LICENSE)), with the application store permission of [`LICENSE-EXCEPTION.md`](LICENSE-EXCEPTION.md). You keep your copyright. Name any third-party code or asset in the pull request: it is recorded in [`docs/dependencies.md`](docs/dependencies.md) or in its provenance file, and the permission does not cover it.

Please follow the [code of conduct](CODE_OF_CONDUCT.md) in all your interactions with the project.
