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
package com.b3dgs.lionengine.dynamics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BoxListQuery;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.OrientedBox;
import com.b3dgs.lionengine.physics.Ray;
import com.b3dgs.lionengine.physics.RayHit;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionRole;

/**
 * Tests of {@link DynamicsSystem#castRay(double, double, double, double, int, RayHit)}: the nearest body by its real
 * shape, the layers and the triggers, the bodies as the last step left them, the objects of an attached collision
 * system left out, and a cast against every body of a pile (ADR-0476).
 */
final class DynamicsRayCastTest
{
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Tolerance of a computed value. */
    private static final double EPSILON = 1.0E-9;
    /** Rays cast against the pile. */
    private static final int RAYS = 2000;
    /** Every layer. */
    private static final int ALL = Collidable.ALL_LAYERS;

    /** The scene. */
    private final Scene scene = new Scene();
    /** The hit. */
    private final RayHit hit = new RayHit();

    /**
     * Steps the scene once, its bodies flushed.
     */
    private void advance()
    {
        scene.world.flush();
        scene.world.update(STEP);
    }

    /**
     * Casts a horizontal ray to the right at the height of the origin.
     *
     * @param x The origin, in meters.
     * @param length The length, in meters.
     * @return The body met.
     */
    private long castRight(double x, double length)
    {
        return scene.system.castRay(x, 0.0, length, 0.0, ALL, hit);
    }

    /**
     * Checks the hit.
     *
     * @param x The expected point X.
     * @param y The expected point Y.
     * @param normalX The expected normal X.
     * @param normalY The expected normal Y.
     */
    private void assertHit(double x, double y, double normalX, double normalY)
    {
        assertEquals(x, hit.getX(), EPSILON, hit::toString);
        assertEquals(y, hit.getY(), EPSILON, hit::toString);
        assertEquals(normalX, hit.getNormalX(), EPSILON, hit::toString);
        assertEquals(normalY, hit.getNormalY(), EPSILON, hit::toString);
    }

    /**
     * The nearest body is met by its real shape: a turned box beside its bounding box is not, a polygon and a circle
     * are met on their surface.
     */
    @Test
    void testShapes()
    {
        final double unit = Math.sqrt(0.5);
        final long triangle = scene.add(BodyType.STATIC, 9.0, 0.0, 0.0, new ConvexPolygon(new double[]
        {
            0.0, 0.0, 3.0, 0.0, 0.0, 3.0
        }));
        final long circle = scene.addCircle(BodyType.KINEMATIC, 6.0, 0.0, 0.5);
        final long diamond = scene.add(BodyType.STATIC, 3.0, 1.2, 45.0, new OrientedBox(0.0, 0.0, 0.7, 0.7, 0.0));
        advance();

        assertEquals(diamond, scene.system.castRay(0.0, 0.3, 10.0, 0.0, ALL, hit));
        assertEquals(World.NO_OBJECT, scene.system.castRay(2.1, 0.3, 0.4, 0.0, ALL, hit));
        assertEquals(circle, castRight(0.0, 10.0));
        assertHit(5.5, 0.0, -1.0, 0.0);
        assertEquals(triangle, castRight(7.0, 10.0));
        assertHit(8.0, 0.0, -1.0, 0.0);
        assertEquals(triangle, castRight(20.0, -20.0));
        assertHit(10.0, 0.0, unit, unit);
        assertEquals(World.NO_OBJECT, castRight(0.0, 5.0));
        assertEquals(World.NO_OBJECT, scene.system.castRay(0.0, 5.0, 20.0, 0.0, ALL, hit));
        assertHit(10.0, 0.0, unit, unit);
    }

    /**
     * A trigger and a body of another layer are not met, whatever the mask of the body; the flags read are the current
     * ones.
     */
    @Test
    void testFilter()
    {
        final long trigger = scene.addBox(BodyType.STATIC, 2.0, 0.0, 0.5, 0.5);
        final long other = scene.addBox(BodyType.STATIC, 4.0, 0.0, 0.5, 0.5);
        final long wall = scene.addBox(BodyType.STATIC, 6.0, 0.0, 0.5, 0.5);
        scene.world.flush();
        scene.body(trigger).setTrigger(true);
        scene.body(other).setLayer(2);
        scene.body(wall).setMask(0);
        advance();

        assertEquals(wall, scene.system.castRay(0.0, 0.0, 10.0, 0.0, Collidable.DEFAULT_LAYER, hit));
        assertEquals(other, castRight(0.0, 10.0));
        assertEquals(World.NO_OBJECT, scene.system.castRay(0.0, 0.0, 10.0, 0.0, 0, hit));
        scene.body(trigger).setTrigger(false);
        assertEquals(trigger, castRight(0.0, 10.0));
    }

    /**
     * An origin inside a body meets it at zero without normal; of two bodies met at the same fraction, the lower ID.
     */
    @Test
    void testInsideAndTie()
    {
        final long first = scene.addBox(BodyType.STATIC, 2.0, 0.0, 1.0, 1.0);
        scene.addBox(BodyType.STATIC, 2.0, 0.0, 1.0, 0.5);
        advance();

        assertEquals(first, castRight(2.5, 10.0));
        assertEquals(0.0, hit.getFraction());
        assertHit(2.5, 0.0, 0.0, 0.0);
        assertEquals(first, castRight(0.0, 10.0));
        assertHit(1.0, 0.0, -1.0, 0.0);
    }

    /**
     * No body is met before the first step; then each is where the last step left it, moved, turned or made heavier
     * since or not, and one added, given another shape or removed since is not met until the next step.
     */
    @Test
    void testLastStep()
    {
        final long wall = scene.addBox(BodyType.STATIC, 5.0, 0.0, 0.5, 0.5);
        scene.world.flush();
        assertEquals(World.NO_OBJECT, castRight(0.0, 10.0));

        advance();
        scene.at(wall).setPosition(3.0, 0.0);
        scene.body(wall).setAngle(45.0);
        scene.body(wall).setDensity(3.0);
        final long added = scene.addBox(BodyType.STATIC, 1.0, 0.0, 0.5, 0.5);
        scene.world.flush();
        assertEquals(wall, castRight(0.0, 10.0));
        assertHit(4.5, 0.0, -1.0, 0.0);

        advance();
        assertEquals(added, castRight(0.0, 10.0));
        scene.body(added).setShape(new OrientedBox(0.0, 0.0, 0.25, 0.25, 0.0));
        assertEquals(wall, castRight(0.0, 10.0));
        assertEquals(3.0 - Math.sqrt(0.5), hit.getX(), EPSILON);

        scene.world.remove(wall);
        scene.world.flush();
        assertEquals(World.NO_OBJECT, castRight(0.0, 10.0));
        advance();
        assertEquals(added, castRight(0.0, 10.0));
        assertHit(0.75, 0.0, -1.0, 0.0);
    }

    /**
     * A body placed again by a density keeps its circle where the step left it.
     */
    @Test
    void testDensityKeepsPose()
    {
        final long ball = scene.addCircle(BodyType.STATIC, 5.0, 1.0, 0.5);
        final long box = scene.add(BodyType.STATIC, 9.0, 1.0, 30.0, new OrientedBox(0.0, 0.0, 0.5, 0.5, 0.0));
        advance();

        scene.body(ball).setDensity(2.0);
        scene.body(box).setDensity(2.0);

        assertEquals(5.0, scene.body(ball).getCircle().getX());
        assertEquals(1.0, scene.body(ball).getCircle().getY());
        assertEquals(9.0, scene.body(box).getConvexShape().getX());
        assertEquals(30.0, scene.body(box).getConvexShape().getAngle(), EPSILON);
    }

    /**
     * With a collision system attached, the bodies hide what is behind them from the ray and its solid objects are met
     * by the ray of the collision system only.
     */
    @Test
    void testAttached()
    {
        final Arena arena = new Arena();
        final long crate = arena.box(BodyType.STATIC, 0.0, 0.5, 0.5, 0.5);
        final long pillar = arena.solid(CollisionRole.SOLID, 4.0, 0.5, 1.0, 1.0);
        arena.world.flush();
        arena.world.update(STEP);

        assertEquals(crate, arena.dynamics.castRay(-3.0, 0.5, 10.0, 0.0, ALL, hit));
        final double fraction = hit.getFraction();
        assertEquals(pillar, arena.collision.castRay(-3.0, 0.5, 10.0, 0.0, ALL, hit));
        assertTrue(fraction < hit.getFraction());
        assertEquals(World.NO_OBJECT, arena.dynamics.castRay(1.0, 0.5, 10.0, 0.0, ALL, hit));
    }

    /**
     * The rays against a settled pile, some bodies asleep, give the nearest of the bodies tested one by one.
     */
    @Test
    void testPile()
    {
        scene.system.setTiles(new BoxListQuery(new Box(0.0, -0.5, 30.0, 1.0)));
        final long[] ids = Pile.create(scene);
        scene.world.flush();
        scene.run(180, STEP);
        final RandomSource random = new RandomSource(1L);
        int hits = 0;
        for (int i = 0; i < RAYS; i++)
        {
            final double x = random.nextDouble() * 16.0 - 8.0;
            final double y = random.nextDouble() * 8.0;
            final double dx = random.nextDouble() * 20.0 - 10.0;
            final double dy = random.nextDouble() * 20.0 - 10.0;
            final long expected = nearest(ids, x, y, dx, dy);
            hits += expected == World.NO_OBJECT ? 0 : 1;

            assertEquals(expected, scene.system.castRay(x, y, dx, dy, ALL, hit));
        }
        assertTrue(hits > RAYS / 4);
    }

    /**
     * Returns the nearest body of a ray, each one tested.
     *
     * @param ids The bodies, in ascending ID.
     * @param x The origin X.
     * @param y The origin Y.
     * @param dx The displacement X.
     * @param dy The displacement Y.
     * @return The body, {@link World#NO_OBJECT} if none.
     */
    private long nearest(long[] ids, double x, double y, double dx, double dy)
    {
        final RayHit probe = new RayHit();
        double fraction = Double.POSITIVE_INFINITY;
        long nearest = World.NO_OBJECT;
        for (final long id : ids)
        {
            final RigidBody body = scene.body(id);
            final boolean met = body.isCircle()
                    ? Ray.circle(x, y, dx, dy, body.getCircle(), probe)
                    : Ray.shape(x, y, dx, dy, body.getConvexShape(), probe);
            if (met && probe.getFraction() < fraction)
            {
                fraction = probe.getFraction();
                nearest = id;
            }
        }
        return nearest;
    }

    /**
     * Values that are not finite and a {@code null} hit are refused, even without bodies.
     */
    @Test
    void testRefused()
    {
        final DynamicsSystem system = scene.system;

        assertThrows(IllegalArgumentException.class, () -> system.castRay(Double.NaN, 0.0, 1.0, 0.0, ALL, hit));
        assertThrows(IllegalArgumentException.class, () -> system.castRay(0.0, Double.NaN, 1.0, 0.0, ALL, hit));
        assertThrows(IllegalArgumentException.class, () -> system.castRay(0.0, 0.0, Double.NaN, 0.0, ALL, hit));
        assertThrows(IllegalArgumentException.class, () -> system.castRay(0.0, 0.0, 1.0, Double.NaN, ALL, hit));
        assertThrows(IllegalArgumentException.class, () -> system.castRay(0.0, 0.0, 1.0, 0.0, ALL, null));
    }
}
