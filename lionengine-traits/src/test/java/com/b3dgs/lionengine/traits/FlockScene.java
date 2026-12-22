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
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;

/**
 * A room crossed by a flock for the flock tests: the flock steered by {@link FlockSystem} before
 * {@link MovementSystem}, the walls as solid shapes, the pillars as objects of {@link CollisionSystem}
 * (REQ-STD-020, REQ-STD-021, ADR-0262, ADR-0279).
 */
final class FlockScene
{
    /** The size of an object of the flock, in meters. */
    static final double SIZE = 0.5;
    /** The maximum speed of an object of the flock, in meters per second. */
    static final double SPEED = 2.0;
    /** The maximum acceleration of an object of the flock, in meters per second squared. */
    static final double ACCELERATION = 8.0;

    /** The objects a flock without its own grid holds. */
    private static final int CAPACITY = 1000;

    /** The world. */
    private final World world;
    /** The transformables. */
    private final TraitStorage<Transformable> transformables;
    /** The movables. */
    private final TraitStorage<Movable> movables;
    /** The steerers. */
    private final TraitStorage<Steerer> steerers;
    /** The collidables. */
    private final TraitStorage<Collidable> collidables;
    /** The flock. */
    private final Query flock;

    /**
     * Creates a grid of one cell, through which each object reads the whole flock.
     *
     * @param capacity The largest count of objects.
     * @return The grid.
     */
    static NeighbourGrid createWhole(int capacity)
    {
        return new NeighbourGrid(0.0, 0.0, 1.0, 1.0, 1.0, capacity);
    }

    /**
     * Creates the world, its storages and systems, each object reading the whole flock.
     *
     * @param world The world.
     * @param walls The walls.
     */
    FlockScene(World world, FlockWalls walls)
    {
        this(world, walls, createWhole(CAPACITY));
    }

    /**
     * Creates the world, its storages and systems.
     *
     * @param world The world.
     * @param walls The walls.
     * @param grid The neighbour grid the flock reads.
     */
    FlockScene(World world, FlockWalls walls, NeighbourGrid grid)
    {
        this.world = world;
        transformables = world.register(Transformable.TYPE);
        movables = world.register(Movable.TYPE);
        steerers = world.register(Steerer.TYPE);
        collidables = world.register(Collidable.TYPE);
        flock = world.createQuery(transformables, movables, steerers);
        final CollisionSystem collision = new CollisionSystem(world);
        final FlockSystem system = new FlockSystem(transformables.createReader(flock),
                                                   movables.createReader(flock),
                                                   steerers.createReader(flock),
                                                   walls,
                                                   collision,
                                                   grid);
        world.addSystem(system, FlockSystem.SLOT);
        world.addSystem(new MovementSystem(world));
        world.addSystem(collision);
    }

    /**
     * Adds an object of the flock, at rest, pending until the next flush.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @return The id of the object.
     */
    long add(double x, double y)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setSize(SIZE, SIZE);
        movables.add(id).setMaxSpeed(SPEED);
        steerers.add(id).setMaxAcceleration(ACCELERATION);
        return id;
    }

    /**
     * Adds a pillar, its collision shape a circle grown by {@link FlockSystem#CLEARANCE} in
     * {@link FlockSystem#PILLAR_LAYER}, pending until the next flush.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param radius The radius of the pillar, in meters.
     * @return The id of the pillar.
     */
    long addPillar(double x, double y, double radius)
    {
        final long id = world.create();
        transformables.add(id).setPosition(x, y);
        final Collidable collidable = collidables.add(id);
        collidable.setRadius(radius + FlockSystem.CLEARANCE);
        collidable.setLayer(FlockSystem.PILLAR_LAYER);
        return id;
    }

    /**
     * Adds objects of the flock on a grid, row by row, pending until the next flush.
     *
     * @param count The number of objects.
     * @param columns The number of columns.
     * @param x The horizontal position of the first object, in meters.
     * @param y The vertical position of the first object, in meters.
     * @param spacingX The horizontal spacing, in meters.
     * @param spacingY The vertical spacing, in meters.
     * @return The ids of the objects.
     */
    long[] addGrid(int count, int columns, double x, double y, double spacingX, double spacingY)
    {
        final long[] ids = new long[count];
        for (int i = 0; i < count; i++)
        {
            ids[i] = add(x + i % columns * spacingX, y + i / columns * spacingY);
        }
        return ids;
    }

    /**
     * Returns the world.
     *
     * @return The world.
     */
    World getWorld()
    {
        return world;
    }

    /**
     * Returns the flock.
     *
     * @return The query of the objects of the flock.
     */
    Query getFlock()
    {
        return flock;
    }

    /**
     * Returns the transformable of an object.
     *
     * @param id The id of the object, flushed.
     * @return The transformable.
     */
    Transformable getTransformable(long id)
    {
        return transformables.get(id);
    }

    /**
     * Returns the movable of an object.
     *
     * @param id The id of the object, flushed.
     * @return The movable.
     */
    Movable getMovable(long id)
    {
        return movables.get(id);
    }
}
