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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.platform.SystemCursor;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The cursor of the game (ADR-0272, "Cursor"; REQ-PLATFORM-004, ADR-0277): where the platform offers the hidden system
 * cursor (the desktop platforms), the game hides it and draws its own on the top layer at the pointer position of the
 * step, inside the frame only, the same pixels on every platform; without the capability (Android, a headless
 * platform), no cursor is drawn.
 *
 * <p>
 * The shape follows the context: the arrow; the select bracket over a unit or a building; the red cross-hair over
 * another side's unit or building with own units selected, and in a targeting mode; the forbidden sign over a target a
 * targeting mode refuses (the panel and the top bar in batch 1); the scroll arrow of the edge while the view scrolls by
 * it. Each shape has its hot spot, the pixel at the pointer.
 * </p>
 */
final class Pointer
{
    /** The arrow. */
    static final int ARROW = 0;
    /** The select bracket. */
    static final int SELECT = 1;
    /** The red cross-hair. */
    static final int TARGET = 2;
    /** The forbidden sign. */
    static final int FORBIDDEN = 3;
    /** The first scroll arrow, to the north; the others follow clockwise. */
    static final int SCROLL = 4;
    /** Nothing under the pointer. */
    static final int HOVER_NONE = 0;
    /** An own unit or building under the pointer. */
    static final int HOVER_OWN = 1;
    /** Another side's unit or building under the pointer. */
    static final int HOVER_OTHER = 2;
    /** A mine under the pointer. */
    static final int HOVER_MINE = 3;
    /** Layer of the cursor, over everything. */
    static final int LAYER = 20;
    /** Horizontal hot spot of each shape, in pixels from the left. */
    private static final int[] HOT_X =
    {
        1, 8, 8, 8, 7, 14, 14, 14, 7, 0, 0, 0
    };
    /** Vertical hot spot of each shape, in pixels from the top. */
    private static final int[] HOT_Y =
    {
        1, 8, 8, 8, 0, 0, 7, 14, 14, 14, 7, 0
    };

    /**
     * Chooses the shape of the cursor.
     *
     * @param scroll The direction of an edge scroll, {@link Scroll#NONE} if none.
     * @param world {@code true} if the pointer is over the world, {@code false} over the panel or the top bar.
     * @param targeting {@code true} in a targeting mode.
     * @param hover What is under the pointer: {@link #HOVER_NONE}, {@link #HOVER_OWN}, {@link #HOVER_OTHER} or
     *            {@link #HOVER_MINE}.
     * @param commanding {@code true} if own units are selected.
     * @return The shape.
     */
    static int choose(int scroll, boolean world, boolean targeting, int hover, boolean commanding)
    {
        final int shape;
        if (scroll != Scroll.NONE)
        {
            shape = SCROLL + scroll;
        }
        else if (targeting)
        {
            shape = world ? TARGET : FORBIDDEN;
        }
        else if (world && hover == HOVER_OTHER && commanding)
        {
            shape = TARGET;
        }
        else
        {
            shape = world && hover != HOVER_NONE ? SELECT : ARROW;
        }
        return shape;
    }

    /**
     * Returns the horizontal hot spot of a shape.
     *
     * @param shape The shape.
     * @return The hot spot, in pixels from the left of the shape.
     */
    static int getHotX(int shape)
    {
        return HOT_X[shape];
    }

    /**
     * Returns the vertical hot spot of a shape.
     *
     * @param shape The shape.
     * @return The hot spot, in pixels from the top of the shape.
     */
    static int getHotY(int shape)
    {
        return HOT_Y[shape];
    }

    /** {@code true} if the system cursor is hidden and the game draws its own. */
    private final boolean drawn;

    /**
     * Hides the system cursor where the platform offers the capability; called on the runtime thread, before the start
     * or while the loop runs.
     *
     * @param platform The platform.
     */
    Pointer(Platform platform)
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
     * @return {@code true} where the platform hid the system cursor.
     */
    boolean isDrawn()
    {
        return drawn;
    }

    /**
     * Draws the cursor at the pointer, when the game draws its own and the pointer is inside the frame.
     *
     * @param commands The render commands of the frame, the whole frame as their viewport.
     * @param sheet The sheet of the cursor.
     * @param shape The shape.
     * @param x The horizontal pointer position, in pixels of the frame.
     * @param y The vertical pointer position, in pixels of the frame, Y down.
     * @param inside {@code true} if the pointer is inside the frame.
     */
    void render(CommandBuffer commands, SpriteSheet sheet, int shape, double x, double y, boolean inside)
    {
        if (drawn && inside)
        {
            final int left = (int) Math.floor(x) - HOT_X[shape];
            final int top = (int) Math.floor(y) - HOT_Y[shape];
            commands.add(sheet.getImage().getTexture(),
                         sheet.getCellX(shape),
                         sheet.getCellY(shape),
                         sheet.getCellWidth(),
                         sheet.getCellHeight())
                    .position((float) left, (float) top)
                    .layer(LAYER);
        }
    }
}
