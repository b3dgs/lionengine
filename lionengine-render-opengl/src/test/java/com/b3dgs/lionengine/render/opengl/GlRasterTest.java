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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Tests of the rasters of the OpenGL renderer over the fake binding: the textures of an index map and of a line
 * palette, their units, the program and the uniforms of a batch with a raster, the batch breaks, one upload per update
 * and none otherwise, a lost context (ADR-0245, ADR-0248, REQ-RASTER-001, REQ-RASTER-005).
 */
final class GlRasterTest
{
    /** Logical frame width. */
    private static final int WIDTH = 64;
    /** Logical frame height. */
    private static final int HEIGHT = 48;
    /** Bytes a steady round may allocate: the noise of the measure. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Tolerance of the uniform values. */
    private static final float EPSILON = 1.0E-6F;
    /** Slots of the index map of the tests: a rectangle of 3 by 2 texels at (1, 1) of a texture of 4 by 4. */
    private static final byte[] SLOTS =
    {
        1, 2, 3, 0, 1, 2
    };
    /** Colors of the line palette of the tests: 3 colors on 5 lines. */
    private static final int[] COLORS =
    {
        0x010203, 0x040506, 0x070809, 0x111213, 0x141516, 0x171819, 0x212223, 0x242526, 0x272829, 0x313233, 0x343536,
        0x373839, 0x414243, 0x444546, 0x474849
    };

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
     * A batch of entries with a raster is drawn by the raster program with its index map on the unit 1 and its line
     * palette on the unit 2; an entry without raster after it is drawn by the sprite program in another batch. The
     * index map is a one-byte texture of its rectangle with a border of the slot 0, each byte the coordinate of the
     * column of its slot; the line palette has sides that are powers of two, a transparent first column, opaque
     * colors, and its last line repeated on the rows after it.
     */
    @Test
    void testBatch()
    {
        platform.attach(backend);
        final TextureStore store = backend.getTextureStore();
        final int texture = store.create(4, 4, new int[16]);
        final int indexMap = store.createIndexMap(1, 1, 3, 2, 3, SLOTS);
        final int linePalette = store.createLinePalette(3, 5, COLORS.clone());
        commands.add(texture, 0, 0, 4, 4).raster(indexMap, linePalette);
        commands.add(texture, 0, 0, 4, 4).position(8.0F, 0.0F).raster(indexMap, linePalette);
        commands.add(texture, 0, 0, 4, 4).position(16.0F, 0.0F);

        backend.present(commands);

        final List<FakeGl.Draw> draws = gl.getDraws();
        final FakeGl.Draw rastered = draws.get(0);
        final FakeGl.Draw plain = draws.get(1);
        assertEquals(12, rastered.count());
        assertEquals(6, plain.count());
        assertNotEquals(rastered.program(), plain.program());
        assertTrue(gl.getFragmentSource(rastered.program()).contains(GlShaders.INDEX_MAP));
        assertFalse(gl.getFragmentSource(plain.program()).contains(GlShaders.INDEX_MAP));
        assertEquals(rastered.texture(), plain.texture());
        final int map = rastered.texture1();
        final int palette = rastered.texture2();
        assertEquals(GlValues.LUMINANCE, gl.getFormat(map));
        assertEquals(5, gl.getWidth(map));
        assertEquals(4, gl.getHeight(map));
        final byte zero = (byte) GlRasters.slotByte(0, 4);
        final byte one = (byte) GlRasters.slotByte(1, 4);
        final byte two = (byte) GlRasters.slotByte(2, 4);
        final byte three = (byte) GlRasters.slotByte(3, 4);
        assertArrayEquals(new byte[]
        {
            zero, zero, zero, zero, zero, zero, one, two, three, zero, zero, zero, one, two, zero, zero, zero, zero,
            zero, zero
        }, gl.getImage(map));
        assertEquals(GlValues.RGBA, gl.getFormat(palette));
        assertEquals(4, gl.getWidth(palette));
        assertEquals(8, gl.getHeight(palette));
        final byte[] image = gl.getImage(palette);
        assertArrayEquals(new byte[]
        {
            0, 0, 0, 0, 0x01, 0x02, 0x03, (byte) 0xFF, 0x04, 0x05, 0x06, (byte) 0xFF, 0x07, 0x08, 0x09, (byte) 0xFF
        }, java.util.Arrays.copyOf(image, 16));
        for (int row = 4; row < 8; row++)
        {
            assertEquals(0, image[row * 16 + 3], "Row " + row);
            assertEquals(0x41, image[row * 16 + 4], "Row " + row);
            assertEquals(0x49, image[row * 16 + 14], "Row " + row);
            assertEquals((byte) 0xFF, image[row * 16 + 15], "Row " + row);
        }
    }

    /**
     * The uniforms of a batch with a raster: the units of the three textures, the size of the texture of the entries
     * and of one of its texels, the scale and the offset from a texture coordinate, then from a texel of that
     * texture, to its place in the texture of the index map, the height of the frame and one over the height of the
     * texture of the line palette. The index map is uploaded with an unpack alignment of 1, set back to 4, and the
     * unit 0 is left active.
     */
    @Test
    void testUniforms()
    {
        platform.attach(backend);
        final TextureStore store = backend.getTextureStore();
        final int texture = store.create(8, 4, new int[32]);
        final int indexMap = store.createIndexMap(3, 1, 3, 2, 3, SLOTS);
        final int linePalette = store.createLinePalette(3, 5, COLORS.clone());
        commands.add(texture, 0, 0, 4, 4).raster(indexMap, linePalette);

        backend.present(commands);

        final int program = gl.getDraws().get(0).program();
        assertEquals(0.0F, gl.getUniform(program, GlShaders.TEXTURE)[0]);
        assertEquals(1.0F, gl.getUniform(program, GlShaders.INDEX_MAP)[0]);
        assertEquals(2.0F, gl.getUniform(program, GlShaders.PALETTE)[0]);
        assertPair(8.0F, 4.0F, gl.getUniform(program, GlShaders.TEXTURE_SIZE));
        assertPair(1.0F / 8.0F, 1.0F / 4.0F, gl.getUniform(program, GlShaders.TEXEL));
        assertPair(8.0F / 5.0F, 1.0F, gl.getUniform(program, GlShaders.MAP_SCALE));
        assertPair(-2.0F / 5.0F, 0.0F, gl.getUniform(program, GlShaders.MAP_OFFSET));
        assertPair(1.0F / 5.0F, 1.0F / 4.0F, gl.getUniform(program, GlShaders.MAP_TEXEL));
        assertPair(-2.0F / 5.0F, 0.0F, gl.getUniform(program, GlShaders.MAP_ORIGIN));
        assertPair(HEIGHT, 1.0F / 8.0F, gl.getUniform(program, GlShaders.LINE));
        assertEquals(FakeGl.DEFAULT_UNPACK_ALIGNMENT, gl.getUnpackAlignment());
        assertEquals(0, gl.getActiveUnit());
    }

    /**
     * Checks the two values of a uniform.
     *
     * @param first The first value expected.
     * @param second The second value expected.
     * @param values The values of the uniform.
     */
    private static void assertPair(float first, float second, float[] values)
    {
        assertEquals(first, values[0], EPSILON);
        assertEquals(second, values[1], EPSILON);
    }

    /**
     * The fragment shader of the raster program has two ways: where the fragment stage has high precision, and on
     * the desktop, it finds its texel once and reads the texture and the index map at its center; with medium
     * precision only it reads both with the coordinates of the vertex stage, without arithmetic. The header of the
     * version 100 chooses by the precision of the device, with the samplers at that precision; the header of the
     * version 120 always takes the first way.
     */
    @Test
    void testShaderWays()
    {
        platform.attach(backend);
        final TextureStore store = backend.getTextureStore();
        final int texture = store.create(4, 4, new int[16]);
        commands.add(texture, 0, 0, 4, 4)
                .raster(store.createIndexMap(1, 1, 3, 2, 3, SLOTS), store.createLinePalette(3, 5, COLORS.clone()));

        backend.present(commands);

        final int program = gl.getDraws().get(0).program();
        final String fragment = gl.getFragmentSource(program);
        assertEquals(GlShaders.rasterFragmentHeader(GlShaders.ES_100) + GlShaders.RASTER_FRAGMENT, fragment);
        assertEquals(GlShaders.vertexHeader(GlShaders.ES_100) + GlShaders.RASTER_VERTEX, gl.getVertexSource(program));
        final String texel = "#ifdef " + GlShaders.RASTER_TEXEL;
        final int first = fragment.indexOf(texel, fragment.indexOf("void main()"));
        final int other = fragment.indexOf("#else", first);
        final String exact = fragment.substring(first, other);
        final String direct = fragment.substring(other, fragment.indexOf("#endif", other));
        assertTrue(exact.contains("floor(v_texCoord * u_size)"), exact);
        assertTrue(exact.contains("texture2D(u_indexMap, center * u_mapTexel + u_mapOrigin)"), exact);
        assertTrue(direct.contains("texture2D(u_texture, v_texCoord)"), direct);
        assertTrue(direct.contains("texture2D(u_indexMap, v_mapCoord)"), direct);
        final String header = GlShaders.rasterFragmentHeader(GlShaders.ES_100);
        final int high = header.lastIndexOf("#ifdef GL_FRAGMENT_PRECISION_HIGH");
        final int medium = header.indexOf("#else", high);
        assertTrue(header.substring(high, medium).contains(GlShaders.DEFINE_RASTER_TEXEL), header);
        assertTrue(header.substring(high, medium).contains("precision highp sampler2D;"), header);
        assertFalse(header.substring(medium).contains(GlShaders.RASTER_TEXEL), header);
        assertTrue(header.substring(medium).contains("precision mediump sampler2D;"), header);
        assertTrue(GlShaders.rasterFragmentHeader(GlShaders.DESKTOP_120).endsWith(GlShaders.DEFINE_RASTER_TEXEL));
        assertFalse(GlShaders.rasterFragmentHeader(GlShaders.DESKTOP_120).contains("precision"));
    }

    /**
     * Each batch of a frame is drawn with the uniforms and the textures of its own raster: a batch with another
     * texture and another index map sets the uniforms that differ and binds again, and the first raster drawn again
     * gets its own back; a raster drawn after a stage, whose pass put a normal map on a texture unit of the raster, is
     * bound again.
     */
    @Test
    void testRastersOfAFrame()
    {
        platform.attach(backend);
        final TextureStore store = backend.getTextureStore();
        final int texture = store.create(8, 4, new int[32]);
        final int other = store.create(4, 4, new int[16]);
        final int indexMap = store.createIndexMap(3, 1, 3, 2, 3, SLOTS);
        final int whole = store.createIndexMap(0, 0, 4, 4, 3, new byte[16]);
        final int linePalette = store.createLinePalette(3, 5, COLORS.clone());
        commands.add(texture, 0, 0, 4, 4).raster(indexMap, linePalette);
        commands.add(other, 0, 0, 4, 4).raster(whole, linePalette);
        commands.add(texture, 0, 0, 4, 4).raster(indexMap, linePalette);
        commands.add(texture, 0, 0, 4, 4).layer(1).raster(indexMap, linePalette);
        commands.add(other, 0, 0, 4, 4).position(8.0F, 8.0F).normalMap(other);
        commands.lighting(0, 0x404040);
        commands.light(4.0F, 4.0F, 8.0F, 0xFFC080, 1.5F);

        backend.present(commands);

        final int program = gl.getDraws().get(0).program();
        final List<FakeGl.Draw> draws = gl.getDraws().stream().filter(draw -> draw.program() == program).toList();
        assertEquals(4, draws.size());
        final FakeGl.Draw first = draws.get(0);
        final FakeGl.Draw second = draws.get(1);
        final FakeGl.Draw third = draws.get(2);
        final FakeGl.Draw last = draws.get(3);
        assertNotEquals(first.texture1(), second.texture1());
        assertEquals(first.texture2(), second.texture2());
        assertEquals(first.texture1(), third.texture1());
        assertEquals(first.texture1(), last.texture1());
        assertEquals(first.texture2(), last.texture2());
        assertNotEquals(gl.getDraws().indexOf(third) + 1, gl.getDraws().indexOf(last));
        for (final int own : new int[]
        {
            0, 2, gl.getDraws().indexOf(last)
        })
        {
            assertPair(8.0F, 4.0F, gl.getUniform(own, program, GlShaders.TEXTURE_SIZE));
            assertPair(1.0F / 8.0F, 1.0F / 4.0F, gl.getUniform(own, program, GlShaders.TEXEL));
            assertPair(8.0F / 5.0F, 1.0F, gl.getUniform(own, program, GlShaders.MAP_SCALE));
            assertPair(-2.0F / 5.0F, 0.0F, gl.getUniform(own, program, GlShaders.MAP_OFFSET));
            assertPair(1.0F / 5.0F, 1.0F / 4.0F, gl.getUniform(own, program, GlShaders.MAP_TEXEL));
            assertPair(-2.0F / 5.0F, 0.0F, gl.getUniform(own, program, GlShaders.MAP_ORIGIN));
        }
        assertPair(4.0F, 4.0F, gl.getUniform(1, program, GlShaders.TEXTURE_SIZE));
        assertPair(1.0F / 4.0F, 1.0F / 4.0F, gl.getUniform(1, program, GlShaders.TEXEL));
        assertPair(4.0F / 5.0F, 4.0F / 5.0F, gl.getUniform(1, program, GlShaders.MAP_SCALE));
        assertPair(0.0F, 0.0F, gl.getUniform(1, program, GlShaders.MAP_OFFSET));
        assertPair(1.0F / 5.0F, 1.0F / 5.0F, gl.getUniform(1, program, GlShaders.MAP_TEXEL));
        assertPair(0.0F, 0.0F, gl.getUniform(1, program, GlShaders.MAP_ORIGIN));
    }

    /**
     * Two batches of a frame that share a raster and the size of their textures bind the textures of the raster once
     * and set no uniform again: the second batch costs one texture binding, as a batch without raster.
     */
    @Test
    void testSharedRaster()
    {
        platform.attach(backend);
        final TextureStore store = backend.getTextureStore();
        final int texture = store.create(4, 4, new int[16]);
        final int other = store.create(4, 4, new int[16]);
        final int indexMap = store.createIndexMap(0, 0, 4, 4, 3, new byte[16]);
        final int linePalette = store.createLinePalette(3, 5, COLORS.clone());
        commands.add(texture, 0, 0, 4, 4).raster(indexMap, linePalette);
        backend.present(commands);
        backend.present(commands);
        final int binds = gl.getTextureBinds();
        final int uniforms = gl.getUniformCalls();
        backend.present(commands);
        final int frameBinds = gl.getTextureBinds() - binds;
        final int frameUniforms = gl.getUniformCalls() - uniforms;
        commands.add(other, 0, 0, 4, 4).position(8.0F, 0.0F).raster(indexMap, linePalette);
        backend.present(commands);
        gl.clearDraws();
        final int before = gl.getTextureBinds();
        final int set = gl.getUniformCalls();

        backend.present(commands);

        assertEquals(2, gl.getDraws().stream().filter(draw -> draw.program() == gl.getDraws().get(0).program()).count());
        assertEquals(frameBinds + 1, gl.getTextureBinds() - before);
        assertEquals(frameUniforms, gl.getUniformCalls() - set);
    }

    /**
     * Preparing an index map or a line palette makes its texture at once, so that the first frame that draws with it
     * uploads nothing more; a prepared line palette that changes is uploaded again at the next frame.
     */
    @Test
    void testPrepare()
    {
        platform.attach(backend);
        final TextureStore store = backend.getTextureStore();
        final int texture = store.create(4, 4, new int[16]);
        final int indexMap = store.createIndexMap(1, 1, 3, 2, 3, SLOTS);
        final int linePalette = store.createLinePalette(3, 5, COLORS.clone());
        commands.add(texture, 0, 0, 4, 4).raster(indexMap, linePalette);
        backend.present(new CommandBuffer(WIDTH, HEIGHT, 1));
        final int before = gl.getUploads();

        store.prepare(texture);
        store.prepare(indexMap);
        store.prepare(linePalette);
        store.prepare(indexMap);
        store.prepare(linePalette);

        assertEquals(before + 3, gl.getUploads());
        assertEquals(FakeGl.DEFAULT_UNPACK_ALIGNMENT, gl.getUnpackAlignment());
        backend.present(commands);
        assertEquals(before + 3, gl.getUploads());
        final FakeGl.Draw draw = gl.getDraws().get(gl.getDraws().size() - 1);
        assertEquals(GlValues.LUMINANCE, gl.getFormat(draw.texture1()));
        assertEquals(GlValues.RGBA, gl.getFormat(draw.texture2()));
        store.update(linePalette);
        backend.present(commands);
        assertEquals(before + 4, gl.getUploads());
    }

    /**
     * The preparation of an index map or of a line palette the context cannot hold, whose entries would be drawn
     * without their raster, tells it with the maximum size and the size asked for; it stays alive and is released as
     * any other. An index map that only passes the maximum size is prepared for the texels below it, and nothing is
     * told without a current context (ADR-0479).
     */
    @Test
    void testPrepareTooLarge()
    {
        gl.setMaxTextureSize(4);
        final TextureStore store = backend.getTextureStore();
        final int right = store.createIndexMap(4, 0, 3, 2, 3, SLOTS);
        final int below = store.createIndexMap(0, 4, 3, 2, 3, SLOTS);
        final int partial = store.createIndexMap(2, 0, 3, 2, 3, SLOTS);
        final int lines = store.createLinePalette(3, 5, COLORS.clone());
        final int colors = store.createLinePalette(4, 3, COLORS.clone());
        context.setCurrent(false);
        store.prepare(right);
        store.prepare(lines);
        context.setCurrent(true);

        assertRefused(store, right, "4: 3x2 at 4,0");
        assertRefused(store, below, "4: 3x2 at 0,4");
        assertRefused(store, lines, "4: 3 colors, 5 lines");
        assertRefused(store, colors, "4: 4 colors, 3 lines");
        assertEquals(0, gl.getUploads());
        store.prepare(partial);
        assertEquals(1, gl.getUploads());
        store.update(lines);
        gl.setMaxTextureSize(8);
        context.lose();
        store.prepare(lines);
        store.prepare(right);
        assertEquals(3, gl.getUploads());
        store.release(lines);
        assertThrows(IllegalArgumentException.class, () -> store.prepare(lines));
    }

    /**
     * Checks that the preparation of a raster resource is refused.
     *
     * @param store The store.
     * @param handle The handle.
     * @param end The end of the message: the maximum size, then the size asked for.
     */
    private static void assertRefused(TextureStore store, int handle, String end)
    {
        final IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
                                                              () -> store.prepare(handle));
        assertTrue(refused.getMessage().endsWith(end), refused.getMessage());
    }

    /**
     * The texture of an index map has a border of the slot 0 only where a texture may have texels beyond its
     * rectangle: none at the left or at the top of a rectangle that starts at 0, none at the right or at the bottom
     * of one that reaches the largest texture of the device, and the part of a rectangle beyond that size is left
     * out. An index map that starts beyond that size, or a line palette of more lines, is not applied.
     */
    @Test
    void testBorders()
    {
        gl.setMaxTextureSize(4);
        platform.attach(backend);
        final TextureStore store = backend.getTextureStore();
        final int texture = store.create(4, 4, new int[16]);
        final byte[] slots =
        {
            1, 2, 3, 1, 2, 3, 1, 2, 3, 1, 2, 3
        };
        final int whole = store.createIndexMap(0, 0, 4, 3, 3, slots);
        final int end = store.createIndexMap(1, 2, 3, 2, 3, SLOTS);
        final int wide = store.createIndexMap(2, 0, 6, 2, 3, slots);
        final int beyond = store.createIndexMap(4, 0, 3, 2, 3, SLOTS);
        final int linePalette = store.createLinePalette(3, 4, COLORS.clone());
        final int tall = store.createLinePalette(3, 5, COLORS.clone());
        commands.add(texture, 0, 0, 4, 4).raster(whole, linePalette);
        commands.add(texture, 0, 0, 4, 4).raster(end, linePalette);
        commands.add(texture, 0, 0, 4, 4).raster(wide, linePalette);
        commands.add(texture, 0, 0, 4, 4).raster(beyond, linePalette);
        commands.add(texture, 0, 0, 4, 4).raster(whole, tall);

        backend.present(commands);

        final List<FakeGl.Draw> draws = gl.getDraws();
        final byte zero = (byte) GlRasters.slotByte(0, 4);
        final byte one = (byte) GlRasters.slotByte(1, 4);
        final byte two = (byte) GlRasters.slotByte(2, 4);
        final byte three = (byte) GlRasters.slotByte(3, 4);
        assertEquals(4, gl.getWidth(draws.get(0).texture1()));
        assertEquals(4, gl.getHeight(draws.get(0).texture1()));
        assertArrayEquals(new byte[]
        {
            one, two, three, one, two, three, one, two, three, one, two, three, zero, zero, zero, zero
        }, gl.getImage(draws.get(0).texture1()));
        assertEquals(4, gl.getWidth(draws.get(1).texture1()));
        assertEquals(3, gl.getHeight(draws.get(1).texture1()));
        assertArrayEquals(new byte[]
        {
            zero, zero, zero, zero, zero, one, two, three, zero, zero, one, two
        }, gl.getImage(draws.get(1).texture1()));
        assertArrayEquals(new byte[]
        {
            zero, one, two, zero, one, two, zero, zero, zero
        }, gl.getImage(draws.get(2).texture1()));
        assertEquals(draws.get(0).program(), draws.get(2).program());
        assertNotEquals(draws.get(0).program(), draws.get(3).program());
        assertEquals(draws.get(3).program(), draws.get(4).program());
    }

    /**
     * A frame whose tables did not change uploads nothing; a changed line palette is one upload at the next frame
     * that draws with it, and an update without a frame that draws it uploads nothing.
     */
    @Test
    void testUploads()
    {
        platform.attach(backend);
        final TextureStore store = backend.getTextureStore();
        final int texture = store.create(4, 4, new int[16]);
        final int indexMap = store.createIndexMap(1, 1, 3, 2, 3, SLOTS);
        final int[] colors = COLORS.clone();
        final int linePalette = store.createLinePalette(3, 5, colors);
        final int other = store.createLinePalette(3, 5, COLORS.clone());
        commands.add(texture, 0, 0, 4, 4).raster(indexMap, linePalette);
        backend.present(commands);
        assertEquals(3, gl.getUploads());

        backend.present(commands);
        backend.present(commands);
        assertEquals(3, gl.getUploads());

        colors[0] = 0xABCDEF;
        store.update(linePalette);
        store.update(linePalette);
        store.update(other);
        backend.present(commands);
        backend.present(commands);
        assertEquals(4, gl.getUploads());
        final byte[] image = gl.getImage(gl.getDraws().get(gl.getDraws().size() - 2).texture2());
        assertEquals((byte) 0xAB, image[4]);
        assertEquals((byte) 0xCD, image[5]);
        assertEquals((byte) 0xEF, image[6]);
    }

    /**
     * An entry whose raster does not apply is drawn by the sprite program, in the batch of the entries without raster
     * of its texture when their handles are the same; a released resource frees its texture.
     */
    @Test
    void testNotApplied()
    {
        platform.attach(backend);
        final TextureStore store = backend.getTextureStore();
        final int texture = store.create(4, 4, new int[16]);
        final int indexMap = store.createIndexMap(0, 0, 4, 4, 3, new byte[16]);
        final int linePalette = store.createLinePalette(3, 5, COLORS.clone());
        final int fewer = store.createLinePalette(2, 5, COLORS.clone());
        commands.add(texture, 0, 0, 4, 4).raster(indexMap, linePalette);
        backend.present(commands);
        final int raster = gl.getDraws().get(0).program();
        final int textures = gl.getLiveTextures();
        gl.clearDraws();
        commands.clear();
        store.release(linePalette);
        commands.add(texture, 0, 0, 4, 4).raster(indexMap, linePalette);
        commands.add(texture, 0, 0, 4, 4).raster(indexMap, fewer);
        commands.add(texture, 0, 0, 4, 4).raster(texture, texture);
        commands.add(texture, 0, 0, 4, 4);
        commands.add(indexMap, 0, 0, 4, 4);

        backend.present(commands);

        assertEquals(textures - 1, gl.getLiveTextures());
        final List<FakeGl.Draw> draws = gl.getDraws();
        int quads = 0;
        for (final FakeGl.Draw draw : draws.subList(0, draws.size() - 1))
        {
            assertNotEquals(raster, draw.program());
            quads += draw.count() / 6;
        }
        assertEquals(4, quads);
    }

    /**
     * After a lost context the textures of a raster are made again from the arrays kept, with a new program that gets
     * every uniform again.
     */
    @Test
    void testContextLoss()
    {
        platform.attach(backend);
        final TextureStore store = backend.getTextureStore();
        final int texture = store.create(4, 4, new int[16]);
        final int indexMap = store.createIndexMap(1, 1, 3, 2, 3, SLOTS);
        final int linePalette = store.createLinePalette(3, 5, COLORS.clone());
        commands.add(texture, 0, 0, 4, 4).raster(indexMap, linePalette);
        backend.present(commands);
        final FakeGl.Draw before = gl.getDraws().get(0);
        context.lose();
        gl.clearDraws();

        backend.present(commands);

        final FakeGl.Draw after = gl.getDraws().get(0);
        assertEquals(6, gl.getUploads());
        assertNotEquals(before.program(), after.program());
        assertPair(4.0F, 4.0F, gl.getUniform(0, after.program(), GlShaders.TEXTURE_SIZE));
        assertPair(1.0F / 5.0F, 1.0F / 4.0F, gl.getUniform(0, after.program(), GlShaders.MAP_TEXEL));
        assertPair(HEIGHT, 1.0F / 8.0F, gl.getUniform(0, after.program(), GlShaders.LINE));
        assertEquals(1.0F, gl.getUniform(0, after.program(), GlShaders.INDEX_MAP)[0]);
        assertNotEquals(before.texture1(), after.texture1());
        assertNotEquals(before.texture2(), after.texture2());
        assertTrue(gl.isGone(before.texture1()));
        assertFalse(gl.isGone(after.texture1()));
        assertEquals(GlValues.LUMINANCE, gl.getFormat(after.texture1()));
    }

    /**
     * Steady frames with batches drawn with and without raster allocate nothing, a line palette updated and uploaded
     * at each frame included (REQ-PERF-001).
     */
    @Test
    void testAllocation()
    {
        platform.attach(backend);
        final TextureStore store = backend.getTextureStore();
        final int texture = store.create(4, 4, new int[16]);
        final int indexMap = store.createIndexMap(1, 1, 3, 2, 3, SLOTS);
        final int[] colors = COLORS.clone();
        final int linePalette = store.createLinePalette(3, 5, colors);
        commands.add(texture, 0, 0, 4, 4).raster(indexMap, linePalette);
        commands.add(texture, 0, 0, 4, 4).position(8.0F, 0.0F);
        commands.add(texture, 0, 0, 4, 4).position(16.0F, 0.0F).raster(indexMap, linePalette);
        backend.present(commands);
        final int uploads = gl.getUploads();
        gl.setRecording(false);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 10; i++)
            {
                colors[0] = i;
                store.update(linePalette);
                backend.present(commands);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated <= ALLOCATION_TOLERANCE, "Allocated " + allocated);
        assertTrue(gl.getUploads() >= uploads + 10, "Uploads " + gl.getUploads());
    }
}
