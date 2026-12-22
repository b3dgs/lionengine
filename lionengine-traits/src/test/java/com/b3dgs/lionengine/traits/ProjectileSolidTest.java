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
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.physics.Box;

/**
 * Regression tests of {@link ProjectileSystem} with the solid objects: a shot stopped, touching, by an object of a
 * solid or pushable role or by a body of {@link SolidBodies} ends with that object as its hit, though the two never
 * overlap (REQ-STD-025, ADR-0428, ADR-0463).
 */
final class ProjectileSolidTest
{
    /** Shots of a series, each stopped at its own place. */
    private static final int SHOTS = 600;
    /** Speed of a shot, in meters per second: 10 m per step. */
    private static final double FAST = 600.0;
    /** The height of the flight, in meters. */
    private static final double Y = 1.0;
    /** Half of a size. */
    private static final double HALF = 0.5;

    /**
     * Fires a shot at an object and checks that it ends on it, once.
     *
     * @param scene The scene.
     * @param shot The shot.
     * @param object The object expected.
     */
    private static void assertHit(ProjectileScene scene, long shot, long object)
    {
        scene.ends.clear();
        scene.system.fire(shot, 1.0, 0.0);
        scene.step(4);

        assertEquals(1, scene.ends.size(), () -> "Shot at " + scene.transformables.get(shot).getX());
        assertEquals(shot, scene.ends.get(0).id());
        assertSame(ProjectileEnd.HIT_OBJECT, scene.ends.get(0).end());
        assertEquals(object, scene.ends.get(0).other());
        assertFalse(scene.world.isAlive(shot));
    }

    /**
     * A shot stopped by a body, which is no colliding object, ends on the object of the body, swept or not.
     *
     * @param swept {@code true} for a swept shot.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testBody(boolean swept)
    {
        final ProjectileScene scene = new ProjectileScene();
        final long object = scene.world.create();
        final long shot = scene.shot(0.0, Y, 10.0);
        scene.collidables.get(shot).setSwept(swept);
        scene.collision.setSolidBodies(new StillBody(object));
        scene.system.fire(shot, 1.0, 0.0);

        scene.step(30);

        assertEquals(1, scene.ends.size());
        assertSame(ProjectileEnd.HIT_OBJECT, scene.ends.get(0).end());
        assertEquals(object, scene.ends.get(0).other());
        assertEquals(StillBody.LEFT - ProjectileScene.SHOT_SIZE * HALF, scene.ends.get(0).x(), 1.0E-9);
        assertFalse(scene.world.isAlive(shot));
    }

    /**
     * A shot that is not swept, put touching an object, ends on it.
     *
     * @param role The role of the object.
     */
    @ParameterizedTest
    @EnumSource(value = CollisionRole.class, names =
    {
        "SOLID", "PUSHABLE"
    })
    void testStopped(CollisionRole role)
    {
        final ProjectileScene scene = new ProjectileScene();
        final long object = scene.target(0.5, Y, 1.0);
        scene.collidables.get(object).setRole(role);
        scene.movables.add(object);
        scene.world.flush();
        final long shot = scene.shot(-0.3, Y, 12.0);
        scene.collidables.get(shot).setSwept(false);

        assertHit(scene, shot, object);
    }

    /**
     * Swept shots fired from many places all end on the object that stops them, whatever the rounding of the place of
     * their contact.
     *
     * @param role The role of the object.
     */
    @ParameterizedTest
    @EnumSource(value = CollisionRole.class, names =
    {
        "SOLID", "PUSHABLE"
    })
    void testSweptSeries(CollisionRole role)
    {
        final ProjectileScene scene = new ProjectileScene();
        final long object = scene.target(20.3, Y, 1.0);
        scene.collidables.get(object).setRole(role);
        scene.movables.add(object);
        scene.world.flush();
        for (int i = 0; i < SHOTS; i++)
        {
            assertHit(scene, scene.shot(i * 0.0317, Y, FAST), object);
        }
    }

    /**
     * A body, still, of 1 m.
     *
     * @param id The object of the body.
     */
    private record StillBody(long id) implements SolidBodies
    {
        /** Its left side, in meters. */
        private static final double LEFT = 2.0;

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
            return ProjectileScene.TARGET_LAYER;
        }

        @Override
        public int getSolidMask(int index)
        {
            return ProjectileScene.SHOT_LAYER;
        }

        @Override
        public void getSolidBoxes(int index, Box previous, Box end)
        {
            previous.set(LEFT + HALF, Y, 1.0, 1.0);
            end.set(previous);
        }

        @Override
        public int getSolidOutline(int index, double[] previous, double[] end)
        {
            return 0;
        }

        @Override
        public boolean push(int index, long mover, double velocityX, double pointX, double pointY)
        {
            return false;
        }
    }
}
