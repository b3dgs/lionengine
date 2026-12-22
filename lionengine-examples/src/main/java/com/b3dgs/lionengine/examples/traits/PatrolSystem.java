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
package com.b3dgs.lionengine.examples.traits;

import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.SlottedSystem;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A game-defined system, written on the model of the standard systems: walks each guard between the bounds of its
 * {@link Patrol} (REQ-STD-007, REQ-STD-008, REQ-TRAIT-001, ADR-0011, ADR-0030, ADR-0034, ADR-0085).
 *
 * <p>
 * At each step, for each object having a {@link Transformable}, a {@link Movable} and a {@link Patrol} and none of the
 * excluded trait types, in the iteration order of its query: if its center X is at or past the right bound it turns
 * left, at or past the left bound it turns right, then its horizontal velocity is set to the speed in its direction;
 * the vertical velocity is kept. The result depends only on the trait values, never on the iteration order, rendering
 * or a frontend. Units: meters, meters per second.
 * </p>
 *
 * <p>
 * Slot: {@value #SLOT}, in the game range of the decisions that set velocities, after the standard {@code Jump}
 * (1000) and before {@code Gravity} (2000), {@code Movement} (3000), which integrates the velocity, and
 * {@code Collision} (4000), which keeps the guard on the tiles (ADR-0034).
 * </p>
 *
 * <p>
 * Preconditions: the trait types are registered in the given world before the system is created, which reads their
 * storages from it; the system is added to that world only, with {@link World#addSystem(SlottedSystem)}. It creates one
 * query and one {@link TraitReader} per trait type at construction, reads the traits by position in the query, and
 * allocates nothing per step. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class PatrolSystem implements SlottedSystem
{
    /** The slot of the system: a game decision that sets velocities (ADR-0034). */
    public static final int SLOT = 1500;
    /** No excluded trait type. */
    private static final TraitStorage<?>[] NO_EXCLUDED = new TraitStorage<?>[0];

    /** The transformables. */
    private final TraitReader<Transformable> transformables;
    /** The movables. */
    private final TraitReader<Movable> movables;
    /** The patrols. */
    private final TraitReader<Patrol> patrols;
    /** The patrolling objects. */
    private final Query guards;

    /**
     * Creates the system, without excluded trait type.
     *
     * @param world The world the system is added to.
     * @throws IllegalArgumentException If the world is {@code null}.
     * @throws IllegalStateException If the world has not registered the types of {@link Transformable},
     *             {@link Movable} and {@link Patrol}, if called during a flush, or if the world failed.
     */
    public PatrolSystem(World world)
    {
        this(world, NO_EXCLUDED);
    }

    /**
     * Creates the system, skipping the objects that carry any of the excluded trait types, as the standard systems
     * (REQ-STD-011).
     *
     * @param world The world the system is added to.
     * @param excluded The storages of the excluded trait types in the world, possibly none; the array is not kept.
     * @throws IllegalArgumentException If an argument is {@code null}, or the excluded set contains {@code null}, a
     *             storage of another world or one of a type the system needs.
     * @throws IllegalStateException If the world has not registered the types of {@link Transformable},
     *             {@link Movable} and {@link Patrol}, if called during a flush, or if the world failed.
     */
    public PatrolSystem(World world, TraitStorage<?>[] excluded)
    {
        if (world == null)
        {
            throw new IllegalArgumentException("World is null");
        }
        // The storages come from the world, which names the trait in its error when a type is not registered.
        final TraitStorage<Transformable> transformableStorage = world.getStorage(Transformable.TYPE);
        final TraitStorage<Movable> movableStorage = world.getStorage(Movable.TYPE);
        final TraitStorage<Patrol> patrolStorage = world.getStorage(Patrol.TYPE);
        guards = world.createQuery(new TraitStorage<?>[]
        {
            transformableStorage, movableStorage, patrolStorage
        }, excluded);
        // One reader per trait type of the query: the loop then reads by position, without checking each object again.
        transformables = transformableStorage.createReader(guards);
        movables = movableStorage.createReader(guards);
        patrols = patrolStorage.createReader(guards);
    }

    /**
     * Returns the patrolling objects.
     *
     * @return The query of the objects having a {@link Transformable}, a {@link Movable}, a {@link Patrol} and no
     *         excluded trait.
     */
    public Query getQuery()
    {
        return guards;
    }

    @Override
    public int getSlot()
    {
        return SLOT;
    }

    /**
     * Turns each guard at its bounds and sets its horizontal velocity.
     *
     * @param stepSeconds The constant step, in seconds, unused: the velocity does not depend on it.
     */
    @Override
    public void update(double stepSeconds)
    {
        final int count = guards.getCount();
        for (int i = 0; i < count; i++)
        {
            final Movable movable = movables.get(i);
            movable.setVelocity(patrols.get(i).walk(transformables.get(i).getX()), movable.getVelocityY());
        }
    }
}
