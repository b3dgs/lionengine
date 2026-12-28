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
package com.b3dgs.lionengine.showcase.ridge;

import com.b3dgs.lionengine.dynamics.RigidContact;
import com.b3dgs.lionengine.dynamics.RigidContactListener;

/**
 * Follows the contacts of the bouncers with the ground: the wind leaves them on it, and each hit is told.
 */
final class Bounces implements RigidContactListener
{
    /** Mass of a bouncer, a disc of a density of 1, in kilograms. */
    private static final double MASS = Math.PI * Tuning.BOUNCER_RADIUS * Tuning.BOUNCER_RADIUS;

    /** The things that fly. */
    private final FlyingPool pool;
    /** What happens in the step. */
    private final Events events;

    /**
     * Creates the listener.
     *
     * @param pool The things that fly.
     * @param events What happens in the step.
     */
    Bounces(FlyingPool pool, Events events)
    {
        super();

        this.pool = pool;
        this.events = events;
    }

    @Override
    public void onBegin(RigidContact contact)
    {
        final Flying flying = contact.isTile() ? pool.find(contact.getObjectA()) : null;
        if (flying != null)
        {
            final double change = contact.getNormalImpulse() / MASS;
            if (flying.getContacts() == 0 && change >= Tuning.BOUNCE_LEAST)
            {
                events.add(EventKind.BOUNCE, contact.getPointX(), contact.getPointY(), change, flying.getCrop());
            }
            flying.touch(1);
        }
    }

    @Override
    public void onEnd(RigidContact contact)
    {
        final Flying flying = contact.isTile() ? pool.find(contact.getObjectA()) : null;
        if (flying != null)
        {
            flying.touch(-1);
        }
    }
}
