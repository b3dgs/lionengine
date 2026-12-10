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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;

/**
 * Tests of the bodies of another system seen as solid objects by the push-out of {@link CollisionSystem}
 * ({@link SolidBodies}, REQ-DYN-005, ADR-0257, ADR-0307): movers standing on a body, carried by it, stopped by it or
 * let through when it gives way, filtered by layers and masks, the contacts reported with its ID, a mover inside the
 * box of a body left in it, a turned body met by its outline, and the refusal of a system without the tile storages.
 */
final class SolidBodiesTest
{
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Gravity, in meters per second squared. */
    private static final double GRAVITY = -9.81;
    /** Size of the movers, in meters. */
    private static final double SIZE = 0.5;
    /** Tolerance of the positions, in meters. */
    private static final double TOLERANCE = 1e-9;
    /** Tolerance of the positions against a turned outline, in meters. */
    private static final double OUTLINE_TOLERANCE = 1e-6;
    /** A quarter of a half turn, in radians. */
    private static final double QUARTER = Math.PI / 4.0;
    /** Half the diagonal of a square of 1 m, in meters. */
    private static final double HALF_DIAGONAL = Math.sqrt(0.5);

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
    /** The collision system. */
    private final CollisionSystem collision = new CollisionSystem(world,
                                                                  transformables,
                                                                  collidables,
                                                                  movables,
                                                                  jumpables,
                                                                  null);
    /** The body. */
    private final FakeBody body = new FakeBody(world.create());

    /**
     * Creates the test: capture, gravity, movement and collision, the body set.
     */
    SolidBodiesTest()
    {
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        world.addSystem(collision, CollisionSystem.SLOT);
        collision.setSolidBodies(body);
    }

    /**
     * The bodies are set on a system created with the tile storages only, none by default.
     */
    @Test
    void testSetRefusedWithoutTiles()
    {
        final CollisionSystem bare = new CollisionSystem(world, transformables, collidables);

        assertThrows(IllegalStateException.class, bare::getSolidBodies);
        assertThrows(IllegalStateException.class, () -> bare.setSolidBodies(body));
        assertSame(body, collision.getSolidBodies());
        collision.setSolidBodies(null);
        assertNull(collision.getSolidBodies());
    }

    /**
     * A mover falls on a still body and stands on it, grounded, the contact reported with the ID of the body; once the
     * bodies are removed it falls again.
     */
    @Test
    void testStandOnBody()
    {
        body.set(0.0, 0.0, 2.0, 1.0);
        final List<String> contacts = listen();
        final long mover = mover(0.0, 2.0, CollisionRole.NONE, true);

        run(60);

        assertEquals(0.5 + SIZE / 2.0, transformables.get(mover).getY(), TOLERANCE);
        assertTrue(jumpables.get(mover).isGrounded());
        assertTrue(contacts.contains(mover + " " + body.id + " " + TileSide.FLOOR), contacts::toString);

        collision.setSolidBodies(null);
        run(30);
        assertTrue(transformables.get(mover).getY() < 0.5, () -> "At " + transformables.get(mover).getY());
    }

    /**
     * A body moving by 1 m/s carries the mover standing on it.
     */
    @Test
    void testCarried()
    {
        body.set(0.0, 0.0, 2.0, 1.0);
        final long mover = mover(0.0, 0.5 + SIZE / 2.0, CollisionRole.NONE, true);
        run(1);

        for (int i = 0; i < 30; i++)
        {
            body.move(STEP, 0.0);
            run(1);
        }

        assertEquals(0.5, transformables.get(mover).getX(), 1e-6);
        assertEquals(0.5 + SIZE / 2.0, transformables.get(mover).getY(), TOLERANCE);
    }

    /**
     * A mover walking into a body tells it once per step with its velocity and the point of contact; a body that does
     * not give way stops it, one that gives way lets it keep its velocity.
     */
    @Test
    void testPush()
    {
        body.set(2.0, 0.5, 1.0, 1.0);
        final long mover = mover(0.0, 0.5, CollisionRole.NONE, false);
        movables.get(mover).setVelocity(3.0, 0.0);

        run(30);

        assertEquals(1.5 - SIZE / 2.0, transformables.get(mover).getX(), TOLERANCE);
        assertEquals(0.0, movables.get(mover).getVelocityX());
        assertEquals(1, body.pushes.size());
        assertEquals("0 " + mover + " 3.0 1.5 0.5", body.pushes.get(0));

        body.yields = true;
        movables.get(mover).setVelocity(3.0, 0.0);
        run(1);
        assertEquals(3.0, movables.get(mover).getVelocityX());
        assertEquals(2, body.pushes.size());
    }

    /**
     * A solid or pushable mover, a swept mover and a mover whose mask excludes the body push nothing: the pushable and
     * the swept movers are stopped by the body, the solid mover passes through it as through any solid object, and the
     * mover whose mask excludes it passes through it.
     */
    @Test
    void testNoPush()
    {
        body.set(2.0, 0.5, 1.0, 1.0);
        final long solid = mover(0.0, 0.5, CollisionRole.SOLID, false);
        final long pushable = mover(0.0, 3.5, CollisionRole.PUSHABLE, false);
        final long swept = mover(0.0, 6.5, CollisionRole.NONE, false);
        final long ghost = mover(0.0, 9.5, CollisionRole.NONE, false);
        collidables.get(swept).setSwept(true);
        collidables.get(ghost).setMask(2);
        body.set(2.0, 5.0, 1.0, 10.0);
        for (final long id : new long[]
        {
            solid, pushable, swept, ghost
        })
        {
            movables.get(id).setVelocity(3.0, 0.0);
        }

        run(60);

        assertTrue(body.pushes.isEmpty(), body.pushes::toString);
        assertEquals(3.0, transformables.get(solid).getX(), TOLERANCE);
        assertEquals(1.5 - SIZE / 2.0, transformables.get(pushable).getX(), TOLERANCE);
        assertEquals(1.5 - SIZE / 2.0, transformables.get(swept).getX(), TOLERANCE);
        assertEquals(3.0, transformables.get(ghost).getX(), TOLERANCE);
    }

    /**
     * A mover standing on a body whose box grows taller from its bottom (the bounding box of a turning body: its top
     * rises twice as fast as its center) is carried by its top: it stays on it, grounded, and does not sink into it
     * (regression: the fox of Fox Hop sank into a toppling crate and was then thrown out of its box).
     */
    @Test
    void testRiderOnGrowingBody()
    {
        body.set(0.0, 0.0, 2.0, 1.0);
        final long mover = mover(0.0, 0.5 + SIZE / 2.0, CollisionRole.NONE, true);
        run(1);
        final double rise = 0.01;

        for (int i = 0; i < 30; i++)
        {
            body.grow(0.0, 0.0, 0.0, rise);
            run(1);
            assertEquals(body.current.getMaxY() + SIZE / 2.0, transformables.get(mover).getY(), TOLERANCE);
            assertTrue(jumpables.get(mover).isGrounded());
        }
    }

    /**
     * A mover beside a body whose box grows toward it while its center moves away (the bounding box of a turning body)
     * is pushed by the side that grows: it stays against that side instead of being covered by the box.
     */
    @Test
    void testSideOfGrowingBody()
    {
        body.set(0.0, 0.0, 2.0, 1.0);
        final long mover = mover(1.0 + SIZE / 2.0, 0.0, CollisionRole.NONE, false);
        run(1);

        for (int i = 0; i < 30; i++)
        {
            body.grow(-0.02, 0.0, 0.01, 0.0);
            run(1);
            assertTrue(body.current.getX() < body.previous.getX());
            assertEquals(body.current.getMaxX() + SIZE / 2.0, transformables.get(mover).getX(), TOLERANCE);
        }
    }

    /**
     * A mover that starts a step deep inside the box of a body (the bounding box of a turning body, larger than its
     * shape) is left where it is while the body rises around it: neither thrown out to its top nor reported crushed
     * (ADR-0307; regression: the fox of Fox Hop, squeezed under a falling crate, was lifted by up to 1.9 m).
     */
    @Test
    void testInsideBodyNotThrownOut()
    {
        final List<String> contacts = listen();
        final long mover = mover(0.0, 0.0, CollisionRole.NONE, false);
        body.set(0.0, 0.2, 2.0, 2.0);
        run(1);

        for (int i = 0; i < 10; i++)
        {
            body.move(0.0, 0.05);
            run(1);
            assertEquals(0.0, transformables.get(mover).getY(), TOLERANCE);
        }
        assertTrue(contacts.isEmpty(), contacts::toString);
    }

    /**
     * A body that comes down onto a mover walking left pushes it down, and the mover then walks on: it is not thrown
     * through the body to its far side (ADR-0307; regression: the fox of Fox Hop was thrown 1.9 m to the right through
     * a crate falling into a pit).
     */
    @Test
    void testNotThroughBodyAbove()
    {
        final long mover = mover(0.0, 0.0, CollisionRole.NONE, false);
        movables.get(mover).setVelocity(-1.0, 0.0);
        body.set(0.6, 0.76, 1.0, 1.0);
        body.move(0.0, -0.1);

        run(1);

        assertEquals(-STEP, transformables.get(mover).getX(), TOLERANCE);
        assertEquals(0.16 - SIZE / 2.0, transformables.get(mover).getY(), TOLERANCE);
    }

    /**
     * A mover that starts a step overlapping a still body by less than the slop of the bodies (the jitter of a body
     * that settles) is beside it, not inside it: walking into it, it is stopped against its side.
     */
    @Test
    void testOverlapUnderSlopStops()
    {
        body.set(2.0, 0.0, 1.0, 1.0);
        final long mover = mover(1.5 - SIZE / 2.0 + SolidPass.BODY_SLOP / 2.0, 0.0, CollisionRole.NONE, false);
        movables.get(mover).setVelocity(3.0, 0.0);

        run(1);

        assertEquals(1.5 - SIZE / 2.0, transformables.get(mover).getX(), TOLERANCE);
        assertEquals(0.0, movables.get(mover).getVelocityX());
    }

    /**
     * A mover falling beside the top corner of a body turned by 45 degrees lands on its tilted side, not on the top of
     * its bounding box (ADR-0307).
     */
    @Test
    void testStandOnTiltedOutline()
    {
        body.tilt(0.0, 0.0, 1.0, QUARTER);
        final long mover = mover(0.5, 2.0, CollisionRole.NONE, true);

        run(90);

        assertEquals(HALF_DIAGONAL, transformables.get(mover).getY(), OUTLINE_TOLERANCE);
        assertEquals(0.5, transformables.get(mover).getX(), TOLERANCE);
        assertTrue(jumpables.get(mover).isGrounded());
    }

    /**
     * A mover walking toward a body turned by 45 degrees, under its right corner, is stopped against its lower tilted
     * side, not against its bounding box (ADR-0307).
     */
    @Test
    void testStoppedByTiltedSide()
    {
        body.tilt(0.0, 1.0, 1.0, QUARTER);
        final long mover = mover(1.5, SIZE / 2.0, CollisionRole.NONE, false);
        movables.get(mover).setVelocity(-3.0, 0.0);

        run(30);

        assertEquals(HALF_DIAGONAL - SIZE / 2.0, transformables.get(mover).getX(), OUTLINE_TOLERANCE);
        assertEquals(SIZE / 2.0, transformables.get(mover).getY(), TOLERANCE);
    }

    /**
     * A body turned by 45 degrees coming down beside a mover, its bounding box over the mover but its outline clear of
     * it, leaves the mover where it is, untouched (ADR-0307; regression of OQ-256: the bounding box of a turned crate
     * pushed or lifted the fox of Fox Hop where the crate itself was not).
     */
    @Test
    void testTiltedBoxOverMoverLeavesIt()
    {
        final List<String> contacts = listen();
        final long mover = mover(0.7, SIZE / 2.0, CollisionRole.NONE, false);
        body.tilt(0.0, 1.25, 1.0, QUARTER);
        run(1);

        for (int i = 0; i < 4; i++)
        {
            body.move(0.0, -0.05);
            run(1);
            assertEquals(0.7, transformables.get(mover).getX(), TOLERANCE);
            assertEquals(SIZE / 2.0, transformables.get(mover).getY(), TOLERANCE);
        }
        assertTrue(contacts.isEmpty(), contacts::toString);
    }

    /**
     * Records the contacts and the crushes reported.
     *
     * @return The reports, as {@code "object solid side"} and {@code "object solid"}.
     */
    private List<String> listen()
    {
        final List<String> contacts = new ArrayList<>();
        collision.addSolidContactListener(new SolidContactListener()
        {
            @Override
            public void onSolidContact(long object, long solid, TileSide side)
            {
                contacts.add(object + " " + solid + " " + side);
            }

            @Override
            public void onCrushed(long object, long solid)
            {
                contacts.add(object + " " + solid);
            }
        });
        return contacts;
    }

    /**
     * Creates a mover of {@link #SIZE}, flushed.
     *
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     * @param role The role.
     * @param gravity {@code true} to pull it down.
     * @return The object.
     */
    private long mover(double x, double y, CollisionRole role, boolean gravity)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, y);
        transformable.setPreviousPosition(x, y);
        movables.add(id);
        final Collidable collidable = collidables.add(id);
        collidable.setSize(SIZE, SIZE);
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
     * Runs steps of {@link #STEP}.
     *
     * @param count The steps.
     */
    private void run(int count)
    {
        for (int i = 0; i < count; i++)
        {
            world.update(STEP);
        }
    }

    /**
     * One body of another system, moved by the test, recording the pushes.
     */
    private static final class FakeBody implements SolidBodies
    {
        /** The object of the body. */
        private final long id;
        /** The box at the start of the step. */
        private final Box previous = new Box(0.0, 0.0, 1.0, 1.0);
        /** The box at the end of the step. */
        private final Box current = new Box(0.0, 0.0, 1.0, 1.0);
        /** The pushes, as {@code "index mover velocityX pointX pointY"}. */
        private final List<String> pushes = new ArrayList<>();
        /** {@code true} if the body gives way. */
        private boolean yields;
        /** The side of the square outline, in meters, {@code 0} for a body seen by its box. */
        private double side;
        /** The angle of the square outline, in radians. */
        private double angle;

        /**
         * Creates the body.
         *
         * @param id The object of the body.
         */
        private FakeBody(long id)
        {
            this.id = id;
        }

        /**
         * Places the body, still.
         *
         * @param x The center X, in meters.
         * @param y The center Y, in meters.
         * @param width The width, in meters.
         * @param height The height, in meters.
         */
        private void set(double x, double y, double width, double height)
        {
            previous.set(x, y, width, height);
            current.set(x, y, width, height);
        }

        /**
         * Places the body as a turned square, still: its outline, and its bounding box as its box.
         *
         * @param x The center X, in meters.
         * @param y The center Y, in meters.
         * @param size The side of the square, in meters.
         * @param turn The angle, in radians.
         */
        private void tilt(double x, double y, double size, double turn)
        {
            side = size;
            angle = turn;
            final double extent = size * (Math.abs(Math.cos(turn)) + Math.abs(Math.sin(turn)));
            set(x, y, extent, extent);
        }

        /**
         * Writes the corners of the square outline around a center, counterclockwise.
         *
         * @param center The box whose center is the center of the square.
         * @param corners The corners, written as {@code x0, y0, x1, y1, ...}.
         */
        private void corners(Box center, double[] corners)
        {
            final double cos = Math.cos(angle) * side / 2.0;
            final double sin = Math.sin(angle) * side / 2.0;
            final double[] signs = {-1.0, -1.0, 1.0, -1.0, 1.0, 1.0, -1.0, 1.0};
            for (int i = 0; i < 4; i++)
            {
                final double u = signs[2 * i];
                final double v = signs[2 * i + 1];
                corners[2 * i] = center.getX() + u * cos - v * sin;
                corners[2 * i + 1] = center.getY() + u * sin + v * cos;
            }
        }

        /**
         * Moves the body for the next step.
         *
         * @param dx The horizontal move, in meters.
         * @param dy The vertical move, in meters.
         */
        private void move(double dx, double dy)
        {
            previous.set(current.getX(), current.getY(), current.getWidth(), current.getHeight());
            current.set(current.getX() + dx, current.getY() + dy, current.getWidth(), current.getHeight());
        }

        /**
         * Moves the sides of the body for the next step, its size changing.
         *
         * @param left The move of its left side, in meters.
         * @param bottom The move of its bottom side, in meters.
         * @param right The move of its right side, in meters.
         * @param top The move of its top side, in meters.
         */
        private void grow(double left, double bottom, double right, double top)
        {
            previous.set(current.getX(), current.getY(), current.getWidth(), current.getHeight());
            final double minX = current.getMinX() + left;
            final double minY = current.getMinY() + bottom;
            final double maxX = current.getMaxX() + right;
            final double maxY = current.getMaxY() + top;
            current.set((minX + maxX) / 2.0, (minY + maxY) / 2.0, maxX - minX, maxY - minY);
        }

        @Override
        public int getSolidCount()
        {
            return 1;
        }

        @Override
        public long getSolidId(int index)
        {
            return id;
        }

        @Override
        public int getSolidLayer(int index)
        {
            return Collidable.DEFAULT_LAYER;
        }

        @Override
        public int getSolidMask(int index)
        {
            return Collidable.ALL_LAYERS;
        }

        @Override
        public void getSolidBoxes(int index, Box start, Box end)
        {
            start.set(previous.getX(), previous.getY(), previous.getWidth(), previous.getHeight());
            end.set(current.getX(), current.getY(), current.getWidth(), current.getHeight());
        }

        @Override
        public int getSolidOutline(int index, double[] start, double[] end)
        {
            if (side > 0.0)
            {
                corners(previous, start);
                corners(current, end);
                return 4;
            }
            return 0;
        }

        @Override
        public boolean push(int index, long mover, double velocityX, double pointX, double pointY)
        {
            pushes.add(index + " " + mover + " " + velocityX + " " + pointX + " " + pointY);
            return yields;
        }
    }
}
