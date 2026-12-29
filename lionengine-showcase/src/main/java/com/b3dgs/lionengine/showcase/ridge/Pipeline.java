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
package com.b3dgs.lionengine.showcase.ridge;

import com.b3dgs.lionengine.dynamics.DynamicsSystem;
import com.b3dgs.lionengine.dynamics.RigidContactListener;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.LifetimeSystem;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.ProjectileListener;
import com.b3dgs.lionengine.traits.ProjectileSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;

/**
 * The systems of the engine a match runs, each at its slot, over the tiles of its map: the capture of the places, the
 * gravity (2000), the movement (3000), the rigid bodies (3500), the collision (4000), the ends of the shots (4500) and
 * the lifetimes (5000). The systems of the game take the slots given here.
 */
final class Pipeline
{
    /** Slot of what sets the velocities, before the gravity: the carts, then the wind. */
    static final int STEER_SLOT = 1500;
    /** Slot of what reads the moves before the collision stops them. */
    static final int TRACK_SLOT = 3900;
    /** Slot of what the carts do once stopped by the ground. */
    static final int GROUND_SLOT = 4200;
    /** Slot of what the shots do by themselves, before the ends of those that hit. */
    static final int SHOT_SLOT = 4300;

    /** The rigid bodies. */
    private final DynamicsSystem dynamics;
    /** The shots. */
    private final ProjectileSystem projectiles;

    /**
     * Adds the systems to a world.
     *
     * @param world The world, its traits registered.
     * @param map The tile map.
     */
    Pipeline(World world, TileMap map)
    {
        super();

        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(new GravitySystem(world));
        world.addSystem(new MovementSystem(world));
        dynamics = new DynamicsSystem(world);
        dynamics.getSettings().setGravity(0.0, Tuning.GRAVITY);
        dynamics.setTiles(map);
        world.addSystem(dynamics);
        final CollisionSystem collision = new CollisionSystem(world);
        collision.setTiles(map);
        world.addSystem(collision);
        projectiles = new ProjectileSystem(world);
        collision.addCollisionListener(projectiles);
        collision.addSolidContactListener(projectiles);
        collision.addTileContactListener(projectiles);
        world.addSystem(projectiles);
        world.addSystem(new LifetimeSystem(world));
    }

    /**
     * Tells a listener the contacts of the rigid bodies.
     *
     * @param listener The listener.
     */
    void addContactListener(RigidContactListener listener)
    {
        dynamics.addContactListener(listener);
    }

    /**
     * Tells a listener the ends of the shots.
     *
     * @param listener The listener.
     */
    void addProjectileListener(ProjectileListener listener)
    {
        projectiles.addProjectileListener(listener);
    }
}
