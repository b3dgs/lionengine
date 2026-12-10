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
package com.b3dgs.lionengine.examples.tutorial.platformer;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.JumpSystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world of the level: the objects of the entity component system, the storages of their traits and the standard
 * systems that move them.
 *
 * <p>
 * An object of the world is only an ID; what it is comes from its traits, each kept in the storage of its type: a
 * position and a size ({@link Transformable}), a velocity ({@link Movable}), a gravity ({@link Gravity}), a collision
 * box ({@link Collidable}) and a jump ({@link Jumpable}). The systems run in the order of their slots at each step: the
 * capture of the positions of the step before (for a smooth drawing between two steps), the jump, the gravity, the
 * movement, then the collision against the solid tiles of the map. The fox has every trait; a hedgehog has a position
 * and a velocity only, so gravity and collision leave it alone. The map is given to the collision system by the scene
 * when it enters ({@code WorldSceneBuilder.tileMap}).
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelWorld
{
    /** The world. */
    private final World world = new World();
    /** The positions and sizes. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The velocities. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The gravities. */
    private final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
    /** The collision boxes. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The jumps. */
    private final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
    /** The collision system, given the tile map by the scene. */
    private final CollisionSystem collision;

    // #region world-systems
    /**
     * Creates the world, its storages and its standard systems, each at its own slot.
     */
    public LevelWorld()
    {
        super();

        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new JumpSystem(world, movables, jumpables), JumpSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        collision = new CollisionSystem(world, transformables, collidables, movables, jumpables, null);
        world.addSystem(collision, CollisionSystem.SLOT);
    }
    // #endregion world-systems

    /**
     * Returns the world.
     *
     * @return The world.
     */
    public World getWorld()
    {
        return world;
    }

    /**
     * Returns the collision system, for the scene.
     *
     * @return The collision system.
     */
    public CollisionSystem getCollision()
    {
        return collision;
    }

    /**
     * Returns the storage of the positions.
     *
     * @return The positions and sizes, the center of each object in meters.
     */
    public TraitStorage<Transformable> getTransformables()
    {
        return transformables;
    }

    /**
     * Returns the storage of the velocities.
     *
     * @return The velocities.
     */
    public TraitStorage<Movable> getMovables()
    {
        return movables;
    }

    /**
     * Returns the storage of the gravities.
     *
     * @return The gravities.
     */
    public TraitStorage<Gravity> getGravities()
    {
        return gravities;
    }

    /**
     * Returns the storage of the collision boxes.
     *
     * @return The collision boxes.
     */
    public TraitStorage<Collidable> getCollidables()
    {
        return collidables;
    }

    /**
     * Returns the storage of the jumps.
     *
     * @return The jumps.
     */
    public TraitStorage<Jumpable> getJumpables()
    {
        return jumpables;
    }
}
