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
package com.b3dgs.lionengine.platform.awt;

import java.awt.Canvas;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

import com.b3dgs.lionengine.platform.SystemCursor;

/**
 * The system cursor over the canvas of the AWT window (REQ-PLATFORM-004, ADR-0272, ADR-0277).
 *
 * <p>
 * Hidden, the canvas takes a blank custom cursor: a fully transparent image of the best cursor size of the toolkit,
 * created once, on the AWT event thread, the first time the cursor is hidden; shown, the canvas takes the default
 * cursor again. Each change is posted to the AWT event thread, so that the caller never waits for the window system.
 * The canvas exists from the creation of the platform and keeps its cursor when the window opens and when a change of
 * screen mode makes the native window again; the title bar and the borders of the window keep the cursor of the
 * system. While the {@link AwtPointerCapture} holds the pointer (ADR-0306), the canvas keeps the blank cursor whatever
 * the value. Thread-safe.
 * </p>
 */
final class AwtCursor implements SystemCursor
{
    /** Name of the blank cursor. */
    static final String BLANK_NAME = "lionengine-hidden";

    /**
     * Creates the blank cursor: a fully transparent image of the best cursor size, its hot spot at the top-left corner.
     *
     * @param toolkit The toolkit.
     * @return The blank cursor.
     */
    static Cursor createBlank(Toolkit toolkit)
    {
        final Dimension size = toolkit.getBestCursorSize(1, 1);
        final int width = Math.max(1, size.width);
        final int height = Math.max(1, size.height);
        final BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        return toolkit.createCustomCursor(image, new Point(0, 0), BLANK_NAME);
    }

    /** Canvas of the window. */
    private final Canvas canvas;
    /** Runs a task on the AWT event thread, later. */
    private final Consumer<Runnable> eventThread;
    /** Blank cursor, {@code null} until first needed; AWT event thread only. */
    private Cursor hidden;
    /** Visible flag. */
    private boolean visible = true;
    /** {@code true} while the pointer is captured. */
    private boolean captured;

    /**
     * Creates a visible cursor over a canvas, whose changes are given to a hook running them on the AWT event thread
     * ({@code EventQueue::invokeLater}, or a recorder in the tests without display).
     *
     * @param canvas The canvas of the window.
     * @param eventThread The hook running a task on the AWT event thread, later.
     */
    AwtCursor(Canvas canvas, Consumer<Runnable> eventThread)
    {
        this.canvas = canvas;
        this.eventThread = eventThread;
    }

    /**
     * Gives the canvas the cursor of the value last set; called on the AWT event thread.
     */
    void apply()
    {
        if (isShown())
        {
            canvas.setCursor(Cursor.getDefaultCursor());
        }
        else
        {
            if (hidden == null)
            {
                hidden = createBlank(Toolkit.getDefaultToolkit());
            }
            canvas.setCursor(hidden);
        }
    }

    /**
     * Tells whether the canvas shows the default cursor: visible and not captured.
     *
     * @return {@code true} if shown.
     */
    private synchronized boolean isShown()
    {
        return visible && !captured;
    }

    /**
     * Tells the cursor that the pointer is captured, so that the canvas keeps the blank cursor while it is.
     *
     * @param captured {@code true} while the pointer is captured.
     */
    synchronized void setCaptured(boolean captured)
    {
        if (captured != this.captured)
        {
            final boolean shown = isShown();
            this.captured = captured;
            if (shown != isShown())
            {
                eventThread.accept(this::apply);
            }
        }
    }

    @Override
    public synchronized void setVisible(boolean visible)
    {
        if (visible != this.visible)
        {
            final boolean shown = isShown();
            this.visible = visible;
            if (shown != isShown())
            {
                eventThread.accept(this::apply);
            }
        }
    }

    @Override
    public synchronized boolean isVisible()
    {
        return visible;
    }
}
