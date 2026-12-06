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
package com.b3dgs.lionengine.render.opengl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.OutputFilter;

/**
 * Tests of the frame capture of {@link GlRenderBackend} over a fake binding: the framebuffer read, the row flip, the
 * opaque alpha, the context loss and the allocations (ADR-0199, REQ-FE-004).
 */
final class GlCaptureTest
{
    /** Logical frame width. */
    private static final int WIDTH = 3;
    /** Logical frame height. */
    private static final int HEIGHT = 2;
    /** Bytes per pixel read. */
    private static final int RGBA = 4;
    /** Allocation tolerance of a steady-state round, in bytes. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /**
     * Pixels as OpenGL reads them, RGBA, row {@code 0} at the bottom: each pixel its index in red, its row in green,
     * {@code 0x80} in blue, a translucent alpha.
     */
    private static final byte[] READ =
    {
        0, 0, (byte) 0x80, 0x10, 1, 0, (byte) 0x80, 0x20, 2, 0, (byte) 0x80, 0x30,
        3, 1, (byte) 0x80, 0x40, 4, 1, (byte) 0x80, 0x50, 5, 1, (byte) 0x80, 0x60
    };
    /** The pixels of {@link #READ} captured: the rows flipped, opaque. */
    private static final int[] CAPTURED =
    {
        0xFF030180, 0xFF040180, 0xFF050180,
        0xFF000080, 0xFF010080, 0xFF020080
    };

    /** Context of the tests. */
    private final FakeGlContext context = new FakeGlContext();
    /** Binding of the tests. */
    private final FakeGl gl = context.getFakeGl();
    /** Backend of the tests, on a surface of the logical size. */
    private final GlRenderBackend backend = new GlRenderBackend(GlFixtures.platform(WIDTH, HEIGHT, context),
                                                                GlFixtures.resources());
    /** Commands of the tests: one entry. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 1);

    /**
     * Creates the commands of the tests.
     */
    GlCaptureTest()
    {
        commands.add(backend.getTextureStore().create(1, 1, new int[]
        {
            0xFFFFFFFF
        }), 0, 0, 1, 1);
    }

    /**
     * A known pattern read by the binding is captured with its rows flipped and an opaque alpha, from the framebuffer
     * of the logical frame for {@link FrameSource#LOGICAL} and from the surface for {@link FrameSource#SURFACE}, in
     * {@code GL_RGBA} and {@code GL_UNSIGNED_BYTE}; the surface is bound again after the read of the logical frame.
     */
    @Test
    void testPattern()
    {
        gl.setReadImage(WIDTH, READ);
        backend.present(commands);
        final int[] logical = new int[WIDTH * HEIGHT];
        final int[] surface = new int[WIDTH * HEIGHT];

        backend.capture(FrameSource.LOGICAL, logical);
        assertEquals(0, gl.getFramebuffer());
        backend.capture(FrameSource.SURFACE, surface);

        assertArrayEquals(CAPTURED, logical);
        assertArrayEquals(CAPTURED, surface);
        final List<FakeGl.Read> reads = gl.getReads();
        assertEquals(2, reads.size());
        assertNotEquals(0, reads.get(0).framebuffer());
        assertEquals(new FakeGl.Read(reads.get(0).framebuffer(),
                                     0,
                                     0,
                                     WIDTH,
                                     HEIGHT,
                                     GlValues.RGBA,
                                     GlValues.UNSIGNED_BYTE),
                     reads.get(0));
        assertEquals(new FakeGl.Read(0, 0, 0, WIDTH, HEIGHT, GlValues.RGBA, GlValues.UNSIGNED_BYTE), reads.get(1));
    }

    /**
     * The surface is read at the surface size of the last present, which the platform scales the frame into.
     */
    @Test
    void testSurfaceSize()
    {
        final FakeGlContext large = new FakeGlContext();
        final GlRenderBackend scaled = new GlRenderBackend(GlFixtures.platform(WIDTH * 2,
                                                                               HEIGHT * 2,
                                                                               large,
                                                                               List.of(OutputFilter.NONE)),
                                                           GlFixtures.resources());
        scaled.present(new CommandBuffer(WIDTH * 2, HEIGHT * 2, 1));
        final int[] surface = new int[WIDTH * HEIGHT * RGBA];
        Arrays.fill(surface, 1);

        scaled.capture(FrameSource.SURFACE, surface);

        final FakeGl.Read read = large.getFakeGl().getReads().get(0);
        assertEquals(WIDTH * 2, read.width());
        assertEquals(HEIGHT * 2, read.height());
        for (final int pixel : surface)
        {
            assertEquals(0xFF000000, pixel);
        }
    }

    /**
     * A capture is refused while the last present drew nothing because the context was not current, and after the
     * context it drew in was lost; it reads again once a present drew in the new context (ADR-0114).
     */
    @Test
    void testContextLoss()
    {
        final int[] target = new int[WIDTH * HEIGHT];
        context.setCurrent(false);
        backend.present(commands);
        assertThrows(IllegalStateException.class, () -> backend.capture(FrameSource.LOGICAL, target));
        context.setCurrent(true);
        backend.present(commands);
        backend.capture(FrameSource.SURFACE, target);

        context.lose();
        assertThrows(IllegalStateException.class, () -> backend.capture(FrameSource.SURFACE, target));
        backend.present(commands);
        gl.setReadImage(WIDTH, READ);
        backend.capture(FrameSource.SURFACE, target);
        assertArrayEquals(CAPTURED, target);
    }

    /**
     * A present after a capture makes the same draws as the present before it.
     */
    @Test
    void testNextPresentUnchanged()
    {
        backend.present(commands);
        final List<FakeGl.Draw> before = List.copyOf(gl.getDraws());
        gl.clearDraws();
        backend.capture(FrameSource.LOGICAL, new int[WIDTH * HEIGHT]);
        backend.capture(FrameSource.SURFACE, new int[WIDTH * HEIGHT]);

        backend.present(commands);

        final List<FakeGl.Draw> after = gl.getDraws();
        assertEquals(before.size(), after.size());
        for (int i = 0; i < before.size(); i++)
        {
            final FakeGl.Draw expected = before.get(i);
            final FakeGl.Draw actual = after.get(i);
            assertEquals(expected.framebuffer(), actual.framebuffer());
            assertEquals(expected.program(), actual.program());
            assertEquals(expected.texture(), actual.texture());
            assertArrayEquals(expected.viewport(), actual.viewport());
            assertArrayEquals(expected.factors(), actual.factors());
            assertArrayEquals(expected.vertices(), actual.vertices());
        }
    }

    /**
     * Once a source was captured at a size, a capture allocates nothing: the direct buffer is kept, measured in steady
     * state by {@link AllocationMeasure}.
     */
    @Test
    void testSecondCaptureAllocatesNothing()
    {
        gl.setReadImage(WIDTH, READ);
        gl.setRecording(false);
        backend.present(commands);
        final int[] logical = new int[WIDTH * HEIGHT];
        final int[] surface = new int[WIDTH * HEIGHT];
        backend.capture(FrameSource.LOGICAL, logical);
        backend.capture(FrameSource.SURFACE, surface);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 10; i++)
            {
                backend.capture(FrameSource.LOGICAL, logical);
                backend.capture(FrameSource.SURFACE, surface);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated <= ALLOCATION_TOLERANCE, "Allocated " + allocated);
    }
}
