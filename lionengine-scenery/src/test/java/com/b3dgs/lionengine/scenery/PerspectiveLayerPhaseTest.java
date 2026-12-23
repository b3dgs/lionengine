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
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the changes of {@link PerspectiveLayer} made at a scroll, which keep the plane in place
 * ({@link PerspectiveLayer#setScale(double, double, double)} and
 * {@link PerspectiveLayer#setFactor(double, double, double)}): the rows kept at the scroll given, their speed from
 * there, a depth and a speed tuned step by step without a jump, a plane that drifts, the ceiling, huge scrolls, the
 * vertical part, the refused arguments and no allocation (REQ-FLOOR-001, ADR-0256, ADR-0297).
 */
final class PerspectiveLayerPhaseTest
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
    /** Positions of the width of the image, {@link LineTable#ONE} per texel. */
    private static final long LOOP = (long) TEXELS * LineTable.ONE;
    /** Scrolls a number holds exactly: none, a fraction, a negative one, thousands of pixels. */
    private static final double[] SCROLLS =
    {
        0.0, 37.25, -513.5, 12_345.75
    };
    /** Vanishing point at which the first pixel of every row shows the phase of the plane. */
    private static final double FIRST_PIXEL = 0.5;

    /** The image. */
    private Image image;
    /** The commands. */
    private CommandBuffer commands;
    /** The layer. */
    private PerspectiveLayer layer;

    /**
     * Returns the distance between two positions in the image, the shorter way around its width.
     *
     * @param first The first position, in {@code 1 / LineTable.ONE} of a texel.
     * @param second The second position.
     * @return The distance, from {@code 0} to half the width of the image.
     */
    private static long distance(long first, long second)
    {
        final long direct = Math.floorMod(first - second, LOOP);
        return Math.min(direct, LOOP - direct);
    }

    /**
     * Creates the test.
     */
    PerspectiveLayerPhaseTest()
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
     * Renders the layer at a horizontal scroll and returns the start of each of its rows.
     *
     * @param scrollX The scroll.
     * @return The starts, in {@code 1 / LineTable.ONE} of a texel, the far edge first.
     */
    private int[] starts(double scrollX)
    {
        commands.clear();
        layer.render(commands, scrollX, 0.0, WIDTH, HEIGHT);
        final int[] starts = new int[ROWS];
        for (int row = 0; row < ROWS; row++)
        {
            starts[row] = layer.getRowStart(row);
        }
        return starts;
    }

    /**
     * Counts the rows whose start is further from an expected one than a distance.
     *
     * @param starts The starts.
     * @param expected The expected starts.
     * @param moved The move expected from them, in {@code 1 / LineTable.ONE} of a texel.
     * @param within The distance allowed.
     * @return The number of rows beyond it.
     */
    private static int beyond(int[] starts, int[] expected, long moved, long within)
    {
        int count = 0;
        for (int row = 0; row < ROWS; row++)
        {
            count += distance(starts[row], expected[row] + moved) <= within ? 0 : 1;
        }
        return count;
    }

    /**
     * A near factor changed at a scroll, at none and at three others, leaves every row where it was at that scroll,
     * exactly with numbers a {@code double} holds, and every row then moves at the new speed: 8 pixels of scroll at
     * a factor of 1.75 over a near scale of 2 are 7 texels. Changed without the scroll, the same factor moves the
     * rows wherever the scroll is not {@code 0}.
     */
    @Test
    void testFactorKept()
    {
        layer.setScale(0.5, 2.0);
        layer.setDrift(24.0);
        layer.update(1.5);
        int moved = 0;
        int jumped = 0;
        int sped = 0;
        double near = 1.0;
        for (final double scroll : SCROLLS)
        {
            final int[] before = starts(scroll);
            near += 0.75;
            layer.setFactor(near, 1.0, scroll);
            moved += beyond(starts(scroll), before, 0L, 0L);
            sped += beyond(starts(scroll + 8.0), before, (long) (8.0 * near / 2.0 * LineTable.ONE), 0L);

            final int[] kept = starts(scroll);
            layer.setFactor(near + 0.5, 1.0);
            jumped += beyond(starts(scroll), kept, 0L, 0L) > 0 || Double.compare(scroll, 0.0) == 0 ? 0 : 1;
            layer.setFactor(near, 1.0);
        }

        assertEquals(0, moved);
        assertEquals(0, sped);
        assertEquals(0, jumped);
    }

    /**
     * A depth changed at a scroll leaves the position of the image under the vanishing point where it was on every
     * row at that scroll, and the plane then moves with its new near scale: 16 pixels of scroll over a near scale of
     * 4 are 4 texels. The steps are those of the new scales.
     */
    @Test
    void testScaleKept()
    {
        layer.setVanishingX(FIRST_PIXEL);
        layer.setScale(0.5, 2.0);
        int moved = 0;
        int sped = 0;
        for (final double scroll : SCROLLS)
        {
            layer.setScale(0.5, 2.0, scroll);
            final int[] before = starts(scroll);
            layer.setScale(0.25, 4.0, scroll);
            moved += beyond(starts(scroll), before, 0L, 0L);
            sped += beyond(starts(scroll + 16.0), before, 4L * LineTable.ONE, 0L);
        }

        assertEquals(0, moved);
        assertEquals(0, sped);
        assertEquals(Math.round(LineTable.ONE / (0.25 + 3.75 * 0.5 / ROWS)), layer.getRowStep(0));
        assertEquals(Math.round(LineTable.ONE / (0.25 + 3.75 * (ROWS - 0.5) / ROWS)), layer.getRowStep(ROWS - 1));
    }

    /**
     * A depth changed at a scroll keeps a plane that drifts in place, with a near factor other than {@code 1} and
     * widths of the image at the near edge that are not powers of two, within one position; the drift then goes on
     * at the new near scale: 24 pixels in a second over a near scale of 1.5 are 16 texels to the right.
     */
    @Test
    void testScaleKeptWithDrift()
    {
        layer.setVanishingX(FIRST_PIXEL);
        layer.setScale(0.5, 3.0);
        layer.setFactor(0.75, 1.0);
        layer.setDrift(24.0);
        layer.update(0.75);
        int moved = 0;
        int drifted = 0;
        for (final double scroll : SCROLLS)
        {
            layer.setScale(0.5, 3.0, scroll);
            final int[] before = starts(scroll);
            layer.setScale(0.25, 1.5, scroll);
            moved += beyond(starts(scroll), before, 0L, 1L);
            layer.update(1.0);
            drifted += beyond(starts(scroll), before, -16L * LineTable.ONE, 1L);
        }

        assertEquals(0, moved);
        assertEquals(0, drifted);
    }

    /**
     * A depth changed ten million pixels away, in both directions, with numbers a {@code double} does not hold, keeps
     * the position under the vanishing point within two positions on every row.
     */
    @Test
    void testScaleKeptFarAway()
    {
        layer.setVanishingX(FIRST_PIXEL);
        layer.setScale(0.3, 1.7);
        layer.setFactor(0.9, 1.0);
        layer.setDrift(13.0);
        layer.update(0.3);
        int far = 0;
        for (final double scroll : new double[]
        {
            1.0e7 + 0.3, -1.0e7 - 0.7
        })
        {
            final int[] here = starts(scroll);
            layer.setScale(0.4, 2.9, scroll);
            far += beyond(starts(scroll), here, 0L, 2L);
            layer.setScale(0.3, 1.7, scroll);
            far += beyond(starts(scroll), here, 0L, 2L);
        }

        assertEquals(0, far);
    }

    /**
     * The vertical part given with a scroll is set as without it: a plane at 200 pixels that follows a quarter of a
     * vertical scroll of 40 pixels is drawn at 210.
     */
    @Test
    void testVerticalFactorSet()
    {
        layer.setOffset(12.0, 200.0);
        layer.setFactor(1.5, 0.25, 37.25);
        commands.clear();
        layer.render(commands, 37.25, 40.0, WIDTH, HEIGHT);
        final RenderCommand entry = new RenderCommand();
        commands.read(0, entry);

        assertEquals(12.0F, entry.getX());
        assertEquals(210.0F, entry.getY());
    }

    /**
     * A depth changed without the scroll moves the plane at a scroll other than {@code 0}, as before; the scale of
     * the far edge changed alone moves the position under the vanishing point with neither method.
     */
    @Test
    void testScaleNotKeptWithoutScroll()
    {
        layer.setVanishingX(FIRST_PIXEL);
        layer.setScale(0.5, 2.0);
        final int[] before = starts(37.25);
        layer.setScale(0.75, 2.0);
        final int far = beyond(starts(37.25), before, 0L, 0L);
        layer.setScale(0.25, 2.0, 37.25);
        final int farKept = beyond(starts(37.25), before, 0L, 0L);
        layer.setScale(0.25, 4.0);
        final int near = beyond(starts(37.25), before, 0L, 0L);

        assertEquals(0, far);
        assertEquals(0, farKept);
        assertEquals(ROWS, near);
    }

    /**
     * A depth and a speed tuned at each step of a scroll that goes on never make the plane jump: at each step the
     * position under the vanishing point moves by the step of the scroll at the speed and the near scale it had
     * before the change, within the rounding of the positions, after a minute of scroll and for ten seconds of both
     * keys held.
     */
    @Test
    void testTunedWhileScrolling()
    {
        layer.setVanishingX(FIRST_PIXEL);
        double near = 1.0;
        double bottom = 2.0;
        double scroll = 3840.0;
        layer.setScale(0.5, bottom);
        long last = starts(scroll)[ROWS - 1];
        long worst = 0L;
        for (int step = 0; step < 600; step++)
        {
            final double move = 64.0 / 60.0 * near / bottom;
            scroll += 64.0 / 60.0;
            near += 1.0 / 60.0 / 4.0;
            bottom += 1.0 / 60.0 / 8.0;
            layer.setFactor(near, 1.0, scroll);
            layer.setScale(0.5, bottom, scroll);
            final long start = starts(scroll)[ROWS - 1];
            worst = Math.max(worst, distance(start, last + Math.round(move * LineTable.ONE)));
            last = start;
        }

        assertTrue(worst <= 2L, "Positions off by " + worst);
        assertEquals(3.5, near, 1.0e-9);
        assertEquals(3.25, bottom, 1.0e-9);
    }

    /**
     * The drift goes on after a change made at a scroll, a ceiling keeps its place as a floor does, and a change made
     * ten million pixels away, in both directions, with numbers a {@code double} does not hold, keeps every row
     * within two positions.
     */
    @Test
    void testDriftCeilingAndFarScrolls()
    {
        layer.setOrientation(PerspectiveLayer.Orientation.CEILING);
        layer.setScale(0.5, 2.0);
        layer.setDrift(24.0);
        layer.update(0.75);
        final int[] before = starts(-513.5);
        layer.setFactor(0.5, 1.0, -513.5);
        final int kept = beyond(starts(-513.5), before, 0L, 0L);
        layer.update(1.0);
        final int drifted = beyond(starts(-513.5), before, -12L * LineTable.ONE, 0L);

        layer.setScale(0.3, 1.7, -513.5);
        layer.setFactor(0.9, 1.0, -513.5);
        int far = 0;
        for (final double scroll : new double[]
        {
            1.0e7 + 0.3, -1.0e7 - 0.7
        })
        {
            final int[] here = starts(scroll);
            layer.setFactor(1.3, 1.0, scroll);
            far += beyond(starts(scroll), here, 0L, 2L);
            layer.setFactor(0.9, 1.0, scroll);
            far += beyond(starts(scroll), here, 0L, 2L);
        }

        assertEquals(0, kept);
        assertEquals(0, drifted);
        assertEquals(0, far);
    }

    /**
     * A scroll that is not finite, and the values the methods without scroll refuse, are refused, and nothing is
     * changed; a scroll and a factor whose product is beyond the range of a number are accepted, and the plane is
     * then where a plane that never drifted nor changed is: its drift is lost.
     */
    @Test
    void testRefusals()
    {
        layer.setScale(0.5, 2.0);
        layer.setFactor(1.25, 1.0);
        final int[] before = starts(37.25);

        assertThrows(IllegalArgumentException.class, () -> layer.setScale(0.25, 4.0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> layer.setScale(0.25, 4.0, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> layer.setScale(0.0, 4.0, 37.25));
        assertThrows(IllegalArgumentException.class, () -> layer.setScale(0.25, Double.NaN, 37.25));
        assertThrows(IllegalArgumentException.class, () -> layer.setFactor(2.0, 1.0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> layer.setFactor(2.0, 1.0, Double.NEGATIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> layer.setFactor(Double.NaN, 1.0, 37.25));
        assertThrows(IllegalArgumentException.class, () -> layer.setFactor(2.0, Double.POSITIVE_INFINITY, 37.25));
        assertEquals(0, beyond(starts(37.25), before, 0L, 0L));

        layer.setDrift(24.0);
        layer.update(0.75);
        final int[] drifted = starts(37.25);
        layer.setFactor(1.0e200, 1.0, 1.0e200);
        layer.setScale(0.5, 2.0, 1.0e300);
        layer.setFactor(1.25, 1.0, -1.0e300);
        final int[] after = starts(37.25);

        assertEquals(ROWS, beyond(drifted, before, 0L, 0L));
        assertEquals(0, beyond(after, before, 0L, 0L));
    }

    /**
     * Changing the depth and the speed at each frame of a scroll allocates nothing.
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
                final double scroll = i * 1.5;
                commands.clear();
                layer.update(0.016);
                layer.setScale(0.5, 2.0 + i % 8 * 0.125, scroll);
                layer.setFactor(1.0 + i % 4 * 0.25, 1.0, scroll);
                layer.render(commands, scroll, 0.0, WIDTH, HEIGHT);
            }
        }, 1024L);

        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
    }
}
