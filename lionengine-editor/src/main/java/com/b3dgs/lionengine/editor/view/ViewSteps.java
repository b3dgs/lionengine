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
package com.b3dgs.lionengine.editor.view;

import com.b3dgs.lionengine.editor.ViewScene;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderBackend;
import com.b3dgs.lionengine.runtime.RenderCallback;
import com.b3dgs.lionengine.runtime.UpdateCallback;

/**
 * The update and render callbacks of the loop of a view: a step of its scene, counted; a frame of its scene written
 * into a cleared buffer, presented, then told to the frame listener. Thread: the thread that drives the view.
 */
final class ViewSteps implements UpdateCallback, RenderCallback
{
    /** Scene of the view. */
    private final ViewScene scene;
    /** Render backend of the view. */
    private final RenderBackend backend;
    /** Buffer of the frames. */
    private final CommandBuffer buffer;
    /** Listener of the frames presented, {@code null} if none. */
    private FrameListener listener;
    /** Number of steps of the scene. */
    private long steps;

    /**
     * Creates the callbacks of a view.
     *
     * @param scene The scene of the view.
     * @param backend The render backend of the view.
     * @param buffer The buffer of the frames.
     */
    ViewSteps(ViewScene scene, RenderBackend backend, CommandBuffer buffer)
    {
        this.scene = scene;
        this.backend = backend;
        this.buffer = buffer;
    }

    /**
     * Sets the listener of the frames presented.
     *
     * @param listener The listener, {@code null} for none.
     */
    void setListener(FrameListener listener)
    {
        this.listener = listener;
    }

    /**
     * Sets the size of the frame of the buffer.
     *
     * @param width The logical frame width in pixels (positive).
     * @param height The logical frame height in pixels (positive).
     * @throws IllegalArgumentException If a size is not positive; nothing changes then.
     */
    void resize(int width, int height)
    {
        buffer.resize(width, height);
    }

    /**
     * Returns the number of steps of the scene.
     *
     * @return The steps run since the creation.
     */
    long getSteps()
    {
        return steps;
    }

    @Override
    public void update(double stepSeconds)
    {
        scene.update(stepSeconds);
        steps++;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The unscaled delta is not used: a scene renders its state at {@code alpha}.
     * </p>
     */
    @Override
    public void render(double alpha, double unscaledDeltaSeconds)
    {
        buffer.clear();
        scene.render(buffer, alpha);
        backend.present(buffer);
        if (listener != null)
        {
            listener.framePresented(backend);
        }
    }
}
