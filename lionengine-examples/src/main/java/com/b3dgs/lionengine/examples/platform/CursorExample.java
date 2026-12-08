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
package com.b3dgs.lionengine.examples.platform;

import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.SystemCursor;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;

/**
 * Hides the system cursor where the platform offers it and draws the game's own arrow at the pointer instead
 * (REQ-PLATFORM-004, ADR-0272, ADR-0277).
 *
 * <p>
 * A game that draws its own cursor (an arrow, a target, an axe) hides the system one, or the player sees two. It looks
 * the {@link SystemCursor} capability up once: the desktop platforms offer it, and the system cursor is hidden over
 * the content of the window from the next frame boundary, or from the opening of the window when the game asks before
 * the start, in every screen mode. Android, the libretro platform and the headless platform do not offer it: the game
 * then draws no cursor (a touch screen has none). The arrow is drawn at the pointer position of the step, the one
 * {@code InputState.getPointerX(0)}, {@code getPointerY(0)} and {@code isPointerInside(0)} give, on the top layer,
 * the same pixels on every platform, about a frame behind where the system cursor would be; outside the presented
 * frame nothing is drawn.
 * </p>
 *
 * <p>
 * The arrow is one entry per row of whole pixels, filled rectangles of {@link Shapes}, its hot spot at its tip, on the
 * pixel of the pointer.
 * </p>
 *
 * @since 11.0.0
 */
public final class CursorExample
{
    /** Logical frame width in pixels. */
    public static final int WIDTH = 160;
    /** Logical frame height in pixels. */
    public static final int HEIGHT = 120;
    /** Color of the arrow, opaque white. */
    public static final int COLOR = 0xFFFFFFFF;
    /** Layer of the arrow, above the scene and the heads-up display. */
    public static final int LAYER = 1000;
    /** Horizontal offset of each row of the arrow from its tip, in pixels. */
    private static final int[] ROWS_X =
    {
        0, 0, 0, 0, 0, 0, 0, 0, 3, 4, 5
    };
    /** Width of each row of the arrow, in pixels. */
    private static final int[] ROWS_WIDTH =
    {
        1, 2, 3, 4, 5, 6, 7, 8, 2, 2, 2
    };

    /**
     * Returns the number of rows of the arrow.
     *
     * @return The rows, one entry each.
     */
    public static int getRows()
    {
        return ROWS_X.length;
    }

    /** {@code true} if the system cursor is hidden and the game draws its own. */
    private final boolean drawn;

    /**
     * Hides the system cursor where the platform offers the capability; called on the runtime thread, before the start
     * or while the loop runs.
     *
     * @param platform The platform.
     */
    public CursorExample(Platform platform)
    {
        final SystemCursor cursor = platform.getCapability(SystemCursor.class);
        drawn = cursor != null;
        if (drawn)
        {
            cursor.setVisible(false);
        }
    }

    /**
     * Tells whether the game draws its own cursor.
     *
     * @return {@code true} where the platform hid the system cursor, {@code false} without the capability.
     */
    public boolean isDrawn()
    {
        return drawn;
    }

    /**
     * Draws the arrow at the pointer, when the game draws its own cursor and the pointer is inside the presented frame.
     *
     * @param shapes The shapes, whose style is set here.
     * @param commands The render commands of the frame.
     * @param x The horizontal pointer position in logical-frame pixels.
     * @param y The vertical pointer position in logical-frame pixels, Y down.
     * @param inside {@code true} if the pointer is inside the presented frame.
     */
    public void draw(Shapes shapes, CommandBuffer commands, double x, double y, boolean inside)
    {
        if (drawn && inside)
        {
            final int tipX = (int) Math.floor(x);
            final int tipY = (int) Math.floor(y);
            shapes.color(COLOR).layer(LAYER);
            for (int row = 0; row < ROWS_X.length; row++)
            {
                final int left = tipX + ROWS_X[row];
                final int top = tipY + row;
                final int width = ROWS_WIDTH[row];
                shapes.fillRectangle(commands, (float) left, (float) top, (float) width, 1.0F);
            }
        }
    }
}
