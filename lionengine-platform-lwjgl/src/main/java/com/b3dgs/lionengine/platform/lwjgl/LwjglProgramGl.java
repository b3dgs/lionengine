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
package com.b3dgs.lionengine.platform.lwjgl;

import org.lwjgl.opengl.GL20C;

import com.b3dgs.lionengine.render.opengl.Gl;

/**
 * Binding of the shader and program functions of {@link Gl} over the OpenGL 2.0 bindings of LWJGL, for
 * {@link LwjglGl}, which binds the others: split so that no class passes 50 methods.
 *
 * <p>
 * The integer queries of shaders and programs give one value. Stateless: it calls the context current on the calling
 * thread.
 * </p>
 */
abstract class LwjglProgramGl implements Gl
{
    /**
     * Creates the binding.
     */
    LwjglProgramGl()
    {
        super();
    }

    @Override
    public void glAttachShader(int program, int shader)
    {
        GL20C.glAttachShader(program, shader);
    }

    @Override
    public void glBindAttribLocation(int program, int index, String name)
    {
        GL20C.glBindAttribLocation(program, index, name);
    }

    @Override
    public void glCompileShader(int shader)
    {
        GL20C.glCompileShader(shader);
    }

    @Override
    public int glCreateProgram()
    {
        return GL20C.glCreateProgram();
    }

    @Override
    public int glCreateShader(int type)
    {
        return GL20C.glCreateShader(type);
    }

    @Override
    public void glDeleteProgram(int program)
    {
        GL20C.glDeleteProgram(program);
    }

    @Override
    public void glDeleteShader(int shader)
    {
        GL20C.glDeleteShader(shader);
    }

    @Override
    public String glGetProgramInfoLog(int program)
    {
        return GL20C.glGetProgramInfoLog(program);
    }

    @Override
    public void glGetProgramiv(int program, int parameter, int[] values, int offset)
    {
        values[offset] = GL20C.glGetProgrami(program, parameter);
    }

    @Override
    public String glGetShaderInfoLog(int shader)
    {
        return GL20C.glGetShaderInfoLog(shader);
    }

    @Override
    public void glGetShaderiv(int shader, int parameter, int[] values, int offset)
    {
        values[offset] = GL20C.glGetShaderi(shader, parameter);
    }

    @Override
    public int glGetUniformLocation(int program, String name)
    {
        return GL20C.glGetUniformLocation(program, name);
    }

    @Override
    public void glLinkProgram(int program)
    {
        GL20C.glLinkProgram(program);
    }

    @Override
    public void glShaderSource(int shader, String source)
    {
        GL20C.glShaderSource(shader, source);
    }

    @Override
    public void glUniform1f(int location, float value)
    {
        GL20C.glUniform1f(location, value);
    }

    @Override
    public void glUniform1i(int location, int value)
    {
        GL20C.glUniform1i(location, value);
    }

    @Override
    public void glUniform2f(int location, float vx, float vy)
    {
        GL20C.glUniform2f(location, vx, vy);
    }

    @Override
    public void glUniformMatrix4fv(int location, float[] values)
    {
        GL20C.glUniformMatrix4fv(location, false, values);
    }

    @Override
    public void glUseProgram(int program)
    {
        GL20C.glUseProgram(program);
    }
}
