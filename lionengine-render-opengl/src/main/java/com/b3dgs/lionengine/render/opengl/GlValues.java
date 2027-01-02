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
 * Values of the OpenGL ES 2.0 constants the renderer passes to {@link Gl} (Khronos {@code gl2.h}).
 */
final class GlValues
{
    /** {@code GL_ZERO}. */
    static final int ZERO = 0;
    /** {@code GL_ONE}. */
    static final int ONE = 1;
    /** {@code GL_TRIANGLES}. */
    static final int TRIANGLES = 0x0004;
    /** {@code GL_TRIANGLE_STRIP}. */
    static final int TRIANGLE_STRIP = 0x0005;
    /** {@code GL_ONE_MINUS_SRC_ALPHA}. */
    static final int ONE_MINUS_SRC_ALPHA = 0x0303;
    /** {@code GL_ONE_MINUS_DST_ALPHA}. */
    static final int ONE_MINUS_DST_ALPHA = 0x0305;
    /** {@code GL_DST_COLOR}. */
    static final int DST_COLOR = 0x0306;
    /** {@code GL_CULL_FACE}. */
    static final int CULL_FACE = 0x0B44;
    /** {@code GL_DEPTH_TEST}. */
    static final int DEPTH_TEST = 0x0B71;
    /** {@code GL_BLEND}. */
    static final int BLEND = 0x0BE2;
    /** {@code GL_SCISSOR_TEST}. */
    static final int SCISSOR_TEST = 0x0C11;
    /** {@code GL_UNPACK_ALIGNMENT}. */
    static final int UNPACK_ALIGNMENT = 0x0CF5;
    /** {@code GL_MAX_TEXTURE_SIZE}. */
    static final int MAX_TEXTURE_SIZE = 0x0D33;
    /** {@code GL_TEXTURE_2D}. */
    static final int TEXTURE_2D = 0x0DE1;
    /** {@code GL_UNSIGNED_BYTE}. */
    static final int UNSIGNED_BYTE = 0x1401;
    /** {@code GL_UNSIGNED_SHORT}. */
    static final int UNSIGNED_SHORT = 0x1403;
    /** {@code GL_FLOAT}. */
    static final int FLOAT = 0x1406;
    /** {@code GL_RGBA}. */
    static final int RGBA = 0x1908;
    /** {@code GL_LUMINANCE}. */
    static final int LUMINANCE = 0x1909;
    /** {@code GL_NEAREST}. */
    static final int NEAREST = 0x2600;
    /** {@code GL_LINEAR}. */
    static final int LINEAR = 0x2601;
    /** {@code GL_LINEAR_MIPMAP_LINEAR}. */
    static final int LINEAR_MIPMAP_LINEAR = 0x2703;
    /** {@code GL_TEXTURE_MAG_FILTER}. */
    static final int TEXTURE_MAG_FILTER = 0x2800;
    /** {@code GL_TEXTURE_MIN_FILTER}. */
    static final int TEXTURE_MIN_FILTER = 0x2801;
    /** {@code GL_TEXTURE_WRAP_S}. */
    static final int TEXTURE_WRAP_S = 0x2802;
    /** {@code GL_TEXTURE_WRAP_T}. */
    static final int TEXTURE_WRAP_T = 0x2803;
    /** {@code GL_COLOR_BUFFER_BIT}. */
    static final int COLOR_BUFFER_BIT = 0x4000;
    /** {@code GL_CLAMP_TO_EDGE}. */
    static final int CLAMP_TO_EDGE = 0x812F;
    /** {@code GL_TEXTURE0}. */
    static final int TEXTURE0 = 0x84C0;
    /** {@code GL_TEXTURE1}. */
    static final int TEXTURE1 = 0x84C1;
    /** {@code GL_TEXTURE2}. */
    static final int TEXTURE2 = 0x84C2;
    /** {@code GL_TEXTURE3}. */
    static final int TEXTURE3 = 0x84C3;
    /** {@code GL_ARRAY_BUFFER}. */
    static final int ARRAY_BUFFER = 0x8892;
    /** {@code GL_ELEMENT_ARRAY_BUFFER}. */
    static final int ELEMENT_ARRAY_BUFFER = 0x8893;
    /** {@code GL_STATIC_DRAW}. */
    static final int STATIC_DRAW = 0x88E4;
    /** {@code GL_DYNAMIC_DRAW}. */
    static final int DYNAMIC_DRAW = 0x88E8;
    /** {@code GL_FRAGMENT_SHADER}. */
    static final int FRAGMENT_SHADER = 0x8B30;
    /** {@code GL_VERTEX_SHADER}. */
    static final int VERTEX_SHADER = 0x8B31;
    /** {@code GL_COMPILE_STATUS}. */
    static final int COMPILE_STATUS = 0x8B81;
    /** {@code GL_LINK_STATUS}. */
    static final int LINK_STATUS = 0x8B82;
    /** {@code GL_FRAMEBUFFER_COMPLETE}. */
    static final int FRAMEBUFFER_COMPLETE = 0x8CD5;
    /** {@code GL_COLOR_ATTACHMENT0}. */
    static final int COLOR_ATTACHMENT0 = 0x8CE0;
    /** {@code GL_FRAMEBUFFER}. */
    static final int FRAMEBUFFER = 0x8D40;

    /**
     * Private constructor.
     */
    private GlValues()
    {
        throw new AssertionError();
    }
}
