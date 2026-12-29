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
package com.b3dgs.lionengine.showcase;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.b3dgs.lionengine.render.FilterParameter;
import com.b3dgs.lionengine.render.ShaderInput;

/**
 * Tests the shaders of the showcase as the renderers without a graphics card compute them, and the files of the others
 * (REQ-SPRITE-020, ADR-0599).
 */
final class GameShaderTest
{
    /** Side of the picture. */
    private static final int SIDE = 8;
    /** Color of the picture. */
    private static final int INK = 0xFF204060;
    /** Color of the materials. */
    private static final float[] RED =
    {
        1.0F, 0.0F, 0.0F
    };
    /** The same, opaque. */
    private static final int OPAQUE_RED = 0xFFFF0000;

    /**
     * Returns the picture of the tests: a square of 4 by 4 texels in the middle of a transparent cell.
     *
     * @return The colors, row by row.
     */
    private static int[] picture()
    {
        final int[] picture = new int[SIDE * SIDE];
        for (int y = 2; y < SIDE - 2; y++)
        {
            for (int x = 2; x < SIDE - 2; x++)
            {
                picture[y * SIDE + x] = INK;
            }
        }
        return picture;
    }

    /**
     * Runs a shader on a picture.
     *
     * @param shader The shader.
     * @param picture The picture.
     * @param amount How much of the effect is shown.
     * @return The colors, row by row.
     */
    private static int[] run(GameShader shader, int[] picture, float amount)
    {
        final Reader reader = new Reader(picture, amount);
        final int[] colors = new int[picture.length];
        for (int i = 0; i < picture.length; i++)
        {
            reader.place = i;
            colors[i] = shader.getCpuShader().shade(reader);
        }
        return colors;
    }

    /**
     * The flash changes nothing at no amount, mixes the color at half, and leaves a silhouette of the same opacity at
     * its full amount.
     */
    @Test
    void testFlash()
    {
        final int[] picture = picture();
        picture[0] = 0x40204060;

        assertArrayEquals(picture, run(GameShader.FLASH, picture, 0.0F));

        final int middle = 3 * SIDE + 3;
        assertEquals(0xFF902030, run(GameShader.FLASH, picture, 0.5F)[middle], 0x010101);

        final int[] full = run(GameShader.FLASH, picture, 1.0F);
        assertEquals(OPAQUE_RED, full[middle]);
        assertEquals(0x40FF0000, full[0]);
        assertEquals(0, full[1] >>> 24);
    }

    /**
     * The outline is one texel around the picture, of the opacity of its amount, and leaves the picture as it is.
     */
    @Test
    void testOutline()
    {
        final int[] picture = picture();
        final int[] colors = run(GameShader.OUTLINE, picture, 1.0F);
        int line = 0;
        for (int i = 0; i < picture.length; i++)
        {
            if (picture[i] != 0)
            {
                assertEquals(INK, colors[i]);
            }
            else if (colors[i] != 0)
            {
                assertEquals(OPAQUE_RED, colors[i]);
                line++;
            }
        }
        assertEquals(4 * 4, line);
        assertEquals(0x80FF0000, run(GameShader.OUTLINE, picture, 0.5F)[SIDE + 3]);
        assertEquals(0, run(GameShader.OUTLINE, picture, 0.0F)[SIDE + 3] >>> 24);
    }

    /**
     * The dissolve leaves the picture whole at no amount, takes more of it as it grows, burns the grains about to go,
     * and leaves nothing at its full amount.
     */
    @Test
    void testDissolve()
    {
        final int[] picture = new int[SIDE * SIDE];
        Arrays.fill(picture, INK);

        assertArrayEquals(picture, run(GameShader.DISSOLVE, picture, 0.0F));

        long before = 0L;
        for (int i = 1; i < 10; i++)
        {
            final int[] colors = run(GameShader.DISSOLVE, picture, i / 10.0F);
            final long gone = Arrays.stream(colors).filter(color -> color == 0).count();
            assertTrue(gone >= before, "Gone at " + i);
            assertEquals(picture.length * i / 10.0, gone, 6.0);
            assertTrue(Arrays.stream(colors).anyMatch(color -> color == OPAQUE_RED), "Burning at " + i);
            before = gone;
        }
        assertArrayEquals(new int[SIDE * SIDE], run(GameShader.DISSOLVE, picture, 1.0F));
    }

    /**
     * The file of each shader is where the launchers look for it, and uses each parameter.
     *
     * @param shader The shader.
     * @throws IOException If the file is not read.
     */
    @ParameterizedTest
    @EnumSource
    void testFile(GameShader shader) throws IOException
    {
        final String source;
        try (InputStream input = PackagedResources.create(GameShader.class).open(shader.getFragmentShader()))
        {
            source = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertTrue(source.contains("vec4 shade(vec2 pixel, vec4 color)"));
        for (final FilterParameter parameter : shader.getParameters())
        {
            assertTrue(source.contains(parameter.name()), parameter.name());
        }
    }

    /**
     * A picture read by a shader.
     */
    private static final class Reader implements ShaderInput
    {
        /** The picture. */
        private final int[] picture;
        /** How much of the effect is shown. */
        private final float amount;
        /** The texel read. */
        private int place;

        /**
         * Creates the reader.
         *
         * @param picture The picture.
         * @param amount How much of the effect is shown.
         */
        Reader(int[] picture, float amount)
        {
            super();

            this.picture = picture;
            this.amount = amount;
        }

        @Override
        public float getX()
        {
            return place % SIDE + 0.5F;
        }

        @Override
        public float getY()
        {
            return place / SIDE + 0.5F;
        }

        @Override
        public int getWidth()
        {
            return SIDE;
        }

        @Override
        public int getHeight()
        {
            return SIDE;
        }

        @Override
        public int getColor()
        {
            return picture[place];
        }

        @Override
        public int getTexel(float x, float y)
        {
            final int column = (int) Math.floor(x);
            final int row = (int) Math.floor(y);
            final boolean inside = column >= 0 && column < SIDE && row >= 0 && row < SIDE;
            return inside ? picture[row * SIDE + column] : 0;
        }

        @Override
        public int getDetail(float u, float v)
        {
            return 0xFFFFFFFF;
        }

        @Override
        public float getValue(int index)
        {
            return index < RED.length ? RED[index] : amount;
        }
    }
}
