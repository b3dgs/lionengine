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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.WrapMode;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link PerspectiveLayer}: the scale, the start and the step of each row against the model, the speed of
 * each row, the loop distance, no jump between successive scrolls in both directions, negative and huge scrolls, the
 * ceiling, a flat plane, the depth changed with the near edge unchanged, the vanishing point, the drift, the entry
 * added, the refused arguments and no allocation (REQ-FLOOR-001, ADR-0256, ADR-0258).
 */
final class PerspectiveLayerTest
{
    /** Key of the image: 256 by 32 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("images/floor.png");
    /** Width of the image, in texels. */
    private static final int TEXELS = 256;
    /** Height of the image, the rows of the plane. */
    private static final int ROWS = 32;
    /** Width of the frame. */
    private static final int WIDTH = 640;
    /** Height of the frame. */
    private static final int HEIGHT = 360;
    /** Positions of a texel, {@link LineTable#ONE} per texel. */
    private static final long LOOP = (long) TEXELS * LineTable.ONE;

    /** The image. */
    private Image image;
    /** The commands. */
    private CommandBuffer commands;
    /** The layer. */
    private PerspectiveLayer layer;

    /**
     * Creates the test.
     */
    PerspectiveLayerTest()
    {
        super();
    }

    /**
     * Loads an image of 256 by 32 pixels and creates a layer over it.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(TEXELS, ROWS, new int[TEXELS * ROWS]).write());
        image = new ImageCache(new Resources(provider), new RecordingBackend()).load(IMAGE);
        commands = new CommandBuffer(WIDTH, HEIGHT, 4);
        layer = new PerspectiveLayer(image);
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
     * Renders the layer at a horizontal scroll.
     *
     * @param scrollX The scroll.
     */
    private void render(double scrollX)
    {
        commands.clear();
        layer.render(commands, scrollX, 0.0, WIDTH, HEIGHT);
    }

    /**
     * Returns the position in the image of the first pixel of a row, by the model computed here.
     *
     * @param row The row of the plane.
     * @param scaleTop The scale of the far edge.
     * @param scaleBottom The scale of the near edge.
     * @param travel The scroll times the near factor, plus the drift.
     * @param center The vanishing point.
     * @return The position in texels, in {@code [0, TEXELS)}.
     */
    private static double position(int row, double scaleTop, double scaleBottom, double travel, double center)
    {
        final double scale = scaleTop + (scaleBottom - scaleTop) * (row + 0.5) / ROWS;
        final double period = TEXELS * scaleBottom;
        final double phase = (travel - period * Math.floor(travel / period)) / scaleBottom;
        final double first = (0.5 - center) / scale + phase;
        return first - TEXELS * Math.floor(first / TEXELS);
    }

    /**
     * Each setter has its getter: the defaults, then the values set, which a rendering and a drift do not change.
     */
    @Test
    void testGetters()
    {
        assertEquals("1.0 1.0 1.0 1.0 0.0 0.0 0.0 0.0 0 0", values());
        assertEquals(PerspectiveLayer.Orientation.FLOOR, layer.getOrientation());
        assertTrue(layer.isCentered());

        layer.setScale(0.5, 2.0);
        layer.setFactor(0.75, 0.25);
        layer.setOffset(3.0, -4.0);
        layer.setDrift(-20.0);
        layer.setVanishingX(100.0);
        layer.setOrientation(PerspectiveLayer.Orientation.CEILING);
        layer.setWidth(200);
        layer.setLayer(6);
        layer.update(1.0);
        render(50.0);

        assertEquals("0.5 2.0 0.75 0.25 3.0 -4.0 -20.0 100.0 200 6", values());
        assertEquals(PerspectiveLayer.Orientation.CEILING, layer.getOrientation());
        assertFalse(layer.isCentered());
    }

    /**
     * Returns the values of the getters of the layer: the scales, the factors, the offset, the drift speed, the
     * vanishing point, the width and the render layer.
     *
     * @return The values, as text.
     */
    private String values()
    {
        return layer.getScaleTop()
               + " "
               + layer.getScaleBottom()
               + " "
               + layer.getNearFactor()
               + " "
               + layer.getFactorY()
               + " "
               + layer.getOffsetX()
               + " "
               + layer.getOffsetY()
               + " "
               + layer.getDrift()
               + " "
               + layer.getVanishingX()
               + " "
               + layer.getWidth()
               + " "
               + layer.getLayer();
    }

    /**
     * Each row has the scale of the model, linear from the far edge to the near edge at the center of each row, the
     * start of the model in 1/4096 of a texel and a step of 4096 over its scale, rounded.
     */
    @Test
    void testModel()
    {
        layer.setScale(0.5, 2.0);
        layer.setFactor(0.75, 1.0);
        render(100.0);

        for (int row = 0; row < ROWS; row++)
        {
            final double scale = 0.5 + 1.5 * (row + 0.5) / ROWS;
            assertEquals(scale, layer.getRowScale(row), 1.0e-12, "Scale of row " + row);
            assertEquals(Math.round(LineTable.ONE / scale), layer.getRowStep(row), "Step of row " + row);
            final long start = (long) Math.floor(position(row, 0.5, 2.0, 75.0, WIDTH / 2.0) * LineTable.ONE);
            assertEquals(start, layer.getRowStart(row), "Start of row " + row);
            assertTrue(layer.getRowStart(row) >= 0 && layer.getRowStart(row) < LOOP, "Start of row " + row);
        }
    }

    /**
     * A row moves on screen at the near factor times its scale over the scale of the near edge: for a scroll of 64
     * pixels, the start of every row moves by 64 times the near factor over the scale of the near edge, in texels,
     * which on screen is that many texels times the scale of the row.
     */
    @Test
    void testRowSpeed()
    {
        layer.setScale(0.5, 2.0);
        layer.setFactor(0.5, 1.0);
        render(0.0);
        final int[] before = new int[ROWS];
        for (int row = 0; row < ROWS; row++)
        {
            before[row] = layer.getRowStart(row);
        }

        render(64.0);

        final long moved = (long) (64.0 * 0.5 / 2.0 * LineTable.ONE);
        for (int row = 0; row < ROWS; row++)
        {
            assertEquals(Math.floorMod(before[row] + moved, LOOP), layer.getRowStart(row), "Row " + row);
        }
    }

    /**
     * Every row comes back to its start together after the loop distance, the width of the image times the scale of
     * the near edge over the near factor, at any scroll, negative or of ten million pixels.
     */
    @Test
    void testLoopDistance()
    {
        layer.setScale(0.25, 2.0);
        layer.setFactor(0.5, 1.0);
        final double loop = TEXELS * 2.0 / 0.5;
        for (final double scroll : new double[]
        {
            0.0, 37.0, 128.5, -300.25
        })
        {
            render(scroll);
            final int[] starts = new int[ROWS];
            for (int row = 0; row < ROWS; row++)
            {
                starts[row] = layer.getRowStart(row);
            }
            for (final double turns : new double[]
            {
                1.0, -1.0, 7.0, 9766.0, -9766.0
            })
            {
                render(scroll + turns * loop);
                for (int row = 0; row < ROWS; row++)
                {
                    assertEquals(starts[row], layer.getRowStart(row), "Row " + row + " at " + scroll + ", " + turns);
                }
            }
        }
        assertTrue(9766.0 * loop > 10_000_000.0);
    }

    /**
     * No row jumps between two successive scrolls, at several speeds and in both directions, over more than a loop:
     * the start of each row moves by the same number of positions at each step, within one position for the scrolls
     * that are not whole positions.
     */
    @Test
    void testNoJump()
    {
        layer.setScale(0.5, 2.0);
        for (final double speed : new double[]
        {
            0.25, 1.0, 3.0, -0.5, -2.0, 0.3
        })
        {
            final double moved = speed / 2.0 * LineTable.ONE;
            render(0.0);
            final int[] last = new int[ROWS];
            for (int row = 0; row < ROWS; row++)
            {
                last[row] = layer.getRowStart(row);
            }
            for (int step = 1; step <= 2500; step++)
            {
                render(step * speed);
                for (int row = 0; row < ROWS; row++)
                {
                    final long delta = Math.floorMod((long) layer.getRowStart(row) - last[row], LOOP);
                    final long signed = delta > LOOP / 2 ? delta - LOOP : delta;
                    assertTrue(Math.abs(signed - moved) <= 1.0, "Row " + row + " at step " + step + ": " + signed);
                    last[row] = layer.getRowStart(row);
                }
            }
        }
    }

    /**
     * A ceiling is the same plane upside down: its entry shows the rows of the image from the last to the first, each
     * with the start and the step it has on the floor.
     */
    @Test
    void testCeiling()
    {
        layer.setScale(0.5, 2.0);
        render(40.0);
        final RenderCommand floor = new RenderCommand();
        commands.read(0, floor);
        final int[] starts = new int[ROWS];
        final int[] steps = new int[ROWS];
        for (int row = 0; row < ROWS; row++)
        {
            assertEquals(row, floor.getLineTable().getSourceRow(row));
            starts[row] = floor.getLineTable().getStart(row);
            steps[row] = floor.getLineTable().getStep(row);
        }

        layer.setOrientation(PerspectiveLayer.Orientation.CEILING);
        render(40.0);

        final RenderCommand ceiling = new RenderCommand();
        commands.read(0, ceiling);
        for (int line = 0; line < ROWS; line++)
        {
            final int row = ROWS - 1 - line;
            assertEquals(row, ceiling.getLineTable().getSourceRow(line), "Line " + line);
            assertEquals(starts[row], ceiling.getLineTable().getStart(line), "Line " + line);
            assertEquals(steps[row], ceiling.getLineTable().getStep(line), "Line " + line);
            assertEquals(starts[row], layer.getRowStart(row), "Row " + row);
            assertEquals(steps[row], layer.getRowStep(row), "Row " + row);
        }
        assertTrue(ceiling.getLineTable().getStep(0) < ceiling.getLineTable().getStep(ROWS - 1));
        layer.setOrientation(PerspectiveLayer.Orientation.FLOOR);
        assertEquals(starts[3], layer.getRowStart(3), "The getters keep the values of the last render");
        assertEquals(steps[3], layer.getRowStep(3));
    }

    /**
     * With the same scale at both edges the plane is repeated at one scale: every row has the same start and step.
     * Changing the depth while keeping the scale of the near edge leaves the speed of the near edge unchanged, and
     * the last row, half a row from that edge, keeps a scale half a row step from the scale of the edge.
     */
    @Test
    void testFlatAndDepth()
    {
        layer.setScale(2.0, 2.0);
        render(90.0);
        for (int row = 1; row < ROWS; row++)
        {
            assertEquals(layer.getRowStart(0), layer.getRowStart(row), "Row " + row);
            assertEquals(LineTable.ONE / 2, layer.getRowStep(row), "Row " + row);
        }
        final int flat = layer.getRowStart(ROWS - 1);
        render(154.0);
        final long flatMoved = Math.floorMod((long) layer.getRowStart(ROWS - 1) - flat, LOOP);

        layer.setScale(0.25, 2.0);
        render(90.0);
        final int start = layer.getRowStart(ROWS - 1);
        render(154.0);

        assertEquals(32L * LineTable.ONE, flatMoved);
        assertEquals(flatMoved, Math.floorMod((long) layer.getRowStart(ROWS - 1) - start, LOOP));
        assertEquals(2.0 - 1.75 * 0.5 / ROWS, layer.getRowScale(ROWS - 1), 1.0e-12);
        assertNotEquals(layer.getRowStep(0), layer.getRowStep(ROWS - 1));
    }

    /**
     * The entry of the layer: the whole image as source, drawn through the table of the layer over the width of the
     * frame or the width set, repeated, at the offset rounded down and moved vertically by the vertical scroll times
     * its factor, on the layer and in the tint set.
     */
    @Test
    void testEntry()
    {
        layer.setOffset(12.75, 200.5);
        layer.setFactor(1.0, 0.5);
        layer.setLayer(3);
        assertEquals(CommandBuffer.NO_TINT, layer.getTint());
        layer.setTint(0xFF8090A0);
        layer.render(commands, 0.0, 21.0, WIDTH, HEIGHT);

        final RenderCommand entry = new RenderCommand();
        commands.read(0, entry);
        assertEquals(1, commands.size());
        assertEquals(image.getTexture(), entry.getTexture());
        assertEquals(TEXELS, entry.getSourceWidth());
        assertEquals(ROWS, entry.getSourceHeight());
        assertEquals(12.0F, entry.getX());
        assertEquals(211.0F, entry.getY());
        assertEquals(3, entry.getLayer());
        assertEquals(0xFF8090A0, entry.getTint());
        assertEquals(0xFF8090A0, layer.getTint());
        assertEquals(ROWS, entry.getLineTable().getLineCount());
        assertEquals(WIDTH, entry.getLineWidth());
        assertEquals(WrapMode.REPEAT, entry.getLineWrap());

        layer.setWidth(320);
        layer.setOffset(-12.25, -3.5);
        commands.clear();
        layer.render(commands, 0.0, 0.0, WIDTH, HEIGHT);
        commands.read(0, entry);
        assertEquals(320, entry.getLineWidth());
        assertEquals(-13.0F, entry.getX());
        assertEquals(-4.0F, entry.getY());
        final long centered = (long) Math.floor(position(7, 1.0, 1.0, 0.0, 160.0) * LineTable.ONE);
        assertEquals(centered, layer.getRowStart(7), "The default vanishing point follows the width of the plane");
    }

    /**
     * The vanishing point is the center of the width of the plane by default, whatever that width, and the column set
     * otherwise: the pixel under it shows the phase of the scroll on every row.
     */
    @Test
    void testVanishingPoint()
    {
        layer.setScale(0.5, 2.0);
        render(0.0);
        for (int row = 0; row < ROWS; row++)
        {
            final double first = position(row, 0.5, 2.0, 0.0, 320.0) * LineTable.ONE;
            assertEquals((long) Math.floor(first), layer.getRowStart(row), "Row " + row);
            final long under = Math.floorMod(layer.getRowStart(row) + 320L * layer.getRowStep(row), LOOP);
            assertTrue(under < 2 * LineTable.ONE || under > LOOP - 2 * LineTable.ONE, "Row " + row + ": " + under);
        }

        layer.setVanishingX(100.0);
        render(0.0);
        for (int row = 0; row < ROWS; row++)
        {
            final double first = position(row, 0.5, 2.0, 0.0, 100.0) * LineTable.ONE;
            assertEquals((long) Math.floor(first), layer.getRowStart(row), "Row " + row);
        }
    }

    /**
     * The drift moves the plane by itself, to the right when positive, as a scroll of minus its speed times the time,
     * and is wrapped into the width of the image at the near edge, not into the width of the image.
     */
    @Test
    void testDrift()
    {
        layer.setScale(0.5, 2.0);
        render(-48.0);
        final int scrolled = layer.getRowStart(5);

        layer.setDrift(24.0);
        layer.update(1.5);
        layer.update(0.5);
        render(0.0);
        assertEquals(scrolled, layer.getRowStart(5));

        layer.update(TEXELS / 24.0);
        render(0.0);
        assertNotEquals(scrolled, layer.getRowStart(5), "Half the width of the image at the near edge");
        layer.update(TEXELS / 24.0);
        render(0.0);
        assertEquals(scrolled, layer.getRowStart(5));
        layer.setDrift(-24.0);
        layer.update(2.0);
        render(-48.0);
        assertEquals(scrolled, layer.getRowStart(5), "A negative drift undoes a positive one");
        layer.update(2.0);
        render(-96.0);
        assertEquals(scrolled, layer.getRowStart(5), "48 pixels to the left are a scroll of 48 to the right");
    }

    /**
     * With scales, a factor and scrolls a floating-point number does not hold exactly, far from the scroll 0, every
     * row still comes back within one position after the loop distance, and still moves by the same amount, within
     * one position, between two successive scrolls.
     */
    @Test
    void testOtherValues()
    {
        layer.setScale(0.3, 1.7);
        layer.setFactor(0.9, 1.0);
        final double loop = TEXELS * 1.7 / 0.9;
        final double moved = 0.37 * 0.9 / 1.7 * LineTable.ONE;
        final int[] last = new int[ROWS];
        for (final double base : new double[]
        {
            1.0e6 + 0.1, -1.0e7 + 0.3
        })
        {
            render(base + 3.0 * loop);
            for (int row = 0; row < ROWS; row++)
            {
                last[row] = layer.getRowStart(row);
            }
            render(base);
            for (int row = 0; row < ROWS; row++)
            {
                final long delta = Math.floorMod((long) layer.getRowStart(row) - last[row] + LOOP / 2, LOOP) - LOOP / 2;
                assertTrue(Math.abs(delta) <= 1, "Row " + row + " after the loop at " + base + ": " + delta);
                last[row] = layer.getRowStart(row);
            }
            for (int step = 1; step <= 500; step++)
            {
                render(base + step * 0.37);
                for (int row = 0; row < ROWS; row++)
                {
                    final long delta = Math.floorMod((long) layer.getRowStart(row) - last[row], LOOP);
                    assertTrue(Math.abs(delta - moved) <= 1.0, "Row " + row + " at step " + step + ": " + delta);
                    last[row] = layer.getRowStart(row);
                }
            }
        }
    }

    /**
     * Values beyond what the model can compute leave the plane still instead of breaking it: a scale that overflows
     * the width of the image at the near edge does not spoil the drift for the scales set after it.
     */
    @Test
    void testOverflow()
    {
        layer.setScale(1.0e306, 1.0e306);
        layer.setDrift(1.0);
        layer.update(1.0);
        layer.setScale(0.5, 2.0);
        layer.setDrift(0.0);
        render(0.0);
        final int still = layer.getRowStart(5);

        render(64.0);

        assertEquals(Math.floorMod(still + 32L * LineTable.ONE, LOOP), layer.getRowStart(5));
    }

    /**
     * Arguments that are not finite, not positive where a size or a scale is expected, or missing are refused, and
     * nothing is changed nor added.
     */
    @Test
    void testRefusals()
    {
        assertThrows(IllegalArgumentException.class, () -> new PerspectiveLayer(null));
        assertThrows(IllegalArgumentException.class, () -> layer.setScale(0.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> layer.setScale(1.0, -2.0));
        assertThrows(IllegalArgumentException.class, () -> layer.setScale(Double.NaN, 1.0));
        assertThrows(IllegalArgumentException.class, () -> layer.setScale(1.0, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> layer.setFactor(Double.NaN, 1.0));
        assertThrows(IllegalArgumentException.class, () -> layer.setFactor(1.0, Double.NEGATIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> layer.setOffset(Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> layer.setDrift(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> layer.update(-0.1));
        assertThrows(IllegalArgumentException.class, () -> layer.update(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> layer.setVanishingX(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> layer.setOrientation(null));
        assertThrows(IllegalArgumentException.class, () -> layer.setWidth(0));
        assertThrows(IllegalArgumentException.class, () -> layer.render(null, 0.0, 0.0, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> layer.render(commands, Double.NaN, 0.0, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> layer.render(commands, 0.0, 0.0, 0, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> layer.render(commands, 0.0, 0.0, WIDTH, -1));
        assertThrows(IndexOutOfBoundsException.class, () -> layer.getRowScale(ROWS));
        assertThrows(IndexOutOfBoundsException.class, () -> layer.getRowStart(-1));
        assertEquals(0, commands.size());
        assertEquals(1.0, layer.getRowScale(0));
        assertEquals(LineTable.ONE, layer.getRowStep(0));
    }

    /**
     * Advancing and rendering allocate nothing after the creation.
     */
    @Test
    void testNoAllocation()
    {
        layer.setScale(0.5, 2.0);
        layer.setDrift(13.0);
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                commands.clear();
                layer.update(0.016);
                layer.render(commands, i * 1.5, 0.0, WIDTH, HEIGHT);
            }
        }, 1024L);

        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
    }
}
