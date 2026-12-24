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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.camera.Projection;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.WrapMode;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link DepthFloor}: each line against the world point the projection gives back, for every camera, the feet
 * of a sprite of a {@link DepthLayer} on the texel of its point, the lines left empty, a ceiling, both wrap modes, the
 * density and the origin, the entry, a frame that changes, the refusals and no allocation (REQ-FLOOR-004, ADR-0506).
 *
 * <p>
 * The frame is 320 by 180 pixels and 20 m wide at the reference depth, 20 m: a meter takes 320 pixels at a distance of
 * one meter. The image is 64 by 32 pixels, at 8 texels per meter: 8 m by 4 m.
 * </p>
 */
final class DepthFloorTest
{
    /** Key of the image. */
    private static final ResourceKey IMAGE = new ResourceKey("floor/slabs.png");
    /** Width of the image, in texels. */
    private static final int W = 64;
    /** Height of the image, in texels. */
    private static final int H = 32;
    /** Texels per meter. */
    private static final double DENSITY = 8.0;
    /** Width of the frame. */
    private static final int WIDTH = 320;
    /** Height of the frame. */
    private static final int HEIGHT = 180;
    /** Line of the horizon. */
    private static final int HORIZON = 90;
    /** Unit of the positions, in texels. */
    private static final double UNIT = 1.0 / LineTable.ONE;
    /** Bytes tolerated for the measurement itself. */
    private static final long TOLERANCE = 1024L;

    /** The projection. */
    private final Projection projection = new Projection(WIDTH, HEIGHT, 20.0);
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 8);
    /** The entry read. */
    private final RenderCommand command = new RenderCommand();
    /** The image. */
    private Image image;
    /** The floor. */
    private DepthFloor floor;

    /**
     * Creates the test.
     */
    DepthFloorTest()
    {
        super();
    }

    /**
     * Creates the floor.
     */
    @BeforeEach
    void prepare()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(W, H, new int[W * H]).write());
        image = new ImageCache(new Resources(provider), new RecordingBackend()).load(IMAGE);
        floor = new DepthFloor(projection, image, DENSITY);
    }

    /**
     * Draws the floor alone.
     *
     * @return Its table, {@code null} when nothing is drawn.
     */
    private LineTable render()
    {
        commands.clear();
        floor.render(commands);
        LineTable table = null;
        if (commands.size() > 0)
        {
            assertEquals(1, commands.size());
            commands.readEntry(0, command);
            table = command.getLineTable();
        }
        return table;
    }

    /**
     * Wraps a position into a size.
     *
     * @param value The position.
     * @param size The size.
     * @return The position in {@code [0, size)}.
     */
    private static double wrap(double value, double size)
    {
        return value - size * Math.floor(value / size);
    }

    /**
     * Each line shows what the projection gives back for the centers of its pixels: the row of the depth whose point
     * is drawn on the center of the line, and the columns of the points of the plane at that depth, within the rounding
     * of the table.
     *
     * @param x The position of the camera.
     * @param y Its height.
     * @param z Its depth.
     * @param zoom The zoom.
     * @param vanishingX The column of the vanishing point.
     * @param vanishingY The line of the horizon.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.0, 1.5, 0.0, 1.0, 160.0, 90.0",
        "3.25, 1.5, 0.0, 1.0, 160.0, 90.0",
        "-41.7, 1.5, -2.6, 1.0, 160.0, 90.0",
        "3.25, 2.75, 117.3, 1.0, 100.5, 60.25",
        "1000.5, 0.8, -3000.9, 1.6, 160.0, -20.0"
    })
    void testLines(double x, double y, double z, double zoom, double vanishingX, double vanishingY)
    {
        projection.setCamera(x, y, z);
        projection.setZoom(zoom);
        projection.setVanishingPoint(vanishingX, vanishingY);
        projection.setRange(1.0e-3, 1.0e6);
        final double focal = 320.0 * zoom;

        final LineTable table = render();

        assertEquals(HEIGHT, table.getLineCount());
        int seen = 0;
        for (int line = 0; line < HEIGHT; line++)
        {
            final double distance = y * focal / (line + 0.5 - vanishingY);
            if (line + 0.5 > vanishingY)
            {
                assertEquals(line + 0.5, projection.toScreenY(0.0, z + distance), 1.0e-6);
                assertEquals(H - 1 - (int) wrap((z + distance) * DENSITY, H), table.getSourceRow(line));
                final double first = projection.toWorldX(0.5, z + distance) * DENSITY;
                final double off = wrap(first - table.getStart(line) * UNIT + 1.0, W) - 1.0;
                assertTrue(off > -1.0e-6 && off < UNIT + 1.0e-6, "Line " + line + ": " + off);
                assertEquals(distance / focal * DENSITY, table.getStep(line) * UNIT, 0.5 * UNIT + 1.0e-9);
                seen++;
            }
            else
            {
                assertEquals(-1, table.getSourceRow(line));
            }
        }
        assertEquals(HEIGHT - Math.max(0, (int) Math.ceil(vanishingY - 0.5)), seen);
    }

    /**
     * The feet of a sprite of a depth layer are on the texel of its world point, wherever the camera goes: the
     * column under the middle of its bottom edge, and the row of the line just under it, nearer by less than a line.
     */
    @Test
    void testUnderSprite()
    {
        final Sprite sprite = new Sprite(image);
        final DepthLayer scene = new DepthLayer(projection, 1);
        final double x = 1.3;
        final double z = 11.7;
        scene.add(sprite, x, 0.0, z);
        for (int i = 0; i < 40; i++)
        {
            projection.setCamera(-3.0 + i * 0.17, 1.6, i * 0.13 - 3.0);
            final LineTable table = render();
            commands.clear();
            scene.render(commands);
            commands.readEntry(0, command);
            final double feetX = command.getX();
            final double feetY = command.getY() + H / 2.0 * command.getScaleY();
            final int line = (int) Math.ceil(feetY - 0.5);

            final double column = (table.getStart(line) + (feetX - 0.5) * table.getStep(line)) * UNIT;
            final double lineZ = projection.getCameraZ() + 1.6 * 320.0 / (line + 0.5 - HORIZON);
            final double nextZ = projection.getCameraZ() + 1.6 * 320.0 / (line - 0.5 - HORIZON);
            final double slant = Math.abs(x - projection.getCameraX()) * (nextZ - lineZ) / 6.0 * DENSITY;

            assertTrue(lineZ <= z + 1.0e-6 && z <= nextZ + 1.0e-6);
            assertEquals(H - 1 - (int) wrap(lineZ * DENSITY, H), table.getSourceRow(line));
            assertEquals(wrap(x * DENSITY, W), wrap(column, W), slant + 0.1);
        }
    }

    /**
     * Without a zoom, at 1.5 m over the floor: the line 105 looks 480 / 15.5 m away. A camera pulled back by a meter
     * sees there a point a meter nearer, 8 texels lower in the image, and the same columns.
     */
    @Test
    void testPulledBack()
    {
        projection.setCamera(0.0, 1.5, 0.0);
        final LineTable table = render();
        final int row = table.getSourceRow(105);
        final int start = table.getStart(105);
        assertEquals(H - 1 - (int) wrap(480.0 / 15.5 * DENSITY, H), row);

        projection.setCamera(0.0, 1.5, -1.0);
        render();

        assertEquals((row + 8) % H, table.getSourceRow(105));
        assertEquals(start, table.getStart(105));
    }

    /**
     * Every line under the horizon shows the plane, whatever the limits of the projection, and none over it; a camera
     * at the height of the plane sees nothing and adds no entry, nor does one under it with the horizon over the frame.
     */
    @Test
    void testHorizon()
    {
        projection.setCamera(0.0, 1.5, 0.0);
        projection.setRange(8.0, 48.0);
        final LineTable table = render();
        assertEquals(-1, table.getSourceRow(HORIZON - 1));
        assertTrue(table.getSourceRow(HORIZON) >= 0);
        assertTrue(table.getSourceRow(HEIGHT - 1) >= 0);
        projection.setVanishingPoint(160.0, 90.5);
        assertEquals(-1, render().getSourceRow(HORIZON));
        assertTrue(table.getSourceRow(HORIZON + 1) >= 0);

        floor.setHeight(1.5);
        assertNull(render());
        projection.setVanishingPoint(160.0, 90.5);
        assertNull(render());
        floor.setHeight(3.0);
        projection.setVanishingPoint(160.0, -5.0);
        assertNull(render());
    }

    /**
     * A plane above the camera is a ceiling on the lines over the horizon, the mirror of a floor as far under it.
     */
    @Test
    void testCeiling()
    {
        projection.setCamera(0.7, 1.5, 0.3);
        final LineTable table = render();
        final int[] rows = new int[HORIZON];
        final int[] starts = new int[HORIZON];
        for (int i = 0; i < HORIZON; i++)
        {
            rows[i] = table.getSourceRow(HORIZON + i);
            starts[i] = table.getStart(HORIZON + i);
        }

        floor.setHeight(3.0);
        render();

        for (int i = 0; i < HORIZON; i++)
        {
            assertEquals(rows[i], table.getSourceRow(HORIZON - 1 - i));
            assertEquals(starts[i], table.getStart(HORIZON - 1 - i));
            assertEquals(-1, table.getSourceRow(HORIZON + i));
        }
    }

    /**
     * Clamped, the rows before and beyond the image are its first and its last one, and the columns are not wrapped:
     * the entry is clamped. At 16 by 4 texels per meter from the corner {@code (-2, 10)}, the image covers 4 m by 8 m.
     */
    @Test
    void testClampDensityAndOrigin()
    {
        projection.setCamera(0.0, 1.5, 0.0);
        floor.setDensity(16.0, 4.0);
        floor.setOrigin(-2.0, 10.0);
        floor.setWrap(WrapMode.CLAMP, WrapMode.CLAMP);

        final LineTable table = render();

        assertEquals(WrapMode.CLAMP, command.getLineWrap());
        // 480 / 5.5 m, beyond 18 m; 480 / 80.5 m, before 10 m; 480 / 32.5 = 14.77 m: row 19 from the bottom.
        assertEquals(0, table.getSourceRow(95));
        assertEquals(H - 1, table.getSourceRow(170));
        assertEquals(H - 1 - 19, table.getSourceRow(122));
        final double pixel = 1.5 / 32.5;
        assertEquals((int) Math.floor((-159.5 * pixel + 2.0) * 16.0 * LineTable.ONE), table.getStart(122));
        assertEquals(Math.round(pixel * 16.0 * LineTable.ONE), table.getStep(122));
    }

    /**
     * Positions no {@code int} holds stay within the table: a camera very far away, a very dense image.
     */
    @Test
    void testExtremes()
    {
        floor.setWrap(WrapMode.CLAMP, WrapMode.REPEAT);
        projection.setCamera(1.0e12, 1.5, 1.0e300);
        final LineTable table = render();
        assertEquals(Integer.MAX_VALUE, table.getStart(HEIGHT - 1));
        assertEquals(H - 1, table.getSourceRow(HEIGHT - 1));

        floor.setDensity(1.0e9, 1.0);
        render();
        assertEquals(Integer.MAX_VALUE, table.getStep(HEIGHT - 1));
    }

    /**
     * One entry as wide as the frame of the projection, at its corner, with the layer and the tint; the table follows
     * the height of the frame.
     */
    @Test
    void testEntry()
    {
        projection.setCamera(0.0, 1.5, 0.0);
        floor.setLayer(3);
        floor.setTint(0xFF8090A0);

        assertEquals(HEIGHT, render().getLineCount());
        assertEquals(image.getTexture(), command.getTexture());
        assertEquals(W, command.getSourceWidth());
        assertEquals(H, command.getSourceHeight());
        assertEquals(0.0F, command.getX());
        assertEquals(0.0F, command.getY());
        assertEquals(WIDTH, command.getLineWidth());
        assertEquals(WrapMode.REPEAT, command.getLineWrap());
        assertEquals(3, command.getLayer());
        assertEquals(0xFF8090A0, command.getTint());
        assertEquals(CommandBuffer.NO_RASTER, command.getIndexMap());

        projection.setFrame(400, 240, 25.0);
        assertEquals(240, render().getLineCount());
        assertEquals(400, command.getLineWidth());
    }

    /**
     * The defaults, then each value set read back.
     */
    @Test
    void testGetters()
    {
        assertEquals("8.0 8.0 0.0 0.0 0.0 REPEAT REPEAT 0 ffffffff", values());

        floor.setDensity(32.0, 16.0);
        floor.setOrigin(-4.0, 2.0);
        floor.setHeight(0.5);
        floor.setWrap(WrapMode.CLAMP, WrapMode.REPEAT);
        floor.setLayer(2);
        floor.setTint(0x80FFFFFF);

        assertEquals("32.0 16.0 -4.0 2.0 0.5 CLAMP REPEAT 2 80ffffff", values());
    }

    /**
     * Returns the values of the getters.
     *
     * @return The values, as text.
     */
    private String values()
    {
        return String.join(" ",
                           String.valueOf(floor.getDensityX()),
                           String.valueOf(floor.getDensityZ()),
                           String.valueOf(floor.getOriginX()),
                           String.valueOf(floor.getOriginZ()),
                           String.valueOf(floor.getHeight()),
                           floor.getWrapX().name(),
                           floor.getWrapZ().name(),
                           String.valueOf(floor.getLayer()),
                           Integer.toHexString(floor.getTint()));
    }

    /**
     * Each refusal changes nothing, and a released image draws nothing.
     */
    @Test
    void testRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> new DepthFloor(null, image, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new DepthFloor(projection, null, 1.0));
        assertThrows(IllegalArgumentException.class, () -> new DepthFloor(projection, image, 0.0));
        assertThrows(IllegalArgumentException.class, () -> floor.setDensity(1.0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> floor.setDensity(-1.0, 1.0));
        assertThrows(IllegalArgumentException.class, () -> floor.setOrigin(0.0, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> floor.setHeight(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> floor.setWrap(null, WrapMode.CLAMP));
        assertThrows(IllegalArgumentException.class, () -> floor.setWrap(WrapMode.CLAMP, null));
        assertThrows(IllegalArgumentException.class, () -> floor.render(null));
        assertEquals("8.0 8.0 0.0 0.0 0.0 REPEAT REPEAT 0 ffffffff", values());

        projection.setCamera(0.0, 1.5, 0.0);
        image.release();
        assertThrows(IllegalStateException.class, () -> floor.render(commands));
        assertEquals(0, commands.size());
    }

    /**
     * A camera that moves on every axis allocates nothing.
     */
    @Test
    void testNoAllocation()
    {
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 200; i++)
            {
                projection.setCamera(i * 0.1, 1.5 + i * 0.01, i * -0.05);
                commands.clear();
                floor.render(commands);
            }
        }, TOLERANCE);

        assertTrue(allocated < TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertEquals(1, commands.size());
    }
}
