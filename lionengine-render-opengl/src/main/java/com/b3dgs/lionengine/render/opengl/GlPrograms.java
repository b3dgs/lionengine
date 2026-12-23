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
 * custom filter: {@link #link(Gl, String, String, String[])} throws an {@link IllegalStateException} with the log of
 * the driver, like any failure of the render callback (ADR-0017). A custom filter may be asked first whether it can
 * run (ADR-0479): {@link #build(Gl, String, String, String[], int[], int[])} returns that text instead. The text names
 * what failed: the vertex shader, the fragment shader or the link (ADR-0490). The shaders are deleted once linked.
 * Thread: the thread of the context.
 * </p>
 */
final class GlPrograms
{
    /** Message of a vertex shader that does not compile. */
    private static final String ERROR_VERTEX = "Vertex shader not compiled: ";
    /** Message of a fragment shader that does not compile. */
    private static final String ERROR_FRAGMENT = "Fragment shader not compiled: ";
    /** Message of a program that does not link. */
    private static final String ERROR_LINK = "Program not linked: ";

    /** Result of a program built. */
    static final String BUILT = "";

    /**
     * Compiles a shader.
     *
     * @param gl The binding.
     * @param shader The shader name.
     * @param source The source.
     * @param message The start of the error, naming the stage.
     * @return {@link #BUILT}, or the error with the log of the driver if the shader does not compile.
     */
    private static String compile(Gl gl, int shader, String source, String message)
    {
        final int[] status = new int[1];
        gl.glShaderSource(shader, source);
        gl.glCompileShader(shader);
        gl.glGetShaderiv(shader, GlValues.COMPILE_STATUS, status, 0);
        return status[0] == 0 ? message + gl.glGetShaderInfoLog(shader) : BUILT;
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
        final int[] name = new int[1];
        final String error = build(gl, vertex, fragment, attributes, indices, name);
        if (!error.isEmpty())
        {
            throw new IllegalStateException(error);
        }
        return name[0];
    }

    /**
     * Compiles and links a program, its attributes bound to the given indices; several names may share an index when
     * at most one of them is used by the shaders (ADR-0135). It changes no state of the context but its objects, and
     * leaves none behind when it fails.
     *
     * @param gl The binding.
     * @param vertex The source of the vertex shader.
     * @param fragment The source of the fragment shader.
     * @param attributes The attribute names.
     * @param indices The index of each attribute name.
     * @param name The array receiving the program name at {@code 0}, without meaning on an error.
     * @return {@link #BUILT}, or the error with the log of the driver if a shader does not compile or the program does
     *         not link.
     */
    static String build(Gl gl, String vertex, String fragment, String[] attributes, int[] indices, int[] name)
    {
        final int vertexShader = gl.glCreateShader(GlValues.VERTEX_SHADER);
        final int fragmentShader = gl.glCreateShader(GlValues.FRAGMENT_SHADER);
        String error = compile(gl, vertexShader, vertex, ERROR_VERTEX);
        if (error.isEmpty())
        {
            error = compile(gl, fragmentShader, fragment, ERROR_FRAGMENT);
        }
        if (error.isEmpty())
        {
            final int program = gl.glCreateProgram();
            gl.glAttachShader(program, vertexShader);
            gl.glAttachShader(program, fragmentShader);
            error = assemble(gl, program, attributes, indices);
            name[0] = program;
        }
        gl.glDeleteShader(vertexShader);
        gl.glDeleteShader(fragmentShader);
        return error;
    }

    /**
     * Links a program whose shaders are attached, and deletes it when it does not link.
     *
     * @param gl The binding.
     * @param program The program name.
     * @param attributes The attribute names.
     * @param indices The index of each attribute name.
     * @return {@link #BUILT}, or the error with the log of the driver if the program does not link.
     */
    private static String assemble(Gl gl, int program, String[] attributes, int[] indices)
    {
        for (int i = 0; i < attributes.length; i++)
        {
            gl.glBindAttribLocation(program, indices[i], attributes[i]);
        }
        gl.glLinkProgram(program);
        final int[] status = new int[1];
        gl.glGetProgramiv(program, GlValues.LINK_STATUS, status, 0);
        String error = BUILT;
        if (status[0] == 0)
        {
            error = ERROR_LINK + gl.glGetProgramInfoLog(program);
            gl.glDeleteProgram(program);
        }
        return error;
    }

    /**
     * Private constructor.
     */
    private GlPrograms()
    {
        throw new AssertionError();
    }
}
