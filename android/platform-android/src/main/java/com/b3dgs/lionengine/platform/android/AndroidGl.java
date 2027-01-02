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
package com.b3dgs.lionengine.platform.android;

import java.nio.Buffer;

import android.opengl.GLES20;

import com.b3dgs.lionengine.render.opengl.Gl;

/**
 * Binding of the OpenGL ES 2.0 functions over {@code android.opengl.GLES20} (API 8), given to the renderer through the
 * {@code GlContext} capability of {@link AndroidPlatform} (ADR-0114). Each method calls the function of the same name;
 * {@link #glTexImage2D(int, int, int, int, int, int, Buffer)} passes the level {@code 0} and no border. Thread: the GL
 * thread of the platform.
 */
final class AndroidGl implements Gl
{
    /**
     * Creates the binding.
     */
    AndroidGl()
    {
        super();
    }

    @Override
    public void glActiveTexture(int texture)
    {
        GLES20.glActiveTexture(texture);
    }

    @Override
    public void glAttachShader(int program, int shader)
    {
        GLES20.glAttachShader(program, shader);
    }

    @Override
    public void glBindAttribLocation(int program, int index, String name)
    {
        GLES20.glBindAttribLocation(program, index, name);
    }

    @Override
    public void glBindBuffer(int target, int buffer)
    {
        GLES20.glBindBuffer(target, buffer);
    }

    @Override
    public void glBindFramebuffer(int target, int framebuffer)
    {
        GLES20.glBindFramebuffer(target, framebuffer);
    }

    @Override
    public void glBindTexture(int target, int texture)
    {
        GLES20.glBindTexture(target, texture);
    }

    @Override
    public void glBlendFuncSeparate(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha)
    {
        GLES20.glBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
    }

    @Override
    public void glBufferData(int target, int size, Buffer data, int usage)
    {
        GLES20.glBufferData(target, size, data, usage);
    }

    @Override
    public void glBufferSubData(int target, int offset, int size, Buffer data)
    {
        GLES20.glBufferSubData(target, offset, size, data);
    }

    @Override
    public int glCheckFramebufferStatus(int target)
    {
        return GLES20.glCheckFramebufferStatus(target);
    }

    @Override
    public void glClear(int mask)
    {
        GLES20.glClear(mask);
    }

    @Override
    public void glClearColor(float red, float green, float blue, float alpha)
    {
        GLES20.glClearColor(red, green, blue, alpha);
    }

    @Override
    public void glCompileShader(int shader)
    {
        GLES20.glCompileShader(shader);
    }

    @Override
    public int glCreateProgram()
    {
        return GLES20.glCreateProgram();
    }

    @Override
    public int glCreateShader(int type)
    {
        return GLES20.glCreateShader(type);
    }

    @Override
    public void glDeleteFramebuffers(int count, int[] names, int offset)
    {
        GLES20.glDeleteFramebuffers(count, names, offset);
    }

    @Override
    public void glDeleteProgram(int program)
    {
        GLES20.glDeleteProgram(program);
    }

    @Override
    public void glDeleteShader(int shader)
    {
        GLES20.glDeleteShader(shader);
    }

    @Override
    public void glDeleteTextures(int count, int[] names, int offset)
    {
        GLES20.glDeleteTextures(count, names, offset);
    }

    @Override
    public void glDisable(int cap)
    {
        GLES20.glDisable(cap);
    }

    @Override
    public void glDisableVertexAttribArray(int index)
    {
        GLES20.glDisableVertexAttribArray(index);
    }

    @Override
    public void glDrawArrays(int mode, int first, int vertices)
    {
        GLES20.glDrawArrays(mode, first, vertices);
    }

    @Override
    public void glDrawElements(int mode, int elements, int type, int indexOffset)
    {
        GLES20.glDrawElements(mode, elements, type, indexOffset);
    }

    @Override
    public void glEnable(int cap)
    {
        GLES20.glEnable(cap);
    }

    @Override
    public void glEnableVertexAttribArray(int index)
    {
        GLES20.glEnableVertexAttribArray(index);
    }

    @Override
    public void glFramebufferTexture2D(int target, int attachment, int textureTarget, int texture, int level)
    {
        GLES20.glFramebufferTexture2D(target, attachment, textureTarget, texture, level);
    }

    @Override
    public void glGenBuffers(int count, int[] names, int offset)
    {
        GLES20.glGenBuffers(count, names, offset);
    }

    @Override
    public void glGenFramebuffers(int count, int[] names, int offset)
    {
        GLES20.glGenFramebuffers(count, names, offset);
    }

    @Override
    public void glGenTextures(int count, int[] names, int offset)
    {
        GLES20.glGenTextures(count, names, offset);
    }

    @Override
    public void glGetIntegerv(int parameter, int[] values, int offset)
    {
        GLES20.glGetIntegerv(parameter, values, offset);
    }

    @Override
    public String glGetProgramInfoLog(int program)
    {
        return GLES20.glGetProgramInfoLog(program);
    }

    @Override
    public void glGetProgramiv(int program, int parameter, int[] values, int offset)
    {
        GLES20.glGetProgramiv(program, parameter, values, offset);
    }

    @Override
    public String glGetShaderInfoLog(int shader)
    {
        return GLES20.glGetShaderInfoLog(shader);
    }

    @Override
    public void glGetShaderiv(int shader, int parameter, int[] values, int offset)
    {
        GLES20.glGetShaderiv(shader, parameter, values, offset);
    }

    @Override
    public int glGetUniformLocation(int program, String name)
    {
        return GLES20.glGetUniformLocation(program, name);
    }

    @Override
    public void glLinkProgram(int program)
    {
        GLES20.glLinkProgram(program);
    }

    @Override
    public void glPixelStorei(int parameter, int param)
    {
        GLES20.glPixelStorei(parameter, param);
    }

    @Override
    public void glReadPixels(int x, int y, int width, int height, int format, int type, Buffer pixels)
    {
        GLES20.glReadPixels(x, y, width, height, format, type, pixels);
    }

    @Override
    public void glScissor(int x, int y, int width, int height)
    {
        GLES20.glScissor(x, y, width, height);
    }

    @Override
    public void glShaderSource(int shader, String source)
    {
        GLES20.glShaderSource(shader, source);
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
        GLES20.glTexImage2D(target, 0, internalFormat, width, height, 0, format, type, pixels);
    }

    @Override
    public void glTexSubImage2D(int target, int y, int width, int height, int format, int type, Buffer pixels)
    {
        GLES20.glTexSubImage2D(target, 0, 0, y, width, height, format, type, pixels);
    }

    @Override
    public void glGenerateMipmap(int target)
    {
        GLES20.glGenerateMipmap(target);
    }

    @Override
    public void glTexParameteri(int target, int parameter, int param)
    {
        GLES20.glTexParameteri(target, parameter, param);
    }

    @Override
    public void glUniform1f(int location, float value)
    {
        GLES20.glUniform1f(location, value);
    }

    @Override
    public void glUniform1i(int location, int value)
    {
        GLES20.glUniform1i(location, value);
    }

    @Override
    public void glUniform2f(int location, float vx, float vy)
    {
        GLES20.glUniform2f(location, vx, vy);
    }

    @Override
    public void glUniformMatrix4fv(int location, float[] values)
    {
        GLES20.glUniformMatrix4fv(location, 1, false, values, 0);
    }

    @Override
    public void glUseProgram(int program)
    {
        GLES20.glUseProgram(program);
    }

    @Override
    public void glVertexAttribPointer(int index,
                                      int components,
                                      int type,
                                      boolean normalized,
                                      int stride,
                                      int bufferOffset)
    {
        GLES20.glVertexAttribPointer(index, components, type, normalized, stride, bufferOffset);
    }

    @Override
    public void glViewport(int x, int y, int width, int height)
    {
        GLES20.glViewport(x, y, width, height);
    }
}
