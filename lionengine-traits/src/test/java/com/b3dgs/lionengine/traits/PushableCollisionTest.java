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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.ComposedTiles;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.physics.SideListQuery;
import com.b3dgs.lionengine.physics.SideQuery;
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.TileSides;

/**
 * Tests of the pushable objects of {@link CollisionSystem}: a crate pushed along a floor until a wall stops it and its
 * pusher, two crates that do not chain, a mover standing on a crate and bumping under one, a crate carried by a moving
 * plank, a crate pushed by a moving wall and crushed, a swept shot stopped by a crate, the layers, and positions that
 * depend on the IDs only (REQ-STD-017, REQ-DET-001, ADR-0210).
 */
final class PushableCollisionTest
{
    /** Gravity, in meters per second squared. */
    private static final double GRAVITY = -9.81;
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Size of the mover boxes, in meters. */
    private static final double SIZE = 0.5;
    /** Half of {@link #SIZE}. */
    private static final double HALF = SIZE / 2.0;
    /** Tolerance of the positions, in meters. */
    private static final double TOLERANCE = 1e-9;
    /** The layer of the crates the ghosts cross. */
    private static final int CRATE_LAYER = 2;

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
    PushableCollisionTest()
    {
        super();
    }

    /**
     * Adds the standard pipeline: capture, gravity, movement and collision, the contacts recorded.
     *
     * @param tiles The solid shapes, {@code null} for none.
     */
    private void pipeline(ShapeQuery tiles)
    {
        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(new GravitySystem(world));
        world.addSystem(new MovementSystem(world));
        final CollisionSystem collision = new CollisionSystem(world);
        collision.setTiles(tiles);
        collision.addSolidContactListener(new SolidContactListener()
        {
            @Override
            public void onSolidContact(long object, long solid, MoverSide side)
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
        world.addSystem(collision);
    }

    /**
     * Creates an object moved by its velocity, flushed.
     *
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     * @param size The width and the height, in meters.
     * @param role The role.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param gravity {@code true} to pull it down.
     * @return The object.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private long object(double x, double y, double size, CollisionRole role, double velocityX, boolean gravity)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        movables.add(id).setVelocity(velocityX, 0.0);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(size, size);
        collidable.setRole(role);
        jumpables.add(id);
        if (gravity)
        {
            gravities.add(id).setAcceleration(GRAVITY);
        }
        world.flush();
        return id;
    }

    /**
     * Creates a crate of 1 m, pulled down.
     *
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     * @return The crate.
     */
    private long crate(double x, double y)
    {
        return object(x, y, 1.0, CollisionRole.PUSHABLE, 0.0, true);
    }

    /**
     * Creates a mover of {@link #SIZE}, pulled down.
     *
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @return The mover.
     */
    private long mover(double x, double y, double velocityX)
    {
        return object(x, y, SIZE, CollisionRole.NONE, velocityX, true);
    }

    /**
     * Runs steps.
     *
     * @param count The steps.
     */
    private void run(int count)
    {
        for (int i = 0; i < count; i++)
        {
            steps++;
            world.update(STEP);
        }
    }

    /**
     * Returns the horizontal position of an object.
     *
     * @param id The object.
     * @return The center X, in meters.
     */
    private double x(long id)
    {
        return transformables.get(id).getX();
    }

    /**
     * Returns the vertical position of an object.
     *
     * @param id The object.
     * @return The center Y, in meters.
     */
    private double y(long id)
    {
        return transformables.get(id).getY();
    }

    /**
     * A mover pushing a crate over the solid side of a sided cell, which does not stop the crate, is stopped by that
     * side and reports both contacts: the crate it pushed and the cell.
     */
    @Test
    void testPushedOverSide()
    {
        final SideQuery sides = new SideListQuery(new SidedBox(2.78, 0.0, 1.0, 1.0, TileSides.LEFT));
        pipeline(new ComposedTiles(null, null, null, sides));
        final long crate = object(2.76, 0.0, 1.0, CollisionRole.PUSHABLE, 0.0, false);
        final long mover = object(2.0, 0.0, SIZE, CollisionRole.NONE, 3.0, false);

        run(1);

        assertEquals(2.28 - HALF, x(mover), TOLERANCE);
        assertEquals(2.8, x(crate), TOLERANCE);
        assertEquals(List.of("1 " + mover + " " + crate + " RIGHT"), events);
        assertEquals(List.of("1 " + mover + " RIGHT"), tileContacts);
    }

    /**
     * A mover walking into a crate pushes it along a floor of tiles, keeping its speed and touching it, until a wall
     * stops the crate, which then stops the mover; the contacts of both are reported, in both directions.
     *
     * @param direction {@code 1} to push right, {@code -1} left.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        1, -1
    })
    void testPushedToWall(int direction)
    {
        pipeline(new TileGrid(16, 4).fill(0, 0, 16, 1).fill(0, 1, 1, 3).fill(15, 1, 1, 3));
        final long crate = crate(8.0 + direction * 1.5, 1.5);
        final long walker = mover(8.0, 1.0 + HALF, direction * 2.0);

        run(30);

        assertEquals(2.0 * direction, movables.get(walker).getVelocityX());
        assertEquals(0.0, movables.get(crate).getVelocityX());
        assertEquals(1.5, y(crate), TOLERANCE);
        assertTrue(jumpables.get(crate).isGrounded());
        final double walkerEdge = x(walker) + direction * HALF;
        final double crateEdge = x(crate) - direction * 0.5;
        assertTrue(direction * (crateEdge - walkerEdge) >= 0.0);
        assertEquals(walkerEdge, crateEdge, TOLERANCE);
        assertEquals(8.0 + direction, x(walker), TOLERANCE);

        run(240);

        final MoverSide side = direction > 0 ? MoverSide.RIGHT : MoverSide.LEFT;
        assertEquals(8.0 + direction * 6.5, x(crate), TOLERANCE);
        assertEquals(8.0 + direction * (6.0 - HALF), x(walker), TOLERANCE);
        assertEquals(0.0, movables.get(walker).getVelocityX());
        final String wall = tileContacts.stream()
                                        .filter(c -> c.endsWith(" " + crate + " " + side))
                                        .findFirst()
                                        .orElseThrow()
                                        .split(" ")[0];
        assertTrue(events.contains(wall + " " + walker + " " + crate + " " + side), events::toString);
        assertTrue(events.contains("23 " + walker + " " + crate + " " + side), events::toString);
        assertEquals(events.size(), events.stream().filter(e -> e.endsWith(walker + " " + crate + " " + side)).count());
    }

    /**
     * A crate pushed into another one is stopped by it: the second one does not move, and the mover is stopped
     * against the first one.
     */
    @Test
    void testNoChain()
    {
        pipeline(new TileGrid(16, 4).fill(0, 0, 16, 1));
        final long first = crate(4.0, 1.5);
        final long second = crate(5.5, 1.5);
        final long walker = mover(2.0, 1.0 + HALF, 2.0);

        run(120);

        assertEquals(4.5, x(first), TOLERANCE);
        assertEquals(5.5, x(second));
        assertEquals(4.0 - HALF, x(walker), TOLERANCE);
        assertEquals(0.0, movables.get(walker).getVelocityX());
        final String last = events.get(events.size() - 1).split(" ")[0];
        assertTrue(events.contains(last + " " + first + " " + second + " RIGHT"), events::toString);
        assertTrue(events.contains(last + " " + walker + " " + first + " RIGHT"), events::toString);
    }

    /**
     * A crate pushed into another mover is stopped by it, as by another crate: the mover stays where it is, on the
     * floor, and the pusher is stopped against the crate; a crate pushed from both sides does not move; a mover
     * standing on a crate does not stop it (regression: the crate overlapped the mover, which then popped on top).
     */
    @Test
    void testStoppedByMover()
    {
        pipeline(new TileGrid(24, 4).fill(0, 0, 24, 1));
        final long crate = crate(4.0, 1.5);
        final long walker = mover(2.0, 1.0 + HALF, 2.0);
        final long bystander = mover(5.5, 1.0 + HALF, 0.0);
        final long middle = crate(12.0, 1.5);
        final long left = mover(10.0, 1.0 + HALF, 2.0);
        final long right = mover(14.0, 1.0 + HALF, -2.0);
        final long carried = crate(20.0, 1.5);
        final long rider = mover(20.0, 2.0 + HALF, 0.0);
        final long carrier = mover(18.0, 1.0 + HALF, 2.0);

        run(120);

        assertEquals(5.5, x(bystander), 0.0);
        assertEquals(1.0 + HALF, y(bystander), TOLERANCE);
        assertEquals(5.25 - 0.5, x(crate), TOLERANCE);
        assertEquals(4.25 - HALF, x(walker), TOLERANCE);
        assertEquals(0.0, movables.get(walker).getVelocityX());
        assertEquals(12.0, x(middle), TOLERANCE);
        assertEquals(11.5 - HALF, x(left), TOLERANCE);
        assertEquals(12.5 + HALF, x(right), TOLERANCE);
        assertEquals(1.0 + HALF, y(left), TOLERANCE);
        assertEquals(1.0 + HALF, y(right), TOLERANCE);
        assertTrue(x(carried) > 20.0 + 1.0, () -> String.valueOf(x(carried)));
        assertEquals(20.0, x(rider), 0.0);
        assertEquals(1.0 + HALF, y(carrier), TOLERANCE);
        assertTrue(events.stream().anyMatch(e -> e.endsWith(" " + walker + " " + crate + " RIGHT")), events::toString);
        assertTrue(events.stream().noneMatch(e -> e.contains(" " + bystander + " ")), events::toString);
    }

    /**
     * A mover falling onto a crate stands on it, grounded, without moving it; a mover jumping under a floating crate
     * bumps under it without lifting it.
     */
    @Test
    void testStandAndBump()
    {
        pipeline(new TileGrid(16, 4).fill(0, 0, 16, 1));
        final long crate = crate(4.0, 1.5);
        final long stander = mover(4.0, 3.5, 0.0);
        final long floating = object(8.0, 3.5, 1.0, CollisionRole.PUSHABLE, 0.0, false);
        final long jumper = mover(8.0, 1.0 + HALF, 0.0);
        movables.get(jumper).setVelocity(0.0, 6.0);

        run(120);

        assertTrue(jumpables.get(stander).isGrounded());
        assertEquals(2.0 + HALF, y(stander), 0.0);
        assertEquals(4.0, x(crate));
        assertEquals(1.5, y(crate), TOLERANCE);
        assertEquals(3.5, y(floating));
        assertTrue(events.contains("1 " + jumper + " " + floating + " CEILING") || events.stream()
                                                                                         .anyMatch(e -> e.endsWith(jumper
                                                                                                                   + " "
                                                                                                                   + floating
                                                                                                                   + " CEILING")),
                   events::toString);
        assertTrue(events.contains(steps + " " + stander + " " + crate + " FLOOR"), events::toString);
    }

    /**
     * A crate standing on a moving plank is carried with it and stays grounded; a crate pushed by a moving wall into a
     * wall of tiles is crushed, reported with the moving wall.
     */
    @Test
    void testCarriedAndCrushed()
    {
        pipeline(new TileGrid(16, 4).fill(10, 0, 1, 4));
        final long plank = object(2.0, 0.25, 2.0, CollisionRole.PLATFORM, 1.0, false);
        collidables.get(plank).setSize(2.0, 0.5);
        final long crate = crate(2.0, 1.0);
        final long press = object(7.0, 1.0, 1.0, CollisionRole.SOLID, 2.0, false);
        final long pressed = crate(8.5, 1.0);
        gravities.remove(pressed);
        world.flush();

        run(60);

        assertEquals(x(plank), x(crate), TOLERANCE);
        assertEquals(3.0, x(crate), TOLERANCE);
        assertEquals(1.0, y(crate), 0.0);
        assertTrue(jumpables.get(crate).isGrounded());
        assertTrue(events.contains(steps + " " + pressed + " " + press), events::toString);
        assertTrue(x(pressed) + 0.5 <= 10.0 + TOLERANCE);
    }

    /**
     * A swept shot is stopped by a crate without pushing it; a ghost whose mask leaves out the layer of a crate walks
     * through it; an object of role pushable without a movable blocks nothing.
     */
    @Test
    void testSweptLayersAndStill()
    {
        pipeline(null);
        final long crate = object(20.0, 2.0, 1.0, CollisionRole.PUSHABLE, 0.0, false);
        collidables.get(crate).setLayer(CRATE_LAYER);
        final long shot = object(0.0, 2.0, 0.2, CollisionRole.NONE, 600.0, false);
        collidables.get(shot).setSwept(true);
        final long ghost = object(18.0, 1.75, SIZE, CollisionRole.NONE, 2.0, false);
        collidables.get(ghost).setMask(~CRATE_LAYER);
        final long still = world.create();
        transformables.add(still).setPosition(30.0, 5.0);
        final Collidable stillShape = collidables.add(still);
        stillShape.setSize(1.0, 1.0);
        stillShape.setRole(CollisionRole.PUSHABLE);
        final long walker = object(28.0, 5.0, SIZE, CollisionRole.NONE, 2.0, false);
        world.flush();

        run(120);

        assertEquals(19.4, x(shot), TOLERANCE);
        assertEquals(20.0, x(crate));
        assertTrue(events.contains("2 " + shot + " " + crate + " RIGHT"), events::toString);
        assertEquals(22.0, x(ghost), TOLERANCE);
        assertEquals(32.0, x(walker), TOLERANCE);
        assertEquals(30.0, x(still));
    }

    /**
     * The positions and the contacts depend on the IDs only: the same scene stepped with the objects of the queries in
     * another order gives the same results.
     */
    @Test
    void testDeterminism()
    {
        final PushableCollisionTest reference = new PushableCollisionTest();
        final List<Double> expected = reference.scene(false);
        final PushableCollisionTest shuffled = new PushableCollisionTest();

        assertEquals(expected, shuffled.scene(true));
        assertEquals(reference.events, shuffled.events);
        assertEquals(reference.tileContacts, shuffled.tileContacts);
        assertFalse(reference.events.isEmpty());
    }

    /**
     * Runs a scene of walkers pushing crates: one from both sides, one under a stacked crate, one against a wall, and
     * a walker falling onto a crate.
     *
     * @param shuffle {@code true} to reorder the queries without changing the IDs.
     * @return The final positions, in the order of the scene.
     */
    private List<Double> scene(boolean shuffle)
    {
        pipeline(new TileGrid(16, 4).fill(0, 0, 16, 1).fill(0, 1, 1, 3).fill(15, 1, 1, 3));
        final double[][] objects =
        {
            // x, y, size, role (0 none, 3 pushable), velocity x
            {4.0, 1.5, 1.0, 3, 0.0}, {2.0, 1.0 + HALF, SIZE, 0, 2.0}, {6.0, 1.0 + HALF, SIZE, 0, -2.0},
            {9.0, 1.5, 1.0, 3, 0.0}, {9.0, 2.5, 1.0, 3, 0.0}, {11.0, 1.0 + HALF, SIZE, 0, -3.0},
            {13.0, 1.5, 1.0, 3, 0.0}, {12.0, 3.0, SIZE, 0, 1.0}
        };
        final long[] ids = new long[objects.length];
        for (int i = 0; i < objects.length; i++)
        {
            final double[] o = objects[i];
            ids[i] = object(o[0], o[1], o[2], CollisionRole.values()[(int) o[3]], o[4], true);
        }
        if (shuffle)
        {
            for (final long id : ids)
            {
                final Collidable collidable = collidables.get(id);
                final double size = collidable.getWidth();
                final CollisionRole role = collidable.getRole();
                collidables.remove(id);
                world.flush();
                final Collidable added = collidables.add(id);
                added.setSize(size, size);
                added.setRole(role);
                world.flush();
            }
        }
        run(150);
        final List<Double> positions = new ArrayList<>();
        for (final long id : ids)
        {
            positions.add(Double.valueOf(x(id)));
            positions.add(Double.valueOf(y(id)));
        }
        return positions;
    }
}
