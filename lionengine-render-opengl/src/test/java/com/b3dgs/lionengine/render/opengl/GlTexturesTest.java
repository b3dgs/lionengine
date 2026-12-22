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

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link GlTextures}: upload at the first use, again after a context loss, release, maximum size, one bulk
 * write per upload into a reused buffer (ADR-0047, ADR-0114, REQ-PLATFORM-002, REQ-PERF-002).
 */
final class GlTexturesTest
{
    /** Pixels of a 2 by 1 texture. */
    private static final int[] PIXELS =
    {
        0xFF102030, 0x80FF0001
    };

    /** Context of the test. */
    private final FakeGlContext context = new FakeGlContext();
    /** Binding of the test. */
    private final FakeGl gl = context.getFakeGl();
    /** Textures of the test. */
    private final GlTextures textures = new GlTextures(context);

    /**
     * A pixel becomes its RGBA bytes, red first in memory.
     */
    @Test
    void testRgba()
    {
        assertEquals(0xFF302010, GlTextures.toRgba(0xFF102030));
        assertEquals(0x80010000 | 0xFF, GlTextures.toRgba(0x80FF0001));
    }

    /**
     * A texture is uploaded at its first use only, as RGBA bytes with nearest-neighbor sampling.
     */
    @Test
    void testUpload()
    {
        final int texture = textures.create(2, 1, PIXELS);
        assertEquals(0, gl.getUploads());

        assertTrue(textures.bind(gl, texture, 1));
        assertTrue(textures.bind(gl, texture, 1));

        assertEquals(1, gl.getUploads());
        assertEquals(1, gl.getLiveTextures());
        assertEquals(2, textures.getWidth(texture));
        assertEquals(1, textures.getHeight(texture));
        final byte[] image = gl.getImage(1);
        assertArrayEquals(new byte[]
        {
            0x10, 0x20, 0x30, (byte) 0xFF, (byte) 0xFF, 0x00, 0x01, (byte) 0x80
        }, image);
    }

    /**
     * Each upload gives exactly the bytes of its own texture: a smaller texture after a larger one reuses the buffer
     * from its start, a larger one after it grows the buffer, and the same texture uploaded again gives the same
     * bytes.
     */
    @Test
    void testUploadReusedBuffer()
    {
        final int large = textures.create(2, 2, new int[]
        {
            0xFF010203, 0xFF040506, 0xFF070809, 0xFF0A0B0C
        });
        final int small = textures.create(1, 1, new int[]
        {
            0x7F112233
        });
        final int larger = textures.create(3, 1, new int[]
        {
            0xFFA0B0C0, 0xFFD0E0F0, 0x01020304
        });

        assertTrue(textures.bind(gl, large, 1));
        assertTrue(textures.bind(gl, small, 1));
        assertTrue(textures.bind(gl, larger, 1));
        context.lose();
        assertTrue(textures.bind(gl, small, 2));

        assertEquals(4, gl.getUploads());
        assertArrayEquals(new byte[]
        {
            0x01, 0x02, 0x03, (byte) 0xFF, 0x04, 0x05, 0x06, (byte) 0xFF, 0x07, 0x08, 0x09, (byte) 0xFF, 0x0A, 0x0B,
            0x0C, (byte) 0xFF
        }, gl.getImage(1));
        final byte[] smallImage =
        {
            0x11, 0x22, 0x33, 0x7F
        };
        assertArrayEquals(smallImage, gl.getImage(2));
        assertArrayEquals(new byte[]
        {
            (byte) 0xA0, (byte) 0xB0, (byte) 0xC0, (byte) 0xFF, (byte) 0xD0, (byte) 0xE0, (byte) 0xF0, (byte) 0xFF, 0x02,
            0x03, 0x04, 0x01
        }, gl.getImage(3));
        assertArrayEquals(smallImage, gl.getImage(4));
    }

    /**
     * A texture is uploaded again at its first use in a new context, under a new name.
     */
    @Test
    void testContextLoss()
    {
        final int texture = textures.create(2, 1, PIXELS);
        textures.bind(gl, texture, 1);
        context.lose();

        assertTrue(textures.bind(gl, texture, 2));

        assertEquals(2, gl.getUploads());
        assertEquals(1, gl.getLiveTextures());
    }

    /**
     * Preparing uploads at once with a current context, and waits for the first use without one; a released or unknown
     * texture is refused.
     */
    @Test
    void testPrepare()
    {
        final int first = textures.create(2, 1, PIXELS);
        final int second = textures.create(2, 1, PIXELS);
        context.setCurrent(false);
        textures.prepare(first);
        assertEquals(0, gl.getUploads());

        context.setCurrent(true);
        textures.prepare(second);
        assertEquals(1, gl.getUploads());

        textures.release(second);
        assertThrows(IllegalArgumentException.class, () -> textures.prepare(second));
        assertThrows(IllegalArgumentException.class, () -> textures.prepare(0));
        assertThrows(IllegalArgumentException.class, () -> textures.prepare(3));
    }

    /**
     * A release deletes the texture of the current context; without a context, or for a texture of a lost context,
     * the texture is only forgotten. A released texture draws nothing; its handle is never given again.
     */
    @Test
    void testRelease()
    {
        final int first = textures.create(2, 1, PIXELS);
        final int second = textures.create(2, 1, PIXELS);
        final int third = textures.create(2, 1, PIXELS);
        textures.bind(gl, first, 1);
        textures.bind(gl, second, 1);
        textures.bind(gl, third, 1);

        textures.release(first);
        assertEquals(2, gl.getLiveTextures());
        textures.release(first);
        assertFalse(textures.bind(gl, first, 1));

        context.setCurrent(false);
        textures.release(second);
        assertEquals(2, gl.getLiveTextures());

        context.setCurrent(true);
        context.lose();
        textures.release(third);
        assertEquals(0, gl.getLiveTextures());
        assertFalse(textures.isAlive(third));
        assertNotEquals(first, textures.create(1, 1, PIXELS));
    }

    /**
     * A texture larger than the maximum size of the context draws nothing and is not uploaded.
     */
    @Test
    void testMaximumSize()
    {
        gl.setMaxTextureSize(1);
        final int wide = textures.create(2, 1, PIXELS);
        final int small = textures.create(1, 1, PIXELS);

        assertFalse(textures.bind(gl, wide, 1));
        assertTrue(textures.bind(gl, small, 1));
        assertEquals(1, gl.getUploads());
    }

    /**
     * The preparation of a texture larger than the maximum size of the context tells it, with both sizes; the texture
     * stays alive, and the refusal ends in a context that can hold it. Without a current context nothing is told
     * (ADR-0460).
     */
    @Test
    void testPrepareTooLarge()
    {
        gl.setMaxTextureSize(1);
        final int wide = textures.create(2, 1, PIXELS);
        context.setCurrent(false);
        textures.prepare(wide);
        context.setCurrent(true);

        final IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
                                                              () -> textures.prepare(wide));

        assertTrue(refused.getMessage().endsWith("1: 2x1"), refused.getMessage());
        assertTrue(textures.isAlive(wide));
        assertEquals(0, gl.getUploads());
        textures.release(wide);
        assertFalse(textures.isAlive(wide));
    }

    /**
     * Invalid textures are refused; handles are distinct beyond the initial slots.
     */
    @Test
    void testCreate()
    {
        assertThrows(IllegalArgumentException.class, () -> textures.create(0, 1, PIXELS));
        assertThrows(IllegalArgumentException.class, () -> textures.create(1, 0, PIXELS));
        assertThrows(IllegalArgumentException.class, () -> textures.create(1, 1, null));
        assertThrows(IllegalArgumentException.class, () -> textures.create(2, 2, PIXELS));
        int previous = 0;
        for (int i = 0; i < 40; i++)
        {
            final int texture = textures.create(2, 1, PIXELS);
            assertTrue(texture > previous);
            assertTrue(textures.isAlive(texture));
            previous = texture;
        }
        assertFalse(textures.isAlive(previous + 1));
    }
}
