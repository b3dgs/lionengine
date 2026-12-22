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
package com.b3dgs.lionengine.showcase.hollow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Tests of the fade of the trees the soldier stands behind: over {@value Scenery#FADE} s, in and out, the same for
 * the same times (REQ-DOC-001).
 */
final class SceneryTest
{
    /** Tolerance of the opacities. */
    private static final float DELTA = 1.0e-6F;
    /** Count of props. */
    private static final int COUNT = 3;
    /** Step of the clock, in seconds. */
    private static final double STEP = 0.05;

    /**
     * Creates the test.
     */
    SceneryTest()
    {
        super();
    }

    /**
     * A tree goes from solid to clear in the fade time, and stops there.
     */
    @Test
    void testFadeOut()
    {
        assertEquals(0.75F, Scenery.fadeOpacity(1.0F, true, Scenery.FADE / 2.0), DELTA);
        assertEquals(Scenery.CLEAR, Scenery.fadeOpacity(1.0F, true, Scenery.FADE), DELTA);
        assertEquals(Scenery.CLEAR, Scenery.fadeOpacity(Scenery.CLEAR, true, 1.0), DELTA);
        assertEquals(Scenery.CLEAR, Scenery.fadeOpacity(0.6F, true, 1.0), DELTA);
    }

    /**
     * A tree goes from clear to solid in the fade time, and stops there.
     */
    @Test
    void testFadeIn()
    {
        assertEquals(0.75F, Scenery.fadeOpacity(Scenery.CLEAR, false, Scenery.FADE / 2.0), DELTA);
        assertEquals(1.0F, Scenery.fadeOpacity(Scenery.CLEAR, false, Scenery.FADE), DELTA);
        assertEquals(1.0F, Scenery.fadeOpacity(1.0F, false, 1.0), DELTA);
        assertEquals(0.5F, Scenery.fadeOpacity(0.5F, true, 0.0), DELTA);
    }

    /**
     * The frames measure the time: the opacities start solid, a long pause or a clock that goes back moves nothing
     * more than a short step.
     */
    @Test
    void testFrames()
    {
        final Scenery scenery = new Scenery(null, null);
        scenery.begin(COUNT, 10.0);
        for (int i = 0; i < COUNT; i++)
        {
            assertEquals(1.0F, scenery.getOpacity(i), DELTA);
        }
        assertEquals(1.0F, scenery.getOpacity(COUNT), DELTA);
        scenery.begin(COUNT, 10.0 + STEP);
        assertEquals(0.9F, scenery.advance(0, true), DELTA);
        assertEquals(0.9F, scenery.getOpacity(0), DELTA);
        assertEquals(1.0F, scenery.getOpacity(1), DELTA);
        scenery.begin(COUNT, 20.0);
        assertEquals(0.7F, scenery.advance(0, true), DELTA);
        scenery.begin(COUNT, 5.0);
        assertEquals(0.7F, scenery.advance(0, true), DELTA);
        scenery.begin(COUNT, 5.0 + STEP);
        assertEquals(0.8F, scenery.advance(0, false), DELTA);
    }
}
