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

import java.awt.Cursor;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import com.b3dgs.lionengine.editor.view.page.PageHandle;

/**
 * The mouse and the keys of the view of a page tab: the left button selects, moves and resizes, the arrows move by one
 * step of the grid, delete removes and escape gives up.
 */
final class PageMouse extends MouseAdapter
{
    /** How far from an edge it is held, in pixels of the screen. */
    static final int REACH = 5;
    /** The cursors, by the bottom, the middle and the top of a widget, from its left to its right. */
    private static final int[][] CURSORS =
    {
        {
            Cursor.NW_RESIZE_CURSOR, Cursor.N_RESIZE_CURSOR, Cursor.NE_RESIZE_CURSOR
        },
        {
            Cursor.W_RESIZE_CURSOR, Cursor.MOVE_CURSOR, Cursor.E_RESIZE_CURSOR
        },
        {
            Cursor.SW_RESIZE_CURSOR, Cursor.S_RESIZE_CURSOR, Cursor.SE_RESIZE_CURSOR
        }
    };

    /**
     * Binds the mouse and the keys.
     *
     * @param view The view.
     * @param canvas What they act on.
     */
    static void bind(ViewPanel view, PageCanvas canvas)
    {
        final PageMouse mouse = new PageMouse(view, canvas);
        view.addMouseListener(mouse);
        view.addMouseMotionListener(mouse);
        LevelKeys.bind(view, canvas::remove, canvas::cancel);
        bind(view, KeyEvent.VK_LEFT, () -> canvas.nudge(-1, 0));
        bind(view, KeyEvent.VK_RIGHT, () -> canvas.nudge(1, 0));
        bind(view, KeyEvent.VK_UP, () -> canvas.nudge(0, -1));
        bind(view, KeyEvent.VK_DOWN, () -> canvas.nudge(0, 1));
    }

    /**
     * Binds a key of the view.
     *
     * @param view The view.
     * @param key The code of the key.
     * @param task What it does.
     */
    private static void bind(JComponent view, int key, Runnable task)
    {
        final String name = "nudge" + key;
        view.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(key, 0), name);
        view.getActionMap().put(name, new SwingAction(task));
    }

    /**
     * Returns the cursor of what a press would hold.
     *
     * @param handle The handle, {@code null} for none.
     * @return The type of the cursor.
     */
    static int getCursor(PageHandle handle)
    {
        return handle == null ? Cursor.DEFAULT_CURSOR
                              : CURSORS[handle.getVertical() + 1][handle.getHorizontal() + 1];
    }

    /** The view. */
    private final ViewPanel view;
    /** What the mouse acts on. */
    private final PageCanvas canvas;

    /**
     * Creates the listener.
     *
     * @param view The view.
     * @param canvas What the mouse acts on.
     */
    private PageMouse(ViewPanel view, PageCanvas canvas)
    {
        super();

        this.view = view;
        this.canvas = canvas;
    }

    /**
     * Returns how far from an edge it is held.
     *
     * @return The distance, in pixels of the frame.
     */
    private double getReach()
    {
        return REACH * (view.toFrameX(1) - view.toFrameX(0));
    }

    @Override
    public void mousePressed(MouseEvent event)
    {
        if (SwingUtilities.isLeftMouseButton(event))
        {
            view.requestFocusInWindow();
            canvas.press(view.toFrameX(event.getX()), view.toFrameY(event.getY()), getReach());
        }
    }

    @Override
    public void mouseDragged(MouseEvent event)
    {
        if (SwingUtilities.isLeftMouseButton(event))
        {
            canvas.drag(view.toFrameX(event.getX()), view.toFrameY(event.getY()));
        }
    }

    @Override
    public void mouseReleased(MouseEvent event)
    {
        if (SwingUtilities.isLeftMouseButton(event))
        {
            canvas.release();
        }
    }

    @Override
    public void mouseMoved(MouseEvent event)
    {
        final PageHandle handle = canvas.getHandle(view.toFrameX(event.getX()),
                                                   view.toFrameY(event.getY()),
                                                   getReach());
        view.setCursor(Cursor.getPredefinedCursor(getCursor(handle)));
    }
}
