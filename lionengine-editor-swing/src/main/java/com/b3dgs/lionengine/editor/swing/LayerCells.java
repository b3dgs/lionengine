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
import java.awt.Component;
import java.util.function.IntFunction;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.ListCellRenderer;

/**
 * Draws a layer of the level tab in its list (level-format.md, "Level tab", ADR-0630): the icon of its kind, its text,
 * and at the end the eye that tells whether the view shows it.
 */
final class LayerCells implements ListCellRenderer<String>
{
    /** The gap around the parts, in pixels. */
    private static final int GAP = 4;

    /** Gives the icon of the kind of the layer of a row. */
    private final IntFunction<Icon> icons;
    /** The icon and the text. */
    private final JLabel label = new JLabel();
    /** The eye. */
    private final JLabel eye = new JLabel();
    /** The row. */
    private final JPanel panel = new JPanel(new BorderLayout());

    /**
     * Creates the renderer.
     *
     * @param icons Gives the icon of the kind of the layer of a row.
     */
    LayerCells(IntFunction<Icon> icons)
    {
        super();
        this.icons = icons;
        panel.setBorder(BorderFactory.createEmptyBorder(GAP / 2, GAP, GAP / 2, GAP));
        panel.add(label, BorderLayout.CENTER);
        panel.add(eye, BorderLayout.LINE_END);
    }

    @Override
    public Component getListCellRendererComponent(JList<? extends String> list,
                                                  String value,
                                                  int index,
                                                  boolean selected,
                                                  boolean focused)
    {
        final boolean hidden = value.endsWith(LayerList.HIDDEN);
        label.setText(value);
        label.setIcon(icons.apply(index));
        label.setFont(list.getFont());
        label.setForeground(selected ? list.getSelectionForeground() : list.getForeground());
        eye.setIcon(hidden ? EditorIcon.HIDDEN : EditorIcon.SHOWN);
        panel.setBackground(selected ? list.getSelectionBackground() : list.getBackground());
        panel.getAccessibleContext().setAccessibleName(value);
        return panel;
    }
}
