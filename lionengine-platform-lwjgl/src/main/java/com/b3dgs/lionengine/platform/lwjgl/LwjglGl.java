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

import java.nio.Buffer;
import java.util.Arrays;

import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL13C;
import org.lwjgl.opengl.GL14C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.system.MemoryUtil;

import com.b3dgs.lionengine.render.opengl.Gl;

/**
 * Binding of the functions of {@link Gl} over the OpenGL bindings of LWJGL, for the OpenGL 2.1 context of the LWJGL
 * platform (ADR-0114, ADR-0124).
 *
 * <p>
 * Each method calls the desktop OpenGL function of the same name, from OpenGL 1.1 to 2.0, and the framebuffer
 * functions of OpenGL 3.0, whose entry points are those of {@code ARB_framebuffer_object} on a 2.1 context. Buffers
 * are read from their position through their address. The functions taking arrays of names call the single-name
 * functions of LWJGL once per name; the integer queries of shaders and programs give one value. Stateless: it calls
 * the context current on the calling thread.
 * </p>
 */
final class LwjglGl implements Gl
{
    /**
     * Returns the address of a buffer at its position.
     *
     * @param buffer The direct buffer, {@code null} for none.
     * @return The address, {@code 0} for none.
     */
    private static long address(Buffer buffer)
    {
        if (buffer == null)
        {
            return MemoryUtil.NULL;
        }
        return MemoryUtil.memAddress(buffer);
    }

    /**
     * Creates the binding.
     */
    LwjglGl()
    {
        super();
    }

    @Override
    public void glActiveTexture(int texture)
    {
        GL13C.glActiveTexture(texture);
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
    public void glBindBuffer(int target, int buffer)
    {
        GL15C.glBindBuffer(target, buffer);
    }

    @Override
    public void glBindFramebuffer(int target, int framebuffer)
    {
        GL30C.glBindFramebuffer(target, framebuffer);
    }

    @Override
    public void glBindTexture(int target, int texture)
    {
        GL11C.glBindTexture(target, texture);
    }

    @Override
    public void glBlendFuncSeparate(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha)
    {
        GL14C.glBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
    }

    @Override
    public void glBufferData(int target, int size, Buffer data, int usage)
    {
        GL15C.nglBufferData(target, size, address(data), usage);
    }

    @Override
    public void glBufferSubData(int target, int offset, int size, Buffer data)
    {
        GL15C.nglBufferSubData(target, offset, size, address(data));
    }

    @Override
    public int glCheckFramebufferStatus(int target)
    {
        return GL30C.glCheckFramebufferStatus(target);
    }

    @Override
    public void glClear(int mask)
    {
        GL11C.glClear(mask);
    }

    @Override
    public void glClearColor(float red, float green, float blue, float alpha)
    {
        GL11C.glClearColor(red, green, blue, alpha);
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
    public void glDeleteBuffers(int count, int[] names, int offset)
    {
        for (int i = 0; i < count; i++)
        {
            GL15C.glDeleteBuffers(names[offset + i]);
        }
    }

    @Override
    public void glDeleteFramebuffers(int count, int[] names, int offset)
    {
        for (int i = 0; i < count; i++)
        {
            GL30C.glDeleteFramebuffers(names[offset + i]);
        }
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
    public void glDeleteTextures(int count, int[] names, int offset)
    {
        for (int i = 0; i < count; i++)
        {
            GL11C.glDeleteTextures(names[offset + i]);
        }
    }

    @Override
    public void glDisable(int cap)
    {
        GL11C.glDisable(cap);
    }

    @Override
    public void glDisableVertexAttribArray(int index)
    {
        GL20C.glDisableVertexAttribArray(index);
    }

    @Override
    public void glDrawArrays(int mode, int first, int vertices)
    {
        GL11C.glDrawArrays(mode, first, vertices);
    }

    @Override
    public void glDrawElements(int mode, int elements, int type, int indexOffset)
    {
        GL11C.glDrawElements(mode, elements, type, indexOffset);
    }

    @Override
    public void glEnable(int cap)
    {
        GL11C.glEnable(cap);
    }

    @Override
    public void glEnableVertexAttribArray(int index)
    {
        GL20C.glEnableVertexAttribArray(index);
    }

    @Override
    public void glFramebufferTexture2D(int target, int attachment, int textureTarget, int texture, int level)
    {
        GL30C.glFramebufferTexture2D(target, attachment, textureTarget, texture, level);
    }

    @Override
    public void glGenBuffers(int count, int[] names, int offset)
    {
        for (int i = 0; i < count; i++)
        {
            names[offset + i] = GL15C.glGenBuffers();
        }
    }

    @Override
    public void glGenFramebuffers(int count, int[] names, int offset)
    {
        for (int i = 0; i < count; i++)
        {
            names[offset + i] = GL30C.glGenFramebuffers();
        }
    }

    @Override
    public void glGenTextures(int count, int[] names, int offset)
    {
        for (int i = 0; i < count; i++)
        {
            names[offset + i] = GL11C.glGenTextures();
        }
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * From an offset other than {@code 0}, the values are written through a copy of the rest of the array.
     * </p>
     */
    @Override
    public void glGetIntegerv(int parameter, int[] values, int offset)
    {
        if (offset == 0)
        {
            GL11C.glGetIntegerv(parameter, values);
        }
        else
        {
            final int[] rest = Arrays.copyOfRange(values, offset, values.length);
            GL11C.glGetIntegerv(parameter, rest);
            System.arraycopy(rest, 0, values, offset, rest.length);
        }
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
    public void glPixelStorei(int parameter, int param)
    {
        GL11C.glPixelStorei(parameter, param);
    }

    @Override
    public void glScissor(int x, int y, int width, int height)
    {
        GL11C.glScissor(x, y, width, height);
    }

    @Override
    public void glShaderSource(int shader, String source)
    {
        GL20C.glShaderSource(shader, source);
    }

    @Override
    public void glTexImage2D(int target, int internalFormat, int width, int height, int format, int type, Buffer pixels)
    {
        GL11C.nglTexImage2D(target, 0, internalFormat, width, height, 0, format, type, address(pixels));
    }

    @Override
    public void glTexParameteri(int target, int parameter, int param)
    {
        GL11C.glTexParameteri(target, parameter, param);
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
    public void glUseProgram(int program)
    {
        GL20C.glUseProgram(program);
    }

    @Override
    public void glVertexAttribPointer(int index,
                                      int components,
                                      int type,
                                      boolean normalized,
                                      int stride,
                                      int bufferOffset)
    {
        GL20C.glVertexAttribPointer(index, components, type, normalized, stride, bufferOffset);
    }

    @Override
    public void glViewport(int x, int y, int width, int height)
    {
        GL11C.glViewport(x, y, width, height);
    }
}
