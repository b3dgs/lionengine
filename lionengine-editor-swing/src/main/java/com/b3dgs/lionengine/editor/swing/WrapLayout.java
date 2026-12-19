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
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Insets;

/**
 * A flow layout, left aligned, that wraps its components onto as many rows as the width of the bar needs and gives
 * the height of these rows as its preferred height, so that a bar placed above a view (north of a
 * {@link java.awt.BorderLayout}, as {@link TabContents#createSplit} places the bars of the tabs) keeps every control
 * reachable in a narrow window. The available width is that of the parent of the bar, without its insets, the bar
 * spanning it; with no sized parent, that of the bar; with neither, a single row. Thread: the Swing event thread. Not
 * meant to be serialized: no {@code serialVersionUID} is declared (Sonar S4926).
 */
@SuppressWarnings("serial")
final class WrapLayout extends FlowLayout
{
    /**
     * Creates the layout, left aligned, with the default gaps of {@link FlowLayout}.
     */
    WrapLayout()
    {
        super(LEFT);
    }

    /**
     * Returns the width available to the rows of a bar.
     *
     * @param target The bar.
     * @return The width, in AWT units, without the insets of the bar and the gaps at both ends;
     *         {@link Integer#MAX_VALUE} when unknown.
     */
    private int getAvailable(Container target)
    {
        final Container parent = target.getParent();
        int width = 0;
        if (parent != null && parent.getWidth() > 0)
        {
            final Insets insets = parent.getInsets();
            width = parent.getWidth() - insets.left - insets.right;
        }
        else if (target.getWidth() > 0)
        {
            width = target.getWidth();
        }
        if (width <= 0)
        {
            return Integer.MAX_VALUE;
        }
        final Insets insets = target.getInsets();
        return width - insets.left - insets.right - getHgap() * 2;
    }

    /**
     * Returns the size of the rows of a bar.
     *
     * @param target The bar.
     * @return The width of the widest row and the height of the rows, with the insets and the gaps, from the preferred
     *         sizes of the visible components.
     */
    private Dimension getRows(Container target)
    {
        synchronized (target.getTreeLock())
        {
            final int available = getAvailable(target);
            final int hgap = getHgap();
            final int vgap = getVgap();
            int width = 0;
            int height = 0;
            int rowWidth = 0;
            int rowHeight = 0;
            for (final Component component : target.getComponents())
            {
                if (component.isVisible())
                {
                    final Dimension size = component.getPreferredSize();
                    if (rowWidth > 0 && rowWidth + hgap + size.width > available)
                    {
                        width = Math.max(width, rowWidth);
                        height += rowHeight + vgap;
                        rowWidth = 0;
                        rowHeight = 0;
                    }
                    rowWidth += rowWidth > 0 ? hgap + size.width : size.width;
                    rowHeight = Math.max(rowHeight, size.height);
                }
            }
            width = Math.max(width, rowWidth);
            height += rowHeight;
            final Insets insets = target.getInsets();
            return new Dimension(width + insets.left + insets.right + hgap * 2,
                                 height + insets.top + insets.bottom + vgap * 2);
        }
    }

    /**
     * Returns the preferred size of a bar: the width of its widest row and the height of its rows wrapped at the
     * available width.
     *
     * @param target The bar.
     * @return The size, with the insets and the gaps.
     */
    @Override
    public Dimension preferredLayoutSize(Container target)
    {
        return getRows(target);
    }

    /**
     * Returns the minimum size of a bar: the width of its widest component, so that the bar never holds its parent
     * wider than one control, and the height of its rows wrapped at the available width.
     *
     * @param target The bar.
     * @return The size, with the insets and the gaps.
     */
    @Override
    public Dimension minimumLayoutSize(Container target)
    {
        synchronized (target.getTreeLock())
        {
            int widest = 0;
            for (final Component component : target.getComponents())
            {
                if (component.isVisible())
                {
                    widest = Math.max(widest, component.getMinimumSize().width);
                }
            }
            final Insets insets = target.getInsets();
            return new Dimension(widest + insets.left + insets.right + getHgap() * 2, getRows(target).height);
        }
    }
}
