# ADR-0360 — The rule of a field of an inspector is a public API of `edit`, used by the in-game editor

- Status: ACCEPTED
- Date: 2026-12-11
- Decision makers: project owner, 2026-12-11 (owner decision on [`../features/desktop-editor.md`](../features/desktop-editor.md): decision 4, option A, every recommended option of the page), on the names and details proposed by batch 2 of that page
- Related requirements: `REQ-EDIT-007`; keeps `REQ-EDIT-004`; prepares `REQ-EDIT-012`
- Open questions resolved: none
- Supersedes / superseded by: amends [ADR-0354](0354-in-game-editor-selection-inspector-and-controls.md) decision 13 only as far as the rule of a field moves to `edit` (the types it lists stay package-private in `edit-live`); keeps ADR-0354 decisions 9 to 11 and [ADR-0356](0356-in-game-editor-lists-of-groups-as-pages.md) decision 4 unchanged

## Context

The in-game inspector of `edit-live` reads the value of a row and posts the operation of its change through the package-private `MemberPath` ([ADR-0354](0354-in-game-editor-selection-inspector-and-controls.md) decision 10, the nested parameters of [`../features/in-game-editor.md`](../features/in-game-editor.md), [ADR-0356](0356-in-game-editor-lists-of-groups-as-pages.md) decision 4). The desktop editor of phase E3 has an inspector of its own in `editor` ([`../features/desktop-editor.md`](../features/desktop-editor.md), "Inspectors generated from the schemas"), which must post the same operations for the same gesture, so that a journal of one editor applies like a journal of the other. The page decided (decision 4, option A) one rule in `edit`, the shared headless module both editors already depend on, rather than a copy checked against a table (B) or the classes of `edit-live` made public (C, tied to `ui`).

## Decision

1. **The type.** `com.b3dgs.lionengine.edit.FieldPath` (public, final, immutable): the place of one value in a document, from the object of the file or of a trait down through members and items, each level with the parameter of the schema that describes it. `new FieldPath(String prefix, Parameter<?> parameter)` is a member of the object at the escaped pointer `prefix` (`""` for the root of the file, `/traits/<escaped registry id>` for a trait); `member(Parameter<?>)` goes into a group (`OBJECT`), `item(int)` into a range (`0` its minimum, `1` its maximum) or a list, `element(int)` into an element of a list of groups, its rows named from its members.
2. **What it gives.** `getName()` (the names of the levels joined by `.`: `speed.min`, `size.start.max`, `gravity.1`, `factor.y` below an element), `getPointer()`, `getParameter()`, `getDefault()` (the default of the member, or the item of the default of its range or list); `read(JsonObject)` the value written in the document, a range written as one number giving it for both items, `null` when not written (allocates nothing); `write(JsonObject, Object)` the operation of a new value, the rule of ADR-0354 decision 10 and ADR-0356 decision 4 unchanged: a `replace` of the pointer when the value is written, otherwise the `add` of the first level not written holding the levels below (a group with the one member, a range or a list of fixed count of the new item and the other items at their defaults, an element missing at the end of its list with the one member), a range written as one number replaced by the array of its two items; `change(JsonObject, Object)` the `OperationGroup` of that one operation, labeled by `getName()`.
3. **Reals.** `FieldPath.round(BigDecimal value, BigDecimal step)` rounds half up to the decimals of the step (`0.30000000000000004` with a step of `0.1` gives `0.3`, a whole step keeps no decimal). The step itself stays the inspector's choice: the in-game stepper steps by `0.1` without a declared step (ADR-0354 decision 9), the desktop spinner by `0.01` (decision 6 of the page); `write` writes the value as given. `escape(String)` (a token of RFC 6901) and `isNumber(Parameter.Type)` are public too, the rows of a page being built from them.
4. **Refusals.** `member` on a value that is not a group, `item` on one that is neither a range nor a list and `element` on one that is not a list throw `IllegalStateException`; a negative index, or an index above `1` in a range, throws `IllegalArgumentException`. The in-game editor never reaches them.
5. **The in-game editor on it.** `edit-live` keeps its package-private `MemberPath` as the row of a page over a `FieldPath` (`getField()`), `ParameterWidget.change` returns the group of `FieldPath.change` and rounds a stepper's real with `FieldPath.round`, and `Inspector` posts that group. Its behavior, names, pointers, operations and labels are unchanged, and its tests pass unchanged.

## Options considered

### A: the rule a public API of `edit`, used by `edit-live` (chosen)

The page's decision 4. One rule for both inspectors; `edit` is shared, at the Java 21 level and on Android, and both editors depend on it already.

### B: a copy in the desktop model, both checked against one table of cases

Rejected by the page: two copies drift, and the table would have to list every case of both.

### C: the package-private classes of `edit-live` made public

Rejected by the page: `ParameterWidget` and `PageBuilder` are tied to `ui`, which the desktop editor never uses.

## Consequences

- **Positive consequences:** the desktop inspector of batch 3 posts the same groups as the in-game inspector for the same gesture; a later rule change is made once.
- **Costs / constraints:** a public type of `edit` with a compatibility promise from 11.0.0; the rule is depended on by both editors.
- **Impact on modules and APIs:** `edit` gains `FieldPath`; no new dependency (`core` only: `Parameter`, `JsonObject`, `JsonValue`, `JsonWriter`, `JsonReader`); `edit-live` moved onto it with no public change.
- **Impact on tests and documentation (including Android/DEX compatibility):** `FieldPathTest` of `edit` (the table of the rule: member, group member, range item, fixed list item, member of an element of a list of groups, written and absent; the names, reads, refusals and the rounding); the tests of `edit-live` unchanged (`MemberPathTest`, `InspectorTest`, `NestedRowsTest`, `GroupListTest`, `PageBuilderTest` among them); the api-index row of `edit`; the traceability of `REQ-EDIT-007`. Android/DEX: shared code at the Java 21 level, `BigDecimal` and `RoundingMode` (API 1) and `List.of` (verified on API 26, ADR-0044) only, linted and dexed by the Android verification job.

## Validation

Accepted by the owner on 2026-12-11 (decision 4 of the desktop editor page decided with option A, every proposed choice of the run validated): the name `FieldPath`, the public `round`, `escape` and `isNumber`, the refusals of decision 4 and `MemberPath` kept as the row over the rule are the details of batch 2, listed in its report and reversible by a superseding ADR.
