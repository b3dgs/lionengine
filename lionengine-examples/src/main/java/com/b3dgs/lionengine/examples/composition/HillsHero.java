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

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.input.InputState;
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
 * The world of {@link PlatformGameExample}: the hero with its position, velocity, gravity, collision box and jump, and
 * the standard systems that move it and push it out of the solid tiles; the tile map is handed to the collision system
 * by the scene (ADR-0151).
 */
final class HillsHero
{
    /** Run speed, in meters per second. */
    static final double SPEED = 6.0;
    /** Jump impulse, in meters per second. */
    static final double JUMP_IMPULSE = 13.0;
    /** Gravity, in meters per second squared, Y up. */
    static final double GRAVITY = -30.0;
    /** Width of the collision box, in meters. */
    static final double WIDTH = 0.75;
    /** Height of the collision box, in meters. */
    static final double HEIGHT = 0.875;

    /** The world. */
    private final World world = new World();
    /** The positions. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The collision system, given the tile map by the scene. */
    private final CollisionSystem collision;
    /** The hero. */
    private final long hero;
    /** The velocities. */
    private final TraitStorage<Movable> movables;
    /** The jumps. */
    private final TraitStorage<Jumpable> jumpables;
    /** The control of the hero. */
    private final HillsControl control;
    /** {@code true} if the hero was grounded at the previous step. */
    private boolean wasGrounded;
    /** The jumps of the hero. */
    private int jumps;
    /** The landings of the hero. */
    private int landings;

    /**
     * Creates the world and the hero, its feet at a start point.
     *
     * @param input The input state of the player.
     * @param x The horizontal center of the hero at the start, in meters.
     * @param y The bottom of the hero at the start, in meters.
     */
    HillsHero(InputState input, double x, double y)
    {
        super();

        movables = world.register(Movable.TYPE);
        jumpables = world.register(Jumpable.TYPE);
        final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
        final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
        hero = world.create();
        final Transformable transformable = transformables.add(hero);
        transformable.setSize(WIDTH, HEIGHT);
        transformable.setPosition(x, y + HEIGHT / 2.0);
        transformable.setPreviousPosition(x, y + HEIGHT / 2.0);
        movables.add(hero);
        gravities.add(hero).setAcceleration(GRAVITY);
        collidables.add(hero).setSize(WIDTH, HEIGHT);
        jumpables.add(hero).setImpulse(JUMP_IMPULSE);
        control = new HillsControl(input, movables, jumpables, hero, SPEED);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(control, HillsControl.SLOT);
        world.addSystem(new JumpSystem(world, movables, jumpables), JumpSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        collision = new CollisionSystem(world, transformables, collidables, movables, jumpables, null);
        world.addSystem(collision, CollisionSystem.SLOT);
        world.flush();
    }

    /**
     * Counts the jumps and the landings of the step, after the world update.
     *
     * @return {@code true} if the hero took off at this step.
     */
    boolean react()
    {
        final boolean grounded = isGrounded();
        final boolean tookOff = wasGrounded && !grounded && movables.get(hero).getVelocityY() > 0.0;
        if (tookOff)
        {
            jumps++;
        }
        if (grounded && !wasGrounded)
        {
            landings++;
        }
        wasGrounded = grounded;
        return tookOff;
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
     * Returns the collision system.
     *
     * @return The collision system.
     */
    CollisionSystem getCollision()
    {
        return collision;
    }

    /**
     * Returns the positions of the world.
     *
     * @return The storage of the positions.
     */
    TraitStorage<Transformable> getTransformables()
    {
        return transformables;
    }

    /**
     * Returns the hero.
     *
     * @return The ID of the hero.
     */
    long getId()
    {
        return hero;
    }

    /**
     * Returns the position of the hero, read from its storage at each call (the instance is not kept).
     *
     * @return The position, its center in meters.
     */
    Transformable getTransformable()
    {
        return transformables.get(hero);
    }

    /**
     * Tells whether the hero stands on a floor.
     *
     * @return {@code true} if grounded.
     */
    boolean isGrounded()
    {
        return jumpables.get(hero).isGrounded();
    }

    /**
     * Returns the facing of the hero.
     *
     * @return {@code 1} facing right, {@code -1} facing left.
     */
    int getFacing()
    {
        return control.getFacing();
    }

    /**
     * Returns the jumps.
     *
     * @return The jumps since the start.
     */
    int getJumps()
    {
        return jumps;
    }

    /**
     * Returns the landings.
     *
     * @return The landings since the start.
     */
    int getLandings()
    {
        return landings;
    }
}
