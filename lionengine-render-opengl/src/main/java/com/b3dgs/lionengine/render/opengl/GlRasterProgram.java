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
 * so a batch sets only those that differ from the batch drawn before it with this program. It keeps the raster the
 * entries of the current batch of the sprite pass name, and whether it is the program in use. Runtime thread only.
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
    private int width;
    /** Logical frame height in pixels. */
    private int height;
    /** Whether the frame uniform no longer matches the logical frame size, after a switch (ADR-0451). */
    private boolean frameChanged;
    /** Vertex shader source. */
    private final String vertex;
    /** Fragment shader source. */
    private final String fragment;
    /** Context generation the program was linked in, {@code 0} for none. */
    private int generation;
    /** Program name. */
    private int program;
    /** Index map named by the entries of the batch, {@code 0} for none. */
    private int indexMap;
    /** Line palette named by the entries of the batch. */
    private int linePalette;
    /** Whether the program is the one in use. */
    private boolean active;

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
     * Follows a switch of the logical frame size (ADR-0451); the objects of the context sized by it are made again at
     * their next use.
     *
     * @param frameWidth The logical frame width in pixels.
     * @param frameHeight The logical frame height in pixels.
     */
    void resize(int frameWidth, int frameHeight)
    {
        width = frameWidth;
        height = frameHeight;
        frameChanged = true;
    }

    /**
     * Makes the program the one in use, linking it at its first use in a context, where its constant uniforms are set:
     * the frame and the three texture units.
     *
     * @param gl The OpenGL functions.
     * @param current The context generation.
     */
    private void use(Gl gl, int current)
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
            if (frameChanged)
            {
                gl.glUniform2f(gl.glGetUniformLocation(program, GlShaders.FRAME),
                               (float) (2.0 / width),
                               (float) (2.0 / height));
            }
        }
        frameChanged = false;
    }

    /**
     * Tells whether the entries of the batch name a raster.
     *
     * @param map The index map an entry names.
     * @param palette The line palette an entry names.
     * @return {@code true} if both are the ones of the batch.
     */
    boolean isBatch(int map, int palette)
    {
        return map == indexMap && palette == linePalette;
    }

    /**
     * Forgets that the program is in use: at the start of a frame and after another pass used a program.
     */
    void reset()
    {
        active = false;
    }

    /**
     * Tells whether the program is the one in use.
     *
     * @return {@code true} if it draws the batch.
     */
    boolean isActive()
    {
        return active;
    }

    /**
     * Starts a batch of entries of one texture and one raster: when the raster applies and its textures fit the
     * device, binds them and makes the program the one in use, with the uniforms of the batch.
     *
     * @param gl The OpenGL functions.
     * @param textures The textures.
     * @param drawable Whether the texture of the batch can be drawn.
     * @param texture The texture handle of the batch.
     * @param map The index map the entries of the batch name.
     * @param palette The line palette the entries of the batch name.
     * @param current The context generation.
     * @return {@code true} if the program was the one in use and is no longer wanted: the caller sets its own again.
     */
    boolean select(Gl gl, GlTextures textures, boolean drawable, int texture, int map, int palette, int current)
    {
        indexMap = map;
        linePalette = palette;
        final GlRasters rasters = textures.getRasters();
        final boolean applies = drawable && rasters.applies(map, palette) && rasters.bind(gl, map, palette, current);
        if (applies)
        {
            if (!active)
            {
                use(gl, current);
            }
            set(gl, rasters, textures.getWidth(texture), textures.getHeight(texture));
        }
        final boolean left = active && !applies;
        active = applies;
        return left;
    }

    /**
     * Sets the uniforms of the batch, the program in use: those whose values differ from the ones it holds.
     *
     * @param gl The OpenGL functions.
     * @param rasters The raster resources, the textures of the raster bound in the current context.
     * @param textureWidth The width of the texture of the batch.
     * @param textureHeight The height of the texture of the batch.
     */
    private void set(Gl gl, GlRasters rasters, int textureWidth, int textureHeight)
    {
        final double mapWidth = rasters.getMapWidth(indexMap);
        final double mapHeight = rasters.getMapHeight(indexMap);
        final float offsetX = (float) (rasters.getMapShiftX(indexMap) / mapWidth);
        final float offsetY = (float) (rasters.getMapShiftY(indexMap) / mapHeight);
        set(gl, TEXTURE_SIZE, (float) textureWidth, (float) textureHeight);
        set(gl, TEXEL, (float) (1.0 / textureWidth), (float) (1.0 / textureHeight));
        set(gl, MAP_SCALE, (float) (textureWidth / mapWidth), (float) (textureHeight / mapHeight));
        set(gl, MAP_OFFSET, offsetX, offsetY);
        set(gl, MAP_TEXEL, (float) (1.0 / mapWidth), (float) (1.0 / mapHeight));
        set(gl, MAP_ORIGIN, offsetX, offsetY);
        set(gl, LINE, (float) height, (float) (1.0 / rasters.getPaletteHeight(linePalette)));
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
