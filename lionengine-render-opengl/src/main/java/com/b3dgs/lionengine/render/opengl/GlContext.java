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
 * GL context capability of a platform that renders with OpenGL ES 2.0, looked up with
 * {@code platform.getCapability(GlContext.class)} (ADR-0020, ADR-0022, ADR-0114, REQ-FE-002, REQ-PLATFORM-002).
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
 * Implementations: {@code platform-android} ({@code AndroidPlatform}); a fake binding for the JVM tests in the test JAR
 * of {@code render-opengl}.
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
}
