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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.render.TextureSampling;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.render.WrapMode;

/**
 * Tests of the smooth textures of the OpenGL renderer, by the calls it makes: the bytes uploaded, the filters, the
 * reduced images and the program of the entries (ADR-0643, REQ-SPRITE-025).
 */
final class GlSamplingTest
{
    /** Logical frame width. */
    private static final int WIDTH = 64;
    /** Logical frame height. */
    private static final int HEIGHT = 48;
    /** Pixels of a 2 by 1 texture. */
    private static final int[] PIXELS =
    {
        0xFF102030, 0x80FF0001
    };

    /** Context. */
    private final FakeGlContext context = new FakeGlContext();
    /** Calls recorded. */
    private final FakeGl gl = context.getFakeGl();
    /** Textures. */
    private final GlTextures textures = new GlTextures(context);
    /** Backend. */
    private final GlRenderBackend backend = new GlRenderBackend(GlFixtures.platform(WIDTH, HEIGHT, context),
                                                                GlFixtures.resources());
    /** Textures of the backend. */
    private final TextureStore store = backend.getTextureStore();
    /** Commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 4);

    /**
     * Presents the commands.
     *
     * @return The draws made in the logical frame.
     */
    private List<FakeGl.Draw> present()
    {
        gl.clearDraws();
        backend.present(commands);
        return gl.getDraws().stream().filter(draw -> draw.framebuffer() != 0).toList();
    }

    /**
     * Each channel is multiplied by the alpha, rounded half up.
     */
    @Test
    void testPremultiply()
    {
        assertEquals(0xFF102030, GlTextures.premultiply(0xFF102030));
        assertEquals(0x80800001, GlTextures.premultiply(0x80FF0001));
        assertEquals(0x00000000, GlTextures.premultiply(0x00FFFFFF));
    }

    /**
     * A smooth texture is uploaded premultiplied, mixed when enlarged and reduced, its reduced images made once per
     * upload; a sharp one has none.
     */
    @Test
    void testUpload()
    {
        final int smooth = textures.create(2, 1, PIXELS, TextureSampling.SMOOTH);
        final int sharp = textures.create(2, 1, PIXELS, TextureSampling.SHARP);
        assertTrue(textures.isSmooth(smooth));
        assertFalse(textures.isSmooth(sharp));
        assertFalse(textures.isSmooth(sharp + 1));

        assertTrue(textures.bind(gl, smooth, 1));
        assertTrue(textures.bind(gl, smooth, 1));
        assertTrue(textures.bind(gl, sharp, 1));

        assertArrayEquals(new byte[]
        {
            0x10, 0x20, 0x30, (byte) 0xFF, (byte) 0x80, 0x00, 0x01, (byte) 0x80
        }, gl.getImage(1));
        assertEquals(1, gl.getMipmaps(1));
        assertEquals(GlValues.LINEAR_MIPMAP_LINEAR, gl.getMinFilter(1));
        assertEquals(0, gl.getMipmaps(2));
        assertEquals(GlValues.NEAREST, gl.getMinFilter(2));

        context.lose();
        assertTrue(textures.bind(gl, smooth, 2));
        assertEquals(1, gl.getMipmaps(3));
        assertEquals(GlValues.LINEAR_MIPMAP_LINEAR, gl.getMinFilter(3));
    }

    /**
     * A texture whose sides are not powers of two has reduced images only where the context makes them, which another
     * context may not.
     */
    @Test
    void testAnySize()
    {
        final int smooth = textures.create(3, 1, new int[3], TextureSampling.SMOOTH);
        final int high = textures.create(1, 3, new int[3], TextureSampling.SMOOTH);
        assertTrue(textures.bind(gl, smooth, 1));
        assertTrue(textures.bind(gl, high, 1));
        assertEquals(0, gl.getMipmaps(1));
        assertEquals(0, gl.getMipmaps(2));
        assertEquals(GlValues.LINEAR, gl.getMinFilter(1));

        context.lose();
        context.setMipmapsOfAnySize(true);
        assertTrue(textures.bind(gl, smooth, 2));
        assertEquals(1, gl.getMipmaps(3));
        assertEquals(GlValues.LINEAR_MIPMAP_LINEAR, gl.getMinFilter(3));

        context.lose();
        context.setMipmapsOfAnySize(false);
        assertTrue(textures.bind(gl, smooth, 3));
        assertEquals(0, gl.getMipmaps(4));
        assertEquals(GlValues.LINEAR, gl.getMinFilter(4));
    }

    /**
     * A bind for the nearest texel or for a repeated picture changes the filter, the next usual one gives it back, and a
     * sharp texture never changes.
     */
    @Test
    void testFilters()
    {
        final int smooth = textures.create(2, 1, PIXELS, TextureSampling.SMOOTH);
        final int sharp = textures.create(2, 1, PIXELS);
        assertTrue(textures.bindNearest(gl, smooth, 1));
        assertEquals(GlValues.NEAREST, gl.getMinFilter(1));
        assertTrue(textures.bindRepeated(gl, smooth, 1));
        assertEquals(GlValues.LINEAR, gl.getMinFilter(1));
        assertTrue(textures.bind(gl, smooth, 1));
        assertEquals(GlValues.LINEAR_MIPMAP_LINEAR, gl.getMinFilter(1));
        assertTrue(textures.bindRepeated(gl, sharp, 1));
        assertEquals(GlValues.NEAREST, gl.getMinFilter(2));
    }

    /**
     * The reduced images of a texture drawn into are made again after each drawing.
     */
    @Test
    void testTarget()
    {
        final int target = store.createTarget(8, 4, TextureSampling.SMOOTH);
        final CommandBuffer drawing = new CommandBuffer(8, 4, 1);
        drawing.add(store.create(2, 1, PIXELS), 0, 0, 2, 1);
        backend.draw(target, drawing);
        commands.add(target, 0, 0, 8, 4);
        final int name = present().get(0).texture();
        final int first = gl.getMipmaps(name);
        backend.drawOver(target, drawing);

        assertTrue(first > 0);
        assertEquals(first + 1, gl.getMipmaps(name));
    }

    /**
     * The entries of a smooth texture are drawn at once by the program of the meshes, which knows the picture of each in
     * its page; a sharp one between them keeps its order and its own program.
     */
    @Test
    void testProgram()
    {
        final int smooth = store.create(2, 1, PIXELS, TextureSampling.SMOOTH);
        final int sharp = store.create(2, 1, PIXELS);
        commands.add(smooth, 0, 0, 1, 1);
        commands.add(smooth, 1, 0, 1, 1);
        commands.add(sharp, 0, 0, 2, 1);
        commands.add(smooth, 0, 0, 2, 1).mesh(Mesh.grid(1, 1, 2, 1), WrapMode.REPEAT);

        final List<FakeGl.Draw> draws = present();

        assertEquals(3, draws.size());
        final int program = draws.get(0).program();
        assertEquals(12, draws.get(0).count());
        assertEquals(1.0F, gl.getUniform(0, program, GlShapeShaders.SMOOTH)[0]);
        assertEquals(1.0F, gl.getUniform(0, program, GlShaders.PREMULTIPLIED_TEXTURE)[0]);
        assertNotEquals(program, draws.get(1).program());
        assertEquals(program, draws.get(2).program());
        assertEquals(GlValues.LINEAR, gl.getMinFilter(draws.get(0).texture()));
    }

    /**
     * An entry with a line table or with a raster reads the nearest texel of a smooth texture, whose colors are
     * premultiplied still.
     */
    @Test
    void testNearest()
    {
        final int smooth = store.create(2, 1, PIXELS, TextureSampling.SMOOTH);
        commands.add(smooth, 0, 0, 2, 1).lines(new LineTable(2), 2, WrapMode.CLAMP);
        final FakeGl.Draw strips = present().get(0);
        assertEquals(GlValues.NEAREST, gl.getMinFilter(strips.texture()));
        assertEquals(1.0F, gl.getUniform(0, strips.program(), GlShaders.PREMULTIPLIED_TEXTURE)[0]);

        commands.clear();
        commands.add(smooth, 0, 0, 2, 1)
                .raster(store.createIndexMap(0, 0, 2, 1, 1, new byte[2]),
                        store.createLinePalette(1, HEIGHT, new int[HEIGHT]));
        final FakeGl.Draw raster = present().get(0);
        assertEquals(GlValues.NEAREST, gl.getMinFilter(raster.texture()));
        assertEquals(0.0F, gl.getUniform(0, raster.program(), GlShapeShaders.SMOOTH)[0]);
        assertEquals(1.0F, gl.getUniform(0, raster.program(), GlShaders.PREMULTIPLIED_TEXTURE)[0]);
    }
}
