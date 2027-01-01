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
package com.b3dgs.lionengine.showcase.launcher.app;

/**
 * The mouse button or the finger that presses the screen: a click when it is lifted where it was put, a drag once it
 * moved. A click counts when the pointer is lifted, so that a drag which starts on a picture does not choose it.
 */
final class Grip
{
    /** Move from which a press is a drag and no longer a click, in pixels. */
    static final double THRESHOLD = 6.0;

    /** Share of the speed measured at a step in the speed kept, the rest from the steps before. */
    private static final double SHARE = 0.4;

    /** {@code true} while the pointer is down. */
    private boolean held;
    /** {@code true} once the pointer moved far enough from where it was put. */
    private boolean moved;
    /** {@code true} if the pointer was lifted at this step. */
    private boolean lifted;
    /** Where the pointer was put, in pixels. */
    private double startX;
    /** Where the pointer was put, in pixels. */
    private double startY;
    /** Where the drag was at the last step, in pixels. */
    private double lastX;
    /** Move of the drag at this step, in pixels. */
    private double distance;
    /** Speed of the drag, in pixels per second. */
    private double speed;

    /**
     * Creates the grip, nothing pressed.
     */
    Grip()
    {
        super();
    }

    /**
     * Follows the pointer; called once per step.
     *
     * @param pressed {@code true} if the button was pressed at this step.
     * @param down {@code true} if it is down at the end of the step.
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     * @param seconds The duration of the step, in seconds.
     */
    void update(boolean pressed, boolean down, double x, double y, double seconds)
    {
        if (pressed)
        {
            held = true;
            moved = false;
            startX = x;
            startY = y;
            lastX = x;
            speed = 0.0;
        }
        lifted = held && !down;
        distance = 0.0;
        if (held)
        {
            moved |= Math.hypot(x - startX, y - startY) >= THRESHOLD;
            if (moved)
            {
                distance = x - lastX;
                lastX = x;
                // The position of the step that lifts a finger is the one before: it tells nothing of the speed.
                speed += down ? (distance / seconds - speed) * SHARE : 0.0;
            }
        }
        held = down && held;
    }

    /**
     * Tells whether the pointer was lifted at this step where it was put.
     *
     * @return {@code true} for a click.
     */
    boolean isClick()
    {
        return lifted && !moved;
    }

    /**
     * Tells whether the pointer moved since it was put, up to the step that lifts it.
     *
     * @return {@code true} during a drag.
     */
    boolean isDragging()
    {
        return moved && (held || lifted);
    }

    /**
     * Tells whether the pointer that moved was lifted at this step.
     *
     * @return {@code true} at the end of a drag.
     */
    boolean isDropped()
    {
        return lifted && moved;
    }

    /**
     * Returns where the pointer was put.
     *
     * @return The horizontal position, in pixels.
     */
    double getStartX()
    {
        return startX;
    }

    /**
     * Returns where the pointer was put.
     *
     * @return The vertical position, in pixels.
     */
    double getStartY()
    {
        return startY;
    }

    /**
     * Returns the move of the drag at this step.
     *
     * @return The distance, in pixels, positive to the right, {@code 0} without a drag.
     */
    double getDistance()
    {
        return distance;
    }

    /**
     * Returns the speed of the drag.
     *
     * @return The speed, in pixels per second, positive to the right.
     */
    double getSpeed()
    {
        return speed;
    }
}
