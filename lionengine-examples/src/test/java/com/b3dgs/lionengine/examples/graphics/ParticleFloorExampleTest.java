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
package com.b3dgs.lionengine.examples.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link ParticleFloorExample}: the drops splash on the ledge, on the steps and the slope and in the water, those
 * that crossed the ledge fall again under it, and all are streaks of whole pixels (REQ-DOC-001).
 */
final class ParticleFloorExampleTest
{
    /** Tolerance of the heights, in meters. */
    private static final double EPSILON = 1.0E-9;

    /**
     * Creates the test.
     */
    ParticleFloorExampleTest()
    {
        super();
    }

    /**
     * Tells whether a place is under or on the ledge.
     *
     * @param x The horizontal place, in meters.
     * @return {@code true} if it is.
     */
    private static boolean isLedge(double x)
    {
        return Math.abs(x) <= ParticleFloorExample.LEDGE_HALF;
    }

    /**
     * Each splash is on what a drop can meet at its place, and each of them has some.
     */
    @Test
    void testSplashes()
    {
        int ledge = 0;
        int underLedge = 0;
        int steps = 0;
        int slope = 0;
        int water = 0;
        for (final ParticleFloorExample.Splash splash : ParticleFloorExample.run(new RecordingBackend()).splashes())
        {
            if (Double.compare(splash.y(), ParticleFloorExample.WATER) == 0)
            {
                water++;
            }
            else if (Double.compare(splash.y(), ParticleFloorExample.LEDGE) == 0 && isLedge(splash.x()))
            {
                ledge++;
            }
            else
            {
                assertEquals(ParticleFloorExample.getFloor(splash.x()), splash.y(), EPSILON);
                underLedge += isLedge(splash.x()) ? 1 : 0;
                steps += splash.x() < 0.0 ? 1 : 0;
                slope += splash.x() > 0.0 ? 1 : 0;
            }
        }
        assertTrue(ledge > 10, "Ledge " + ledge);
        assertTrue(underLedge > 10, "Under the ledge " + underLedge);
        assertTrue(steps > 10, "Steps " + steps);
        assertTrue(slope > 10, "Slope " + slope);
        assertTrue(water > 10, "Water " + water);
    }

    /**
     * The streaks are on whole pixels, those shown again under the ledge fainter while they come, and the textures are
     * released.
     */
    @Test
    void testStreaks()
    {
        final RecordingBackend backend = new RecordingBackend();
        final ParticleFloorExample.Result result = ParticleFloorExample.run(backend);

        final RenderCommand command = new RenderCommand();
        int faint = 0;
        int under = 0;
        for (int i = 0; i < result.commands().size(); i++)
        {
            result.commands().readEntry(i, command);
            assertEquals((float) Math.rint(command.getX()), command.getX());
            assertEquals((float) Math.rint(command.getY()), command.getY());
            assertTrue(command.getScaleY() >= 4.0F && command.getScaleY() <= 8.0F, "Length " + command.getScaleY());
            final double x = (command.getX() - ParticleFloorExample.OFFSET_X) / ParticleFloorExample.SCALE;
            final double y = (ParticleFloorExample.OFFSET_Y - command.getY()) / ParticleFloorExample.SCALE;
            under += isLedge(x) && y < ParticleFloorExample.LEDGE ? 1 : 0;
            faint += command.getAlpha() < 1.0F ? 1 : 0;
        }
        assertTrue(under > 0, "Under the ledge " + under);
        assertTrue(faint > 0 && faint < result.commands().size(), "Faint " + faint);
        assertFalse(backend.isAlive(1));
        assertFalse(backend.isAlive(2));
    }
}
