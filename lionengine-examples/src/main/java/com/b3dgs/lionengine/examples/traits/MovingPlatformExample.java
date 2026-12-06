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

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionRole;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.SolidContactListener;
import com.b3dgs.lionengine.traits.TileSide;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * A lift, a moving plank and a door with the solid and platform objects of the standard {@code Collidable} trait and
 * {@code Collision} system (REQ-STD-016, ADR-0210).
 *
 * <p>
 * On a ground of tiles (a {@code ShapeQuery} of the example; a game gives its tile map), with gravity:
 * </p>
 * <ul>
 * <li>a lift, a {@link CollisionRole#SOLID} object, goes up and down between {@value #LIFT_LOW} and
 * {@value #LIFT_HIGH} m at {@value #LIFT_SPEED} m/s, turned back by a system of the example before the movement; a
 * rider standing on it is carried and stays grounded on its top at each step;</li>
 * <li>a moving plank, a {@link CollisionRole#PLATFORM} object, goes left and right at {@value #PLANK_SPEED} m/s; a
 * rider on it is carried, while a walker on the ground goes under it;</li>
 * <li>a door, a still {@link CollisionRole#SOLID} object on layer {@value #DOOR_LAYER}, stops a walker, while a ghost,
 * whose mask leaves out the layer of the door, walks through it.</li>
 * </ul>
 *
 * <p>
 * The contacts with the objects go to a {@link SolidContactListener}, the side of the mover that touches them. The
 * objects are moved by their own {@link Movable}; the collision never moves them. Headless; {@link #run(Log)} logs
 * where each one ends.
 * </p>
 *
 * @since 11.0.0
 */
public final class MovingPlatformExample
{
    /** The step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** The steps of {@link #run(Log)}: four seconds. */
    public static final int STEPS = 240;
    /** The gravity, in meters per second squared. */
    public static final double GRAVITY = -9.81;
    /** The size of a mover, in meters. */
    public static final double SIZE = 0.5;
    /** The lowest center of the lift, in meters. */
    public static final double LIFT_LOW = 1.0;
    /** The highest center of the lift, in meters. */
    public static final double LIFT_HIGH = 3.0;
    /** The speed of the lift, in meters per second. */
    public static final double LIFT_SPEED = 1.0;
    /** The speed of the plank, in meters per second. */
    public static final double PLANK_SPEED = 2.0;
    /** The leftmost center of the plank, in meters. */
    public static final double PLANK_LEFT = 4.0;
    /** The rightmost center of the plank, in meters. */
    public static final double PLANK_RIGHT = 8.0;
    /** The height of the plank, in meters. */
    public static final double PLANK_Y = 1.5;
    /** The left side of the door, in meters. */
    public static final double DOOR_LEFT = 12.0;
    /** The layer of the door. */
    public static final int DOOR_LAYER = 2;
    /** The walking speed, in meters per second. */
    public static final double WALK_SPEED = 3.0;

    /** The slot of the system turning the lift and the plank back, before the movement. */
    private static final int DRIVE_SLOT = 2500;
    /** The width of the lift, in meters. */
    private static final double LIFT_WIDTH = 1.5;
    /** The width of the plank, in meters. */
    private static final double PLANK_WIDTH = 2.0;
    /** The thickness of the lift and the plank, in meters. */
    private static final double THICKNESS = 0.25;
    /** The ground: its top at {@code y = 0}. */
    private static final Box GROUND = new Box(10.0, -0.5, 40.0, 1.0);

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
    /** The jumpables, whose grounded flags the collision writes. */
    private final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
    /** The lift. */
    private final long lift;
    /** The rider of the lift. */
    private final long liftRider;
    /** The plank. */
    private final long plank;
    /** The rider of the plank. */
    private final long plankRider;
    /** The door. */
    private final long door;
    /** The walker. */
    private final long walker;
    /** The ghost. */
    private final long ghost;
    /** The contacts of the lift rider with the lift. */
    private int liftContacts;
    /** The contacts of the walker with the door. */
    private int doorContacts;

    /**
     * Creates the objects and the systems.
     */
    public MovingPlatformExample()
    {
        lift = solid(0.0, LIFT_LOW, LIFT_WIDTH, CollisionRole.SOLID);
        movables.get(lift).setVelocity(0.0, LIFT_SPEED);
        liftRider = mover(0.0, LIFT_LOW + THICKNESS / 2.0 + SIZE / 2.0, 0.0);
        plank = solid(PLANK_LEFT, PLANK_Y, PLANK_WIDTH, CollisionRole.PLATFORM);
        movables.get(plank).setVelocity(PLANK_SPEED, 0.0);
        plankRider = mover(PLANK_LEFT, PLANK_Y + THICKNESS / 2.0 + SIZE / 2.0, 0.0);
        door = solid(DOOR_LEFT + THICKNESS / 2.0, 1.0, THICKNESS, CollisionRole.SOLID);
        final Collidable doorShape = collidables.get(door);
        doorShape.setSize(THICKNESS, 2.0);
        doorShape.setLayer(DOOR_LAYER);
        walker = mover(PLANK_LEFT, SIZE / 2.0, WALK_SPEED);
        ghost = mover(PLANK_LEFT - 1.0, SIZE / 2.0, WALK_SPEED);
        collidables.get(ghost).setMask(~DOOR_LAYER);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(stepSeconds -> drive(), DRIVE_SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        final CollisionSystem collision = new CollisionSystem(world,
                                                              transformables,
                                                              collidables,
                                                              movables,
                                                              jumpables,
                                                              MovingPlatformExample::queryGround);
        collision.addSolidContactListener(new SolidContactListener()
        {
            @Override
            public void onSolidContact(long object, long solid, TileSide side)
            {
                count(object, solid, side);
            }
        });
        world.addSystem(collision, CollisionSystem.SLOT);
    }

    /**
     * Runs the example: {@link #STEPS} steps, then logs where each object ends.
     *
     * @param log The log, at level {@link LogLevel#INFO} or finer to see the objects.
     * @return The example after the steps.
     */
    public static MovingPlatformExample run(Log log)
    {
        final MovingPlatformExample level = new MovingPlatformExample();
        for (int i = 0; i < STEPS; i++)
        {
            level.step();
        }
        log.log(LogLevel.INFO, "Lift at:", level.getY(level.getLift()));
        log.log(LogLevel.INFO, "Lift rider at:", level.getY(level.getLiftRider()));
        log.log(LogLevel.INFO, "Plank at:", level.getX(level.getPlank()));
        log.log(LogLevel.INFO, "Plank rider at:", level.getX(level.getPlankRider()));
        log.log(LogLevel.INFO, "Walker stopped at:", level.getX(level.getWalker()));
        log.log(LogLevel.INFO, "Ghost at:", level.getX(level.getGhost()));
        return level;
    }

    /**
     * Plays one step: capture, gravity, the lift and the plank turned back, movement, then the collision.
     */
    public void step()
    {
        world.update(STEP_SECONDS);
    }

    /**
     * Returns the lift.
     *
     * @return The object ID.
     */
    public long getLift()
    {
        return lift;
    }

    /**
     * Returns the rider of the lift.
     *
     * @return The object ID.
     */
    public long getLiftRider()
    {
        return liftRider;
    }

    /**
     * Returns the plank.
     *
     * @return The object ID.
     */
    public long getPlank()
    {
        return plank;
    }

    /**
     * Returns the rider of the plank.
     *
     * @return The object ID.
     */
    public long getPlankRider()
    {
        return plankRider;
    }

    /**
     * Returns the door.
     *
     * @return The object ID.
     */
    public long getDoor()
    {
        return door;
    }

    /**
     * Returns the walker, stopped by the door.
     *
     * @return The object ID.
     */
    public long getWalker()
    {
        return walker;
    }

    /**
     * Returns the ghost, walking through the door.
     *
     * @return The object ID.
     */
    public long getGhost()
    {
        return ghost;
    }

    /**
     * Returns the center X of an object.
     *
     * @param id The object.
     * @return The position, in meters.
     */
    public double getX(long id)
    {
        return transformables.get(id).getX();
    }

    /**
     * Returns the center Y of an object.
     *
     * @param id The object.
     * @return The position, in meters.
     */
    public double getY(long id)
    {
        return transformables.get(id).getY();
    }

    /**
     * Returns the bottom of the box of an object.
     *
     * @param id The object.
     * @return The bottom, in meters.
     */
    public double getBottom(long id)
    {
        return getY(id) - collidables.get(id).getHeight() / 2.0;
    }

    /**
     * Returns the top of the box of an object.
     *
     * @param id The object.
     * @return The top, in meters.
     */
    public double getTop(long id)
    {
        return getY(id) + collidables.get(id).getHeight() / 2.0;
    }

    /**
     * Tells whether a mover stands on something.
     *
     * @param id The mover.
     * @return {@code true} if the last step grounded it.
     */
    public boolean isGrounded(long id)
    {
        return jumpables.get(id).isGrounded();
    }

    /**
     * Returns the floor contacts of the lift rider with the lift.
     *
     * @return The contacts, one per step while it rides.
     */
    public int getLiftContacts()
    {
        return liftContacts;
    }

    /**
     * Returns the contacts of the walker with the door.
     *
     * @return The contacts of its right side.
     */
    public int getDoorContacts()
    {
        return doorContacts;
    }

    /**
     * Turns the lift and the plank back at the ends of their course.
     */
    private void drive()
    {
        final double liftY = getY(lift);
        final Movable liftMotion = movables.get(lift);
        if (liftY >= LIFT_HIGH && liftMotion.getVelocityY() > 0.0
            || liftY <= LIFT_LOW && liftMotion.getVelocityY() < 0.0)
        {
            liftMotion.setVelocity(0.0, -liftMotion.getVelocityY());
        }
        final double plankX = getX(plank);
        final Movable plankMotion = movables.get(plank);
        if (plankX >= PLANK_RIGHT && plankMotion.getVelocityX() > 0.0
            || plankX <= PLANK_LEFT && plankMotion.getVelocityX() < 0.0)
        {
            plankMotion.setVelocity(-plankMotion.getVelocityX(), 0.0);
        }
    }

    /**
     * Counts a contact of a mover with an object.
     *
     * @param object The mover.
     * @param solid The object.
     * @param side The side of the mover.
     */
    private void count(long object, long solid, TileSide side)
    {
        if (object == liftRider && solid == lift && side == TileSide.FLOOR)
        {
            liftContacts++;
        }
        else if (object == walker && solid == door && side == TileSide.RIGHT)
        {
            doorContacts++;
        }
    }

    /**
     * Creates a still solid or platform object, moved by its velocity, flushed.
     *
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     * @param width The width, in meters.
     * @param role The role.
     * @return The object ID.
     */
    private long solid(double x, double y, double width, CollisionRole role)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        movables.add(id);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(width, THICKNESS);
        collidable.setRole(role);
        world.flush();
        return id;
    }

    /**
     * Creates a mover of {@link #SIZE} pulled by gravity, flushed.
     *
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     * @param velocityX The walking velocity, in meters per second.
     * @return The object ID.
     */
    private long mover(double x, double y, double velocityX)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        movables.add(id).setVelocity(velocityX, 0.0);
        gravities.add(id).setAcceleration(GRAVITY);
        collidables.add(id).setSize(SIZE, SIZE);
        jumpables.add(id);
        world.flush();
        return id;
    }

    /**
     * The solid shapes of the example: the ground alone.
     *
     * @param area The queried area.
     * @param results The boxes receiving the shapes overlapping the area.
     * @return The number of shapes overlapping the area, {@code 0} or {@code 1}.
     */
    private static int queryGround(Box area, Box[] results)
    {
        int count = 0;
        if (GROUND.overlaps(area))
        {
            if (results.length > 0)
            {
                results[0].set(GROUND);
            }
            count = 1;
        }
        return count;
    }
}
