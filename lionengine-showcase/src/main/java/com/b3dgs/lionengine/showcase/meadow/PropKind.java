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

import com.b3dgs.lionengine.traits.CollisionRole;

/**
 * The kinds of props of the level, objects the fox stands on, rides or pushes with the collision roles of the engine
 * (ADR-0210): a moving plank, a lift and a crate.
 *
 * @since 11.0.0
 */
public enum PropKind
{
    /** A plank going left and right over a pit: a one-way platform that carries its rider. */
    PLANK("plank", CollisionRole.PLATFORM, Tuning.PLANK_SPEED, Tuning.PLANK_WIDTH, Tuning.PLANK_THICKNESS),
    /** A slab going up and down: a solid object that carries its rider and blocks from every side. */
    LIFT("lift", CollisionRole.SOLID, Tuning.LIFT_SPEED, 0.0, Tuning.LIFT_THICKNESS),
    /** A crate: a pushable object the fox pushes along the ground and stands on. */
    CRATE("crate", CollisionRole.PUSHABLE, 0.0, Tuning.CRATE_SIZE, Tuning.CRATE_SIZE);

    /**
     * Returns the kind of a type of the level.
     *
     * @param name The name of its shapes in the level: {@code plank}, {@code lift} or {@code crate}.
     * @return The kind, {@code null} if the name is no kind.
     */
    public static PropKind of(String name)
    {
        for (final PropKind kind : values())
        {
            if (kind.type.equals(name))
            {
                return kind;
            }
        }
        return null;
    }

    /** The name of its shapes in the level. */
    private final String type;
    /** The collision role. */
    private final CollisionRole role;
    /** The speed along its course, in meters per second, {@code 0} for a crate. */
    private final double speed;
    /** The width, in meters, {@code 0} when the course gives it. */
    private final double width;
    /** The height, in meters. */
    private final double thickness;

    /**
     * Creates a kind.
     *
     * @param type The name of its shapes in the level.
     * @param role The collision role.
     * @param speed The speed along its course, in meters per second.
     * @param width The width, in meters, {@code 0} for the width of the rectangle of the level.
     * @param thickness The height, in meters.
     */
    PropKind(String type, CollisionRole role, double speed, double width, double thickness)
    {
        this.type = type;
        this.role = role;
        this.speed = speed;
        this.width = width;
        this.thickness = thickness;
    }

    /**
     * Returns the name of its shapes in the level.
     *
     * @return The type, lower case.
     */
    String getType()
    {
        return type;
    }

    /**
     * Returns the collision role.
     *
     * @return The role.
     */
    CollisionRole getRole()
    {
        return role;
    }

    /**
     * Returns the speed.
     *
     * @return The speed along the course, in meters per second, {@code 0} for a crate.
     */
    double getSpeed()
    {
        return speed;
    }

    /**
     * Returns the width.
     *
     * @return The width, in meters, {@code 0} when the rectangle of the level gives it.
     */
    double getWidth()
    {
        return width;
    }

    /**
     * Returns the height.
     *
     * @return The height, in meters.
     */
    double getThickness()
    {
        return thickness;
    }

    /**
     * Tells whether the kind follows a course.
     *
     * @return {@code true} for a plank and a lift, {@code false} for a crate.
     */
    boolean isMover()
    {
        return this != CRATE;
    }

    /**
     * Tells whether the course is vertical.
     *
     * @return {@code true} for a lift.
     */
    boolean isVertical()
    {
        return this == LIFT;
    }
}
