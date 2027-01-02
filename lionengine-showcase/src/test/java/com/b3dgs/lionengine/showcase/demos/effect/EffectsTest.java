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
package com.b3dgs.lionengine.showcase.demos.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoFixture;

/**
 * Tests the demos of the light and of the effects.
 */
final class EffectsTest
{
    /** Opaque black. */
    private static final int BLACK = 0xFF000000;
    /** Opaque white. */
    private static final int WHITE = 0xFFFFFFFF;

    /** The demo played. */
    private final DemoFixture fixture = new DemoFixture();

    /**
     * Creates the test.
     */
    EffectsTest()
    {
        super();
    }

    /**
     * Releases the demo.
     */
    @AfterEach
    void close()
    {
        fixture.close();
    }

    /**
     * Applies a filter to a picture.
     *
     * @param filter The filter.
     * @param width The width of the picture.
     * @param picture The pixels.
     * @return The pixels changed.
     */
    private static int[] apply(LayerFilter filter, int width, int... picture)
    {
        final int[] target = new int[picture.length];
        final int height = picture.length / width;
        filter.getCpuFilter().apply(picture, width, height, target, width, height);
        return target;
    }

    /**
     * Test the lights: the number goes up, then back to the lamp alone.
     */
    @Test
    void testLights()
    {
        final LightsDemo demo = fixture.open(LightsDemo::new);
        fixture.step();
        final int lights = demo.getLights();
        fixture.tap(DemoControls.SECOND);

        assertEquals(lights + 1, demo.getLights());

        for (int i = 0; i < 6; i++)
        {
            fixture.tap(DemoControls.SECOND);
        }

        assertEquals(lights, demo.getLights());

        final String shadows = fixture.getLine(1);
        fixture.tap(DemoControls.FIRST);

        assertNotEquals(shadows, fixture.getLine(1));
    }

    /**
     * Test the relief: on at first, off with the action.
     */
    @Test
    void testRelief()
    {
        final ReliefDemo demo = fixture.open(ReliefDemo::new);
        fixture.step();

        assertTrue(demo.isRaised());

        fixture.tap(DemoControls.FIRST);

        assertFalse(demo.isRaised());
    }

    /**
     * Test the particles: a burst adds its own at once, and those of the effect left behind end.
     */
    @Test
    void testParticles()
    {
        final ParticlesDemo demo = fixture.open(ParticlesDemo::new);
        fixture.play(1.0);
        final int count = demo.getCount();

        assertTrue(count > 0);

        fixture.tap(DemoControls.SECOND);

        assertTrue(demo.getCount() >= count + 300, () -> count + " then " + demo.getCount());

        fixture.tap(DemoControls.FIRST);
        fixture.tap(DemoControls.FIRST);
        fixture.tap(DemoControls.FIRST);
        fixture.play(8.0);

        assertTrue(demo.getCount() < count + 300);
    }

    /**
     * Test the weather: the view is full from the first step, the snow after the rain too.
     */
    @Test
    void testWeather()
    {
        final WeatherDemo demo = fixture.open(WeatherDemo::new);
        fixture.step();

        assertTrue(demo.getCount() > 100);

        final String weather = fixture.getLine(0);
        fixture.tap(DemoControls.FIRST);

        assertNotEquals(weather, fixture.getLine(0));
        assertTrue(demo.getCount() > 100);
    }

    /**
     * Test the shaders: the amount goes by itself, then stays where a key leaves it.
     */
    @Test
    void testShaders()
    {
        final ShadersDemo demo = fixture.open(ShadersDemo::new);
        fixture.play(1.0);

        assertEquals(0.5, demo.getAmount(), 0.01);

        fixture.press(Key.RIGHT);
        fixture.play(2.0);
        fixture.release(Key.RIGHT);
        fixture.play(1.0);

        assertEquals(1.0, demo.getAmount());
    }

    /**
     * Test the filters: each is known by the renderer, and the action goes through them.
     */
    @Test
    void testFilters()
    {
        final FiltersDemo demo = fixture.open(FiltersDemo::new);
        for (final LayerFilter filter : LayerFilter.values())
        {
            fixture.step();

            assertTrue(fixture.getRenderer().isSupported(filter.getFilter()));
            assertSame(filter, demo.getFilter());

            fixture.tap(DemoControls.FIRST);
        }

        assertSame(LayerFilter.MOSAIC, demo.getFilter());
    }

    /**
     * Test the filters on the processor: one color a cell, a gray turned warm, and the edges alone.
     */
    @Test
    void testPixels()
    {
        final int[] picture = new int[16 * 8];
        for (int i = 0; i < picture.length; i++)
        {
            picture[i] = BLACK | i;
        }
        final int[] mosaic = apply(LayerFilter.MOSAIC, 16, picture);

        assertEquals(picture[4 * 16 + 4], mosaic[0]);
        assertEquals(mosaic[0], mosaic[7 * 16 + 7]);
        assertEquals(picture[4 * 16 + 12], mosaic[8]);

        final int sepia = apply(LayerFilter.SEPIA, 1, 0xFF808080)[0];

        assertTrue((sepia >> 16 & 0xFF) > (sepia >> 8 & 0xFF));
        assertTrue((sepia >> 8 & 0xFF) > (sepia & 0xFF));

        final int[] edges = apply(LayerFilter.EDGES, 4, BLACK, BLACK, WHITE, WHITE);

        assertEquals(BLACK, edges[0]);
        assertEquals(WHITE, edges[1]);
        assertEquals(BLACK, edges[2]);
    }
}
