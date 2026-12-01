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
import com.b3dgs.lionengine.render.FilterValues;

/**
 * Program of a filter: its fragment shader after the header of the renderer, with its own vertex shader or the one of
 * the present program, made at its first use in each context (ADR-0033, ADR-0064, ADR-0114, ADR-0127, ADR-0131,
 * REQ-FILTER-001, REQ-FILTER-003, REQ-FILTER-005, REQ-FILTER-006).
 *
 * <p>
 * Before each pass it sets the standard uniforms the shaders declare: {@code u_source} (the source texture unit),
 * {@code u_sourceSize} and {@code u_outputSize} (sizes in pixels), {@code u_time} (the presentation time in seconds),
 * {@code u_frameCount} (the frames presented before), and the current value of each parameter of the filter, a
 * {@code float} uniform named as the parameter. The program of the standard CRT filter also gets the logical frame
 * size, {@code u_frameSize}; a custom filter does not. A uniform the shaders do not declare is skipped (its location is
 * {@code -1}, which OpenGL ignores). Thread: the thread of the context.
 * </p>
 */
final class GlFilterProgram
{
    /** Source of the vertex shader, with its header. */
    private final String vertex;
    /** Source of the fragment shader, with its header. */
    private final String fragment;
    /** Values of the parameters of the filter, read at each pass. */
    private final FilterValues values;
    /** Location of each parameter uniform, by parameter index. */
    private final int[] parameterLocations;
    /** Logical frame width given to the CRT program, {@code 0} for a custom filter. */
    private final int frameWidth;
    /** Logical frame height given to the CRT program, {@code 0} for a custom filter. */
    private final int frameHeight;
    /** Generation of the context the program was made in, {@code 0} before. */
    private int generation;
    /** Program name. */
    private int program;
    /** Location of the source texture uniform. */
    private int sourceLocation;
    /** Location of the source size uniform. */
    private int sourceSizeLocation;
    /** Location of the output size uniform. */
    private int outputSizeLocation;
    /** Location of the time uniform. */
    private int timeLocation;
    /** Location of the frame count uniform. */
    private int frameCountLocation;
    /** Location of the frame size uniform of the CRT program. */
    private int frameSizeLocation;

    /**
     * Creates the program of a custom filter.
     *
     * @param vertexShader The source of its vertex shader, without version line or precision qualifier, {@code null}
     *            for the vertex shader of the present program.
     * @param fragmentShader The source of the fragment shader, without version line or precision qualifier.
     * @param version The shading language version of the contexts, {@value GlShaders#ES_100} or
     *            {@value GlShaders#DESKTOP_120}.
     * @param values The values of the parameters of the filter.
     */
    GlFilterProgram(String vertexShader, String fragmentShader, int version, FilterValues values)
    {
        this(vertexShader, fragmentShader, version, values, 0, 0);
    }

    /**
     * Creates the program of a filter.
     *
     * @param vertexShader The source of its vertex shader, without version line or precision qualifier, {@code null}
     *            for the vertex shader of the present program.
     * @param fragmentShader The source of the fragment shader, without version line or precision qualifier.
     * @param version The shading language version of the contexts, {@value GlShaders#ES_100} or
     *            {@value GlShaders#DESKTOP_120}.
     * @param values The values of the parameters of the filter.
     * @param frameWidth The logical frame width in pixels given as {@link GlShaders#FRAME_SIZE}, {@code 0} for none.
     * @param frameHeight The logical frame height in pixels given as {@link GlShaders#FRAME_SIZE}.
     */
    GlFilterProgram(String vertexShader,
                    String fragmentShader,
                    int version,
                    FilterValues values,
                    int frameWidth,
                    int frameHeight)
    {
        if (vertexShader == null)
        {
            vertex = GlShaders.vertexHeader(version) + GlShaders.PRESENT_VERTEX;
        }
        else
        {
            vertex = GlShaders.filterVertexHeader(version) + vertexShader;
        }
        fragment = GlShaders.fragmentHeader(version) + fragmentShader;
        this.values = values;
        parameterLocations = new int[values.getParameters().size()];
        this.frameWidth = frameWidth;
        this.frameHeight = frameHeight;
    }

    /**
     * Installs the program, made first in a new context, and sets its sizes and parameters.
     *
     * @param gl The binding.
     * @param current The generation of the current context.
     * @param sourceWidth The source width in pixels.
     * @param sourceHeight The source height in pixels.
     * @param outputWidth The output width in pixels.
     * @param outputHeight The output height in pixels.
     * @throws IllegalStateException If a shader does not compile or the program does not link.
     */
    void use(Gl gl, int current, int sourceWidth, int sourceHeight, int outputWidth, int outputHeight)
    {
        if (generation != current)
        {
            link(gl);
            generation = current;
        }
        gl.glUseProgram(program);
        gl.glUniform1i(sourceLocation, 0);
        gl.glUniform2f(sourceSizeLocation, (float) sourceWidth, (float) sourceHeight);
        gl.glUniform2f(outputSizeLocation, (float) outputWidth, (float) outputHeight);
        if (frameWidth > 0)
        {
            gl.glUniform2f(frameSizeLocation, (float) frameWidth, (float) frameHeight);
        }
        for (int i = 0; i < parameterLocations.length; i++)
        {
            gl.glUniform1f(parameterLocations[i], values.getValue(i));
        }
    }

    /**
     * Sets the clock of the pass, after {@link #use(Gl, int, int, int, int, int)}.
     *
     * @param gl The binding.
     * @param time The presentation time in seconds.
     * @param frameCount The number of frames presented before this one.
     */
    void setClock(Gl gl, float time, int frameCount)
    {
        gl.glUniform1f(timeLocation, time);
        gl.glUniform1i(frameCountLocation, frameCount);
    }

    /**
     * Makes the program in the current context and reads the locations of its uniforms.
     *
     * @param gl The binding.
     * @throws IllegalStateException If a shader does not compile or the program does not link.
     */
    private void link(Gl gl)
    {
        program = GlPrograms.link(gl, vertex, fragment, GlShaders.PRESENT_ATTRIBUTES);
        sourceLocation = gl.glGetUniformLocation(program, GlShaders.SOURCE);
        sourceSizeLocation = gl.glGetUniformLocation(program, GlShaders.SOURCE_SIZE);
        outputSizeLocation = gl.glGetUniformLocation(program, GlShaders.OUTPUT_SIZE);
        timeLocation = gl.glGetUniformLocation(program, GlShaders.TIME);
        frameCountLocation = gl.glGetUniformLocation(program, GlShaders.FRAME_COUNT);
        if (frameWidth > 0)
        {
            frameSizeLocation = gl.glGetUniformLocation(program, GlShaders.FRAME_SIZE);
        }
        final List<FilterParameter> parameters = values.getParameters();
        for (int i = 0; i < parameterLocations.length; i++)
        {
            parameterLocations[i] = gl.glGetUniformLocation(program, parameters.get(i).name());
        }
    }
}
