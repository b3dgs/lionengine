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
package com.b3dgs.lionengine.showcase;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Adds filled bars to the render commands, from a white image that may be packed with the other images of the game. The
 * method returns the command buffer, to set the tint, the layer and the other properties of what it added. Shared by
 * the games of the showcase; allocates nothing.
 *
 * @since 11.0.0
 */
public final class Draw
{
    /**
     * Adds a filled rectangle: a white image stretched to its size, to be tinted.
     *
     * @param commands The render commands of the frame.
     * @param white The white image.
     * @param x The left edge, in pixels.
     * @param y The top edge, in pixels.
     * @param width The width, in pixels.
     * @param height The height, in pixels.
     * @return The render commands, on the rectangle added.
     */
    public static CommandBuffer bar(CommandBuffer commands, Image white, double x, double y, double width,
                                    double height)
    {
        return white.draw(commands)
                    .position((float) x, (float) y)
                    .scale((float) (width / white.getWidth()), (float) (height / white.getHeight()));
    }

    /**
     * Not to be created.
     */
    private Draw()
    {
        throw new UnsupportedOperationException();
    }
}
