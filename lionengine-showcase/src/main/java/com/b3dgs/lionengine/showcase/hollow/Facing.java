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
 * The side a fighter faces. Westward rows have their own grips and are reflected at draw time.
 *
 * @since 11.0.0
 */
public enum Facing
{
    /** Toward the bottom of the screen. */
    DOWN("down", false),
    /** Toward the right. */
    RIGHT("side", false),
    /** Toward the top of the screen. */
    UP("up", false),
    /** Toward the left. */
    LEFT("left", true),
    /** Toward the bottom right. */
    DOWN_RIGHT("down-right", false),
    /** Toward the bottom left. */
    DOWN_LEFT("down-left", true),
    /** Toward the top right. */
    UP_RIGHT("up-right", false),
    /** Toward the top left. */
    UP_LEFT("up-left", true);

    /** Tangent of half a 45 degree sector. */
    private static final double LIMIT = Math.sqrt(2.0) - 1.0;

    /**
     * Returns the side of a direction.
     *
     * @param x The horizontal part of the direction, positive to the right.
     * @param y The vertical part of the direction, positive up.
     * @return The nearest of eight directions, or right for a zero vector.
     */
    public static Facing of(double x, double y)
    {
        final Facing facing;
        if (Math.abs(y) <= Math.abs(x) * LIMIT)
        {
            facing = x < 0.0 ? LEFT : RIGHT;
        }
        else if (Math.abs(x) <= Math.abs(y) * LIMIT)
        {
            facing = y < 0.0 ? DOWN : UP;
        }
        else if (y < 0.0)
        {
            facing = x < 0.0 ? DOWN_LEFT : DOWN_RIGHT;
        }
        else
        {
            facing = x < 0.0 ? UP_LEFT : UP_RIGHT;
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
    public boolean isMirrored()
    {
        return mirrored;
    }
}
