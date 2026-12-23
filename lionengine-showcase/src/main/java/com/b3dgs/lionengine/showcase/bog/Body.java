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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.ecs.TraitType;

/**
 * The trait of a body (real-time-strategy.md, "Combat"; ADR-0286): a unit that died leaves the world at once, so that
 * nothing of the rules reads it any more, and a body of its own takes its place, its kind, side and facing, for
 * {@value #DURATION} s: its death drawn first, then the body. Its position is its
 * {@link com.b3dgs.lionengine.traits.Transformable}.
 *
 * @since 11.0.0
 */
public final class Body
{
    /** Type of the trait. */
    static final TraitType<Body> TYPE = new TraitType<>()
    {
        @Override
        public Body create()
        {
            return new Body();
        }

        @Override
        public void reset(Body trait)
        {
            trait.lay(Kind.GOBLIN_DIGGER, 0, Facing.DOWN);
        }
    };

    /** Time a body lies, in seconds. */
    static final double DURATION = 8.0;

    /** The kind of the unit. */
    private Kind kind = Kind.GOBLIN_DIGGER;
    /** Its side. */
    private int side;
    /** Its facing. */
    private Facing facing = Facing.DOWN;
    /** Time since the death, in seconds. */
    private double time;

    /**
     * Creates a body.
     */
    Body()
    {
        super();
    }

    /**
     * Lays the body of a unit.
     *
     * @param unit The kind of the unit.
     * @param number Its side.
     * @param face Its facing.
     */
    void lay(Kind unit, int number, Facing face)
    {
        kind = unit;
        side = number;
        facing = face;
        time = 0.0;
    }

    /**
     * Counts the time since the death.
     *
     * @param seconds The time passed, in seconds.
     * @return The time since the death, in seconds.
     */
    double age(double seconds)
    {
        time += seconds;
        return time;
    }

    /**
     * Returns the kind of the unit.
     *
     * @return The kind.
     */
    public Kind getKind()
    {
        return kind;
    }

    /**
     * Returns its side.
     *
     * @return {@code 1} or {@code 2}.
     */
    public int getSide()
    {
        return side;
    }

    /**
     * Returns its facing.
     *
     * @return The facing.
     */
    public Facing getFacing()
    {
        return facing;
    }

    /**
     * Returns the time since the death.
     *
     * @return The time, in seconds.
     */
    public double getTime()
    {
        return time;
    }
}
