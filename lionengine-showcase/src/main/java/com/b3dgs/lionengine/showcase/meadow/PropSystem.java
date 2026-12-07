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

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Drives the props. Slot {@value #SLOT}, after the gravity (2000) and before the movement (3000): a plank or a lift
 * that reached an end of its course goes back, and a crate that fell out of the level is removed. The collision of the
 * engine does the rest: it carries the rider of a plank or a lift and pushes the fox out of their way, and the fox
 * pushes the crates (ADR-0210).
 */
final class PropSystem implements GameSystem
{
    /** Slot of the system. */
    static final int SLOT = 2500;

    /** Height under which a crate fell out of the level, in meters. */
    private static final double LOST = -3.0;

    /** The objects. */
    private final Actors actors;

    /**
     * Creates the system.
     *
     * @param actors The objects.
     */
    PropSystem(Actors actors)
    {
        this.actors = actors;
    }

    @Override
    public void update(double stepSeconds)
    {
        final Query query = actors.getPropQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            final Prop prop = actors.getProps().get(id);
            final Transformable transformable = actors.getTransformables().get(id);
            if (prop.getKind().isMover())
            {
                drive(prop, transformable, actors.getMovables().get(id));
            }
            else if (transformable.getY() < LOST)
            {
                actors.getWorld().remove(id);
            }
        }
    }

    /**
     * Turns a plank or a lift back at the end of its course.
     *
     * @param prop The prop.
     * @param transformable Its position.
     * @param movable Its velocity.
     */
    private static void drive(Prop prop, Transformable transformable, Movable movable)
    {
        final boolean vertical = prop.getKind().isVertical();
        final double position = vertical ? transformable.getY() : transformable.getX();
        final double speed = prop.getKind().getSpeed();
        final double velocity = vertical ? movable.getVelocityY() : movable.getVelocityX();
        final double direction;
        if (position >= prop.getMax())
        {
            direction = -1.0;
        }
        else if (position <= prop.getMin())
        {
            direction = 1.0;
        }
        else
        {
            direction = velocity < 0.0 ? -1.0 : 1.0;
        }
        movable.setVelocity(vertical ? 0.0 : direction * speed, vertical ? direction * speed : 0.0);
    }
}
