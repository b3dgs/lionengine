# ADR-0200 — Localization: string tables by language, plural rules and placeholders

- Status: ACCEPTED
- Date: 2026-12-06
- Decision makers: project owner (answers of 2026-12-06 to `OQ-213`: the recommended option of each of the four points); proposal written by the agent at the owner's request, rank 15 of the gap analysis of [`../../REVIEW_REPORT.md`](../../REVIEW_REPORT.md) section 2.4
- Related requirements: `REQ-L10N-001` to `REQ-L10N-003` (VALIDATED on 2026-12-06); keeps `REQ-DEF-001` and `REQ-PERF-001`
- Open questions resolved: `OQ-213` (points 1 to 4)
- Supersedes / superseded by: none

## Context

The engine has no way to give a game its texts by language: each showcase game hard-codes its English texts. The strict JSON reader, the typed configuration and the whole-file loaders (ADR-0032, ADR-0163) already exist. The feature page is [`../features/localization.md`](../features/localization.md); the options are those of `OQ-213`.

## Decision

1. **Placement** (point 1). `StringTable`, `StringTableBuilder`, `PluralRule` and `PluralCategory` in the root package of `core`, pure logic beside the reader; `StringTableLoader` in `resources`, which opens the file by key as `BindingsLoader` does. `resources` declares its dependency on `core`, already listed by [`../architecture/modules.md`](../architecture/modules.md) (the POM did not declare it, nothing having needed it). No new module.
2. **Entries.** A key, non-empty and unique in a table, names either a text or a plural entry; a plural entry has one text per CLDR category it uses, `other` always present, and a category it lacks reads `other`.
3. **Plural rules** (point 3). The six CLDR categories; the integer rules of the CLDR for a listed set of languages, chosen by the language tag (whole tag first, then the first subtag): `ja`, `zh`, `ko`, `vi`, `th`, `id`, `ms`; `en`, `de`, `nl`, `sv`, `da`, `nb`, `nn`, `no`, `fi`, `et`, `el`, `hu`, `tr`, `bg`; `es`, `it`, `ca`, `pt-PT`; `fr`, `pt`; `ru`, `uk`; `pl`; `cs`, `sk`; `ar` (the categories of each in the Javadoc of `PluralRule.forLanguage` and in the feature page). A negative count takes the category of its absolute value. A game gives its own `PluralRule` for any other language; a language without a rule, when none is given, is refused.
4. **Placeholders and formatting** (point 4). `{0}` to `{9}` for the arguments, `{n}` for the count in a plural form, `{{` and `}}` for a brace; any other brace refused when the text is added. Formatting appends into a `StringBuilder` of the caller and allocates nothing given an argument array the caller keeps; `get` and `getPlural` return the stored text.
5. **Fallback and missing keys** (point 4). `withFallback` returns a new table reading the keys it lacks from another, with that table's rule. An unknown key, or a key read with the other kind, is `IllegalArgumentException`: a programming error, as an unknown item id of the catalog (ADR-0170). `findMissing` lists for a test the keys a translation lacks.
6. **File** (point 2). One file per language: `"format": "lionengine.strings"`, `"version": 1`, `"language"`, `"strings"`; `comment` allowed at the top level, in `strings` and in a plural object; strict errors with file, line, column and path (ADR-0032).
7. **Language choice** (point 4). The engine does not detect the language and chooses no key, folder or file name: the game decides, from its settings or the language of the system.

## Options considered

- **Recommended (taken) for each point**, see `OQ-213`.
- Point 1: a new module `l10n` (a boundary change for about 600 lines of logic); everything in `resources` (plural rules have nothing to do with resources).
- Point 2: one file holding every language (translators share one file, every language loaded at once).
- Point 3: `one` and `other` only (wrong for French 0, Russian, Polish, Arabic); rules supplied by each game only (each game writes the CLDR rules again).
- Point 4: no placeholders (each game concatenates, word order fixed by the code); an unknown key returning the key itself (a typo reaches the player instead of failing in a test).

## Consequences

- Positive: a game ships its texts as data, in any listed language, with correct plural forms and without allocation per frame.
- Negative: the rules cover whole counts of the listed languages only; the engine's own messages stay in English.
- Neutral: `resources` now declares the `core` dependency its module row already allowed.

## Validation

`PluralRuleTest`, `StringTableTest`, `StringTableReadTest` and `StringTableAllocationTest` (`AllocationMeasure.steadyState`) in `core`; `StringTableLoaderTest` in `resources`; `LocalizationExampleTest` and the `api-index.md` entry.
