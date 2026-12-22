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
package com.b3dgs.lionengine.examples.input;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.InputState;

/**
 * Two controls drawn on a touch screen that play the actions of the game beside its keys: a jump button, held while a
 * finger is on it, and a bar whose left half walks left and right half walks right, faster toward its ends
 * (REQ-IN-005, REQ-IN-011, REQ-DOC-001, ADR-0465).
 *
 * <p>
 * The game keeps its {@link Action}s and its bindings and reads them as before, here a {@link Runner}: a control is no
 * device and has no code. At each step, after {@link InputState#advance()}, the pad tests each finger inside the frame
 * against the rectangle of each control and gives the state what it found: {@link InputState#setHeld(Action, boolean)}
 * for the button, {@link InputState#setValue(Action, double)} for the bar. The next step takes them, with the pressed
 * and released edges of the button. Two fingers play both at once, and a key held beside them still counts. The
 * rectangles are in pixels of the logical frame, as the positions of the pointers. Nothing is allocated.
 * </p>
 *
 * @since 11.0.0
 */
public final class ScreenPadExample
{
    /** Left edge of the jump button, in pixels of the frame. */
    public static final int BUTTON_X = 264;
    /** Top edge of the jump button, in pixels of the frame. */
    public static final int BUTTON_Y = 124;
    /** Side of the jump button, in pixels. */
    public static final int BUTTON_SIZE = 48;
    /** Left edge of the walking bar, in pixels of the frame. */
    public static final int BAR_X = 8;
    /** Top edge of the walking bar, in pixels of the frame. */
    public static final int BAR_Y = 140;
    /** Width of the walking bar, in pixels: its middle stands still. */
    public static final int BAR_WIDTH = 96;
    /** Height of the walking bar, in pixels. */
    public static final int BAR_HEIGHT = 32;

    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The input state of the game. */
    private final InputState input;

    /**
     * Creates the pad of a player.
     *
     * @param input The input state of the player, whose bindings have {@link PlayersExample#JUMP} and
     *            {@link PlayersExample#MOVE}.
     */
    public ScreenPadExample(InputState input)
    {
        this.input = input;
    }

    /**
     * Reads the fingers of the step and holds the actions under them. Called once per step, after the state advanced.
     */
    public void update()
    {
        boolean jump = false;
        double move = 0.0;
        for (int pointer = 0; pointer < InputState.POINTERS; pointer++)
        {
            if (input.isPointerInside(pointer))
            {
                final double x = input.getPointerX(pointer);
                final double y = input.getPointerY(pointer);
                jump |= isIn(x, y, BUTTON_X, BUTTON_Y, BUTTON_SIZE, BUTTON_SIZE);
                if (isIn(x, y, BAR_X, BAR_Y, BAR_WIDTH, BAR_HEIGHT))
                {
                    move = (x - BAR_X) / (BAR_WIDTH * HALF) - 1.0;
                }
            }
        }
        input.setHeld(PlayersExample.JUMP, jump);
        input.setValue(PlayersExample.MOVE, move);
    }

    /**
     * Tells whether a position is in the rectangle of a control.
     *
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     * @param left The left edge of the rectangle, in pixels.
     * @param top The top edge of the rectangle, in pixels.
     * @param width The width of the rectangle, in pixels.
     * @param height The height of the rectangle, in pixels.
     * @return {@code true} if inside, the right and bottom edges excluded.
     */
    private static boolean isIn(double x, double y, int left, int top, int width, int height)
    {
        return x >= left && x < left + width && y >= top && y < top + height;
    }
}
