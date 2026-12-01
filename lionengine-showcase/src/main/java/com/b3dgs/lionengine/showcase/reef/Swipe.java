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
package com.b3dgs.lionengine.showcase.reef;

import com.b3dgs.lionengine.input.InputState;

/**
 * The swipes of a game played by touch (ADR-0145): the first finger on the screen turns player 1.
 *
 * <p>
 * Each step reads pointer {@code 0}, the first touch (ADR-0122). Once the finger has moved {@value #THRESHOLD} pixels
 * of the logical frame from where it touched down, or from where it last turned, the dominant axis of the move gives a
 * direction (the screen is Y down, the maze Y up); a direction other than the last one of the same finger counts as a
 * press, as a key, and the finger can turn again without being lifted. Lifting it ends the swipe.
 * </p>
 */
final class Swipe
{
    /** Move of the finger turning the puff, in logical-frame pixels. */
    static final double THRESHOLD = 12.0;
    /** The first touch. */
    private static final int FINGER = 0;

    /** {@code true} while the finger touches the frame. */
    private boolean tracking;
    /** Where the finger touched down or last turned, in logical-frame pixels. */
    private double anchorX;
    /** Where the finger touched down or last turned, in logical-frame pixels. */
    private double anchorY;
    /** Direction of the last turn of the finger. */
    private Direction held = Direction.NONE;
    /** Direction pressed at this step. */
    private Direction pressed = Direction.NONE;

    /**
     * Creates the swipes.
     */
    Swipe()
    {
        super();
    }

    /**
     * Reads the finger of the step; called once per update step, after the input state advanced.
     *
     * @param state The input state of the touches.
     * @param enabled {@code true} when played by touch; otherwise nothing is pressed.
     */
    void update(InputState state, boolean enabled)
    {
        pressed = Direction.NONE;
        if (enabled && state.isPointerInside(FINGER))
        {
            final double x = state.getPointerX(FINGER);
            final double y = state.getPointerY(FINGER);
            if (tracking)
            {
                follow(x, y);
            }
            else
            {
                tracking = true;
                anchorX = x;
                anchorY = y;
                held = Direction.NONE;
            }
        }
        else
        {
            tracking = false;
        }
    }

    /**
     * Turns when the finger has moved far enough from its anchor.
     *
     * @param x The position of the finger, in logical-frame pixels.
     * @param y The position of the finger, in logical-frame pixels.
     */
    private void follow(double x, double y)
    {
        final double dx = x - anchorX;
        final double dy = y - anchorY;
        if (Math.max(Math.abs(dx), Math.abs(dy)) >= THRESHOLD)
        {
            final Direction direction;
            if (Math.abs(dy) >= Math.abs(dx))
            {
                direction = dy < 0.0 ? Direction.UP : Direction.DOWN;
            }
            else
            {
                direction = dx < 0.0 ? Direction.LEFT : Direction.RIGHT;
            }
            if (direction != held)
            {
                pressed = direction;
                held = direction;
            }
            anchorX = x;
            anchorY = y;
        }
    }

    /**
     * Returns the direction pressed at this step.
     *
     * @return The direction, {@link Direction#NONE} if none.
     */
    Direction getPressed()
    {
        return pressed;
    }
}
