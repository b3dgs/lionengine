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
package com.b3dgs.lionengine.showcase.fell.app.stage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.scenery.DepthLayer;

/**
 * Tests of {@link Crows}: scattered by a strong blow, back on their perches, heard, and the one that crosses the sky.
 */
final class CrowsTest
{
    /** Handle of the crow that passes. */
    private static final int PASSING = 4;

    /** The rig. */
    private final StageRig rig = new StageRig();
    /** The layer. */
    private final DepthLayer layer = new DepthLayer(rig.camera.getProjection(), Crows.COUNT);
    /** Whether there is a storm. */
    private boolean stormy;
    /** The crows. */
    private final Crows crows = new Crows(rig.pictures, layer);

    /**
     * Creates the test.
     */
    CrowsTest()
    {
        super();
    }

    /**
     * Releases the rig.
     */
    @AfterEach
    void close()
    {
        rig.close();
    }

    /**
     * Advances the crows.
     *
     * @param seconds The time, in seconds.
     */
    private void run(double seconds)
    {
        for (int i = 0; i < seconds / StageRig.STEP; i++)
        {
            crows.update(StageRig.STEP, stormy);
            crows.place(0.0);
        }
    }

    /**
     * A weak blow leaves the crows in peace; a strong one makes them all take off and caw, turn over the moor and come
     * back to their perches.
     */
    @Test
    void testScatter()
    {
        crows.place(0.0);
        final double perch = layer.getX(0);
        crows.shake(0.4);
        assertEquals(0, crows.getFlying());
        assertTrue(Double.isNaN(crows.pollCaw()));

        crows.shake(0.9);
        assertEquals(4, crows.getFlying());
        assertFalse(Double.isNaN(crows.pollCaw()));
        assertTrue(Double.isNaN(crows.pollCaw()));
        run(2.5);
        assertTrue(layer.getY(0) > 2.5);
        crows.shake(1.0);
        assertEquals(4, crows.getFlying());

        run(8.0);
        assertEquals(0, crows.getFlying());
        assertEquals(perch, layer.getX(0), 0.0);
        assertEquals(2.02, layer.getY(0), 0.0);
    }

    /**
     * A flying crow never jumps: from a step to the next it moves by less than a hand.
     */
    @Test
    void testFlight()
    {
        crows.place(0.0);
        crows.shake(1.0);
        double x = layer.getX(1);
        double y = layer.getY(1);
        for (int i = 0; i < 700; i++)
        {
            run(StageRig.STEP);
            assertTrue(Math.abs(layer.getX(1) - x) < 0.25);
            assertTrue(Math.abs(layer.getY(1) - y) < 0.12);
            x = layer.getX(1);
            y = layer.getY(1);
        }
    }

    /**
     * The crows leave the moor when a storm comes, silent and out of the widest view, and come back after it; none
     * crosses the sky in between.
     */
    @Test
    void testStorm()
    {
        crows.place(0.0);
        final double perch = layer.getX(0);
        stormy = true;
        run(1.6);
        assertTrue(layer.isVisible(0));
        assertTrue(layer.getX(0) < perch);
        run(1.6);
        crows.pollCaw();
        for (int i = 0; i < PASSING; i++)
        {
            assertFalse(layer.isVisible(i));
        }
        crows.shake(1.0);
        run(60.0);
        assertEquals(0, crows.getFlying());
        assertTrue(Double.isNaN(crows.pollCaw()));
        assertFalse(layer.isVisible(PASSING));

        stormy = false;
        run(3.3);
        assertTrue(layer.isVisible(0));
        assertEquals(perch, layer.getX(0), 0.0);
    }

    /**
     * A match that starts finds every crow on its perch, silent.
     */
    @Test
    void testStart()
    {
        crows.shake(1.0);
        crows.start(5L);

        assertEquals(0, crows.getFlying());
        assertTrue(Double.isNaN(crows.pollCaw()));
    }

    /**
     * A crow crosses the sky now and then, from a side to the other, above the soldiers, and is heard.
     */
    @Test
    void testPassage()
    {
        crows.start(2L);
        crows.place(0.0);
        assertFalse(layer.isVisible(PASSING));
        int passages = 0;
        int caws = 0;
        boolean seen = false;
        for (int i = 0; i < 120 * 60; i++)
        {
            run(StageRig.STEP);
            if (layer.isVisible(PASSING) && !seen)
            {
                passages++;
                assertTrue(Math.abs(layer.getX(PASSING)) > 14.0);
                assertTrue(layer.getY(PASSING) > 4.0);
            }
            seen = layer.isVisible(PASSING);
            caws += Double.isNaN(crows.pollCaw()) ? 0 : 1;
        }

        assertTrue(passages >= 2);
        assertTrue(caws >= passages);
    }
}
