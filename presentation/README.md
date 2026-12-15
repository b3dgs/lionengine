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

Each file is a [Marp](https://marp.app/) deck: plain Markdown, slides separated by `---`, the look set in the
front-matter, and the speaker notes in HTML comments (each starts with the time at which its slide begins). The images
are those of [`docs/images/`](../docs/images/) and the logo of the repository root, by relative path.

## Export

With Node.js and a Chrome or Chromium browser, from this folder:

```bash
npx @marp-team/marp-cli@latest agentic-coding.en.md --pptx --allow-local-files   # PowerPoint, with the notes
npx @marp-team/marp-cli@latest agentic-coding.en.md --pdf --pdf-notes --allow-local-files
npx @marp-team/marp-cli@latest agentic-coding.en.md --html --allow-local-files   # press P for the presenter view
```

`--allow-local-files` lets the export read the images. Add `--pptx-editable` for a PowerPoint whose text can be edited
(it needs LibreOffice; the layout is less exact). The extension "Marp for VS Code" previews and exports the same files.

The exported files are not committed.
