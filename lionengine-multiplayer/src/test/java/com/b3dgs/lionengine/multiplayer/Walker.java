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
package com.b3dgs.lionengine.multiplayer;

import com.b3dgs.lionengine.input.InputState;

/**
 * A game system of the tests reading an {@link InputState}: the same code drives an avatar in a local game, from the
 * device state, and in a networked game, from the input of a player on the server or of the local player on a client
 * (REQ-MP-009, ADR-0038 section 6).
 */
final class Walker
{
    /** Speed of the steering, in meters per tick. */
    private static final double SPEED = 0.1;

    /** The position. */
    private double x;
    /** The jumps. */
    private int jumps;
    /** The releases of jump. */
    private int landings;
    /** The ticks fire was held. */
    private int firing;
    /** The ticks right was held. */
    private int right;

    /**
     * Creates a walker at the origin.
     */
    Walker()
    {
        super();
    }

    /**
     * Runs one tick from an input.
     *
     * @param input The input of the tick.
     */
    void update(InputState input)
    {
        if (input.wasPressed(TestInputs.JUMP))
        {
            jumps++;
        }
        if (input.wasReleased(TestInputs.JUMP))
        {
            landings++;
        }
        if (input.isDown(TestInputs.FIRE))
        {
            firing++;
        }
        if (input.isDown(TestInputs.RIGHT))
        {
            right++;
        }
        x += input.getValue(TestInputs.STEER) * SPEED * input.getValue(TestInputs.THROTTLE);
    }

    /**
     * Returns the position.
     *
     * @return The position.
     */
    double getX()
    {
        return x;
    }

    /**
     * Returns the jumps.
     *
     * @return The count.
     */
    int getJumps()
    {
        return jumps;
    }

    /**
     * Returns the releases of jump.
     *
     * @return The count.
     */
    int getLandings()
    {
        return landings;
    }

    /**
     * Returns the ticks fire was held.
     *
     * @return The count.
     */
    int getFiring()
    {
        return firing;
    }

    /**
     * Returns the ticks right was held.
     *
     * @return The count.
     */
    int getRight()
    {
        return right;
    }
}
