# ADR-0421 — The playtest tools of the agent server

- Status: ACCEPTED
- Date: 2026-12-16
- Decision makers: agent (decision 5 of [`playtest-bots.md`](../features/playtest-bots.md), option A, taken by the agent from the accepted ADRs, and the details below that the page leaves to its batch 2), reviewed in the pull request, reversible by a superseding ADR
- Related requirements: `REQ-EDIT-013`, `REQ-EDIT-010`
- Open questions resolved: none
- Supersedes / superseded by: extends [ADR-0415](0415-the-agent-server-of-the-editor.md) and [ADR-0416](0416-the-changes-of-the-agent-server.md) with two tools; amends ADR-0415 decision 3 for the content of a tool result only (a text followed by images)

## Context

[`playtest-bots.md`](../features/playtest-bots.md) decision 5 gives the agent server of the editor two tools, `playtest_probes` and `playtest`, so that an agent changes a level, runs a playtest on it in its edited state, then saves. [ADR-0420](0420-the-playtest-scripts-and-report-of-the-editor.md) fixed the script, the run and the report of the command `playtest`, which reads the files of the disk. A tool result of the server ([ADR-0415](0415-the-agent-server-of-the-editor.md) decision 3) was one content, a text or an image; the report of a playtest comes with its pictures.

## Decision

1. **`playtest_probes`** (no argument): a JSON text, `actions` (each action of the registry: `name`, `kind` `digital` or `analog`) then `probes` (each probe of the hook: `name`, `type` `number`, `boolean` or `text`, `unit`, `description`, `event`, the editor's `ended` last). Without a playtest hook, a result marked as an error, `The launcher gives no playtest hook`.
2. **`playtest`**: one of `path` (a script of the project, as `list_files` gives it) or `script` (the JSON object of a script not saved); none or both, or a `script` that is not an object, is an error of the parameters (`-32602`). The script given by path is read in its edited state when it is opened. A script given inline is checked as a file, its problem naming its field under the request (`$.params.arguments.script...`).
3. **The levels as edited**: the run reads its level, and every file the level names, through resources over the folder of the script's resources (by path) or of the data file of the project whose key is the level of the script (inline, the first in the order of `list_files`). In them the documents opened in the server from that folder give their edited bytes, and the files of the disk give the rest (`Workspace.getEditedResources`, package-private; the read-only provider `EditedProvider`). The disk is never written.
4. **The result**: the report of ADR-0420 decision 4 as a text content written on one line, its `script` the path given or `null` inline, the `file` of each picture `null`, then one PNG image content per picture, in the order of `frames`. A run whose expectations fail is a result, not an error. A script that is not valid, a path that is not a script of the project, a level that is not a data file of the project (inline), a level the game refuses, or a value of a probe of another type, is a result marked as an error, nothing run or reported.
5. **Several contents**: a tool result is a text, then images, either optional (`ToolResult`), and `tools/call` answers them in that order.

## Options considered

- **Run the scripts saved only (option B of decision 5).** Rejected by the page's choice: an agent tries a level change before saving it, as with `render`.
- **Give the picture files of the command.** Rejected: the server writes nothing until `save`; an image content needs no file.
- **Resolve an inline level against the first folder of the project.** Rejected: a project of several folders, or a resource root below its folder, would read a level of another folder; the data file of the key is the one `list_files` shows.

## Consequences

- **Positive consequences:** an agent changes a level through `apply`, sees a playtest fail at the step its change breaks the play, with the values and the pictures, then undoes or saves.
- **Costs / constraints:** the game's hook reads its level through the resources of the context, never from the disk itself, for the edited state to reach it.
- **Impact on modules and APIs:** `editor` only, no public API: `AgentTools` (the two tools), `AgentPlaytest`, `ToolResult` (a text and images), `ToolArguments.object`, `ToolDefinition.Parameter.object`, `Workspace.getEditedResources` and `findData` (package-private), `EditedProvider`; `examples`: `PlaytestExample.serve`.
- **Impact on tests and documentation (including Android/DEX compatibility):** `AgentPlaytestTest` (the probes, a script from a file and inline, a level and a script changed and not saved run as edited, the pictures, each refusal), `PlaytestExampleTest.testServe` (the gap widened through `apply` makes the script fail); [`../agent-workflow.md`](../agent-workflow.md), "Editing data with the editor"; desktop only, no Android impact.

## Validation

Batch 2 of [`playtest-bots.md`](../features/playtest-bots.md).
