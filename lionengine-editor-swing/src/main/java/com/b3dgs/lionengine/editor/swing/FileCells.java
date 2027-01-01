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

import java.awt.Component;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JList;

import com.b3dgs.lionengine.editor.FormatData;
import com.b3dgs.lionengine.editor.ProjectFile;
import com.b3dgs.lionengine.editor.ProjectPaths;
import com.b3dgs.lionengine.editor.Workspace;

/**
 * Draws the files of a list: the icon of their kind, their short name, their folder and their format.
 */
@SuppressWarnings("serial")
final class FileCells extends DefaultListCellRenderer
{
    /** The separator of the names of the project. */
    private static final char SEPARATOR = '/';

    /** The workspace. */
    private final transient Workspace workspace;

    /**
     * Creates the renderer.
     *
     * @param workspace The workspace.
     */
    FileCells(Workspace workspace)
    {
        super();
        this.workspace = workspace;
    }

    /**
     * Returns the text of a file.
     *
     * @param file The file.
     * @return Its short name, its folder in the project and the name of its format.
     */
    String getText(ProjectFile file)
    {
        final FormatData formats = workspace.getRegistry().getFormatData();
        final String name = ProjectPaths.getName(workspace.getFolders(), file.file());
        final String folder = name.substring(0, Math.max(0, name.lastIndexOf(SEPARATOR)));
        return String.join("   -   ", FileNames.getShort(file.file()), folder, formats.getLabel(file.format()));
    }

    @Override
    public Component getListCellRendererComponent(JList<?> list,
                                                  Object value,
                                                  int index,
                                                  boolean selected,
                                                  boolean focused)
    {
        super.getListCellRendererComponent(list, value, index, selected, focused);
        if (value instanceof final ProjectFile file)
        {
            setText(getText(file));
            setIcon(TreeCells.getIcon(workspace.getRegistry().getFormatData().getKind(file.format())));
        }
        return this;
    }
}
