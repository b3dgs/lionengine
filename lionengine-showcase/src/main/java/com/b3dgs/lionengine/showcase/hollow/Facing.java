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
package com.b3dgs.lionengine.showcase.hollow;

/**
 * The side a fighter faces. The sheets draw three of them: the left is the right mirrored.
 */
enum Facing
{
    /** Toward the bottom of the screen. */
    DOWN("down", false),
    /** Toward the right. */
    RIGHT("side", false),
    /** Toward the top of the screen. */
    UP("up", false),
    /** Toward the left. */
    LEFT(RIGHT.label, true);

    /**
     * Returns the side of a direction.
     *
     * @param x The horizontal part of the direction, positive to the right.
     * @param y The vertical part of the direction, positive up.
     * @return The side of its longest part; right or left when both are as long.
     */
    static Facing of(double x, double y)
    {
        final Facing facing;
        if (Math.abs(x) >= Math.abs(y))
        {
            facing = x < 0.0 ? LEFT : RIGHT;
        }
        else
        {
            facing = y < 0.0 ? DOWN : UP;
        }
        return facing;
    }

    /** Name of the side in the animations of a sheet. */
    private final String label;
    /** {@code true} if the frames are drawn mirrored. */
    private final boolean mirrored;

    /**
     * Creates a side.
     *
     * @param label Its name in the animations.
     * @param mirrored {@code true} to mirror the frames.
     */
    Facing(String label, boolean mirrored)
    {
        this.label = label;
        this.mirrored = mirrored;
    }

    /**
     * Returns the name of the side in the animations.
     *
     * @return The name.
     */
    String getLabel()
    {
        return label;
    }

    /**
     * Tells whether the frames are mirrored.
     *
     * @return {@code true} for the left.
     */
    boolean isMirrored()
    {
        return mirrored;
    }
}
