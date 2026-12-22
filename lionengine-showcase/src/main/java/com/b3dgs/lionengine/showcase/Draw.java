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
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Adds whole images, cells of a sheet and filled bars to the render commands, read at their place in their texture
 * (packed or not). Each method returns the command buffer, to set the position, the layer and the other properties of
 * what it added. Shared by the games of the showcase; allocates nothing.
 *
 * @since 11.0.0
 */
public final class Draw
{
    /**
     * Adds an image, whole.
     *
     * @param commands The render commands of the frame.
     * @param image The image.
     * @return The render commands, on the image added.
     */
    public static CommandBuffer image(CommandBuffer commands, Image image)
    {
        return commands.add(image.getTexture(),
                            image.getTextureX(),
                            image.getTextureY(),
                            image.getWidth(),
                            image.getHeight());
    }

    /**
     * Adds a cell of a sheet.
     *
     * @param commands The render commands of the frame.
     * @param sheet The sheet.
     * @param cell The cell.
     * @return The render commands, on the cell added.
     */
    public static CommandBuffer cell(CommandBuffer commands, SpriteSheet sheet, int cell)
    {
        return commands.add(sheet.getImage().getTexture(),
                            sheet.getCellX(cell),
                            sheet.getCellY(cell),
                            sheet.getCellWidth(),
                            sheet.getCellHeight());
    }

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
        return image(commands, white).position((float) x, (float) y)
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
