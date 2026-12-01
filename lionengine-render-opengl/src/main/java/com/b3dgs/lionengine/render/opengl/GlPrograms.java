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
 * Compiles and links the programs of the renderer (ADR-0114).
 *
 * <p>
 * A shader that does not compile or a program that does not link is a programming error of the renderer or of a
 * custom filter: it throws an {@link IllegalStateException} with the log of the driver, like any failure of the render
 * callback (ADR-0017). The shaders are deleted once linked. Thread: the thread of the context.
 * </p>
 */
final class GlPrograms
{
    /** Message of a shader that does not compile. */
    private static final String ERROR_COMPILE = "Shader not compiled: ";
    /** Message of a program that does not link. */
    private static final String ERROR_LINK = "Program not linked: ";

    /**
     * Compiles a shader.
     *
     * @param gl The binding.
     * @param type The shader type.
     * @param source The source.
     * @param status The array receiving the status.
     * @return The shader name.
     * @throws IllegalStateException If the shader does not compile.
     */
    private static int compile(Gl gl, int type, String source, int[] status)
    {
        final int shader = gl.glCreateShader(type);
        gl.glShaderSource(shader, source);
        gl.glCompileShader(shader);
        gl.glGetShaderiv(shader, GlValues.COMPILE_STATUS, status, 0);
        if (status[0] == 0)
        {
            final String log = gl.glGetShaderInfoLog(shader);
            gl.glDeleteShader(shader);
            throw new IllegalStateException(ERROR_COMPILE + log);
        }
        return shader;
    }

    /**
     * Compiles and links a program, its attributes bound to their index in the given array.
     *
     * @param gl The binding.
     * @param vertex The source of the vertex shader.
     * @param fragment The source of the fragment shader.
     * @param attributes The attribute names, by index.
     * @return The program name.
     * @throws IllegalStateException If a shader does not compile or the program does not link.
     */
    static int link(Gl gl, String vertex, String fragment, String[] attributes)
    {
        final int[] indices = new int[attributes.length];
        for (int i = 0; i < indices.length; i++)
        {
            indices[i] = i;
        }
        return link(gl, vertex, fragment, attributes, indices);
    }

    /**
     * Compiles and links a program, its attributes bound to the given indices; several names may share an index when
     * at most one of them is used by the shaders (ADR-0135).
     *
     * @param gl The binding.
     * @param vertex The source of the vertex shader.
     * @param fragment The source of the fragment shader.
     * @param attributes The attribute names.
     * @param indices The index of each attribute name.
     * @return The program name.
     * @throws IllegalStateException If a shader does not compile or the program does not link.
     */
    static int link(Gl gl, String vertex, String fragment, String[] attributes, int[] indices)
    {
        final int[] status = new int[1];
        final int vertexShader = compile(gl, GlValues.VERTEX_SHADER, vertex, status);
        final int fragmentShader;
        try
        {
            fragmentShader = compile(gl, GlValues.FRAGMENT_SHADER, fragment, status);
        }
        finally
        {
            if (status[0] == 0)
            {
                gl.glDeleteShader(vertexShader);
            }
        }
        final int program = gl.glCreateProgram();
        gl.glAttachShader(program, vertexShader);
        gl.glAttachShader(program, fragmentShader);
        for (int i = 0; i < attributes.length; i++)
        {
            gl.glBindAttribLocation(program, indices[i], attributes[i]);
        }
        gl.glLinkProgram(program);
        gl.glDeleteShader(vertexShader);
        gl.glDeleteShader(fragmentShader);
        gl.glGetProgramiv(program, GlValues.LINK_STATUS, status, 0);
        if (status[0] == 0)
        {
            final String log = gl.glGetProgramInfoLog(program);
            gl.glDeleteProgram(program);
            throw new IllegalStateException(ERROR_LINK + log);
        }
        return program;
    }

    /**
     * Private constructor.
     */
    private GlPrograms()
    {
        throw new AssertionError();
    }
}
