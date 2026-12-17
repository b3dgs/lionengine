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

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Lifetime;
import com.b3dgs.lionengine.traits.LifetimeSystem;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.Projectile;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world of {@link ProjectileExample}: its storages and the standard systems around the collision and the
 * projectiles, and the creation of its objects.
 */
final class ProjectileWorld
{
    /** The layer of the shots. */
    static final int SHOT_LAYER = 1;
    /** The layer of the targets. */
    static final int TARGET_LAYER = 2;
    /** The size of a shot, in meters. */
    static final double SHOT_SIZE = 0.2;

    /** The world. */
    final World world = new World();
    /** The positions. */
    final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The velocities. */
    final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The gravities. */
    final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
    /** The boxes. */
    final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The grounded flags, needed by the push-out. */
    final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
    /** The lifetimes. */
    final TraitStorage<Lifetime> lifetimes = world.register(Lifetime.TYPE);
    /** The projectiles. */
    final TraitStorage<Projectile> projectiles = world.register(Projectile.TYPE);

    /**
     * Creates the world with the capture, gravity, movement and lifetime systems.
     */
    ProjectileWorld()
    {
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        world.addSystem(new LifetimeSystem(world, lifetimes), LifetimeSystem.SLOT);
    }

    /**
     * Creates a swept shot, a mover of the collision that is not a trigger.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param speed The speed of the shot, in meters per second.
     * @param effect The id of its effect.
     * @return The ID, alive after the next flush.
     */
    long shot(double x, double y, double speed, String effect)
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
        final Projectile projectile = projectiles.add(id);
        projectile.setSpeed(speed);
        projectile.setEffect(effect);
        return id;
    }

    /**
     * Creates a still target.
     *
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param size The side of its box, in meters.
     * @return The ID, alive after the next flush.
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
        return id;
    }

    /**
     * Creates an effect: a point that lives a while.
     *
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param duration Its life, in seconds.
     * @return The ID, alive after the next flush.
     */
    long effect(double x, double y, double duration)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        lifetimes.add(id).setDuration(duration);
        return id;
    }
}
