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

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.graphics.PngEncoder;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The playtest tools of the agent server (playtest-bots.md, "The agent server", ADR-0421): the actions and the probes
 * of the game, and the run of a script, a file of the project or given inline, on the levels in their edited state, so
 * an agent changes a level, runs a playtest on it, then saves. A launcher without playtest hook, a script that is not
 * valid or a level the game refuses is a result marked as an error; a script whose expectations fail is a report.
 */
final class AgentPlaytest
{
    /** Refusal without hook. */
    static final String NO_HOOK = "The launcher gives no playtest hook";
    /** Separator of a message and its value. */
    private static final String COLON = ": ";
    /** Member of a name. */
    private static final String NAME = "name";
    /** Member of a type. */
    private static final String TYPE = "type";

    /** The workspace. */
    private final Workspace workspace;

    /**
     * Creates the tools of a workspace.
     *
     * @param workspace The workspace of the project.
     */
    AgentPlaytest(Workspace workspace)
    {
        this.workspace = workspace;
    }

    /**
     * Gives the actions and the probes of the game.
     *
     * @return The result: the actions with their kind, the probes with their type, unit, description and whether an
     *         event, {@value PlaytestProbe#ENDED} last; refused without hook.
     */
    ToolResult probes()
    {
        final PlaytestGame game = workspace.getRegistry().getPlaytest();
        final ToolResult result;
        if (game == null)
        {
            result = ToolResult.refused(NO_HOOK);
        }
        else
        {
            final JsonWriter writer = JsonWriter.compact();
            writer.beginObject().name("actions").beginArray();
            for (final Action action : workspace.getRegistry().getActions())
            {
                writer.beginObject().name(NAME).value(action.name());
                writer.name("kind").value(lower(action.kind().name())).endObject();
            }
            writer.endArray().name("probes").beginArray();
            for (final PlaytestProbe probe : game.getProbes())
            {
                writeProbe(writer, probe.name(), probe.type(), probe.unit(), probe.description(), probe.event());
            }
            writeProbe(writer,
                       PlaytestProbe.ENDED,
                       PlaytestProbe.Type.BOOLEAN,
                       "",
                       "Whether the play ended: the game over or the level left; the run stops after it.",
                       false);
            writer.endArray().endObject();
            result = ToolResult.text(AgentMessage.text(writer));
        }
        return result;
    }

    /**
     * Runs a script.
     *
     * @param path The path of a script of the project, {@code null} for a script given inline.
     * @param inline The script given inline, {@code null} for a file.
     * @return The result: the report, then the pictures as images; refused without hook, for a path that is not a
     *         script of the project or a level that is not a data file of the project.
     * @throws InvalidParamsException If none or both of the path and the script are given.
     * @throws IOException If the script cannot be read or a picture encoded.
     * @throws com.b3dgs.lionengine.DefinitionException If the script is not valid, or the level or a file it names is
     *             refused.
     * @throws IllegalArgumentException If the game refuses the level.
     * @throws IllegalStateException If the game gives a value not of the type of its probe.
     */
    ToolResult run(String path, JsonObject inline) throws InvalidParamsException, IOException
    {
        if (path == null == (inline == null))
        {
            throw new InvalidParamsException("Give one of path and script");
        }
        final ToolResult result;
        if (workspace.getRegistry().getPlaytest() == null)
        {
            result = ToolResult.refused(NO_HOOK);
        }
        else if (path == null)
        {
            result = runInline(inline);
        }
        else
        {
            result = runFile(path);
        }
        return result;
    }

    /**
     * Runs a script of the project, in its edited state when it is opened.
     *
     * @param path The path of the script.
     * @return The result.
     * @throws IOException If the script cannot be read or a picture encoded.
     */
    private ToolResult runFile(String path) throws IOException
    {
        final File file = AgentFiles.find(workspace, path);
        final ProjectFile data = file == null ? null : workspace.getFile(file);
        final ToolResult result;
        if (data == null)
        {
            result = ToolResult.refused(AgentQueries.NOT_DATA + path);
        }
        else if (data.hasProblem())
        {
            result = ToolResult.refused(Diagnostics.line(path, data.problem()));
        }
        else if (!PlaytestSchema.FORMAT.equals(data.format()))
        {
            result = ToolResult.refused("Not a playtest script" + COLON + path);
        }
        else
        {
            final JsonValue root = workspace.open(file).getRoot();
            final PlaytestScript script = PlaytestReader.read(root, workspace.getRegistry());
            result = run(path, script, workspace.getEditedResources(file));
        }
        return result;
    }

    /**
     * Runs a script given inline, its level read with the resources of the data file of its key.
     *
     * @param inline The script.
     * @return The result.
     * @throws IOException If a picture cannot be encoded.
     */
    private ToolResult runInline(JsonObject inline) throws IOException
    {
        final PlaytestScript script = PlaytestReader.read(inline, workspace.getRegistry());
        final File level = workspace.findData(script.level());
        final ToolResult result;
        if (level == null)
        {
            result = ToolResult.refused("Level not a data file of the project" + COLON + script.level());
        }
        else
        {
            result = run(null, script, workspace.getEditedResources(level));
        }
        return result;
    }

    /**
     * Runs a script read.
     *
     * @param path The path of the script, {@code null} for a script given inline.
     * @param script The script.
     * @param resources The resources of its level, in the state of the editor.
     * @return The result: the report, then the pictures.
     * @throws IOException If a picture cannot be encoded.
     */
    private ToolResult run(String path, PlaytestScript script, Resources resources) throws IOException
    {
        final EditorRegistry registry = workspace.getRegistry();
        final PlaytestResult result = new PlaytestRunner(registry, registry.getPlaytest()).run(script, resources, true);
        final List<byte[]> pictures = new ArrayList<>();
        final List<String> files = new ArrayList<>();
        for (final PlaytestResult.Frame frame : result.frames())
        {
            final ByteArrayOutputStream png = new ByteArrayOutputStream();
            new PngEncoder().encode(frame.picture(), png);
            pictures.add(png.toByteArray());
            files.add(null);
        }
        final JsonWriter report = PlaytestReport.write(JsonWriter.compact(), path, script, result, files);
        return ToolResult.text(AgentMessage.text(report), pictures);
    }

    /**
     * Writes a probe.
     *
     * @param writer The writer, in an array.
     * @param name The name.
     * @param type The type.
     * @param unit The unit, empty for none.
     * @param description The description.
     * @param event {@code true} for an event.
     */
    private static void writeProbe(JsonWriter writer,
                                   String name,
                                   PlaytestProbe.Type type,
                                   String unit,
                                   String description,
                                   boolean event)
    {
        writer.beginObject().name(NAME).value(name).name(TYPE).value(lower(type.name()));
        writer.name("unit").value(unit).name("description").value(description).name("event").value(event);
        writer.endObject();
    }

    /**
     * Writes a constant in lower case.
     *
     * @param name The name of the constant.
     * @return The name in lower case.
     */
    private static String lower(String name)
    {
        return name.toLowerCase(Locale.ROOT);
    }
}
