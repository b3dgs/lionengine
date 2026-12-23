/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.editor;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * The tools of the agent server (editor-agents.md, "The tools" and "Reading and changing", ADR-0415, ADR-0416; the
 * playtest tools of playtest-bots.md, "The agent server", ADR-0421): their definitions, which {@code tools/list} gives,
 * and their calls. A call names its file by a path of {@link AgentFiles}; a file that is not a data file of the
 * project, a format without schema, a file the engine refuses or a change it refuses is a result marked as an error,
 * never an error of the protocol. Before each call, the files of the opened documents are checked against the disk as
 * the window checks them when it regains the focus: the result names each file found changed under edits not saved, and
 * the save that finds one writes nothing (ADR-0469).
 */
final class AgentTools
{
    /** Tool listing the files. */
    static final String LIST_FILES = "list_files";
    /** Tool reading a file. */
    static final String READ_FILE = "read_file";
    /** Tool giving a schema. */
    static final String GET_SCHEMA = "get_schema";
    /** Tool validating files. */
    static final String VALIDATE = "validate";
    /** Tool listing the objects of a level. */
    static final String LEVEL_OBJECTS = "level_objects";
    /** Tool applying a group. */
    static final String APPLY = "apply";
    /** Tool undoing a group. */
    static final String UNDO = "undo";
    /** Tool redoing a group. */
    static final String REDO = "redo";
    /** Tool drawing a picture. */
    static final String RENDER = "render";
    /** Tool taking the version of the disk of a file. */
    static final String RELOAD = "reload";
    /** Tool saving. */
    static final String SAVE = "save";
    /** Tool giving the actions and probes of the game. */
    static final String PLAYTEST_PROBES = "playtest_probes";
    /** Tool running a playtest script. */
    static final String PLAYTEST = "playtest";
    /** Argument of a script given inline. */
    static final String SCRIPT = "script";
    /** Argument of the operations. */
    static final String OPERATIONS = "operations";
    /** Argument of a label. */
    static final String LABEL = "label";
    /** Argument of a width. */
    static final String WIDTH = "width";
    /** Argument of a height. */
    static final String HEIGHT = "height";
    /** Argument of the steps. */
    static final String STEPS = "steps";
    /** Argument of the journal. */
    static final String JOURNAL = "journal";
    /** Argument of a path. */
    static final String PATH = "path";
    /** Argument of a format. */
    static final String FORMAT = "format";
    /** Argument of a trait. */
    static final String TRAIT = "trait";
    /** Start of the note of a file changed on the disk under the edits. */
    static final String CONFLICT = "Changed on the disk since it was read: ";
    /** Refusal of a save that would write over a file changed on the disk. */
    private static final String NOT_SAVED = "Nothing saved: a file was changed on the disk. Reload it to take the "
                                            + "version of the disk, or save again to write over it.";
    /** Description of the path of a file. */
    private static final String FILE = "Path of a data file, relative to the folder of the project holding it, as "
                                       + "list_files gives it.";
    /** The definitions. */
    private static final List<ToolDefinition> TOOLS = createTools();

    /**
     * Creates the definitions of the tools.
     *
     * @return The definitions, in their order.
     */
    private static List<ToolDefinition> createTools()
    {
        final List<ToolDefinition> tools = new ArrayList<>();
        tools.add(tool(LIST_FILES,
                       "Lists the data files of the project, those created since the last list included: path, format, "
                                   + "whether opened, changed, changed on the disk since (conflict), problem."));
        tools.add(tool(READ_FILE,
                       "Reads the JSON text of a data file, as edited when opened.",
                       text(PATH, FILE, true)));
        tools.add(tool(GET_SCHEMA,
                       "Gives the JSON Schema (draft 2020-12) of a format or of a trait, one of them.",
                       text(FORMAT, "A format, as lionengine.level.", false),
                       text(TRAIT, "The registry id of a trait, as lionengine:movable.", false)));
        tools.add(tool(VALIDATE,
                       "Checks data files with the engine readers of their formats, every file read as edited, "
                                 + "saved or not, as apply checks a change; the command validate of the editor "
                                 + "reads the disk.",
                       text(PATH, "One file, every file of the project if not given.", false)));
        tools.add(tool(LEVEL_OBJECTS,
                       "Lists the objects of a level: layer, index, JSON Pointer, file or id, name, position, values.",
                       text(PATH, FILE, true)));
        tools.add(tool(APPLY,
                       "Applies a group of RFC 6902 operations to a data file, checked by the engine reader of its "
                                     + "format and recorded in the undo history; nothing is written until save.",
                       text(PATH, FILE, true),
                       ToolDefinition.Parameter.objects(OPERATIONS, "The operations of the group, in order."),
                       text(LABEL, "The label of the group in the history.", false)));
        tools.add(tool(UNDO, "Undoes the last group of a data file.", text(PATH, FILE, true)));
        tools.add(tool(REDO, "Redoes the last group undone of a data file.", text(PATH, FILE, true)));
        tools.add(tool(RENDER,
                       "Draws a level, an object, a sprite sheet, a particle file or a theme as edited, as a PNG.",
                       text(PATH, FILE, true),
                       count(WIDTH, "Width in pixels; that of the whole level, or 320, if not given."),
                       count(HEIGHT, "Height in pixels; that of the whole level, or 240, if not given."),
                       count(STEPS, "Fixed steps of the view run before the picture, 0 if not given, at most "
                             + DocumentPicture.MAX_STEPS + ".")));
        tools.add(tool(RELOAD,
                       "Takes the version of the disk of an opened data file, its edits and its undo history dropped.",
                       text(PATH, FILE, true)));
        tools.add(tool(SAVE,
                       "Writes the changed data files, or one of them, then the journal of the session when asked; "
                             + "writes nothing the first time a file was changed on the disk under its edits. "
                             + "When a file written is left with a problem, or the save breaks on the disk another "
                             + "file whose changes are not saved, the result has a member problems: the path of each, "
                             + "its problem, and unsaved, the changed files not saved the problem comes from, to save "
                             + "too, empty when saving them would not remove it.",
                       text(PATH, "One file, every changed file if not given.", false),
                       text(JOURNAL,
                            "The .json file of the journal to write, new or a journal already, in a folder of the "
                                     + "project: absolute, or relative to the first one.",
                            false)));
        tools.add(tool(PLAYTEST_PROBES,
                       "Gives the actions of the game with their kind and the probes a playtest script reads, with "
                                        + "their type, unit and description; refused when the launcher gives no "
                                        + "playtest hook."));
        tools.add(tool(PLAYTEST,
                       "Runs a playtest script (format lionengine.playtest) headless at the fixed step on its level as "
                                 + "edited, not saved: the report, then the pictures of its frames as PNG images.",
                       text(PATH, "Path of a script file of the project, as list_files gives it; or script.", false),
                       ToolDefinition.Parameter.object(SCRIPT,
                                                       "A script not saved, the JSON object of a script file; or "
                                                               + "give path.")));
        return List.copyOf(tools);
    }

    /**
     * Creates a tool.
     *
     * @param name The name.
     * @param description What it does.
     * @param parameters Its arguments.
     * @return The tool.
     */
    private static ToolDefinition tool(String name, String description, ToolDefinition.Parameter... parameters)
    {
        return new ToolDefinition(name, description, List.of(parameters));
    }

    /**
     * Creates a text argument.
     *
     * @param name The name.
     * @param description What it is.
     * @param required {@code true} if it must be given.
     * @return The argument.
     */
    private static ToolDefinition.Parameter text(String name, String description, boolean required)
    {
        return ToolDefinition.Parameter.text(name, description, required);
    }

    /**
     * Creates a count argument.
     *
     * @param name The name.
     * @param description What it is.
     * @return The argument, optional.
     */
    private static ToolDefinition.Parameter count(String name, String description)
    {
        return ToolDefinition.Parameter.count(name, description, false);
    }

    /** The workspace. */
    private final Workspace workspace;
    /** The files changed on the disk under the edits. */
    private final AgentConflicts conflicts = new AgentConflicts();
    /** The queries. */
    private final AgentQueries queries;
    /** The changes. */
    private final AgentChanges changes;
    /** The playtests. */
    private final AgentPlaytest playtests;

    /**
     * Creates the tools of a workspace.
     *
     * @param workspace The workspace of the project.
     */
    AgentTools(Workspace workspace)
    {
        this.workspace = workspace;
        workspace.addListener(conflicts);
        queries = new AgentQueries(workspace, conflicts);
        changes = new AgentChanges(workspace);
        playtests = new AgentPlaytest(workspace);
    }

    /**
     * Returns the definitions of the tools.
     *
     * @return The definitions, in their order.
     */
    static List<ToolDefinition> getDefinitions()
    {
        return TOOLS;
    }

    /**
     * Calls a tool.
     *
     * @param name The name of the tool.
     * @param arguments Its arguments, {@code null} for none.
     * @return The result.
     * @throws InvalidParamsException If the tool is unknown or an argument wrong.
     */
    ToolResult call(String name, JsonValue arguments) throws InvalidParamsException
    {
        final ToolDefinition tool = TOOLS.stream()
                                         .filter(definition -> definition.name().equals(name))
                                         .findFirst()
                                         .orElseThrow(() -> new InvalidParamsException("Unknown tool: " + name));
        final ToolArguments args = new ToolArguments(tool, arguments);
        ToolResult result;
        try
        {
            conflicts.begin();
            workspace.checkDisk();
            result = run(name, args);
        }
        catch (final DefinitionException exception)
        {
            result = ToolResult.refused(Diagnostics.line(exception.getSource() == null ? name : exception.getSource(),
                                                         exception));
        }
        catch (final ResourceException
                     | ImageDecodingException
                     | IOException
                     | IllegalArgumentException
                     | IllegalStateException exception)
        {
            result = ToolResult.refused(Problem.describe(exception));
        }
        return result.withNotes(notes());
    }

    /**
     * Runs a tool.
     *
     * @param name The name.
     * @param args The arguments.
     * @return The result.
     * @throws InvalidParamsException If an argument is wrong.
     * @throws IOException If a file cannot be read.
     */
    private ToolResult run(String name, ToolArguments args) throws InvalidParamsException, IOException
    {
        final ToolResult result;
        if (LIST_FILES.equals(name))
        {
            result = queries.listFiles();
        }
        else if (GET_SCHEMA.equals(name))
        {
            result = schema(args);
        }
        else if (PLAYTEST_PROBES.equals(name))
        {
            result = playtests.probes();
        }
        else if (PLAYTEST.equals(name))
        {
            result = playtests.run(args.text(PATH), args.object(SCRIPT));
        }
        else
        {
            result = runFile(name, args.text(PATH), args);
        }
        return result;
    }

    /**
     * Runs a tool of a file.
     *
     * @param name The name.
     * @param path The path, {@code null} for every file.
     * @param args The arguments.
     * @return The result.
     * @throws InvalidParamsException If an argument is wrong.
     * @throws IOException If a file cannot be read or written.
     */
    private ToolResult runFile(String name, String path, ToolArguments args) throws InvalidParamsException, IOException
    {
        final File file = path == null ? null : AgentFiles.find(workspace, path);
        final ToolResult result;
        if (path != null && file == null)
        {
            result = ToolResult.refused(AgentQueries.NOT_DATA + path);
        }
        else
        {
            result = runFile(name, file, args);
        }
        return result;
    }

    /**
     * Runs a tool of a file found.
     *
     * @param name The name.
     * @param file The file, {@code null} for every file.
     * @param args The arguments.
     * @return The result.
     * @throws InvalidParamsException If an argument is wrong.
     * @throws IOException If a file cannot be read or written.
     */
    private ToolResult runFile(String name, File file, ToolArguments args) throws InvalidParamsException, IOException
    {
        return switch (name)
        {
            case READ_FILE -> queries.readFile(file);
            case VALIDATE -> queries.validate(file);
            case LEVEL_OBJECTS -> queries.levelObjects(file);
            case APPLY -> changes.apply(file, args.array(OPERATIONS), args.text(LABEL));
            case UNDO -> changes.undo(file);
            case REDO -> changes.redo(file);
            case RELOAD -> changes.reload(file);
            case RENDER -> render(file, args);
            default -> save(file, args.text(JOURNAL));
        };
    }

    /**
     * Runs {@value #RENDER}.
     *
     * @param file The file.
     * @param args The arguments.
     * @return The result.
     * @throws InvalidParamsException If a size or the steps are out of range.
     * @throws IOException If the file cannot be read.
     */
    private ToolResult render(File file, ToolArguments args) throws InvalidParamsException, IOException
    {
        final int width = args.count(WIDTH, 1, DocumentPicture.MAX_SIZE, 0);
        final int height = args.count(HEIGHT, 1, DocumentPicture.MAX_SIZE, 0);
        return changes.render(file, width, height, args.count(STEPS, 0, DocumentPicture.MAX_STEPS, 0));
    }

    /**
     * Runs {@value #SAVE}.
     *
     * @param file The file, {@code null} for every changed file.
     * @param journal The journal, {@code null} for none.
     * @return The result.
     * @throws IOException If a file cannot be written.
     */
    private ToolResult save(File file, String journal) throws IOException
    {
        final List<File> found = conflicts.getFound();
        final ToolResult result;
        if (file == null ? found.isEmpty() : !found.contains(file))
        {
            result = changes.save(file, journal == null ? null : AgentJournal.resolve(workspace, journal));
        }
        else
        {
            result = ToolResult.refused(NOT_SAVED);
        }
        return result;
    }

    /**
     * Names the files the current call found changed on the disk under their edits.
     *
     * @return The notes, one per file.
     */
    private List<String> notes()
    {
        final List<String> notes = new ArrayList<>();
        for (final File file : conflicts.getFound())
        {
            notes.add(CONFLICT + AgentFiles.path(workspace, file));
        }
        return notes;
    }

    /**
     * Runs {@value #GET_SCHEMA}.
     *
     * @param args The arguments.
     * @return The result.
     * @throws InvalidParamsException If none or both of the format and the trait are given.
     */
    private ToolResult schema(ToolArguments args) throws InvalidParamsException
    {
        final String format = args.text(FORMAT);
        final String trait = args.text(TRAIT);
        if (format == null == (trait == null))
        {
            throw new InvalidParamsException("Give one of format and trait");
        }
        return queries.getSchema(format, trait);
    }
}
