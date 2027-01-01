# ADR-0636 — A resource key is chosen among the files it can name

- Status: ACCEPTED
- Date: 2027-01-01
- Decision makers: project owner (found errors in the editor of Lionheart Remake by choosing a file that does not fit, and asked to reduce the choice to the possible cases, on 2027-01-01), agent for the details below
- Related requirements: `REQ-EDIT-006`, `REQ-EDIT-012`
- Open questions resolved: none
- Supersedes / superseded by: extends [ADR-0367](0367-game-launchers-open-the-desktop-editor-window.md) (the inspector) and [ADR-0389](0389-level-tab-of-the-desktop-editor.md) (the views)

## Context

The button of a resource key lists every file of the project. In a game of a thousand files, nearly all of them are refused by the reader of the value, or make the view of the document fail. An exception of a scene in a view leaves the event thread of the window, again at each frame.

## Decision

1. The files offered to a resource key are those of the kinds that the same value names in the files of the project of the same format: the format of a data file, the extension of another one. Without an example, every file but the technical ones is offered.
2. A resource key asked by a structural edit is chosen in this list too.
3. A list of more than 12 values has a search field.
4. A view whose scene fails stops, is logged, and says why under the picture until its file is opened again. Nothing else stops.

## Options considered

- **A kind declared in the schema of each parameter.** Exact, but every format of the engine and of every game must say it, and a wrong declaration hides a valid file. The files of a game already hold the answer.
- **Offer every file and refuse after the choice.** The present behavior: the user meets the errors.
- **Create the scene again after a failure.** It would fail at each frame, or hide the defect.

## Consequences

- Positive: a game gets the choice without a line of code, and a new kind of file is offered once one file names it.
- Costs / constraints: the first file that names a new kind is typed in the text field. The files of the format are read when the list opens.
- Impact on modules and APIs: `InspectorModel.getResourceKeys(String)` (`editor`). No dependency, no data format changed.
- Impact on tests and documentation: [`features/desktop-editor.md`](../features/desktop-editor.md), "Files a resource key can name" and "Views of the engine". Android/DEX: none, desktop only.

## Validation

`KeyKindsTest` (`editor`), `ListChoiceTest`, `InspectorStructureEditTest`, `ViewPanelTest` (`editor-swing`).
