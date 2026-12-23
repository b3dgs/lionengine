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

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;

/**
 * The files an import writes into a folder (level-format.md, "Import of Tiled and LDtk"): each with its name, its key
 * in the resources of the folder and its bytes; checked by the readers of their formats as {@code validate} checks
 * them, then written, never over an existing file.
 *
 * <p>
 * The key of a file is its path in the resource root of the folder, the nearest folder holding it whose path ends with
 * a resource root of the registry, as {@code validate} reads it ({@link DataFiles#locate(File, File, List)}); under no
 * root, its name in the folder. A file of the folder that has the same bytes is kept and not written again (a tileset
 * shared by two imported levels); one of other bytes is not overwritten: the import is refused.
 * </p>
 */
final class ImportOutput
{
    /** A name in the folder, to locate its resource root. */
    private static final String PROBE = "level" + DataFiles.EXTENSION;

    /** The folder. */
    private final File folder;
    /** The resource roots of the registry. */
    private final List<String> roots;
    /** The resource root of the folder. */
    private final File root;
    /** The files, in the order they were added. */
    private final List<File> files = new ArrayList<>();
    /** The key of each file. */
    private final List<ResourceKey> keys = new ArrayList<>();
    /** The bytes of each file. */
    private final List<byte[]> contents = new ArrayList<>();

    /**
     * Creates the files of an import into a folder.
     *
     * @param folder The folder, existing.
     * @param roots The resource roots of the registry.
     */
    ImportOutput(File folder, List<String> roots)
    {
        super();

        this.folder = folder;
        this.roots = roots;
        root = DataFiles.locate(file(PROBE), folder, roots).folder();
    }

    /**
     * Returns the resources of the folder: its resource root.
     *
     * @return The resources the written files are read with.
     */
    Resources resources()
    {
        return new Resources(new FileProvider(root));
    }

    /**
     * Tells whether a file of a name was added.
     *
     * @param name The name of the file in the folder.
     * @return {@code true} if a file of that name was added.
     */
    boolean has(String name)
    {
        return indexOf(file(name)) >= 0;
    }

    /**
     * Returns the key a file of the folder has in its resources.
     *
     * @param name The name of the file in the folder.
     * @return The key.
     */
    ResourceKey key(String name)
    {
        return DataFiles.key(file(name), folder, roots);
    }

    /**
     * Adds a file.
     *
     * @param name The name of the file in the folder, not added yet.
     * @param bytes The bytes of the file.
     * @return The key of the file.
     */
    ResourceKey add(String name, byte[] bytes)
    {
        final ResourceKey key = key(name);
        files.add(file(name));
        keys.add(key);
        contents.add(bytes);
        return key;
    }

    /**
     * Returns a file of the folder.
     *
     * @param name The name of the file in the folder.
     * @return The file.
     */
    File file(String name)
    {
        return folder.toPath().resolve(name).toFile();
    }

    /**
     * Checks every file with the reader of its format, the files of the import served before those of the folder, as
     * {@code validate} would check them once written.
     *
     * @param registry The registry of the formats.
     * @throws com.b3dgs.lionengine.DefinitionException If a file is not valid, its source the path of the file.
     * @throws IllegalStateException If the format of a file is not registered.
     */
    void check(EditorRegistry registry)
    {
        final StreamProvider served = new StreamProvider();
        final int count = files.size();
        for (int i = 0; i < count; i++)
        {
            final byte[] bytes = contents.get(i);
            served.register(keys.get(i), () -> new ByteArrayInputStream(bytes));
        }
        final Resources resources = new Resources(served, new FileProvider(root));
        final JsonReader reader = new JsonReader();
        for (int i = 0; i < count; i++)
        {
            final String source = files.get(i).getPath();
            final JsonValue value = reader.read(contents.get(i), source);
            final String format = DataFiles.formatOf(value);
            final FormatReader formatReader = registry.getReader(format);
            if (formatReader == null)
            {
                throw new IllegalStateException("Format not registered, the EngineExtension not given: " + format);
            }
            formatReader.read(new DataFile(source, value, resources, keys.get(i), null));
        }
    }

    /**
     * Writes the files, the existing ones of the same bytes left as they are.
     *
     * @return The files written, in the order they were added; unmodifiable.
     * @throws FileAlreadyExistsException If a file of the folder has other bytes; nothing is written.
     * @throws IOException If a file cannot be read or written; the files written before it are deleted.
     */
    List<File> write() throws IOException
    {
        final boolean[] kept = new boolean[files.size()];
        final int count = files.size();
        for (int i = 0; i < count; i++)
        {
            final Path path = files.get(i).toPath();
            if (Files.exists(path))
            {
                if (!Arrays.equals(contents.get(i), Files.readAllBytes(path)))
                {
                    throw new FileAlreadyExistsException(path.toString(), null, "Not written over by an import");
                }
                kept[i] = true;
            }
        }
        final List<File> written = new ArrayList<>();
        try
        {
            for (int i = 0; i < count; i++)
            {
                if (!kept[i])
                {
                    Files.write(files.get(i).toPath(), contents.get(i), StandardOpenOption.CREATE_NEW);
                    written.add(files.get(i));
                }
            }
        }
        catch (final IOException exception)
        {
            undo(written, exception);
            throw exception;
        }
        return Collections.unmodifiableList(written);
    }

    /**
     * Deletes the files written by a failed write.
     *
     * @param written The files written.
     * @param failure The failure, which receives the failures of the deletions.
     */
    private static void undo(List<File> written, IOException failure)
    {
        for (final File file : written)
        {
            try
            {
                Files.deleteIfExists(file.toPath());
            }
            catch (final IOException exception)
            {
                failure.addSuppressed(exception);
            }
        }
    }

    /**
     * Returns the index of a file.
     *
     * @param file The file.
     * @return Its index, {@code -1} if it was not added.
     */
    private int indexOf(File file)
    {
        int index = -1;
        final int count = files.size();
        for (int i = 0; index < 0 && i < count; i++)
        {
            if (files.get(i).equals(file))
            {
                index = i;
            }
        }
        return index;
    }
}
