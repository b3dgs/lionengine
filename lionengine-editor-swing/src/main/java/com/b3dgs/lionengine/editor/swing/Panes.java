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

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToolBar;

import com.formdev.flatlaf.util.UIScale;

/**
 * The arrangements of the parts of the window, the same everywhere (ADR-0630).
 */
final class Panes
{
    /** The gap around the parts of a line, in pixels. */
    private static final int GAP = 4;
    /** What a notch of the wheel scrolls, in pixels at scale 1. */
    private static final int UNIT = 16;

    /**
     * Creates a panel of three parts, the middle one taking the room left.
     *
     * @param top The part at the top, {@code null} for none.
     * @param middle The part in the middle, {@code null} for none.
     * @param bottom The part at the bottom, {@code null} for none.
     * @return The panel.
     */
    static JPanel stack(JComponent top, JComponent middle, JComponent bottom)
    {
        final JPanel panel = new JPanel(new BorderLayout());
        add(panel, top, BorderLayout.NORTH);
        add(panel, middle, BorderLayout.CENTER);
        add(panel, bottom, BorderLayout.SOUTH);
        return panel;
    }

    /**
     * Creates a line of two parts, the first one taking the room left.
     *
     * @param first The first part.
     * @param last The part at the end.
     * @return The panel.
     */
    static JPanel line(JComponent first, JComponent last)
    {
        final JPanel panel = new JPanel(new BorderLayout(GAP, 0));
        panel.setBorder(BorderFactory.createEmptyBorder(GAP, GAP, GAP, GAP));
        panel.add(first, BorderLayout.CENTER);
        panel.add(last, BorderLayout.LINE_END);
        return panel;
    }

    /**
     * Creates a tool bar.
     *
     * @param components Its components, {@code null} for a separator.
     * @return The bar.
     */
    static JToolBar bar(JComponent... components)
    {
        final JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        for (final JComponent component : components)
        {
            if (component == null)
            {
                bar.addSeparator();
            }
            else
            {
                bar.add(component);
            }
        }
        return bar;
    }

    /**
     * Lets a component scroll, without a border.
     *
     * @param component The component.
     * @return The scroll pane.
     */
    static JScrollPane scroll(JComponent component)
    {
        final JScrollPane scroll = new JScrollPane(component);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(UIScale.scale(UNIT));
        return scroll;
    }

    /**
     * Adds a part to a panel.
     *
     * @param panel The panel.
     * @param part The part, {@code null} for none.
     * @param place Its place.
     */
    private static void add(JPanel panel, JComponent part, String place)
    {
        if (part != null)
        {
            panel.add(part, place);
        }
    }

    /**
     * Private constructor.
     */
    private Panes()
    {
        throw new UnsupportedOperationException();
    }
}
