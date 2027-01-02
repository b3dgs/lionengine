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
 * The functions of {@link Gl} that make, bind and fill textures, under the same rules (ADR-0643, REQ-FE-002). A binding
 * implements {@link Gl}, never this interface alone.
 *
 * @since 11.0.0
 */
public interface GlTextureFunctions
{
    /**
     * Selects the active texture unit.
     *
     * @param texture The texture unit.
     */
    void glActiveTexture(int texture);

    /**
     * Binds a texture object to the active unit.
     *
     * @param target The target.
     * @param texture The texture object name.
     */
    void glBindTexture(int target, int texture);

    /**
     * Deletes texture objects.
     *
     * @param count The number of names.
     * @param names The names to delete (never {@code null}).
     * @param offset The index of the first name in the array.
     */
    void glDeleteTextures(int count, int[] names, int offset);

    /**
     * Creates texture object names.
     *
     * @param count The number of names.
     * @param names The array receiving the names (never {@code null}).
     * @param offset The index of the first name in the array.
     */
    void glGenTextures(int count, int[] names, int offset);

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
     * Makes the reduced images of the bound texture, each half the size of the previous one, from its image of mipmap
     * level {@code 0} (ADR-0643). OpenGL ES 2.0 and WebGL 1 accept a texture whose sides are powers of two only,
     * unless the context says otherwise ({@link GlContext#hasMipmapsOfAnySize()}).
     *
     * @param target The target.
     */
    void glGenerateMipmap(int target);
}
