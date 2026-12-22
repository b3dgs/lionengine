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
 * Game trait of a prop: its kind, and for a plank or a lift the ends of its course, the range its center follows.
 *
 * @since 11.0.0
 */
public final class Prop
{
    /** Type of the trait. */
    static final TraitType<Prop> TYPE = new TraitType<>()
    {
        @Override
        public Prop create()
        {
            return new Prop();
        }

        @Override
        public void reset(Prop trait)
        {
            trait.kind = PropKind.CRATE;
            trait.min = 0.0;
            trait.max = 0.0;
        }
    };

    /** The kind. */
    private PropKind kind = PropKind.CRATE;
    /** The lowest center of the course, in meters. */
    private double min;
    /** The highest center of the course, in meters. */
    private double max;

    /**
     * Creates the trait.
     */
    Prop()
    {
        super();
    }

    /**
     * Sets the prop.
     *
     * @param kind The kind.
     * @param min The lowest center of the course, in meters.
     * @param max The highest center of the course, in meters.
     */
    void set(PropKind kind, double min, double max)
    {
        this.kind = kind;
        this.min = min;
        this.max = max;
    }

    /**
     * Returns the kind.
     *
     * @return The kind.
     */
    public PropKind getKind()
    {
        return kind;
    }

    /**
     * Returns the lowest center of the course.
     *
     * @return The position, in meters.
     */
    double getMin()
    {
        return min;
    }

    /**
     * Returns the highest center of the course.
     *
     * @return The position, in meters.
     */
    double getMax()
    {
        return max;
    }
}
