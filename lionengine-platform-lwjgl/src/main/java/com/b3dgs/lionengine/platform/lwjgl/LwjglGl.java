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
 * are read or written from their position, through their address. The functions taking arrays of names call the
 * single-name functions of LWJGL once per name. The shader and program functions are those of {@link LwjglProgramGl}.
 * Stateless: it calls the context current on the calling thread.
 * </p>
 */
final class LwjglGl extends LwjglProgramGl
{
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
        GL15C.nglBufferData(target, size, data == null ? MemoryUtil.NULL : MemoryUtil.memAddress(data), usage);
    }

    @Override
    public void glBufferSubData(int target, int offset, int size, Buffer data)
    {
        GL15C.nglBufferSubData(target, offset, size, data == null ? MemoryUtil.NULL : MemoryUtil.memAddress(data));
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
    public void glDeleteFramebuffers(int count, int[] names, int offset)
    {
        for (int i = 0; i < count; i++)
        {
            GL30C.glDeleteFramebuffers(names[offset + i]);
        }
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
    public void glPixelStorei(int parameter, int param)
    {
        GL11C.glPixelStorei(parameter, param);
    }

    @Override
    public void glReadPixels(int x, int y, int width, int height, int format, int type, Buffer pixels)
    {
        GL11C.nglReadPixels(x, y, width, height, format, type, MemoryUtil.memAddress(pixels));
    }

    @Override
    public void glScissor(int x, int y, int width, int height)
    {
        GL11C.glScissor(x, y, width, height);
    }

    @Override
    public void glTexImage2D(int target, int internalFormat, int width, int height, int format, int type, Buffer pixels)
    {
        final long address = pixels == null ? MemoryUtil.NULL : MemoryUtil.memAddress(pixels);
        GL11C.nglTexImage2D(target, 0, internalFormat, width, height, 0, format, type, address);
    }

    @Override
    public void glTexSubImage2D(int target, int y, int width, int height, int format, int type, Buffer pixels)
    {
        GL11C.nglTexSubImage2D(target, 0, 0, y, width, height, format, type, MemoryUtil.memAddress(pixels));
    }

    @Override
    public void glGenerateMipmap(int target)
    {
        GL30C.glGenerateMipmap(target);
    }

    @Override
    public void glTexParameteri(int target, int parameter, int param)
    {
        GL11C.glTexParameteri(target, parameter, param);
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
