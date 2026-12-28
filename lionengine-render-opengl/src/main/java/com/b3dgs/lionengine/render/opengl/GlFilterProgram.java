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
import com.b3dgs.lionengine.render.HqxRules;

/**
 * Program of a pass of a filter in the engine format: its fragment shader after the header of the renderer, with its
 * own vertex shader or the one of the present program, made at its first use or its preparation in each context
 * (ADR-0033, ADR-0064, ADR-0114, ADR-0127, ADR-0131, ADR-0135, ADR-0479, REQ-FILTER-001, REQ-FILTER-003,
 * REQ-FILTER-005, REQ-FILTER-006, REQ-FILTER-007).
 *
 * <p>
 * Before each pass it sets the standard uniforms the shaders declare: {@code u_source} (the source texture unit),
 * {@code u_sourceSize} and {@code u_outputSize} (sizes in pixels), {@code u_time} (the presentation time in seconds),
 * {@code u_frameCount} (the frames presented before, reduced by the modulo of the pass), {@code u_original} and
 * {@code u_originalSize} (the original frame, the input of the filter, on texture unit {@code 1}), and the current
 * value of each parameter of the filter, a {@code float} uniform named as the parameter. The program of the standard
 * CRT filter also gets the logical frame size, {@code u_frameSize}, and the programs of {@code HQ2X} and {@code HQ3X}
 * their rules, {@code u_rules} on texture unit {@code 2} (ADR-0169); a custom filter does not. A uniform the shaders do
 * not declare is skipped (its location is {@code -1}, which OpenGL ignores). Thread: the thread of the context.
 * </p>
 */
final class GlFilterProgram implements GlPassProgram
{
    /** Index of each attribute of {@link GlShaders#PRESENT_ATTRIBUTES}. */
    private static final int[] ATTRIBUTE_INDICES =
    {
        0, 1
    };

    /** Source of the vertex shader, with its header. */
    private final String vertex;
    /** Source of the fragment shader, with its header. */
    private final String fragment;
    /** Values of the parameters of the filter, read at each pass. */
    private final FilterValues values;
    /** Location of each parameter uniform, by parameter index. */
    private final int[] parameterLocations;
    /** Logical frame width given to the CRT program, {@code 0} for a custom filter. */
    private int frameWidth;
    /** Logical frame height given to the CRT program, {@code 0} for a custom filter. */
    private int frameHeight;
    /** Rules of the {@code HQ2X} or {@code HQ3X} program, {@code null} for another program. */
    private final GlHqxRules rules;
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
    /** Location of the original texture uniform. */
    private int originalLocation;
    /** Location of the original size uniform. */
    private int originalSizeLocation;
    /** Location of the rules uniform of the {@code HQ2X} or {@code HQ3X} program. */
    private int rulesLocation;

    /**
     * Creates the program of {@code HQ2X} or {@code HQ3X}: the fragment shader of {@link GlShaders#hqxFragment(int)}
     * with the texture of its rules.
     *
     * @param scale The scale, {@code 2} or {@code 3}.
     * @param version The shading language version of the contexts, {@value GlShaders#ES_100} or
     *            {@value GlShaders#DESKTOP_120}.
     * @param rules The rules of the filters.
     * @return The program.
     */
    static GlFilterProgram hqx(int scale, int version, HqxRules rules)
    {
        return new GlFilterProgram(null,
                                   GlShaders.hqxFragment(scale),
                                   version,
                                   FilterValues.NONE,
                                   0,
                                   0,
                                   new GlHqxRules(scale, rules));
    }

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
        this(vertexShader, fragmentShader, version, values, frameWidth, frameHeight, null);
    }

    /**
     * Creates the program of a filter, with the rules of {@code HQ2X} or {@code HQ3X} if it has them.
     *
     * @param vertexShader The source of its vertex shader, without version line or precision qualifier, {@code null}
     *            for the vertex shader of the present program.
     * @param fragmentShader The source of the fragment shader, without version line or precision qualifier.
     * @param version The shading language version of the contexts, {@value GlShaders#ES_100} or
     *            {@value GlShaders#DESKTOP_120}.
     * @param values The values of the parameters of the filter.
     * @param frameWidth The logical frame width in pixels given as {@link GlShaders#FRAME_SIZE}, {@code 0} for none.
     * @param frameHeight The logical frame height in pixels given as {@link GlShaders#FRAME_SIZE}.
     * @param rules The rules given as {@link GlShaders#RULES}, {@code null} for none.
     */
    private GlFilterProgram(String vertexShader,
                            String fragmentShader,
                            int version,
                            FilterValues values,
                            int frameWidth,
                            int frameHeight,
                            GlHqxRules rules)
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
        this.rules = rules;
    }

    /**
     * Sets the logical frame size given as {@link GlShaders#FRAME_SIZE}, after a switch of the logical frame size
     * (ADR-0451); no effect on a program created without one.
     *
     * @param width The logical frame width in pixels.
     * @param height The logical frame height in pixels.
     */
    void setFrameSize(int width, int height)
    {
        if (frameWidth > 0)
        {
            frameWidth = width;
            frameHeight = height;
        }
    }

    @Override
    public String make(Gl gl, int current)
    {
        String error = GlPrograms.BUILT;
        if (generation != current)
        {
            final int[] name = new int[1];
            error = GlPrograms.build(gl, vertex, fragment, GlShaders.PRESENT_ATTRIBUTES, ATTRIBUTE_INDICES, name);
            if (error.isEmpty())
            {
                program = name[0];
                generation = current;
                locate(gl);
            }
        }
        return error;
    }

    @Override
    public void use(Gl gl, GlPassValues pass)
    {
        final String error = make(gl, pass.current);
        if (!error.isEmpty())
        {
            throw new IllegalStateException(error);
        }
        gl.glUseProgram(program);
        gl.glUniform1i(sourceLocation, 0);
        gl.glUniform2f(sourceSizeLocation, (float) pass.sourceWidth, (float) pass.sourceHeight);
        gl.glUniform2f(outputSizeLocation, (float) pass.outputWidth, (float) pass.outputHeight);
        gl.glUniform1i(originalLocation, 1);
        gl.glUniform2f(originalSizeLocation, (float) pass.originalWidth, (float) pass.originalHeight);
        if (frameWidth > 0)
        {
            gl.glUniform2f(frameSizeLocation, (float) frameWidth, (float) frameHeight);
        }
        for (int i = 0; i < parameterLocations.length; i++)
        {
            gl.glUniform1f(parameterLocations[i], values.getValue(i));
        }
        gl.glUniform1f(timeLocation, pass.time);
        gl.glUniform1i(frameCountLocation, pass.frameCount);
        if (rules != null)
        {
            rules.bind(gl, pass.current);
            gl.glUniform1i(rulesLocation, 2);
        }
    }

    /**
     * Reads the locations of the uniforms of the program made.
     *
     * @param gl The binding.
     */
    private void locate(Gl gl)
    {
        sourceLocation = gl.glGetUniformLocation(program, GlShaders.SOURCE);
        sourceSizeLocation = gl.glGetUniformLocation(program, GlShaders.SOURCE_SIZE);
        outputSizeLocation = gl.glGetUniformLocation(program, GlShaders.OUTPUT_SIZE);
        timeLocation = gl.glGetUniformLocation(program, GlShaders.TIME);
        frameCountLocation = gl.glGetUniformLocation(program, GlShaders.FRAME_COUNT);
        originalLocation = gl.glGetUniformLocation(program, GlShaders.ORIGINAL);
        originalSizeLocation = gl.glGetUniformLocation(program, GlShaders.ORIGINAL_SIZE);
        if (frameWidth > 0)
        {
            frameSizeLocation = gl.glGetUniformLocation(program, GlShaders.FRAME_SIZE);
        }
        if (rules != null)
        {
            rulesLocation = gl.glGetUniformLocation(program, GlShaders.RULES);
        }
        final List<FilterParameter> parameters = values.getParameters();
        for (int i = 0; i < parameterLocations.length; i++)
        {
            parameterLocations[i] = gl.glGetUniformLocation(program, parameters.get(i).name());
        }
    }
}
