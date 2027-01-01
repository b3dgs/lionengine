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

import java.util.EnumMap;
import java.util.Map;

import javax.swing.JCheckBoxMenuItem;
import javax.swing.JPopupMenu;

import com.b3dgs.lionengine.editor.FormatData;
import com.b3dgs.lionengine.editor.FormatKind;
import com.b3dgs.lionengine.editor.ProjectFile;
import com.b3dgs.lionengine.editor.Workspace;

/**
 * The menu of the filter of the project panel (desktop-editor.md, "The project panel", ADR-0630): every kind of files
 * of the project with their number, checked when shown.
 */
final class KindsMenu
{
    /** The name of the item that shows every kind but the technical one. */
    static final String DEFAULT = "defaultKinds";

    /**
     * Creates the menu.
     *
     * @param panel The project panel.
     * @param state The editor's state, which keeps the kinds hidden.
     * @return The menu.
     */
    static JPopupMenu create(ProjectPanel panel, EditorState state)
    {
        final JPopupMenu menu = new JPopupMenu();
        for (final Map.Entry<FormatKind, Integer> count : panel.countKinds().entrySet())
        {
            final FormatKind kind = count.getKey();
            final JCheckBoxMenuItem item = new JCheckBoxMenuItem(kind.getLabel() + " (" + count.getValue() + ")",
                                                                 TreeCells.getIcon(kind),
                                                                 !state.getHiddenKinds().contains(kind));
            item.setName(kind.name());
            item.addActionListener(event ->
            {
                state.setHidden(kind, !item.isSelected());
                panel.update();
            });
            menu.add(item);
        }
        menu.addSeparator();
        final var all = menu.add("Show all but the technical files");
        all.setName(DEFAULT);
        all.addActionListener(event -> panel.showKind(null));
        return menu;
    }

    /**
     * Counts the files of each kind of a project.
     *
     * @param workspace The workspace, {@code null} for none.
     * @return The number of files, by kind that has one.
     */
    static Map<FormatKind, Integer> count(Workspace workspace)
    {
        final Map<FormatKind, Integer> kinds = new EnumMap<>(FormatKind.class);
        if (workspace != null)
        {
            final FormatData formats = workspace.getRegistry().getFormatData();
            for (final ProjectFile file : workspace.getFiles())
            {
                kinds.merge(formats.getKind(file.format()), Integer.valueOf(1), Integer::sum);
            }
        }
        return kinds;
    }

    /**
     * Private constructor.
     */
    private KindsMenu()
    {
        throw new UnsupportedOperationException();
    }
}
