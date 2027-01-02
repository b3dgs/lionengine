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
package com.b3dgs.lionengine.platform.web;

import java.nio.Buffer;
import java.util.ArrayList;
import java.util.List;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Uint8Array;
import org.teavm.jso.webgl.WebGLBuffer;
import org.teavm.jso.webgl.WebGLFramebuffer;
import org.teavm.jso.webgl.WebGLProgram;
import org.teavm.jso.webgl.WebGLRenderingContext;
import org.teavm.jso.webgl.WebGLShader;
import org.teavm.jso.webgl.WebGLTexture;
import org.teavm.jso.webgl.WebGLUniformLocation;

import com.b3dgs.lionengine.render.opengl.Gl;

/**
 * Binding of the OpenGL ES 2.0 functions over WebGL 1, given to the renderer through the {@code GlContext} capability
 * of {@link WebPlatform} (REQ-PLATFORM-009, ADR-0545).
 *
 * <p>
 * Each method calls the function of the same name. WebGL names its objects by JavaScript objects, OpenGL by numbers:
 * the binding keeps the object of each number, a number deleted being given again. The locations of the uniforms are
 * kept until the context is lost.
 * </p>
 */
final class WebGl implements Gl
{
    /** Location of a uniform the program does not use. */
    private static final int NONE = -1;

    /**
     * Returns the start of an array.
     *
     * @param data The array.
     * @param length The number of bytes.
     * @return The start, over the same bytes.
     */
    @JSBody(params =
    {
        "data", "length"
    }, script = "return data.subarray(0, length);")
    private static native Uint8Array start(Uint8Array data, int length);

    /**
     * Returns the bytes of a buffer.
     *
     * @param data The buffer.
     * @param size The number of bytes.
     * @return The bytes.
     */
    private static Uint8Array view(Buffer data, int size)
    {
        return start(Uint8Array.fromJavaBuffer(data), size);
    }

    /** Context. */
    private final WebGLRenderingContext context;
    /** Objects by name. */
    private final Names<JSObject> names = new Names<>();
    /** Locations of the uniforms. */
    private final List<WebGLUniformLocation> uniforms = new ArrayList<>();

    /**
     * Creates the binding.
     *
     * @param context The context.
     */
    WebGl(WebGLRenderingContext context)
    {
        super();
        this.context = context;
    }

    /**
     * Forgets the objects, which a lost context took with it.
     */
    void forget()
    {
        names.clear();
        uniforms.clear();
    }

    /**
     * Returns the location of a uniform.
     *
     * @param location The number of the location.
     * @return The location, {@code null} for a uniform the program does not use.
     */
    private WebGLUniformLocation uniform(int location)
    {
        return location == NONE ? null : uniforms.get(location);
    }

    /**
     * Returns a program.
     *
     * @param name The name.
     * @return The program, {@code null} if none.
     */
    private WebGLProgram program(int name)
    {
        return (WebGLProgram) names.get(name);
    }

    /**
     * Returns a shader.
     *
     * @param name The name.
     * @return The shader, {@code null} if none.
     */
    private WebGLShader shader(int name)
    {
        return (WebGLShader) names.get(name);
    }

    /**
     * Returns a buffer.
     *
     * @param name The name, {@code 0} for none.
     * @return The buffer, {@code null} if none.
     */
    private WebGLBuffer buffer(int name)
    {
        return (WebGLBuffer) names.get(name);
    }

    /**
     * Returns a framebuffer.
     *
     * @param name The name, {@code 0} for none.
     * @return The framebuffer, {@code null} if none.
     */
    private WebGLFramebuffer framebuffer(int name)
    {
        return (WebGLFramebuffer) names.get(name);
    }

    /**
     * Returns a texture.
     *
     * @param name The name, {@code 0} for none.
     * @return The texture, {@code null} if none.
     */
    private WebGLTexture texture(int name)
    {
        return (WebGLTexture) names.get(name);
    }

    @Override
    public void glActiveTexture(int texture)
    {
        context.activeTexture(texture);
    }

    @Override
    public void glAttachShader(int program, int shader)
    {
        context.attachShader(program(program), shader(shader));
    }

    @Override
    public void glBindAttribLocation(int program, int index, String name)
    {
        context.bindAttribLocation(program(program), index, name);
    }

    @Override
    public void glBindBuffer(int target, int buffer)
    {
        context.bindBuffer(target, buffer(buffer));
    }

    @Override
    public void glBindFramebuffer(int target, int framebuffer)
    {
        context.bindFramebuffer(target, framebuffer(framebuffer));
    }

    @Override
    public void glBindTexture(int target, int texture)
    {
        context.bindTexture(target, texture(texture));
    }

    @Override
    public void glBlendFuncSeparate(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha)
    {
        context.blendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
    }

    @Override
    public void glBufferData(int target, int size, Buffer data, int usage)
    {
        if (data == null)
        {
            context.bufferData(target, size, usage);
        }
        else
        {
            context.bufferData(target, view(data, size), usage);
        }
    }

    @Override
    public void glBufferSubData(int target, int offset, int size, Buffer data)
    {
        context.bufferSubData(target, offset, view(data, size));
    }

    @Override
    public int glCheckFramebufferStatus(int target)
    {
        return context.checkFramebufferStatus(target);
    }

    @Override
    public void glClear(int mask)
    {
        context.clear(mask);
    }

    @Override
    public void glClearColor(float red, float green, float blue, float alpha)
    {
        context.clearColor(red, green, blue, alpha);
    }

    @Override
    public void glCompileShader(int shader)
    {
        context.compileShader(shader(shader));
    }

    @Override
    public int glCreateProgram()
    {
        return names.add(context.createProgram());
    }

    @Override
    public int glCreateShader(int type)
    {
        return names.add(context.createShader(type));
    }

    @Override
    public void glDeleteFramebuffers(int count, int[] array, int offset)
    {
        for (int i = 0; i < count; i++)
        {
            context.deleteFramebuffer((WebGLFramebuffer) names.remove(array[offset + i]));
        }
    }

    @Override
    public void glDeleteProgram(int program)
    {
        context.deleteProgram((WebGLProgram) names.remove(program));
    }

    @Override
    public void glDeleteShader(int shader)
    {
        context.deleteShader((WebGLShader) names.remove(shader));
    }

    @Override
    public void glDeleteTextures(int count, int[] array, int offset)
    {
        for (int i = 0; i < count; i++)
        {
            context.deleteTexture((WebGLTexture) names.remove(array[offset + i]));
        }
    }

    @Override
    public void glDisable(int cap)
    {
        context.disable(cap);
    }

    @Override
    public void glDisableVertexAttribArray(int index)
    {
        context.disableVertexAttribArray(index);
    }

    @Override
    public void glDrawArrays(int mode, int first, int vertices)
    {
        context.drawArrays(mode, first, vertices);
    }

    @Override
    public void glDrawElements(int mode, int elements, int type, int indexOffset)
    {
        context.drawElements(mode, elements, type, indexOffset);
    }

    @Override
    public void glEnable(int cap)
    {
        context.enable(cap);
    }

    @Override
    public void glEnableVertexAttribArray(int index)
    {
        context.enableVertexAttribArray(index);
    }

    @Override
    public void glFramebufferTexture2D(int target, int attachment, int textureTarget, int texture, int level)
    {
        context.framebufferTexture2D(target, attachment, textureTarget, texture(texture), level);
    }

    @Override
    public void glGenBuffers(int count, int[] array, int offset)
    {
        for (int i = 0; i < count; i++)
        {
            array[offset + i] = names.add(context.createBuffer());
        }
    }

    @Override
    public void glGenFramebuffers(int count, int[] array, int offset)
    {
        for (int i = 0; i < count; i++)
        {
            array[offset + i] = names.add(context.createFramebuffer());
        }
    }

    @Override
    public void glGenTextures(int count, int[] array, int offset)
    {
        for (int i = 0; i < count; i++)
        {
            array[offset + i] = names.add(context.createTexture());
        }
    }

    @Override
    public void glGetIntegerv(int parameter, int[] values, int offset)
    {
        values[offset] = context.getParameteri(parameter);
    }

    @Override
    public String glGetProgramInfoLog(int program)
    {
        return context.getProgramInfoLog(program(program));
    }

    @Override
    public void glGetProgramiv(int program, int parameter, int[] values, int offset)
    {
        values[offset] = context.getProgramParameterb(program(program), parameter) ? 1 : 0;
    }

    @Override
    public String glGetShaderInfoLog(int shader)
    {
        return context.getShaderInfoLog(shader(shader));
    }

    @Override
    public void glGetShaderiv(int shader, int parameter, int[] values, int offset)
    {
        values[offset] = context.getShaderParameterb(shader(shader), parameter) ? 1 : 0;
    }

    @Override
    public int glGetUniformLocation(int program, String name)
    {
        final WebGLUniformLocation location = context.getUniformLocation(program(program), name);
        if (location == null)
        {
            return NONE;
        }
        uniforms.add(location);
        return uniforms.size() - 1;
    }

    @Override
    public void glLinkProgram(int program)
    {
        context.linkProgram(program(program));
    }

    @Override
    public void glPixelStorei(int parameter, int param)
    {
        context.pixelStorei(parameter, param);
    }

    @Override
    public void glReadPixels(int x, int y, int width, int height, int format, int type, Buffer pixels)
    {
        context.readPixels(x, y, width, height, format, type, Uint8Array.fromJavaBuffer(pixels));
    }

    @Override
    public void glScissor(int x, int y, int width, int height)
    {
        context.scissor(x, y, width, height);
    }

    @Override
    public void glShaderSource(int shader, String source)
    {
        context.shaderSource(shader(shader), source);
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
        context.texImage2D(target,
                           0,
                           internalFormat,
                           width,
                           height,
                           0,
                           format,
                           type,
                           pixels == null ? null : Uint8Array.fromJavaBuffer(pixels));
    }

    @Override
    public void glTexSubImage2D(int target, int y, int width, int height, int format, int type, Buffer pixels)
    {
        context.texSubImage2D(target, 0, 0, y, width, height, format, type, Uint8Array.fromJavaBuffer(pixels));
    }

    @Override
    public void glGenerateMipmap(int target)
    {
        context.generateMipmap(target);
    }

    @Override
    public void glTexParameteri(int target, int parameter, int param)
    {
        context.texParameteri(target, parameter, param);
    }

    @Override
    public void glUniform1f(int location, float value)
    {
        context.uniform1f(uniform(location), value);
    }

    @Override
    public void glUniform1i(int location, int value)
    {
        context.uniform1i(uniform(location), value);
    }

    @Override
    public void glUniform2f(int location, float vx, float vy)
    {
        context.uniform2f(uniform(location), vx, vy);
    }

    @Override
    public void glUniformMatrix4fv(int location, float[] values)
    {
        context.uniformMatrix4fv(uniform(location), false, values);
    }

    @Override
    public void glUseProgram(int program)
    {
        context.useProgram(program(program));
    }

    @Override
    public void glVertexAttribPointer(int index,
                                      int components,
                                      int type,
                                      boolean normalized,
                                      int stride,
                                      int bufferOffset)
    {
        context.vertexAttribPointer(index, components, type, normalized, stride, bufferOffset);
    }

    @Override
    public void glViewport(int x, int y, int width, int height)
    {
        context.viewport(x, y, width, height);
    }
}
