# ADR-0356 — The inspector of the in-game editor shows a list of groups as one page per element

- Status: ACCEPTED
- Date: 2026-12-11
- Decision makers: project owner, 2026-12-11 (owner decision "All recommended, but 5B" on [`../features/background-file.md`](../features/background-file.md): question 4, option A), on the names and details proposed by batch 2 of that page
- Related requirements: `REQ-EDIT-004`; keeps `REQ-EDIT-005`, `REQ-EDIT-007`
- Open questions resolved: none
- Supersedes / superseded by: amends [ADR-0354](0354-in-game-editor-selection-inspector-and-controls.md) decision 9 in part (a list of groups is no longer one read-only `Label`); builds on ADR-0354 decisions 4, 8, 10 and 11 and on the nested parameters of [`../features/in-game-editor.md`](../features/in-game-editor.md) ("Inspector")

## Context

The inspector of phase E2 ([ADR-0354](0354-in-game-editor-selection-inspector-and-controls.md), [`../features/in-game-editor.md`](../features/in-game-editor.md) "Inspector") shows a group as one row per member, a range as two rows and a list of fixed count of numbers, booleans or choices as one row per item; every other list is one read-only row (ADR-0354 decision 9: any other type a `Label` showing `[...]`). The background file of [`../features/background-file.md`](../features/background-file.md) holds its layers in two lists of groups, `parallax` and `perspective`, of variable count, so their values would be out of reach of the owner who tunes the depth of Fox Hop's background. The page decided (question 4, option A) an engine change of `edit-live`: a list of groups shown as one page per element, so that every later format with a list of groups is reached too. The page of an object definition already follows this shape for its traits (one button per trait, opening the page of its parameters).

## Decision

1. **The rule.** A parameter of type `LIST` whose element is a group (`OBJECT` with a schema), of any count, gives one `Button` per element written in the document, in list order, instead of one read-only row. It is found wherever the rows of a page are expanded: a member of the file, of a trait, of a group or of an element of another list of groups, so nested lists of groups are reached the same way. A list absent from the document, or not written as an array, gives no button. Every other list keeps the rule of the page (one row per item for a list of fixed count of numbers, booleans or choices; one read-only row otherwise).
2. **The label of a button.** The text of the element's `name` member when the schema of the element declares a member `name` of type `TEXT` and the element holds a string there (`sky`, `plain`); otherwise the name of the list, a dot and the index of the element (`parallax.0`). The id of the button is the id of the page, `/`, the name of the list, `.` and the index (`data/layers.json/layers.1`).
3. **The page of an element.** The button opens the page of its element: a `BACK` button first, then the rows of the members of the element in schema order, as for a group (a group member gives its members, a range its two items, a list of fixed count its items), named from the member and not from the list (`factor.x`, `scale.near`, not `perspective.1.scale.near`), each with the widget of its type (ADR-0354 decision 9) and the id of the page of the element, `/` and its name. The `name` member itself is a text, so a read-only row. The page follows the row budget and the `MORE` button of the inspector; its `BACK` closes one page, as the page of a trait.
4. **The operations.** Each row posts at its own pointer, through the list and the index (`/perspective/1/scale/near`), with the rules of ADR-0354 decision 10 and of the nested parameters: a `replace` when the document holds the value, otherwise the `add` of the first level it does not hold, written with the one new value (`/layers/0/factor/y`, or `/layers/0/factor` holding `{"y": ...}` for a group absent from the element). An element missing at the end of a list of variable count is added with the one member, never the whole list rewritten; the interface does not reach that case (its buttons are the elements written), and the rule keeps a write local to its element. The changes of one widget during a held gesture are one undo step (ADR-0354 decision 11).
5. **Touch.** A list of groups shows its buttons when its row is shown: a `basic` member of the file or of a trait, or a member of a `basic` group. The page of an element lists the `basic` members of the element only, a `basic` group with all its rows, as the page of a file.
6. **What stays out.** Adding, removing or moving an element, and renaming one, are not done by the in-game editor (the desktop editor of phase E3 does it). The pages of a file are built once per opening of the interface (ADR-0354 decision 4), so the number of buttons and their labels are those of the document when the file is first shown; nothing in the in-game editor changes them.
7. **Names.** No public signature: package-private `MemberPath.element(int)` (the path of an element, its rows named from its members), `PageBuilder.isGroupList`, `PageBuilder.labelOf`, `PageBuilder.countOf` and the constant `PageBuilder.NAME` (`"name"`); `FilePage` holds the back buttons and the widgets of the pages of the elements with those of the traits, so a new revision refreshes every page of the file.

## Options considered

### A: one page per element, opened by a button labeled by its name (chosen)

The owner's choice (question 4). It reuses the shape of the trait pages, keeps the page of the file short (one row per element) and the row names short, and reaches every later format with a list of groups.

### B: the rows of every element on the page of the file (`parallax.0.factor.x`)

Rejected: the page of a background of six layers would hold some sixty rows over four pages of `MORE`, with long names that the panel of 256 pixels cuts, and a list of a hundred elements would make the page unusable.

### C: the list kept as one read-only row

Rejected by the owner: the layers of the background, the point of the request, would stay out of reach.

## Consequences

- **Positive consequences:** the parallax and perspective layers of a background file, and any later list of groups, are tuned live with a mouse or a finger; the touch page stays limited to the `basic` members.
- **Costs / constraints:** the pages of the elements are built with the pages of the file, the first time it is shown (widgets and ids for every element), and live until the interface closes; a list of many elements gives as many buttons, paged by `MORE`.
- **Impact on modules and APIs:** `edit-live` only, package-private (`MemberPath`, `PageBuilder`, `FilePage`); no public API, no change of `ui`, `edit` or `core`.
- **Impact on tests and documentation (including Android/DEX compatibility):** `GroupListTest` (with the test format `GroupLists`), `MemberPathTest.testElement`, `PageBuilderTest.testGroupList` of `edit-live`; the traceability of `REQ-EDIT-004`; the "State" of [`../features/background-file.md`](../features/background-file.md) and of [`../features/in-game-editor.md`](../features/in-game-editor.md). Android/DEX: shared code at the Java 21 level, no new API, linted and dexed by the Android verification job.

## Validation

Accepted by the owner on 2026-12-11 (question 4 of the background file page decided with option A, every proposed choice of the run validated): the names and the details of decisions 2 to 7 that the page does not state (the label when the element holds no name, the ids, the element missing at the end of a list, the pages built once) are listed in the report of the batch and reversible by a superseding ADR.
