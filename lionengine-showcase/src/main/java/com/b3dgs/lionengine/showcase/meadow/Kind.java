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
 */
enum Kind
{
    /** A hedgehog: walks slowly and turns back at walls and at the edge of the ground. */
    HEDGEHOG('h', true, Tuning.HEDGEHOG_SPEED),
    /** A beetle: walks fast, turns back at walls and walks off ledges. */
    BEETLE('k', true, Tuning.BEETLE_SPEED),
    /** A bee: flies left and right around its spawn, bobbing. */
    BEE('e', false, Tuning.BEE_SPEED),
    /** A bat: flies up and down around its spawn. */
    BAT('v', false, Tuning.BAT_SPEED);

    /**
     * Returns the kind of a level character.
     *
     * @param symbol The character.
     * @return The kind, {@code null} if the character is no monster.
     */
    static Kind of(char symbol)
    {
        for (final Kind kind : values())
        {
            if (kind.symbol == symbol)
            {
                return kind;
            }
        }
        return null;
    }

    /** Character of the kind in the level. */
    private final char symbol;
    /** {@code true} for a walker under gravity, {@code false} for a flyer. */
    private final boolean walker;
    /** Speed. */
    private final double speed;

    /**
     * Creates a kind.
     *
     * @param symbol The character in the level.
     * @param walker {@code true} for a walker under gravity.
     * @param speed The speed, in meters per second.
     */
    Kind(char symbol, boolean walker, double speed)
    {
        this.symbol = symbol;
        this.walker = walker;
        this.speed = speed;
    }

    /**
     * Tells whether the kind walks under gravity.
     *
     * @return {@code true} for a walker, {@code false} for a flyer.
     */
    boolean isWalker()
    {
        return walker;
    }

    /**
     * Returns the speed.
     *
     * @return The speed, in meters per second.
     */
    double getSpeed()
    {
        return speed;
    }
}
