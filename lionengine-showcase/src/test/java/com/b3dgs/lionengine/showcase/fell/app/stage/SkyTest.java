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

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests of {@link Sky}: the arcs of the sun and of the moon, and what is drawn at each hour.
 */
final class SkyTest
{
    /** The rig. */
    private final StageRig rig = new StageRig();
    /** The sky. */
    private final Sky sky = new Sky(rig.pictures, rig.hours, rig.weather);

    /**
     * Creates the test.
     */
    SkyTest()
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
     * The sun is low on the left at dawn, high by day, low on the right at dusk, and gone in the night.
     */
    @Test
    void testSun()
    {
        rig.hour(StageRig.DAWN);
        final double dawnX = sky.getSunX();
        final double dawnY = sky.getSunY();
        rig.hour(StageRig.DAY);
        final double dayY = sky.getSunY();
        rig.hour(StageRig.DUSK);
        final double duskX = sky.getSunX();
        final double duskY = sky.getSunY();

        assertTrue(sky.isSunUp());
        assertTrue(dawnX < 230.0);
        assertTrue(duskX > 380.0);
        assertTrue(dayY < 70.0);
        assertTrue(dawnY > 120.0);
        assertTrue(duskY > 120.0);
        rig.hour(StageRig.NIGHT);
        assertFalse(sky.isSunUp());
        rig.hour(StageRig.PERIOD - 10.0);
        assertTrue(sky.isSunUp());
        assertTrue(sky.getSunY() > 160.0);
    }

    /**
     * The moon is high in the night, and gone by day.
     */
    @Test
    void testMoon()
    {
        rig.hour(StageRig.NIGHT);
        assertTrue(sky.isMoonUp());
        assertTrue(sky.getMoonY() < 90.0);
        assertEquals(309.0, sky.getMoonX(), 2.0);

        rig.hour(StageRig.DAY);
        assertFalse(sky.isMoonUp());
        rig.hour(StageRig.DUSK);
        assertFalse(sky.isMoonUp());
    }

    /**
     * A light rises and sets behind the mountains: no light appears or goes above them.
     */
    @Test
    void testHidden()
    {
        rig.hour(StageRig.DAY);
        boolean sun = sky.isSunUp();
        boolean moon = sky.isMoonUp();
        for (int i = 0; i < 240 * 4; i++)
        {
            rig.hours.getCycle().update(0.25);
            if (sky.isSunUp() != sun)
            {
                sun = sky.isSunUp();
                assertTrue(!sun || sky.getSunY() > 190.0);
            }
            if (sky.isMoonUp() != moon)
            {
                moon = sky.isMoonUp();
                assertTrue(!moon || sky.getMoonY() > 190.0);
            }
        }
    }

    /**
     * By day the sun and its glow are drawn, at dusk the glow of the horizon too, in the night the moon and its own.
     */
    @Test
    void testRender()
    {
        assertEquals(2, render(StageRig.DAY).size());
        assertEquals(3, render(StageRig.DUSK).size());
        final List<RecordedCommand> night = render(StageRig.NIGHT);
        assertEquals(2, night.size());
        assertEquals(Layers.SKY_GLOWS, night.get(0).getLayer());
        assertEquals(Layers.SKY_LIGHTS, night.get(1).getLayer());
    }

    /**
     * Under a storm nothing of the sky is drawn but the low clouds; a lightning adds its glow and its line.
     */
    @Test
    void testStorm()
    {
        rig.weather(Stage.WEATHER_STORM);
        sky.update(StageRig.STEP);
        boolean lightning = false;
        for (int i = 0; i < 1200; i++)
        {
            rig.weather.update(StageRig.STEP);
            int bolts = 0;
            for (final RecordedCommand command : render(StageRig.DAY))
            {
                assertTrue(command.getLayer() == Layers.OVERCAST || command.getLayer() == Layers.BOLT);
                bolts += command.getLayer() == Layers.BOLT ? 1 : 0;
            }
            assertEquals(rig.weather.getFlash() > 0.0 ? 2 : 0, bolts);
            lightning |= bolts > 0;
        }

        assertTrue(lightning);
    }

    /**
     * Draws the sky at an hour.
     *
     * @param second The second of the cycle.
     * @return The commands.
     */
    private List<RecordedCommand> render(double second)
    {
        rig.hour(second);
        sky.render(rig.commands, 0);
        return rig.present();
    }
}
