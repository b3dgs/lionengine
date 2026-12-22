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
package com.b3dgs.lionengine.traits;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.SlottedSystem;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;

/**
 * Standard system: captures the previous depth of every {@link Depth} at the start of the step (REQ-DEPTH-004,
 * REQ-STD-011, ADR-0017, ADR-0030, decision 8, ADR-0034, ADR-0250, ADR-0254).
 *
 * <p>
 * At each step, for each object having a {@link Depth} and none of the excluded trait types, copies the depth into the
 * previous depth, so that drawing can interpolate between them with {@code alpha} and the previous depth is the one
 * the step started from, whatever moves the object afterwards: what {@link TransformCaptureSystem} does for the
 * position. A world drawn in depth adds both.
 * </p>
 *
 * <p>
 * Units: meters, the copy is exact. The result depends only on the depths, never on the iteration order, rendering or
 * a frontend; the step duration is not used.
 * </p>
 *
 * <p>
 * Slot: {@value #SLOT} ({@link Integer#MIN_VALUE}), the slot of {@link TransformCaptureSystem}, before every other
 * slot. Systems of equal slots run in registration order, so the game registers the two captures, in any order,
 * before any other system it might give the same slot. A game that does not draw with interpolation may leave it out.
 * </p>
 *
 * <p>
 * Preconditions: the trait type is registered in the given world before the system is created, which reads its storage
 * from it; the system is added to that world only, with {@link World#addSystem(SlottedSystem)}. It creates one query at
 * construction and allocates nothing per step. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class DepthCaptureSystem implements SlottedSystem
{
    /** The slot of the system, before every other one, as {@link TransformCaptureSystem#SLOT} (ADR-0080). */
    public static final int SLOT = Integer.MIN_VALUE;

    /** The depths. */
    private final TraitReader<Depth> depths;
    /** The captured objects. */
    private final Query captured;

    /**
     * Creates the system, without excluded trait type.
     *
     * @param world The world the system is added to.
     * @throws IllegalArgumentException If the world is {@code null}.
     * @throws IllegalStateException If the world has not registered the type of {@link Depth}, if called during a
     *             flush, or if the world failed.
     */
    public DepthCaptureSystem(World world)
    {
        this(world, Storages.NONE);
    }

    /**
     * Creates the system, skipping the objects that carry any of the excluded trait types (REQ-STD-011), for example
     * network proxies (ADR-0038).
     *
     * @param world The world the system is added to.
     * @param excluded The storages of the excluded trait types in the world, possibly none; the array is not kept.
     * @throws IllegalArgumentException If an argument is {@code null}, or the excluded set contains {@code null}, a
     *             storage of another world or one of a type the system needs.
     * @throws IllegalStateException If the world has not registered the type of {@link Depth}, if called during a
     *             flush, or if the world failed.
     */
    public DepthCaptureSystem(World world, TraitStorage<?>[] excluded)
    {
        final TraitStorage<Depth> depthStorage = Storages.getRequired(world, Depth.TYPE);
        captured = world.createQuery(new TraitStorage<?>[]
        {
            depthStorage
        }, excluded);
        depths = depthStorage.createReader(captured);
    }

    /**
     * Returns the captured objects.
     *
     * @return The query of the objects having a {@link Depth} and no excluded trait.
     */
    public Query getQuery()
    {
        return captured;
    }

    @Override
    public int getSlot()
    {
        return SLOT;
    }

    /**
     * Copies the depth of each captured object into its previous depth.
     *
     * @param stepSeconds The constant step, in seconds; not used, the capture does not depend on it.
     */
    @Override
    public void update(double stepSeconds)
    {
        final int count = captured.getCount();
        for (int i = 0; i < count; i++)
        {
            depths.get(i).capture();
        }
    }
}
