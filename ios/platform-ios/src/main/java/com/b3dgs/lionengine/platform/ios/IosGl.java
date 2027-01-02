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
package com.b3dgs.lionengine.platform.ios;

import java.nio.Buffer;
import java.nio.charset.StandardCharsets;

import org.robovm.rt.bro.ptr.BytePtr;

import com.b3dgs.lionengine.render.opengl.Gl;

/**
 * Binding of the OpenGL ES 2.0 functions over the framework {@code OpenGLES}, given to the renderer through the
 * {@code GlContext} capability of {@link IosPlatform} (REQ-PLATFORM-008, ADR-0543).
 *
 * <p>
 * Each method calls the function of the same name. iOS has no framebuffer {@code 0}: the view draws into a framebuffer
 * of its own, which {@link #glBindFramebuffer(int, int)} binds when the renderer asks for {@code 0}, the screen. The
 * buffers are direct. Thread: the main thread.
 * </p>
 */
final class IosGl implements Gl
{
    /** Longest log read from the driver, in bytes. */
    private static final int MAX_LOG = 4096;
    /** Most values one parameter of {@code glGetIntegerv} has. */
    private static final int MAX_VALUES = 16;

    /**
     * Returns some names of an array.
     *
     * @param names The names.
     * @param offset The index of the first one.
     * @param count The number of names.
     * @return A new array.
     */
    private static int[] slice(int[] names, int offset, int count)
    {
        final int[] part = new int[count];
        System.arraycopy(names, offset, part, 0, count);
        return part;
    }

    /** Framebuffer of the view, bound for the name {@code 0}. */
    private int screen;

    /**
     * Creates the binding.
     */
    IosGl()
    {
        super();
    }

    /**
     * Sets the framebuffer of the view.
     *
     * @param framebuffer The name of the framebuffer.
     */
    void setScreen(int framebuffer)
    {
        screen = framebuffer;
    }

    @Override
    public void glActiveTexture(int texture)
    {
        GlFunctions.glActiveTexture(texture);
    }

    @Override
    public void glAttachShader(int program, int shader)
    {
        GlFunctions.glAttachShader(program, shader);
    }

    @Override
    public void glBindAttribLocation(int program, int index, String name)
    {
        GlFunctions.glBindAttribLocation(program, index, name);
    }

    @Override
    public void glBindBuffer(int target, int buffer)
    {
        GlFunctions.glBindBuffer(target, buffer);
    }

    @Override
    public void glBindFramebuffer(int target, int framebuffer)
    {
        GlFunctions.glBindFramebuffer(target, framebuffer == 0 ? screen : framebuffer);
    }

    @Override
    public void glBindTexture(int target, int texture)
    {
        GlFunctions.glBindTexture(target, texture);
    }

    @Override
    public void glBlendFuncSeparate(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha)
    {
        GlFunctions.glBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
    }

    @Override
    public void glBufferData(int target, int size, Buffer data, int usage)
    {
        GlFunctions.glBufferData(target, size, data, usage);
    }

    @Override
    public void glBufferSubData(int target, int offset, int size, Buffer data)
    {
        GlFunctions.glBufferSubData(target, offset, size, data);
    }

    @Override
    public int glCheckFramebufferStatus(int target)
    {
        return GlFunctions.glCheckFramebufferStatus(target);
    }

    @Override
    public void glClear(int mask)
    {
        GlFunctions.glClear(mask);
    }

    @Override
    public void glClearColor(float red, float green, float blue, float alpha)
    {
        GlFunctions.glClearColor(red, green, blue, alpha);
    }

    @Override
    public void glCompileShader(int shader)
    {
        GlFunctions.glCompileShader(shader);
    }

    @Override
    public int glCreateProgram()
    {
        return GlFunctions.glCreateProgram();
    }

    @Override
    public int glCreateShader(int type)
    {
        return GlFunctions.glCreateShader(type);
    }

    @Override
    public void glDeleteFramebuffers(int count, int[] names, int offset)
    {
        GlFunctions.glDeleteFramebuffers(count, slice(names, offset, count));
    }

    @Override
    public void glDeleteProgram(int program)
    {
        GlFunctions.glDeleteProgram(program);
    }

    @Override
    public void glDeleteShader(int shader)
    {
        GlFunctions.glDeleteShader(shader);
    }

    @Override
    public void glDeleteTextures(int count, int[] names, int offset)
    {
        GlFunctions.glDeleteTextures(count, slice(names, offset, count));
    }

    @Override
    public void glDisable(int cap)
    {
        GlFunctions.glDisable(cap);
    }

    @Override
    public void glDisableVertexAttribArray(int index)
    {
        GlFunctions.glDisableVertexAttribArray(index);
    }

    @Override
    public void glDrawArrays(int mode, int first, int vertices)
    {
        GlFunctions.glDrawArrays(mode, first, vertices);
    }

    @Override
    public void glDrawElements(int mode, int elements, int type, int indexOffset)
    {
        GlFunctions.glDrawElements(mode, elements, type, indexOffset);
    }

    @Override
    public void glEnable(int cap)
    {
        GlFunctions.glEnable(cap);
    }

    @Override
    public void glEnableVertexAttribArray(int index)
    {
        GlFunctions.glEnableVertexAttribArray(index);
    }

    @Override
    public void glFramebufferTexture2D(int target, int attachment, int textureTarget, int texture, int level)
    {
        GlFunctions.glFramebufferTexture2D(target, attachment, textureTarget, texture, level);
    }

    @Override
    public void glGenBuffers(int count, int[] names, int offset)
    {
        final int[] made = new int[count];
        GlFunctions.glGenBuffers(count, made);
        System.arraycopy(made, 0, names, offset, count);
    }

    @Override
    public void glGenFramebuffers(int count, int[] names, int offset)
    {
        final int[] made = new int[count];
        GlFunctions.glGenFramebuffers(count, made);
        System.arraycopy(made, 0, names, offset, count);
    }

    @Override
    public void glGenTextures(int count, int[] names, int offset)
    {
        final int[] made = new int[count];
        GlFunctions.glGenTextures(count, made);
        System.arraycopy(made, 0, names, offset, count);
    }

    @Override
    public void glGetIntegerv(int parameter, int[] values, int offset)
    {
        final int[] read = new int[MAX_VALUES];
        GlFunctions.glGetIntegerv(parameter, read);
        System.arraycopy(read, 0, values, offset, Math.min(MAX_VALUES, values.length - offset));
    }

    @Override
    public String glGetProgramInfoLog(int program)
    {
        final int[] length = new int[1];
        final byte[] text = new byte[MAX_LOG];
        GlFunctions.glGetProgramInfoLog(program, MAX_LOG, length, text);
        return new String(text, 0, length[0], StandardCharsets.UTF_8);
    }

    @Override
    public void glGetProgramiv(int program, int parameter, int[] values, int offset)
    {
        final int[] read = new int[1];
        GlFunctions.glGetProgramiv(program, parameter, read);
        values[offset] = read[0];
    }

    @Override
    public String glGetShaderInfoLog(int shader)
    {
        final int[] length = new int[1];
        final byte[] text = new byte[MAX_LOG];
        GlFunctions.glGetShaderInfoLog(shader, MAX_LOG, length, text);
        return new String(text, 0, length[0], StandardCharsets.UTF_8);
    }

    @Override
    public void glGetShaderiv(int shader, int parameter, int[] values, int offset)
    {
        final int[] read = new int[1];
        GlFunctions.glGetShaderiv(shader, parameter, read);
        values[offset] = read[0];
    }

    @Override
    public int glGetUniformLocation(int program, String name)
    {
        return GlFunctions.glGetUniformLocation(program, name);
    }

    @Override
    public void glLinkProgram(int program)
    {
        GlFunctions.glLinkProgram(program);
    }

    @Override
    public void glPixelStorei(int parameter, int param)
    {
        GlFunctions.glPixelStorei(parameter, param);
    }

    @Override
    public void glReadPixels(int x, int y, int width, int height, int format, int type, Buffer pixels)
    {
        GlFunctions.glReadPixels(x, y, width, height, format, type, pixels);
    }

    @Override
    public void glScissor(int x, int y, int width, int height)
    {
        GlFunctions.glScissor(x, y, width, height);
    }

    @Override
    public void glShaderSource(int shader, String source)
    {
        final BytePtr text = BytePtr.toBytePtrZ(source, StandardCharsets.UTF_8);
        final BytePtr.BytePtrPtr texts = new BytePtr.BytePtrPtr();
        texts.set(text);
        GlFunctions.glShaderSource(shader, 1, texts, null);
    }

    @Override
    public void glTexImage2D(int target,
                             int internalFormat,
                             int width,
                             int height,
                             int format,
                             int type,
                             Buffer pixels)
    {
        GlFunctions.glTexImage2D(target, 0, internalFormat, width, height, 0, format, type, pixels);
    }

    @Override
    public void glTexSubImage2D(int target, int y, int width, int height, int format, int type, Buffer pixels)
    {
        GlFunctions.glTexSubImage2D(target, 0, 0, y, width, height, format, type, pixels);
    }

    @Override
    public void glGenerateMipmap(int target)
    {
        GlFunctions.glGenerateMipmap(target);
    }

    @Override
    public void glTexParameteri(int target, int parameter, int param)
    {
        GlFunctions.glTexParameteri(target, parameter, param);
    }

    @Override
    public void glUniform1f(int location, float value)
    {
        GlFunctions.glUniform1f(location, value);
    }

    @Override
    public void glUniform1i(int location, int value)
    {
        GlFunctions.glUniform1i(location, value);
    }

    @Override
    public void glUniform2f(int location, float vx, float vy)
    {
        GlFunctions.glUniform2f(location, vx, vy);
    }

    @Override
    public void glUniformMatrix4fv(int location, float[] values)
    {
        GlFunctions.glUniformMatrix4fv(location, 1, false, values);
    }

    @Override
    public void glUseProgram(int program)
    {
        GlFunctions.glUseProgram(program);
    }

    @Override
    public void glVertexAttribPointer(int index,
                                      int components,
                                      int type,
                                      boolean normalized,
                                      int stride,
                                      int bufferOffset)
    {
        GlFunctions.glVertexAttribPointer(index, components, type, normalized, stride, bufferOffset);
    }

    @Override
    public void glViewport(int x, int y, int width, int height)
    {
        GlFunctions.glViewport(x, y, width, height);
    }
}
