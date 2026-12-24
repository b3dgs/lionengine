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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests of {@link Torches}: the hours they burn at, and their light.
 */
final class TorchesTest
{
    /** The rig. */
    private final StageRig rig = new StageRig();
    /** The torches. */
    private final Torches torches = new Torches(rig.pictures, rig.hours.getCycle(), rig.camera.getProjection(), rig.weather);

    /**
     * Creates the test.
     */
    TorchesTest()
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
     * A match that starts at an hour finds the torches as this hour leaves them.
     *
     * @param second The second of the cycle.
     * @param fire The fire.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "4, 1", "20, 1", "26, 0", "58, 0", "96, 0", "104, 1", "126, 1", "186, 1", "230, 1"
    })
    void testStart(double second, double fire)
    {
        rig.hour(second);
        torches.start();

        assertEquals(fire, torches.getFire(), 0.0);
    }

    /**
     * The fire catches in less than a second when the day falls, and goes out in the same time.
     */
    @Test
    void testCatch()
    {
        rig.hour(StageRig.DAY);
        torches.start();
        rig.hour(StageRig.DUSK);
        torches.update(0.25);
        assertEquals(0.35, torches.getFire(), 1.0e-9);
        torches.update(1.0);
        assertEquals(1.0, torches.getFire(), 0.0);
        rig.hour(StageRig.DAY);
        torches.update(1.0);
        assertEquals(0.0, torches.getFire(), 0.0);
    }

    /**
     * A storm by day is dark enough for the torches; its wind bends the flames.
     */
    @Test
    void testStorm()
    {
        rig.hour(StageRig.DAY);
        torches.start();
        assertEquals(0.0, torches.getFire(), 0.0);
        rig.weather(Stage.WEATHER_STORM);
        torches.update(1.0);
        assertEquals(1.0, torches.getFire(), 0.0);

        torches.render(rig.commands, 0, 1.0);
        boolean bent = false;
        for (final RecordedCommand command : rig.present())
        {
            bent |= command.getLayer() == Layers.FLAMES && command.getRotation() < -20.0F;
        }
        assertTrue(bent);
    }

    /**
     * A thick fog lights the torches by day, and their light is larger in it.
     */
    @Test
    void testFog()
    {
        rig.hour(StageRig.NIGHT);
        torches.start();
        final double clear = halo();
        rig.weather(Stage.WEATHER_FOG);
        assertTrue(halo() > clear * 1.3);
        rig.hour(StageRig.DAY);
        torches.start();
        assertEquals(1.0, torches.getFire(), 0.0);
    }

    /**
     * Measures the light around the torches.
     *
     * @return The largest scale of its picture.
     */
    private double halo()
    {
        torches.render(rig.commands, 0, 1.0);
        double scale = 0.0;
        for (final RecordedCommand command : rig.present())
        {
            if (command.getLayer() == Layers.HALOS)
            {
                scale = Math.max(scale, command.getScaleX());
            }
        }
        return scale;
    }

    /**
     * Torches that are out draw nothing; those that burn draw their flames, their embers, and their light, added to the
     * picture, on the ground and around them, stronger in the night than at dusk.
     */
    @Test
    void testRender()
    {
        rig.hour(StageRig.DAY);
        torches.start();
        torches.render(rig.commands, 0, 1.0);
        assertTrue(rig.present().isEmpty());

        final double dusk = light(StageRig.DUSK);
        final double night = light(StageRig.NIGHT);

        assertTrue(night > 1.5 * dusk);
    }

    /**
     * Draws the torches at an hour.
     *
     * @param second The second of the cycle.
     * @return The strength of the light of the first one.
     */
    private double light(double second)
    {
        rig.hour(second);
        torches.start();
        torches.render(rig.commands, 0, 1.0);
        final List<RecordedCommand> drawn = rig.present();
        assertEquals(2 * (2 + 1 + 7), drawn.size());
        final RecordedCommand pool = drawn.get(0);
        assertEquals(Layers.POOLS, pool.getLayer());
        assertEquals(BlendMode.ADDITIVE, pool.getBlend());
        assertEquals(320.0 - 4.2 * 640.0 / 12.0, pool.getX(), 0.01);
        assertEquals(196.0 + 1020.0 / 12.0, pool.getY(), 0.01);
        return pool.getAlpha();
    }
}
