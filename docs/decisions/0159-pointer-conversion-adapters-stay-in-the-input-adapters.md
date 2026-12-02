# ADR-0159 — The pointer conversion adapters stay in the input adapter modules

- Status: ACCEPTED
- Date: 2026-12-02
- Decision makers: project owner (answer of 2026-12-02: leave the three adapters)
- Related requirements: `REQ-IN-004`, `REQ-CORE-005`
- Open questions resolved: none
- Supersedes / superseded by: supersedes decision 5 of [ADR-0154](0154-shared-platform-support-types-in-platform-api.md) (the pointer conversion moved to `input-api` in a second batch); the rest of ADR-0154 is unchanged

## Context

ADR-0154 gathered the code repeated by the three platforms in `platform-api` and announced, in its decision 5, that the pointer conversion (`AwtPointer` of `input-awt`, `GlfwPointer` of `input-glfw`, `AndroidPointer` of `input-android`, three identical classes) would move to `input-api` in a second batch, written as batch 8 of [`features/input.md`](../features/input.md).

Reading the classes for that batch showed two things:

- each class is an adapter of three one-line methods: it implements `PointerConversion` of `input-api` by calling `Platform.getPresentationGeometry()` of `platform-api`. The conversion itself already exists once, in `PresentationGeometry`;
- `input-api` and `platform-api` do not depend on each other ([`architecture/modules.md`](../architecture/modules.md)). One shared class needs a dependency between them, in one direction or the other: `input-api` on `platform-api` (the plan of ADR-0154), or `platform-api` on `input-api` (the class placed in `platform-api`, the owner's first choice, which the interface it implements makes impossible without that dependency).

## Decision

1. **The three adapters stay where they are**, one in each input adapter module, which already depends on both `input-api` and `platform-api`: gluing the two contracts is the role of an adapter module.
2. **No dependency is added between `input-api` and `platform-api`.**
3. **Batch 8 of `features/input.md` is dropped.** A fourth input adapter writes the same three-method class.

## Options considered

- Leave the adapters (chosen): about 45 lines kept in three copies, which hold no logic of their own; the module graph unchanged.
- One class in `input-api`, which then depends on `platform-api`: the copies removed, at the price of a permanent dependency between two contract modules, for every game and platform, to share three delegations.
- One class in `platform-api`: needs `platform-api` to depend on `input-api`, the same cost in the other direction.

## Consequences

- Positive consequences: the contract modules stay independent of each other; nothing to migrate.
- Costs / constraints: a change of `PointerConversion` is made in three adapters, as for any interface the adapters implement.
- Impact on modules and APIs: none.
- Impact on tests and documentation (including Android/DEX compatibility): `features/input.md` and `features/README.md` (batch 8 dropped), `architecture/interfaces.md` (the GLFW adapter named with the two others).

## Validation

Owner decision of 2026-12-02. No code changes; `InputDeviceContract` already covers the three adapters.
