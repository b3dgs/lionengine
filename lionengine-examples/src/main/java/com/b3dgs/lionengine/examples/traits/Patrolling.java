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
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * The world of {@link PatrolExample}: two guards walk between their bounds with the game-defined {@link Patrol} trait
 * and {@link PatrolSystem}, on the floor of {@link Ground}, with the standard systems (REQ-STD-007, REQ-STD-008,
 * REQ-TRAIT-001, ADR-0034, ADR-0085).
 *
 * <p>
 * The game registers its own trait type, {@link Patrol#TYPE}, as it registers the standard ones, creates its system
 * with the storages the registrations returned, and adds it at its slot between the standard ones:
 * {@link TransformCaptureSystem} first, {@link PatrolSystem} at {@value PatrolSystem#SLOT}, {@link GravitySystem} at
 * {@value GravitySystem#SLOT}, {@link MovementSystem} at {@value MovementSystem#SLOT} and {@link CollisionSystem} at
 * {@value CollisionSystem#SLOT}, which keeps the guards on the floor. The walker starts on the floor, walking right
 * between {@value #WALKER_MIN_X} m and {@value #WALKER_MAX_X} m; the faller starts in the air, falls, lands and walks
 * between {@value #FALLER_MIN_X} m and {@value #FALLER_MAX_X} m. Meters, Y up, meters per second.
 * </p>
 *
 * @since 11.0.0
 */
public final class Patrolling
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** Guard box size, in meters. */
    public static final double SIZE = 0.5;
    /** Center Y of a guard standing on the floor, in meters. */
    public static final double STANDING_Y = Ground.FLOOR_TOP + SIZE / 2.0;
    /** Walker starting center X, in meters. */
    public static final double WALKER_X = 2.0;
    /** Walker left bound, in meters. */
    public static final double WALKER_MIN_X = 1.0;
    /** Walker right bound, in meters. */
    public static final double WALKER_MAX_X = 5.0;
    /** Walker speed, in meters per second. */
    public static final double WALKER_SPEED = 1.5;
    /** Faller starting center X, in meters. */
    public static final double FALLER_X = 3.0;
    /** Faller starting center Y, in meters. */
    public static final double FALLER_Y = 3.0;
    /** Faller left bound, in meters. */
    public static final double FALLER_MIN_X = 2.5;
    /** Faller right bound, in meters. */
    public static final double FALLER_MAX_X = 4.0;
    /** Faller speed, in meters per second. */
    public static final double FALLER_SPEED = 1.0;
    /** Gravity, in meters per second squared, negative pulls down. */
    public static final double ACCELERATION = -10.0;
    /** Terminal velocity, in meters per second. */
    public static final double TERMINAL_VELOCITY = 10.0;

    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The movables. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The gravities. */
    private final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
    /** The collidables. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The jumpables, for the grounded flag. */
    private final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
    /** The patrols, a game-defined trait type. */
    private final TraitStorage<Patrol> patrols = world.register(Patrol.TYPE);
    /** The walker. */
    private final long walker = world.create();
    /** The faller. */
    private final long faller = world.create();
    /** The patrol system. */
    private final PatrolSystem patrol;

    /**
     * Creates the world, the guards and the systems, and flushes.
     */
    public Patrolling()
    {
        guard(walker, WALKER_X, STANDING_Y);
        final Patrol walkerPatrol = patrols.add(walker);
        walkerPatrol.setBounds(WALKER_MIN_X, WALKER_MAX_X);
        walkerPatrol.setSpeed(WALKER_SPEED);
        guard(faller, FALLER_X, FALLER_Y);
        final Patrol fallerPatrol = patrols.add(faller);
        fallerPatrol.setBounds(FALLER_MIN_X, FALLER_MAX_X);
        fallerPatrol.setSpeed(FALLER_SPEED);
        patrol = new PatrolSystem(world, transformables, movables, patrols);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(patrol, PatrolSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        world.addSystem(new CollisionSystem(world, transformables, collidables, movables, jumpables, new Ground()),
                        CollisionSystem.SLOT);
        world.flush();
    }

    /**
     * Plays one step: capture, patrol, gravity, movement, collision with the floor, flush.
     */
    public void step()
    {
        world.update(STEP_SECONDS);
    }

    /**
     * Returns the patrol system.
     *
     * @return The patrol system.
     */
    public PatrolSystem getPatrolSystem()
    {
        return patrol;
    }

    /**
     * Returns the walker position.
     *
     * @return The walker transformable.
     */
    public Transformable getWalker()
    {
        return transformables.get(walker);
    }

    /**
     * Returns the walker patrol.
     *
     * @return The walker patrol, with its direction.
     */
    public Patrol getWalkerPatrol()
    {
        return patrols.get(walker);
    }

    /**
     * Returns the faller position.
     *
     * @return The faller transformable.
     */
    public Transformable getFaller()
    {
        return transformables.get(faller);
    }

    /**
     * Returns the faller velocity.
     *
     * @return The faller movable.
     */
    public Movable getFallerMovable()
    {
        return movables.get(faller);
    }

    /**
     * Tells whether the faller stands on the floor.
     *
     * @return {@code true} if the collision of the last step pushed it up.
     */
    public boolean isFallerGrounded()
    {
        return jumpables.get(faller).isGrounded();
    }

    /**
     * Adds the standard traits of a guard.
     *
     * @param id The guard.
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     */
    private void guard(long id, double x, double y)
    {
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        transformable.setSize(SIZE, SIZE);
        movables.add(id);
        final Gravity gravity = gravities.add(id);
        gravity.setAcceleration(ACCELERATION);
        gravity.setTerminalVelocity(TERMINAL_VELOCITY);
        collidables.add(id).setSize(SIZE, SIZE);
        jumpables.add(id);
    }
}
