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
package com.b3dgs.lionengine.showcase.ridge.app.input;

import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.PinchGesture;
import com.b3dgs.lionengine.input.PointerFilter;
import com.b3dgs.lionengine.input.TouchGesture;

/**
 * A shot pulled by a finger, as with a sling, and the whole map asked for by two.
 *
 * <p>
 * The finger may land anywhere on the field: the shot goes the way opposite to the one it is dragged, with a power that
 * grows with the length of the drag. A drag too short is no shot, so that a finger put back near its landing cancels
 * it; a second finger cancels it too. Two fingers brought together show the whole map, moved apart they show the cart
 * again.
 * </p>
 */
final class Sling
{
    /** Length of the drag of a full power, in pixels. */
    static final double LENGTH = 120.0;
    /** Least power of a shot: under it the drag is canceled. */
    static final double LEAST = 0.15;

    /** Half a turn, in degrees. */
    private static final double HALF_TURN = 180.0;
    /** Scale of a pinch from which the whole map is shown. */
    private static final double TOGETHER = 0.85;
    /** Scale of a pinch from which the cart is shown again. */
    private static final double APART = 1.18;

    /** The finger. */
    private final TouchGesture finger = new TouchGesture();
    /** The two fingers. */
    private final PinchGesture pinch = new PinchGesture();
    /** Scale of the pinch since it started. */
    private double scale = 1.0;
    /** {@code true} while the whole map is shown. */
    private boolean wide;
    /** Power of the pull, {@code 0} without. */
    private double power;
    /** Angle of the shot, in degrees counter-clockwise from the right. */
    private double angle;
    /** {@code true} at the step the shot is let go. */
    private boolean loosed;

    /**
     * Creates the sling.
     */
    Sling()
    {
        super();
    }

    /**
     * Reads the fingers of a step.
     *
     * @param state The state of the pointers.
     * @param field The fingers that may pull.
     * @param stepSeconds The step, in seconds.
     */
    void update(InputState state, PointerFilter field, double stepSeconds)
    {
        finger.update(state, field, stepSeconds);
        pinch.update(state, field);
        loosed = finger.wasEnded() && power >= LEAST;
        if (finger.isActive())
        {
            pull(finger.getX() - finger.getStartX(), finger.getY() - finger.getStartY());
        }
        else if (!loosed)
        {
            power = 0.0;
        }
        if (pinch.isActive())
        {
            scale = pinch.wasStarted() ? 1.0 : scale * pinch.getScale();
            wide = scale < TOGETHER || wide && scale < APART;
        }
    }

    /**
     * Pulls the shot.
     *
     * @param moveX The horizontal way of the finger from its landing, in pixels.
     * @param moveY The vertical way of the finger from its landing, in pixels, down.
     */
    private void pull(double moveX, double moveY)
    {
        power = Math.min(1.0, Math.hypot(moveX, moveY) / LENGTH);
        if (moveY >= 0.0)
        {
            angle = Math.toDegrees(Math.atan2(moveY, -moveX));
        }
        else
        {
            // Pulled up, the shot would go in the ground: the barrel lies on its side
            angle = moveX > 0.0 ? HALF_TURN : 0.0;
        }
    }

    /**
     * Returns the power of the pull.
     *
     * @return The power, from {@value #LEAST} to {@code 1}, {@code 0} without a pull or while it is too short.
     */
    double getPower()
    {
        return power >= LEAST ? power : 0.0;
    }

    /**
     * Returns the angle of the shot pulled.
     *
     * @return The angle, in degrees counter-clockwise from the right.
     */
    double getAngle()
    {
        return angle;
    }

    /**
     * Tells whether the shot was let go at this step.
     *
     * @return {@code true} if it goes.
     */
    boolean wasLoosed()
    {
        return loosed;
    }

    /**
     * Tells whether the fingers asked for the whole map.
     *
     * @return {@code true} until they are moved apart.
     */
    boolean isWide()
    {
        return wide;
    }

    /**
     * Forgets the fingers and the whole map.
     */
    void reset()
    {
        finger.reset();
        pinch.reset();
        power = 0.0;
        loosed = false;
        wide = false;
    }
}
