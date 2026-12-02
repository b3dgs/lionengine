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
package com.b3dgs.lionengine.composition;

import com.b3dgs.lionengine.camera.FollowLookup;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The follow adapter: a {@link FollowLookup} over a world, giving the {@link Transformable} position (the object
 * center in meters, Y up, ADR-0034) of an object by its ID (REQ-CAM-004, ADR-0029, ADR-0074, ADR-0092, ADR-0150).
 *
 * <p>
 * {@code camera} does not depend on {@code ecs}: this class joins them (ADR-0031). It checks the key with
 * {@link World#isAlive(long)}, which never throws, so a removed object, a pending one, a stale ID, an unknown key and
 * an object without {@link Transformable} are reported absent, writing nothing, and the camera stops following and
 * keeps its last position. Allocates nothing. Called on the runtime thread only, after the world's systems and flush
 * (ADR-0092).
 * </p>
 *
 * @since 11.0.0
 */
public final class WorldFollowLookup implements FollowLookup
{
    /** The world of the objects. */
    private final World world;
    /** The positions of the objects. */
    private final TraitStorage<Transformable> transformables;

    /**
     * Creates the adapter.
     *
     * @param world The world of the objects.
     * @param transformables The storage of {@link Transformable#TYPE} registered in the world.
     */
    public WorldFollowLookup(World world, TraitStorage<Transformable> transformables)
    {
        super();
        this.world = world;
        this.transformables = transformables;
    }

    @Override
    public boolean locate(long key, double[] position)
    {
        final boolean found = world.isAlive(key) && transformables.has(key);
        if (found)
        {
            final Transformable transformable = transformables.get(key);
            position[0] = transformable.getX();
            position[1] = transformable.getY();
        }
        return found;
    }
}
