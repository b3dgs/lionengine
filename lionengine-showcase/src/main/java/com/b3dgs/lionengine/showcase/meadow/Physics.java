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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.dynamics.DynamicsSystem;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The rigid bodies of one life: the dynamics of the world of {@link Actors}, attached to its collision, and the bodies
 * of the level, created from their definition files through {@link RigidBody#FACTORY} (REQ-DYN-005, ADR-0266).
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
 */
final class Physics
{
    /** Registry id of the rigid bodies in the definition files. */
    static final String RIGID_BODY = "lionengine:rigid-body";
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

    /** The world. */
    private final World world;
    /** Positions. */
    private final TraitStorage<Transformable> transformables;
    /** The rigid bodies. */
    private final TraitStorage<RigidBody> bodies;
    /** The dynamics. */
    private final DynamicsSystem dynamics;
    /** The factory of the rigid bodies, for the definition files. */
    private final TraitFactoryRegistry registry;
    /** The definitions read, by name. */
    private final Map<String, ObjectDefinition> definitions = new HashMap<>();
    /** The ids of the bodies created from the level, in its order. */
    private final List<Long> placedIds = new ArrayList<>();
    /** The names of the definitions of the bodies of {@link #placedIds}, in the same order. */
    private final List<String> placedNames = new ArrayList<>();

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
        registry = new TraitFactoryRegistry(world);
        registry.register(RIGID_BODY, bodies, RigidBody.FACTORY);
    }

    /**
     * Creates the rigid bodies of a level, at the next flush, each from its definition file, read once per world.
     *
     * @param level The level.
     */
    void add(Level level)
    {
        for (final Level.BodyPlacement place : level.getBodies())
        {
            final String name = place.definition();
            final ObjectDefinition definition = definitions.computeIfAbsent(name, key -> read(level, key));
            final long id = definition.create();
            final Transformable transformable = transformables.add(id);
            transformable.setPosition(place.x(), place.y());
            transformable.setPreviousPosition(place.x(), place.y());
            placedIds.add(id);
            placedNames.add(name);
        }
    }

    /**
     * Binds a definition file of the level to the world.
     *
     * @param level The level.
     * @param name The name of the definition.
     * @return The definition, bound to the registry of the world.
     */
    private ObjectDefinition read(Level level, String name)
    {
        return ObjectDefinition.read(level.getDefinition(name), registry);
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
    TraitStorage<RigidBody> getBodies()
    {
        return bodies;
    }

    /**
     * Returns the number of bodies created from the level, those fallen into a pit included.
     *
     * @return The number of bodies placed by {@link #add(Level)}.
     */
    int getPlacedCount()
    {
        return placedIds.size();
    }

    /**
     * Returns the id of a body created from the level.
     *
     * @param index The index, in {@code [0, getPlacedCount())}, in the order of the level.
     * @return The id of the body in the world.
     */
    long getPlacedId(int index)
    {
        return placedIds.get(index);
    }

    /**
     * Returns the key of the definition file a body of the level was created from.
     *
     * @param index The index, in {@code [0, getPlacedCount())}.
     * @return The key of its file, {@code levels/<name>.json}.
     */
    ResourceKey getPlacedFile(int index)
    {
        return Level.getDefinitionKey(placedNames.get(index));
    }

    /**
     * Returns the factories of the traits of the definition files of the bodies.
     *
     * @return The registry of the world, with the rigid body.
     */
    TraitFactoryRegistry getRegistry()
    {
        return registry;
    }

    /**
     * Returns the query of the rigid bodies, with their positions.
     *
     * @return The query.
     */
    Query getQuery()
    {
        return dynamics.getQuery();
    }
}
