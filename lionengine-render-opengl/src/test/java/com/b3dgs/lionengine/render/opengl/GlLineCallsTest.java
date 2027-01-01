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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.BlendMode;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.render.WrapMode;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Tests of the lines of the OpenGL renderer over the fake binding: a plane is one draw call of the sprite program,
 * in the batch of the entries of its texture, without upload; a line scroll copies the frame and draws its lines
 * from the copy; the normals pass draws the strips of an entry given a line table; a lost context; no allocation
 * (ADR-0256, ADR-0260, REQ-FLOOR-002, REQ-FLOOR-003, REQ-RASTER-002).
 */
final class GlLineCallsTest
{
    /** Logical frame width. */
    private static final int WIDTH = 64;
    /** Logical frame height. */
    private static final int HEIGHT = 48;
    /** Width of the image of the plane. */
    private static final int IMAGE_WIDTH = 32;
    /** Rows of the plane and of its image. */
    private static final int ROWS = 16;
    /** One pixel of a position or of a step. */
    private static final int ONE = LineTable.ONE;
    /** Values of a vertex of an indexed draw. */
    private static final int VERTEX = 8;
    /** Indices of a quad. */
    private static final int QUAD = 6;
    /** Bytes a steady round may allocate: the noise of the measure. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Tolerance of the vertex values. */
    private static final float EPSILON = 1.0E-6F;

    /**
     * Writes the table of a plane: each row at its own scale, from {@code 0.5} to {@code 2}, at a scroll.
     *
     * @param table The table, of {@link #ROWS} lines.
     * @param scroll The scroll in pixels.
     * @return The number of strips the plane is cut into over the width of the frame where its walk passes the end of
     *         its image; the pixels cut out of them near an edge of a texel add theirs.
     */
    private static int plane(LineTable table, int scroll)
    {
        int strips = 0;
        for (int row = 0; row < ROWS; row++)
        {
            final int step = (int) Math.round(ONE / (0.5 + 1.5 * (row + 0.5) / ROWS));
            final int start = Math.floorMod(scroll * step, IMAGE_WIDTH * ONE);
            table.set(row, row, start, step);
            strips += 1 + (int) ((start + (long) (WIDTH - 1) * step) / (IMAGE_WIDTH * (long) ONE));
        }
        return strips;
    }

    /** Context. */
    private final FakeGlContext context = new FakeGlContext();
    /** Binding. */
    private final FakeGl gl = context.getFakeGl();
    /** Platform. */
    private final HeadlessPlatform platform = GlFixtures.platform(WIDTH, HEIGHT, context);
    /** Backend. */
    private final GlRenderBackend backend = new GlRenderBackend(platform, GlFixtures.resources());
    /** Commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 8);

    /**
     * A plane is drawn by one call of the sprite program, as strips of one pixel row read at the center of their
     * texture row, and uploads nothing once its texture is there, whatever its scroll.
     */
    @Test
    void testPlaneIsOneDrawCall()
    {
        platform.attach(backend);
        final TextureStore store = backend.getTextureStore();
        final int texture = store.create(IMAGE_WIDTH, ROWS, new int[IMAGE_WIDTH * ROWS]);
        final LineTable table = new LineTable(ROWS);
        commands.add(texture, 0, 0, 4, 4);
        backend.present(commands);
        final int program = gl.getDraws().get(0).program();
        final int uploads = gl.getUploads();
        commands.clear();
        commands.add(texture, 0, 0, IMAGE_WIDTH, ROWS).position(0.0F, 20.0F).lines(table, WIDTH, WrapMode.REPEAT);
        for (int scroll = 0; scroll < 5; scroll++)
        {
            final int strips = plane(table, scroll * 7);
            gl.clearDraws();

            backend.present(commands);

            final FakeGl.Draw draw = gl.getDraws().get(0);
            final int quads = draw.count() / QUAD;
            assertEquals(1, backend.getDrawCalls());
            assertTrue(quads >= strips && quads < 2 * strips, "Quads: " + quads + " for " + strips);
            assertEquals(program, draw.program());
            assertTrue(draw.blend());
            assertEquals(uploads, gl.getUploads());
            final float[] vertices = draw.vertices();
            for (int strip = 0; strip < quads; strip++)
            {
                final int base = strip * 4 * VERTEX;
                final float top = vertices[base + 1];
                final float row = top - 20.0F;
                assertEquals(top + 1.0F, vertices[base + 2 * VERTEX + 1], EPSILON);
                assertTrue(vertices[base] < vertices[base + VERTEX]);
                assertEquals((row + 0.5F) / ROWS, vertices[base + 3], EPSILON);
                assertEquals(vertices[base + 3], vertices[base + 2 * VERTEX + 3], EPSILON);
            }
        }
    }

    /**
     * An entry given a line table joins the batch of the entries of its texture, drawn as rectangles before and after
     * it; its raster is not used, so it is not drawn by the raster program.
     */
    @Test
    void testPlaneSharesBatch()
    {
        platform.attach(backend);
        final TextureStore store = backend.getTextureStore();
        final int texture = store.create(IMAGE_WIDTH, ROWS, new int[IMAGE_WIDTH * ROWS]);
        final int indexMap = store.createIndexMap(0, 0, IMAGE_WIDTH, ROWS, 1, new byte[IMAGE_WIDTH * ROWS]);
        final int linePalette = store.createLinePalette(1, 1, new int[1]);
        final LineTable table = new LineTable(2);
        commands.add(texture, 0, 0, 4, 4);
        commands.add(texture, 0, 0, IMAGE_WIDTH, ROWS).lines(table, 20, WrapMode.CLAMP).raster(indexMap, linePalette);
        commands.add(texture, 0, 0, 4, 4).position(40.0F, 0.0F);

        backend.present(commands);

        final FakeGl.Draw draw = gl.getDraws().get(0);
        assertEquals(1, backend.getDrawCalls());
        assertEquals(4 * QUAD, draw.count());
        assertEquals(0, draw.texture1());
        assertFalse(gl.getFragmentSource(draw.program()).contains(GlShaders.INDEX_MAP));
    }

    /**
     * A line scroll copies the frame inside its viewport into the target of the effects, without blending, then
     * draws the lines that change on the frame from the copy, with the sprite program, without blending nor scissor;
     * its draws are not counted as draw calls of the entries, and the entries after it are drawn with blending again.
     * A stage that changes no line draws nothing.
     */
    @Test
    void testLineScrollDraws()
    {
        platform.attach(backend);
        final int texture = backend.getTextureStore().create(4, 4, new int[16]);
        final LineTable table = new LineTable(HEIGHT);
        table.set(10, 10, -3 * ONE, ONE);
        table.set(11, 12, 0, ONE);
        commands.add(texture, 0, 0, 4, 4);
        commands.add(texture, 0, 0, 4, 4).layer(1);
        commands.lineScroll(0, table);

        backend.present(commands);

        final List<FakeGl.Draw> draws = gl.getDraws();
        final FakeGl.Draw entry = draws.get(0);
        final FakeGl.Draw copy = draws.get(1);
        final FakeGl.Draw strips = draws.get(2);
        final FakeGl.Draw above = draws.get(3);
        assertEquals(2, backend.getDrawCalls());
        assertNotEquals(entry.framebuffer(), copy.framebuffer());
        assertNotEquals(entry.program(), copy.program());
        assertFalse(copy.blend());
        assertArrayEquals(new int[]
        {
            0, 0, WIDTH, HEIGHT
        }, copy.scissor());
        assertEquals(entry.framebuffer(), strips.framebuffer());
        assertEquals(entry.program(), strips.program());
        assertEquals(3 * QUAD, strips.count());
        assertFalse(strips.blend());
        assertNull(strips.scissor());
        assertNotEquals(entry.texture(), strips.texture());
        assertEquals(entry.texture(), above.texture());
        assertTrue(above.blend());
        final float[] vertices = strips.vertices();
        assertEquals(0.0F, vertices[0], EPSILON);
        assertEquals(10.0F, vertices[1], EPSILON);
        assertEquals(3.0F, vertices[VERTEX], EPSILON);
        assertEquals(1.0F - 10.5F / HEIGHT, vertices[3], EPSILON);
        assertEquals(1.0F - 12.5F / HEIGHT, vertices[2 * 4 * VERTEX + 3], EPSILON);

        commands.clear();
        commands.add(texture, 0, 0, 4, 4);
        commands.lineScroll(0, new LineTable(HEIGHT));
        gl.clearDraws();

        backend.present(commands);

        assertEquals(1, backend.getDrawCalls());
        assertEquals(2, gl.getDraws().size());
        assertEquals(0, gl.getDraws().get(1).framebuffer());
    }

    /**
     * A line scroll in a viewport, after an additive entry clipped to another viewport, copies the frame inside its
     * own viewport only, without blending, and draws its strips without blending nor scissor.
     */
    @Test
    void testLineScrollInViewport()
    {
        platform.attach(backend);
        final int texture = backend.getTextureStore().create(4, 4, new int[16]);
        final LineTable table = new LineTable(HEIGHT);
        table.set(12, 12, 2 * ONE, ONE);
        commands.setViewport(new Viewport(2, 3, 5, 6));
        commands.add(texture, 0, 0, 4, 4).blend(BlendMode.ADDITIVE);
        commands.setViewport(new Viewport(8, 10, 40, 20));
        commands.lineScroll(0, table);
        commands.resetViewport();

        backend.present(commands);

        final FakeGl.Draw entry = gl.getDraws().get(0);
        final FakeGl.Draw copy = gl.getDraws().get(1);
        final FakeGl.Draw strips = gl.getDraws().get(2);
        assertTrue(entry.blend());
        assertFalse(copy.blend());
        assertArrayEquals(new int[]
        {
            8, HEIGHT - 30, 40, 20
        }, copy.scissor());
        GlFixtures.assertCut(copy, WIDTH, HEIGHT);
        assertFalse(strips.blend());
        assertNull(strips.scissor());
        assertEquals(entry.framebuffer(), strips.framebuffer());
        assertEquals(2 * QUAD, strips.count());
        assertEquals(46.0F, strips.vertices()[0], EPSILON);
        assertEquals(48.0F, strips.vertices()[VERTEX], EPSILON);
        assertEquals(8.0F, strips.vertices()[4 * VERTEX], EPSILON);
        assertEquals(46.0F, strips.vertices()[5 * VERTEX], EPSILON);
    }

    /**
     * An entry cut into more strips than a batch holds is drawn by as many batches as it takes, in the sprite pass
     * and in the pass of the normals, each strip once.
     */
    @Test
    void testMoreStripsThanBatch()
    {
        platform.attach(backend);
        final TextureStore store = backend.getTextureStore();
        final int texture = store.create(IMAGE_WIDTH, ROWS, new int[IMAGE_WIDTH * ROWS]);
        final int normals = store.create(IMAGE_WIDTH, ROWS, new int[IMAGE_WIDTH * ROWS]);
        final LineTable table = new LineTable(HEIGHT);
        for (int line = 0; line < HEIGHT; line++)
        {
            // A walk longer than its image at each pixel: one strip per pixel.
            table.set(line, line % ROWS, line * ONE, (IMAGE_WIDTH + 1) * ONE);
        }
        final int strips = (WIDTH - 1) * HEIGHT;
        commands.add(texture, 0, 0, IMAGE_WIDTH, ROWS).lines(table, WIDTH - 1, WrapMode.REPEAT);

        backend.present(commands);

        final int batches = strips / GlSprites.BATCH_QUADS + 1;
        assertEquals(batches, backend.getDrawCalls());
        int drawn = 0;
        for (int i = 0; i < batches; i++)
        {
            assertTrue(gl.getDraws().get(i).count() <= GlSprites.BATCH_QUADS * QUAD);
            drawn += gl.getDraws().get(i).count() / QUAD;
        }
        assertEquals(strips, drawn);

        commands.add(texture, 0, 0, 4, 4).normalMap(normals);
        commands.lighting(0, 0x808080);
        gl.clearDraws();

        backend.present(commands);

        int unmapped = 0;
        int most = 0;
        for (int i = 0; i < gl.getDraws().size(); i++)
        {
            final FakeGl.Draw draw = gl.getDraws().get(i);
            final boolean pass = gl.getFragmentSource(draw.program()).contains(GlShaders.MAPPED);
            if (pass && gl.getUniform(i, draw.program(), GlShaders.MAPPED)[0] < 0.5F)
            {
                unmapped += draw.count() / QUAD;
                most = Math.max(most, draw.count() / QUAD);
            }
        }
        assertEquals(strips, unmapped);
        assertEquals(GlNormalQuads.BATCH_QUADS, most);
    }

    /**
     * In a frame with a lighting and a normal map, the normals pass draws the strips of an entry given a line table,
     * without normal map, and the rectangle of the entry that has one.
     */
    @Test
    void testNormalsStrips()
    {
        platform.attach(backend);
        final TextureStore store = backend.getTextureStore();
        final int texture = store.create(IMAGE_WIDTH, ROWS, new int[IMAGE_WIDTH * ROWS]);
        final int normals = store.create(IMAGE_WIDTH, ROWS, new int[IMAGE_WIDTH * ROWS]);
        final LineTable table = new LineTable(3);
        commands.add(texture, 0, 0, IMAGE_WIDTH, ROWS).normalMap(normals);
        commands.add(texture, 0, 0, IMAGE_WIDTH, ROWS).lines(table, 20, WrapMode.CLAMP).normalMap(normals);
        commands.lighting(0, 0x808080);

        backend.present(commands);

        final int sprite = gl.getDraws().get(0).program();
        int quads = 0;
        int strips = 0;
        for (int i = 0; i < gl.getDraws().size(); i++)
        {
            final FakeGl.Draw draw = gl.getDraws().get(i);
            if (gl.getFragmentSource(draw.program()).contains(GlShaders.MAPPED))
            {
                final boolean mapped = gl.getUniform(i, draw.program(), GlShaders.MAPPED)[0] > 0.5F;
                quads += mapped ? draw.count() / QUAD : 0;
                strips += mapped ? 0 : draw.count() / QUAD;
            }
        }
        assertEquals(4 * QUAD, gl.getDraws().get(0).count());
        assertFalse(gl.getFragmentSource(sprite).contains(GlShaders.MAPPED));
        assertEquals(1, quads);
        assertEquals(3, strips);
    }

    /**
     * After a lost context a plane and a line scroll are drawn again with the objects of the new context.
     */
    @Test
    void testContextLoss()
    {
        platform.attach(backend);
        final int texture = backend.getTextureStore().create(IMAGE_WIDTH, ROWS, new int[IMAGE_WIDTH * ROWS]);
        final LineTable table = new LineTable(HEIGHT);
        table.set(5, 5, 4 * ONE, ONE);
        commands.add(texture, 0, 0, IMAGE_WIDTH, ROWS).lines(new LineTable(ROWS), WIDTH, WrapMode.REPEAT);
        commands.lineScroll(0, table);
        backend.present(commands);
        final List<FakeGl.Draw> before = List.copyOf(gl.getDraws());
        context.lose();
        gl.clearDraws();

        backend.present(commands);

        final List<FakeGl.Draw> after = gl.getDraws();
        assertEquals(before.size(), after.size());
        assertEquals(before.get(0).count(), after.get(0).count());
        assertNotEquals(before.get(0).program(), after.get(0).program());
        assertEquals(before.get(2).count(), after.get(2).count());
        assertNotEquals(before.get(2).texture(), after.get(2).texture());
        assertFalse(gl.isGone(after.get(2).texture()));
    }

    /**
     * Frames of planes and line scrolls allocate nothing in steady state, while their tables are rewritten, and upload
     * nothing.
     */
    @Test
    void testAllocation()
    {
        platform.attach(backend);
        final TextureStore store = backend.getTextureStore();
        final int texture = store.create(IMAGE_WIDTH, ROWS, new int[IMAGE_WIDTH * ROWS]);
        final int normals = store.create(IMAGE_WIDTH, ROWS, new int[IMAGE_WIDTH * ROWS]);
        final LineTable table = new LineTable(ROWS);
        final LineTable scroll = new LineTable(HEIGHT);
        commands.add(texture, 0, 0, IMAGE_WIDTH, ROWS).normalMap(normals);
        commands.add(texture, 0, 0, IMAGE_WIDTH, ROWS).position(0.0F, 20.0F).lines(table, WIDTH, WrapMode.REPEAT);
        commands.add(texture, 0, 0, IMAGE_WIDTH, ROWS).position(-5.5F, 2.0F).tint(0x80FF8040).lines(table, 40, WrapMode.CLAMP);
        commands.lineScroll(0, scroll);
        commands.lighting(1, 0x808080);
        backend.present(commands);
        final int uploads = gl.getUploads();
        gl.setRecording(false);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 10; i++)
            {
                plane(table, i * 3);
                scroll.set(i, HEIGHT - 1 - i, (i - 5) * ONE, i % 2 == 0 ? ONE : ONE / 2);
                backend.present(commands);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated <= ALLOCATION_TOLERANCE, "Allocated " + allocated);
        assertEquals(uploads, gl.getUploads());
    }
}
