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
package com.b3dgs.lionengine.scenery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link ParallaxLayer}: the copies covering the frame at each scroll, the factors, the offset, the drift
 * wrapping, the repeat on each axis, the layer, the refused arguments and no allocation (REQ-SPRITE-012, ADR-0136).
 */
final class ParallaxLayerTest
{
    /** Key of the image: 100 by 40 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("images/hills.png");
    /** Width of the frame. */
    private static final int WIDTH = 320;
    /** Height of the frame. */
    private static final int HEIGHT = 180;

    /** The image cache. */
    private ImageCache cache;
    /** The image. */
    private Image image;
    /** The commands. */
    private CommandBuffer commands;
    /** The layer. */
    private ParallaxLayer layer;

    /**
     * Creates the test.
     */
    ParallaxLayerTest()
    {
        super();
    }

    /**
     * Loads an image of 100 by 40 pixels and creates a layer over it.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(100, 40, new int[100 * 40]).write());
        cache = new ImageCache(new Resources(provider), new RecordingBackend());
        image = cache.load(IMAGE);
        commands = new CommandBuffer(WIDTH, HEIGHT, 4);
        layer = new ParallaxLayer(image);
    }

    /**
     * Releases the image.
     */
    @AfterEach
    void release()
    {
        image.release();
    }

    /**
     * Returns the X positions of the commands, in order.
     *
     * @return The positions, as text.
     */
    private String xs()
    {
        final StringBuilder text = new StringBuilder();
        final RenderCommand command = new RenderCommand();
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            text.append((int) command.getX()).append(' ');
        }
        return text.toString().trim();
    }

    /**
     * With a margin, the copies of the image go on beside the frame at the places the frame gives them; an axis that
     * does not repeat keeps its one image (ADR-0557).
     */
    @Test
    void testMargin()
    {
        layer.setFactor(0.5, 1.0);
        layer.render(commands, 20.0, 0.0, WIDTH, HEIGHT);
        assertEquals("-10 90 190 290", xs());

        commands.clear();
        layer.render(commands, 20.0, 0.0, WIDTH, HEIGHT, 15, 500);
        assertEquals("-110 -10 90 190 290", xs());

        commands.clear();
        layer.render(commands, 20.0, 0.0, WIDTH, HEIGHT, 10, 0);
        assertEquals("-10 90 190 290", xs());

        assertThrows(IllegalArgumentException.class, () -> layer.render(commands, 0.0, 0.0, 1, 1, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> layer.render(commands, 0.0, 0.0, 1, 1, 0, -1));
    }

    /**
     * Each setter has its getter: the defaults, then the values set, which a rendering and a drift do not change.
     */
    @Test
    void testGetters()
    {
        assertEquals("1.0 1.0 0.0 0.0 0.0 0.0 true false 0 0", values());

        layer.setFactor(0.5, 0.25);
        layer.setOffset(3.0, -4.0);
        layer.setDrift(10.0, -20.0);
        layer.setRepeat(false, true);
        layer.setLayer(6);
        layer.setBands(new int[]
        {
            8, 16
        }, new double[]
        {
            0.1, 0.2
        });
        layer.update(1.0);
        layer.render(commands, 7.0, 0.0, WIDTH, HEIGHT);

        assertEquals("0.5 0.25 3.0 -4.0 10.0 -20.0 false true 6 2", values());
        assertEquals(8, layer.getBandLines(0));
        assertEquals(16, layer.getBandLines(1));
        assertEquals(0.1, layer.getBandFactor(0));
        assertEquals(0.2, layer.getBandFactor(1));
        assertThrows(IndexOutOfBoundsException.class, () -> layer.getBandLines(2));
        assertThrows(IndexOutOfBoundsException.class, () -> layer.getBandFactor(-1));
    }

    /**
     * Returns the values of the getters of the layer: the factors, the offset, the drift speed, the axes that repeat,
     * the render layer and the number of bands.
     *
     * @return The values, as text.
     */
    private String values()
    {
        return layer.getFactorX()
               + " "
               + layer.getFactorY()
               + " "
               + layer.getOffsetX()
               + " "
               + layer.getOffsetY()
               + " "
               + layer.getDriftX()
               + " "
               + layer.getDriftY()
               + " "
               + layer.isRepeatX()
               + " "
               + layer.isRepeatY()
               + " "
               + layer.getLayer()
               + " "
               + layer.getBandCount();
    }

    /**
     * Repeated on X, the image covers the frame from the first copy at or before the left edge, at each scroll; on Y
     * it is drawn once at its offset.
     */
    @Test
    void testRepeatX()
    {
        layer.render(commands, 0.0, 0.0, WIDTH, HEIGHT);
        assertEquals("0 100 200 300", xs());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0.0F, command.getY());
        assertEquals(100, command.getSourceWidth());
        assertEquals(image.getTexture(), command.getTexture());

        commands.clear();
        layer.render(commands, 30.0, 0.0, WIDTH, HEIGHT);
        assertEquals("-30 70 170 270", xs());

        commands.clear();
        layer.render(commands, -30.0, 0.0, WIDTH, HEIGHT);
        assertEquals("-70 30 130 230", xs());
    }

    /**
     * The factors scale the scroll, the vertical one moving the layer down when the view rises; the offset moves it;
     * a factor of {@code 0} keeps it still; the entries take the layer and the tint.
     */
    @Test
    void testFactorAndOffset()
    {
        layer.setFactor(0.5, 0.25);
        layer.setOffset(10.0, 120.0);
        layer.setLayer(3);
        assertEquals(CommandBuffer.NO_TINT, layer.getTint());
        layer.setTint(0x80FF8040);
        layer.render(commands, 60.0, 40.0, WIDTH, HEIGHT);

        assertEquals("-20 80 180 280", xs());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(130.0F, command.getY());
        assertEquals(3, command.getLayer());
        assertEquals(3, layer.getLayer());
        assertEquals(0x80FF8040, command.getTint());
        assertEquals(0x80FF8040, layer.getTint());

        commands.clear();
        layer.setFactor(0.0, 0.0);
        layer.render(commands, 1000.0, 1000.0, WIDTH, HEIGHT);
        assertEquals("-90 10 110 210 310", xs());
    }

    /**
     * The drift moves the layer by itself and wraps within one image.
     */
    @Test
    void testDrift()
    {
        layer.setDrift(-20.0, 0.0);
        layer.update(2.5);
        layer.render(commands, 0.0, 0.0, WIDTH, HEIGHT);
        assertEquals("-50 50 150 250", xs());

        commands.clear();
        layer.update(5.0);
        layer.render(commands, 0.0, 0.0, WIDTH, HEIGHT);
        assertEquals("-50 50 150 250", xs());
    }

    /**
     * Without repeat the image is drawn once; repeated on Y it covers the height.
     */
    @Test
    void testRepeatAxes()
    {
        layer.setRepeat(false, false);
        layer.setOffset(15.0, 5.0);
        layer.render(commands, 0.0, 0.0, WIDTH, HEIGHT);
        assertEquals("15", xs());

        commands.clear();
        layer.setRepeat(false, true);
        layer.render(commands, 0.0, 0.0, WIDTH, HEIGHT);
        assertEquals(6, commands.size());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(-35.0F, command.getY());
        commands.readEntry(5, command);
        assertEquals(165.0F, command.getY());
    }

    /**
     * {@code null} and not finite arguments, a negative time and a frame without size are refused.
     */
    @Test
    void testRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> new ParallaxLayer(null));
        assertThrows(IllegalArgumentException.class, () -> layer.setFactor(Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> layer.setOffset(0.0, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> layer.setDrift(Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> layer.update(-1.0));
        assertThrows(IllegalArgumentException.class, () -> layer.update(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> layer.render(null, 0.0, 0.0, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> layer.render(commands, Double.NaN, 0.0, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> layer.render(commands, 0.0, 0.0, 0, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> layer.render(commands, 0.0, 0.0, WIDTH, 0));
    }

    /**
     * Rendering and advancing allocate nothing once the buffer fits the frame.
     */
    @Test
    void testNoAllocation()
    {
        layer.setDrift(13.0, 0.0);
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                commands.clear();
                layer.update(0.016);
                layer.render(commands, i, 0.0, WIDTH, HEIGHT);
            }
        }, 1024L);

        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
    }

    /**
     * Bands set in code cut the image from its top, each following its own part of the horizontal scroll, the rows
     * under them the factor of the layer; the arrays given are copied, and no band gives the whole image back.
     */
    @Test
    void testBands()
    {
        final int[] lines = {10, 5};
        final double[] factors = {0.0, 1.0};
        layer.setRepeat(false, false);
        layer.setFactor(0.5, 0.0);
        layer.setBands(lines, factors);
        lines[0] = 20;
        factors[0] = 2.0;

        layer.render(commands, 40.0, 0.0, WIDTH, HEIGHT);

        assertEquals("0 -40 -20", xs());
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(10, command.getSourceHeight());
        commands.readEntry(1, command);
        assertEquals(10, command.getSourceY());
        assertEquals(5, command.getSourceHeight());
        commands.readEntry(2, command);
        assertEquals(15.0F, command.getY());
        assertEquals(25, command.getSourceHeight());

        commands.clear();
        layer.setBands(new int[0], new double[0]);
        layer.render(commands, 40.0, 0.0, WIDTH, HEIGHT);
        assertEquals("-20", xs());
        commands.readEntry(0, command);
        assertEquals(40, command.getSourceHeight());
    }

    /**
     * Bands that are not valid are refused and change nothing.
     */
    @Test
    void testBandsRefused()
    {
        final int[] line = {10};
        final double[] factor = {0.0};
        layer.setRepeat(false, false);
        layer.setBands(line, factor);

        assertThrows(IllegalArgumentException.class, () -> layer.setBands(null, factor));
        assertThrows(IllegalArgumentException.class, () -> layer.setBands(line, null));
        assertThrows(IllegalArgumentException.class, () -> layer.setBands(new int[2], factor));
        assertThrows(IllegalArgumentException.class, () -> layer.setBands(new int[1], factor));
        assertThrows(IllegalArgumentException.class, () -> layer.setBands(line, new double[] {Double.NaN}));

        layer.render(commands, 40.0, 0.0, WIDTH, HEIGHT);
        assertEquals("0 -40", xs());
    }
}
