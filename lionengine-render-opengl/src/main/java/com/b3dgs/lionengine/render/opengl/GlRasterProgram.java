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
 * Raster program of the OpenGL renderer: the vertex shader of the sprites, and a fragment shader that reads the index
 * map and the line palette of the entries of a batch on the texture units {@code 1} and {@code 2} (ADR-0245, ADR-0248,
 * REQ-RASTER-001).
 *
 * <p>
 * It takes the vertices of the sprite program, so a batch of the sprite pass is drawn with either. It is linked at its
 * first use in a context, and its frame uniforms are set at its first use in a frame: a frame without raster makes no
 * call for it. Runtime thread only.
 * </p>
 */
final class GlRasterProgram
{
    /** Index of the location of the frame uniform. */
    private static final int FRAME = 0;
    /** Index of the location of the texture uniform. */
    private static final int TEXTURE = 1;
    /** Index of the location of the index-map uniform. */
    private static final int INDEX_MAP = 2;
    /** Index of the location of the line-palette uniform. */
    private static final int PALETTE = 3;
    /** Index of the location of the size of the texture of the batch. */
    private static final int TEXTURE_SIZE = 4;
    /** Index of the location of the size of a texel of the texture of the batch. */
    private static final int TEXEL = 5;
    /** Index of the location of the scale of the index-map coordinate. */
    private static final int MAP_SCALE = 6;
    /** Index of the location of the offset of the index-map coordinate. */
    private static final int MAP_OFFSET = 7;
    /** Index of the location of the line uniform. */
    private static final int LINE = 8;
    /** Texture unit of the line palette. */
    private static final int PALETTE_UNIT = 2;

    /** Uniform locations, by the indices above. */
    private final int[] locations = new int[LINE + 1];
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
    /** Whether the frame uniforms were set in the current frame. */
    private boolean ready;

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
        vertex = GlShaders.vertexHeader(version) + GlShaders.SPRITE_VERTEX;
        fragment = GlShaders.rasterFragmentHeader(version) + GlShaders.RASTER_FRAGMENT;
    }

    /**
     * Starts a frame: the next use sets the frame uniforms again.
     */
    void begin()
    {
        ready = false;
    }

    /**
     * Uses the program for a batch of entries of one texture and one raster, whose textures are bound.
     *
     * @param gl The OpenGL functions.
     * @param rasters The raster resources, the textures of the raster bound in the current context.
     * @param indexMap The index-map handle of the batch, alive.
     * @param linePalette The line-palette handle of the batch, alive.
     * @param textureWidth The width of the texture of the batch.
     * @param textureHeight The height of the texture of the batch.
     * @param current The context generation.
     */
    void use(Gl gl,
             GlRasters rasters,
             int indexMap,
             int linePalette,
             int textureWidth,
             int textureHeight,
             int current)
    {
        if (generation != current)
        {
            link(gl, current);
        }
        gl.glUseProgram(program);
        if (!ready)
        {
            gl.glUniform2f(locations[FRAME], (float) (2.0 / width), (float) (2.0 / height));
            gl.glUniform1i(locations[TEXTURE], 0);
            gl.glUniform1i(locations[INDEX_MAP], 1);
            gl.glUniform1i(locations[PALETTE], PALETTE_UNIT);
            ready = true;
        }
        gl.glUniform2f(locations[TEXTURE_SIZE], textureWidth, textureHeight);
        gl.glUniform2f(locations[TEXEL], (float) (1.0 / textureWidth), (float) (1.0 / textureHeight));
        gl.glUniform2f(locations[MAP_SCALE], rasters.getScaleX(indexMap), rasters.getScaleY(indexMap));
        gl.glUniform2f(locations[MAP_OFFSET], rasters.getOffsetX(indexMap), rasters.getOffsetY(indexMap));
        gl.glUniform2f(locations[LINE], height, rasters.getLineScale(linePalette));
    }

    /**
     * Links the program in a context and reads the locations of its uniforms.
     *
     * @param gl The OpenGL functions.
     * @param current The context generation.
     */
    private void link(Gl gl, int current)
    {
        program = GlPrograms.link(gl, vertex, fragment, GlShaders.SPRITE_ATTRIBUTES);
        generation = current;
        locations[FRAME] = gl.glGetUniformLocation(program, GlShaders.FRAME);
        locations[TEXTURE] = gl.glGetUniformLocation(program, GlShaders.TEXTURE);
        locations[INDEX_MAP] = gl.glGetUniformLocation(program, GlShaders.INDEX_MAP);
        locations[PALETTE] = gl.glGetUniformLocation(program, GlShaders.PALETTE);
        locations[TEXTURE_SIZE] = gl.glGetUniformLocation(program, GlShaders.TEXTURE_SIZE);
        locations[TEXEL] = gl.glGetUniformLocation(program, GlShaders.TEXEL);
        locations[MAP_SCALE] = gl.glGetUniformLocation(program, GlShaders.MAP_SCALE);
        locations[MAP_OFFSET] = gl.glGetUniformLocation(program, GlShaders.MAP_OFFSET);
        locations[LINE] = gl.glGetUniformLocation(program, GlShaders.LINE);
        ready = false;
    }
}
