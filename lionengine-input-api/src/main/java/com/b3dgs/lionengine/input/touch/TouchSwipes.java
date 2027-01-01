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
import com.b3dgs.lionengine.input.SwipeDirection;

/**
 * Turns given by the slides of a finger, without lifting it: the cross of a game played in four directions, a maze or
 * a grid, without a cross on the screen (REQ-IN-022, ADR-0640).
 *
 * <p>
 * Each {@link #update(InputState, PointerFilter)}, after {@link InputState#advance()}, tells the direction taken at the
 * step, once the finger went the distance that way from where it landed or last turned. Unlike the swipe of a {@link
 * com.b3dgs.lionengine.input.TouchGesture}, which is told at its end and needs speed, a turn is told while the finger
 * slides. The last finger that lands leads, so that two thumbs may take turns. A direction is told again after a new
 * landing only.
 * </p>
 *
 * <p>
 * Deterministic; allocates nothing once created. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class TouchSwipes
{
    /** Way of the finger that turns, in logical-frame pixels. */
    public static final double DEFAULT_DISTANCE = 12.0;
    /** No finger. */
    private static final int NONE = -1;

    /** Way of the finger that turns. */
    private final double distance;
    /** The finger, {@link #NONE} if none. */
    private int pointer = NONE;
    /** Horizontal position where the finger landed or last turned. */
    private double anchorX;
    /** Vertical position where the finger landed or last turned. */
    private double anchorY;
    /** Direction of the last turn of the finger. */
    private SwipeDirection direction = SwipeDirection.NONE;
    /** Direction taken at this step. */
    private SwipeDirection turn = SwipeDirection.NONE;

    /**
     * Creates the swipes, without a finger, that turn at {@link #DEFAULT_DISTANCE}.
     */
    public TouchSwipes()
    {
        this(DEFAULT_DISTANCE);
    }

    /**
     * Creates the swipes, without a finger.
     *
     * @param distance The way of the finger that turns, in logical-frame pixels, finite and positive.
     * @throws IllegalArgumentException If the distance is not finite or not positive.
     */
    public TouchSwipes(double distance)
    {
        super();
        this.distance = Checks.positive(distance, "Swipe distance");
    }

    /**
     * Reads the fingers of a step. Called once per update step, after {@link InputState#advance()}.
     *
     * @param state The input state (never {@code null}).
     * @param eligible The fingers that may lead (never {@code null}), asked at their landing.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public void update(InputState state, PointerFilter eligible)
    {
        Checks.notNull(state, "State");
        Checks.notNull(eligible, "Filter");
        turn = SwipeDirection.NONE;
        for (int index = 0; index < InputState.POINTERS; index++)
        {
            if (state.wasPointerLanded(index) && eligible.accept(index))
            {
                pointer = index;
                anchorX = state.getLandingX(index);
                anchorY = state.getLandingY(index);
                direction = SwipeDirection.NONE;
            }
        }
        if (pointer != NONE)
        {
            follow(state.getPointerX(pointer), state.getPointerY(pointer));
            if (!state.isPointerTouching(pointer))
            {
                pointer = NONE;
            }
        }
    }

    /**
     * Turns when the finger went far enough.
     *
     * @param x The horizontal position of the finger.
     * @param y The vertical position of the finger.
     */
    private void follow(double x, double y)
    {
        final double moveX = x - anchorX;
        final double moveY = y - anchorY;
        if (Math.max(Math.abs(moveX), Math.abs(moveY)) >= distance)
        {
            final SwipeDirection way = SwipeDirection.toward(moveX, moveY);
            if (way != direction)
            {
                direction = way;
                turn = way;
            }
            anchorX = x;
            anchorY = y;
        }
    }

    /**
     * Forgets the finger until it lands again.
     */
    public void reset()
    {
        pointer = NONE;
        direction = SwipeDirection.NONE;
        turn = SwipeDirection.NONE;
    }

    /**
     * Returns the direction taken at this step.
     *
     * @return The direction, {@link SwipeDirection#NONE} if the finger did not turn.
     */
    public SwipeDirection getTurn()
    {
        return turn;
    }

    /**
     * Returns the direction last taken by the finger that leads, or by the last one that did.
     *
     * @return The direction, {@link SwipeDirection#NONE} since its landing.
     */
    public SwipeDirection getDirection()
    {
        return direction;
    }
}
