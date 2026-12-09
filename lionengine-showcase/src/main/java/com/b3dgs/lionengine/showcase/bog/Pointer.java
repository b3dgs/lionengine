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
 * another side's unit or building with own units selected, in the targeting of a move or of an attack-move, and over
 * another side's unit or building in the targeting of an attack (ADR-0286); with workers selected, the
 * axe over a tree with wood, the pick over a mine and the hammer over an own site (batch 2); in the targeting of a
 * gather, the axe or the pick over a tree or a mine; the hammer while a building is placed; the forbidden sign over a
 * target a targeting mode refuses (the panel and the top bar, a gather of nothing, an attack of nothing); the scroll
 * arrow of the edge while
 * the view scrolls by it. Each shape has its hot spot, the pixel at the pointer.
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
    /** The axe, over a tree. */
    static final int AXE = 12;
    /** The pick, over a mine. */
    static final int PICK = 13;
    /** The hammer, over an own site or while a building is placed. */
    static final int HAMMER = 14;
    /** Nothing under the pointer. */
    static final int HOVER_NONE = 0;
    /** An own unit or building under the pointer. */
    static final int HOVER_OWN = 1;
    /** Another side's unit or building under the pointer. */
    static final int HOVER_OTHER = 2;
    /** A mine under the pointer. */
    static final int HOVER_MINE = 3;
    /** A tree with wood under the pointer, no object over it. */
    static final int HOVER_TREE = 4;
    /** An own site under the pointer. */
    static final int HOVER_SITE = 5;
    /** No own unit selected. */
    static final int IDLE = 0;
    /** Own units selected, none a worker. */
    static final int COMMANDING = 1;
    /** Own units selected, workers among them. */
    static final int WORKING = 2;
    /** Layer of the cursor, over everything. */
    static final int LAYER = 20;
    /** Horizontal hot spot of each shape, in pixels from the left. */
    private static final int[] HOT_X =
    {
        1, 8, 8, 8, 7, 14, 14, 14, 7, 0, 0, 0, 3, 3, 3
    };
    /** Vertical hot spot of each shape, in pixels from the top. */
    private static final int[] HOT_Y =
    {
        1, 8, 8, 8, 0, 0, 7, 14, 14, 14, 7, 0, 3, 3, 3
    };

    /**
     * Chooses the shape of the cursor.
     *
     * @param scroll The direction of an edge scroll, {@link Scroll#NONE} if none.
     * @param world {@code true} if the pointer is over the world, {@code false} over the panel or the top bar.
     * @param mode The mode of the commands ({@link Commands#getMode()}).
     * @param hover What is under the pointer: {@link #HOVER_NONE}, {@link #HOVER_OWN}, {@link #HOVER_OTHER},
     *            {@link #HOVER_MINE}, {@link #HOVER_TREE} or {@link #HOVER_SITE}.
     * @param command What is selected: {@link #IDLE}, {@link #COMMANDING} or {@link #WORKING}.
     * @return The shape.
     */
    static int choose(int scroll, boolean world, int mode, int hover, int command)
    {
        final int shape;
        if (scroll != Scroll.NONE)
        {
            shape = SCROLL + scroll;
        }
        else if (mode == Commands.NONE)
        {
            shape = world ? hovering(hover, command) : ARROW;
        }
        else
        {
            shape = world ? targeting(mode, hover) : FORBIDDEN;
        }
        return shape;
    }

    /**
     * Chooses the shape of a targeting over the world.
     *
     * @param mode The mode, a targeting.
     * @param hover What is under the pointer.
     * @return The shape.
     */
    private static int targeting(int mode, int hover)
    {
        return switch (mode)
        {
            case Commands.PLACE -> HAMMER;
            case Commands.GATHER -> resource(hover, FORBIDDEN);
            case Commands.ATTACK -> hover == HOVER_OTHER ? TARGET : FORBIDDEN;
            default -> TARGET;
        };
    }

    /**
     * Returns the shape of a resource under the pointer.
     *
     * @param hover What is under the pointer.
     * @param otherwise The shape when it is no resource.
     * @return The axe over a tree, the pick over a mine, the other shape else.
     */
    private static int resource(int hover, int otherwise)
    {
        final int shape;
        if (hover == HOVER_TREE)
        {
            shape = AXE;
        }
        else
        {
            shape = hover == HOVER_MINE ? PICK : otherwise;
        }
        return shape;
    }

    /**
     * Chooses the shape over the world out of a targeting.
     *
     * @param hover What is under the pointer.
     * @param command What is selected.
     * @return The shape.
     */
    private static int hovering(int hover, int command)
    {
        final int shape;
        if (hover == HOVER_OTHER && command != IDLE)
        {
            shape = TARGET;
        }
        else if (command == WORKING && hover == HOVER_SITE)
        {
            shape = HAMMER;
        }
        else if (command == WORKING)
        {
            shape = resource(hover, plain(hover));
        }
        else
        {
            shape = plain(hover);
        }
        return shape;
    }

    /**
     * Returns the plain shape over what is under the pointer.
     *
     * @param hover What is under the pointer.
     * @return The select bracket over an object, the arrow else.
     */
    private static int plain(int hover)
    {
        return hover == HOVER_NONE || hover == HOVER_TREE ? ARROW : SELECT;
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
