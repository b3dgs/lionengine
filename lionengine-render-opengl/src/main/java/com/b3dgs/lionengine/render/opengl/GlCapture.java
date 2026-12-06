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

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import com.b3dgs.lionengine.render.FrameSource;

/**
 * Frame capture of the OpenGL renderer (ADR-0199, REQ-FE-004, REQ-DISPLAY-010).
 *
 * <p>
 * {@code glReadPixels} in {@code GL_RGBA} and {@code GL_UNSIGNED_BYTE}, the pair every OpenGL ES 2.0 implementation
 * supports: {@link FrameSource#LOGICAL} from the framebuffer of the logical frame, {@link FrameSource#SURFACE} from the
 * default framebuffer, the back buffer the platform has not swapped yet. Row {@code 0} of OpenGL is the bottom, so the
 * rows are flipped, and the alpha read is dropped for {@code 0xFF}. The bytes are read into one direct buffer, grown
 * to the largest size read and kept, so a capture allocates nothing after the first one at a size. The default
 * framebuffer, the binding a present leaves, is bound again after a read of the logical frame. The read waits for the
 * GPU to finish the frame. Thread: the thread of the context.
 * </p>
 */
final class GlCapture
{
    /** Bytes per pixel read. */
    private static final int BYTES = 4;
    /** Mask of an unsigned byte. */
    private static final int BYTE_MASK = 0xFF;
    /** Opaque alpha. */
    private static final int OPAQUE = 0xFF000000;
    /** Shift of the red channel. */
    private static final int RED_SHIFT = 16;
    /** Shift of the green channel. */
    private static final int GREEN_SHIFT = 8;

    /** Bytes read, {@code null} before the first read. */
    private ByteBuffer buffer;
    /** Whether a frame was presented. */
    private boolean presented;
    /** Generation of the context the last present drew in, {@code 0} when it drew nothing. */
    private int generation;
    /** Surface width of the last present, in device pixels. */
    private int surfaceWidth;
    /** Surface height of the last present, in device pixels. */
    private int surfaceHeight;

    /**
     * Creates the capture; its buffer is made at the first read.
     */
    GlCapture()
    {
        super();
    }

    /**
     * Keeps what a present drew in.
     *
     * @param current The generation of the context the present drew in, {@code 0} when it drew nothing.
     * @param width The surface width in device pixels.
     * @param height The surface height in device pixels.
     */
    void presented(int current, int width, int height)
    {
        presented = true;
        generation = current;
        surfaceWidth = width;
        surfaceHeight = height;
    }

    /**
     * Captures the frame presented last.
     *
     * @param context The context of the backend.
     * @param frame The target of the logical frame.
     * @param source The source.
     * @param target The array of the pixels.
     * @throws IllegalArgumentException If {@code source} or {@code target} is {@code null}, or {@code target} is
     *             shorter than the source.
     * @throws IllegalStateException If no frame was presented yet, or the last present drew nothing or in a context
     *             lost since.
     */
    void capture(GlContext context, GlTarget frame, FrameSource source, int[] target)
    {
        check(context, source, target);
        final boolean logical = source == FrameSource.LOGICAL;
        final int width = logical ? frame.getWidth() : surfaceWidth;
        final int height = logical ? frame.getHeight() : surfaceHeight;
        final int count = width * height;
        if (target.length < count)
        {
            throw new IllegalArgumentException("Target of " + target.length + " values for " + width + 'x' + height);
        }
        if (count > 0)
        {
            read(context.getGl(), logical ? frame.getFramebuffer() : 0, width, height);
            flip(target, width, height);
        }
    }

    /**
     * Checks the arguments of a capture and that the frame presented last can be read.
     *
     * @param context The context of the backend.
     * @param source The source.
     * @param target The array of the pixels.
     * @throws IllegalArgumentException If {@code source} or {@code target} is {@code null}.
     * @throws IllegalStateException If no frame was presented yet, or the last present drew nothing or in a context
     *             lost since.
     */
    private void check(GlContext context, FrameSource source, int[] target)
    {
        if (source == null || target == null)
        {
            throw new IllegalArgumentException("Source and target must not be null");
        }
        if (!presented)
        {
            throw new IllegalStateException("No frame presented to capture");
        }
        if (generation == 0 || context.getGeneration() != generation)
        {
            throw new IllegalStateException("The context was lost: the last frame presented is gone");
        }
    }

    /**
     * Reads the pixels of a framebuffer into the buffer, made or grown first if needed, then binds the default
     * framebuffer.
     *
     * @param gl The binding.
     * @param framebuffer The framebuffer to read, {@code 0} for the surface.
     * @param width The width in pixels.
     * @param height The height in pixels.
     */
    private void read(Gl gl, int framebuffer, int width, int height)
    {
        final int bytes = width * height * BYTES;
        if (buffer == null || buffer.capacity() < bytes)
        {
            buffer = ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder());
        }
        buffer.clear();
        gl.glBindFramebuffer(GlValues.FRAMEBUFFER, framebuffer);
        gl.glReadPixels(0, 0, width, height, GlValues.RGBA, GlValues.UNSIGNED_BYTE, buffer);
        if (framebuffer != 0)
        {
            gl.glBindFramebuffer(GlValues.FRAMEBUFFER, 0);
        }
    }

    /**
     * Writes the pixels read into the target: the rows flipped, the alpha opaque.
     *
     * @param target The array of the pixels.
     * @param width The width in pixels.
     * @param height The height in pixels.
     */
    private void flip(int[] target, int width, int height)
    {
        for (int row = 0; row < height; row++)
        {
            int in = (height - 1 - row) * width * BYTES;
            final int out = row * width;
            for (int x = 0; x < width; x++)
            {
                final int red = buffer.get(in) & BYTE_MASK;
                final int green = buffer.get(in + 1) & BYTE_MASK;
                final int blue = buffer.get(in + 2) & BYTE_MASK;
                target[out + x] = OPAQUE | red << RED_SHIFT | green << GREEN_SHIFT | blue;
                in += BYTES;
            }
        }
    }
}
