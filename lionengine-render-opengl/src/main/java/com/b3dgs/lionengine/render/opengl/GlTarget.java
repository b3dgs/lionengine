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
 * A render target: a framebuffer object with a color texture of a size, made again after a context loss or a change
 * of size (ADR-0114).
 *
 * <p>
 * The texture is RGBA, sampled with nearest-neighbor unless the caller changes it, clamped to its edges. Its row
 * {@code 0} is the bottom of the image, as drawn with clip coordinates. Thread: the thread of the context.
 * </p>
 */
final class GlTarget
{
    /** Message of an incomplete framebuffer. */
    private static final String ERROR_INCOMPLETE = "Framebuffer not complete: ";

    /** Scratch array of names. */
    private final int[] names = new int[1];
    /** Framebuffer name, {@code 0} until made. */
    private int framebuffer;
    /** Texture name, {@code 0} until made. */
    private int texture;
    /** Width of the target in pixels. */
    private int width;
    /** Height of the target in pixels. */
    private int height;
    /** Generation of the context the objects were made in, {@code 0} before. */
    private int generation;

    /**
     * Creates a target; its objects are made by {@link #ensure(Gl, int, int, int)}.
     */
    GlTarget()
    {
        super();
    }

    /**
     * Makes the objects for a size in the current context, unless they exist already; deletes the objects of another
     * size made in the same context.
     *
     * @param gl The binding.
     * @param targetWidth The width in pixels (positive).
     * @param targetHeight The height in pixels (positive).
     * @param current The generation of the current context.
     * @throws IllegalStateException If the framebuffer is not complete.
     */
    void ensure(Gl gl, int targetWidth, int targetHeight, int current)
    {
        if (generation == current && width == targetWidth && height == targetHeight)
        {
            return;
        }
        if (generation == current)
        {
            delete(gl);
        }
        generation = 0;
        gl.glGenTextures(1, names, 0);
        texture = names[0];
        gl.glBindTexture(GlValues.TEXTURE_2D, texture);
        GlTextures.setParameters(gl, GlValues.NEAREST);
        gl.glTexImage2D(GlValues.TEXTURE_2D,
                        GlValues.RGBA,
                        targetWidth,
                        targetHeight,
                        GlValues.RGBA,
                        GlValues.UNSIGNED_BYTE,
                        null);
        gl.glGenFramebuffers(1, names, 0);
        framebuffer = names[0];
        gl.glBindFramebuffer(GlValues.FRAMEBUFFER, framebuffer);
        gl.glFramebufferTexture2D(GlValues.FRAMEBUFFER,
                                  GlValues.COLOR_ATTACHMENT0,
                                  GlValues.TEXTURE_2D,
                                  texture,
                                  0);
        final int status = gl.glCheckFramebufferStatus(GlValues.FRAMEBUFFER);
        if (status != GlValues.FRAMEBUFFER_COMPLETE)
        {
            delete(gl);
            throw new IllegalStateException(ERROR_INCOMPLETE + status);
        }
        generation = current;
        width = targetWidth;
        height = targetHeight;
    }

    /**
     * Deletes the objects of the current context.
     *
     * @param gl The binding.
     */
    private void delete(Gl gl)
    {
        names[0] = framebuffer;
        gl.glDeleteFramebuffers(1, names, 0);
        names[0] = texture;
        gl.glDeleteTextures(1, names, 0);
    }

    /**
     * Binds the framebuffer and sets the viewport to the whole target.
     *
     * @param gl The binding.
     */
    void bind(Gl gl)
    {
        gl.glBindFramebuffer(GlValues.FRAMEBUFFER, framebuffer);
        gl.glViewport(0, 0, width, height);
    }

    /**
     * Returns the framebuffer of the target.
     *
     * @return The framebuffer name, {@code 0} until made.
     */
    int getFramebuffer()
    {
        return framebuffer;
    }

    /**
     * Returns the texture of the target.
     *
     * @return The texture name.
     */
    int getTexture()
    {
        return texture;
    }

    /**
     * Returns the width of the target.
     *
     * @return The width in pixels.
     */
    int getWidth()
    {
        return width;
    }

    /**
     * Returns the height of the target.
     *
     * @return The height in pixels.
     */
    int getHeight()
    {
        return height;
    }
}
