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

import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Game trait of a monster: its kind, the direction it goes, the center of its flight, and whether it was defeated,
 * read and written by the {@link MonsterSystem}.
 *
 * @since 11.0.0
 */
public final class Monster
{
    /** Type of the trait. */
    static final TraitType<Monster> TYPE = new TraitType<>()
    {
        @Override
        public Monster create()
        {
            return new Monster();
        }

        @Override
        public void reset(Monster trait)
        {
            trait.kind = Kind.HEDGEHOG;
            trait.direction = -1;
            trait.originX = 0.0;
            trait.originY = 0.0;
            trait.phase = 0.0;
            trait.defeated = false;
        }
    };

    /** Kind. */
    private Kind kind = Kind.HEDGEHOG;
    /** Direction: {@code -1} left or down, {@code 1} right or up. */
    private int direction = -1;
    /** Horizontal center of the flight, in meters. */
    private double originX;
    /** Vertical center of the flight, in meters. */
    private double originY;
    /** Time of the bob of a bee, in seconds. */
    private double phase;
    /** {@code true} once stomped. */
    private boolean defeated;

    /**
     * Creates the trait.
     */
    Monster()
    {
        super();
    }

    /**
     * Sets up a monster at its spawn, going left (or down).
     *
     * @param kind The kind.
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     */
    void spawn(Kind kind, double x, double y)
    {
        this.kind = kind;
        originX = x;
        originY = y;
        direction = -1;
        phase = 0.0;
        defeated = false;
    }

    /**
     * Returns the kind.
     *
     * @return The kind.
     */
    public Kind getKind()
    {
        return kind;
    }

    /**
     * Returns the direction.
     *
     * @return {@code -1} left or down, {@code 1} right or up.
     */
    public int getDirection()
    {
        return direction;
    }

    /**
     * Turns back.
     */
    public void turn()
    {
        direction = -direction;
    }

    /**
     * Returns the horizontal center of the flight.
     *
     * @return The center, in meters.
     */
    public double getOriginX()
    {
        return originX;
    }

    /**
     * Returns the vertical center of the flight.
     *
     * @return The center, in meters.
     */
    double getOriginY()
    {
        return originY;
    }

    /**
     * Advances the time of the bob.
     *
     * @param seconds The time of the step, in seconds.
     * @return The time, in seconds.
     */
    double advance(double seconds)
    {
        phase += seconds;
        return phase;
    }

    /**
     * Tells whether the monster was defeated.
     *
     * @return {@code true} once stomped.
     */
    public boolean isDefeated()
    {
        return defeated;
    }

    /**
     * Marks the monster as defeated.
     */
    void defeat()
    {
        defeated = true;
    }
}
