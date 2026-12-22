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

/**
 * Optional calls of a {@link GameWiring} around the work of each loop iteration, for example to measure the time of a
 * frame or to read input the game derives from its input states (ADR-0153, ADR-0467).
 *
 * <p>
 * Called on the runtime thread: {@link #beforeStep()} at the start of each update step, before the input states of
 * the wiring advance and the scenes update; {@link #afterStep()} at its end, once the scenes updated, for the work that
 * follows every scene, such as a queue of loading steps or a check of the keys that quit; {@link #beforeRender()} at
 * the start of each render, before the command buffer is cleared; {@link #afterRender()} once the render backend has
 * presented the buffer. An iteration without a step calls the two render methods only. Hot path: called every step and
 * every frame, so an implementation allocates nothing. Each method does nothing by default, so a hook implements only
 * the calls it needs.
 * </p>
 *
 * @since 11.0.0
 */
public interface LoopHook
{
    /**
     * Called at the start of each update step, before the input states advance.
     */
    default void beforeStep()
    {
        // Nothing by default.
    }

    /**
     * Called at the end of each update step, after the input states advanced and the scenes updated; the input states
     * still hold this step. Not called for a step whose update throws.
     */
    default void afterStep()
    {
        // Nothing by default.
    }

    /**
     * Called at the start of each render, before the command buffer is cleared.
     */
    default void beforeRender()
    {
        // Nothing by default.
    }

    /**
     * Called at the end of each render, after the command buffer was presented.
     */
    default void afterRender()
    {
        // Nothing by default.
    }
}
