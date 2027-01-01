# Writing the tutorial website (agents)

**Status: VALIDATED — the working rules of `website/` ([ADR-0350](../docs/decisions/0350-tutorial-website.md)). Read this file only for a website task.**

The website teaches LionEngine to people, step by step. It is not a contract: [`docs/`](../docs/) stays the source of truth, and the website follows it.

## Reader and tone

- The reader knows Java (classes, interfaces, lambdas) and basic game development (game loop, sprite), not LionEngine.
- Short sentences, plain words, the second person ("you"). One idea per paragraph. Explain *why* before *how*.
- Readable but light: a tip box (`::: tip`), a table or a screenshot is better than a long paragraph. No jokes that age.

## Layout

```text
website/
  .vitepress/config.mts      languages (TRANSLATIONS), base, search
  .vitepress/locales/*.json  interface labels of each language
  .vitepress/sidebar.mts     navigation built from the folders: never list pages by hand
  .vitepress/theme/          colors (style.css) and the screenshot viewer (viewer.ts)
  src/index.md               home page (English)
  src/NN-chapter/index.md    a chapter; src/NN-chapter/NN-page.md a page
  src/fr/...                 the French translation, same paths
  src/public/icons/          chapter and topic icons (SVG, 24 by 24 grid, logo colors)
  src/public/shots/          screenshots (PNG, logical size of the frame)
```

Chapters: `01-engine`, `02-basics`, `03-tic-tac-toe`, `04-platform-game`, `05-play`. A new page is a new numbered file (and its translation); a new chapter is a new numbered folder with an `index.md`.

## A page

Front-matter: `title` (sidebar and page title), `description` (one sentence), `examples` (the example classes the page uses); translations add `source`. Then:

1. `# Title`, one paragraph: what the reader will have at the end, and the example it comes from;
2. `## The idea`: the concept, without code;
3. one `##` per step: a sentence, the snippet, what to notice;
4. the expected result as a screenshot, where there is one;
5. a `::: tip Going further` box.

## Code: only from the examples

- Code comes from a region of a class of `lionengine-examples/src/main/java`, never written in the page:

  ```text
  <<< @/../../lionengine-examples/src/main/java/com/b3dgs/lionengine/examples/graphics/HeroScene.java#sprite-load{java}
  ```

- Mark the region in the Java file with `// #region <name>` and `// #endregion <name>` (kebab-case, unique in the file), around whole methods or a meaningful block, never around the test setup of an example (`run`, clocks, `Result`). If checkstyle refuses a marker, add `// CHECKSTYLE IGNORE LINE` to it. Build the module after adding markers: `mvn -B -pl lionengine-examples -am verify`.
- Allowed by hand: shell commands, file trees, configuration fragments (a Maven dependency, a JVM option).
- If no example shows what a page needs, write the example first (with its test), then the page.

## Stay loosely coupled to the engine

Name the types the reader uses (in code spans, checked against the sources) and the example to look at. Do not copy signatures, default values, limits or lists of options: they belong to the Javadoc and [`docs/api-index.md`](../docs/api-index.md). Never cite line numbers or versions other than `11.x`.

## Images

- Screenshot: `![What the reader sees](/shots/<name>.png)`, with an alternative text that describes the picture. The page shows it small; a click enlarges it with square pixels.
- Remake screenshots only when an example changes its picture, from the frame capture of the engine; record them in `src/public/shots/provenance.json`.
- The screenshots are written by the test class `WebsiteScreenshotsTest` of `lionengine-examples` (tag `website-screenshots`, left out of every other build): it runs each example of its table for a fixed number of frames on the AWT renderer, captures the logical frame and writes `src/public/shots/<name>.png` at the logical size. A new screenshot is one more line in that table. From the root of the repository (`xvfb-run -a` gives the display on Linux):

  ```bash
  xvfb-run -a mvn -B -pl lionengine-examples -am verify -Pwebsite-screenshots
  ```

  Look at each changed PNG before committing it.
- Icon of a chapter title: `# ![](/icons/<name>.svg) Title`. Add an icon only for a chapter or a main topic, on the 24 by 24 grid with the logo colors, recorded in `src/public/icons/provenance.json`.

## Languages

- English is the source; `src/fr/` mirrors every English page with the same path and the same snippets and images.
- Translate the whole page, then set `source` to the hash of its English file:

  ```bash
  python3 -I scripts/check-website.py --source-hash website/src/02-basics/02-sprites.md
  ```

- Every change of an English page updates its translations in the same change. Keep code, file names and front-matter keys in English.
- Add a language: a folder `src/<lang>/`, its labels `.vitepress/locales/<lang>.json`, its code in `TRANSLATIONS` of `config.mts`.

## The games

The page `05-play` links the showcase games, compiled for the browser by `web/showcase` and given by the site under `play/` ([ADR-0554](../docs/decisions/0554-showcase-games-played-from-the-website.md)). `website.yml` builds them; a local build of the site has none. To try them locally, after `npm run build`, from the root of the repository:

```bash
mvn -B -q install -DskipTests && (cd web && ./gradlew :showcase:webPage) && cp -r web/showcase/build/web website/.vitepress/dist/play
```

A link of a game is `withBase('/play/?arg=<game>')` with `target="_self"`: the router of the site does not know this page. The link of the launcher, `withBase('/play/')`, has the class `launcher`. The smoke test then starts the launcher and every game linked.

## Before committing

```bash
python3 -I scripts/check-website.py
```

```bash
python3 -I scripts/check-provenance.py
```

```bash
cd website && npm ci && npm run build
```

```bash
cd website && npm run test:smoke
```

The smoke test serves the built site, visits every page of both languages in the light and the dark theme with Chromium (Playwright), and fails on a console error, a page error, a failed request or a viewer that does not open. It needs a browser once: `npx playwright install chromium` (set `PW_CHROMIUM_PATH` to use a Chromium that is already installed).

`npm run dev` serves the site with live reload while writing. The check fails on a missing region or example, an unknown type name, a missing image or alternative text, a missing or outdated translation, and French accents in an English page; the build fails on a dead link.
