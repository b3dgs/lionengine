# Presentation: agentic coding on LionEngine

A talk of about 25 minutes (27 slides) on how LionEngine v11 is specified, built, checked and merged with coding agents:
the specification, the acceptance gates, batches, CI tiers, auto-merge, cost and model routing, several agents at once,
the showcase games and the tutorial website.

| File | Language |
|---|---|
| [`agentic-coding.en.md`](agentic-coding.en.md) | English |
| [`agentic-coding.fr.md`](agentic-coding.fr.md) | French, translated from the English file, slide for slide |

The French file is a translation asked by the owner for a talk given in French (2026-12-15). It is the only French text
of this folder; the English file is the reference, and a change is made in both.

The decks are a summary for an audience, not a contract: the rules they describe live in [`AGENTS.md`](../AGENTS.md),
[`docs/agent-workflow.md`](../docs/agent-workflow.md) and [`docs/change-process.md`](../docs/change-process.md), which
win when they differ. The figures of the second slide are those of 2026-12-15.

## Format

Each file is a [Marp](https://marp.app/) deck: plain Markdown, slides separated by `---`, and the speaker notes in HTML
comments (each starts with the time at which its slide begins). The images are those of
[`docs/images/`](../docs/images/) and the logo of the repository root, by relative path.

## Template

The look is the theme [`theme/lionengine.css`](theme/lionengine.css), named by `theme: lionengine` in the front-matter
of a deck:

- the title of a slide (its `# heading`, one line) sits in a band at the top left, at the same place on every slide
  whatever the height of the content, with the badge of [`docs/logo/`](../docs/logo/README.md) at the top right
  (`header: '![](../docs/logo/lionengine-badge.svg)'`); the full logo is on the title slide only;
- the content starts under the band, on a light tinted background; tables and code blocks are white;
- a slide with `<!-- _class: lead -->` is a title or closing slide: centered, without the band;
- `<div class="cols">` makes two columns, `<div class="shots">` a grid of three images per row.

A new deck starts from [`theme/template.md`](theme/template.md), which shows each layout: copy it into this folder and
change the `../../` of its image paths to `../`. The export passes the theme with `--theme-set theme`; in
"Marp for VS Code", add `presentation/theme/lionengine.css` to the setting `markdown.marp.themes` to preview it.

## Export

The workflow [`presentation`](../.github/workflows/presentation.yml) exports every deck to PDF and HTML and uploads
them as the artifact `presentation` of its run (kept 30 days): on a pull request or a push to `main` that
changes this folder, after the auto-merge of such a pull request, or by hand (Actions, presentation, Run workflow).
Extract the artifact whole: the HTML files read their images from the folders beside `presentation/`.

The same export on a machine, with Node.js and a Chrome or Chromium browser, from the repository root:

```bash
scripts/export-presentation.sh <output-folder>
```

For a PowerPoint file, from this folder (the Marp CLI version is the one pinned in the script):

```bash
npx @marp-team/marp-cli@4.5.1 --no-stdin agentic-coding.en.md --theme-set theme --pptx --allow-local-files
```

`--allow-local-files` lets the export read the images. Add `--pptx-editable` for a PowerPoint whose text can be edited
(it needs LibreOffice; the layout is less exact). In the HTML file, press P for the presenter view with the notes. The
extension "Marp for VS Code" previews and exports the same files.

The exported files are not committed.
