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

import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.runtime.UpdateCallback;

/**
 * Game logic of one hero of {@link InputExample}, the update callback of the loop: advances the input, then reads
 * the actions and the pointer (REQ-IN-001, REQ-IN-003, REQ-IN-004, ADR-0040, ADR-0096, ADR-0098).
 *
 * @since 11.0.0
 */
public final class Hero implements UpdateCallback
{
    /** Input of the hero. */
    private final InputState input;
    /** Number of jumps. */
    private int jumps;
    /** Number of shots. */
    private int shots;
    /** Horizontal position, in meters. */
    private double x;
    /** Horizontal position of the last aimed shot, in logical-frame pixels. */
    private double aimX;
    /** Vertical position of the last aimed shot, in logical-frame pixels. */
    private double aimY;

    /**
     * Creates a hero at {@code x = 0}.
     *
     * @param input The input of the hero.
     */
    public Hero(InputState input)
    {
        this.input = input;
    }

    @Override
    public void update(double stepSeconds)
    {
        input.advance();
        if (input.wasPressed(InputExample.JUMP))
        {
            jumps++;
        }
        if (input.wasPressed(InputExample.FIRE))
        {
            shots++;
            if (input.isPointerInside(0))
            {
                aimX = input.getPointerX(0);
                aimY = input.getPointerY(0);
            }
        }
        x += InputExample.SPEED * input.getValue(InputExample.MOVE) * stepSeconds;
    }

    /**
     * Returns the number of jumps.
     *
     * @return The jumps.
     */
    public int getJumps()
    {
        return jumps;
    }

    /**
     * Returns the number of shots.
     *
     * @return The shots.
     */
    public int getShots()
    {
        return shots;
    }

    /**
     * Returns the horizontal pointer position of the last shot fired with the pointer inside the frame.
     *
     * @return The position in logical-frame pixels, {@code 0} before such a shot.
     */
    public double getAimX()
    {
        return aimX;
    }

    /**
     * Returns the vertical pointer position of the last shot fired with the pointer inside the frame.
     *
     * @return The position in logical-frame pixels, Y down, {@code 0} before such a shot.
     */
    public double getAimY()
    {
        return aimY;
    }

    /**
     * Returns the horizontal position.
     *
     * @return The position, in meters.
     */
    public double getX()
    {
        return x;
    }
}
