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
package com.b3dgs.lionengine.inventory.ui;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.inventory.ItemDefinition;
import com.b3dgs.lionengine.inventory.ItemIcon;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The drawing of the icon of an item, its source rectangle or its whole image, shared by the panels and the item held
 * (REQ-INV-012, ADR-0177, ADR-0477).
 */
final class IconDrawing
{
    /**
     * Returns the width of the source rectangle of an icon.
     *
     * @param definition The definition of the item.
     * @param image The icon image.
     * @return The width, in pixels.
     */
    static int sourceWidth(ItemDefinition definition, Image image)
    {
        final int width;
        if (definition.getIcon().hasArea())
        {
            width = definition.getIcon().width();
        }
        else
        {
            width = image.getWidth();
        }
        return width;
    }

    /**
     * Returns the height of the source rectangle of an icon.
     *
     * @param definition The definition of the item.
     * @param image The icon image.
     * @return The height, in pixels.
     */
    static int sourceHeight(ItemDefinition definition, Image image)
    {
        final int height;
        if (definition.getIcon().hasArea())
        {
            height = definition.getIcon().height();
        }
        else
        {
            height = image.getHeight();
        }
        return height;
    }

    /**
     * Adds the command of an icon with its source rectangle, to be completed by the caller.
     *
     * @param commands The command buffer.
     * @param definition The definition of the item.
     * @param image The icon image.
     * @return The command buffer, its last entry the icon.
     */
    static CommandBuffer addIcon(CommandBuffer commands, ItemDefinition definition, Image image)
    {
        final ItemIcon icon = definition.getIcon();
        final CommandBuffer entry;
        if (icon.hasArea())
        {
            entry = image.draw(commands, icon.x(), icon.y(), icon.width(), icon.height());
        }
        else
        {
            entry = image.draw(commands);
        }
        return entry;
    }

    /**
     * Private constructor.
     */
    private IconDrawing()
    {
        throw new UnsupportedOperationException();
    }
}
