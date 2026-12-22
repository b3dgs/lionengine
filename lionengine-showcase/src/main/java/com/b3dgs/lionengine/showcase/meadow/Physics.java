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

import com.b3dgs.lionengine.composition.LevelObjects;
import com.b3dgs.lionengine.dynamics.DynamicsSystem;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.level.ValuesCheck;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The rigid bodies of one life: the dynamics of the world of {@link Actors}, attached to its collision, and the bodies
 * of the level, created from their definition files through {@link RigidBody#FACTORY} by the builder of the objects of
 * the level (REQ-DYN-005, ADR-0266, ADR-0390).
 *
 * <p>
 * The {@link DynamicsSystem} runs in its slot ({@value DynamicsSystem#SLOT}), after the movement and before the
 * collision, with the gravity of the game ({@link Tuning#GRAVITY}) and the solid tiles of the map; through
 * {@link DynamicsSystem#attach(CollisionSystem, TraitStorage, TraitStorage)} the bodies are solid objects, at their
 * bounding boxes, for the fox and the walking monsters, which push the light ones along X. The bodies of the level are
 * in the layer of the props and meet the fox, the monsters and each other; the props, whose mask leaves out their own
 * layer, do not meet them. A body under {@link Tuning#PIT_DEPTH}, fallen into a pit, is removed in the slot
 * {@value #SLOT}. Created with its world, for each life.
 * </p>
 *
 * @since 11.0.0
 */
public final class Physics
{
    /** Registry id of the rigid bodies in the definition files. */
    public static final String RIGID_BODY = "lionengine:rigid-body";
    /** Registry id of the positions, which the builder of the objects of the level places. */
    static final String TRANSFORMABLE = "lionengine:transformable";
    /** Slot of the removal of the bodies fallen into a pit, right after the dynamics. */
    static final int SLOT = DynamicsSystem.SLOT + 1;

    /**
     * Creates the dynamics of a world and attaches it to the collision of the world.
     *
     * @param world The world.
     * @param transformables The positions of the world.
     * @param collidables The contact boxes of the world.
     * @param movables The velocities of the world.
     * @param collision The collision of the world, created with the same storages.
     * @param tiles The solid tiles of the map.
     * @return The physics of the world.
     */
    static Physics attach(World world,
                          TraitStorage<Transformable> transformables,
                          TraitStorage<Collidable> collidables,
                          TraitStorage<Movable> movables,
                          CollisionSystem collision,
                          ShapeQuery tiles)
    {
        final Physics physics = new Physics(world, transformables, tiles);
        physics.dynamics.attach(collision, collidables, movables);
        world.addSystem(stepSeconds -> physics.removeFallen(), SLOT);
        return physics;
    }

    /**
     * Returns the check of the values of the objects of the level, for its reader (level-format.md decision 9): the
     * check of the builder of the objects, over the factories of the traits of the definition files of the bodies, in
     * a world of its own, and the object kinds of the level ({@link LevelKinds}); it creates nothing.
     *
     * @param resources The resources of the definition files.
     * @return The check.
     */
    public static ValuesCheck check(Resources resources)
    {
        final World world = new World();
        final TraitFactoryRegistry traits = createRegistry(world,
                                                           world.register(Transformable.TYPE),
                                                           world.register(RigidBody.TYPE));
        return LevelObjects.check(resources, traits, LevelKinds.create(LevelKinds.NOT_BUILT));
    }

    /**
     * Creates the factories of the traits of the definition files of the bodies, over a world.
     *
     * @param world The world.
     * @param transformables The positions of the world, which the builder of the objects of the level places.
     * @param bodies The rigid bodies of the world.
     * @return The registry of the world, with the position and the rigid body.
     */
    static TraitFactoryRegistry createRegistry(World world,
                                               TraitStorage<Transformable> transformables,
                                               TraitStorage<RigidBody> bodies)
    {
        final TraitFactoryRegistry registry = new TraitFactoryRegistry(world);
        registry.register(TRANSFORMABLE, transformables, Transformable.FACTORY);
        registry.register(RIGID_BODY, bodies, RigidBody.FACTORY);
        return registry;
    }

    /** The world. */
    private final World world;
    /** Positions. */
    private final TraitStorage<Transformable> transformables;
    /** The rigid bodies. */
    private final TraitStorage<RigidBody> bodies;
    /** The dynamics. */
    private final DynamicsSystem dynamics;
    /** The factories of the position and of the rigid bodies, for the definition files. */
    private final TraitFactoryRegistry registry;
    /** The IDs of all the objects of the level, in its order. */
    private long[] levelIds = new long[0];

    /**
     * Creates the dynamics, in its slot.
     *
     * @param world The world.
     * @param transformables The positions of the world.
     * @param tiles The solid tiles of the map.
     */
    private Physics(World world, TraitStorage<Transformable> transformables, ShapeQuery tiles)
    {
        this.world = world;
        this.transformables = transformables;
        bodies = world.register(RigidBody.TYPE);
        dynamics = new DynamicsSystem(world, transformables, bodies);
        dynamics.getSettings().setGravity(0.0, Tuning.GRAVITY);
        dynamics.setShapeQuery(tiles);
        world.addSystem(dynamics, DynamicsSystem.SLOT);
        registry = createRegistry(world, transformables, bodies);
    }

    /**
     * Keeps the IDs of the objects the builder created from the level, in place of those of the last build.
     *
     * @param ids The IDs of the monsters and the bodies, in the order of {@link Level#getObjects()}.
     */
    public void setLevelIds(long[] ids)
    {
        levelIds = ids.clone();
    }

    /**
     * Returns the IDs of the objects the builder created from the level, in its order.
     *
     * @return A copy of the IDs, the monsters and the bodies, in the order of {@link Level#getObjects()}.
     */
    public long[] getLevelIds()
    {
        return levelIds.clone();
    }

    /**
     * Removes the bodies fallen into a pit, at the flush of the step.
     */
    private void removeFallen()
    {
        final Query query = dynamics.getQuery();
        for (int i = 0; i < query.getCount(); i++)
        {
            final long id = query.getId(i);
            if (transformables.get(id).getY() < Tuning.PIT_DEPTH)
            {
                world.remove(id);
            }
        }
    }

    /**
     * Returns the rigid bodies.
     *
     * @return The storage.
     */
    public TraitStorage<RigidBody> getBodies()
    {
        return bodies;
    }

    /**
     * Returns the factories of the traits of the definition files of the bodies.
     *
     * @return The registry of the world, with the position and the rigid body.
     */
    public TraitFactoryRegistry getRegistry()
    {
        return registry;
    }

    /**
     * Returns the query of the rigid bodies, with their positions.
     *
     * @return The query.
     */
    public Query getQuery()
    {
        return dynamics.getQuery();
    }
}
