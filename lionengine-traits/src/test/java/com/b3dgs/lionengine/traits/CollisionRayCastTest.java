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
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BroadPhase;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.Ray;
import com.b3dgs.lionengine.physics.RayHit;

/**
 * Tests of the ray cast of {@link CollisionSystem}: the nearest object against a brute-force test of every object on
 * random scenes of boxes and circles at three cell sizes, the mask, the triggers, the ties, the objects of the last
 * step, a long ray and the refusals (REQ-STD-015, ADR-0210).
 */
final class CollisionRayCastTest
{
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Side of the random scenes, in meters. */
    private static final double SIDE = 30.0;

    /** The world. */
    private final World world = new World();
    /** The transformables. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The collidables. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The collision system. */
    private CollisionSystem collision;

    /**
     * Adds the collision system.
     *
     * @param cellSize The cell size, in meters.
     */
    private void addCollision(double cellSize)
    {
        collision = new CollisionSystem(world, transformables, collidables, cellSize, new TraitStorage<?>[0]);
        world.addSystem(collision, CollisionSystem.SLOT);
    }

    /**
     * Creates an object with a box, and flushes.
     *
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     * @param width The box width, in meters.
     * @param height The box height, in meters.
     * @return The object.
     */
    private long box(double x, double y, double width, double height)
    {
        final long id = world.create();
        transformables.add(id).setPosition(x, y);
        collidables.add(id).setSize(width, height);
        world.flush();
        return id;
    }

    /**
     * Creates an object with a circle, and flushes.
     *
     * @param x The center X, in meters.
     * @param y The center Y, in meters.
     * @param radius The radius, in meters.
     * @return The object.
     */
    private long circle(double x, double y, double radius)
    {
        final long id = world.create();
        transformables.add(id).setPosition(x, y);
        collidables.add(id).setRadius(radius);
        world.flush();
        return id;
    }

    /**
     * Random scenes of boxes and circles on random layers, some triggers, at three cell sizes: each cast gives the
     * object and the hit of the brute-force test of every object, nearest first and the lower ID on a tie.
     *
     * @param cellSize The cell size, in meters.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        0.5, 2.0, 8.0
    })
    void testAgainstBruteForce(double cellSize)
    {
        addCollision(cellSize);
        final RandomSource random = new RandomSource(0x5241_5953L);
        final long[] ids = new long[200];
        for (int i = 0; i < ids.length; i++)
        {
            final double x = random.nextDouble() * SIDE;
            final double y = random.nextDouble() * SIDE;
            if (random.nextInt(2) == 0)
            {
                ids[i] = circle(x, y, random.nextDouble() * 1.5);
            }
            else
            {
                ids[i] = box(x, y, random.nextDouble() * 3.0, random.nextDouble() * 3.0);
            }
            collidables.get(ids[i]).setLayer(1 << random.nextInt(3));
            collidables.get(ids[i]).setTrigger(random.nextInt(8) == 0);
            collidables.get(ids[i]).setOffset(random.nextDouble() - 0.5, random.nextDouble() - 0.5);
        }
        // Two equal boxes on the same place: a tie on every ray meeting them.
        box(15.0, 15.0, 1.0, 1.0);
        box(15.0, 15.0, 1.0, 1.0);
        world.update(STEP);
        final RayHit hit = new RayHit();
        final RayHit expected = new RayHit();

        for (int r = 0; r < 2000; r++)
        {
            final double x = random.nextDouble() * SIDE;
            final double y = random.nextDouble() * SIDE;
            final double dx = (random.nextDouble() * 2.0 - 1.0) * SIDE;
            final double dy = (random.nextDouble() * 2.0 - 1.0) * SIDE;
            final int mask = random.nextInt(8);
            hit.set(1.0, 0.0, 0.0, 0.0, 0.0);
            expected.set(1.0, 0.0, 0.0, 0.0, 0.0);

            final long id = collision.castRay(x, y, dx, dy, mask, hit);

            final String ray = x + ", " + y + ", " + dx + ", " + dy + ", mask " + mask;
            assertEquals(bruteForce(x, y, dx, dy, mask, expected), id, ray);
            assertEquals(expected.toString(), hit.toString(), ray);
        }
    }

    /**
     * Two objects met at the same fraction: the lower ID, whatever their order of creation in the cells.
     */
    @Test
    void testTie()
    {
        addCollision(BroadPhase.DEFAULT_CELL_SIZE);
        final long first = circle(3.5, 0.0, 0.5);
        final long second = box(3.5, 0.0, 1.0, 4.0);
        final RayHit hit = new RayHit();
        world.update(STEP);

        assertEquals(first, collision.castRay(0.0, 0.0, 6.0, 0.0, Collidable.ALL_LAYERS, hit));
        assertEquals(0.5, hit.getFraction());
        assertEquals(-1.0, hit.getNormalX());
        assertEquals(second, collision.castRay(0.0, 1.0, 6.0, 0.0, Collidable.ALL_LAYERS, hit));
    }

    /**
     * Before the first step no object is met; a ray meets only the objects whose layer is in its mask, never a
     * trigger; an origin inside an object meets it at {@code 0}; a ray that only grazes a box or a circle does not
     * meet it.
     */
    @Test
    void testMaskTriggerInsideAndGrazing()
    {
        addCollision(BroadPhase.DEFAULT_CELL_SIZE);
        final long near = box(2.0, 0.0, 1.0, 1.0);
        collidables.get(near).setLayer(2);
        final long trigger = box(3.0, 0.0, 1.0, 1.0);
        collidables.get(trigger).setTrigger(true);
        final long far = circle(5.0, 0.0, 0.5);
        final RayHit hit = new RayHit();

        assertEquals(CollisionSystem.NO_OBJECT, collision.castRay(0.0, 0.0, 10.0, 0.0, Collidable.ALL_LAYERS, hit));
        assertEquals(0.0, hit.getFraction());

        world.update(STEP);

        assertEquals(near, collision.castRay(0.0, 0.0, 10.0, 0.0, Collidable.ALL_LAYERS, hit));
        assertEquals(0.15, hit.getFraction(), 1.0E-15);
        assertEquals(far, collision.castRay(0.0, 0.0, 10.0, 0.0, 1, hit));
        assertEquals(0.45, hit.getFraction(), 1.0E-15);
        assertEquals(-1.0, hit.getNormalX());
        assertEquals(CollisionSystem.NO_OBJECT, collision.castRay(0.0, 0.0, 10.0, 0.0, 4, hit));
        assertEquals(CollisionSystem.NO_OBJECT, collision.castRay(0.0, 0.0, 4.0, 0.0, 1, hit));
        assertEquals(near, collision.castRay(2.0, 0.0, 1.0, 1.0, Collidable.ALL_LAYERS, hit));
        assertEquals(0.0, hit.getFraction());
        assertEquals(0.0, hit.getNormalX());
        assertEquals(0.0, hit.getNormalY());
        assertEquals(CollisionSystem.NO_OBJECT, collision.castRay(0.0, 0.5, 10.0, 0.0, 2, hit));
        assertEquals(CollisionSystem.NO_OBJECT, collision.castRay(4.0, 0.5, 2.0, 0.0, 1, hit));
    }

    /**
     * The objects met are those of the last step, with their shapes at its end: an object moved or removed since is
     * met as it was until the next step.
     */
    @Test
    void testObjectsOfLastStep()
    {
        addCollision(BroadPhase.DEFAULT_CELL_SIZE);
        final long id = circle(4.0, 0.0, 1.0);
        final RayHit hit = new RayHit();
        world.update(STEP);

        transformables.get(id).setPosition(4.0, 10.0);
        collidables.get(id).setSize(0.5, 0.5);

        assertEquals(id, collision.castRay(0.0, 0.0, 10.0, 0.0, Collidable.ALL_LAYERS, hit));
        assertEquals(0.3, hit.getFraction(), 1.0E-15);

        world.update(STEP);

        assertEquals(CollisionSystem.NO_OBJECT, collision.castRay(0.0, 0.0, 10.0, 0.0, Collidable.ALL_LAYERS, hit));
        assertEquals(id, collision.castRay(0.0, 10.0, 10.0, 0.0, Collidable.ALL_LAYERS, hit));
        assertEquals(0.375, hit.getFraction());

        world.remove(id);
        world.flush();

        assertEquals(id, collision.castRay(0.0, 10.0, 10.0, 0.0, Collidable.ALL_LAYERS, hit));

        world.update(STEP);

        assertEquals(CollisionSystem.NO_OBJECT, collision.castRay(0.0, 10.0, 10.0, 0.0, Collidable.ALL_LAYERS, hit));
    }

    /**
     * A ray of a million meters walks at most {@code RayCaster.MAX_PIECES} pieces and meets the object near its end;
     * a ray of zero length meets only an object containing its origin.
     */
    @Test
    void testLongAndZeroRays()
    {
        addCollision(BroadPhase.DEFAULT_CELL_SIZE);
        final long id = box(999_999.0, 0.0, 1.0, 1.0);
        final RayHit hit = new RayHit();
        world.update(STEP);

        assertEquals(id, collision.castRay(0.0, 0.0, 1_000_000.0, 0.0, Collidable.ALL_LAYERS, hit));
        assertEquals(999_998.5, hit.getX(), 1.0E-6);
        assertEquals(CollisionSystem.NO_OBJECT, collision.castRay(0.0, 0.0, 0.0, 0.0, Collidable.ALL_LAYERS, hit));
        assertEquals(id, collision.castRay(999_999.0, 0.0, 0.0, 0.0, Collidable.ALL_LAYERS, hit));
        assertEquals(0.0, hit.getFraction());
    }

    /**
     * A ray not finite or a {@code null} hit is refused.
     */
    @Test
    void testRefusals()
    {
        addCollision(BroadPhase.DEFAULT_CELL_SIZE);
        final RayHit hit = new RayHit();

        assertThrows(IllegalArgumentException.class, () -> collision.castRay(0.0, 0.0, 1.0, 0.0, 1, null));
        assertThrows(IllegalArgumentException.class, () -> collision.castRay(Double.NaN, 0.0, 1.0, 0.0, 1, hit));
        assertThrows(IllegalArgumentException.class, () -> collision.castRay(0.0, Double.NaN, 1.0, 0.0, 1, hit));
        assertThrows(IllegalArgumentException.class,
                     () -> collision.castRay(0.0, 0.0, Double.POSITIVE_INFINITY, 0.0, 1, hit));
        assertThrows(IllegalArgumentException.class,
                     () -> collision.castRay(0.0, 0.0, 1.0, Double.NEGATIVE_INFINITY, 1, hit));
    }

    /**
     * Tests every object of the world against a ray.
     *
     * @param x The origin X.
     * @param y The origin Y.
     * @param dx The displacement X.
     * @param dy The displacement Y.
     * @param mask The mask of the ray.
     * @param expected The hit receiving the nearest contact.
     * @return The nearest object met, the lower ID on a tie, {@link CollisionSystem#NO_OBJECT} if none.
     */
    private long bruteForce(double x, double y, double dx, double dy, int mask, RayHit expected)
    {
        long nearest = CollisionSystem.NO_OBJECT;
        double fraction = Double.POSITIVE_INFINITY;
        final RayHit probe = new RayHit();
        final Box box = new Box();
        for (int i = 0; i < collision.getQuery().getCount(); i++)
        {
            final long id = collision.getQuery().getId(i);
            final Collidable collidable = collidables.get(id);
            collidable.toBox(transformables.get(id), box);
            final boolean met;
            if (collidable.isTrigger() || (collidable.getLayer() & mask) == 0)
            {
                met = false;
            }
            else if (collidable.isCircle())
            {
                met = Ray.circle(x, y, dx, dy, new Circle(box.getX(), box.getY(), collidable.getRadius()), probe);
            }
            else
            {
                met = Ray.box(x, y, dx, dy, box, probe);
            }
            final int order = Double.compare(probe.getFraction(), fraction);
            if (met && (order < 0 || order == 0 && id < nearest))
            {
                nearest = id;
                fraction = probe.getFraction();
                expected.set(probe);
            }
        }
        return nearest;
    }
}
