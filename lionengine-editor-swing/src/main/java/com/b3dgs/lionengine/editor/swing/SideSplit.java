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

import javax.swing.JComponent;
import javax.swing.JSplitPane;

import com.formdev.flatlaf.util.UIScale;

/**
 * The split of the content of a tab: a side at the right that keeps its width when the window is resized, the rest for
 * the view.
 */
@SuppressWarnings("serial")
final class SideSplit extends JSplitPane
{
    /** The width of the side, in pixels at scale 1. */
    static final int SIDE = 420;
    /** The most part of the tab the side takes at first: one over this. */
    private static final int PART = 2;

    /** Whether the side has its first width. */
    private boolean placed;

    /**
     * Creates the split.
     *
     * @param view The view.
     * @param side The side.
     */
    SideSplit(JComponent view, JComponent side)
    {
        super(HORIZONTAL_SPLIT, view, side);
        setResizeWeight(1.0);
    }

    @Override
    public void doLayout()
    {
        if (!placed && getWidth() > 0)
        {
            placed = true;
            setDividerLocation(getWidth() - Math.min(UIScale.scale(SIDE), getWidth() / PART));
        }
        super.doLayout();
    }
}
