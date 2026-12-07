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

/**
 * Raster program of the OpenGL renderer: a vertex shader that adds the coordinate of the index map to the one of the
 * sprites, and a fragment shader that reads the index map and the line palette of the entries of a batch on the
 * texture units {@code 1} and {@code 2} (ADR-0245, ADR-0248, REQ-RASTER-001).
 *
 * <p>
 * It takes the vertices of the sprite program, so a batch of the sprite pass is drawn with either. It is linked at its
 * first use in a context: a frame without raster makes no call for it. The values of its uniforms stay in the program,
 * so a batch sets only those that differ from the batch drawn before it with this program. Runtime thread only.
 * </p>
 */
final class GlRasterProgram
{
    /** Uniforms of two values set for a batch, in the order of {@link #values}. */
    private static final String[] UNIFORMS =
    {
        GlShaders.TEXTURE_SIZE, GlShaders.TEXEL, GlShaders.MAP_SCALE, GlShaders.MAP_OFFSET, GlShaders.MAP_TEXEL,
        GlShaders.MAP_ORIGIN, GlShaders.LINE
    };
    /** Index of the size of the texture of the batch in {@link #UNIFORMS}. */
    private static final int TEXTURE_SIZE = 0;
    /** Index of the size of a texel of the texture of the batch. */
    private static final int TEXEL = 1;
    /** Index of the scale of the coordinate of the index map, for the vertex stage. */
    private static final int MAP_SCALE = 2;
    /** Index of the offset of the coordinate of the index map, for the vertex stage. */
    private static final int MAP_OFFSET = 3;
    /** Index of the size of a texel of the index map, for the fragment stage. */
    private static final int MAP_TEXEL = 4;
    /** Index of the offset of the coordinate of the index map, for the fragment stage. */
    private static final int MAP_ORIGIN = 5;
    /** Index of the line uniform. */
    private static final int LINE = 6;
    /** Texture unit of the line palette. */
    private static final int PALETTE_UNIT = 2;

    /** Locations of {@link #UNIFORMS}, {@code -1} for a uniform the linked program does not use. */
    private final int[] locations = new int[UNIFORMS.length];
    /** Values the program holds for {@link #UNIFORMS}, two per uniform. */
    private final float[] values = new float[UNIFORMS.length * 2];
    /** Logical frame width in pixels. */
    private final int width;
    /** Logical frame height in pixels. */
    private final int height;
    /** Vertex shader source. */
    private final String vertex;
    /** Fragment shader source. */
    private final String fragment;
    /** Context generation the program was linked in, {@code 0} for none. */
    private int generation;
    /** Program name. */
    private int program;

    /**
     * Creates the program of a logical frame.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     * @param version The shading language version of the context.
     */
    GlRasterProgram(int width, int height, int version)
    {
        this.width = width;
        this.height = height;
        vertex = GlShaders.vertexHeader(version) + GlShaders.RASTER_VERTEX;
        fragment = GlShaders.rasterFragmentHeader(version) + GlShaders.RASTER_FRAGMENT;
    }

    /**
     * Makes the program the one in use, linking it at its first use in a context, where its constant uniforms are set:
     * the frame and the three texture units.
     *
     * @param gl The OpenGL functions.
     * @param current The context generation.
     */
    void use(Gl gl, int current)
    {
        if (generation != current)
        {
            program = GlPrograms.link(gl, vertex, fragment, GlShaders.SPRITE_ATTRIBUTES);
            generation = current;
            gl.glUseProgram(program);
            gl.glUniform2f(gl.glGetUniformLocation(program, GlShaders.FRAME),
                           (float) (2.0 / width),
                           (float) (2.0 / height));
            gl.glUniform1i(gl.glGetUniformLocation(program, GlShaders.TEXTURE), 0);
            gl.glUniform1i(gl.glGetUniformLocation(program, GlShaders.INDEX_MAP), 1);
            gl.glUniform1i(gl.glGetUniformLocation(program, GlShaders.PALETTE), PALETTE_UNIT);
            for (int i = 0; i < UNIFORMS.length; i++)
            {
                locations[i] = gl.glGetUniformLocation(program, UNIFORMS[i]);
                values[i * 2] = Float.NaN;
                values[i * 2 + 1] = Float.NaN;
            }
        }
        else
        {
            gl.glUseProgram(program);
        }
    }

    /**
     * Sets the uniforms of a batch of entries of one texture and one raster, the program in use: those whose values
     * differ from the ones it holds.
     *
     * @param gl The OpenGL functions.
     * @param rasters The raster resources, the textures of the raster bound in the current context.
     * @param indexMap The index-map handle of the batch, alive.
     * @param linePalette The line-palette handle of the batch, alive.
     * @param textureWidth The width of the texture of the batch.
     * @param textureHeight The height of the texture of the batch.
     */
    void set(Gl gl, GlRasters rasters, int indexMap, int linePalette, int textureWidth, int textureHeight)
    {
        final float mapTexelX = rasters.getScaleX(indexMap);
        final float mapTexelY = rasters.getScaleY(indexMap);
        final float offsetX = rasters.getOffsetX(indexMap);
        final float offsetY = rasters.getOffsetY(indexMap);
        set(gl, TEXTURE_SIZE, textureWidth, textureHeight);
        set(gl, TEXEL, (float) (1.0 / textureWidth), (float) (1.0 / textureHeight));
        set(gl, MAP_SCALE, textureWidth * mapTexelX, textureHeight * mapTexelY);
        set(gl, MAP_OFFSET, offsetX, offsetY);
        set(gl, MAP_TEXEL, mapTexelX, mapTexelY);
        set(gl, MAP_ORIGIN, offsetX, offsetY);
        set(gl, LINE, height, rasters.getLineScale(linePalette));
    }

    /**
     * Sets a uniform of two values of the program in use, unless the program uses none of this name or already holds
     * these values.
     *
     * @param gl The OpenGL functions.
     * @param uniform The index of the uniform in {@link #UNIFORMS}.
     * @param first The first value.
     * @param second The second value.
     */
    private void set(Gl gl, int uniform, float first, float second)
    {
        final int at = uniform * 2;
        final boolean held = Float.compare(values[at], first) == 0 && Float.compare(values[at + 1], second) == 0;
        if (locations[uniform] >= 0 && !held)
        {
            gl.glUniform2f(locations[uniform], first, second);
            values[at] = first;
            values[at + 1] = second;
        }
    }
}
