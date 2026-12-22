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
package com.b3dgs.lionengine.showcase.nebula;

/**
 * The kinds of foes: two stones that drift and two flyers that steer.
 *
 * @since 11.0.0
 */
public enum Kind
{
    /** A rock: drifts slowly, spinning, takes three bolts and breaks into two pebbles. */
    ROCK(Tuning.ROCK_SIZE, 3, 50),
    /** A pebble: drifts fast, spinning. */
    PEBBLE(Tuning.SMALL_SIZE, 1, 20),
    /** A drone: flies left, weaving up and down, in a row of four. */
    DRONE(Tuning.SMALL_SIZE, 1, 30),
    /** A wasp: flies in, hovers, shoots orbs at the moth, then flies on; it takes two bolts. */
    WASP(Tuning.SMALL_SIZE, 2, 60);

    /** Side of the box, in meters. */
    private final double size;
    /** Bolts it takes. */
    private final int health;
    /** Points it gives. */
    private final int points;

    /**
     * Creates a kind.
     *
     * @param size The side of its box, in meters.
     * @param health The bolts it takes.
     * @param points The points it gives.
     */
    Kind(double size, int health, int points)
    {
        this.size = size;
        this.health = health;
        this.points = points;
    }

    /**
     * Returns the side of the box.
     *
     * @return The side, in meters.
     */
    double getSize()
    {
        return size;
    }

    /**
     * Returns the bolts the kind takes.
     *
     * @return The health of a new foe.
     */
    int getHealth()
    {
        return health;
    }

    /**
     * Returns the points the kind gives.
     *
     * @return The points.
     */
    int getPoints()
    {
        return points;
    }

    /**
     * Tells whether the kind is a stone, which drifts and spins.
     *
     * @return {@code true} for a rock or a pebble.
     */
    public boolean isStone()
    {
        return this == ROCK || this == PEBBLE;
    }
}
