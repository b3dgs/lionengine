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
package com.b3dgs.lionengine.dynamics;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.ecs.WorldConfig;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A world with the dynamics system and helpers to add bodies, for the tests.
 */
final class Scene
{
    /** The world. */
    final World world;
    /** The transformables. */
    final TraitStorage<Transformable> transformables;
    /** The rigid bodies. */
    final TraitStorage<RigidBody> bodies;
    /** The system. */
    final DynamicsSystem system;

    /**
     * Creates the scene, with the default capacities.
     */
    Scene()
    {
        this(WorldConfig.DEFAULT);
    }

    /**
     * Creates the scene.
     *
     * @param config The configuration of the world.
     */
    Scene(WorldConfig config)
    {
        world = new World(config);
        transformables = world.register(Transformable.TYPE);
        bodies = world.register(RigidBody.TYPE);
        system = new DynamicsSystem(world, transformables, bodies);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(system, DynamicsSystem.SLOT);
    }

    /**
     * Adds a body with a box or a polygon.
     *
     * @param type The type.
     * @param x The center horizontal coordinate.
     * @param y The center vertical coordinate.
     * @param angle The angle, in degrees.
     * @param shape The shape.
     * @return The body ID.
     */
    long add(BodyType type, double x, double y, double angle, ConvexShape shape)
    {
        final long id = create(x, y);
        final RigidBody body = bodies.add(id);
        body.setShape(shape);
        body.setType(type);
        body.setAngle(angle);
        return id;
    }

    /**
     * Adds a body with a circle.
     *
     * @param type The type.
     * @param x The center horizontal coordinate.
     * @param y The center vertical coordinate.
     * @param radius The radius.
     * @return The body ID.
     */
    long addCircle(BodyType type, double x, double y, double radius)
    {
        final long id = create(x, y);
        final RigidBody body = bodies.add(id);
        body.setShape(new Circle(0.0, 0.0, radius));
        body.setType(type);
        return id;
    }

    /**
     * Adds a box body.
     *
     * @param type The type.
     * @param x The center horizontal coordinate.
     * @param y The center vertical coordinate.
     * @param halfWidth The half width.
     * @param halfHeight The half height.
     * @return The body ID.
     */
    long addBox(BodyType type, double x, double y, double halfWidth, double halfHeight)
    {
        return add(type, x, y, 0.0, new OrientedBox(0.0, 0.0, halfWidth, halfHeight, 0.0));
    }

    /**
     * Returns a body.
     *
     * @param id The ID.
     * @return The body.
     */
    RigidBody body(long id)
    {
        return bodies.get(id);
    }

    /**
     * Returns the position of a body.
     *
     * @param id The ID.
     * @return The transformable.
     */
    Transformable at(long id)
    {
        return transformables.get(id);
    }

    /**
     * Runs steps.
     *
     * @param steps The number of steps.
     * @param step The step, in seconds.
     */
    void run(int steps, double step)
    {
        for (int i = 0; i < steps; i++)
        {
            world.update(step);
        }
    }

    /**
     * Creates an object with a transformable.
     *
     * @param x The horizontal coordinate.
     * @param y The vertical coordinate.
     * @return The ID.
     */
    private long create(double x, double y)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        return id;
    }
}
