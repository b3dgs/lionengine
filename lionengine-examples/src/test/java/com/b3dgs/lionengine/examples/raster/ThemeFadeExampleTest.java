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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.ColorTransform;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.Theme;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link ThemeFadeExample} on the files packaged with the examples, through a recording backend: the frames of
 * the day, of the half of the fade and of the dusk (the sky, the opacities of the backgrounds, the colors of the
 * tiles), the dusk in 4 bits per component, walking back fading back, the water and the tint of a step, and no
 * allocation while the camera travels (REQ-RASTER-006, REQ-DOC-001, ADR-0439).
 */
final class ThemeFadeExampleTest
{
    /** Column of the grass in the palette of the tiles. */
    private static final int GRASS = 4;
    /** Columns the dusk changes: the rock, the grass and the sand. */
    private static final int[] CHANGED =
    {
        2, GRASS, 6
    };
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Checks that every component of a color is a multiple of 17: a color of 4 bits per component.
     *
     * @param rgb The color.
     */
    private static void assertFourBits(int rgb)
    {
        for (int shift = 0; shift <= 16; shift += 8)
        {
            assertEquals(0, (rgb >>> shift & 0xFF) % 17, Integer.toHexString(rgb));
        }
    }

    /** The backend. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(ThemeFadeExample.WIDTH, ThemeFadeExample.HEIGHT, 16);
    /** The image cache. */
    private ImageCache cache;
    /** The example. */
    private ThemeFadeExample example;

    /**
     * Creates the test.
     */
    ThemeFadeExampleTest()
    {
        super();
    }

    /**
     * Creates the example over the files of the class path.
     */
    @BeforeEach
    void prepare()
    {
        final Resources resources = RasterArt.createResources();
        cache = new ImageCache(resources, backend);
        example = new ThemeFadeExample(resources, cache, backend);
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
     * Plays steps.
     *
     * @param steps The number of steps.
     */
    private void run(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            example.update();
        }
    }

    /**
     * Renders and presents a frame.
     *
     * @return The entries, in presentation order.
     */
    private List<RecordedCommand> present()
    {
        commands.clear();
        example.render(commands);
        backend.present(commands);
        return backend.getLastFrame();
    }

    /**
     * Returns the entries of a layer.
     *
     * @param frame The frame.
     * @param layer The layer.
     * @return The entries of the layer, in presentation order.
     */
    private static List<RecordedCommand> layer(List<RecordedCommand> frame, int layer)
    {
        return frame.stream().filter(entry -> entry.getLayer() == layer).toList();
    }

    /**
     * Before the fade, the frame is the day: its sky, its hills opaque in three bands, its colors on the tiles, which
     * are drawn with the line palette of the fade.
     */
    @Test
    void testDay()
    {
        run(ThemeFadeExample.FADE_FROM);

        final List<RecordedCommand> frame = present();

        assertEquals(0, example.getFade().getStep());
        final List<RecordedCommand> sky = layer(frame, Theme.SKY_LAYER);
        assertEquals(ThemeFadeExample.HEIGHT / 8, sky.size());
        assertEquals(0xFF1C3C8C, sky.get(0).getTint());
        assertTrue(layer(frame, 0).isEmpty());
        final List<RecordedCommand> hills = layer(frame, 1);
        assertTrue(hills.size() >= 3);
        assertTrue(hills.stream().allMatch(entry -> Float.compare(entry.getAlpha(), 1.0F) == 0));
        assertEquals(3, hills.stream().mapToInt(RecordedCommand::getSourceY).distinct().count());
        final LinePalette palette = example.getFade().getLinePalette();
        final List<RecordedCommand> tiles = layer(frame, ThemeFadeExample.TILES_LAYER);
        assertFalse(tiles.isEmpty());
        assertTrue(tiles.stream().allMatch(entry -> entry.getLinePalette() == palette.getHandle()));
        assertEquals(0x78C850, palette.getColor(0, GRASS));
        assertEquals(6, example.getProgram().getRow(0));
    }

    /**
     * At the half of the fade, the sky is the half of both, and both backgrounds are drawn at half their opacity.
     */
    @Test
    void testHalf()
    {
        run((ThemeFadeExample.FADE_FROM + ThemeFadeExample.FADE_TO) / 2);

        final List<RecordedCommand> frame = present();

        assertEquals(ThemeFadeExample.STEPS / 2, example.getFade().getStep());
        assertEquals(0xFF1F2768, layer(frame, Theme.SKY_LAYER).get(0).getTint());
        final List<RecordedCommand> clouds = layer(frame, 0);
        assertFalse(clouds.isEmpty());
        assertTrue(clouds.stream().allMatch(entry -> Float.compare(entry.getAlpha(), 0.5F) == 0));
        assertTrue(layer(frame, 1).stream().allMatch(entry -> Float.compare(entry.getAlpha(), 0.5F) == 0));
        assertEquals(ColorTransform.NONE.withMask(0xA291B3, 0.2), example.getFade().getTint("enemies"));
        assertEquals(360, example.getFade().getWater().getDefinition().getLine());
    }

    /**
     * After the fade, the frame is the dusk, in 4 bits per component: the sky and the colors the dusk changes are
     * multiples of 17, the day is no longer drawn.
     */
    @Test
    void testDusk()
    {
        run(ThemeFadeExample.FADE_TO);

        final List<RecordedCommand> frame = present();

        assertEquals(ThemeFadeExample.STEPS, example.getFade().getStep());
        final List<RecordedCommand> sky = layer(frame, Theme.SKY_LAYER);
        assertEquals(0xFF221144, sky.get(0).getTint());
        for (final RecordedCommand band : sky)
        {
            assertFourBits(band.getTint());
        }
        assertTrue(layer(frame, 1).stream().allMatch(entry -> Float.compare(entry.getAlpha(), 1.0F) == 0));
        final LinePalette palette = example.getFade().getLinePalette();
        assertEquals(0x557744, palette.getColor(0, GRASS));
        for (int line = 0; line < ThemeFadeExample.HEIGHT; line++)
        {
            for (final int column : CHANGED)
            {
                assertFourBits(palette.getColor(line, column));
            }
        }
    }

    /**
     * Walking back fades back: the camera on its way back passes the same columns at the same steps.
     */
    @Test
    void testWalkBack()
    {
        run(2 * ThemeFadeExample.TRAVEL - 80);
        assertEquals(80, example.getCameraX());
        assertEquals(1, example.getFade().getStep());

        run(80 - (ThemeFadeExample.FADE_FROM + ThemeFadeExample.FADE_TO) / 2 + 2 * ThemeFadeExample.TRAVEL);
        assertEquals((ThemeFadeExample.FADE_FROM + ThemeFadeExample.FADE_TO) / 2, example.getCameraX());
        assertEquals(ThemeFadeExample.STEPS / 2, example.getFade().getStep());
    }

    /**
     * The camera travels across the level and back without allocating.
     */
    @Test
    void testAllocatesNothing()
    {
        final Runnable round = () ->
        {
            for (int step = 0; step < 2 * ThemeFadeExample.TRAVEL; step++)
            {
                example.update();
                commands.clear();
                example.render(commands);
            }
        };
        round.run();

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(commands.size() > 3);
    }

    /**
     * The close releases the images and the textures, once.
     */
    @Test
    void testClose()
    {
        final int texture = layer(present(), ThemeFadeExample.TILES_LAYER).get(0).getTexture();

        example.close();
        example.close();

        assertTrue(example.getFade().isClosed());
        assertFalse(backend.isAlive(texture));
        assertEquals(0, cache.size());
    }
}
