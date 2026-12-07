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
package com.b3dgs.lionengine.examples.dynamics;

import com.b3dgs.lionengine.dynamics.DynamicsSystem;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.physics.ShapeQuery;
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
 * A character of the kinematic collision among rigid bodies: it lands on a leaning pillar that topples under it, then
 * walks off and pushes a crate until the crate meets a heavy one (REQ-DYN-005, ADR-0221, ADR-0257).
 *
 * <p>
 * The game adds both systems to one world: {@link TransformCaptureSystem} first, {@link GravitySystem},
 * {@link MovementSystem}, the {@link DynamicsSystem} at {@value DynamicsSystem#SLOT}, then the {@link CollisionSystem}
 * at {@value CollisionSystem#SLOT}, created with the tile storages; both meet the same ground of solid tiles of one
 * meter, its top at {@code y = 0}, from {@code x = -}{@value #GROUND_HALF_WIDTH} to {@value #GROUND_HALF_WIDTH}. Then
 * {@link DynamicsSystem#attach(CollisionSystem, TraitStorage, TraitStorage)} makes the rigid bodies solid objects for
 * the movers. The character is a mover: a {@link Collidable} of half a meter by one meter above its feet, a
 * {@link Movable}, a {@link Jumpable} and a {@link Gravity} of {@value #GRAVITY} m/s²; a crate is a {@link RigidBody}
 * only, never with a {@link Collidable} and a {@link Movable} too. Then:
 * </p>
 * <ul>
 * <li>a pillar of half a meter by two meters stands at {@code x = }{@value #PILLAR_X}, leaning by {@value #PILLAR_LEAN}
 * degrees to the right; the character falls on it from above, stands on it while it topples, and ends standing on it
 * lying on the ground;</li>
 * <li>once the game sets a walk speed ({@link #setWalkSpeed(double)}), the character walks right, steps down from the
 * pillar and walks into a crate of one meter and one kilogram at {@code x = }{@value #CRATE_X}: it pushes the crate
 * and keeps its speed;</li>
 * <li>the crate meets a crate of the same size and a density of {@value #HEAVY_DENSITY} kg/m² at
 * {@code x = }{@value #HEAVY_X}, too heavy for the push force of the dynamics: both crates stop, and the character is
 * stopped against the first one, its velocity set to {@code 0}.</li>
 * </ul>
 *
 * <p>
 * Each {@link #step()} sets the walk speed of the character and is one {@code World.update} with the constant step.
 * Everything is reused: no allocation per step. Headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class PushCratesExample
{
    /** The constant step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** The gravity of the character, in meters per second squared. */
    public static final double GRAVITY = -9.81;
    /** Horizontal coordinate of the foot of the pillar, in meters. */
    public static final double PILLAR_X = -6.0;
    /** Lean of the pillar, to the right, in degrees. */
    public static final double PILLAR_LEAN = 25.0;
    /** Horizontal coordinate of the crate, in meters. */
    public static final double CRATE_X = 0.0;
    /** Horizontal coordinate of the heavy crate, in meters. */
    public static final double HEAVY_X = 4.0;
    /** Density of the heavy crate, in kilograms per square meter. */
    public static final double HEAVY_DENSITY = 300.0;
    /** Half width of the ground, in meters. */
    public static final int GROUND_HALF_WIDTH = 16;
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Half width of the pillar, in meters. */
    private static final double PILLAR_HALF_WIDTH = 0.25;
    /** Half height of the pillar, in meters. */
    private static final double PILLAR_HALF_HEIGHT = 1.0;
    /** Height of the feet of the character at the start, in meters. */
    private static final double DROP_HEIGHT = 2.6;
    /** Horizontal offset of the character from the foot of the pillar at the start, in meters. */
    private static final double DROP_OFFSET = -0.1;

    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The rigid bodies. */
    private final TraitStorage<RigidBody> bodies = world.register(RigidBody.TYPE);
    /** The movables. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The jumpables. */
    private final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
    /** The character. */
    private final long hero;
    /** The pillar. */
    private final long pillar;
    /** The crate. */
    private final long crate;
    /** The heavy crate. */
    private final long heavy;
    /** The walk speed of the character, in meters per second. */
    private double walkSpeed;

    /**
     * Creates the world, the ground, the systems, the pillar, the crates and the character, and flushes.
     */
    public PushCratesExample()
    {
        super();
        final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
        final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
        final ShapeQuery ground = PushCratesExample::ground;
        final DynamicsSystem dynamics = new DynamicsSystem(world, transformables, bodies);
        dynamics.setShapeQuery(ground);
        final CollisionSystem collision = new CollisionSystem(world,
                                                              transformables,
                                                              collidables,
                                                              movables,
                                                              jumpables,
                                                              ground);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        world.addSystem(dynamics, DynamicsSystem.SLOT);
        world.addSystem(collision, CollisionSystem.SLOT);
        dynamics.attach(collision, collidables, movables);

        final double lean = Math.toRadians(PILLAR_LEAN);
        pillar = box(PILLAR_X,
                     PILLAR_HALF_HEIGHT * Math.cos(lean) + PILLAR_HALF_WIDTH * Math.sin(lean),
                     PILLAR_HALF_WIDTH,
                     PILLAR_HALF_HEIGHT);
        crate = box(CRATE_X, HALF, HALF, HALF);
        heavy = box(HEAVY_X, HALF, HALF, HALF);
        world.flush();
        bodies.get(pillar).setAngle(-PILLAR_LEAN);
        bodies.get(heavy).setDensity(HEAVY_DENSITY);

        hero = create(PILLAR_X + DROP_OFFSET, DROP_HEIGHT);
        final Collidable box = collidables.add(hero);
        box.setSize(HALF, 1.0);
        box.setOffset(0.0, HALF);
        movables.add(hero);
        jumpables.add(hero);
        gravities.add(hero).setAcceleration(GRAVITY);
        world.flush();
    }

    /**
     * Sets the walk speed of the character, applied from the next step.
     *
     * @param speed The speed, in meters per second, rightward positive, finite.
     */
    public void setWalkSpeed(double speed)
    {
        walkSpeed = speed;
    }

    /**
     * Plays one step: the walk speed of the character, then capture, gravity, movement, dynamics and collision.
     */
    public void step()
    {
        final Movable movable = movables.get(hero);
        movable.setVelocity(walkSpeed, movable.getVelocityY());
        world.update(STEP_SECONDS);
    }

    /**
     * Returns the position of the feet of the character.
     *
     * @return The position, reused by the world.
     */
    public Transformable getHero()
    {
        return transformables.get(hero);
    }

    /**
     * Returns the horizontal velocity of the character after the last step.
     *
     * @return The velocity, in meters per second: {@code 0} when stopped by a crate.
     */
    public double getHeroVelocityX()
    {
        return movables.get(hero).getVelocityX();
    }

    /**
     * Tells whether the character stands on something.
     *
     * @return {@code true} if it is grounded.
     */
    public boolean isHeroGrounded()
    {
        return jumpables.get(hero).isGrounded();
    }

    /**
     * Returns the angle of the pillar.
     *
     * @return The angle, in degrees, in {@code [0, 360)}: about {@code 270} once toppled to the right.
     */
    public double getPillarAngle()
    {
        return bodies.get(pillar).getAngle();
    }

    /**
     * Returns the top of the pillar.
     *
     * @return The highest coordinate of its box, in meters.
     */
    public double getPillarTop()
    {
        return bodies.get(pillar).getConvexShape().getMaxY();
    }

    /**
     * Returns the center of the crate.
     *
     * @return The position, reused by the world.
     */
    public Transformable getCrate()
    {
        return transformables.get(crate);
    }

    /**
     * Returns the center of the heavy crate.
     *
     * @return The position, reused by the world.
     */
    public Transformable getHeavyCrate()
    {
        return transformables.get(heavy);
    }

    /**
     * Creates an object with a position and a dynamic box.
     *
     * @param x The center horizontal coordinate, in meters.
     * @param y The center vertical coordinate, in meters.
     * @param halfWidth The half width, in meters.
     * @param halfHeight The half height, in meters.
     * @return The object ID, pending until the flush.
     */
    private long box(double x, double y, double halfWidth, double halfHeight)
    {
        final long id = create(x, y);
        bodies.add(id).setShape(new OrientedBox(0.0, 0.0, halfWidth, halfHeight, 0.0));
        return id;
    }

    /**
     * Creates an object with a position.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return The object ID, pending until the flush.
     */
    private long create(double x, double y)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        return id;
    }

    /**
     * Finds the ground tiles overlapping an area, edges excluded: the cells of one meter of the row under
     * {@code y = 0}.
     *
     * @param area The area.
     * @param results The boxes receiving the tiles.
     * @return The number of tiles overlapping the area.
     */
    private static int ground(Box area, Box[] results)
    {
        int count = 0;
        if (Box.overlaps(-1.0, 0.0, area.getMinY(), area.getMaxY()))
        {
            final int first = Math.max(-GROUND_HALF_WIDTH, (int) Math.floor(area.getMinX()));
            final int last = Math.min(GROUND_HALF_WIDTH - 1, (int) Math.floor(area.getMaxX()));
            for (int column = first; column <= last; column++)
            {
                count += tile(column, area, results, count);
            }
        }
        return count;
    }

    /**
     * Writes a ground tile into the results if it overlaps an area horizontally, edges excluded.
     *
     * @param column The column of the tile, its left edge in meters.
     * @param area The area.
     * @param results The boxes receiving the tiles.
     * @param count The tiles already found.
     * @return {@code 1} if the tile overlaps the area, {@code 0} otherwise.
     */
    private static int tile(int column, Box area, Box[] results, int count)
    {
        final boolean found = Box.overlaps(column, column + 1.0, area.getMinX(), area.getMaxX());
        if (found && count < results.length)
        {
            results[count].set(column + HALF, -HALF, 1.0, 1.0);
        }
        return found ? 1 : 0;
    }
}
