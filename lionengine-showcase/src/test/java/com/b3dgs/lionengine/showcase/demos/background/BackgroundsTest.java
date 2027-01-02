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
package com.b3dgs.lionengine.showcase.demos.background;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.DemoFixture;

/**
 * Tests the demos of the backgrounds.
 */
final class BackgroundsTest
{
    /** Tolerance of the comparisons. */
    private static final double DELTA = 1.0e-6;

    /** The demo played. */
    private final DemoFixture fixture = new DemoFixture();

    /**
     * Creates the test.
     */
    BackgroundsTest()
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
     * Test the parallax: the layers are added one by one, the view goes on by itself, faster with a key, and stops.
     */
    @Test
    void testParallax()
    {
        final ParallaxDemo demo = fixture.open(ParallaxDemo::new);
        fixture.play(1.0);
        final double scroll = demo.getScroll();
        final int full = fixture.getFrame().size();

        assertTrue(scroll > 0.0);

        fixture.tap(DemoControls.FIRST);

        assertEquals(1, demo.getShown());
        assertTrue(fixture.getFrame().size() < full);

        fixture.tap(DemoControls.FIRST);

        assertEquals(2, demo.getShown());

        fixture.press(Key.RIGHT);
        final double before = demo.getScroll();
        fixture.play(1.0);

        assertTrue(demo.getScroll() - before > 2.0 * scroll);

        fixture.release(Key.RIGHT);
        fixture.tap(DemoControls.SECOND);
        final double stopped = demo.getScroll();
        fixture.play(0.5);

        assertEquals(stopped, demo.getScroll(), DELTA);
    }

    /**
     * Test the copper bars: each added without one more image drawn, each line within the picture in every movement.
     */
    @Test
    void testCopper()
    {
        final CopperDemo demo = fixture.open(CopperDemo::new);
        fixture.play(0.5);
        final int bars = demo.getBars();
        final int drawn = fixture.getFrame().size();
        fixture.tap(DemoControls.SECOND);

        assertNotEquals(bars, demo.getBars());
        assertEquals(drawn, fixture.getFrame().size());

        for (int pattern = 0; pattern < 3; pattern++)
        {
            for (int i = 0; i < 1_000; i++)
            {
                final double line = CopperDemo.getLine(pattern, i % 6, 6, i * 0.07);

                assertTrue(line >= 0.0 && line < 360.0, "Movement " + pattern + " at " + line);
            }
        }
    }

    /**
     * Test the water: its lines show those above the surface in reverse, and shift with the waves only.
     */
    @Test
    void testWater()
    {
        final WaterDemo demo = fixture.open(WaterDemo::new);
        fixture.play(0.5);

        assertTrue(demo.getLines().isMapped());
        assertTrue(demo.getLines().getRow(300) < 190);

        fixture.tap(DemoControls.FIRST);
        int shifted = 0;
        for (int line = 200; line < 300; line++)
        {
            shifted += Math.abs(demo.getLines().getOffset(line));
        }

        assertEquals(0, shifted);
        assertTrue(demo.getLines().getRow(300) < 190);
    }

    /**
     * Test the perspective: the far rows are reduced, more or less with the depth, and the vanishing point moves.
     */
    @Test
    void testPerspective()
    {
        final PerspectiveDemo demo = fixture.open(PerspectiveDemo::new);
        fixture.play(0.1);
        final double ratio = demo.getFloor().getScaleBottom() / demo.getFloor().getScaleTop();
        final double vanishing = demo.getFloor().getVanishingX();

        assertTrue(ratio > 1.0);

        fixture.tap(DemoControls.FIRST);

        assertNotEquals(ratio, demo.getFloor().getScaleBottom() / demo.getFloor().getScaleTop());

        fixture.press(Key.UP);
        fixture.play(0.5);

        assertTrue(demo.getFloor().getVanishingX() > vanishing);
    }

    /**
     * Test the day: the action goes to the next hour, and the other makes the time run faster.
     */
    @Test
    void testDaytime()
    {
        final DaytimeDemo demo = fixture.open(DaytimeDemo::new);
        fixture.step();
        final String hour = fixture.getLine(0);
        final int index = demo.getCycle().getIndex();
        fixture.tap(DemoControls.SECOND);

        assertEquals(index + 1, demo.getCycle().getIndex());
        assertNotEquals(hour, fixture.getLine(0));

        final double speed = demo.getCycle().getSpeed();
        fixture.tap(DemoControls.FIRST);

        assertTrue(demo.getCycle().getSpeed() > speed);
    }
}
