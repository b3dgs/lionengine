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

import java.nio.Buffer;

/**
 * Binding of the OpenGL ES 2.0 functions the renderer calls, given by the platform through {@link GlContext}
 * (ADR-0114, ADR-0124, REQ-FE-002).
 *
 * <p>
 * Each method calls the OpenGL ES 2.0 function of the same name with the same arguments (Khronos OpenGL ES 2.0
 * reference pages), except where its description says otherwise; the binding adds no check and no state. A desktop
 * binding calls the OpenGL 2.1 functions of the same names, the framebuffer functions coming from OpenGL 3.0 or the
 * {@code ARB_framebuffer_object} extension, which take the same arguments. Arrays are
 * read or written from the given offset; buffers are direct, in native byte order, and read from their position. The
 * renderer passes the values of the GL constants, which the binding passes through unchanged. Implementations:
 * {@code AndroidGl} of {@code platform-android} over {@code android.opengl.GLES20}, {@code LwjglGl} of
 * {@code platform-lwjgl} over the OpenGL bindings of LWJGL, {@code IosGl} of {@code platform-ios} over the framework
 * {@code OpenGLES}, {@code WebGl} of {@code platform-web} over WebGL; a fake binding in the test JAR of
 * {@code render-opengl}.
 * </p>
 *
 * <p>
 * Threads: the thread where the context of the {@link GlContext} is current, the runtime thread of the platform.
 * </p>
 *
 * @since 11.0.0
 */
public interface Gl
{
    /**
     * Selects the active texture unit.
     *
     * @param texture The texture unit.
     */
    void glActiveTexture(int texture);

    /**
     * Attaches a shader to a program.
     *
     * @param program The program object name.
     * @param shader The shader object name.
     */
    void glAttachShader(int program, int shader);

    /**
     * Binds a vertex attribute name to an index, before the link.
     *
     * @param program The program object name.
     * @param index The index of the vertex attribute.
     * @param name The attribute name (never {@code null}).
     */
    void glBindAttribLocation(int program, int index, String name);

    /**
     * Binds a buffer object.
     *
     * @param target The target.
     * @param buffer The buffer object name.
     */
    void glBindBuffer(int target, int buffer);

    /**
     * Binds a framebuffer object.
     *
     * @param target The target.
     * @param framebuffer The framebuffer object name, {@code 0} for the surface.
     */
    void glBindFramebuffer(int target, int framebuffer);

    /**
     * Binds a texture object to the active unit.
     *
     * @param target The target.
     * @param texture The texture object name.
     */
    void glBindTexture(int target, int texture);

    /**
     * Sets the blending factors of the color and of the alpha.
     *
     * @param srcRgb The source factor of the color.
     * @param dstRgb The destination factor of the color.
     * @param srcAlpha The source factor of the alpha.
     * @param dstAlpha The destination factor of the alpha.
     */
    void glBlendFuncSeparate(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha);

    /**
     * Creates the data store of the bound buffer.
     *
     * @param target The target.
     * @param size The size in bytes.
     * @param data The data, from its position, {@code null} to allocate without data.
     * @param usage The expected usage.
     */
    void glBufferData(int target, int size, Buffer data, int usage);

    /**
     * Updates a part of the data store of the bound buffer.
     *
     * @param target The target.
     * @param offset The byte offset in the data store.
     * @param size The size in bytes.
     * @param data The data, from its position (never {@code null}).
     */
    void glBufferSubData(int target, int offset, int size, Buffer data);

    /**
     * Returns the completeness status of the bound framebuffer.
     *
     * @param target The target.
     * @return The status, {@code GL_FRAMEBUFFER_COMPLETE} when complete.
     */
    int glCheckFramebufferStatus(int target);

    /**
     * Clears buffers of the bound framebuffer, inside the scissor box when the scissor test is on.
     *
     * @param mask The buffers to clear, a bitwise or of the buffer bits.
     */
    void glClear(int mask);

    /**
     * Sets the clear color.
     *
     * @param red The red value in {@code [0, 1]}.
     * @param green The green value in {@code [0, 1]}.
     * @param blue The blue value in {@code [0, 1]}.
     * @param alpha The alpha value in {@code [0, 1]}.
     */
    void glClearColor(float red, float green, float blue, float alpha);

    /**
     * Compiles a shader.
     *
     * @param shader The shader object name.
     */
    void glCompileShader(int shader);

    /**
     * Creates a program object.
     *
     * @return The program name, {@code 0} on failure.
     */
    int glCreateProgram();

    /**
     * Creates a shader object.
     *
     * @param type The shader type, vertex or fragment.
     * @return The shader name, {@code 0} on failure.
     */
    int glCreateShader(int type);

    /**
     * Deletes framebuffer objects.
     *
     * @param count The number of names.
     * @param names The names to delete (never {@code null}).
     * @param offset The index of the first name in the array.
     */
    void glDeleteFramebuffers(int count, int[] names, int offset);

    /**
     * Deletes a program object.
     *
     * @param program The program object name.
     */
    void glDeleteProgram(int program);

    /**
     * Deletes a shader object.
     *
     * @param shader The shader object name.
     */
    void glDeleteShader(int shader);

    /**
     * Deletes texture objects.
     *
     * @param count The number of names.
     * @param names The names to delete (never {@code null}).
     * @param offset The index of the first name in the array.
     */
    void glDeleteTextures(int count, int[] names, int offset);

    /**
     * Disables a capability.
     *
     * @param cap The capability.
     */
    void glDisable(int cap);

    /**
     * Disables a vertex attribute array.
     *
     * @param index The index of the vertex attribute.
     */
    void glDisableVertexAttribArray(int index);

    /**
     * Draws primitives from the enabled vertex attributes.
     *
     * @param mode The primitive mode.
     * @param first The first vertex.
     * @param vertices The number of vertices.
     */
    void glDrawArrays(int mode, int first, int vertices);

    /**
     * Draws primitives from the indices of the bound element array buffer.
     *
     * @param mode The primitive mode.
     * @param elements The number of elements.
     * @param type The type of the indices.
     * @param indexOffset The byte offset of the first index in the bound element array buffer.
     */
    void glDrawElements(int mode, int elements, int type, int indexOffset);

    /**
     * Enables a capability.
     *
     * @param cap The capability.
     */
    void glEnable(int cap);

    /**
     * Enables a vertex attribute array.
     *
     * @param index The index of the vertex attribute.
     */
    void glEnableVertexAttribArray(int index);

    /**
     * Attaches a texture to the bound framebuffer.
     *
     * @param target The target.
     * @param attachment The attachment point.
     * @param textureTarget The texture target.
     * @param texture The texture object name.
     * @param level The mipmap level, {@code 0}.
     */
    void glFramebufferTexture2D(int target, int attachment, int textureTarget, int texture, int level);

    /**
     * Creates buffer object names.
     *
     * @param count The number of names.
     * @param names The array receiving the names (never {@code null}).
     * @param offset The index of the first name in the array.
     */
    void glGenBuffers(int count, int[] names, int offset);

    /**
     * Creates framebuffer object names.
     *
     * @param count The number of names.
     * @param names The array receiving the names (never {@code null}).
     * @param offset The index of the first name in the array.
     */
    void glGenFramebuffers(int count, int[] names, int offset);

    /**
     * Creates texture object names.
     *
     * @param count The number of names.
     * @param names The array receiving the names (never {@code null}).
     * @param offset The index of the first name in the array.
     */
    void glGenTextures(int count, int[] names, int offset);

    /**
     * Reads integer state values.
     *
     * @param parameter The parameter name.
     * @param values The array receiving the values (never {@code null}).
     * @param offset The index of the first value in the array.
     */
    void glGetIntegerv(int parameter, int[] values, int offset);

    /**
     * Returns the information log of a program.
     *
     * @param program The program object name.
     * @return The log, empty if none (never {@code null}).
     */
    String glGetProgramInfoLog(int program);

    /**
     * Reads a parameter of a program.
     *
     * @param program The program object name.
     * @param parameter The parameter name.
     * @param values The array receiving the values (never {@code null}).
     * @param offset The index of the first value in the array.
     */
    void glGetProgramiv(int program, int parameter, int[] values, int offset);

    /**
     * Returns the information log of a shader.
     *
     * @param shader The shader object name.
     * @return The log, empty if none (never {@code null}).
     */
    String glGetShaderInfoLog(int shader);

    /**
     * Reads a parameter of a shader.
     *
     * @param shader The shader object name.
     * @param parameter The parameter name.
     * @param values The array receiving the values (never {@code null}).
     * @param offset The index of the first value in the array.
     */
    void glGetShaderiv(int shader, int parameter, int[] values, int offset);

    /**
     * Returns the location of a uniform of a linked program.
     *
     * @param program The program object name.
     * @param name The uniform name (never {@code null}).
     * @return The location, {@code -1} if the program has no active uniform of this name.
     */
    int glGetUniformLocation(int program, String name);

    /**
     * Links a program.
     *
     * @param program The program object name.
     */
    void glLinkProgram(int program);

    /**
     * Sets a pixel storage mode.
     *
     * @param parameter The parameter name.
     * @param param The value.
     */
    void glPixelStorei(int parameter, int param);

    /**
     * Reads a block of pixels of the bound framebuffer, in pixels from its bottom-left corner, row {@code 0} at the
     * bottom (ADR-0199): the renderer reads with the format {@code GL_RGBA} and the type {@code GL_UNSIGNED_BYTE}, the
     * pair every OpenGL ES 2.0 implementation supports, four bytes per pixel, the rows packed with the default pack
     * alignment of 4.
     *
     * @param x The left edge in pixels.
     * @param y The bottom edge in pixels.
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @param format The format of the pixels.
     * @param type The type of the pixel components.
     * @param pixels The buffer the pixels are written to, from its position (never {@code null}).
     */
    void glReadPixels(int x, int y, int width, int height, int format, int type, Buffer pixels);

    /**
     * Sets the scissor box, in pixels of the bound framebuffer from its bottom-left corner.
     *
     * @param x The left edge in pixels.
     * @param y The bottom edge in pixels.
     * @param width The width in pixels.
     * @param height The height in pixels.
     */
    void glScissor(int x, int y, int width, int height);

    /**
     * Sets the source of a shader.
     *
     * @param shader The shader object name.
     * @param source The source text (never {@code null}).
     */
    void glShaderSource(int shader, String source);

    /**
     * Specifies the image of mipmap level {@code 0} of the bound texture, without border: calls
     * {@code glTexImage2D(target, 0, internalFormat, width, height, 0, format, type, pixels)}.
     *
     * @param target The target.
     * @param internalFormat The internal format.
     * @param width The width in pixels.
     * @param height The height in pixels.
     * @param format The format of the pixels.
     * @param type The type of the pixel components.
     * @param pixels The pixels, from the position of the buffer, {@code null} to allocate without data.
     */
    void glTexImage2D(int target, int internalFormat, int width, int height, int format, int type, Buffer pixels);

    /**
     * Replaces rows of the image of mipmap level {@code 0} of the bound texture, from its left edge: calls
     * {@code glTexSubImage2D(target, 0, 0, y, width, height, format, type, pixels)}.
     *
     * @param target The target.
     * @param y The first row replaced.
     * @param width The width in pixels.
     * @param height The number of rows.
     * @param format The format of the pixels.
     * @param type The type of the pixel components.
     * @param pixels The pixels, from the position of the buffer (never {@code null}).
     */
    void glTexSubImage2D(int target, int y, int width, int height, int format, int type, Buffer pixels);

    /**
     * Sets a parameter of the bound texture.
     *
     * @param target The target.
     * @param parameter The parameter name.
     * @param param The value.
     */
    void glTexParameteri(int target, int parameter, int param);

    /**
     * Sets a {@code float} uniform of the program in use.
     *
     * @param location The uniform location, {@code -1} to ignore the call.
     * @param value The value.
     */
    void glUniform1f(int location, float value);

    /**
     * Sets an {@code int} or sampler uniform of the program in use.
     *
     * @param location The uniform location, {@code -1} to ignore the call.
     * @param value The value.
     */
    void glUniform1i(int location, int value);

    /**
     * Sets a {@code vec2} uniform of the program in use.
     *
     * @param location The uniform location, {@code -1} to ignore the call.
     * @param vx The first value.
     * @param vy The second value.
     */
    void glUniform2f(int location, float vx, float vy);

    /**
     * Sets one {@code mat4} uniform of the program in use, not transposed (OpenGL ES 2.0 refuses a transposed matrix):
     * {@code glUniformMatrix4fv(location, 1, false, values)}.
     *
     * @param location The uniform location, {@code -1} to ignore the call.
     * @param values The 16 values of the matrix, column after column, read from the index {@code 0}.
     */
    void glUniformMatrix4fv(int location, float[] values);

    /**
     * Installs a program for the following draws.
     *
     * @param program The program object name, {@code 0} for none.
     */
    void glUseProgram(int program);

    /**
     * Defines a vertex attribute array in the bound array buffer.
     *
     * @param index The index of the vertex attribute.
     * @param components The number of components per vertex, from {@code 1} to {@code 4}.
     * @param type The type of the components.
     * @param normalized {@code true} to normalize fixed-point values.
     * @param stride The bytes between two vertices, {@code 0} for packed values.
     * @param bufferOffset The byte offset of the first component in the bound array buffer.
     */
    void glVertexAttribPointer(int index, int components, int type, boolean normalized, int stride, int bufferOffset);

    /**
     * Sets the viewport, in pixels of the bound framebuffer from its bottom-left corner.
     *
     * @param x The left edge in pixels.
     * @param y The bottom edge in pixels.
     * @param width The width in pixels.
     * @param height The height in pixels.
     */
    void glViewport(int x, int y, int width, int height);
}
