# Decision index sources

**Status: VALIDATED — the source of the decision lists and the supersession map of [`../README.md`](../README.md) ([ADR-0218](../0218-generated-shared-documents-reserved-ids-and-parallel-batches.md)).**

Each file `NNNN.txt` belongs to the decision `decisions/NNNN-*.md` of the same number and holds `key: value` lines, the value written exactly as it appears in the generated document (links relative to that document):

- `index:` the list item of the decision in [`../README.md`](../README.md) (one line, required); the decision goes to the accepted or the proposed list according to the `Status` line of the ADR;
- `supersession:` a row of the supersession map, when the decision replaces or amends another one (several lines allowed); the generator then ends the list item of each decision this row names with `Superseded in part by ADR-NNNN.`, or with `Superseded by ADR-NNNN.` when the cell is its link alone and the scope starts with "whole decision", so that nobody reads a replaced decision as current: never write that note in an `index:` line;
- `resolution:` when the decision settles open questions, a row of four cells `| [ADR-NNNN](<its file, as decisions/...>) short title | OQ-NNN | follow-up questions opened, or — | who answered and which option |` (several lines allowed). It is rendered nowhere: it is where a closed question is found by its number (`grep -r OQ-NNN docs/decisions/index`), and `check-docs.py` reads it to know the number.


A batch that writes an ADR writes its index file with it, under the number reserved in its prompt, then runs `python3 -I scripts/generate-docs.py`. It never edits the lists of `README.md`.
