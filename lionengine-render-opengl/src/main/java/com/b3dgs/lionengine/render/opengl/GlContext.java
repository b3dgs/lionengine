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

import com.b3dgs.lionengine.LogSink;

/**
 * GL context capability of a platform that renders with OpenGL ES 2.0 or desktop OpenGL 2.1, looked up with
 * {@code platform.getCapability(GlContext.class)} (ADR-0020, ADR-0022, ADR-0114, ADR-0124, ADR-0490,
 * REQ-FE-002, REQ-PLATFORM-002).
 *
 * <p>
 * The platform owns the context and runs the loop on the thread where it is current (ADR-0018): the renderer calls
 * {@link #getGl()} and the GL functions on that thread only, during the render of an iteration. A platform can lose
 * its context (on Android, when the activity goes to the background) and create a new one: every GL object made in the
 * old context is gone, and the renderer makes them again from its own copies. The renderer finds out by comparing
 * {@link #getGeneration()} with the generation it made its objects in.
 * </p>
 *
 * <p>
 * Implementations: {@code platform-android} ({@code AndroidPlatform}, OpenGL ES 2.0), {@code platform-lwjgl}
 * ({@code LwjglPlatform}, desktop OpenGL 2.1), {@code platform-ios} ({@code IosPlatform}, OpenGL ES 2.0),
 * {@code platform-web} ({@code WebPlatform}, WebGL 1); a fake binding for the JVM tests in the test JAR of
 * {@code render-opengl}.
 * </p>
 *
 * @since 11.0.0
 */
public interface GlContext
{
    /**
     * Returns the binding of the GL functions, to call on the thread where the context is current.
     *
     * @return The binding (never {@code null}).
     */
    Gl getGl();

    /**
     * Returns the generation of the context current on the calling thread: a positive number, increased each time the
     * platform creates a context, so that a new context never has the generation of an earlier one.
     *
     * @return The generation of the current context, {@code 0} when no context is current on the calling thread
     *         (before the first context, after the loop thread ended, or on another thread).
     */
    int getGeneration();

    /**
     * Returns the version of the shading language of the contexts of the platform, fixed while the platform lives: the
     * renderer writes it in the {@code #version} line of its shaders, and adds the precision qualifier of the fragment
     * shaders for version {@code 100} only, since desktop GLSL 1.20 has none (ADR-0033, ADR-0124).
     *
     * @return {@code 100} for OpenGL ES 2.0 (GLSL ES 1.00), {@code 120} for desktop OpenGL 2.1 (GLSL 1.20).
     */
    int getShadingLanguageVersion();

    /**
     * Tells whether the current context makes the reduced images (mipmaps) of a texture of any size (ADR-0643). OpenGL
     * ES 2.0 and WebGL 1 make those of the textures whose sides are powers of two only, unless the driver does more;
     * the renderer then draws the other smooth textures without them. Called on the thread where the context is
     * current.
     *
     * @return {@code true} for any size, {@code false} for powers of two only (this default).
     */
    default boolean hasMipmapsOfAnySize()
    {
        return false;
    }

    /**
     * Returns the log sink of the platform, the one given at its creation, where the renderer writes what the graphics
     * driver refuses in a filter it prepares (ADR-0490). Called on the thread where the context is current.
     *
     * @return The log sink (never {@code null}).
     */
    LogSink getLogSink();
}
