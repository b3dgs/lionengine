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
package com.b3dgs.lionengine.platform.ios;

import org.robovm.apple.coreanimation.CAEAGLLayer;
import org.robovm.apple.opengles.EAGLContext;
import org.robovm.apple.opengles.EAGLRenderingAPI;

import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.render.opengl.Gl;
import com.b3dgs.lionengine.render.opengl.GlContext;

/**
 * OpenGL ES 2.0 context of the view of {@link IosPlatform}, its framebuffer, and the {@link GlContext} capability
 * (REQ-PLATFORM-008, REQ-PLATFORM-002, ADR-0543).
 *
 * <p>
 * The framebuffer holds one color renderbuffer whose storage is the layer of the view: it is made again at each change
 * of the size of the view. iOS keeps the context while the application is suspended, so its generation is always
 * {@code 1}. Main thread.
 * </p>
 */
final class IosSurface implements GlContext
{
    /** Shading language version of OpenGL ES 2.0 (GLSL ES 1.00). */
    private static final int SHADING_LANGUAGE = 100;
    /** Generation of the only context. */
    private static final int GENERATION = 1;
    /** GL_FRAMEBUFFER. */
    private static final int FRAMEBUFFER = 0x8D40;
    /** GL_RENDERBUFFER. */
    private static final int RENDERBUFFER = 0x8D41;
    /** GL_COLOR_ATTACHMENT0. */
    private static final int COLOR = 0x8CE0;
    /** GL_FRAMEBUFFER_COMPLETE. */
    private static final int COMPLETE = 0x8CD5;

    /** Binding of the GL functions. */
    private final IosGl gl = new IosGl();
    /** Context. */
    private final EAGLContext context = new EAGLContext(EAGLRenderingAPI.OpenGLES2);
    /** Layer the frames are shown in. */
    private final CAEAGLLayer layer;
    /** Log sink of the platform. */
    private final LogSink logSink;
    /** Color renderbuffer. */
    private final int renderbuffer;
    /** Whether the framebuffer has a storage. */
    private boolean ready;

    /**
     * Creates the context and the framebuffer, without storage until {@link #resize()}.
     *
     * @param layer The layer of the view.
     * @param logSink The log sink of the platform.
     */
    IosSurface(CAEAGLLayer layer, LogSink logSink)
    {
        super();
        this.layer = layer;
        this.logSink = logSink;
        makeCurrent();
        final int[] name = new int[1];
        GlFunctions.glGenFramebuffers(1, name);
        gl.setScreen(name[0]);
        GlFunctions.glGenRenderbuffers(1, name);
        renderbuffer = name[0];
    }

    /**
     * Makes the context current on the main thread.
     */
    void makeCurrent()
    {
        EAGLContext.setCurrentContext(context);
    }

    /**
     * Gives the framebuffer a storage of the present size of the layer.
     */
    void resize()
    {
        makeCurrent();
        gl.glBindFramebuffer(FRAMEBUFFER, 0);
        GlFunctions.glBindRenderbuffer(RENDERBUFFER, renderbuffer);
        final boolean stored = context.renderbufferStorage(RENDERBUFFER, layer);
        GlFunctions.glFramebufferRenderbuffer(FRAMEBUFFER, COLOR, RENDERBUFFER, renderbuffer);
        ready = stored && gl.glCheckFramebufferStatus(FRAMEBUFFER) == COMPLETE;
    }

    /**
     * Tells whether a frame can be drawn.
     *
     * @return {@code true} once the framebuffer has a storage: not while the view has no size.
     */
    boolean isReady()
    {
        return ready;
    }

    /**
     * Shows the frame drawn.
     */
    void present()
    {
        GlFunctions.glBindRenderbuffer(RENDERBUFFER, renderbuffer);
        context.presentRenderbuffer(RENDERBUFFER);
    }

    /**
     * Waits for the end of the commands given to the driver: iOS ends an application that draws in the background.
     */
    void finish()
    {
        makeCurrent();
        GlFunctions.glFinish();
    }

    /**
     * Releases the framebuffer and leaves the context.
     */
    void release()
    {
        makeCurrent();
        ready = false;
        GlFunctions.glDeleteRenderbuffers(1, new int[]
        {
            renderbuffer
        });
        EAGLContext.setCurrentContext(null);
    }

    @Override
    public Gl getGl()
    {
        return gl;
    }

    @Override
    public int getGeneration()
    {
        return EAGLContext.getCurrentContext() == null ? 0 : GENERATION;
    }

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
