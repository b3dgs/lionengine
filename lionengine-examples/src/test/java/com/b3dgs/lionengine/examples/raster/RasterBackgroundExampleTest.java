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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.graphics.Argb;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.scenery.ThemeCycle;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link RasterBackgroundExample} on the files packaged with the examples: the raster of the layers of the
 * background and of the pillars on the recording backend, their pixels at each hour drawn by the AWT renderer against
 * the colors of the line palette, under a light too, the releases and no allocation (REQ-RASTER-010, REQ-RASTER-011,
 * REQ-DOC-001, ADR-0505, ADR-0511).
 */
final class RasterBackgroundExampleTest
{
    /** Width of the frame. */
    private static final int WIDTH = RasterBackgroundExample.WIDTH;
    /** Height of the frame. */
    private static final int HEIGHT = RasterBackgroundExample.HEIGHT;
    /** Line of the horizon. */
    private static final int HORIZON = RasterBackgroundExample.HORIZON;
    /** Mask of the red, green and blue of a pixel. */
    private static final int RGB = 0xFFFFFF;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Columns of the frame without a cloud nor a pillar, over a mountain. */
    private static final int COLUMNS = 320;

    /** The resources of the class path. */
    private final Resources resources = RasterArt.createResources();
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 256);

    /**
     * Creates the test.
     */
    RasterBackgroundExampleTest()
    {
        super();
    }

    /**
     * Creates the AWT renderer on a headless platform, as the desktop launchers wire it.
     *
     * @return The renderer.
     */
    private static AwtRenderBackend awt()
    {
        final DisplayRequest request = new DisplayRequest(ScreenMode.WINDOWED,
                                                          null,
                                                          null,
                                                          ScalingPolicy.FIT,
                                                          Collections.emptyList());
        final HeadlessPlatform platform = new HeadlessPlatform(WIDTH, HEIGHT, request, new Log().getSink());
        final Canvas canvas = new Canvas();
        platform.setCapability(AwtSurface.class, () -> canvas);
        final AwtRenderBackend renderer = new AwtRenderBackend(platform);
        platform.attach(renderer);
        return renderer;
    }

    /**
     * Both layers of the background and the pillars are drawn with the one line palette of the cycle, each with the
     * index map of its image; the sky and the ground have none; the close releases them.
     */
    @Test
    void testEntries()
    {
        final RecordingBackend backend = new RecordingBackend();
        final ImageCache cache = new ImageCache(resources, backend);
        final RasterBackgroundExample example = new RasterBackgroundExample(resources, cache, backend);
        example.render(commands, 0.0);
        backend.present(commands);
        final int palette = example.getHours().getCycle().getLinePalette().getHandle();
        final int[] widths = new int[4];
        int pillar = CommandBuffer.NO_RASTER;

        final List<RecordedCommand> frame = backend.getLastFrame();
        for (final RecordedCommand entry : frame)
        {
            final int layer = entry.getLayer();
            if (layer == RasterBackgroundExample.GROUND_LAYER || layer < 0)
            {
                assertEquals(CommandBuffer.NO_RASTER, entry.getLinePalette());
            }
            else
            {
                assertEquals(palette, entry.getLinePalette());
                widths[layer] = backend.getIndexMap(entry.getIndexMap()).width();
                pillar = entry.getIndexMap();
            }
        }
        assertEquals(256, widths[0]);
        assertEquals(160, widths[1]);
        assertEquals(16, widths[RasterBackgroundExample.PROPS_LAYER]);

        example.close();
        example.close();

        assertNull(backend.getIndexMap(pillar));
        assertNull(backend.getLinePalette(palette));
        assertEquals(0, cache.size());
    }

    /**
     * Every pixel of a mountain has, on the AWT renderer, the color the line palette holds for its line and its source
     * color: the colors of the day with the haze at the foot, those of the night, and those of the middle of the fade.
     */
    @Test
    void testPixels()
    {
        final AwtRenderBackend backend = awt();
        final ImageCache cache = new ImageCache(resources, backend.getTextureStore());
        final RasterBackgroundExample example = new RasterBackgroundExample(resources,
                                                                            cache,
                                                                            backend.getTextureStore());
        final ThemeCycle cycle = example.getHours().getCycle();
        final LinePalette palette = cycle.getLinePalette();
        final double[] times =
        {
            0.0, RasterHours.HOLD + RasterHours.FADE / 2.0, cycle.getStart(1)
        };
        final int[] tops = new int[times.length];
        final int[] feet = new int[times.length];
        final int[] frame = new int[WIDTH * HEIGHT];
        for (int i = 0; i < times.length; i++)
        {
            cycle.setCycleTime(times[i]);
            commands.clear();
            example.render(commands, 100.0);
            backend.present(commands);
            backend.capture(FrameSource.LOGICAL, frame);

            tops[i] = countOf(frame, HORIZON - 40, palette, 2) + countOf(frame, HORIZON - 40, palette, 3);
            feet[i] = countOf(frame, HORIZON - 2, palette, 4) + countOf(frame, HORIZON - 2, palette, 3);
        }

        assertEquals(COLUMNS, feet[0]);
        assertTrue(tops[0] > 40, "Pixels of the tops: " + tops[0]);
        for (int i = 1; i < times.length; i++)
        {
            assertEquals(feet[0], feet[i]);
            assertEquals(tops[0], tops[i]);
        }
        assertEquals(0x161C3C, palette.getColor(HORIZON - 2, 3) & RGB);
        assertEquals(0x90A0D0, palette.getColor(HORIZON - 40, 2) & RGB);
        example.close();
    }

    /**
     * Under a light, every pixel of a mountain has on the AWT renderer the color of the hour multiplied by it, and the
     * ground its tint multiplied by it.
     */
    @Test
    void testLight()
    {
        final AwtRenderBackend backend = awt();
        final ImageCache cache = new ImageCache(resources, backend.getTextureStore());
        final RasterBackgroundExample example = new RasterBackgroundExample(resources,
                                                                            cache,
                                                                            backend.getTextureStore());
        final ThemeCycle cycle = example.getHours().getCycle();
        final LinePalette palette = cycle.getLinePalette();
        cycle.setCycleTime(cycle.getStart(1));
        final int ground = cycle.getTintColor("ground");
        final int[] frame = new int[WIDTH * HEIGHT];

        cycle.setLight(0x808080);
        example.render(commands, 100.0);
        backend.present(commands);
        backend.capture(FrameSource.LOGICAL, frame);

        assertEquals(0x0B0E1E, palette.getColor(HORIZON - 2, 3));
        assertEquals(0x485068, palette.getColor(HORIZON - 40, 2));
        assertEquals(COLUMNS, countOf(frame, HORIZON - 2, palette, 4) + countOf(frame, HORIZON - 2, palette, 3));
        assertEquals(Argb.multiply(ground, 0xFF808080) & RGB, frame[(HEIGHT - 1) * WIDTH] & RGB);
        example.close();
    }

    /**
     * Counts the pixels of a line that have the color a line palette holds for it.
     *
     * @param frame The pixels.
     * @param line The line.
     * @param palette The line palette.
     * @param color The source color.
     * @return The number of pixels.
     */
    private static int countOf(int[] frame, int line, LinePalette palette, int color)
    {
        final int expected = palette.getColor(line, color) & RGB;
        int count = 0;
        for (int x = 0; x < WIDTH; x++)
        {
            if ((frame[line * WIDTH + x] & RGB) == expected)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * A whole turn of the hours with a camera that moves allocates nothing.
     */
    @Test
    void testAllocatesNothing()
    {
        final RecordingBackend backend = new RecordingBackend();
        final ImageCache cache = new ImageCache(resources, backend);
        final RasterBackgroundExample example = new RasterBackgroundExample(resources, cache, backend);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 600; i++)
            {
                example.update(0.1);
                commands.clear();
                example.render(commands, i * 0.05);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertFalse(example.getHours().getCycle().isClosed());
        example.close();
    }
}
