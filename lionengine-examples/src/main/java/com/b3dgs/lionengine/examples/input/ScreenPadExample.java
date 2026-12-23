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
import com.b3dgs.lionengine.input.TouchAreas;

/**
 * Two controls drawn on a touch screen that play the actions of the game beside its keys: a jump button, held while a
 * finger is on it, and a bar whose left half walks left and right half walks right, faster toward its ends
 * (REQ-IN-005, REQ-IN-011, REQ-DOC-001, ADR-0465, ADR-0472).
 *
 * <p>
 * The game keeps its {@link Action}s and its bindings and reads them as before, here a {@link Runner}: a control is no
 * device and has no code. The button is a rectangle a finger holds: an area of the state ({@link
 * InputState#getTouchAreas()}), added once, with the pressed and released edges of a key in the step of the touch. The
 * bar gives a value that depends on the place of the finger, which no area does: at each step, after {@link
 * InputState#advance()}, the pad finds the finger on it and gives the value to {@link InputState#setValue(Action,
 * double)}, taken by the next step. Two fingers play both at once, and a key held beside them still counts. The
 * rectangles are in pixels of the logical frame, as the positions of the pointers; the game draws them, the button
 * brighter while {@link #isButtonHeld()}. Nothing is allocated per step.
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
    /** The touch areas of the input state, which hold the jump button. */
    private final TouchAreas areas;
    /** The area of the jump button. */
    private final int button;

    /**
     * Creates the pad of a player, who plays by touch.
     *
     * @param input The input state of the player, whose bindings have {@link PlayersExample#JUMP} and
     *            {@link PlayersExample#MOVE}.
     */
    public ScreenPadExample(InputState input)
    {
        this.input = input;
        areas = input.getTouchAreas();
        button = areas.add(PlayersExample.JUMP, BUTTON_X, BUTTON_Y, BUTTON_SIZE, BUTTON_SIZE);
        areas.setEnabled(true);
    }

    /**
     * Tells whether a finger holds the jump button, to draw it.
     *
     * @return {@code true} if held in the current step.
     */
    public boolean isButtonHeld()
    {
        return areas.isHeld(button);
    }

    /**
     * Reads the finger on the bar and gives its value to the walk. Called once per step, after the state advanced.
     */
    public void update()
    {
        double move = 0.0;
        for (int pointer = 0; pointer < InputState.POINTERS; pointer++)
        {
            if (input.isPointerInside(pointer))
            {
                final double x = input.getPointerX(pointer);
                final double y = input.getPointerY(pointer);
                if (x >= BAR_X && x < BAR_X + BAR_WIDTH && y >= BAR_Y && y < BAR_Y + BAR_HEIGHT)
                {
                    move = (x - BAR_X) / (BAR_WIDTH * HALF) - 1.0;
                }
            }
        }
        input.setValue(PlayersExample.MOVE, move);
    }
}
