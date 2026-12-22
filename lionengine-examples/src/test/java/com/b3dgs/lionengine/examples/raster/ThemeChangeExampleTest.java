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
package com.b3dgs.lionengine.examples.raster;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.Theme;
import com.b3dgs.lionengine.graphics.ThemeFade;
import com.b3dgs.lionengine.graphics.ThemeView;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests {@link ThemeChangeExample} on the files packaged with the examples: the view is the day, the fade while it
 * runs, then the dusk, each drawn by the same calls (REQ-RASTER-006, ADR-0461).
 */
final class ThemeChangeExampleTest
{
    /** Duration of a step: a quarter of the change. */
    private static final double STEP = ThemeChangeExample.SECONDS / 4.0;

    /** The backend. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The resources of the class path. */
    private final Resources resources = RasterArt.createResources();
    /** The example. */
    private final ThemeChangeExample example = new ThemeChangeExample(resources,
                                                                      new ImageCache(resources, backend),
                                                                      backend);

    /**
     * Creates the test.
     */
    ThemeChangeExampleTest()
    {
        super();
    }

    /**
     * Closes the example.
     */
    @AfterEach
    void release()
    {
        example.close();
    }

    /**
     * Draws a frame.
     *
     * @return The color of the first line of the sky.
     */
    private int sky()
    {
        final CommandBuffer commands = new CommandBuffer(ThemeChangeExample.WIDTH, ThemeChangeExample.HEIGHT, 64);
        example.render(commands, 0.0);
        backend.present(commands);
        return backend.getLastFrame()
                      .stream()
                      .filter(entry -> entry.getLayer() == Theme.SKY_LAYER)
                      .findFirst()
                      .orElseThrow()
                      .getTint();
    }

    /**
     * The evening changes the sky step by step, then the dusk alone is left and the fade is closed; the evening falls
     * once.
     */
    @Test
    void testEvening()
    {
        final ThemeView day = example.getView();
        assertInstanceOf(Theme.class, day);
        final int daySky = sky();
        example.update(STEP);
        assertSame(day, example.getView());

        example.startEvening();
        final ThemeView fade = example.getView();
        assertInstanceOf(ThemeFade.class, fade);
        assertEquals(daySky, sky());
        example.update(STEP);
        example.startEvening();
        example.update(STEP);
        assertSame(fade, example.getView());
        final int halfSky = sky();
        assertNotEquals(daySky, halfSky);

        example.update(STEP);
        example.update(STEP);
        final ThemeView dusk = example.getView();
        assertInstanceOf(Theme.class, dusk);
        assertTrue(fade.isClosed());
        assertNotEquals(halfSky, sky());

        example.startEvening();
        assertSame(dusk, example.getView());
    }

    /**
     * Closing during the change closes the fade and the two themes.
     */
    @Test
    void testClose()
    {
        final ThemeView day = example.getView();
        example.startEvening();
        final ThemeView fade = example.getView();

        example.close();

        assertTrue(fade.isClosed());
        assertTrue(day.isClosed());
    }
}
