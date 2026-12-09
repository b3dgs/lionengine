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
package com.b3dgs.lionengine.showcase.meadow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of the look ahead of the camera of the play scene: a short distance, eased toward the direction of the fox
 * instead of jumping.
 */
final class CameraEaseTest
{
    /** Step of the game, in seconds. */
    private static final double STEP = 1.0 / 60.0;

    /**
     * Creates the test.
     */
    CameraEaseTest()
    {
        super();
    }

    /**
     * The look ahead is at most a meter, a short distance of the view.
     */
    @Test
    void testShortLook()
    {
        assertTrue(PlayScene.getLookAhead() > 0.0);
        assertTrue(PlayScene.getLookAhead() <= 1.0);
    }

    /**
     * A change of direction moves the look ahead by a small part of the way at each step, monotonically, without
     * overshooting, and is deterministic.
     */
    @Test
    void testEase()
    {
        final double target = -PlayScene.getLookAhead();
        double look = PlayScene.getLookAhead();
        final double first = PlayScene.ease(look, target, STEP);
        assertTrue(first < look);
        assertTrue(look - first < PlayScene.getLookAhead() * 0.1, "Jumped by " + (look - first));
        for (int i = 0; i < 600; i++)
        {
            final double next = PlayScene.ease(look, target, STEP);
            assertTrue(next <= look);
            assertTrue(next >= target);
            look = next;
        }
        assertEquals(target, look, 1.0E-6);
        assertEquals(first, PlayScene.ease(PlayScene.getLookAhead(), target, STEP));
    }

    /**
     * Easing toward the current value, or over no time, changes nothing.
     */
    @Test
    void testStill()
    {
        assertEquals(0.5, PlayScene.ease(0.5, 0.5, STEP));
        assertEquals(0.5, PlayScene.ease(0.5, -1.0, 0.0));
    }
}
