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

import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.RenderStage;

/**
 * Scissor test of the OpenGL renderer: the clip of a viewport to the target drawn on, whose rows OpenGL counts from
 * the bottom (ADR-0021, ADR-0460), and the viewport of the batch being drawn, so that a pass draws its batch only when
 * the viewport of the entries changes.
 */
final class GlScissor
{
    /**
     * Tells whether the viewport of a stage meets the target drawn on.
     *
     * @param stage The stage.
     * @param width The width of the target in pixels.
     * @param height The height of the target in pixels.
     * @return {@code true} if it holds a pixel of the target.
     */
    static boolean isVisible(RenderStage stage, int width, int height)
    {
        return stage.getClipLeft(width) < stage.getClipRight(width)
               && stage.getClipTop(height) < stage.getClipBottom(height);
    }

    /**
     * Clips the following draws to the viewport of a stage.
     *
     * @param gl The binding.
     * @param stage The stage.
     * @param width The width of the target drawn on in pixels.
     * @param height The height of the target drawn on in pixels.
     */
    static void set(Gl gl, RenderStage stage, int width, int height)
    {
        set(gl,
            stage.getClipLeft(width),
            stage.getClipTop(height),
            stage.getClipRight(width),
            stage.getClipBottom(height),
            height);
    }

    /**
     * Clips the following draws to a rectangle of the target, the scissor test on.
     *
     * @param gl The binding.
     * @param left The left edge in pixels.
     * @param top The top edge in pixels, from the top of the target.
     * @param right The right edge in pixels, not before the left one.
     * @param bottom The bottom edge in pixels, from the top of the target, not before the top one.
     * @param height The height of the target in pixels.
     */
    private static void set(Gl gl, int left, int top, int right, int bottom, int height)
    {
        gl.glEnable(GlValues.SCISSOR_TEST);
        gl.glScissor(left, height - bottom, right - left, bottom - top);
    }

    /** Whether a viewport is set for the batch. */
    private boolean known;
    /** Left edge of the viewport of the batch. */
    private int x;
    /** Top edge of the viewport of the batch. */
    private int y;
    /** Width of the viewport of the batch. */
    private int viewportWidth;
    /** Height of the viewport of the batch. */
    private int viewportHeight;

    /**
     * Creates the scissor of a pass, without viewport for its batch.
     */
    GlScissor()
    {
        super();
    }

    /**
     * Forgets the viewport of the batch, when the binding no longer has it: the next entry sets its own.
     */
    void forget()
    {
        known = false;
    }

    /**
     * Tells whether the viewport of an entry is the one of the batch.
     *
     * @param command The entry.
     * @return {@code true} if the entry can be added to the batch, {@code false} if the batch must be drawn, then the
     *         scissor set by {@link #set(Gl, RenderCommand, int, int)}.
     */
    boolean isCurrent(RenderCommand command)
    {
        final boolean placed = known && x == command.getViewportX() && y == command.getViewportY();
        return placed
               && viewportWidth == command.getViewportWidth()
               && viewportHeight == command.getViewportHeight();
    }

    /**
     * Clips the following draws to the viewport of an entry, which becomes the viewport of the batch.
     *
     * @param gl The binding.
     * @param command The entry.
     * @param width The width of the target drawn on in pixels.
     * @param height The height of the target drawn on in pixels.
     */
    void set(Gl gl, RenderCommand command, int width, int height)
    {
        known = true;
        x = command.getViewportX();
        y = command.getViewportY();
        viewportWidth = command.getViewportWidth();
        viewportHeight = command.getViewportHeight();
        set(gl,
            command.getClipLeft(width),
            command.getClipTop(height),
            command.getClipRight(width),
            command.getClipBottom(height),
            height);
    }
}
