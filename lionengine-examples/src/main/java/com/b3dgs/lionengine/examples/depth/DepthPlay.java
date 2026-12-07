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
package com.b3dgs.lionengine.examples.depth;

import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * A scene of the depth examples as its launchers run it: stepped with the keys of {@link DepthKeys}, drawn between
 * two steps, closed at the end (REQ-DOC-001, ADR-0254).
 *
 * <p>
 * Headless: a scene takes the images, the input state and the command buffer from its caller, so that its test runs
 * it without a window, and {@code DepthDesktop} and {@code DepthLwjgl} run the same scene in a window of each
 * renderer. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public interface DepthPlay
{
    /**
     * Advances the scene by one step.
     *
     * @param input The input state bound by {@link DepthKeys#createBindings()}, advanced by the caller for this step
     *            (never {@code null}).
     * @param stepSeconds The constant step, in seconds (positive).
     */
    void update(InputState input, double stepSeconds);

    /**
     * Draws a frame.
     *
     * @param commands The command buffer of the frame, of the size of the scene (never {@code null}).
     * @param alpha The interpolation factor, from {@code 0} (the start of the last step) to {@code 1} (its end).
     */
    void render(CommandBuffer commands, double alpha);

    /**
     * Releases what the scene loaded or created. The scene is not used afterwards.
     */
    void close();
}
