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
package com.b3dgs.lionengine.android.verification;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Lifetime;
import com.b3dgs.lionengine.traits.LifetimeSystem;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.Projectile;
import com.b3dgs.lionengine.traits.ProjectileEnd;
import com.b3dgs.lionengine.traits.ProjectileSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world of the device tests of the projectiles: the standard systems, a {@code ProjectileSystem}, a wall of solid
 * shapes at {@link #WALL_X} and a recorder of the ends, as {@code ProjectileScene} of the JVM tests of
 * {@code lionengine-traits} (REQ-STD-025, ADR-0428).
 */
final class DeviceProjectileScene
{
    /** The step, in seconds. */
    static final double STEP = 1.0 / 60.0;
    /** The left side of the wall, in meters. */
    static final double WALL_X = 40.0;
    /** The size of a shot, in meters. */
    static final double SHOT_SIZE = 0.2;

    /** The layer of the shots. */
    private static final int SHOT_LAYER = 1;
    /** The layer of the targets. */
    private static final int TARGET_LAYER = 2;

    /** The world. */
    final World world = new World();
    /** The positions. */
    final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The velocities. */
    final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The gravities. */
    final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
    /** The lifetimes. */
    final TraitStorage<Lifetime> lifetimes = world.register(Lifetime.TYPE);
    /** The projectiles. */
    final TraitStorage<Projectile> projectiles = world.register(Projectile.TYPE);
    /** The system. */
    final ProjectileSystem system = new ProjectileSystem(world,
                                                         transformables,
                                                         movables,
                                                         gravities,
                                                         lifetimes,
                                                         projectiles);
    /** The ends recorded, one line each: {@code id end x y other effect}. */
    final List<String> ends = new ArrayList<>();
    /** The ends recorded, as kinds. */
    final List<ProjectileEnd> kinds = new ArrayList<>();

    /** The boxes. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The grounded flags. */
    private final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);

    /**
     * Creates the scene, its systems added, the system listening to the collision and the recorder to the system.
     */
    DeviceProjectileScene()
    {
        final CollisionSystem collision = new CollisionSystem(world,
                                                              transformables,
                                                              collidables,
                                                              movables,
                                                              jumpables,
                                                              DeviceGrid.boxes(new Box(WALL_X + 0.5, 10.0, 1.0, 40.0)));
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        world.addSystem(collision, CollisionSystem.SLOT);
        world.addSystem(system, ProjectileSystem.SLOT);
        world.addSystem(new LifetimeSystem(world, lifetimes), LifetimeSystem.SLOT);
        collision.addListener(system);
        collision.addTileContactListener(system);
        system.addListener((id, end, x, y, other, effect) ->
        {
            kinds.add(end);
            ends.add(id + " " + end + " " + x + " " + y + " " + other + " " + effect);
        });
    }

    /**
     * Creates a swept shot, alive after the flush.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param speed The speed, in meters per second.
     * @return The ID.
     */
    long shot(double x, double y, double speed)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        movables.add(id);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(SHOT_SIZE, SHOT_SIZE);
        collidable.setLayer(SHOT_LAYER);
        collidable.setMask(TARGET_LAYER);
        collidable.setSwept(true);
        projectiles.add(id).setSpeed(speed);
        world.flush();
        return id;
    }

    /**
     * Creates a still box target, alive after the flush.
     *
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param size The side, in meters.
     * @return The ID.
     */
    long target(double x, double y, double size)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(size, size);
        collidable.setLayer(TARGET_LAYER);
        collidable.setMask(SHOT_LAYER);
        world.flush();
        return id;
    }

    /**
     * Plays steps.
     *
     * @param steps The number of steps.
     */
    void step(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            world.update(STEP);
        }
    }
}
