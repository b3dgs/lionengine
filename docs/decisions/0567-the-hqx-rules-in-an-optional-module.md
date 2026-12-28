# ADR-0567 — The rules of hqx in an optional module

- Status: ACCEPTED
- Date: 2026-12-28
- Decision makers: project owner (an optional module, with the public API change it needs); agent, for its name and the registration
- Related requirements: `REQ-FILTER-001`, `REQ-FILTER-004`, `REQ-PLATFORM-008`
- Open questions resolved: none
- Supersedes / superseded by: supersedes in part [ADR-0168](0168-hqx-license-record-and-hq3x.md) and [ADR-0169](0169-hqx-scalers-on-cpu-and-gpu.md), for the module that holds the rules and for their presence in every renderer

## Context

The rules of `HQ2X` and `HQ3X` are ported from hqx, under LGPL-2.1-or-later. They were in `render-api`, so in every game. The application store permission of [ADR-0566](0566-application-store-permission-added-to-the-gpl.md) cannot cover them, since they belong to other authors: a game on the Apple App Store carried code whose license conflicts with the terms of the store, even without using these filters.

## Decision

1. The ported rules and their reference data move to a shared, optional module, `render-hqx`, whose class `HqxTable` implements the interface `HqxRules` of `render-api`.
2. The algorithm (`Hqx`) and the shaders, written by the project, stay in `render-api` and `render-opengl`. They read the rules given to them: `new Hqx(scale, rules)`.
3. A game registers the rules on its renderer: `RenderBackend.registerHqx(HqxRules)`. Before, `isSupported` answers `false` for `HQ2X` and `HQ3X`, and a request falls back to bilinear, which is reported as for any missing filter.
4. The identifiers `OutputFilter.HQ2X` and `HQ3X` and their fallbacks do not change, so a saved setting stays valid.

## Options considered

- An explicit registration (chosen): it works alike on the JVM, Android, iOS and the web, and the code shrinkers keep what is used.
- `ServiceLoader`: nothing to call, but it depends on the metadata each packaging tool keeps.
- `HQ2X` and `HQ3X` as custom filters of the module: other identifiers, and the enlargement could not follow the presentation scale, since the passes of a custom filter have fixed scales.
- The filters removed: games on the other platforms use them.

## Consequences

- Positive consequences: an application without the module holds no code of hqx.
- Costs / constraints: a game that offers these filters adds the module and one call; without it, its menu no longer finds them supported.
- Impact on modules and APIs: new module `render-hqx`; `HqxRules` public, `Hqx(int)` replaced by `Hqx(int, HqxRules)`, `RenderBackend.registerHqx` and `FilterRegistry.addHqx` and `isStandardReady` added.
- Impact on tests and documentation (including Android/DEX compatibility): the reference tests move with the rules; the tests of the renderers use fake rules, and the parity tests the real ones. The module uses the same Java features as before on Android.

## Validation

Approved by the project owner on 2026-12-28: the move to an optional module, with its change of the public API.
