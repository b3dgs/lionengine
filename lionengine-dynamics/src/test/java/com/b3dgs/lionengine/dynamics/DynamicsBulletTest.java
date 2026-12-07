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

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.BoxListQuery;
import com.b3dgs.lionengine.physics.ConvexPolygon;
import com.b3dgs.lionengine.physics.OrientedBox;

/**
 * Tests of the bullets: the time of impact against static and kinematic bodies and tiles, by conservative advancement
 * (REQ-DYN-001, ADR-0221, ADR-0231).
 */
final class DynamicsBulletTest
{
    /** Step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps per second. */
    private static final int RATE = 60;
    /** Speed of the bullets, in meters per second. */
    private static final double SPEED = 500.0;
    /** Half width of the thin walls, in meters. */
    private static final double WALL = 0.05;

    /**
     * A bullet at 500 m/s does not cross a static box 0.1 m thick at 60 steps per second, whatever its shape, and
     * stops against it.
     *
     * @param kind The shape: {@code 0} a circle, {@code 1} a box, {@code 2} a polygon.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        0, 1, 2
    })
    void testBulletStopsOnThinBox(int kind)
    {
        final Scene scene = new Scene();
        scene.system.getSettings().setGravity(0.0, 0.0);
        scene.addBox(BodyType.STATIC, 0.0, 0.0, WALL, 1.0);
        final long bullet = bullet(scene, kind, -5.0, 0.1);

        assertStopped(scene, bullet, 0.0);
    }

    /**
     * Without the bullet flag, the same body crosses the thin box.
     */
    @Test
    void testNoBulletCrosses()
    {
        final Scene scene = new Scene();
        scene.system.getSettings().setGravity(0.0, 0.0);
        scene.addBox(BodyType.STATIC, 0.0, 0.0, WALL, 1.0);
        final long ball = scene.addCircle(BodyType.DYNAMIC, -5.0, 0.1, 0.05);
        scene.world.flush();
        scene.body(ball).setVelocity(SPEED, 0.0);

        scene.run(RATE / 6, STEP);

        assertTrue(scene.at(ball).getX() > 1.0);
    }

    /**
     * A sensor bullet is not swept: it crosses the thin box.
     */
    @Test
    void testSensorBulletCrosses()
    {
        final Scene scene = new Scene();
        scene.system.getSettings().setGravity(0.0, 0.0);
        scene.addBox(BodyType.STATIC, 0.0, 0.0, WALL, 1.0);
        final long bullet = bullet(scene, 0, -5.0, 0.1);
        scene.body(bullet).setSensor(true);

        scene.run(RATE / 6, STEP);

        assertTrue(scene.at(bullet).getX() > 1.0);
    }

    /**
     * A bullet does not cross a thin wall of tiles.
     */
    @Test
    void testBulletStopsOnTiles()
    {
        final Scene scene = new Scene();
        scene.system.getSettings().setGravity(0.0, 0.0);
        scene.system.setShapeQuery(new BoxListQuery(new Box(0.0, 0.5, 2 * WALL, 1.0), new Box(0.0, -0.5, 2 * WALL, 1.0)));
        final long bullet = bullet(scene, 0, -5.0, 0.0);

        assertStopped(scene, bullet, 0.0);
    }

    /**
     * A bullet does not cross a thin kinematic box moving toward it.
     */
    @Test
    void testBulletStopsOnKinematic()
    {
        final Scene scene = new Scene();
        scene.system.getSettings().setGravity(0.0, 0.0);
        final long wall = scene.addBox(BodyType.KINEMATIC, 0.0, 0.0, WALL, 1.0);
        final long bullet = bullet(scene, 1, -5.0, 0.2);
        scene.body(wall).setVelocity(-2.0, 0.0);
        scene.body(wall).setAngularVelocity(0.5);

        for (int i = 0; i < RATE / 2; i++)
        {
            scene.run(1, STEP);
            assertTrue(scene.at(bullet).getX() < scene.at(wall).getX(), () -> "Crossed");
        }
    }

    /**
     * A bullet ball rolling fast on a floor of tiles crosses their seams without being stopped.
     */
    @Test
    void testBulletRollsOverSeams()
    {
        final Scene scene = new Scene();
        final Box[] floor = new Box[40];
        for (int i = 0; i < floor.length; i++)
        {
            floor[i] = new Box(i + 0.5, -0.5, 1.0, 1.0);
        }
        scene.system.setShapeQuery(new BoxListQuery(floor));
        final long ball = scene.addCircle(BodyType.DYNAMIC, 0.5, 0.25, 0.25);
        scene.world.flush();
        scene.body(ball).setBullet(true);
        scene.run(RATE / 2, STEP);
        scene.body(ball).setVelocity(20.0, 0.0);

        scene.run(RATE, STEP);

        assertTrue(scene.at(ball).getX() > 15.0, () -> "Ball at " + scene.at(ball).getX());
        assertTrue(scene.body(ball).getVelocityX() > 10.0);
    }

    /**
     * Adds a bullet moving right at 500 m/s.
     *
     * @param scene The scene.
     * @param kind The shape: {@code 0} a circle, {@code 1} a box, {@code 2} a polygon.
     * @param x The horizontal coordinate.
     * @param y The vertical coordinate.
     * @return The bullet ID.
     */
    private static long bullet(Scene scene, int kind, double x, double y)
    {
        final long id;
        if (kind == 0)
        {
            id = scene.addCircle(BodyType.DYNAMIC, x, y, 0.05);
        }
        else if (kind == 1)
        {
            id = scene.add(BodyType.DYNAMIC, x, y, 30.0, new OrientedBox(0.0, 0.0, 0.05, 0.03, 0.0));
        }
        else
        {
            id = scene.add(BodyType.DYNAMIC, x, y, 0.0, new ConvexPolygon(new double[]
            {
                -0.06, -0.04, 0.06, 0.0, -0.06, 0.04
            }));
        }
        scene.world.flush();
        scene.body(id).setBullet(true);
        scene.body(id).setVelocity(SPEED, 0.0);
        return id;
    }

    /**
     * Steps a bullet toward a wall at {@code x = wall} and checks that it is placed against the wall at the first step,
     * never crosses it and no longer moves toward it.
     *
     * @param scene The scene.
     * @param bullet The bullet ID.
     * @param wall The horizontal coordinate of the wall center.
     */
    private static void assertStopped(Scene scene, long bullet, double wall)
    {
        scene.run(1, STEP);
        final double hit = scene.at(bullet).getX();
        assertTrue(hit > wall - WALL - 0.2 && hit < wall - WALL, () -> "Hit at " + hit);
        for (int i = 0; i < RATE / 2; i++)
        {
            scene.run(1, STEP);
            final double x = scene.at(bullet).getX();
            assertTrue(x < wall - WALL, () -> "Bullet at " + x);
        }
        assertTrue(scene.body(bullet).getVelocityX() < 1.0, () -> "Speed " + scene.body(bullet).getVelocityX());
    }
}
