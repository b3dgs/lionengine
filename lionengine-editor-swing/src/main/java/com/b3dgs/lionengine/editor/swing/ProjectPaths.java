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
import java.util.List;

/**
 * The names of the files of a project as the window shows them.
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
     * Private constructor.
     */
    private ProjectPaths()
    {
        throw new UnsupportedOperationException();
    }
}
