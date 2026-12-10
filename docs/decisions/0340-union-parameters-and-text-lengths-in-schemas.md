# ADR-0340 — Union parameters and text lengths in schemas

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: project owner (decision of 2026-12-10: "include the union and min-length types in the run", so that the checks batches 6 and 7 of [`../features/parameter-schemas.md`](../features/parameter-schemas.md) kept in code for these two reasons move into the schemas); agent, for the design details, reviewed in the pull request and reversible by a superseding ADR
- Related requirements: `REQ-EDIT-002`, `REQ-DEF-002`
- Open questions resolved: none
- Supersedes / superseded by: amends [ADR-0331](0331-parameter-schemas-of-definition-factories.md) decision 2 (a new parameter type and a new constraint); the rest of ADR-0331, [ADR-0338](0338-map-parameters-and-alternatives-in-schemas.md) and [ADR-0339](0339-schema-constraints-counts-ranges-colors-and-cross-member-checks.md) stands

## Context

Batches 6 (`inventory`) and 7 (`inventory-ui`) of [`../features/parameter-schemas.md`](../features/parameter-schemas.md) migrated the item catalog and the panel layout, and kept in code what the schemas of [ADR-0331](0331-parameter-schemas-of-definition-factories.md), [ADR-0338](0338-map-parameters-and-alternatives-in-schemas.md) and [ADR-0339](0339-schema-constraints-counts-ranges-colors-and-cross-member-checks.md) cannot state:

- a value of one of several forms: the attribute values of an item are a number or a text, keyed by the attribute ids the catalog declares; the icon of an item is a resource key or an object (an image and a source rectangle). The first was declared as an object with no parameter, its entries read by name; the second with its key form only, the object form read through a schema the file schema does not reach;
- a text that must not be empty: the ids, names, labels, categories and image keys of the catalog, the ids and image keys of the panel, each checked after the read with an error of its own.

So an editor could not show these members, and the completeness suite (ADR-0331 decision 6) could not write their other form. The owner decided on 2026-12-10 to include both types in the run, before batch 8.

## Decision

1. **A union parameter.** A parameter may be a union: its value is of one of a small set of declared forms, each a parameter of another type with its own constraints, told apart by the JSON kind of the value: a number, a string, a boolean, an object or an array. For example "a number or a text" (the attribute values of an item) and "a resource key or an object of a schema" (the icon of an item).
   - Reading gives the value of the form present, as that form reads it and checks it (its range, its length, the members of its schema), and tells which form it is. The forms read as distinct Java types, so the value read tells its form.
   - A value of no declared form is refused at the value, naming the parameter, the message listing the JSON kinds of the forms (`Expected a number or a string, found a boolean`); a value of a form that its form refuses is refused as by the form, at the value, naming the parameter.
   - Two forms of the same JSON kind are refused at the declaration (an integer and a real number are both numbers; a list and a number or a range are both arrays; a map and an object are both objects); so are two forms read as the same Java type (a color, a string read as an `int`, and an integer), a form that is a union, and a registered object (ADR-0338), whose schema only a registry knows.
   - A union is a parameter like another: required, optional without default, or optional with a default of one of its forms other than an object; it may be the element of a list or the value of a map, so the attribute values of an item are a map keyed by text that skips `comment` (ADR-0339 decision 4), whose values are a number or a text, the keys being checked against the declared attributes by the reader (a check against the content of the file).
2. **A minimum and a maximum text length.** A text, a resource key or a registry id may declare a minimum length and a maximum length, in characters (Unicode code points); a value shorter or longer is refused at the value, naming the parameter, the message giving the bound and the length (`Shorter than the minimum length 1: 0`). A minimum of `1` states "not empty". Given before the declaration of a list or a map, the bounds apply to each element or entry value, refused at the element or at the value of the entry. A choice is not concerned (its values are listed), nor a color. The keys of a map get no length: no format of the run needs one (an attribute key must be a declared attribute, a check against the content of the file).
3. **Names in `core`** (proposed by the agent, reviewed in the pull request):
   - `Schema.union(name, forms...)` starts the declaration of a union, `ParameterBuilder.form()` ends the declaration of a form (a parameter of the name of the union, not added to the schema; the union has the description and the flags), the type `Parameter.Type.UNION`, `Parameter.getForms()` and `Parameter.formOf(value)` (the index of the form of a value read, `-1` for none);
   - `ParameterBuilder.minLength(int)` and `maxLength(int)`, `Parameter.getMinLength()` and `getMaxLength()`.
4. **Completeness suite** ([ADR-0331](0331-parameter-schemas-of-definition-factories.md) decision 6). Check 1 writes each form of a union in its own variant, like the alternatives of ADR-0338: variant `n` writes a value made from form `n` (the last form for a union of fewer), the default of a union being checked by check 3 only; the suite runs at least as many variants as the forms of a union. A text that declares a minimum length is written at that length (the characters of `text` repeated and cut), any text cut to its maximum length. Check 2 follows the value of a union through the form of its JSON kind, so a member read by name in the object form of a union, outside its schema, fails. Check 3 also checks that the length bounds of a text hold its default, and that the default of a union is of one of its forms and held by that form.

## Options considered

### A: a union of forms told apart by the JSON kind of the value, and length bounds on texts (chosen)

The formats keep their files ([ADR-0331](0331-parameter-schemas-of-definition-factories.md) decision 7) and an editor sees every form and every bound; the reader asks the value for its form instead of the raw JSON. Cost: a new type and two constraints in `core`, and a suite that writes one variant per form.

### B: keep these checks in code

No change to `core`. Rejected by the owner (decision of 2026-12-10): an editor cannot see a check kept in code, and the completeness suite cannot write the other form of a union.

### C (for decision 1): forms told apart by a discriminating member, such as `"kind": "area"`

A general tagged union. Rejected: it changes the definition files (the icon of an item is a bare string or an object), against ADR-0331 decision 7, and no format of the engine needs more than the JSON kind.

### D (for decision 1): a union read as a value object holding the index and the value

A new public value type. Rejected for now: the forms read as distinct Java types, so the value read and `formOf` tell the form with no allocation and no extra type; a value object can be added later if a union of two forms of the same Java type is ever needed.

### E (for decision 2): a non-empty flag instead of a minimum length

Simpler, but a maximum length (a short code, a registry namespace) would need another flag; a minimum and a maximum state both at the cost of two numbers.

## Consequences

- **Positive consequences:**
  - the item catalog reads its attribute values and its icon through their parameters, and its ids, names, labels, categories and image keys through their minimum length; the panel layout its ids and image keys; the auto-tiling rules of `tilemap` the name of a terrain (an empty name was a check kept in code beside the check of a name given twice); the hand checks of batches 6 and 7 for these two reasons are removed;
  - an editor shows the forms of a union and the length bounds of a text from the declaration.
- **Costs / constraints:**
  - a reader tells the form of a union by the Java type of the value read (`instanceof`) or by `formOf`;
  - the wording of the errors of an empty text and of a value of no form changes; the tests keep the file, line, column, JSON path and parameter (owner decision of 2026-12-10 on wording, batch 9 of the run).
- **Impact on modules and APIs:**
  - `core`: the names of decision 3; the checks of a value move from `Parameter` to a package-private helper, so that `Parameter` stays under the method count of the quality profile; `SchemaContract` writes and checks unions and lengths (test JAR);
  - `inventory`, `inventory-ui`, `tilemap`: package-private changes only; no definition file changes.
- **Impact on tests and documentation (including Android/DEX compatibility):**
  - unit tests of each form, each length bound and each refusal with file, line, column, path and parameter (`ParameterUnionTest`, `ParameterLengthTest`); new cases of `SchemaContractTest`;
  - no new Java API beyond those `core` already uses (`String.codePointCount`, available since API 1), at the shared Java 21 level.

## Validation

Decided by the owner on 2026-12-10 ("include the union and min-length types in the run"); the design details are the agent's, reviewed in the pull request of the batch.
