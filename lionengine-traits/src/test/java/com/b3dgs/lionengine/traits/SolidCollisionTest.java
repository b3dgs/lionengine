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
package com.b3dgs.lionengine.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.ShapeQuery;

/**
 * Tests of the solid and platform objects of {@link CollisionSystem}: riders carried at every step duration, a lift
 * lifting and lowering a grounded rider, movers pushed by a moving wall and lifted by a rising platform, a mover crushed
 * between a lift and a ceiling, movers stopped by solid objects on every side, the one-way platform objects, the layers
 * and masks, the triggers, a swept shot stopped by a thin solid object, and positions and contacts that depend on the
 * IDs only (REQ-STD-016, REQ-DET-001, ADR-0132, ADR-0210).
 */
final class SolidCollisionTest
{
    /** Gravity, in meters per second squared. */
    private static final double GRAVITY = -9.81;
    /** The step of the single-rate tests, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Size of the mover boxes, in meters. */
    private static final double SIZE = 0.5;
    /** Half of {@link #SIZE}. */
    private static final double HALF = SIZE / 2.0;
    /** Tolerance of the positions, in meters. */
    private static final double TOLERANCE = 1e-9;
    /** The layer of the doors. */
    private static final int DOOR_LAYER = 2;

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
    /** The jumpables. */
    private final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
    /** The solid contacts and crushes reported, as {@code "step object solid side"} or {@code "step object solid"}. */
    private final List<String> events = new ArrayList<>();
    /** The tile contacts reported, as {@code "step object side"}. */
    private final List<String> tileContacts = new ArrayList<>();
    /** The steps run. */
    private int steps;

    /**
     * Creates the test.
     */
    SolidCollisionTest()
    {
        super();
    }

    /**
     * Adds the standard pipeline: capture, gravity, movement and collision, the contacts recorded.
     *
     * @param tiles The solid shapes, {@code null} for none.
     * @return The collision system.
     */
    private CollisionSystem pipeline(ShapeQuery tiles)
    {
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        final CollisionSystem collision = new CollisionSystem(world,
                                                              transformables,
                                                              collidables,
                                                              movables,
                                                              jumpables,
                                                              tiles);
        collision.addSolidContactListener(new SolidContactListener()
        {
            @Override
            public void onSolidContact(long object, long solid, TileSide side)
            {
                events.add(steps + " " + object + " " + solid + " " + side);
            }

            @Override
            public void onCrushed(long object, long solid)
            {
                events.add(steps + " " + object + " " + solid);
            }
        });
        collision.addTileContactListener((object, side, shape) -> tileContacts.add(steps + " " + object + " " + side));
        world.addSystem(collision, CollisionSystem.SLOT);
        return collision;
    }

    /**
     * Creates a mover of {@link #SIZE}, flushed.
     *
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     * @param gravity {@code true} to pull it down.
     * @return The object.
     */
    private long mover(double x, double y, double velocityX, double velocityY, boolean gravity)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        movables.add(id).setVelocity(velocityX, velocityY);
        collidables.add(id).setSize(SIZE, SIZE);
        jumpables.add(id);
        if (gravity)
        {
            gravities.add(id).setAcceleration(GRAVITY);
        }
        world.flush();
        return id;
    }

    /**
     * Creates a solid or platform object moved by its velocity, flushed.
     *
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     * @param width The width, in meters.
     * @param height The height, in meters.
     * @param role The role.
     * @param velocityY The vertical velocity, in meters per second; the horizontal one is set after.
     * @return The object.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private long solid(double x, double y, double width, double height, CollisionRole role, double velocityY)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        movables.add(id).setVelocity(0.0, velocityY);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(width, height);
        collidable.setRole(role);
        world.flush();
        return id;
    }

    /**
     * Runs steps.
     *
     * @param count The steps.
     * @param stepSeconds The step, in seconds.
     */
    private void run(int count, double stepSeconds)
    {
        for (int i = 0; i < count; i++)
        {
            steps++;
            world.update(stepSeconds);
        }
    }

    /**
     * Returns the bottom of the box of an object.
     *
     * @param id The object.
     * @return The bottom, in meters.
     */
    private double bottom(long id)
    {
        return transformables.get(id).getY() + collidables.get(id).getOffsetY() - collidables.get(id).getHeight() / 2.0;
    }

    /**
     * Returns the top of the box of an object.
     *
     * @param id The object.
     * @return The top, in meters.
     */
    private double top(long id)
    {
        return transformables.get(id).getY() + collidables.get(id).getOffsetY() + collidables.get(id).getHeight() / 2.0;
    }

    /**
     * A rider standing on a moving plank is carried with it, grounded at each step, and ends at the same place at
     * steps of 1/30, 1/60 and 1/120 s, for a platform and a solid plank.
     *
     * @param role The role of the plank.
     * @param updatesPerSecond The step rate.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "PLATFORM, 30", "PLATFORM, 60", "PLATFORM, 120", "SOLID, 30", "SOLID, 60", "SOLID, 120"
    })
    void testRiderCarried(CollisionRole role, int updatesPerSecond)
    {
        pipeline(null);
        final long plank = solid(0.0, 0.25, 2.0, 0.5, role, 0.0);
        movables.get(plank).setVelocity(2.0, 0.0);
        final long rider = mover(0.0, 0.5 + HALF, 0.0, 0.0, true);

        for (int i = 0; i < updatesPerSecond; i++)
        {
            run(1, 1.0 / updatesPerSecond);

            assertTrue(jumpables.get(rider).isGrounded(), "Step " + i);
            assertEquals(0.5, bottom(rider), 0.0);
        }

        assertEquals(2.0, transformables.get(rider).getX(), TOLERANCE);
        assertEquals(transformables.get(plank).getX(), transformables.get(rider).getX(), TOLERANCE);
        assertEquals(0.0, movables.get(rider).getVelocityX());
        assertEquals(0.0, movables.get(rider).getVelocityY());
        assertEquals(2.0, movables.get(plank).getVelocityX());
        assertEquals(updatesPerSecond, events.size());
        assertEquals(steps + " " + rider + " " + plank + " FLOOR", events.get(events.size() - 1));
    }

    /**
     * A lift going up then down carries its rider, grounded on its top at each step, for a solid and a platform lift.
     *
     * @param role The role of the lift.
     */
    @ParameterizedTest
    @EnumSource(value = CollisionRole.class, names =
    {
        "SOLID", "PLATFORM"
    })
    void testLiftUpAndDown(CollisionRole role)
    {
        pipeline(null);
        final long lift = solid(0.0, 0.25, 1.0, 0.5, role, 1.0);
        final long rider = mover(0.0, 0.5 + HALF, 0.0, 0.0, true);

        for (int i = 0; i < 120; i++)
        {
            if (i == 60)
            {
                movables.get(lift).setVelocity(0.0, -1.0);
            }
            run(1, STEP);

            assertTrue(jumpables.get(rider).isGrounded(), "Step " + i);
            assertEquals(top(lift), bottom(rider), TOLERANCE, "Step " + i);
            assertTrue(bottom(rider) >= top(lift), "Step " + i);
        }

        assertEquals(0.25, transformables.get(lift).getY(), TOLERANCE);
        assertEquals(0.75, transformables.get(rider).getY(), TOLERANCE);
    }

    /**
     * A wall moving toward a resting mover pushes it, its side against the wall, its velocity unchanged, one contact
     * per step on the side the wall touches, in both directions.
     *
     * @param direction The direction of the wall, {@code 1} right, {@code -1} left.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        1, -1
    })
    void testPushedByWall(int direction)
    {
        pipeline(null);
        final long wall = solid(0.0, 1.0, 1.0, 2.0, CollisionRole.SOLID, 0.0);
        movables.get(wall).setVelocity(3.0 * direction, 0.0);
        final long mover = mover(direction, 1.0, 0.0, 0.0, false);

        run(20, STEP);

        final double wallSide = transformables.get(wall).getX() + direction * 0.5;
        final double moverSide = transformables.get(mover).getX() - direction * HALF;
        assertEquals(wallSide, moverSide, TOLERANCE);
        assertTrue(direction * (moverSide - wallSide) >= 0.0);
        assertEquals(0.0, movables.get(mover).getVelocityX());
        assertEquals(1.0, transformables.get(mover).getY());
        final String side = direction > 0 ? "LEFT" : "RIGHT";
        assertEquals(15, events.size());
        assertEquals("6 " + mover + " " + wall + " " + side, events.get(0));
        assertEquals("20 " + mover + " " + wall + " " + side, events.get(14));
    }

    /**
     * A mover walking faster than a wall moving away from it is stopped by the wall at its end position, not pushed
     * through it, its velocity into it zeroed, then left behind.
     */
    @Test
    void testStoppedByWallMovingAway()
    {
        pipeline(null);
        final long wall = solid(2.0, 1.0, 1.0, 2.0, CollisionRole.SOLID, 0.0);
        movables.get(wall).setVelocity(1.0, 0.0);
        final long mover = mover(1.0, 1.0, 6.0, 0.0, false);

        run(10, STEP);

        assertEquals(1, events.size(), events::toString);
        assertTrue(events.get(0).endsWith(" " + mover + " " + wall + " RIGHT"));
        assertEquals(0.0, movables.get(mover).getVelocityX());
        assertTrue(transformables.get(mover).getX() + HALF < transformables.get(wall).getX() - 0.5);
    }

    /**
     * A platform rising under a falling mover lifts it: grounded on the platform top, the floor contact reported.
     */
    @Test
    void testLiftedByRisingPlatform()
    {
        pipeline(null);
        final long platform = solid(0.0, 0.25, 2.0, 0.5, CollisionRole.PLATFORM, 3.0);
        final long mover = mover(0.0, 0.5 + HALF + 0.01, 0.0, 0.0, true);

        run(1, STEP);

        assertTrue(jumpables.get(mover).isGrounded());
        assertEquals(top(platform), bottom(mover), TOLERANCE);
        assertEquals(List.of("1 " + mover + " " + platform + " FLOOR"), events);
    }

    /**
     * A mover standing across two platforms side by side, the one of the lower ID sinking and the other still, lands on
     * the still one, whose top stays over its bottom: it walks onto it instead of falling through it, the platform
     * found from the bottom of the mover before the carry (regression: the carried bottom hid the still platform).
     */
    @Test
    void testRiderOfSinkingPlatformKeepsStillPlatform()
    {
        pipeline(null);
        final long sinking = solid(0.0, 0.25, 1.0, 0.5, CollisionRole.PLATFORM, -0.25);
        final long still = solid(1.0, 0.25, 1.0, 0.5, CollisionRole.PLATFORM, 0.0);
        final long mover = mover(0.5, 0.5 + HALF, 1.0, 0.0, true);

        run(60, STEP);

        assertTrue(top(sinking) < top(still));
        assertTrue(transformables.get(mover).getX() > 1.0 + HALF);
        assertTrue(jumpables.get(mover).isGrounded());
        assertEquals(top(still), bottom(mover), TOLERANCE);
    }

    /**
     * A solid moving down onto a mover pushes it down, its top under the solid, the ceiling contact reported; a
     * platform moving down pushes nothing.
     *
     * @param role The role of the object moving down.
     */
    @ParameterizedTest
    @EnumSource(value = CollisionRole.class, names =
    {
        "SOLID", "PLATFORM"
    })
    void testPushedDown(CollisionRole role)
    {
        pipeline(null);
        final long block = solid(0.0, 1.0 + 0.25 + 0.01, 2.0, 0.5, role, -3.0);
        final long mover = mover(0.0, 0.75, 0.0, 0.0, false);

        run(1, STEP);

        if (role == CollisionRole.SOLID)
        {
            assertEquals(bottom(block), top(mover), TOLERANCE);
            assertEquals(List.of("1 " + mover + " " + block + " CEILING"), events);
        }
        else
        {
            assertEquals(0.75, transformables.get(mover).getY());
            assertTrue(events.isEmpty());
        }
    }

    /**
     * A rider of a lift rising into a ceiling of tiles is crushed: reported once per step while it lasts, with the
     * lift, and left in place; a mover on a floor under a lowering solid is crushed too.
     */
    @Test
    void testCrushed()
    {
        pipeline(new TileGrid(4, 8).fill(0, 0, 4, 1).fill(0, 6, 4, 1));
        final long lift = solid(1.0, 4.75, 1.0, 0.5, CollisionRole.SOLID, 1.0);
        final long rider = mover(1.0, 5.0 + HALF, 0.0, 0.0, true);
        final long press = solid(3.0, 2.0 + 0.25, 1.0, 0.5, CollisionRole.SOLID, -1.0);
        final long pressed = mover(3.0, 1.0 + HALF, 0.0, 0.0, true);

        run(60, STEP);

        int first = 0;
        int count = 0;
        for (final String event : events)
        {
            final String[] fields = event.split(" ");
            if (fields.length == 3 && fields[1].equals(String.valueOf(rider)))
            {
                assertEquals(String.valueOf(lift), fields[2]);
                first = first == 0 ? Integer.parseInt(fields[0]) : first;
                count++;
            }
        }
        assertTrue(first >= 30 && first <= 31, "First crush: " + first);
        assertEquals(60 - first + 1, count);
        assertTrue(top(rider) > 6.0);
        assertTrue(events.contains("60 " + pressed + " " + press));
        assertTrue(bottom(pressed) >= 1.0);
    }

    /**
     * A mover lands on a solid object, walks into the side of another one and jumps into the bottom of a third one:
     * stopped each time, its velocity into the object zeroed, each contact reported with the object.
     */
    @Test
    void testStoppedBySolids()
    {
        pipeline(null);
        final long ground = solid(0.0, -0.5, 10.0, 1.0, CollisionRole.SOLID, 0.0);
        final long block = solid(2.0, 0.5, 1.0, 1.0, CollisionRole.SOLID, 0.0);
        final long roof = solid(-2.0, 2.5, 2.0, 1.0, CollisionRole.SOLID, 0.0);
        final long walker = mover(0.0, 1.0, 2.0, 0.0, true);
        final long jumper = mover(-2.0, HALF, 0.0, 8.0, true);

        run(60, STEP);

        assertTrue(jumpables.get(walker).isGrounded());
        assertEquals(HALF, transformables.get(walker).getY(), 0.0);
        assertEquals(1.5 - HALF, transformables.get(walker).getX(), 0.0);
        assertEquals(0.0, movables.get(walker).getVelocityX());
        assertTrue(events.stream().anyMatch(e -> e.endsWith(jumper + " " + roof + " CEILING")), events::toString);
        assertTrue(events.stream().anyMatch(e -> e.endsWith(walker + " " + ground + " FLOOR")));
        assertTrue(events.stream().anyMatch(e -> e.endsWith(walker + " " + block + " RIGHT")));
        assertTrue(jumpables.get(jumper).isGrounded());
        assertEquals(HALF, transformables.get(jumper).getY(), 0.0);
    }

    /**
     * A platform object lets a mover jump through it from below and walk through it from the side, then holds it when
     * it falls onto its top.
     */
    @Test
    void testOneWayPlatform()
    {
        pipeline(null);
        final long platform = solid(0.0, 2.0, 2.0, 0.2, CollisionRole.PLATFORM, 0.0);
        final long jumper = mover(0.0, 1.0, 0.0, 7.0, true);
        final long walker = mover(-2.0, 2.0, 3.0, 0.0, false);

        run(120, STEP);

        assertTrue(jumpables.get(jumper).isGrounded());
        assertEquals(2.1, bottom(jumper), 0.0);
        assertTrue(transformables.get(walker).getX() > 2.0);
        assertTrue(events.stream().allMatch(e -> e.endsWith(jumper + " " + platform + " FLOOR")), events::toString);
        assertFalse(events.isEmpty());
    }

    /**
     * A ghost whose mask leaves out the layer of a door walks through it; a walker is stopped by it; a trigger mover
     * crosses it, and a trigger of role solid blocks nothing.
     */
    @Test
    void testLayersAndTriggers()
    {
        pipeline(null);
        final long door = solid(2.0, 1.0, 0.5, 2.0, CollisionRole.SOLID, 0.0);
        collidables.get(door).setLayer(DOOR_LAYER);
        final long field = solid(2.0, 4.0, 0.5, 2.0, CollisionRole.SOLID, 0.0);
        collidables.get(field).setTrigger(true);
        final long walker = mover(0.0, 1.0, 2.0, 0.0, false);
        final long ghost = mover(0.0, 0.5, 2.0, 0.0, false);
        collidables.get(ghost).setMask(~DOOR_LAYER);
        final long spark = mover(0.0, 1.5, 2.0, 0.0, false);
        collidables.get(spark).setTrigger(true);
        final long runner = mover(0.0, 4.0, 2.0, 0.0, false);

        run(120, STEP);

        assertEquals(1.75 - HALF, transformables.get(walker).getX(), 0.0);
        assertEquals(0.0, movables.get(walker).getVelocityX());
        assertEquals(4.0, transformables.get(ghost).getX(), TOLERANCE);
        assertEquals(4.0, transformables.get(spark).getX(), TOLERANCE);
        assertEquals(4.0, transformables.get(runner).getX(), TOLERANCE);
        assertTrue(events.stream().allMatch(e -> e.endsWith(walker + " " + door + " RIGHT")), events::toString);
    }

    /**
     * A swept shot at 600 m/s is stopped by a solid object 0.1 m thick, the contact reported with it; a shot that is not
     * swept goes through it.
     */
    @Test
    void testSweptShot()
    {
        pipeline(null);
        final long wall = solid(27.05, 5.0, 0.1, 10.0, CollisionRole.SOLID, 0.0);
        final long shot = mover(0.0, 2.0, 600.0, 0.0, false);
        collidables.get(shot).setSize(0.2, 0.2);
        collidables.get(shot).setSwept(true);
        final long plain = mover(0.0, 4.0, 600.0, 0.0, false);
        collidables.get(plain).setSize(0.2, 0.2);

        run(4, STEP);

        assertEquals(26.9, transformables.get(shot).getX(), TOLERANCE);
        assertEquals(0.0, movables.get(shot).getVelocityX());
        assertEquals(List.of("3 " + shot + " " + wall + " RIGHT"), events);
        assertEquals(40.0, transformables.get(plain).getX(), TOLERANCE);
    }

    /**
     * The positions and the contacts depend on the IDs only: the same scene stepped with the objects of the queries in
     * another order gives the same results, and created in the reverse order the same positions.
     */
    @Test
    void testDeterminism()
    {
        final SolidCollisionTest reference = new SolidCollisionTest();
        final List<Double> expected = reference.scene(false, false);
        final SolidCollisionTest shuffled = new SolidCollisionTest();
        final List<Double> actual = shuffled.scene(false, true);
        final SolidCollisionTest reversed = new SolidCollisionTest();

        assertEquals(expected, actual);
        assertEquals(reference.events, shuffled.events);
        assertEquals(reference.tileContacts, shuffled.tileContacts);
        assertEquals(expected, reversed.scene(true, false));
        assertFalse(reference.events.isEmpty());
    }

    /**
     * Runs a scene of a carried rider, a pushed mover, a lifted mover and a blocked walker on a floor of tiles.
     *
     * @param reverse {@code true} to create the objects in the reverse order.
     * @param shuffle {@code true} to reorder the queries without changing the IDs.
     * @return The final positions, in the order of the scene.
     */
    private List<Double> scene(boolean reverse, boolean shuffle)
    {
        pipeline(new TileGrid(16, 4).fill(0, 0, 16, 1));
        final double[][] objects =
        {
            // x, y, width, height, role (-1 mover), velocity x, velocity y
            {2.0, 1.25, 2.0, 0.5, 2, 1.0, 0.0}, {2.0, 1.5 + HALF, SIZE, SIZE, -1, 0.0, 0.0},
            {6.0, 2.0, 1.0, 2.0, 1, 2.0, 0.0}, {7.0, 1.0 + HALF, SIZE, SIZE, -1, 0.0, 0.0},
            {10.0, 1.25, 2.0, 0.5, 2, 0.0, 1.0}, {10.0, 1.6 + HALF, SIZE, SIZE, -1, 0.5, 0.0},
            {13.0, 2.0, 0.5, 2.0, 1, 0.0, 0.0}, {12.0, 1.0 + HALF, SIZE, SIZE, -1, 2.0, 0.0}
        };
        final long[] ids = new long[objects.length];
        for (int k = 0; k < objects.length; k++)
        {
            final int i = reverse ? objects.length - 1 - k : k;
            final double[] o = objects[i];
            if (o[4] < 0.0)
            {
                ids[i] = mover(o[0], o[1], o[5], o[6], true);
            }
            else
            {
                ids[i] = solid(o[0], o[1], o[2], o[3], CollisionRole.values()[(int) o[4]], o[6]);
                movables.get(ids[i]).setVelocity(o[5], o[6]);
            }
        }
        if (shuffle)
        {
            for (final long id : ids)
            {
                final Collidable collidable = collidables.get(id);
                final double width = collidable.getWidth();
                final double height = collidable.getHeight();
                final CollisionRole role = collidable.getRole();
                collidables.remove(id);
                world.flush();
                final Collidable added = collidables.add(id);
                added.setSize(width, height);
                added.setRole(role);
                world.flush();
            }
        }
        run(90, STEP);
        final List<Double> positions = new ArrayList<>();
        for (final long id : ids)
        {
            positions.add(Double.valueOf(transformables.get(id).getX()));
            positions.add(Double.valueOf(transformables.get(id).getY()));
        }
        return positions;
    }

    /**
     * The listeners are refused {@code null} or twice, their removal is checked, a removed one receives nothing, and a
     * system without the tile storages refuses them.
     */
    @Test
    void testListeners()
    {
        final CollisionSystem collision = pipeline(null);
        final SolidContactListener listener = new SolidContactListener()
        {
            // Defaults only
        };
        final long wall = solid(0.0, 1.0, 1.0, 2.0, CollisionRole.SOLID, 0.0);
        movables.get(wall).setVelocity(3.0, 0.0);
        mover(0.75, 1.0, 0.0, 0.0, false);

        collision.addSolidContactListener(listener);
        assertThrows(IllegalArgumentException.class, () -> collision.addSolidContactListener(listener));
        assertThrows(IllegalArgumentException.class, () -> collision.addSolidContactListener(null));
        run(2, STEP);
        collision.removeSolidContactListener(listener);
        assertThrows(IllegalArgumentException.class, () -> collision.removeSolidContactListener(listener));

        final CollisionSystem detection = new CollisionSystem(world, transformables, collidables);
        assertThrows(IllegalStateException.class, () -> detection.addSolidContactListener(listener));
        assertThrows(IllegalStateException.class, () -> detection.removeSolidContactListener(listener));
        assertEquals(2, events.size());
    }
}
