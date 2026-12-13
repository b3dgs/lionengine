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
package com.b3dgs.lionengine.examples.composition;

import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world of {@link LevelSceneExample}: the standard traits with the factories an object file of its levels may
 * name, and the standard systems that move the objects, pull them down and push them out of the solid tiles; the tile
 * map is handed to the collision system by the scene.
 */
final class LevelSceneWorld
{
    /** The world. */
    private final World world = new World();
    /** The positions. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The velocities. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The gravities. */
    private final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
    /** The collision boxes. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The trait factories of the object files. */
    private final TraitFactoryRegistry traits = new TraitFactoryRegistry(world);
    /** The collision system. */
    private final CollisionSystem collision;

    /**
     * Creates the world, its trait factories and its systems.
     */
    LevelSceneWorld()
    {
        super();

        final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
        traits.register("lionengine:transformable", transformables, Transformable.FACTORY);
        traits.register("lionengine:movable", movables, Movable.FACTORY);
        traits.register("lionengine:gravity", gravities, Gravity.FACTORY);
        traits.register("lionengine:collidable", collidables, Collidable.FACTORY);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        collision = new CollisionSystem(world, transformables, collidables, movables, jumpables, null);
        world.addSystem(collision, CollisionSystem.SLOT);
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
     * Returns the trait factories the object files of the levels are read with.
     *
     * @return The registry.
     */
    TraitFactoryRegistry getTraits()
    {
        return traits;
    }

    /**
     * Returns the positions.
     *
     * @return The storage of the positions.
     */
    TraitStorage<Transformable> getTransformables()
    {
        return transformables;
    }

    /**
     * Returns the velocities.
     *
     * @return The storage of the velocities.
     */
    TraitStorage<Movable> getMovables()
    {
        return movables;
    }

    /**
     * Returns the gravities.
     *
     * @return The storage of the gravities.
     */
    TraitStorage<Gravity> getGravities()
    {
        return gravities;
    }

    /**
     * Returns the collision boxes.
     *
     * @return The storage of the boxes.
     */
    TraitStorage<Collidable> getCollidables()
    {
        return collidables;
    }

    /**
     * Returns the collision system, to hand the tile map to.
     *
     * @return The collision system.
     */
    CollisionSystem getCollision()
    {
        return collision;
    }
}
