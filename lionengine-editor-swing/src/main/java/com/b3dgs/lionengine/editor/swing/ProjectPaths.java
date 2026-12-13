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
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.editor.ProjectFile;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The names of the files of a project as the window shows them, and the keys of the files a data file may name.
 */
final class ProjectPaths
{
    /** The separator of the names shown. */
    private static final char SEPARATOR = '/';

    /**
     * Returns the folder of a project holding a file.
     *
     * @param folders The folders of the project.
     * @param file The file, absolute and normalized.
     * @return The first folder holding the file, {@code null} if none.
     */
    static File getFolder(List<File> folders, File file)
    {
        final Path path = file.toPath();
        File found = null;
        for (int i = 0; i < folders.size() && found == null; i++)
        {
            if (path.startsWith(folders.get(i).toPath()))
            {
                found = folders.get(i);
            }
        }
        return found;
    }

    /**
     * Returns the name of a file shown: its path below the folder of the project holding it, after the name of that
     * folder, with {@code /} separators.
     *
     * @param folders The folders of the project.
     * @param file The file, absolute and normalized.
     * @return The name, the path of the file when no folder holds it.
     */
    static String getName(List<File> folders, File file)
    {
        final File folder = getFolder(folders, file);
        final String name;
        if (folder == null)
        {
            name = file.getPath();
        }
        else
        {
            final String relative = folder.toPath().relativize(file.toPath()).toString();
            name = folder.getName() + SEPARATOR + relative.replace(File.separatorChar, SEPARATOR);
        }
        return name;
    }

    /**
     * Returns the folder of the resources a data file is read with, from its key in them.
     *
     * @param file The data file, absolute and normalized.
     * @param key The key of the file in the resources of its folder.
     * @return The folder: the file without the segments of its key.
     */
    static File getResourceFolder(File file, ResourceKey key)
    {
        File folder = file;
        final String path = key.path();
        for (int i = 0; i < path.length(); i++)
        {
            if (path.charAt(i) == SEPARATOR)
            {
                folder = folder.getParentFile();
            }
        }
        return folder.getParentFile();
    }

    /**
     * Returns the keys of the files of a format that a data file may name: the files of the project of that format,
     * without problem, under the folder of the resources of the data file.
     *
     * @param workspace The workspace.
     * @param folder The folder of the resources of the data file ({@link #getResourceFolder(File, ResourceKey)}).
     * @param format The format of the files.
     * @return Their keys in the resources of the folder, in the order of the workspace; a new list.
     */
    static List<String> getKeys(Workspace workspace, File folder, String format)
    {
        final Path root = folder.toPath();
        final List<String> keys = new ArrayList<>();
        for (final ProjectFile data : workspace.getFiles())
        {
            final Path path = data.file().toPath();
            if (format.equals(data.format()) && !data.hasProblem() && path.startsWith(root))
            {
                keys.add(root.relativize(path).toString().replace(File.separatorChar, SEPARATOR));
            }
        }
        return keys;
    }

    /**
     * Private constructor.
     */
    private ProjectPaths()
    {
        throw new UnsupportedOperationException();
    }
}
