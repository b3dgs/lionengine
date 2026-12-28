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
package com.b3dgs.lionengine.platform.web;

import org.teavm.jso.webgl.WebGLRenderingContext;

import com.b3dgs.lionengine.LogSink;
import com.b3dgs.lionengine.render.opengl.Gl;
import com.b3dgs.lionengine.render.opengl.GlContext;

/**
 * WebGL 1 context of a canvas (REQ-PLATFORM-009, ADR-0545). The browser may take it, when the graphics driver restarts
 * for example, and give it back: a new generation, without any object of the one before.
 */
final class WebContext implements GlContext
{
    /** Version of GLSL ES in WebGL 1. */
    private static final int SHADING_LANGUAGE = 100;

    /** Binding. */
    private final WebGl gl;
    /** Log sink. */
    private final LogSink logSink;
    /** Number of times the context was given. */
    private int generation = 1;
    /** Whether the context is lost. */
    private boolean lost;

    /**
     * Creates the context.
     *
     * @param context The context of the canvas.
     * @param logSink The log sink of the platform.
     */
    WebContext(WebGLRenderingContext context, LogSink logSink)
    {
        super();
        this.logSink = logSink;
        gl = new WebGl(context);
    }

    /**
     * Marks the context as lost: its objects are gone.
     */
    void lose()
    {
        lost = true;
        gl.forget();
    }

    /**
     * Marks the context as given back.
     */
    void restore()
    {
        lost = false;
        generation++;
    }

    /**
     * Tells whether the context can draw.
     *
     * @return {@code false} while it is lost.
     */
    boolean isReady()
    {
        return !lost;
    }

    @Override
    public Gl getGl()
    {
        return gl;
    }

    @Override
    public int getGeneration()
    {
        return generation;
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
