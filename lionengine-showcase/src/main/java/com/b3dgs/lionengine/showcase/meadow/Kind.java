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
package com.b3dgs.lionengine.showcase.meadow;

/**
 * The kinds of monsters: two walkers under gravity and two flyers that do not fall.
 *
 * @since 11.0.0
 */
public enum Kind
{
    /** A hedgehog: walks slowly and turns back at walls and at the edge of the ground. */
    HEDGEHOG(true, Tuning.HEDGEHOG_SPEED),
    /** A beetle: walks fast, turns back at walls and walks off ledges. */
    BEETLE(true, Tuning.BEETLE_SPEED),
    /** A bee: flies left and right around its spawn, bobbing. */
    BEE(false, Tuning.BEE_SPEED),
    /** A bat: flies up and down around its spawn. */
    BAT(false, Tuning.BAT_SPEED);

    /**
     * Returns the kind of a name of the level.
     *
     * @param name The name, lower case: {@code hedgehog}, {@code beetle}, {@code bee} or {@code bat}.
     * @return The kind.
     * @throws IllegalArgumentException If the name is no kind.
     */
    public static Kind of(String name)
    {
        for (final Kind kind : values())
        {
            if (kind.name().equalsIgnoreCase(name))
            {
                return kind;
            }
        }
        throw new IllegalArgumentException("Unknown monster kind: " + name);
    }

    /** {@code true} for a walker under gravity, {@code false} for a flyer. */
    private final boolean walker;
    /** Speed. */
    private final double speed;

    /**
     * Creates a kind.
     *
     * @param walker {@code true} for a walker under gravity.
     * @param speed The speed, in meters per second.
     */
    Kind(boolean walker, double speed)
    {
        this.walker = walker;
        this.speed = speed;
    }

    /**
     * Tells whether the kind walks under gravity.
     *
     * @return {@code true} for a walker, {@code false} for a flyer.
     */
    public boolean isWalker()
    {
        return walker;
    }

    /**
     * Returns the speed.
     *
     * @return The speed, in meters per second.
     */
    public double getSpeed()
    {
        return speed;
    }
}
