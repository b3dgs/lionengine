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
import java.nio.file.Path;
import java.util.List;

/**
 * The paths of the data files of the agent server (editor-agents.md decisions 3 and 5, ADR-0415): a tool names a file
 * by its path relative to the folder of the project holding it, with {@code /} separators, as {@code list_files}
 * gives it, or by an absolute path; a relative path is looked for in the folders of the project in their order.
 */
final class AgentFiles
{
    /** Separator of a path. */
    private static final char SLASH = '/';

    /**
     * Finds a data file of the project.
     *
     * @param workspace The workspace.
     * @param path The path, relative to a folder of the project or absolute.
     * @return The file, absolute and normalized, {@code null} if it is not a data file of the project.
     */
    static File find(Workspace workspace, String path)
    {
        final File given = new File(path);
        File found = null;
        if (given.isAbsolute())
        {
            found = normalized(workspace, given);
        }
        else
        {
            final List<File> folders = workspace.getFolders();
            final int count = folders.size();
            for (int i = 0; found == null && i < count; i++)
            {
                found = normalized(workspace, new File(folders.get(i), path));
            }
        }
        return found;
    }

    /**
     * Gives a file as the workspace lists it.
     *
     * @param workspace The workspace.
     * @param file The file.
     * @return The file, absolute and normalized, {@code null} if it is not a data file of the project.
     */
    private static File normalized(Workspace workspace, File file)
    {
        final ProjectFile data = workspace.getFile(file);
        return data == null ? null : data.file();
    }

    /**
     * Gives the path of a data file relative to the folder of the project holding it.
     *
     * @param workspace The workspace.
     * @param file The data file, absolute and normalized.
     * @return The path, with {@code /} separators; the absolute path if no folder holds it.
     */
    static String path(Workspace workspace, File file)
    {
        final Path target = file.toPath();
        String path = null;
        final List<File> folders = workspace.getFolders();
        final int count = folders.size();
        for (int i = 0; path == null && i < count; i++)
        {
            final Path root = folders.get(i).toPath();
            if (target.startsWith(root))
            {
                path = root.relativize(target).toString().replace(File.separatorChar, SLASH);
            }
        }
        if (path == null)
        {
            path = file.getPath();
        }
        return path;
    }

    /**
     * Private constructor.
     */
    private AgentFiles()
    {
        throw new UnsupportedOperationException();
    }
}
