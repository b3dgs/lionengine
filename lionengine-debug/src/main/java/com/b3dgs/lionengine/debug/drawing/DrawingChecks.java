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
package com.b3dgs.lionengine.debug.drawing;

import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The checks of the arguments shared by the drawings of the package.
 */
final class DrawingChecks
{
    /**
     * Checks that an argument is not {@code null}.
     *
     * @param argument The argument.
     * @param name The name of the argument, for the message.
     * @throws IllegalArgumentException If the argument is {@code null}.
     */
    static void checkNotNull(Object argument, String name)
    {
        if (argument == null)
        {
            throw new IllegalArgumentException(name + " must not be null");
        }
    }

    /**
     * Checks the arguments of {@link WorldDrawing#draw(CommandBuffer, ViewTransform, int, int, double)}.
     *
     * @param commands The command buffer of the frame.
     * @param view The view of the camera.
     * @param frameWidth The width of the frame, in pixels.
     * @param frameHeight The height of the frame, in pixels.
     * @param alpha The interpolation factor.
     * @throws IllegalArgumentException If an argument is {@code null}, a size is not positive or {@code alpha} is
     *             outside [0, 1].
     */
    static void checkDraw(CommandBuffer commands, ViewTransform view, int frameWidth, int frameHeight, double alpha)
    {
        checkNotNull(commands, "Commands");
        checkNotNull(view, "View");
        if (frameWidth <= 0 || frameHeight <= 0)
        {
            throw new IllegalArgumentException("Frame size not positive: " + frameWidth + " x " + frameHeight);
        }
        if (!(alpha >= 0.0 && alpha <= 1.0))
        {
            throw new IllegalArgumentException("Alpha outside [0, 1]: " + alpha);
        }
    }

    /**
     * Private constructor.
     */
    private DrawingChecks()
    {
        throw new UnsupportedOperationException();
    }
}
