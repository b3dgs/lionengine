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
import java.util.List;

import com.b3dgs.lionengine.editor.ProjectFile;
import com.b3dgs.lionengine.editor.ProjectPaths;
import com.b3dgs.lionengine.editor.Workspace;

/**
 * The short names of the data files in the window (desktop-editor.md, "The project panel"): without their extension
 * {@code .json}, which nearly every data file has, and after their folder where another file has the same name.
 */
final class FileNames
{
    /** The extension left out. */
    static final String EXTENSION = ".json";
    /** The separator of a folder and a name. */
    private static final String SEPARATOR = "/";

    /**
     * Returns the short name of a file.
     *
     * @param file The file.
     * @return Its name without {@value #EXTENSION}.
     */
    static String getShort(File file)
    {
        final String name = file.getName();
        return name.endsWith(EXTENSION) ? name.substring(0, name.length() - EXTENSION.length()) : name;
    }

    /**
     * Returns the short name of a file after the name of its folder.
     *
     * @param file The file.
     * @return The names, {@code folder/name}.
     */
    static String getInFolder(File file)
    {
        final File folder = file.getParentFile();
        return folder == null ? getShort(file) : folder.getName() + SEPARATOR + getShort(file);
    }

    /**
     * Returns the short name of a file of a project, after its folder when another file has the same name.
     *
     * @param files The files of the project.
     * @param file The file.
     * @return The name.
     */
    static String getUnique(List<ProjectFile> files, File file)
    {
        final String name = file.getName();
        int count = 0;
        for (final ProjectFile other : files)
        {
            if (other.file().getName().equals(name))
            {
                count++;
            }
        }
        return count > 1 ? getInFolder(file) : getShort(file);
    }

    /**
     * Returns the path of a file of a project.
     *
     * @param workspace The workspace.
     * @param file The file.
     * @return Its path from its folder of the project.
     */
    static String getPath(Workspace workspace, File file)
    {
        return ProjectPaths.getName(workspace.getFolders(), file);
    }

    /**
     * Returns the icon of the kind of a file of a project.
     *
     * @param workspace The workspace.
     * @param file The file.
     * @return The icon, {@code null} for a file the project does not list.
     */
    static EditorIcon getIcon(Workspace workspace, File file)
    {
        final ProjectFile listed = workspace.getFile(file);
        return listed == null
                ? null
                : TreeCells.getIcon(workspace.getRegistry().getFormatData().getKind(listed.format()));
    }

    /**
     * Private constructor.
     */
    private FileNames()
    {
        throw new UnsupportedOperationException();
    }
}
