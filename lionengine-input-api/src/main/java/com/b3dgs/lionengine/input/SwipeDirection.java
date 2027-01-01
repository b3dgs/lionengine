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
package com.b3dgs.lionengine.input;

/**
 * Direction of a swipe of one finger, the nearest of the four sides of the screen (REQ-IN-019, ADR-0551).
 *
 * @since 11.0.0
 */
public enum SwipeDirection
{
    /** No swipe. */
    NONE,
    /** To the left. */
    LEFT,
    /** To the right. */
    RIGHT,
    /** To the top. */
    UP,
    /** To the bottom. */
    DOWN;

    /**
     * Returns the direction a move goes to, the nearest of the four.
     *
     * @param moveX The horizontal move, positive to the right.
     * @param moveY The vertical move, Y down.
     * @return The direction, {@link #NONE} without a move, horizontal when both parts are equal.
     */
    public static SwipeDirection toward(double moveX, double moveY)
    {
        final SwipeDirection direction;
        if (Math.abs(moveX) >= Math.abs(moveY))
        {
            final SwipeDirection side = moveX < 0.0 ? LEFT : RIGHT;
            direction = Math.abs(moveX) > 0.0 ? side : NONE;
        }
        else
        {
            direction = moveY < 0.0 ? UP : DOWN;
        }
        return direction;
    }
}
