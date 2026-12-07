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
package com.b3dgs.lionengine.examples.depth;

import com.b3dgs.lionengine.ecs.GameSystem;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.traits.Depth;
import com.b3dgs.lionengine.traits.Lifetime;

/**
 * The system of {@link DepthFlightExample}: every object with a {@link Depth} comes nearer at the speed of the
 * flight, and a star that passed the viewer goes back to the far end of the field (REQ-DEPTH-004, REQ-DOC-001,
 * ADR-0254).
 *
 * <p>
 * Two queries: every object with a depth, for the move; the same without a {@link Lifetime}, the stars, for the way
 * back (an asteroid has a lifetime, and is removed by its system instead). A star that goes back jumps: its previous
 * depth is set with its depth, so that no frame draws it on the way. Runs once per step, after the capture of the
 * previous depths.
 * </p>
 */
final class FlightSystem implements GameSystem
{
    /** Slot of the system: after the captures, before the lifetimes. */
    static final int SLOT = 0;

    /** Every object with a depth. */
    private final Query flying;
    /** The depths of the objects of {@link #flying}. */
    private final TraitReader<Depth> depths;
    /** The objects with a depth and no lifetime: the stars. */
    private final Query stars;
    /** The depths of the objects of {@link #stars}. */
    private final TraitReader<Depth> starDepths;
    /** Speed of the flight, in meters per second. */
    private final double speed;
    /** Depth under which a star goes back, in meters. */
    private final double end;
    /** Depth a star goes back by, in meters. */
    private final double range;

    /**
     * Creates the system.
     *
     * @param world The world.
     * @param depths The storage of the depths.
     * @param lifetimes The storage of the lifetimes, which the stars do not have.
     * @param measures The speed in meters per second, the depth under which a star goes back and the depth it goes
     *            back by, in meters.
     */
    FlightSystem(World world, TraitStorage<Depth> depths, TraitStorage<Lifetime> lifetimes, double... measures)
    {
        super();

        flying = world.createQuery(depths);
        this.depths = depths.createReader(flying);
        stars = world.createQuery(new TraitStorage<?>[]
        {
            depths
        }, new TraitStorage<?>[]
        {
            lifetimes
        });
        starDepths = depths.createReader(stars);
        speed = measures[0];
        end = measures[1];
        range = measures[2];
    }

    @Override
    public void update(double stepSeconds)
    {
        final double distance = speed * stepSeconds;
        final int count = flying.getCount();
        for (int i = 0; i < count; i++)
        {
            final Depth depth = depths.get(i);
            depth.setZ(depth.getZ() - distance);
        }
        final int starCount = stars.getCount();
        for (int i = 0; i < starCount; i++)
        {
            final Depth depth = starDepths.get(i);
            if (depth.getZ() < end)
            {
                final double z = depth.getZ() + range;
                depth.setZ(z);
                depth.setPreviousZ(z);
            }
        }
    }
}
