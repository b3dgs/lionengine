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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.BorderLayout;
import java.awt.Dimension;

import javax.swing.JComponent;
import javax.swing.JPanel;

import org.junit.jupiter.api.Test;

/**
 * Test the layout of the bars of the views without display: one row when the width is unknown or enough, wrapped rows
 * otherwise, their height as the preferred height, the invisible components left out, the minimum width that of the
 * widest component.
 */
final class WrapLayoutTest
{
    /** The width of a control, in AWT units. */
    private static final int CONTROL = 100;
    /** The height of a control, in AWT units. */
    private static final int HEIGHT = 20;
    /** The controls of a bar. */
    private static final int CONTROLS = 4;
    /** The gap of the layout, in AWT units. */
    private static final int GAP = 5;

    /**
     * Creates a bar of controls of the same size.
     *
     * @return The bar.
     */
    private static JPanel bar()
    {
        final JPanel bar = new JPanel(new WrapLayout());
        for (int i = 0; i < CONTROLS; i++)
        {
            final JComponent control = new JPanel();
            control.setPreferredSize(new Dimension(CONTROL, HEIGHT));
            control.setMinimumSize(new Dimension(CONTROL / 2, HEIGHT));
            bar.add(control);
        }
        return bar;
    }

    /**
     * Returns the height of rows of controls with the gaps.
     *
     * @param rows The rows.
     * @return The height.
     */
    private static int height(int rows)
    {
        return rows * HEIGHT + (rows + 1) * GAP;
    }

    /**
     * Test a bar without parent nor size: one row.
     */
    @Test
    void testUnknownWidth()
    {
        final JPanel bar = bar();
        assertEquals(new Dimension(CONTROLS * CONTROL + (CONTROLS + 1) * GAP, height(1)), bar.getPreferredSize());
    }

    /**
     * Test a bar sized without parent: wrapped at its own width, an invisible control left out.
     */
    @Test
    void testOwnWidth()
    {
        final JPanel bar = bar();
        bar.setSize(CONTROL * 2 + GAP * 3, HEIGHT);
        assertEquals(new Dimension(CONTROL * 2 + GAP * 3, height(2)), bar.getPreferredSize());

        bar.getComponent(0).setVisible(false);
        assertEquals(height(2), bar.getPreferredSize().height);
        bar.getComponent(1).setVisible(false);
        assertEquals(height(1), bar.getPreferredSize().height);
    }

    /**
     * Test a bar north of its parent: wrapped at the width of the parent, the rows laid out inside the bar, the
     * minimum width that of the widest control with the height of the rows.
     */
    @Test
    void testParentWidth()
    {
        final JPanel bar = bar();
        final JPanel parent = new JPanel(new BorderLayout());
        parent.add(bar, BorderLayout.NORTH);
        parent.setSize(CONTROL * 3 + GAP * 4, HEIGHT * 10);
        parent.doLayout();
        bar.doLayout();

        assertEquals(height(2), bar.getHeight());
        assertTrue(bar.getComponent(CONTROLS - 1).getY() > bar.getComponent(0).getY());
        assertEquals(new Dimension(CONTROL / 2 + GAP * 2, height(2)), bar.getMinimumSize());
    }
}
