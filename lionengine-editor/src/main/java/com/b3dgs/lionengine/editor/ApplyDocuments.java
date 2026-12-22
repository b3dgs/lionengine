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
import java.io.PrintStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Finds and opens the documents a journal names, for the command {@code apply} (REQ-EDIT-010, REQ-EDIT-001,
 * edit-documents.md, "Command apply").
 *
 * <p>
 * The key of a group is looked for under the folders given, among the files a {@link Workspace} lists, those named
 * {@code *.autotile} included (ADR-0469): a data file has the key of its path below the nearest
 * folder that holds it and whose path ends with a resource root of the registry ({@link DataFiles#locate}), else below
 * the folder given. A key found in no file or in two files, a file that is not valid or has no edit format, is a
 * failure of the key, kept with its reason; a file that cannot be read is reported on the standard error.
 * </p>
 */
final class ApplyDocuments
{
    /** The registry. */
    private final EditorRegistry registry;
    /** The standard error. */
    private final PrintStream err;
    /** The documents opened, by key, in the order of the keys. */
    private final Map<String, Opened> opened = new LinkedHashMap<>();
    /** The reason of each key that could not be opened. */
    private final Map<String, String> failures = new LinkedHashMap<>();
    /** Whether a file could not be read. */
    private boolean unreadable;

    /**
     * Creates the finder.
     *
     * @param registry The registry of the formats and the resource roots.
     * @param err The standard error.
     */
    ApplyDocuments(EditorRegistry registry, PrintStream err)
    {
        this.registry = registry;
        this.err = err;
    }

    /**
     * Finds and opens the documents of keys.
     *
     * @param keys The keys, in order.
     * @param folders The existing folders to look in.
     */
    void open(Set<String> keys, List<File> folders)
    {
        final Map<String, List<DataFiles.Location>> found = locate(keys, folders);
        for (final String key : keys)
        {
            final List<DataFiles.Location> files = found.get(key);
            if (files == null)
            {
                failures.put(key, "no data file of this key under the folders");
            }
            else if (files.size() > 1)
            {
                failures.put(key, "the key is found in " + files.size() + " files: " + describe(files));
            }
            else
            {
                open(key, files.get(0));
            }
        }
    }

    /**
     * Returns the documents opened.
     *
     * @return The documents, in the order of the keys.
     */
    List<Opened> getOpened()
    {
        return new ArrayList<>(opened.values());
    }

    /**
     * Returns the reason a key could not be opened.
     *
     * @param key The key.
     * @return The reason, {@code null} if the key was opened.
     */
    String getFailure(String key)
    {
        return failures.get(key);
    }

    /**
     * Tells whether a file could not be read.
     *
     * @return {@code true} if one could not.
     */
    boolean isUnreadable()
    {
        return unreadable;
    }

    /**
     * Finds the data files of the keys under the folders.
     *
     * @param keys The keys looked for.
     * @param folders The folders.
     * @return The files found by key, each file once for a key.
     */
    private Map<String, List<DataFiles.Location>> locate(Set<String> keys, List<File> folders)
    {
        final Map<String, List<DataFiles.Location>> found = new LinkedHashMap<>();
        final Set<String> seen = new HashSet<>();
        for (final File folder : folders)
        {
            final List<File> files = new ArrayList<>();
            DataFiles.collectProject(folder, files);
            for (final File file : files)
            {
                final DataFiles.Location location = DataFiles.locate(file, folder, registry.getRoots());
                final String key = location.key();
                if (keys.contains(key) && seen.add(key + '\n' + location.file().toPath().normalize()))
                {
                    found.computeIfAbsent(key, name -> new ArrayList<>()).add(location);
                }
            }
        }
        return found;
    }

    /**
     * Describes files for a report.
     *
     * @param files The files.
     * @return Their paths, separated by a comma.
     */
    private static String describe(List<DataFiles.Location> files)
    {
        final StringBuilder text = new StringBuilder();
        for (final DataFiles.Location location : files)
        {
            if (!text.isEmpty())
            {
                text.append(", ");
            }
            text.append(location.file().getPath());
        }
        return text.toString();
    }

    /**
     * Opens the document of a key.
     *
     * @param key The key.
     * @param location The file of the key.
     */
    private void open(String key, DataFiles.Location location)
    {
        final File file = location.file();
        try
        {
            final byte[] bytes = Files.readAllBytes(file.toPath());
            final String format = DataFiles.formatOf(new JsonReader().read(bytes, file.getPath()));
            final EditFormat edit = format == null ? null : registry.getEditFormat(format, location.folder());
            if (edit == null)
            {
                failures.put(key, file.getPath() + ": no edit format for the format " + format);
            }
            else
            {
                final Resources resources = new Resources(new FileProvider(location.folder()));
                opened.put(key, new Opened(file, EditDocument.open(bytes, new ResourceKey(key), edit, resources)));
            }
        }
        catch (final DefinitionException | ResourceException exception)
        {
            failures.put(key, Diagnostics.describe(exception));
        }
        catch (final IOException exception)
        {
            err.println("Cannot read " + file.getPath() + ": " + Diagnostics.describe(exception));
            failures.put(key, "the file cannot be read: " + file.getPath());
            unreadable = true;
        }
    }

    /**
     * A document opened from a file.
     *
     * @param file The file it was read from.
     * @param document The document, changed by the replay.
     */
    record Opened(File file, EditDocument document)
    {
    }
}
