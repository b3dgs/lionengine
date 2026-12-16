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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * The queries of the agent server (editor-agents.md decisions 3 and 5, ADR-0415): the files of the project, the text
 * of a document, the JSON Schema of a format or a trait, the problems of the files, the objects of a level. A query
 * reads the documents as they are edited: a file named by a query is opened as a document at its first use and kept
 * until the end of the input, as the window keeps the documents of its tabs.
 */
final class AgentQueries
{
    /** Member of a path. */
    static final String PATH = "path";
    /** Member of a format. */
    static final String FORMAT = "format";
    /** Member of the problems. */
    static final String PROBLEMS = "problems";
    /** Prefix of the refusal of a path. */
    static final String NOT_DATA = "Not a data file of the project: ";
    /** Member of the layers of a level. */
    private static final String LAYERS = "/layers/";
    /** Member of the objects of a layer. */
    private static final String OBJECTS = "/objects/";

    /** The workspace. */
    private final Workspace workspace;
    /** The registry. */
    private final EditorRegistry registry;
    /** The check of the files. */
    private final Validator validator;
    /** The changed documents whose files changed on the disk since, until saved. */
    private final Set<File> conflicts = new HashSet<>();

    /**
     * Creates the queries of a workspace.
     *
     * @param workspace The workspace of the project.
     */
    AgentQueries(Workspace workspace)
    {
        this.workspace = workspace;
        registry = workspace.getRegistry();
        validator = new Validator(registry);
    }

    /**
     * Lists the data files: path, format, whether opened, changed and in conflict with the disk, the problem found when
     * the project was opened.
     *
     * @return The result.
     */
    ToolResult listFiles()
    {
        final JsonWriter writer = new JsonWriter();
        writer.beginArray();
        for (final ProjectFile data : workspace.getFiles())
        {
            final File file = data.file();
            final boolean opened = workspace.getDocument(file) != null;
            writer.beginObject().name(PATH).value(AgentFiles.path(workspace, file)).name(FORMAT);
            text(writer, data.format());
            writer.name("opened").value(opened).name("changed").value(opened && workspace.isChanged(file));
            writer.name("conflict").value(conflicts.contains(file)).name("problem");
            text(writer, data.hasProblem() ? Diagnostics.line(AgentFiles.path(workspace, file), data.problem()) : null);
            writer.endObject();
        }
        writer.endArray();
        return ToolResult.text(AgentMessage.compact(writer.toBytes()));
    }

    /**
     * Reads the text of a file: its document as edited when it can be opened, else its bytes on the disk.
     *
     * @param file The data file.
     * @return The result.
     * @throws IOException If the file cannot be read.
     */
    ToolResult readFile(File file) throws IOException
    {
        final byte[] bytes;
        if (workspace.canOpen(file))
        {
            bytes = workspace.open(file).toBytes();
        }
        else
        {
            bytes = Files.readAllBytes(file.toPath());
        }
        return ToolResult.text(new String(bytes, StandardCharsets.UTF_8));
    }

    /**
     * Gives the JSON Schema of a format or of a trait, as the command {@code schema} writes it.
     *
     * @param format The format, {@code null} for a trait.
     * @param trait The registry id of the trait, {@code null} for a format.
     * @return The result, refused for a format or a trait without schema.
     */
    ToolResult getSchema(String format, String trait)
    {
        final String id = format == null ? trait : format;
        final Schema schema = format == null ? registry.getTraits().getSchema(trait) : registry.getSchema(format);
        final ToolResult result;
        if (schema == null)
        {
            result = ToolResult.refused("No schema of " + id);
        }
        else
        {
            final byte[] bytes = new JsonSchemaMapping(registry.getTraits()).write(id, schema);
            result = ToolResult.text(new String(bytes, StandardCharsets.UTF_8));
        }
        return result;
    }

    /**
     * Checks data files with the engine readers of their formats, as {@code validate} does, the documents opened as
     * they are edited.
     *
     * @param file The file, {@code null} for every data file of the project.
     * @return The result: the count of the files checked and the problems, one line each as {@code validate} prints.
     * @throws IOException If a file cannot be read.
     */
    ToolResult validate(File file) throws IOException
    {
        final List<File> files = new ArrayList<>();
        if (file == null)
        {
            for (final ProjectFile data : workspace.getFiles())
            {
                files.add(data.file());
            }
        }
        else
        {
            files.add(file);
        }
        final JsonWriter writer = new JsonWriter();
        writer.beginObject().name("checked").value(files.size()).name(PROBLEMS).beginArray();
        for (final File checked : files)
        {
            final EditDocument document = workspace.getDocument(checked);
            final byte[] bytes = document == null ? Files.readAllBytes(checked.toPath()) : document.toBytes();
            final ProjectFile result = validator.check(checked, folder(checked), bytes);
            if (result.hasProblem())
            {
                writer.value(Diagnostics.line(AgentFiles.path(workspace, checked), result.problem()));
            }
        }
        writer.endArray().endObject();
        return ToolResult.text(AgentMessage.compact(writer.toBytes()));
    }

    /**
     * Lists the objects of a level: layer, index and JSON Pointer of each, its definition file or registry id, name,
     * position and values.
     *
     * @param file The level file.
     * @return The result, refused for a file of another format.
     * @throws IOException If the file cannot be read.
     */
    ToolResult levelObjects(File file) throws IOException
    {
        final EditDocument document = workspace.open(file);
        final ToolResult result;
        if (LevelReader.FORMAT.equals(document.getFormat()))
        {
            final Level level = LevelReader.read(document.getRoot(),
                                                 registry.getLevelProperties(),
                                                 null,
                                                 new TilesetLoader(workspace.getResources(file)));
            final JsonWriter writer = new JsonWriter();
            writer.beginArray();
            final List<LevelLayer> layers = level.layers();
            for (int layer = 0; layer < layers.size(); layer++)
            {
                if (layers.get(layer) instanceof final ObjectLayer objects)
                {
                    writeObjects(writer, layer, objects);
                }
            }
            writer.endArray();
            result = ToolResult.text(AgentMessage.compact(writer.toBytes()));
        }
        else
        {
            result = ToolResult.refused("Not a level: " + AgentFiles.path(workspace, file));
        }
        return result;
    }

    /**
     * Writes the objects of a layer.
     *
     * @param writer The writer.
     * @param layer The index of the layer.
     * @param objects The layer.
     */
    private static void writeObjects(JsonWriter writer, int layer, ObjectLayer objects)
    {
        final List<LevelObject> list = objects.objects();
        for (int index = 0; index < list.size(); index++)
        {
            final LevelObject object = list.get(index);
            writer.beginObject()
                  .name("layer")
                  .value(objects.name())
                  .name("layerIndex")
                  .value(layer)
                  .name("index")
                  .value(index)
                  .name("pointer")
                  .value(LAYERS + layer + OBJECTS + index)
                  .name("file");
            text(writer, object.file() == null ? null : object.file().toString());
            writer.name("id");
            text(writer, object.id());
            writer.name("name");
            text(writer, object.name());
            writer.name("x").value(object.x()).name("y").value(object.y()).name("values");
            if (object.values() == null)
            {
                writer.beginObject().endObject();
            }
            else
            {
                JsonTree.write(writer, object.values());
            }
            writer.endObject();
        }
    }

    /**
     * Keeps the changed documents whose files changed on the disk, as {@link Workspace#checkDisk()} gives them.
     *
     * @param files The files.
     */
    void addConflicts(List<File> files)
    {
        conflicts.addAll(files);
    }

    /**
     * Forgets the conflicts of files saved.
     *
     * @param file The file saved, {@code null} for every file.
     */
    void removeConflicts(File file)
    {
        if (file == null)
        {
            conflicts.removeIf(conflict -> workspace.getDocument(conflict) == null || !workspace.isChanged(conflict));
        }
        else
        {
            conflicts.remove(file);
        }
    }

    /**
     * Writes a text or {@code null}.
     *
     * @param writer The writer.
     * @param text The text, {@code null} for none.
     */
    private static void text(JsonWriter writer, String text)
    {
        if (text == null)
        {
            writer.nullValue();
        }
        else
        {
            writer.value(text);
        }
    }

    /**
     * Gives the folder of the project holding a file, which serves it when no folder holding it is a resource root.
     *
     * @param file The file.
     * @return The folder, {@code null} for the folder of the file.
     */
    private File folder(File file)
    {
        File folder = null;
        final List<File> folders = workspace.getFolders();
        final int count = folders.size();
        for (int i = 0; folder == null && i < count; i++)
        {
            if (file.toPath().startsWith(folders.get(i).toPath()))
            {
                folder = folders.get(i);
            }
        }
        return folder;
    }
}
