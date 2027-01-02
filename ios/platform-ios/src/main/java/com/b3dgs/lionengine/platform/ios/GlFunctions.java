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

import org.robovm.rt.bro.Bro;
import org.robovm.rt.bro.annotation.Bridge;
import org.robovm.rt.bro.annotation.Library;
import org.robovm.rt.bro.annotation.MachineSizedSInt;
import org.robovm.rt.bro.annotation.Pointer;
import org.robovm.rt.bro.ptr.BytePtr;

/**
 * Native functions of the framework {@code OpenGLES} the platform and its binding {@link IosGl} call, with the C
 * signatures of OpenGL ES 2.0: the parameters are those of the reference pages.
 */
@Library("OpenGLES")
final class GlFunctions
{
    static
    {
        Bro.bind(GlFunctions.class);
    }

    @Bridge
    static native void glActiveTexture(int texture);

    @Bridge
    static native void glAttachShader(int program, int shader);

    @Bridge
    static native void glBindAttribLocation(int program, int index, String name);

    @Bridge
    static native void glBindBuffer(int target, int buffer);

    @Bridge
    static native void glBindFramebuffer(int target, int framebuffer);

    @Bridge
    static native void glBindRenderbuffer(int target, int renderbuffer);

    @Bridge
    static native void glBindTexture(int target, int texture);

    @Bridge
    static native void glBlendFuncSeparate(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha);

    @Bridge
    static native void glBufferData(int target, @MachineSizedSInt long size, Buffer data, int usage);

    @Bridge
    static native void glBufferSubData(int target,
                                       @MachineSizedSInt long offset,
                                       @MachineSizedSInt long size,
                                       Buffer data);

    @Bridge
    static native int glCheckFramebufferStatus(int target);

    @Bridge
    static native void glClear(int mask);

    @Bridge
    static native void glClearColor(float red, float green, float blue, float alpha);

    @Bridge
    static native void glCompileShader(int shader);

    @Bridge
    static native int glCreateProgram();

    @Bridge
    static native int glCreateShader(int type);

    @Bridge
    static native void glDeleteFramebuffers(int count, int[] names);

    @Bridge
    static native void glDeleteProgram(int program);

    @Bridge
    static native void glDeleteRenderbuffers(int count, int[] names);

    @Bridge
    static native void glDeleteShader(int shader);

    @Bridge
    static native void glDeleteTextures(int count, int[] names);

    @Bridge
    static native void glDisable(int cap);

    @Bridge
    static native void glDisableVertexAttribArray(int index);

    @Bridge
    static native void glDrawArrays(int mode, int first, int vertices);

    @Bridge
    static native void glDrawElements(int mode, int elements, int type, @Pointer long indexOffset);

    @Bridge
    static native void glEnable(int cap);

    @Bridge
    static native void glEnableVertexAttribArray(int index);

    @Bridge
    static native void glFinish();

    @Bridge
    static native void glFramebufferRenderbuffer(int target, int attachment, int renderbufferTarget, int renderbuffer);

    @Bridge
    static native void glFramebufferTexture2D(int target, int attachment, int textureTarget, int texture, int level);

    @Bridge
    static native void glGenBuffers(int count, int[] names);

    @Bridge
    static native void glGenFramebuffers(int count, int[] names);

    @Bridge
    static native void glGenerateMipmap(int target);

    @Bridge
    static native void glGenRenderbuffers(int count, int[] names);

    @Bridge
    static native void glGenTextures(int count, int[] names);

    @Bridge
    static native void glGetIntegerv(int parameter, int[] values);

    @Bridge
    static native void glGetProgramInfoLog(int program, int size, int[] length, byte[] log);

    @Bridge
    static native void glGetProgramiv(int program, int parameter, int[] values);

    @Bridge
    static native void glGetRenderbufferParameteriv(int target, int parameter, int[] values);

    @Bridge
    static native void glGetShaderInfoLog(int shader, int size, int[] length, byte[] log);

    @Bridge
    static native void glGetShaderiv(int shader, int parameter, int[] values);

    @Bridge
    static native int glGetUniformLocation(int program, String name);

    @Bridge
    static native void glLinkProgram(int program);

    @Bridge
    static native void glPixelStorei(int parameter, int param);

    @Bridge
    static native void glReadPixels(int x, int y, int width, int height, int format, int type, Buffer pixels);

    @Bridge
    static native void glScissor(int x, int y, int width, int height);

    @Bridge
    static native void glShaderSource(int shader, int count, BytePtr.BytePtrPtr sources, int[] lengths);

    @Bridge
    static native void glTexImage2D(int target,
                                    int level,
                                    int internalFormat,
                                    int width,
                                    int height,
                                    int border,
                                    int format,
                                    int type,
                                    Buffer pixels);

    @Bridge
    static native void glTexSubImage2D(int target,
                                       int level,
                                       int left,
                                       int top,
                                       int width,
                                       int height,
                                       int format,
                                       int type,
                                       Buffer pixels);

    @Bridge
    static native void glTexParameteri(int target, int parameter, int param);

    @Bridge
    static native void glUniform1f(int location, float value);

    @Bridge
    static native void glUniform1i(int location, int value);

    @Bridge
    static native void glUniform2f(int location, float vx, float vy);

    @Bridge
    static native void glUniformMatrix4fv(int location, int count, boolean transpose, float[] values);

    @Bridge
    static native void glUseProgram(int program);

    @Bridge
    static native void glVertexAttribPointer(int index,
                                             int components,
                                             int type,
                                             boolean normalized,
                                             int stride,
                                             @Pointer long bufferOffset);

    @Bridge
    static native void glViewport(int x, int y, int width, int height);

    /**
     * Private constructor.
     */
    private GlFunctions()
    {
        throw new UnsupportedOperationException();
    }
}
