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
package com.b3dgs.lionengine.input.touch;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.PointerFilter;

/**
 * Something moved from a distance by a finger: it goes the way of the finger, wherever the finger lands, and is never
 * hidden under it (REQ-IN-022, ADR-0640).
 *
 * <p>
 * Each {@link #update(InputState, PointerFilter)}, after {@link InputState#advance()}, gives the move of the finger in
 * the step times the gain: more than {@code 1} crosses the screen with a shorter way of the thumb. There is no start
 * to drag, unlike a {@link com.b3dgs.lionengine.input.TouchGesture}: the first pixel counts, as for the paddle or the
 * ship of an action game. The first finger keeps it until it is lifted, then one that still touches goes on without a
 * jump, so that the thumbs take turns.
 * </p>
 *
 * <p>
 * Where the borders count ({@link com.b3dgs.lionengine.input.TouchAreas#setBorders(boolean)}), the finger may land and
 * move beside the picture. Deterministic; allocates nothing once created. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class TouchDrag
{
    /** No finger. */
    private static final int NONE = -1;

    /** Move given for one pixel of the finger. */
    private double gain;
    /** The finger, {@link #NONE} if none. */
    private int pointer = NONE;
    /** Last horizontal position of the finger. */
    private double lastX;
    /** Last vertical position of the finger. */
    private double lastY;
    /** Horizontal move of the step. */
    private double moveX;
    /** Vertical move of the step. */
    private double moveY;
    /** Whether a finger landed on the drag at this step. */
    private boolean started;

    /**
     * Creates a drag without a finger.
     *
     * @param gain The move given for one pixel of the finger, finite and positive.
     * @throws IllegalArgumentException If the gain is not finite or not positive.
     */
    public TouchDrag(double gain)
    {
        super();
        setGain(gain);
    }

    /**
     * Sets the move given for one pixel of the finger, such as after a change of the options.
     *
     * @param value The gain, finite and positive.
     * @throws IllegalArgumentException If the gain is not finite or not positive.
     */
    public void setGain(double value)
    {
        gain = Checks.positive(value, "Gain");
    }

    /**
     * Reads the finger of a step. Called once per update step, after {@link InputState#advance()}.
     *
     * @param state The input state (never {@code null}).
     * @param eligible The fingers that may drag (never {@code null}), asked when one is taken: those on a control are
     *            left out by {@link com.b3dgs.lionengine.input.TouchAreas#isFree(int)}.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public void update(InputState state, PointerFilter eligible)
    {
        Checks.notNull(state, "State");
        Checks.notNull(eligible, "Filter");
        moveX = 0.0;
        moveY = 0.0;
        started = false;
        if (pointer != NONE)
        {
            follow(state);
            if (!state.isPointerTouching(pointer) || state.wasPointerLanded(pointer))
            {
                pointer = NONE;
            }
        }
        if (pointer == NONE)
        {
            take(state, eligible);
        }
    }

    /**
     * Takes a finger that landed or still touches.
     *
     * @param state The input state.
     * @param eligible The fingers that may drag.
     */
    private void take(InputState state, PointerFilter eligible)
    {
        for (int index = 0; index < InputState.POINTERS && pointer == NONE; index++)
        {
            if (state.isPointerTouching(index) && eligible.accept(index))
            {
                pointer = index;
                started = state.wasPointerLanded(index);
                lastX = started ? state.getLandingX(index) : state.getPointerX(index);
                lastY = started ? state.getLandingY(index) : state.getPointerY(index);
                follow(state);
            }
        }
    }

    /**
     * Adds the move of the finger.
     *
     * @param state The input state.
     */
    private void follow(InputState state)
    {
        if (!state.wasPointerLanded(pointer) || started)
        {
            final double x = state.getPointerX(pointer);
            final double y = state.getPointerY(pointer);
            moveX += (x - lastX) * gain;
            moveY += (y - lastY) * gain;
            lastX = x;
            lastY = y;
        }
    }

    /**
     * Forgets the finger, which counts again once it lands or still touches at the next update.
     */
    public void reset()
    {
        pointer = NONE;
        moveX = 0.0;
        moveY = 0.0;
        started = false;
    }

    /**
     * Tells whether a finger drags.
     *
     * @return {@code true} if one touched at the last update.
     */
    public boolean isHeld()
    {
        return pointer != NONE;
    }

    /**
     * Tells whether the finger that drags landed at this step.
     *
     * @return {@code true} if it did.
     */
    public boolean wasStarted()
    {
        return started;
    }

    /**
     * Returns the horizontal move of the step, the gain included.
     *
     * @return The move, in pixels of the logical frame, positive to the right.
     */
    public double getMoveX()
    {
        return moveX;
    }

    /**
     * Returns the vertical move of the step, the gain included.
     *
     * @return The move, in pixels of the logical frame, Y down.
     */
    public double getMoveY()
    {
        return moveY;
    }
}
