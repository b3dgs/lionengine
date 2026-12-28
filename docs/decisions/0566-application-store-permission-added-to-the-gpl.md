# ADR-0566 — An application store permission added to the GPL

- Status: ACCEPTED
- Date: 2026-12-28
- Decision makers: project owner (keep the GPL and add an App Store permission); agent, for the text of the permission, approved by the owner
- Related requirements: `REQ-DOC-007`, `REQ-PLATFORM-008`
- Open questions resolved: none
- Supersedes / superseded by: none

## Context

The engine is under GPL-3.0-or-later, whose section 10 forbids further restrictions. Apple limits the license of every application to a non-transferable one within its usage rules, also when the developer brings a license of their own. The Free Software Foundation holds that such terms conflict with the GPL, and applications were removed after the complaint of a copyright holder. A game of another author could therefore not go on the App Store safely.

## Decision

1. The license stays GPL-3.0-or-later. An additional permission under section 7 of version 3 allows conveying the engine and the works based on it through an application store, when their source stays public: [`LICENSE-EXCEPTION.md`](../../LICENSE-EXCEPTION.md).
2. The permission names application stores in general, not Apple alone.
3. A contribution is licensed under the GPL with this permission ([`CONTRIBUTING.md`](../../CONTRIBUTING.md)).
4. Third-party code keeps its own license: hqx, JOrbis, sc68, AdPlug and libADLMIDI are outside the permission.
5. The headers of the source files do not change: `README.md` and `LICENSE-EXCEPTION.md` state the permission.

## Options considered

- The GPL with a permission (chosen): games stay open source, and a wider license stays possible.
- MPL-2.0: closed games on every platform; only changes of the engine files are shared.
- The GPL with a second license granted on request: contracts, and an agreement signed by every contributor.
- LGPL-3.0: one binary on iOS, so each author has to let a user relink the game.
- MIT or Apache-2.0: no sharing at all.
- No change: a game of another author reaches an iPhone through the web front-end only.

## Consequences

- Positive consequences: a game that publishes its source can go on the App Store as far as the engine's own code is concerned.
- Costs / constraints: the permission cannot be withdrawn from a published version; anyone may remove it from their copy.
- Impact on modules and APIs: none. The rules of hqx in `render-api` remain to be taken out of iOS applications.
- Impact on tests and documentation (including Android/DEX compatibility): `README.md`, `CONTRIBUTING.md`, `features/ios-frontend.md`.

## Validation

Approved by the project owner on 2026-12-28: the choice of the GPL with a permission, then the text of the permission as written.
