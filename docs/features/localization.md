# Feature: localization (string tables by language, plural forms)

**Status: VALIDATED** (written on 2026-12-06 from rank 15 of the gap analysis, [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4; owner answers of 2026-12-06 to `OQ-213`, the recommended option of each point; [ADR-0200](../decisions/0200-localization-string-tables-and-plural-rules.md) ACCEPTED, `REQ-L10N-001` to `REQ-L10N-003` VALIDATED).

- Owner: project owner
- Roadmap phase: before Phase 6 (a released game ships its texts in several languages; [`../roadmap.md`](../roadmap.md))
- Affected modules: `core` (the table, the plural rules), `resources` (the loader, and its dependency on `core`, already in [`../architecture/modules.md`](../architecture/modules.md)), `examples`
- Requirements: `REQ-L10N-001` to `REQ-L10N-003`, `REQ-DEF-001`, `REQ-PERF-001`
- Applicable ADRs: [`ADR-0032`](../decisions/0032-definition-files-registry-ids-resource-providers-dependency-policy.md) (definition files, `format` and `version`, document limit), [`ADR-0163`](../decisions/0163-whole-file-reads-bindings-loader-and-review-dependency-answers.md) (whole-file reads, the loader shape of `BindingsLoader`), [`ADR-0195`](../decisions/0195-proportional-text-bmfont-files-and-text-boxes.md) (the fonts that draw the texts); [`ADR-0200`](../decisions/0200-localization-string-tables-and-plural-rules.md) (ACCEPTED)
- Open questions involved: none open; `OQ-213` (points 1 to 4) resolved on 2026-12-06, option A of each point

## Objective

Give a game its texts by key in the language of the player: one strings file per language, plural forms chosen by the rules of each language (French says `0 vie`, English `0 lives`, Russian has three forms), placeholders for numbers and names, and a fallback language for the keys a translation lacks. Before this page, each game hard-coded its texts in its code.

## Out of scope

Detecting the language of the system (the game chooses it, from its settings or `java.util.Locale.getDefault().getLanguage()`, which works on every platform); fractional counts (`1.5 lives`); number, date and currency formats by region; gender and other selections than the count; right-to-left, bidirectional and shaped scripts, and glyphs outside the Basic Multilingual Plane (the fonts of ADR-0195); a translation editor or an export to translation tools; switching the language of the engine's own messages (exceptions and logs stay in English, `AGENTS.md` section 0).

## Expected behavior

- **Entries** ([ADR-0200](../decisions/0200-localization-string-tables-and-plural-rules.md) decision 2). A `StringTable` holds, by key, texts and plural entries; a key is a non-empty string, unique in a table, its dots only a convention (`menu.start`). A plural entry holds one text per CLDR category it uses (`zero`, `one`, `two`, `few`, `many`, `other`), `other` always present; a category the rule selects and the entry lacks reads `other`.
- **Plural rules** (decision 3). `PluralRule.forLanguage(tag)` gives the integer rule of the Unicode CLDR of a listed language, looked up by the whole tag then by its first subtag, any case, `-` or `_` between subtags: `other` only (`ja`, `zh`, `ko`, `vi`, `th`, `id`, `ms`); `one` for 1 (`en`, `de`, `nl`, `sv`, `da`, `nb`, `nn`, `no`, `fi`, `et`, `el`, `hu`, `tr`, `bg`); `one` for 1 and `many` for whole millions (`es`, `it`, `ca`, `pt-PT`); `one` for 0 and 1 and `many` for whole millions (`fr`, `pt`); `one`, `few`, `many` by the last digits (`ru`, `uk`); the same with `one` for 1 only (`pl`); `one`, `few` for 2 to 4 (`cs`, `sk`); six categories (`ar`). A negative count takes the category of its absolute value. Another language is refused unless the game gives its own `PluralRule`.
- **Placeholders** (decision 4). `{0}` to `{9}` are replaced by the arguments of the call; `{n}`, in a plural form only, by the count in decimal digits; `{{` and `}}` write one brace. Any other brace is refused when the table is built or read. A missing or `null` argument is refused when the text is formatted.
- **Formatting** (decision 4). `append(builder, key, arguments...)` and `appendPlural(builder, key, count, arguments...)` write into a `StringBuilder` the caller keeps (a `BitmapFont` draws a `CharSequence`); `get(key)` and `getPlural(key, count)` return the stored text, unformatted. Reading and formatting allocate nothing, given a builder of enough capacity and an argument array the caller keeps (`REQ-PERF-001`); the overloads without argument allocate no array.
- **Fallback and missing keys** (decision 5). `withFallback(table)` returns a table that reads the keys it lacks from another table, with the plural rule of that table; the chain may be longer. A key found in no table, or read with the other kind (a text as a plural entry or the reverse), is a programming error: `IllegalArgumentException`. `findProblems(reference)` lists, for a test of the game, one line per key of a reference table that a translation lacks, holds with the other kind, or writes with other placeholders (ADR-0458).
- **File** (decision 6). One file per language: `"format": "lionengine.strings"`, `"version": 1`, `"language"` (the tag), `"strings"` (an object mapping each key to a text or to an object of forms named by category); `comment` allowed at the top level, in `strings` (so no entry is named `comment`) and in a plural object. Refused with a `DefinitionException` giving the file, line, column and JSON path (`REQ-DEF-001`): a wrong header, a missing or malformed language, a language without a built-in rule when the game gives none, an empty key, an entry neither a string nor an object, an unknown category, a plural entry without `other`, an invalid placeholder, any other member, and the errors of the reader (duplicate keys, invalid JSON).
- **Loading** (decision 7). `StringTableLoader` of `resources` opens a file by its key, reads it whole up to the document limit of the reader (16 MiB by default, ADR-0032), parses and checks it, as `BindingsLoader` does; `load(folder, reference, language)` reads `<folder>/<language>.json` over `<folder>/<reference>.json`, its fallback (ADR-0457). The engine chooses no key, folder or language: the game ships its files where it wants (`strings/fr.json`).
- **Building in code**. `StringTableBuilder` adds texts and plural forms with the same checks (`IllegalArgumentException`) and builds a table; it may go on after `build()`, the tables built not changing.

## Envisaged APIs / contracts

In the root package of `core`: `StringTable`, `StringTableBuilder`, `PluralRule` (a functional interface with the static `forLanguage`), `PluralCategory`. In `resources`: `StringTableLoader`. `resources` declares its dependency on `core`, which [`../architecture/modules.md`](../architecture/modules.md) already lists. No frontend type.

## Batches (order)

1. **String tables, plural rules and the loader** (`REQ-L10N-001` to `REQ-L10N-003`). The four types of `core`, the loader of `resources`, `LocalizationExample`. Depends on: ADR-0200. Read: this page; the ADR; `Configuration`, `JsonReader`, `BindingsLoader` and their tests. Acceptance: the categories of each listed language for counts around their boundaries (0, 1, 2, 3 to 5, 11 to 14, 21, 22, 100 to 103, a million, negative counts, `Long.MIN_VALUE`); each placeholder and refusal of the builder; each refusal of the file with its location; the fallback with its rule; the missing keys; the loader with its limit; an allocation test of the formatting; the example test. Model Sonnet, effort `medium`.

## Lifecycle and concurrency

A table is immutable once built: any thread may read it, and a table loaded on a worker is published to the runtime thread through an asynchronous handle (ADR-0019). The builder is used by one thread. The loader keeps no state and may run on any thread. A table holds no resource to close.

## Units and Android/DEX compatibility

Counts are `long` whole numbers. Only `String`, `StringBuilder`, `HashMap`, `ArrayList`, `Collections.unmodifiableList` and `String.toLowerCase(Locale.ROOT)`, available on every API level: nothing new to verify beyond the check of [`../android-compatibility.md`](../android-compatibility.md).

## Dependencies

`resources` → `core` declared in its POM (listed by `modules.md` since the module table was written). No third-party library: the CLDR rules of the listed languages are written in code from the CLDR plural rules (integer operands only); no CLDR data file is shipped.

## Tests

- Unit tests: `PluralRuleTest` (each listed language), `StringTableTest` (texts, plural forms, placeholders, fallback, missing keys, refusals of the table and the builder), `StringTableReadTest` (the file and each refusal with its location).
- Contract tests: none (one implementation of the table; a game's `PluralRule` is checked by the game).
- Integration tests: `StringTableLoaderTest` (`resources`), `LocalizationExampleTest`.
- Platform/performance tests: `StringTableAllocationTest` with `AllocationMeasure.steadyState`.

## State

Batch 1 done on 2026-12-06 ([ADR-0200](../decisions/0200-localization-string-tables-and-plural-rules.md)): `StringTable`, `StringTableBuilder`, `PluralRule`, `PluralCategory` in `core`, `StringTableLoader` in `resources`, `LocalizationExample` in `examples`. No batch left; a showcase game translated, a language detection helper or fractional counts wait for a game's request.

2026-12-22, review: `StringTable.findProblems` replaces `findMissing` and also compares the placeholders ([ADR-0458](../decisions/0458-scene-loop-schema-and-text-contracts.md)); `StringTableLoader.load(folder, reference, language)` loads a language over the reference one in one call ([ADR-0457](../decisions/0457-provider-modules-merged-into-resources.md)). Tests: `StringTableTest`, `StringTableLoaderTest.testLoadLanguage`.

## Acceptance criteria

- [x] Requirements covered.
- [x] API reviewed in the pull request.
- [x] Automated tests added and passing.
- [x] Complete Javadoc.
- [x] Headless example, `api-index.md` entry, traceability matrix, `docs/features/README.md` and `docs/engine-features.md` (capability bullets and state) updated.
- [x] No forbidden coupling.
- [x] Android/DEX compatibility verified (APIs available on every level, listed above; the Android verification job of the pull request).

<!-- batch-status (this page's rows in README.md, generated: edit them here, then run python3 -I scripts/generate-docs.py)
order: 320
phase: 5–6
modules: `core`, `resources`, `examples`
requirements: REQ-L10N-001 to REQ-L10N-003
batches: 1
done: 1 (2026-12-06, ADR-0200)
remaining: none
-->
