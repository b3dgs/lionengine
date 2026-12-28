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

import java.nio.ByteBuffer;

import com.b3dgs.lionengine.render.Hqx;
import com.b3dgs.lionengine.render.HqxRules;

/**
 * Texture of the rules of {@code HQ2X} or {@code HQ3X}, read by the shader of {@link GlShaders#hqxFragment(int)}
 * (ADR-0169, REQ-FILTER-004).
 *
 * <p>
 * {@value Hqx#PATTERNS} texels wide, one per pattern, and one row per edge state and pixel of the block:
 * {@code edges * scale * scale + pixel}, the pixel counted row by row from the top-left of the block. The red, green
 * and blue bytes of a texel are the three slots of the rule {@link HqxRules#getRule(int, int, int, int)} gives, the
 * alpha {@code 255}. The bytes are computed once, at the creation; the texture is made at the first use in each context
 * and sampled nearest-neighbor, clamped to its edges, on texture unit {@code 2}. Thread: the thread of the context.
 * </p>
 */
final class GlHqxRules
{
    /** Bytes of a texel. */
    private static final int TEXEL = 4;
    /** Mask of a slot. */
    private static final int SLOT = 0xFF;
    /** Width of the texture. */
    private static final int WIDTH = Hqx.PATTERNS;

    /** Height of the texture. */
    private final int height;
    /** Texels of the texture, row by row. */
    private final ByteBuffer texels;
    /** Name of the texture, for the generation calls. */
    private final int[] names = new int[1];
    /** Generation of the context the texture was made in, {@code 0} before. */
    private int generation;
    /** Texture name. */
    private int texture;

    /**
     * Creates the rules of a scale.
     *
     * @param scale The scale, {@value Hqx#MIN_SCALE} or {@value Hqx#MAX_SCALE}.
     * @param rules The rules.
     */
    GlHqxRules(int scale, HqxRules rules)
    {
        final int pixels = scale * scale;
        height = Hqx.EDGE_STATES * pixels;
        texels = ByteBuffer.allocateDirect(WIDTH * height * TEXEL);
        int index = 0;
        for (int row = 0; row < height; row++)
        {
            for (int pattern = 0; pattern < WIDTH; pattern++)
            {
                final int rule = rules.getRule(scale, pattern, row / pixels, row % pixels);
                texels.put(index, (byte) (rule & SLOT));
                texels.put(index + 1, (byte) (rule >> Byte.SIZE & SLOT));
                texels.put(index + 2, (byte) (rule >> 2 * Byte.SIZE & SLOT));
                texels.put(index + TEXEL - 1, (byte) SLOT);
                index += TEXEL;
            }
        }
    }

    /**
     * Binds the texture on texture unit {@code 2}, made in the current context at its first use there.
     *
     * @param gl The binding.
     * @param current The generation of the current context.
     */
    void bind(Gl gl, int current)
    {
        if (generation != current)
        {
            gl.glGenTextures(1, names, 0);
            texture = names[0];
            gl.glActiveTexture(GlValues.TEXTURE2);
            gl.glBindTexture(GlValues.TEXTURE_2D, texture);
            GlTextures.setParameters(gl, GlValues.NEAREST);
            gl.glTexImage2D(GlValues.TEXTURE_2D,
                            GlValues.RGBA,
                            WIDTH,
                            height,
                            GlValues.RGBA,
                            GlValues.UNSIGNED_BYTE,
                            texels);
            gl.glActiveTexture(GlValues.TEXTURE0);
            generation = current;
        }
        GlPresenter.bind(gl, GlValues.TEXTURE2, texture, GlValues.NEAREST);
    }
}
