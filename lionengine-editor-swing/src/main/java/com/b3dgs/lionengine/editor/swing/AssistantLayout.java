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

import java.awt.BorderLayout;
import java.awt.GridLayout;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

/**
 * The layout of the brush palette and its assistant ({@link AssistantView}, ADR-0447): the palette above, the
 * assistant below, each half of the height; in the assistant the cell followed, the list of the tiles offered and the
 * buttons in a row.
 */
final class AssistantLayout
{
    /**
     * Returns the brush palette with the assistant below it.
     *
     * @param palette The component of the brush palette.
     * @param cell The label of the cell followed.
     * @param list The list of the tiles offered.
     * @param buttons The buttons, in a row.
     * @return The panel.
     */
    static JComponent wrap(JComponent palette, JComponent cell, JComponent list, JComponent[] buttons)
    {
        final JPanel row = new JPanel(new GridLayout(1, 0));
        for (final JComponent button : buttons)
        {
            row.add(button);
        }
        final JPanel assistant = new JPanel(new BorderLayout());
        assistant.add(cell, BorderLayout.NORTH);
        assistant.add(new JScrollPane(list), BorderLayout.CENTER);
        assistant.add(row, BorderLayout.SOUTH);
        final JPanel panel = new JPanel(new GridLayout(0, 1));
        panel.add(palette);
        panel.add(assistant);
        return panel;
    }

    /**
     * Private constructor.
     */
    private AssistantLayout()
    {
        throw new UnsupportedOperationException();
    }
}
