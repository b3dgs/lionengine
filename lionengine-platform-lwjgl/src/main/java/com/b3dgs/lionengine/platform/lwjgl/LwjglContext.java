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
package com.b3dgs.lionengine.platform.lwjgl;

import java.util.concurrent.atomic.AtomicReference;

import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.render.opengl.Gl;
import com.b3dgs.lionengine.render.opengl.GlContext;

/**
 * The {@link GlContext} capability of the LWJGL platform: the OpenGL 2.1 context of its window, current on the thread
 * running the loop from the opening of the window to its destruction (ADR-0114, ADR-0124).
 *
 * <p>
 * A GLFW context is never lost while its window lives, so the platform has one context, of generation {@value
 * #GENERATION}; its shading language is GLSL 1.20. The thread is written and read on the thread of the loop; it is
 * held atomically so that another thread, such as one releasing a texture, reads {@code 0}.
 * </p>
 */
final class LwjglContext implements GlContext
{
    /** Generation of the only context of the platform. */
    static final int GENERATION = 1;
    /** Shading language version of desktop OpenGL 2.1: GLSL 1.20. */
    static final int SHADING_LANGUAGE = 120;

    /** GLFW, which gives the binding. */
    private final Glfw glfw;
    /** Log sink of the platform. */
    private final LogSink logSink;
    /** Thread where the context is current, {@code null} while there is no window. */
    private final AtomicReference<Thread> thread = new AtomicReference<>();

    /**
     * Creates the capability; no context is current until {@link #setThread(Thread)}.
     *
     * @param glfw GLFW.
     * @param logSink The log sink of the platform.
     */
    LwjglContext(Glfw glfw, LogSink logSink)
    {
        this.glfw = glfw;
        this.logSink = logSink;
    }

    /**
     * Sets the thread where the context is current.
     *
     * @param current The thread, {@code null} once the window is destroyed.
     */
    void setThread(Thread current)
    {
        thread.set(current);
    }

    @Override
    public Gl getGl()
    {
        return glfw.getGl();
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * {@value #GENERATION} on the thread of the loop while the window exists, {@code 0} otherwise.
     * </p>
     */
    @Override
    public int getGeneration()
    {
        return Thread.currentThread() == thread.get() ? GENERATION : 0;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Desktop OpenGL 2.1: {@value #SHADING_LANGUAGE}.
     * </p>
     */
    @Override
    public int getShadingLanguageVersion()
    {
        return SHADING_LANGUAGE;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Desktop OpenGL 2.1: any size.
     * </p>
     */
    @Override
    public boolean hasMipmapsOfAnySize()
    {
        return true;
    }

    @Override
    public LogSink getLogSink()
    {
        return logSink;
    }
}
