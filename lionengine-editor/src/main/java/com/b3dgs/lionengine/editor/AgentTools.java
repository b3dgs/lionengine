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
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * The tools of the agent server (editor-agents.md decision 3, ADR-0415): their definitions, which {@code tools/list}
 * gives, and their calls. A call names its file by a path of {@link AgentFiles}; a file that is not a data file of the
 * project, a format without schema or a file the engine refuses is a result marked as an error, never an error of the
 * protocol.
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
    /** Argument of a path. */
    static final String PATH = "path";
    /** Argument of a format. */
    static final String FORMAT = "format";
    /** Argument of a trait. */
    static final String TRAIT = "trait";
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
                       "Lists the data files of the project: path, format, whether opened and changed, problem."));
        tools.add(tool(READ_FILE,
                       "Reads the JSON text of a data file, as edited when opened.",
                       text(PATH, FILE, true)));
        tools.add(tool(GET_SCHEMA,
                       "Gives the JSON Schema (draft 2020-12) of a format or of a trait, one of them.",
                       text(FORMAT, "A format, as lionengine.level.", false),
                       text(TRAIT, "The registry id of a trait, as lionengine:movable.", false)));
        tools.add(tool(VALIDATE,
                       "Checks data files with the engine readers of their formats, the opened documents as edited.",
                       text(PATH, "One file, every file of the project if not given.", false)));
        tools.add(tool(LEVEL_OBJECTS,
                       "Lists the objects of a level: layer, index, JSON Pointer, file or id, name, position, values.",
                       text(PATH, FILE, true)));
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

    /** The workspace. */
    private final Workspace workspace;
    /** The queries. */
    private final AgentQueries queries;

    /**
     * Creates the tools of a workspace.
     *
     * @param workspace The workspace of the project.
     */
    AgentTools(Workspace workspace)
    {
        this.workspace = workspace;
        queries = new AgentQueries(workspace);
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
            result = run(name, args);
        }
        catch (final DefinitionException exception)
        {
            result = ToolResult.refused(Diagnostics.line(exception.getSource() == null ? name : exception.getSource(),
                                                         exception));
        }
        catch (final ResourceException | IOException | IllegalArgumentException | IllegalStateException exception)
        {
            result = ToolResult.refused(ValidateCommand.describe(exception));
        }
        return result;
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
        else
        {
            result = runFile(name, args.text(PATH));
        }
        return result;
    }

    /**
     * Runs a tool of a file.
     *
     * @param name The name.
     * @param path The path, {@code null} for every file.
     * @return The result.
     * @throws IOException If a file cannot be read.
     */
    private ToolResult runFile(String name, String path) throws IOException
    {
        final File file = path == null ? null : AgentFiles.find(workspace, path);
        final ToolResult result;
        if (path != null && file == null)
        {
            result = ToolResult.refused(AgentQueries.NOT_DATA + path);
        }
        else if (READ_FILE.equals(name))
        {
            result = queries.readFile(file);
        }
        else if (VALIDATE.equals(name))
        {
            result = queries.validate(file);
        }
        else
        {
            result = queries.levelObjects(file);
        }
        return result;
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
