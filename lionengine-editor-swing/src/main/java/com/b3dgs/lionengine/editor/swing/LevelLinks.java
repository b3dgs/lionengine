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
package com.b3dgs.lionengine.editor.swing;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * What the inspector of an exit of the level tab offers (REQ-EDIT-015, ADR-0436): the level files of the project in
 * the resources of the level file, and the entries of a target level, read by the level reader of the engine from its
 * document when it is open (the level itself included), else from its file. Thread: the Swing event thread.
 */
final class LevelLinks
{
    /** The workspace. */
    private final Workspace workspace;
    /** The level file. */
    private final File file;

    /**
     * Creates the links of a level file.
     *
     * @param workspace The workspace.
     * @param file The level file.
     */
    LevelLinks(Workspace workspace, File file)
    {
        super();

        this.workspace = workspace;
        this.file = file;
    }

    /**
     * Returns the level files a level may lead to.
     *
     * @return Their keys in the resources of the level file, the level files of the project without problem under its
     *         resource folder; empty once the document is closed.
     */
    List<String> getLevels()
    {
        return getKeys(workspace, file, LevelReader.FORMAT);
    }

    /**
     * Adds the names of the entries of a level, in the order of the level.
     *
     * @param names The names, added.
     * @param level The level.
     */
    private static void addEntries(List<String> names, Level level)
    {
        final List<LevelLayer> layers = level.layers();
        for (int i = 0; i < layers.size(); i++)
        {
            if (layers.get(i) instanceof final ObjectLayer objects)
            {
                for (int j = 0; j < objects.entries().size(); j++)
                {
                    names.add(objects.entries().get(j).name());
                }
            }
        }
    }

    /**
     * Returns the entries of a level file.
     *
     * @param key The key of the level file in the resources of the level file.
     * @return The names of its entries, in the order of the level, as its open document holds them, else as its file
     *         holds them; empty if it cannot be read.
     */
    List<String> getEntries(String key)
    {
        final List<String> names = new ArrayList<>();
        final Refusals.Attempt<Level> level = Refusals.attempt(() -> LevelReader.read(getRoot(key),
                                                                                       workspace.getRegistry()
                                                                                                .getLevelProperties(),
                                                                                       null));
        if (!level.isRefused())
        {
            addEntries(names, level.value());
        }
        return names;
    }

    /**
     * Returns the root of a level file: its open document, else its file.
     *
     * @param key The key of the level file in the resources of the level file.
     * @return The root.
     * @throws ResourceException If the file cannot be read.
     * @throws DefinitionException If the file is not a JSON document.
     */
    JsonValue getRoot(String key)
    {
        final EditDocument own = workspace.getDocument(file);
        final File folder = own == null ? null : ProjectPaths.getResourceFolder(getFolder(file), own.getKey());
        final EditDocument open = folder == null ? null : workspace.getDocument(new File(folder, key));
        final JsonValue root;
        if (open != null)
        {
            root = open.getRoot();
        }
        else
        {
            final Resources resources = workspace.getResources(file);
            final JsonReader reader = new JsonReader();
            root = reader.read(resources.readBytes(new ResourceKey(key), reader.getMaxDocumentSize()), key);
        }
        return root;
    }

    /**
     * Returns a file as an absolute normalized path.
     *
     * @param file The file.
     * @return The absolute normalized file.
     */
    private static File getFolder(File file)
    {
        return file.getAbsoluteFile().toPath().normalize().toFile();
    }

    /**
     * Returns the resource folder of a level file: the folder its key starts from.
     *
     * @param workspace The workspace.
     * @param file The level file, opened.
     * @return The folder.
     * @throws IllegalStateException If the document is closed.
     */
    static File getResourceFolder(Workspace workspace, File file)
    {
        final EditDocument document = workspace.getDocument(file);
        if (document == null)
        {
            throw new IllegalStateException("Document closed: " + file);
        }
        return ProjectPaths.getResourceFolder(getFolder(file), document.getKey());
    }

    /**
     * Returns the files of a format a level file may name.
     *
     * @param workspace The workspace.
     * @param file The level file.
     * @param format The format.
     * @return Their keys in the resources of the level file, the files of the project without problem under its
     *         resource folder; empty once the document is closed.
     */
    static List<String> getKeys(Workspace workspace, File file, String format)
    {
        final EditDocument document = workspace.getDocument(file);
        List<String> keys = List.of();
        if (document != null)
        {
            final File folder = ProjectPaths.getResourceFolder(getFolder(file), document.getKey());
            keys = ProjectPaths.getKeys(workspace, folder, format);
        }
        return keys;
    }
}
