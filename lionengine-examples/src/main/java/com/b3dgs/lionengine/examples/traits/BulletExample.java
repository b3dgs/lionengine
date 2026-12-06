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
import com.b3dgs.lionengine.traits.CollisionListener;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TileSide;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Fast shots with swept objects of the standard {@code Collidable} trait and {@code Collision} system (REQ-STD-015,
 * ADR-0210).
 *
 * <p>
 * Two shots fly at {@value #SHOT_SPEED} m/s, {@code 10} m per step of 1/60 s, far more than half of their size or of
 * the wall: a swept one at {@code y = 1} and a plain one, not swept, at {@code y = 3}. Each crosses a round target, at
 * {@code x = 15} on its row, between two steps, then meets a wall of {@value #WALL_WIDTH} m at {@code x = 27}, one of
 * the solid shapes the collision pushes the moving objects out of (a {@code ShapeQuery} of the example; a game gives
 * its tile map). The swept shot is tested along its path: its target is hit (an enter, then an exit at the next step)
 * and it stops against the wall, its velocity zeroed, the contact reported. The plain shot is tested at its end
 * positions only: it misses its target and goes through the wall. Headless; {@link #run(Log)} logs what each shot did.
 * </p>
 *
 * @since 11.0.0
 */
public final class BulletExample
{
    /** The step, in seconds. */
    public static final double STEP_SECONDS = 1.0 / 60.0;
    /** The speed of the shots, in meters per second. */
    public static final double SHOT_SPEED = 600.0;
    /** The size of a shot, in meters. */
    public static final double SHOT_SIZE = 0.2;
    /** The radius of a target, in meters. */
    public static final double TARGET_RADIUS = 0.25;
    /** The X of the targets, in meters. */
    public static final double TARGET_X = 15.0;
    /** The left side of the wall, in meters. */
    public static final double WALL_LEFT = 27.0;
    /** The thickness of the wall, in meters. */
    public static final double WALL_WIDTH = 0.1;
    /** The row of the swept shot, in meters. */
    public static final double SWEPT_Y = 1.0;
    /** The row of the plain shot, in meters. */
    public static final double PLAIN_Y = 3.0;
    /** The steps of {@link #run(Log)}: a tenth of a second. */
    public static final int STEPS = 6;
    /** The layer of the shots. */
    public static final int SHOT_LAYER = 1;
    /** The layer of the targets. */
    public static final int TARGET_LAYER = 2;

    /** The wall. */
    private static final Box WALL = new Box(WALL_LEFT + WALL_WIDTH / 2.0, 2.0, WALL_WIDTH, 4.0);

    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The movables. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The collidables. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The jumpables, unused by the shots, needed by the push-out. */
    private final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
    /** The swept shot. */
    private final long swept;
    /** The plain shot. */
    private final long plain;
    /** The target of the swept shot. */
    private final long sweptTarget;
    /** The target of the plain shot. */
    private final long plainTarget;
    /** The enters of the swept shot. */
    private int sweptHits;
    /** The enters of the plain shot. */
    private int plainHits;
    /** The exits of the swept shot. */
    private int sweptExits;
    /** The wall contacts of the swept shot. */
    private int wallContacts;

    /**
     * Creates the shots, the targets and the systems.
     */
    public BulletExample()
    {
        swept = shot(SWEPT_Y, true);
        plain = shot(PLAIN_Y, false);
        sweptTarget = target(SWEPT_Y);
        plainTarget = target(PLAIN_Y);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        final CollisionSystem collision = new CollisionSystem(world,
                                                              transformables,
                                                              collidables,
                                                              movables,
                                                              jumpables,
                                                              BulletExample::queryWall);
        collision.addListener(new CollisionListener()
        {
            @Override
            public void onEnter(long objectA, long objectB)
            {
                count(objectA, objectB, true);
            }

            @Override
            public void onExit(long objectA, long objectB)
            {
                count(objectA, objectB, false);
            }
        });
        collision.addTileContactListener((object, side, shape) -> wall(object, side));
        world.addSystem(collision, CollisionSystem.SLOT);
        world.flush();
    }

    /**
     * Runs the example: {@link #STEPS} steps, then logs what each shot did.
     *
     * @param log The log, at level {@link LogLevel#INFO} or finer to see the shots.
     * @return The example after the steps.
     */
    public static BulletExample run(Log log)
    {
        final BulletExample range = new BulletExample();
        for (int i = 0; i < STEPS; i++)
        {
            range.step();
        }
        log.log(LogLevel.INFO, "Swept shot hits:", range.getSweptHits());
        log.log(LogLevel.INFO, "Swept shot stops at:", range.getSweptX());
        log.log(LogLevel.INFO, "Plain shot hits:", range.getPlainHits());
        log.log(LogLevel.INFO, "Plain shot ends at:", range.getPlainX());
        return range;
    }

    /**
     * Plays one step: capture, movement, then the collision with the wall and the targets.
     */
    public void step()
    {
        world.update(STEP_SECONDS);
    }

    /**
     * Returns the center X of the swept shot.
     *
     * @return The position, in meters.
     */
    public double getSweptX()
    {
        return transformables.get(swept).getX();
    }

    /**
     * Returns the horizontal velocity of the swept shot.
     *
     * @return The velocity, in meters per second, {@code 0} once stopped by the wall.
     */
    public double getSweptVelocity()
    {
        return movables.get(swept).getVelocityX();
    }

    /**
     * Returns the center X of the plain shot.
     *
     * @return The position, in meters.
     */
    public double getPlainX()
    {
        return transformables.get(plain).getX();
    }

    /**
     * Returns the times the swept shot started overlapping its target.
     *
     * @return The enters.
     */
    public int getSweptHits()
    {
        return sweptHits;
    }

    /**
     * Returns the times the swept shot stopped overlapping its target.
     *
     * @return The exits.
     */
    public int getSweptExits()
    {
        return sweptExits;
    }

    /**
     * Returns the times the plain shot started overlapping its target.
     *
     * @return The enters.
     */
    public int getPlainHits()
    {
        return plainHits;
    }

    /**
     * Returns the contacts of the swept shot with the wall.
     *
     * @return The contacts of its right side.
     */
    public int getWallContacts()
    {
        return wallContacts;
    }

    /**
     * Counts an enter or an exit of a shot with its target.
     *
     * @param objectA The lower object ID.
     * @param objectB The higher object ID.
     * @param enter {@code true} for an enter.
     */
    private void count(long objectA, long objectB, boolean enter)
    {
        if (objectA == swept && objectB == sweptTarget)
        {
            if (enter)
            {
                sweptHits++;
            }
            else
            {
                sweptExits++;
            }
        }
        else if (objectA == plain && objectB == plainTarget && enter)
        {
            plainHits++;
        }
    }

    /**
     * Counts a contact of the swept shot with the wall.
     *
     * @param object The object stopped.
     * @param side The side of the object.
     */
    private void wall(long object, TileSide side)
    {
        if (object == swept && side == TileSide.RIGHT)
        {
            wallContacts++;
        }
    }

    /**
     * Creates a shot at {@code x = 0}, flying right.
     *
     * @param y The row, in meters.
     * @param sweptShot {@code true} for a swept shot.
     * @return The object ID.
     */
    private long shot(double y, boolean sweptShot)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(0.0, y);
        transformable.setPreviousPosition(0.0, y);
        movables.add(id).setVelocity(SHOT_SPEED, 0.0);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(SHOT_SIZE, SHOT_SIZE);
        collidable.setLayer(SHOT_LAYER);
        collidable.setMask(TARGET_LAYER);
        collidable.setSwept(sweptShot);
        return id;
    }

    /**
     * Creates a still round target at {@link #TARGET_X}.
     *
     * @param y The row, in meters.
     * @return The object ID.
     */
    private long target(double y)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(TARGET_X, y);
        transformable.setPreviousPosition(TARGET_X, y);
        final Collidable collidable = collidables.add(id);
        collidable.setRadius(TARGET_RADIUS);
        collidable.setLayer(TARGET_LAYER);
        collidable.setMask(SHOT_LAYER);
        return id;
    }

    /**
     * The solid shapes of the example: the wall alone.
     *
     * @param area The queried area.
     * @param results The boxes receiving the shapes overlapping the area.
     * @return The number of shapes overlapping the area, {@code 0} or {@code 1}.
     */
    private static int queryWall(Box area, Box[] results)
    {
        int count = 0;
        if (WALL.overlaps(area))
        {
            if (results.length > 0)
            {
                results[0].set(WALL);
            }
            count = 1;
        }
        return count;
    }
}
