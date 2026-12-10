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
import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.file.FileProvider;

/**
 * Finds the data files under the paths of a command, and opens one as a {@link DataFile}.
 *
 * <p>
 * A file named on the command line is taken whatever its name; a folder is walked recursively, in name order, for its
 * files named {@code *.json}, leaving out the folders {@code target} and {@code node_modules} and the hidden folders
 * (a name starting with {@code .}).
 * </p>
 */
final class DataFiles
{
    /** Extension of the data files. */
    static final String EXTENSION = ".json";

    /**
     * Adds the data files of a path, in name order.
     *
     * @param path An existing file or folder.
     * @param files The list receiving the files.
     */
    static void collect(File path, List<File> files)
    {
        if (path.isDirectory())
        {
            walk(path, files);
        }
        else
        {
            files.add(path);
        }
    }

    /**
     * Opens a data file for its reader.
     *
     * @param file The file.
     * @param source The name of the file in the reports.
     * @param root The root value of the file, read with this source.
     * @return The data file, with the resources of its folder.
     */
    static DataFile open(File file, String source, JsonValue root)
    {
        final File folder = file.getAbsoluteFile().getParentFile();
        return new DataFile(source, root, new Resources(new FileProvider(folder)), new ResourceKey(file.getName()));
    }

    /**
     * Adds the data files of a folder and its sub-folders, in name order.
     *
     * @param folder The folder.
     * @param files The list receiving the files.
     */
    private static void walk(File folder, List<File> files)
    {
        final File[] children = folder.listFiles();
        if (children != null)
        {
            Arrays.sort(children);
            for (final File child : children)
            {
                if (child.isDirectory())
                {
                    walkFolder(child, files);
                }
                else if (child.getName().endsWith(EXTENSION))
                {
                    files.add(child);
                }
            }
        }
    }

    /**
     * Walks a sub-folder, unless it is left out.
     *
     * @param folder The sub-folder.
     * @param files The list receiving the files.
     */
    private static void walkFolder(File folder, List<File> files)
    {
        final String name = folder.getName();
        final boolean skipped = "target".equals(name) || "node_modules".equals(name) || name.startsWith(".");
        if (!skipped)
        {
            walk(folder, files);
        }
    }

    /**
     * Private constructor.
     */
    private DataFiles()
    {
        throw new UnsupportedOperationException();
    }
}
