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

import java.util.List;

import com.b3dgs.lionengine.render.FilterParameter;

/**
 * Program that draws the triangles of the entries with one shader (ADR-0581, ADR-0582): the one of a
 * {@link com.b3dgs.lionengine.render.CustomShader}, or the engine's for a mesh without material; with a raster or
 * without one (ADR-0618). Made again after a lost context; a program the driver refuses is not compiled again before.
 */
final class GlShapeProgram
{
    /** Indices of the attributes. */
    private static final int[] ATTRIBUTE_INDICES =
    {
        0, 1, 2, 3
    };
    /** Uniforms of the engine, located together. */
    private static final String[] UNIFORMS =
    {
        GlShaders.FRAME, GlShaders.TEXTURE, GlShaders.TEXEL, GlShapeShaders.DETAIL, GlShapeShaders.DETAILED,
        GlShapeShaders.REPEAT, GlShaders.INDEX_MAP, GlShaders.PALETTE, GlShapeShaders.MAP_SHIFT, GlShaders.MAP_TEXEL,
        GlShaders.LINE, GlShaders.PREMULTIPLIED_TEXTURE, GlShapeShaders.SMOOTH
    };
    /** Index of the frame uniform. */
    private static final int FRAME = 0;
    /** Index of the texture uniform. */
    private static final int TEXTURE = 1;
    /** Index of the texel size uniform. */
    private static final int TEXEL = 2;
    /** Index of the uniform of the second texture. */
    private static final int DETAIL = 3;
    /** Index of the uniform telling whether there is a second texture. */
    private static final int DETAILED = 4;
    /** Index of the uniform telling whether the picture repeats. */
    private static final int REPEAT = 5;
    /** Index of the uniform of the index map. */
    private static final int INDEX_MAP = 6;
    /** Index of the uniform of the line palette. */
    private static final int PALETTE = 7;
    /** Index of the uniform of the place of the texture in the index map. */
    private static final int MAP_SHIFT = 8;
    /** Index of the uniform of the size of a texel of the index map. */
    private static final int MAP_TEXEL = 9;
    /** Index of the uniform of the lines. */
    private static final int LINE = 10;
    /** Index of the uniform telling whether the texture is premultiplied. */
    private static final int PREMULTIPLIED = 11;
    /** Index of the uniform telling whether the texels are mixed. */
    private static final int SMOOTH = 12;
    /** Value of {@link #DETAILED} for a premultiplied second texture. */
    private static final float PREMULTIPLIED_DETAIL = 2.0F;
    /** Unit of the line palette, after the texture and the index map as in the raster program. */
    private static final int PALETTE_UNIT = 2;
    /** Unit of the second texture, after those of a raster. */
    private static final int DETAIL_UNIT = 3;

    /** Vertex shader. */
    private final String vertex;
    /** Fragment shader. */
    private final String fragment;
    /** Parameters of the shader. */
    private final List<FilterParameter> parameters;
    /** Whether it draws the entries with a raster. */
    private final boolean rastered;
    /** Locations of the uniforms of the engine, {@code -1} for those the program does not use. */
    private final int[] locations = new int[UNIFORMS.length];
    /** Locations of the parameters. */
    private final int[] parameterLocations;
    /** Generation of the context the program was made for, or was refused by; {@code 0} before. */
    private int generation;
    /** Program, {@code 0} when it was refused. */
    private int program;

    /**
     * Creates a program, compiled at its first use.
     *
     * @param version The shading language version.
     * @param parameters The parameters of the shader.
     * @param shade The source that defines the function {@code shade}.
     * @param end The end of the fragment shader.
     * @param rastered {@code true} to draw the entries with a raster.
     */
    GlShapeProgram(int version, List<FilterParameter> parameters, String shade, String end, boolean rastered)
    {
        super();

        this.rastered = rastered;
        this.parameters = parameters;
        parameterLocations = new int[parameters.size()];
        vertex = GlShaders.vertexHeader(version) + GlShapeShaders.VERTEX;
        fragment = GlShapeShaders.fragment(version, parameters, shade, end, rastered);
    }

    /**
     * Compiles the program unless it was already, or was refused, on the current context.
     *
     * @param gl The binding.
     * @param current The generation of the current context.
     * @return The error of the driver, {@link GlPrograms#BUILT} without one or when it was already told.
     */
    String make(Gl gl, int current)
    {
        String error = GlPrograms.BUILT;
        if (generation != current)
        {
            generation = current;
            final int[] name = new int[1];
            error = GlPrograms.build(gl, vertex, fragment, GlShapeShaders.ATTRIBUTES, ATTRIBUTE_INDICES, name);
            program = error.isEmpty() ? name[0] : 0;
            if (program != 0)
            {
                locate(gl);
            }
        }
        return error;
    }

    /**
     * Tells whether the program was made on the last context it was asked for.
     *
     * @return {@code true} if it can draw.
     */
    boolean isMade()
    {
        return program != 0;
    }

    /**
     * Tells whether the program draws the entries with a raster.
     *
     * @return {@code true} if it reads an index map and a line palette.
     */
    boolean isRastered()
    {
        return rastered;
    }

    /**
     * Reads the locations of the uniforms.
     *
     * @param gl The binding.
     */
    private void locate(Gl gl)
    {
        for (int i = 0; i < UNIFORMS.length; i++)
        {
            locations[i] = gl.glGetUniformLocation(program, UNIFORMS[i]);
        }
        for (int i = 0; i < parameterLocations.length; i++)
        {
            parameterLocations[i] = gl.glGetUniformLocation(program, parameters.get(i).name());
        }
    }

    /**
     * Uses the program, reading the texture on the first unit, the raster on the two next ones and the second texture
     * of the material after them.
     *
     * @param gl The binding.
     * @param width The width of the drawing target in pixels.
     * @param height The height of the drawing target in pixels.
     */
    void use(Gl gl, int width, int height)
    {
        gl.glUseProgram(program);
        gl.glUniform2f(locations[FRAME], (float) (2.0 / width), (float) (2.0 / height));
        gl.glUniform1i(locations[TEXTURE], 0);
        gl.glUniform1i(locations[DETAIL], DETAIL_UNIT);
        if (rastered)
        {
            gl.glUniform1i(locations[INDEX_MAP], 1);
            gl.glUniform1i(locations[PALETTE], PALETTE_UNIT);
        }
    }

    /**
     * Gives the program what it reads.
     *
     * @param gl The binding.
     * @param width The width of the texture in texels.
     * @param height The height of the texture in texels.
     * @param repeated {@code true} if the picture repeats beyond its rectangle.
     */
    void set(Gl gl, int width, int height, boolean repeated)
    {
        gl.glUniform2f(locations[TEXEL], (float) (1.0 / width), (float) (1.0 / height));
        gl.glUniform1f(locations[REPEAT], repeated ? 1.0F : 0.0F);
    }

    /**
     * Gives the program how the textures of the batch are read (ADR-0643). A program with a raster reads the nearest
     * texel, that of the index map.
     *
     * @param gl The binding.
     * @param smooth {@code true} if the texture is smooth.
     * @param detailed {@code true} if there is a second texture.
     * @param smoothDetail {@code true} if the second texture is smooth.
     */
    void setSampling(Gl gl, boolean smooth, boolean detailed, boolean smoothDetail)
    {
        final float single = detailed ? 1.0F : 0.0F;
        gl.glUniform1f(locations[DETAILED], detailed && smoothDetail ? PREMULTIPLIED_DETAIL : single);
        gl.glUniform1f(locations[PREMULTIPLIED], smooth ? 1.0F : 0.0F);
        gl.glUniform1f(locations[SMOOTH], smooth && !rastered ? 1.0F : 0.0F);
    }

    /**
     * Gives a program with a raster where it reads the slots and the colors.
     *
     * @param gl The binding.
     * @param rasters The raster resources, both textures bound.
     * @param indexMap The index-map handle.
     * @param linePalette The line-palette handle.
     * @param height The height of the drawing target in pixels.
     */
    void setRaster(Gl gl, GlRasters rasters, int indexMap, int linePalette, int height)
    {
        gl.glUniform2f(locations[MAP_SHIFT],
                       (float) rasters.getMapShiftX(indexMap),
                       (float) rasters.getMapShiftY(indexMap));
        gl.glUniform2f(locations[MAP_TEXEL],
                       (float) (1.0 / rasters.getMapWidth(indexMap)),
                       (float) (1.0 / rasters.getMapHeight(indexMap)));
        gl.glUniform2f(locations[LINE], (float) height, (float) (1.0 / rasters.getPaletteHeight(linePalette)));
    }

    /**
     * Returns the number of parameters.
     *
     * @return The number of parameters.
     */
    int getParameterCount()
    {
        return parameterLocations.length;
    }

    /**
     * Gives the program the value of a parameter.
     *
     * @param gl The binding.
     * @param index The index of the parameter.
     * @param value The value.
     */
    void setValue(Gl gl, int index, float value)
    {
        gl.glUniform1f(parameterLocations[index], value);
    }
}
