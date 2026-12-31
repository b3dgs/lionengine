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

import com.b3dgs.lionengine.editor.FormatKind;
import com.b3dgs.lionengine.editor.ProjectFile;

/**
 * An entry of the file tree: a folder, a kind of files or a data file.
 *
 * @param file The folder or the data file, {@code null} for a kind.
 * @param kind The kind of the files or of the data file, {@code null} for a folder.
 * @param data The data file, {@code null} for a folder or a kind.
 * @param label The label shown.
 */
record TreeEntry(File file, FormatKind kind, ProjectFile data, String label)
{
    /**
     * Creates the entry of a folder.
     *
     * @param folder The folder.
     * @param label The label shown.
     * @return The entry.
     */
    static TreeEntry ofFolder(File folder, String label)
    {
        return new TreeEntry(folder, null, null, label);
    }

    /**
     * Creates the entry of the files of a kind.
     *
     * @param kind The kind.
     * @param count The number of files.
     * @return The entry.
     */
    static TreeEntry ofKind(FormatKind kind, int count)
    {
        return new TreeEntry(null, kind, null, kind.getLabel() + " (" + count + ")");
    }

    /**
     * Tells whether the entry is a data file.
     *
     * @return {@code true} for a data file, {@code false} for a folder or a kind.
     */
    boolean isData()
    {
        return data != null;
    }

    /**
     * Returns what tells the entry from the others when the tree is built again.
     *
     * @return The folder or the data file, else the kind.
     */
    Object key()
    {
        return file == null ? kind : file;
    }

    @Override
    public String toString()
    {
        return label;
    }
}
