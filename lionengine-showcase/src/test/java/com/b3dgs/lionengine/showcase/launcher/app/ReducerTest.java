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
package com.b3dgs.lionengine.showcase.launcher.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the reduction of a picture.
 */
final class ReducerTest
{
    /**
     * Creates the test.
     */
    ReducerTest()
    {
        super();
    }

    /**
     * Creates an image of one line.
     *
     * @param colors The colors, from left to right.
     * @return The image.
     */
    private static Image line(int... colors)
    {
        final PixelBuffer pixels = new PixelBuffer(colors.length, 1);
        for (int x = 0; x < colors.length; x++)
        {
            pixels.setPixel(x, 0, colors[x]);
        }
        final ImageCache cache = new ImageCache(PackagedResources.create(Game.class), new RecordingBackend());
        return cache.add(new ResourceKey("line.png"), "line", pixels);
    }

    /**
     * A pixel shared by two reduced ones counts for half in each.
     */
    @Test
    void testShared()
    {
        final PixelBuffer reduced = Reducer.reduce(line(0xFF000000, 0xFF3C3C3C, 0xFF5A0000), 2, 1);
        assertEquals(0xFF141414, reduced.getPixel(0, 0));
        assertEquals(0xFF501414, reduced.getPixel(1, 0));
    }

    /**
     * A transparent pixel lowers the alpha and leaves the color.
     */
    @Test
    void testAlpha()
    {
        assertEquals(0x80FF8040, Reducer.reduce(line(0xFFFF8040, 0x00000000), 1, 1).getPixel(0, 0));
        assertEquals(0, Reducer.reduce(line(0x00FFFFFF, 0x00FFFFFF), 1, 1).getPixel(0, 0));
    }

    /**
     * A picture kept at its size keeps its pixels.
     */
    @Test
    void testSame()
    {
        assertEquals(0xFF123456, Reducer.reduce(line(0xFF123456, 0xFF654321), 2, 1).getPixel(0, 0));
    }
}
