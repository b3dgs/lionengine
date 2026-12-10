# ADR-0350 — Tutorial website: VitePress, snippets from the examples, English and French

- Status: ACCEPTED
- Date: 2026-12-10
- Decision makers: the owner (request and answers of 2026-12-10); the license choice of decision 10 was delegated by the owner to the agent
- Related requirements: `REQ-DOC-001`, `REQ-DOC-003`, `REQ-DOC-006`, `REQ-DOC-007`
- Open questions resolved: none; opened: none
- Supersedes / superseded by: none; amends section 0 of `AGENTS.md` (the French pages of the website)

## Context

The documents of `docs/` are contracts written for agents: dense, complete, cross-referenced. A developer who wants to learn the engine needs another reading: a step-by-step tutorial, with pictures and short code, that starts from nothing and ends with a small game. The owner asked for such a website on 2026-12-10:

- a nice, clean and minimal rendering, readable and fun enough, with a few generated icons, a light and a dark theme;
- code snippets taken from the engine code, so that they work and stay up to date without duplication;
- screenshots shown small and enlarged on a click, as illustrations or as the expected output;
- readers with intermediate Java knowledge and basic game development knowledge;
- content loosely coupled to the engine: a minor engine fix must not require a website change;
- automatic consistency checks;
- a build separate from the engine build;
- four chapters to start (the engine, basic operations, a first game: Tic Tac Toe, an advanced game: a platform game), easy to extend;
- English at least, translatable; English and French now.

## Decision

1. **Location and role.** The website lives in `website/` at the root of the repository. It is a tutorial for people, not a contract: `docs/` stays the source of truth, and no ADR, requirement or feature page cites the website as a rule. Audience: intermediate Java, basic game development.
2. **Generator.** [VitePress](https://vitepress.dev/) 1.x (MIT), with Node.js 22 (the LTS release line), versions pinned by `website/package-lock.json`. Pages are Markdown with front-matter; the only code of the site is its configuration and a small theme extension (colors, the screenshot viewer). Its built-in features cover the light, dark and automatic themes, the local search and the per-language navigation.
3. **Separate build.** The site has its own build (`npm ci`, `npm run build` in `website/`) and its own workflow, `website.yml`: on a pull request that changes the website or its check, it runs the check and the build; on a push to `rewrite/v11` that changes the website or the sources of the examples, it builds and deploys. The engine build never builds the site: `website/**` joins the paths that start no `build.yml` and no `benchmark.yml` run, and counts as documentation for `auto-merge-agent-prs.yml`, whose verify job runs the website check and, when the pull request changes `website/`, the site build. The linux job of `build.yml` runs the website check (standard library only, a few seconds), so that an engine change that breaks a snippet of the website fails the engine build.
4. **Snippets.** Every code snippet of a page is included at build time from a named region of a compiled example of `lionengine-examples` (`src/main/java`): the lines between `// #region <name>` and `// #endregion <name>`, `<name>` in kebab-case, included with the VitePress syntax `<<< @/../../lionengine-examples/src/main/java/.../File.java#<name>`. A page never includes a whole file or a line range, and never holds hand-written Java. Allowed by hand: shell commands, file trees, and configuration fragments (a Maven dependency, a JVM option). The region markers are the only contract between the site and the engine: a fix inside a region updates the site by itself; renaming or removing a region needs a website change, and the check of decision 8 fails until it is made. If checkstyle refuses a marker, `// CHECKSTYLE IGNORE LINE` may be added in `lionengine-examples` (owner answer of 2026-12-10).
5. **Loose coupling of the prose.** Pages explain concepts and steps. They name the types a reader uses and the examples they come from, but leave signatures, default values, limits and exhaustive lists to the Javadoc and [`api-index.md`](../api-index.md); they never cite line numbers. The home page states the engine line it covers (`11.x`).
6. **Screenshots.** Screenshots are made by the engine itself (frame capture and PNG encoder, [ADR-0199](0199-frame-capture-and-png-encoder.md)) from the examples, on demand, and committed under `website/src/public/shots/`; they are not made by every build. They keep the logical size of the frame; a page shows them small, and a click shows them enlarged by an integer factor with nearest-neighbor scaling, at least 640 by 480 pixels when the window allows it. The command that remakes them is given in `website/AGENTS.md`.
7. **Look.** The VitePress default theme with the colors of the engine logo, a light and a dark theme (and the automatic choice), contrast at least WCAG AA. A small set of generated SVG icons (one per chapter or main topic, square pixels on a 24 by 24 grid, in the colors of the logo, readable on both themes), under `website/src/public/icons/`.
8. **Checks.** `scripts/check-website.py` (standard library only) fails when:
   - an included file or region does not exist, or a region is opened and not closed;
   - a page lacks its front-matter (`title`, `description`), names an example class that does not exist in `lionengine-examples`, or names in a code span a type that neither the sources nor [`api-index.md`](../api-index.md) know (a sign that the engine renamed it);
   - an image of a page does not exist or has no alternative text;
   - a page of a language other than English has no English source, an English page has no French translation, a translation was made from another version of its English page (decision 9), or includes other regions or images than its English page;
   - an English page holds a French accented character.

   The VitePress build fails on a dead internal link. The assets of `website/src/public/` carry provenance entries (REQ-DOC-006), checked by `scripts/check-provenance.py`. A browser test of the built site (both themes, no console error, the viewer opens) may be added later.
9. **Languages.** English is the source: `website/src/` holds the English pages, `website/src/fr/` the French translation, with the same paths; the interface labels of each language are in `website/.vitepress/locales/<lang>.json`. A translated page carries the front-matter `source: <hash>`, the first 12 hexadecimal digits of the SHA-256 of its English file when it was translated; a change of an English page updates its translations in the same change, as for the strings of the games ([ADR-0200](0200-localization-string-tables-and-plural-rules.md)). Code, comments, file names and front-matter keys stay English; the screenshots stay English (the examples are English). This is an exception to section 0 of `AGENTS.md`, which says so. Another language is added with one folder, one entry in the configuration and one entry in the list of the check.
10. **Licenses.** The text and the images of the website (pages, icons, screenshots) are under `CC-BY-SA-4.0`, the usual license of open documentation, which allows a one-way adaptation into GPL-3.0 works. The code shown comes from the engine and keeps its license, `GPL-3.0-or-later`; the code and assets of the tutorial games live in `lionengine-examples` under `GPL-3.0-or-later`, as the other generated assets of the repository.
11. **Structure.** A chapter is a folder `NN-slug/` with an `index.md`; a page is a file `NN-slug.md` in it; the navigation is built from the folders and the front-matter `title`, so adding a page adds one file (and its translation). Chapters: 1 the engine (presentation, base mechanics, advanced capabilities); 2 basic operations (resources, sprites, audio, tile map, collisions, particles, each with a snippet and a screenshot); 3 a first game, Tic Tac Toe; 4 a platform game.
12. **Tutorial games.** Their code lives in `lionengine-examples`, compiled and tested by the engine build: Tic Tac Toe in the package `com.b3dgs.lionengine.examples.tutorial.tictactoe`, split into small classes that the pages explain one by one, with generated images and sounds; the platform game in `com.b3dgs.lionengine.examples.tutorial.platformer`, a reduced game in the spirit of Fox Hop built on `composition` (as `PlatformGameExample`), with copies of the Fox Hop assets it needs, whose last page explains what the full showcase game adds. They stay English like every example. Turning Tic Tac Toe into a showcase game is a later, separate decision.
13. **Agents.** The writing rules of the site live in `website/AGENTS.md`, read only for a website task. `AGENTS.md` gains a few lines: the website is not read or searched for an engine task, a renamed or removed example region needs `python3 -I scripts/check-website.py`, and the French exception.
14. **Hosting.** GitHub Pages, deployed by `website.yml` from `rewrite/v11`, at the project address (`https://b3dgs.github.io/lionengine/`); the owner enables Pages with the source "GitHub Actions" in the settings of the repository, which an agent cannot do. A custom domain is a later change of the `base` setting and a `CNAME` file.

## Options considered

- Generator: VitePress (chosen: Markdown first, region includes built in, light and dark themes, search and languages built in, small); Astro Starlight (polished, but region includes need a plugin); MkDocs with Material (Python, but that theme is in maintenance mode); Hugo (one binary, but its templates are harder for agents).
- Location: `website/` (chosen) against `docs/site/`, where the document checks and generators of `docs/` would treat it as a contract.
- Snippets: regions of compiled examples (chosen) against hand-written snippets (they drift, REQ-DOC-003) or whole files (too long, coupled to the test harness of the examples).
- Screenshots: on demand and committed (chosen) against made by every build (a display in the website build, image churn in every pull request).
- Tutorial games: in `lionengine-examples` (chosen) against a showcase game (six languages, menus, settings, Android tests: the lesson would be buried) or the real Fox Hop (about 7,700 lines, coupled to the showcase).
- Languages: English and French now with a translation hash (chosen) against English only (asked against) or a translation without staleness check (silent drift).

## Consequences

- Positive consequences: a human entry point to the engine; snippets that compile and run with the engine build; a site that follows minor engine changes without edits; consistency checked in CI.
- Costs / constraints: a Node.js toolchain for the website only; every page written twice (English and French), about a third more tokens for a content batch; the screenshots remade by hand when an example changes its picture.
- Impact on modules and APIs: none on engine modules; region comments in `lionengine-examples`; the tutorial games are new example packages.
- Impact on tests and documentation: `scripts/check-website.py` added and run by `build.yml`, `website.yml` and `auto-merge-agent-prs.yml`; `scripts/check-provenance.py` covers `website/src/public/` and `.svg` files and skips `node_modules`; [`dependencies.md`](../dependencies.md) records VitePress and the GitHub Pages actions; `AGENTS.md` and `website/AGENTS.md` updated. No Android/DEX impact: nothing of the website is shipped.

## Validation

Accepted by the owner on 2026-12-10 (answers to the discussion of the same day: `website/`, VitePress, GitHub Pages, snippets from regions with a checkstyle fallback, screenshots on demand, Tic Tac Toe in the examples, a reduced platform game, the license left to the agent, English and French now).
