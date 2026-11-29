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
package com.b3dgs.lionengine.examples.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Runs {@link CameraFollowExample}: a camera following an object of the world through {@link WorldFollowLookup}
 * (REQ-DOC-001, REQ-CAM-004, REQ-CAM-005).
 */
final class CameraFollowExampleTest
{
    /** Tolerance of the positions, in meters. */
    private static final double TOLERANCE = 1.0E-9;

    /**
     * Creates the test.
     */
    CameraFollowExampleTest()
    {
        super();
    }

    /**
     * After one second the hero is at 6 m and the camera trails it by a little less than 1 m (5.0507 m); the snap on
     * the teleported hero puts the camera on it, 46.0667 m; after the removal the camera no longer follows and keeps
     * that position.
     */
    @Test
    void testRun()
    {
        final CameraFollowExample.Result result = CameraFollowExample.run();

        assertEquals(6.0, result.heroX(), TOLERANCE);
        assertEquals(5.0506748910548716, result.cameraX(), TOLERANCE);
        final double lag = result.heroX() - result.cameraX();
        assertTrue(lag > 0.9 && lag < CameraFollowExample.HERO_SPEED * CameraFollowExample.TIME_CONSTANT);
        assertEquals(6.0 + CameraFollowExample.TELEPORT + CameraFollowExample.HERO_SPEED / 60.0,
                     result.snappedX(),
                     TOLERANCE);
        assertFalse(result.followingAfterRemoval());
        assertEquals(result.snappedX(), result.keptX());
    }

    /**
     * The adapter reports ID {@code 0}, an object never created, a pending object and an object without position
     * absent, without exception.
     */
    @Test
    void testAdapterAbsent()
    {
        final World world = new World();
        final WorldFollowLookup lookup = new WorldFollowLookup(world, world.register(Transformable.TYPE));
        final double[] position = new double[2];
        final long pending = world.create();

        assertFalse(lookup.locate(0L, position));
        assertFalse(lookup.locate(123_456_789L, position));
        assertFalse(lookup.locate(pending, position));

        world.flush();

        assertFalse(lookup.locate(pending, position));
    }
}
