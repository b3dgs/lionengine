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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BroadPhase;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.MarkQuery;
import com.b3dgs.lionengine.physics.Ray;
import com.b3dgs.lionengine.physics.RayCaster;
import com.b3dgs.lionengine.physics.RayHit;
import com.b3dgs.lionengine.physics.ShapeQuery;
import com.b3dgs.lionengine.physics.SideQuery;
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.SlopeQuery;
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.physics.Track;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionListener;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.ContactSide;
import com.b3dgs.lionengine.traits.GroundContact;
import com.b3dgs.lionengine.traits.GroundKind;
import com.b3dgs.lionengine.traits.GroundProbe;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.JumpSystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Runs {@code physics} and the collision of {@code traits} on Android API 26 (ADR-0044): the strict box overlap, the
 * circles, rays, sweeps and the ray caster, the broad phase against a brute-force comparison on seeded random boxes,
 * the reset state of {@code Collidable}, its circles and the ray cast of the objects, the layer and mask rule both
 * ways, and the enter and exit events of two objects meeting at steps of 1/30, 1/60 and 1/120 s, exits before enters,
 * with an exit when an object is removed; the tile push-out on a floor, a wall and a ceiling with the grounded flag of
 * {@code Jumpable} at the same step durations, the reset state of {@code Jumpable} and a walk over a hill of slopes;
 * the {@code Jump} system on a tile floor (the jump, the cut on an early release) and with the grounded flag set by the
 * game (the coyote window and the jump buffer, accepted just inside and refused just outside, no double jump) at the
 * same step durations. Expected values are the ones of the JVM tests of {@code lionengine-physics} and
 * {@code lionengine-traits} (BoxTest, BroadPhaseTest, CollidableTest, CollisionSystemTest, CollisionRayCastTest,
 * TileCollisionTest, JumpableTest, JumpSystemTest, SlopeCollisionTest); the points, angles and first crossings of a
 * {@code Track} loop, its sine and cosine coming from {@code EighthTurn} and {@code StrictMath.atan2} (REQ-STD-022,
 * ADR-0312), with values computed on the JVM.
 */
@RunWith(AndroidJUnit4.class)
public final class PhysicsTest
{
    /**
     * Creates the test.
     */
    public PhysicsTest()
    {
        super();
    }

    /**
     * Boxes overlap when their interiors share an area; boxes touching by an edge or a corner do not; invalid values
     * are refused.
     */
    @Test
    public void testBoxOverlap()
    {
        final Box unit = new Box(0.0, 0.0, 1.0, 1.0);

        assertTrue(unit.overlaps(new Box(0.5, 0.5, 1.0, 1.0)));
        assertTrue(unit.overlaps(new Box(0.99, 0.0, 1.0, 1.0)));
        assertFalse(unit.overlaps(new Box(1.0, 0.0, 1.0, 1.0)));
        assertFalse(unit.overlaps(new Box(1.0, 1.0, 1.0, 1.0)));
        assertFalse(unit.overlaps(new Box(0.0, -1.0, 1.0, 1.0)));
        assertEquals(-0.5, new Box(1.0, -2.0, 3.0, 0.5).getMinX(), 0.0);
        assertThrows(IllegalArgumentException.class, () -> new Box(Double.NaN, 0.0, 1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new Box(0.0, 0.0, -1.0, 1.0));
    }

    /**
     * A slope is found by the strict overlap of its box, gives the height of its surface between its two end heights,
     * and refuses heights outside {@code [-1, 2]}; a lambda is a slope query (SlopeTest, REQ-MAP-014, ADR-0240, ADR-0424).
     */
    @Test
    public void testSlope()
    {
        final Slope hill = new Slope(2.5, 1.5, 1.0, 1.0, 0.0, 0.5);
        final Slope copy = new Slope();
        final SlopeQuery query = (area, results) ->
        {
            if (hill.overlaps(area) && results.length > 0)
            {
                results[0].set(hill);
            }
            return hill.overlaps(area) ? 1 : 0;
        };

        assertTrue(hill.overlaps(new Box(2.5, 1.9, 0.1, 0.1)));
        assertFalse(hill.overlaps(new Box(3.5, 1.5, 1.0, 1.0)));
        assertEquals(1.0, hill.getSurfaceY(2.0), 0.0);
        assertEquals(1.5, hill.getSurfaceY(3.0), 0.0);
        assertEquals(1.25, hill.getSurfaceY(2.5), 0.0);
        assertEquals(1.5, hill.getSurfaceY(Double.POSITIVE_INFINITY), 0.0);
        assertEquals(1, query.query(new Box(2.5, 1.5, 0.5, 0.5), new Slope[]
        {
            copy
        }));
        assertEquals(0.5, copy.getRight(), 0.0);
        assertEquals(3.0, copy.getMaxX(), 0.0);
        assertThrows(IllegalArgumentException.class, () -> new Slope(0.0, 0.0, 1.0, 1.0, 0.0, 2.5));
        assertThrows(IllegalArgumentException.class, () -> new Slope(0.0, 0.0, 1.0, 1.0, Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> hill.getSurfaceY(Double.NaN));
    }

    /**
     * Circles overlap circles and boxes strictly; rays and sweeps meet boxes and circles at the contacts of the JVM
     * tests, with their normals; a grazing ray meets nothing; the caster meets the nearest shape of a query
     * (CircleTest, RayTest, RayCasterTest, REQ-PHYS-002, ADR-0210).
     */
    @Test
    public void testCirclesRaysAndSweeps()
    {
        final Circle ball = new Circle(0.0, 0.0, 1.0);
        final Box box = new Box(1.0, 0.5, 2.0, 1.0);
        final RayHit hit = new RayHit();

        assertTrue(ball.overlaps(new Circle(1.999, 0.0, 1.0)));
        assertFalse(ball.overlaps(new Circle(2.0, 0.0, 1.0)));
        assertFalse(new Circle(2.375, 1.5, 0.625).overlaps(box));
        assertTrue(new Circle(2.375, 1.5, 0.626).overlaps(box));
        assertTrue(Ray.box(-2.0, 0.5, 4.0, 0.0, box, hit));
        assertEquals(0.5, hit.getFraction(), 0.0);
        assertEquals(-1.0, hit.getNormalX(), 0.0);
        assertFalse(Ray.box(-1.0, 1.0, 4.0, 0.0, box, hit));
        assertTrue(Ray.circle(-3.0, 0.0, 4.0, 0.0, ball, hit));
        assertEquals(-1.0, hit.getX(), 1e-12);
        assertTrue(Ray.sweepBox(new Box(0.0, 0.0, 1.0, 1.0), 100.0, 0.0, new Box(50.0, 0.0, 0.1, 4.0), hit));
        assertEquals(0.4945, hit.getFraction(), 1e-12);
        assertTrue(Ray.sweepCircle(new Circle(-5.0, 0.0, 1.0), 10.0, 0.0, ball, hit));
        assertEquals(0.3, hit.getFraction(), 1e-12);
        assertTrue(Ray.sweepBox(new Box(-3.0, -3.0, 2.0, 2.0), 6.0, 6.0, ball, hit));
        assertEquals(-Math.sqrt(0.5), hit.getNormalX(), 1e-12);

        final Box shape = new Box();
        final Box tile = new Box(2.5, 0.5, 1.0, 1.0);
        final ShapeQuery floor = (area, results) ->
        {
            final int count = tile.overlaps(area) ? 1 : 0;
            if (count > 0 && results.length > 0)
            {
                results[0].set(tile);
            }
            return count;
        };
        assertTrue(new RayCaster().cast(floor, 2.5, 5.0, 0.0, -10.0, hit, shape));
        assertEquals(0.4, hit.getFraction(), 0.0);
        assertEquals(2.5, shape.getX(), 0.0);
    }

    /**
     * On seeded random boxes the broad phase finds exactly the pairs of the brute-force comparison, at several cell
     * sizes (BroadPhaseTest).
     */
    @Test
    public void testBroadPhase()
    {
        final double[] cellSizes = {0.25, 2.0, 100.0};
        for (final double cellSize : cellSizes)
        {
            final RandomSource random = new RandomSource(0x4C49_4F4EL);
            final Box[] boxes = new Box[150];
            for (int i = 0; i < boxes.length; i++)
            {
                boxes[i] = new Box(random.nextDouble() * 40.0 - 20.0,
                                   random.nextDouble() * 40.0 - 20.0,
                                   random.nextDouble() * 3.0,
                                   random.nextDouble() * 3.0);
            }
            final BroadPhase broadPhase = new BroadPhase(cellSize, 1);
            for (final Box box : boxes)
            {
                broadPhase.add(box);
            }
            final int pairs = broadPhase.findPairs();
            int expected = 0;
            for (int i = 0; i < boxes.length; i++)
            {
                for (int j = i + 1; j < boxes.length; j++)
                {
                    if (boxes[i].overlaps(boxes[j]))
                    {
                        expected++;
                    }
                }
            }

            assertEquals(expected, pairs);
            for (int p = 0; p < pairs; p++)
            {
                assertTrue(broadPhase.getFirst(p) < broadPhase.getSecond(p));
                assertTrue(boxes[broadPhase.getFirst(p)].overlaps(boxes[broadPhase.getSecond(p)]));
            }
        }
    }

    /**
     * A new or reset collidable has a box of size zero, layer 1, every mask layer and no trigger; invalid sizes are
     * refused (CollidableTest).
     */
    @Test
    public void testCollidableResetState()
    {
        final Collidable collidable = Collidable.TYPE.create();
        collidable.setSize(1.0, 2.0);
        collidable.setOffset(0.5, 0.5);
        collidable.setLayer(4);
        collidable.setMask(2);
        collidable.setTrigger(true);
        Collidable.TYPE.reset(collidable);

        assertEquals(0.0, collidable.getWidth(), 0.0);
        assertEquals(0.0, collidable.getOffsetY(), 0.0);
        assertEquals(1, collidable.getLayer());
        assertEquals(-1, collidable.getMask());
        assertFalse(collidable.isTrigger());
        assertThrows(IllegalArgumentException.class, () -> collidable.setSize(-1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> collidable.setOffset(Double.NaN, 0.0));
    }

    /**
     * Circle collidables: a pair only when the circles overlap exactly, not when their bounding boxes overlap at a
     * corner; the ray cast of the objects meets the nearest one, by its shape, never a trigger, only on the layers of
     * its mask (CollisionSystemTest, CollisionRayCastTest).
     */
    @Test
    public void testCirclesAndRayCast()
    {
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
        final CollisionSystem collision = new CollisionSystem(world, transformables, collidables);
        world.addSystem(collision, CollisionSystem.SLOT);
        final long ball = world.create();
        transformables.add(ball).setPosition(3.5, 0.0);
        collidables.add(ball).setRadius(0.5);
        final long box = world.create();
        transformables.add(box).setPosition(4.4, 0.9);
        collidables.add(box).setSize(1.0, 1.0);
        final long trigger = world.create();
        transformables.add(trigger).setPosition(2.0, 0.0);
        final Collidable zone = collidables.add(trigger);
        zone.setSize(1.0, 1.0);
        zone.setTrigger(true);
        world.flush();
        final RayHit hit = new RayHit();

        assertEquals(CollisionSystem.NO_OBJECT, collision.castRay(0.0, 0.0, 6.0, 0.0, Collidable.ALL_LAYERS, hit));
        world.update(1.0 / 60.0);

        assertEquals(0, collision.getPairCount());
        assertEquals(ball, collision.castRay(0.0, 0.0, 6.0, 0.0, Collidable.ALL_LAYERS, hit));
        assertEquals(0.5, hit.getFraction(), 0.0);
        assertEquals(-1.0, hit.getNormalX(), 0.0);
        assertEquals(CollisionSystem.NO_OBJECT, collision.castRay(0.0, 0.0, 6.0, 0.0, 2, hit));

        transformables.get(box).setPosition(4.3, 0.8);
        world.update(1.0 / 60.0);

        assertEquals(1, collision.getPairCount());
        assertEquals(box, collision.castRay(4.3, 3.0, 0.0, -3.0, Collidable.ALL_LAYERS, hit));
        assertEquals(1.7 / 3.0, hit.getFraction(), 1.0E-15);
    }

    /**
     * A pair is detected only if each mask includes the other's layer, in both creation orders (CollisionSystemTest).
     */
    @Test
    public void testLayersAndMasks()
    {
        final int[][] cases = {{1, -1, 1, -1, 1}, {1, 2, 2, 1, 1}, {1, 2, 2, 2, 0}, {2, 2, 1, 2, 0}, {0, -1, 1, -1, 0}};
        for (final int[] values : cases)
        {
            final World world = new World();
            final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
            final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
            final CollisionSystem collision = new CollisionSystem(world, transformables, collidables);
            world.addSystem(collision, CollisionSystem.SLOT);
            final long a = world.create();
            transformables.add(a);
            final Collidable first = collidables.add(a);
            first.setSize(1.0, 1.0);
            first.setLayer(values[0]);
            first.setMask(values[1]);
            final long b = world.create();
            transformables.add(b);
            final Collidable second = collidables.add(b);
            second.setSize(1.0, 1.0);
            second.setLayer(values[2]);
            second.setMask(values[3]);
            world.flush();

            world.update(1.0 / 60.0);

            assertEquals(values[4], collision.getPairCount());
        }
    }

    /**
     * Two objects moving toward each other enter at the first step their boxes overlap and exit at the first step they
     * no longer do, at every step duration; a removed object reports an exit at the next step (CollisionSystemTest).
     */
    @Test
    public void testEnterExitAndRemoval()
    {
        final int[] rates = {30, 60, 120};
        for (final int rate : rates)
        {
            final double step = 1.0 / rate;
            final World world = new World();
            final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
            final TraitStorage<Movable> movables = world.register(Movable.TYPE);
            final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
            final CollisionSystem collision = new CollisionSystem(world, transformables, collidables);
            world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
            world.addSystem(collision, CollisionSystem.SLOT);
            final List<String> events = new ArrayList<>();
            final int[] current = {0};
            collision.addListener(new CollisionListener()
            {
                @Override
                public void onEnter(long objectA, long objectB)
                {
                    events.add("enter " + current[0]);
                }

                @Override
                public void onExit(long objectA, long objectB)
                {
                    events.add("exit " + current[0]);
                }
            });
            final long left = world.create();
            transformables.add(left).setPosition(-5.0, 0.0);
            movables.add(left).setVelocity(2.0, 0.0);
            collidables.add(left).setSize(1.0, 1.0);
            final long right = world.create();
            transformables.add(right).setPosition(5.0, 0.25);
            movables.add(right).setVelocity(-1.0, 0.0);
            collidables.add(right).setSize(0.5, 0.5);
            world.flush();
            final List<String> expected = new ArrayList<>();
            double xLeft = -5.0;
            double xRight = 5.0;
            boolean overlapping = false;
            for (int i = 1; i <= 6 * rate; i++)
            {
                xLeft += 2.0 * step;
                xRight += -1.0 * step;
                final boolean now = new Box(xLeft, 0.0, 1.0, 1.0).overlaps(new Box(xRight, 0.25, 0.5, 0.5));
                if (now != overlapping)
                {
                    expected.add((now ? "enter " : "exit ") + i);
                }
                overlapping = now;
            }

            for (current[0] = 1; current[0] <= 6 * rate; current[0]++)
            {
                world.update(step);
            }

            assertEquals(2, expected.size());
            assertEquals(expected, events);

            movables.get(left).setVelocity(0.0, 0.0);
            transformables.get(left).setPosition(transformables.get(right).getX(), 0.0);
            world.update(step);
            world.remove(right);
            world.flush();
            world.update(step);

            assertEquals(4, events.size());
            assertTrue(events.get(2).startsWith("enter"));
            assertTrue(events.get(3).startsWith("exit"));
            assertEquals(0, collision.getPairCount());
        }
    }

    /**
     * A new or reset jumpable has no impulse, is not grounded, has a coyote time and a jump buffer of 0.1 s, a cut
     * factor of 0.5 and no variable height; invalid values are refused (JumpableTest).
     */
    @Test
    public void testJumpableResetState()
    {
        final Jumpable jumpable = Jumpable.TYPE.create();
        jumpable.setImpulse(7.5);
        jumpable.setGrounded(true);
        jumpable.setCoyoteTime(0.2);
        jumpable.setCutFactor(1.0);
        jumpable.setVariableHeight(true);
        Jumpable.TYPE.reset(jumpable);

        assertEquals(0.0, jumpable.getImpulse(), 0.0);
        assertFalse(jumpable.isGrounded());
        assertEquals(0.1, jumpable.getCoyoteTime(), 0.0);
        assertEquals(0.1, jumpable.getJumpBuffer(), 0.0);
        assertEquals(0.5, jumpable.getCutFactor(), 0.0);
        assertFalse(jumpable.isVariableHeight());
        assertThrows(IllegalArgumentException.class, () -> jumpable.setImpulse(-1.0));
        assertThrows(IllegalArgumentException.class, () -> jumpable.setCutFactor(1.5));
    }

    /**
     * At every step duration, an object falling under gravity lands exactly on a tile floor, grounded, its vertical
     * velocity zeroed; walking right it is stopped exactly by a wall, its horizontal velocity zeroed; moving up it is
     * stopped exactly under a ceiling, not grounded (TileCollisionTest).
     */
    @Test
    public void testTilePushOut()
    {
        final Box[] tiles = new Box[19];
        for (int i = 0; i < 16; i++)
        {
            tiles[i] = new Box(i + 0.5, 0.5, 1.0, 1.0);
        }
        tiles[16] = new Box(10.5, 1.5, 1.0, 1.0);
        tiles[17] = new Box(10.5, 2.5, 1.0, 1.0);
        tiles[18] = new Box(4.5, 6.5, 4.0, 1.0);
        final ShapeQuery ground = new ShapeQuery()
        {
            @Override
            public int query(Box area, Box[] results)
            {
                int count = 0;
                for (final Box tile : tiles)
                {
                    if (tile.overlaps(area))
                    {
                        if (count < results.length)
                        {
                            results[count].set(tile);
                        }
                        count++;
                    }
                }
                return count;
            }
        };
        final int[] rates = {30, 60, 120};
        for (final int rate : rates)
        {
            final double step = 1.0 / rate;
            final World world = new World();
            final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
            final TraitStorage<Movable> movables = world.register(Movable.TYPE);
            final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
            final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
            final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
            world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
            world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
            world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
            world.addSystem(new CollisionSystem(world, transformables, collidables, movables, jumpables, ground),
                            CollisionSystem.SLOT);
            final long walker = world.create();
            final Transformable transformable = transformables.add(walker);
            transformable.setPosition(2.5, 3.0);
            transformable.setPreviousPosition(2.5, 3.0);
            movables.add(walker);
            gravities.add(walker).setAcceleration(-9.81);
            collidables.add(walker).setSize(0.5, 0.5);
            jumpables.add(walker);
            final long climber = world.create();
            final Transformable climbing = transformables.add(climber);
            climbing.setPosition(4.5, 5.0);
            climbing.setPreviousPosition(4.5, 5.0);
            movables.add(climber).setVelocity(0.0, 6.0);
            collidables.add(climber).setSize(0.5, 0.5);
            jumpables.add(climber).setGrounded(true);
            world.flush();

            for (int i = 0; i < rate * 2; i++)
            {
                world.update(step);
            }

            assertEquals(1.25, transformable.getY(), 0.0);
            assertEquals(0.0, movables.get(walker).getVelocityY(), 0.0);
            assertTrue(jumpables.get(walker).isGrounded());
            assertEquals(5.75, climbing.getY(), 0.0);
            assertEquals(0.0, movables.get(climber).getVelocityY(), 0.0);
            assertFalse(jumpables.get(climber).isGrounded());

            movables.get(walker).setVelocity(2.0, 0.0);
            for (int i = 0; i < rate * 5; i++)
            {
                world.update(step);
            }

            assertEquals(9.75, transformable.getX(), 0.0);
            assertEquals(1.25, transformable.getY(), 0.0);
            assertEquals(0.0, movables.get(walker).getVelocityX(), 0.0);
            assertTrue(jumpables.get(walker).isGrounded());
        }
    }

    /**
     * A one-way platform holds an object falling onto its top and lets an object rise through it from below, which
     * then lands on it (ADR-0132, PlatformCollisionTest).
     */
    @Test
    public void testPlatforms()
    {
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
        final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
        final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        final CollisionSystem collision = new CollisionSystem(world,
                                                              transformables,
                                                              collidables,
                                                              movables,
                                                              jumpables,
                                                              boxes(new Box(8.0, 0.5, 16.0, 1.0)));
        collision.setPlatformQuery(boxes(new Box(5.0, 3.5, 4.0, 1.0)));
        world.addSystem(collision, CollisionSystem.SLOT);
        final double[][] starts =
        {
            {
                4.5, 6.0, 0.0
            },
            {
                5.5, 1.25, 9.0
            }
        };
        final long[] ids = new long[starts.length];
        for (int i = 0; i < starts.length; i++)
        {
            ids[i] = world.create();
            final Transformable transformable = transformables.add(ids[i]);
            transformable.setPosition(starts[i][0], starts[i][1]);
            transformable.setPreviousPosition(starts[i][0], starts[i][1]);
            movables.add(ids[i]).setVelocity(0.0, starts[i][2]);
            gravities.add(ids[i]).setAcceleration(-9.81);
            collidables.add(ids[i]).setSize(0.5, 0.5);
            jumpables.add(ids[i]);
        }
        world.flush();

        for (int i = 0; i < 120; i++)
        {
            world.update(1.0 / 60.0);
        }

        for (final long id : ids)
        {
            assertEquals(4.25, transformables.get(id).getY(), 0.0);
            assertTrue(jumpables.get(id).isGrounded());
        }
        assertTrue(collision.getPlatformQuery() != null);
    }

    /**
     * A walker crosses a hill of slopes, up a slope of 45 degrees onto a plateau and down another one, grounded at
     * every step and never stopped, its feet on the surface on the slopes; a falling object lands on a slope (ADR-0263,
     * SlopeCollisionTest).
     */
    @Test
    public void testSlopeCollision()
    {
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
        final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
        final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        final CollisionSystem collision = new CollisionSystem(world,
                                                              transformables,
                                                              collidables,
                                                              movables,
                                                              jumpables,
                                                              boxes(new Box(8.0, 0.5, 16.0, 1.0),
                                                                    new Box(5.0, 1.5, 2.0, 1.0)));
        final Slope rise = new Slope(3.5, 1.5, 1.0, 1.0, 0.0, 1.0);
        final Slope fall = new Slope(6.5, 1.5, 1.0, 1.0, 1.0, 0.0);
        collision.setSlopeQuery((area, results) ->
        {
            int count = 0;
            for (final Slope slope : new Slope[]
            {
                rise, fall
            })
            {
                if (slope.overlaps(area))
                {
                    if (count < results.length)
                    {
                        results[count].set(slope);
                    }
                    count++;
                }
            }
            return count;
        });
        world.addSystem(collision, CollisionSystem.SLOT);
        final double[][] starts =
        {
            {
                1.5, 1.25, 2.0
            },
            {
                3.5, 4.0, 0.0
            }
        };
        final long[] ids = new long[starts.length];
        for (int i = 0; i < starts.length; i++)
        {
            ids[i] = world.create();
            final Transformable transformable = transformables.add(ids[i]);
            transformable.setPosition(starts[i][0], starts[i][1]);
            transformable.setPreviousPosition(starts[i][0], starts[i][1]);
            movables.add(ids[i]).setVelocity(starts[i][2], 0.0);
            gravities.add(ids[i]).setAcceleration(-9.81);
            collidables.add(ids[i]).setSize(0.5, 0.5);
            jumpables.add(ids[i]);
        }
        world.flush();
        final Transformable walker = transformables.get(ids[0]);

        boolean climbed = false;
        for (int i = 0; i < 180; i++)
        {
            world.update(1.0 / 60.0);
            assertTrue(jumpables.get(ids[0]).isGrounded());
            assertEquals(2.0, movables.get(ids[0]).getVelocityX(), 0.0);
            final double x = walker.getX();
            if (x > 3.0 && x < 3.75)
            {
                assertEquals(rise.getSurfaceY(x), walker.getY() - 0.25, 1.0E-9);
                climbed = true;
            }
        }

        assertTrue(climbed);
        assertEquals(7.5, walker.getX(), 1.0E-9);
        assertEquals(1.25, walker.getY(), 1.0E-9);
        assertEquals(1.75, transformables.get(ids[1]).getY(), 1.0E-9);
        assertTrue(jumpables.get(ids[1]).isGrounded());
        assertTrue(collision.getSlopeQuery() != null);
    }

    /**
     * An object rising under two ceiling cells reports the cell nearest to its center on its top side, then lands and
     * reports its floor cell; the side of a contact is told from the previous boxes (ADR-0136, TileContactTest,
     * ContactSideTest).
     */
    @Test
    public void testTileContactsAndSide()
    {
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
        final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
        final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        final CollisionSystem collision = new CollisionSystem(world,
                                                              transformables,
                                                              collidables,
                                                              movables,
                                                              jumpables,
                                                              boxes(new Box(8.0, 0.5, 16.0, 1.0),
                                                                    new Box(4.5, 4.5, 1.0, 1.0),
                                                                    new Box(5.5, 4.5, 1.0, 1.0)));
        final List<String> contacts = new ArrayList<>();
        collision.addTileContactListener((object, side, shape) -> contacts.add(side + " " + shape.getX()));
        world.addSystem(collision, CollisionSystem.SLOT);
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(5.2, 1.25);
        transformable.setPreviousPosition(5.2, 1.25);
        movables.add(id).setVelocity(0.0, 8.0);
        gravities.add(id).setAcceleration(-9.81);
        collidables.add(id).setSize(0.5, 0.5);
        jumpables.add(id);
        world.flush();

        for (int i = 0; i < 120; i++)
        {
            world.update(1.0 / 60.0);
        }

        assertEquals("CEILING 5.5", contacts.get(0));
        assertEquals("FLOOR 8.0", contacts.get(1));

        final Transformable other = new Transformable();
        other.setPreviousPosition(5.2, 0.0);
        assertEquals(ContactSide.ABOVE, ContactSide.of(transformable, collidables.get(id), other,
                                                       collidables.get(id), 0.0));
        other.setPreviousPosition(6.0, transformable.getPreviousY());
        assertEquals(ContactSide.LEFT, ContactSide.of(transformable, collidables.get(id), other,
                                                      collidables.get(id), 0.0));
    }

    /**
     * A wall on the left of a cell only stops a mover walking right into it and lets one walking left go through; a
     * ceiling only stops a jump from below and lets a mover fall through it from above, at 30, 60 and 120 steps per
     * second, the contacts reported (REQ-MAP-021, REQ-STD-023, ADR-0424, SideCollisionTest).
     */
    @Test
    public void testSidedCells()
    {
        for (final double step : new double[]
        {
            1.0 / 30.0, 1.0 / 60.0, 1.0 / 120.0
        })
        {
            final World world = new World();
            final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
            final TraitStorage<Movable> movables = world.register(Movable.TYPE);
            final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
            final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
            final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
            world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
            world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
            world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
            final CollisionSystem collision = new CollisionSystem(world,
                                                                  transformables,
                                                                  collidables,
                                                                  movables,
                                                                  jumpables,
                                                                  boxes(new Box(8.0, 0.5, 16.0, 1.0)));
            collision.setSideQuery(sides(new SidedBox(10.5, 1.5, 1.0, 1.0, TileSides.LEFT),
                                         new SidedBox(5.5, 3.5, 1.0, 1.0, TileSides.BOTTOM)));
            final List<String> contacts = new ArrayList<>();
            collision.addTileContactListener((object, side, shape) -> contacts.add(object
                                                                                  + " "
                                                                                  + side
                                                                                  + " "
                                                                                  + shape.getX()
                                                                                  + " "
                                                                                  + shape.getY()));
            world.addSystem(collision, CollisionSystem.SLOT);
            final long right = walker(world, transformables, movables, gravities, collidables, jumpables, 8.0, 3.0);
            final long left = walker(world, transformables, movables, gravities, collidables, jumpables, 12.0, -3.0);
            final long jumping = walker(world, transformables, movables, gravities, collidables, jumpables, 5.5, 0.0);
            movables.get(jumping).setVelocity(0.0, 9.0);
            final long falling = walker(world, transformables, movables, gravities, collidables, jumpables, 5.25, 0.0);
            transformables.get(falling).setPosition(5.25, 5.25);
            transformables.get(falling).setPreviousPosition(5.25, 5.25);
            double highest = 0.0;

            for (int i = 0; i < Math.round(2.0 / step); i++)
            {
                world.update(step);
                highest = Math.max(highest, transformables.get(jumping).getY() - 0.25);
            }

            assertEquals(9.75, transformables.get(right).getX(), 1.0E-9);
            assertEquals(0.0, movables.get(right).getVelocityX(), 0.0);
            assertEquals(1.25, transformables.get(right).getY(), 1.0E-9);
            assertTrue(contacts.toString(), contacts.contains(right + " RIGHT 10.5 1.5"));
            assertFalse(contacts.toString(), contacts.contains(left + " LEFT 10.5 1.5"));
            assertEquals(-3.0, movables.get(left).getVelocityX(), 0.0);
            assertTrue(transformables.get(left).getX() < 10.0 - 0.25 - 3.0 * 0.5);
            assertEquals(2.5, highest, 1.0E-9);
            assertTrue(contacts.toString(), contacts.contains(jumping + " CEILING 5.5 3.5"));
            assertEquals(1.25, transformables.get(jumping).getY(), 1.0E-9);
            assertEquals(1.25, transformables.get(falling).getY(), 1.0E-9);
            assertTrue(jumpables.get(falling).isGrounded());
            assertFalse(contacts.toString(), contacts.contains(falling + " FLOOR 5.5 3.5"));
            assertTrue(collision.getSideQuery() != null);
        }
    }

    /**
     * A walker climbs a slope of 2 for 1 onto a flat top and goes down another one, at 30, 60 and 120 steps per
     * second and back, grounded at every step, never stopped, its feet on the surface within {@code 1e-9} m
     * (REQ-MAP-022, REQ-STD-023, ADR-0424, SteepSlopeCollisionTest).
     */
    @Test
    public void testSteepSlope()
    {
        final Slope[] hills =
        {
            new Slope(4.5, 1.5, 1.0, 1.0, 0.0, 2.0), new Slope(4.5, 2.5, 1.0, 1.0, -1.0, 1.0),
            new Slope(5.5, 2.5, 1.0, 1.0, 1.0, 1.0), new Slope(6.5, 2.5, 1.0, 1.0, 1.0, 1.0),
            new Slope(7.5, 2.5, 1.0, 1.0, 1.0, 1.0), new Slope(8.5, 2.5, 1.0, 1.0, 1.0, -1.0),
            new Slope(8.5, 1.5, 1.0, 1.0, 2.0, 0.0)
        };
        for (final double step : new double[]
        {
            1.0 / 30.0, 1.0 / 60.0, 1.0 / 120.0
        })
        {
            final World world = new World();
            final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
            final TraitStorage<Movable> movables = world.register(Movable.TYPE);
            final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
            final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
            final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
            world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
            world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
            world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
            final CollisionSystem collision = new CollisionSystem(world,
                                                                  transformables,
                                                                  collidables,
                                                                  movables,
                                                                  jumpables,
                                                                  boxes(new Box(8.0, 0.5, 16.0, 1.0)));
            collision.setSlopeQuery(slopes(hills));
            world.addSystem(collision, CollisionSystem.SLOT);
            final long id = walker(world, transformables, movables, gravities, collidables, jumpables, 1.0, 3.0);

            walk(world, transformables, movables, jumpables, hills, id, 3.0, 12.0, step);
            movables.get(id).setVelocity(-3.0, 0.0);
            walk(world, transformables, movables, jumpables, hills, id, -3.0, 1.0, step);
        }
    }

    /**
     * Walks a walker to a limit: at each step grounded, never stopped on X, its feet on the floor under it.
     *
     * @param world The world.
     * @param transformables The transformables.
     * @param movables The movables.
     * @param jumpables The jumpables.
     * @param hills The slopes.
     * @param id The walker.
     * @param velocity Its horizontal velocity, in meters per second.
     * @param limit The X to pass.
     * @param step The step, in seconds.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private static void walk(World world,
                             TraitStorage<Transformable> transformables,
                             TraitStorage<Movable> movables,
                             TraitStorage<Jumpable> jumpables,
                             Slope[] hills,
                             long id,
                             double velocity,
                             double limit,
                             double step)
    {
        final Transformable walker = transformables.get(id);
        int steps = 0;
        while (velocity > 0.0 ? walker.getX() < limit : walker.getX() > limit)
        {
            final double before = walker.getX();
            world.update(step);
            final double x = walker.getX();
            assertTrue("Not grounded at step " + steps + ", x " + x, jumpables.get(id).isGrounded());
            assertEquals("Stopped at step " + steps, velocity, movables.get(id).getVelocityX(), 0.0);
            assertEquals("Stopped at step " + steps, velocity * step, x - before, 1.0E-12);
            assertEquals("Off the floor at step " + steps + ", x " + x,
                         floor(hills, x),
                         walker.getY() - 0.25,
                         1.0E-9);
            steps++;
        }
        assertTrue(steps > 0);
    }

    /**
     * Returns the floor under a point: the highest surface of the slopes that have a floor there, the solid floor
     * under them.
     *
     * @param hills The slopes.
     * @param x The horizontal coordinate, in meters.
     * @return The floor, in meters.
     */
    private static double floor(Slope[] hills, double x)
    {
        double floor = 1.0;
        for (final Slope slope : hills)
        {
            if (x >= slope.getMinX() && x <= slope.getMaxX() && slope.hasFloor(x))
            {
                floor = Math.max(floor, slope.getSurfaceY(x));
            }
        }
        return floor;
    }

    /**
     * The ground probe finds the floor of each foot with its kind, height and marks: a flat floor, a marked floor, an
     * edge with one foot, a gap, a slope of 2 for 1, a sided top, and a sided cell that is not a top (REQ-STD-023,
     * ADR-0424, GroundProbeTest).
     */
    @Test
    public void testGroundProbe()
    {
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
        final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
        final CollisionSystem collision = new CollisionSystem(world,
                                                              transformables,
                                                              collidables,
                                                              movables,
                                                              jumpables,
                                                              boxes(floorCells()));
        collision.setSideQuery(sides(new SidedBox(24.5, 1.5, 1.0, 1.0, TileSides.TOP),
                                     new SidedBox(26.5, 1.5, 1.0, 1.0, TileSides.LEFT)));
        collision.setSlopeQuery(slopes(new Slope(20.5, 1.5, 1.0, 1.0, 0.0, 2.0)));
        collision.setMarkQuery(new MarkQuery()
        {
            @Override
            public int getMarks(double x, double y)
            {
                return x >= 2.0 && x < 3.0 && y >= 0.0 && y < 1.0 ? 1 << 3 : 0;
            }

            @Override
            public int query(Box area, int mask, Box[] results)
            {
                return 0;
            }
        });
        final GroundProbe probe = new GroundProbe(collision);
        final GroundContact contact = new GroundContact();

        probe.probe(4.5, 1.0, 0.5, 0.25, 0.25, contact);
        assertFoot(contact, GroundContact.BOTH, GroundKind.SOLID, 1.0, 0, GroundKind.SOLID, 1.0, 0);
        probe.probe(2.5, 1.1, 0.5, 0.25, 0.25, contact);
        assertFoot(contact, GroundContact.BOTH, GroundKind.SOLID, 1.0, 8, GroundKind.SOLID, 1.0, 8);
        probe.probe(15.9, 1.0, 0.5, 0.25, 0.25, contact);
        assertFoot(contact, GroundContact.LEFT, GroundKind.SOLID, 1.0, 0, GroundKind.NONE, 0.0, 0);
        probe.probe(18.0, 1.0, 0.5, 0.25, 0.25, contact);
        assertFoot(contact, GroundContact.NONE, GroundKind.NONE, 0.0, 0, GroundKind.NONE, 0.0, 0);
        probe.probe(20.5, 1.75, 0.5, 0.25, 0.25, contact);
        assertFoot(contact, GroundContact.BOTH, GroundKind.SLOPE, 1.5, 0, GroundKind.SLOPE, 2.0, 0);
        probe.probe(24.5, 2.0, 0.5, 0.25, 0.25, contact);
        assertFoot(contact, GroundContact.BOTH, GroundKind.SIDE, 2.0, 0, GroundKind.SIDE, 2.0, 0);
        probe.probe(26.5, 2.0, 0.5, 0.25, 0.25, contact);
        assertEquals(GroundContact.NONE, contact.getFeet());
        assertThrows(IllegalArgumentException.class, () -> probe.probe(Double.NaN, 1.0, 0.5, 0.25, 0.25, contact));
    }

    /**
     * Returns the floor of the probe test as cells of 1 m: columns 0 to 15 of row 0, each cell found at its center.
     *
     * @return The cells.
     */
    private static Box[] floorCells()
    {
        final Box[] cells = new Box[16];
        for (int tx = 0; tx < cells.length; tx++)
        {
            cells[tx] = new Box(tx + 0.5, 0.5, 1.0, 1.0);
        }
        return cells;
    }

    /**
     * Checks the result of a probe.
     *
     * @param contact The result.
     * @param feet The expected feet.
     * @param left The expected kind of the left foot.
     * @param leftHeight The expected height of the left foot.
     * @param leftMarks The expected marks of the left foot.
     * @param right The expected kind of the right foot.
     * @param rightHeight The expected height of the right foot.
     * @param rightMarks The expected marks of the right foot.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private static void assertFoot(GroundContact contact,
                                   int feet,
                                   GroundKind left,
                                   double leftHeight,
                                   int leftMarks,
                                   GroundKind right,
                                   double rightHeight,
                                   int rightMarks)
    {
        assertEquals(contact.toString(), feet, contact.getFeet());
        assertEquals(contact.toString(), left, contact.getKind(GroundContact.LEFT));
        assertEquals(contact.toString(), right, contact.getKind(GroundContact.RIGHT));
        if (left != GroundKind.NONE)
        {
            assertEquals(contact.toString(), leftHeight, contact.getHeight(GroundContact.LEFT), 1.0E-12);
        }
        if (right != GroundKind.NONE)
        {
            assertEquals(contact.toString(), rightHeight, contact.getHeight(GroundContact.RIGHT), 1.0E-12);
        }
        assertEquals(contact.toString(), leftMarks, contact.getMarks(GroundContact.LEFT));
        assertEquals(contact.toString(), rightMarks, contact.getMarks(GroundContact.RIGHT));
    }

    /**
     * Creates a walker with gravity standing on the floor at a horizontal coordinate.
     *
     * @param world The world.
     * @param transformables The transformables.
     * @param movables The movables.
     * @param gravities The gravities.
     * @param collidables The collidables.
     * @param jumpables The jumpables.
     * @param x The horizontal coordinate of its center, in meters.
     * @param velocity Its horizontal velocity, in meters per second.
     * @return The object, flushed.
     */
    // CHECKSTYLE IGNORE LINE: ParameterNumber
    private static long walker(World world,
                               TraitStorage<Transformable> transformables,
                               TraitStorage<Movable> movables,
                               TraitStorage<Gravity> gravities,
                               TraitStorage<Collidable> collidables,
                               TraitStorage<Jumpable> jumpables,
                               double x,
                               double velocity)
    {
        final long id = world.create();
        final Transformable transformable = transformables.add(id);
        transformable.setPosition(x, 1.25);
        transformable.setPreviousPosition(x, 1.25);
        movables.add(id).setVelocity(velocity, 0.0);
        gravities.add(id).setAcceleration(-9.81);
        collidables.add(id).setSize(0.5, 0.5);
        jumpables.add(id);
        world.flush();
        return id;
    }

    /**
     * Returns a slope query over fixed slopes.
     *
     * @param hills The slopes.
     * @return The query.
     */
    private static SlopeQuery slopes(Slope... hills)
    {
        return (area, results) ->
        {
            int count = 0;
            for (final Slope slope : hills)
            {
                if (slope.overlaps(area))
                {
                    if (count < results.length)
                    {
                        results[count].set(slope);
                    }
                    count++;
                }
            }
            return count;
        };
    }

    /**
     * Returns a side query over fixed sided cells.
     *
     * @param cells The sided cells.
     * @return The query.
     */
    private static SideQuery sides(SidedBox... cells)
    {
        return (area, results) ->
        {
            int count = 0;
            for (final SidedBox cell : cells)
            {
                if (cell.overlaps(area))
                {
                    if (count < results.length)
                    {
                        results[count].set(cell);
                    }
                    count++;
                }
            }
            return count;
        };
    }

    /**
     * Returns a shape query over fixed boxes.
     *
     * @param shapes The boxes.
     * @return The query.
     */
    private static ShapeQuery boxes(Box... shapes)
    {
        return (area, results) ->
        {
            int count = 0;
            for (final Box shape : shapes)
            {
                if (shape.overlaps(area))
                {
                    if (count < results.length)
                    {
                        results[count].set(shape);
                    }
                    count++;
                }
            }
            return count;
        };
    }

    /**
     * At every step duration, an object resting on a tile floor jumps on a press, its vertical velocity replaced by
     * the impulse then accelerated by the gravity of the step, and no longer grounded; with the variable height on, an
     * early release while ascending halves the upward velocity (JumpSystemTest).
     */
    @Test
    public void testJumpAndCut()
    {
        final Box floor = new Box(8.0, 0.5, 16.0, 1.0);
        final ShapeQuery ground = new ShapeQuery()
        {
            @Override
            public int query(Box area, Box[] results)
            {
                if (floor.overlaps(area))
                {
                    if (results.length > 0)
                    {
                        results[0].set(floor);
                    }
                    return 1;
                }
                return 0;
            }
        };
        final int[] rates = {30, 60, 120};
        for (final int rate : rates)
        {
            final double step = 1.0 / rate;
            final World world = new World();
            final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
            final TraitStorage<Movable> movables = world.register(Movable.TYPE);
            final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
            final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
            final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
            world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
            world.addSystem(new JumpSystem(world, movables, jumpables), JumpSystem.SLOT);
            world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
            world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
            world.addSystem(new CollisionSystem(world, transformables, collidables, movables, jumpables, ground),
                            CollisionSystem.SLOT);
            final long id = world.create();
            final Transformable transformable = transformables.add(id);
            transformable.setPosition(2.5, 1.25);
            transformable.setPreviousPosition(2.5, 1.25);
            transformable.setSize(0.5, 0.5);
            movables.add(id);
            gravities.add(id).setAcceleration(-9.81);
            collidables.add(id).setSize(0.5, 0.5);
            final Jumpable jumpable = jumpables.add(id);
            jumpable.setImpulse(8.0);
            jumpable.setVariableHeight(true);
            world.flush();
            world.update(step);
            world.update(step);
            assertTrue(jumpable.isGrounded());

            jumpable.setJumpHeld(true);
            world.update(step);
            assertEquals(8.0 + -9.81 * step, movables.get(id).getVelocityY(), 0.0);
            assertFalse(jumpable.isGrounded());
            world.update(step);
            world.update(step);
            final double ascending = movables.get(id).getVelocityY();
            jumpable.setJumpHeld(false);
            world.update(step);
            assertEquals(ascending * 0.5 + -9.81 * step, movables.get(id).getVelocityY(), 0.0);

            while (!jumpable.isGrounded())
            {
                world.update(step);
            }
            assertEquals(1.25, transformable.getY(), 0.0);
            world.update(step);
            assertEquals(0.0, movables.get(id).getVelocityY(), 0.0);
        }
    }

    /**
     * At every step duration, with the grounded flag set by the game: a press at the third step in the air jumps with
     * a coyote time of three steps and a half, a press at the fourth does not; a press three steps before the ground
     * jumps on it with a jump buffer of three steps and a half, a press four steps before does not; a press in the air
     * after a jump does not jump again (JumpSystemTest).
     */
    @Test
    public void testCoyoteAndBuffer()
    {
        final int[] rates = {30, 60, 120};
        for (final int rate : rates)
        {
            final double step = 1.0 / rate;
            for (int air = 3; air <= 4; air++)
            {
                assertEquals(air == 3, jumpCase(step, 3.5 * step, 0.0, true, air));
                assertEquals(air == 3, jumpCase(step, 0.0, 3.5 * step, false, air));
            }
        }
    }

    /**
     * Plays one coyote or buffer case with {@code JumpSystem} alone and tells whether it jumped.
     *
     * @param step The step, in seconds.
     * @param coyoteTime The coyote time, in seconds.
     * @param jumpBuffer The jump buffer, in seconds.
     * @param coyote {@code true} for the coyote case: grounded, then in the air and pressing; {@code false} for the
     *            buffer case: pressing in the air, then grounded.
     * @param steps The steps in the air before the press (coyote), or from the press to the ground (buffer).
     * @return {@code true} if the case jumped.
     */
    private static boolean jumpCase(double step, double coyoteTime, double jumpBuffer, boolean coyote, int steps)
    {
        final World world = new World();
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
        world.addSystem(new JumpSystem(world, movables, jumpables), JumpSystem.SLOT);
        final long id = world.create();
        movables.add(id);
        final Jumpable jumpable = jumpables.add(id);
        jumpable.setImpulse(8.0);
        jumpable.setCoyoteTime(coyoteTime);
        jumpable.setJumpBuffer(jumpBuffer);
        world.flush();
        jumpable.setGrounded(coyote);
        world.update(step);
        jumpable.setGrounded(false);
        if (coyote)
        {
            for (int i = 1; i < steps; i++)
            {
                world.update(step);
            }
            jumpable.setJumpHeld(true);
            world.update(step);
        }
        else
        {
            jumpable.setJumpHeld(true);
            world.update(step);
            for (int i = 1; i < steps; i++)
            {
                world.update(step);
            }
            jumpable.setGrounded(true);
            world.update(step);
        }
        final boolean jumped = Double.compare(movables.get(id).getVelocityY(), 8.0) == 0;
        assertFalse(jumpable.isGrounded() && jumped);
        jumpable.setGrounded(false);
        movables.get(id).setVelocity(0.0, 1.0);
        jumpable.setJumpHeld(false);
        world.update(step);
        jumpable.setJumpHeld(true);
        world.update(step);
        assertEquals("No double jump in the air", 1.0, movables.get(id).getVelocityY(), 0.0);
        return jumped;
    }

    /**
     * A loop of {@code Track} (radius 1.75, a full turn to the left, then a run-up and a run-out of 3 m): its length,
     * the point, the angle and the direction at every eighth of the loop, and its first crossings, against the values
     * computed on the JVM (TrackTest.testLoop, testCrossArc, testCrossFirst; REQ-STD-022, ADR-0312). Tolerance 1e-9,
     * the JVM test uses 1e-12 on coordinates of the order of 1.
     */
    @Test
    public void testTrackLoop()
    {
        final double tolerance = 1e-9;
        final double[] expectedX =
        {
            0.0, 1.237436867076458, 1.75, 1.2374368670764582, 0.0, -1.237436867076458, -1.75, -1.2374368670764582, 0.0
        };
        final double[] expectedY =
        {
            0.0, 0.5125631329235418, 1.75, 2.987436867076458, 3.5, 2.9874368670764584, 1.75, 0.512563132923542, 0.0
        };
        final Track loop = new Track(0.0, 0.0, 0.0).arc(1.75, 360.0);
        final double length = loop.getLength();

        assertEquals(10.995574287564276, length, tolerance);
        for (int i = 0; i < expectedX.length; i++)
        {
            final double distance = length * i / 8.0;
            assertEquals(expectedX[i], loop.getX(distance), tolerance);
            assertEquals(expectedY[i], loop.getY(distance), tolerance);
            assertEquals(i * 45.0 % 360.0, loop.getAngle(distance), tolerance);
            assertEquals(Math.cos(Math.toRadians(i * 45.0)), loop.getDirectionX(distance), tolerance);
            assertEquals(Math.sin(Math.toRadians(i * 45.0)), loop.getDirectionY(distance), tolerance);
        }
        assertEquals(0.0, loop.cross(0.0, 3.0, 0.0, -1.0), tolerance);
        assertEquals(2.748893571891069, loop.cross(0.5, 1.75, 10.0, 1.75), tolerance);
        assertEquals(5.497787143782138, loop.cross(0.0, 1.75, 0.0, 5.0), tolerance);
        assertEquals(Track.NO_CROSSING, loop.cross(0.0, 3.0, 0.0, 2.9), 0.0);

        final Track chain = new Track(-3.0, 0.0, 0.0).line(3.0).arc(1.75, 360.0).line(3.0);

        assertEquals(16.995574287564274, chain.getLength(), tolerance);
        assertEquals(-1.5, chain.getX(1.5), tolerance);
        assertEquals(1.75, chain.getX(5.7488935718910685), tolerance);
        assertEquals(1.75, chain.getY(5.7488935718910685), tolerance);
        assertEquals(3.5, chain.getY(8.497787143782137), tolerance);
        assertEquals(180.0, chain.getAngle(8.497787143782137), tolerance);
        assertEquals(3.0, chain.getX(chain.getLength()), tolerance);
        assertEquals(4.064429763092867, chain.cross(1.0, 1.0, 1.0, -1.0), tolerance);
        assertEquals(3.0, chain.cross(0.0, 1.0, 0.0, -1.0), tolerance);
        assertEquals(Track.NO_CROSSING, chain.cross(0.0, 1.0, 0.0, 2.0), 0.0);
    }
}
