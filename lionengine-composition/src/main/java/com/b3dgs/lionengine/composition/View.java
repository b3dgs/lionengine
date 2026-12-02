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
package com.b3dgs.lionengine.composition;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Viewport;

/**
 * A view: one {@link Camera} shown in one {@link Viewport} of the logical frame (REQ-MP-001, REQ-CAM-009, ADR-0031
 * section 3, ADR-0146 decision 5, ADR-0149).
 *
 * <p>
 * <b>Size.</b> The camera's frame size is the viewport's size: the view sets it when it is created and at each
 * {@link #setViewport(Viewport)} ({@link Camera#setFrameSize(int, int)}), shown from the next frame, not interpolated.
 * The camera keeps its view width in meters, so a smaller viewport shows the same width of the world with fewer pixels
 * per meter; a game that wants the same pixels per meter in every view sets the camera's view width to the viewport
 * width divided by them ({@link Camera#setViewWidth(double)}). The game moves and updates the camera in the update
 * phase as usual, and does not change its frame size itself.
 * </p>
 *
 * <p>
 * <b>Frame.</b> {@link #render(CommandBuffer, double, ViewRenderer)} first reads the camera state interpolated with
 * {@code alpha} into the view's {@link ViewFrame}: the {@link ViewTransform} and the whole-pixel rectangle. It then
 * sets the viewport on the command buffer, which clips and offsets the following commands, calls the renderer, which
 * adds the layers of the view with positions relative to the viewport, and resets the viewport to the whole frame
 * after it. A view renders nothing outside its viewport. Several views are rendered in order by {@link Views}, the
 * viewport reset once after the last.
 * </p>
 *
 * <p>
 * <b>Lifecycle.</b> Runtime thread only (REQ-RT-001), created on the thread that creates the platform or on the
 * runtime thread. The game owns the camera; the view holds a reference only. A frame allocates nothing but the one
 * {@link ViewTransform} the camera creates per call, accepted by ADR-0091 decision 2 (REQ-RT-006); a new viewport
 * allocates its rectangle in the command buffer until the buffer fits the busiest frame.
 * </p>
 *
 * @since 11.0.0
 */
public final class View
{
    /** Camera of the view. */
    private final Camera camera;
    /** Values of the view given to the renderer. */
    private final ViewFrame frame = new ViewFrame();
    /** Viewport of the view. */
    private Viewport viewport;

    /**
     * Creates a view and sets the camera's frame size to the viewport's size.
     *
     * @param camera The camera of the view (never {@code null}), owned by the game.
     * @param viewport The viewport of the view, in logical-frame pixels (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}; the camera is left unchanged.
     */
    public View(Camera camera, Viewport viewport)
    {
        if (camera == null)
        {
            throw new IllegalArgumentException("Camera must not be null");
        }
        checkViewport(viewport);
        this.camera = camera;
        this.viewport = viewport;
        camera.setFrameSize(viewport.width(), viewport.height());
    }

    /**
     * Returns the camera of the view, to move and update it in the update phase; never given to the render code.
     *
     * @return The camera.
     */
    public Camera getCamera()
    {
        return camera;
    }

    /**
     * Returns the viewport of the view.
     *
     * @return The viewport, in logical-frame pixels.
     */
    public Viewport getViewport()
    {
        return viewport;
    }

    /**
     * Changes the viewport of the view and sets the camera's frame size to its size, shown from the next frame.
     *
     * @param viewport The viewport, in logical-frame pixels (never {@code null}).
     * @throws IllegalArgumentException If {@code viewport} is {@code null}; the view is left unchanged.
     */
    public void setViewport(Viewport viewport)
    {
        checkViewport(viewport);
        this.viewport = viewport;
        camera.setFrameSize(viewport.width(), viewport.height());
    }

    /**
     * Renders the view alone: sets its viewport, calls the renderer with the values of the frame, then resets the
     * viewport to the whole logical frame. The rank of the frame is {@code 0}.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param alpha The presentation factor of the loop, in [0, 1].
     * @param renderer The render code of the view's layers (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null} or {@code alpha} is outside [0, 1]; nothing is
     *             added.
     */
    public void render(CommandBuffer commands, double alpha, ViewRenderer renderer)
    {
        checkRender(commands, renderer);
        render(0, commands, alpha, renderer);
        commands.resetViewport();
    }

    /**
     * Renders the view without resetting the viewport after it: reads the frame values, sets the viewport and calls
     * the renderer.
     *
     * @param index The rank of the view.
     * @param commands The command buffer, checked by the caller.
     * @param alpha The presentation factor, checked by the camera before anything is added.
     * @param renderer The renderer, checked by the caller.
     */
    void render(int index, CommandBuffer commands, double alpha, ViewRenderer renderer)
    {
        final ViewTransform transform = camera.getViewTransform(alpha);
        frame.set(index, alpha, viewport, transform, camera.getPixelX(alpha), camera.getPixelY(alpha));
        commands.setViewport(viewport);
        renderer.render(commands, frame);
    }

    /**
     * Checks the arguments of a render.
     *
     * @param commands The command buffer.
     * @param renderer The renderer.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    static void checkRender(CommandBuffer commands, ViewRenderer renderer)
    {
        if (commands == null || renderer == null)
        {
            throw new IllegalArgumentException("Commands and renderer must not be null");
        }
    }

    /**
     * Checks a viewport.
     *
     * @param viewport The viewport.
     * @throws IllegalArgumentException If {@code viewport} is {@code null}.
     */
    private static void checkViewport(Viewport viewport)
    {
        if (viewport == null)
        {
            throw new IllegalArgumentException("Viewport must not be null");
        }
    }
}
