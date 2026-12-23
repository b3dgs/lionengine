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
package com.b3dgs.lionengine.platform.android;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

import android.opengl.GLSurfaceView;

import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.render.opengl.Gl;
import com.b3dgs.lionengine.render.opengl.GlContext;

/**
 * Renderer of the GL surface of {@link AndroidPlatform} and its {@link GlContext} capability (ADR-0018, ADR-0114,
 * REQ-PLATFORM-002).
 *
 * <p>
 * The GL thread of the {@link GLSurfaceView} calls it: each new context increases the generation (a context created
 * after the first one is posted as a context loss followed by a restoration), each surface size is posted as a resize,
 * and each frame runs one iteration of the loop through the platform. The generation is current on the GL thread only.
 * </p>
 */
final class AndroidRenderer implements GLSurfaceView.Renderer, GlContext
{
    /** Shading language version of OpenGL ES 2.0 (GLSL ES 1.00). */
    private static final int SHADING_LANGUAGE = 100;

    /** Binding of the GL functions. */
    private final AndroidGl gl = new AndroidGl();
    /** Log sink of the platform. */
    private final LogSink logSink;
    /** GL thread, {@code null} until the first context. */
    private volatile Thread thread;
    /** Generation of the current context, {@code 0} before the first one; written on the GL thread. */
    private volatile int generation;
    /** Platform running the loop, set at its start. */
    private volatile AndroidPlatform platform;

    /**
     * Creates the renderer; the platform is given at its start.
     *
     * @param logSink The log sink of the platform.
     */
    AndroidRenderer(LogSink logSink)
    {
        super();
        this.logSink = logSink;
    }

    /**
     * Sets the platform running the loop.
     *
     * @param owner The platform.
     */
    void setPlatform(AndroidPlatform owner)
    {
        platform = owner;
    }

    @Override
    public void onSurfaceCreated(GL10 unused, EGLConfig config)
    {
        thread = Thread.currentThread();
        generation++;
        if (generation > 1)
        {
            platform.post(PlatformEvent.Kind.CONTEXT_LOST);
            platform.post(PlatformEvent.Kind.CONTEXT_RESTORED);
        }
    }

    @Override
    public void onSurfaceChanged(GL10 unused, int width, int height)
    {
        platform.resized(width, height);
    }

    @Override
    public void onDrawFrame(GL10 unused)
    {
        platform.frame();
    }

    @Override
    public Gl getGl()
    {
        return gl;
    }

    /**
     * Returns the GL thread.
     *
     * @return The thread of the GL callbacks, {@code null} before the first context.
     */
    Thread getThread()
    {
        return thread;
    }

    @Override
    public int getGeneration()
    {
        return Thread.currentThread() == thread ? generation : 0;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The surface has an OpenGL ES 2.0 context: GLSL ES 1.00.
     * </p>
     */
    @Override
    public int getShadingLanguageVersion()
    {
        return SHADING_LANGUAGE;
    }

    @Override
    public LogSink getLogSink()
    {
        return logSink;
    }
}
