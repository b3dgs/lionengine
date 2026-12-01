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
 * Program of a custom filter: its fragment shader after the header of the renderer, with the vertex shader of the
 * present program, made at its first use in each context (ADR-0033, ADR-0064, ADR-0114, REQ-FILTER-003).
 *
 * <p>
 * Before each pass it sets the standard uniforms the shader declares: {@code u_source} (the source texture unit),
 * {@code u_sourceSize} and {@code u_outputSize} (sizes in pixels), {@code u_time} (the presentation time in seconds).
 * A uniform the shader does not declare is skipped. Thread: the thread of the context.
 * </p>
 */
final class GlFilterProgram
{
    /** Source of the vertex shader, with its header. */
    private final String vertex;
    /** Source of the fragment shader, with its header. */
    private final String fragment;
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

    /**
     * Creates the program of a fragment shader.
     *
     * @param shader The source of the fragment shader, without version line or precision qualifier.
     * @param version The shading language version of the contexts, {@value GlShaders#ES_100} or
     *            {@value GlShaders#DESKTOP_120}.
     */
    GlFilterProgram(String shader, int version)
    {
        vertex = GlShaders.vertexHeader(version) + GlShaders.PRESENT_VERTEX;
        fragment = GlShaders.fragmentHeader(version) + shader;
    }

    /**
     * Installs the program, made first in a new context, and sets its uniforms.
     *
     * @param gl The binding.
     * @param current The generation of the current context.
     * @param sourceWidth The source width in pixels.
     * @param sourceHeight The source height in pixels.
     * @param outputWidth The output width in pixels.
     * @param outputHeight The output height in pixels.
     * @param time The presentation time in seconds.
     * @throws IllegalStateException If the shader does not compile or the program does not link.
     */
    void use(Gl gl, int current, int sourceWidth, int sourceHeight, int outputWidth, int outputHeight, float time)
    {
        if (generation != current)
        {
            program = GlPrograms.link(gl, vertex, fragment, GlShaders.PRESENT_ATTRIBUTES);
            generation = current;
            sourceLocation = gl.glGetUniformLocation(program, GlShaders.SOURCE);
            sourceSizeLocation = gl.glGetUniformLocation(program, GlShaders.SOURCE_SIZE);
            outputSizeLocation = gl.glGetUniformLocation(program, GlShaders.OUTPUT_SIZE);
            timeLocation = gl.glGetUniformLocation(program, GlShaders.TIME);
        }
        gl.glUseProgram(program);
        gl.glUniform1i(sourceLocation, 0);
        gl.glUniform2f(sourceSizeLocation, (float) sourceWidth, (float) sourceHeight);
        gl.glUniform2f(outputSizeLocation, (float) outputWidth, (float) outputHeight);
        gl.glUniform1f(timeLocation, time);
    }
}
