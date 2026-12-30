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

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ImageDecodingException;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemDefinition;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.ui.TooltipBox;
import com.b3dgs.lionengine.ui.UiTheme;

/**
 * What an {@link InventoryUi} draws above its panels: the highlight of the aimed rectangle, the item held with its
 * count and the tooltip, with the shapes and the tooltip box they need (REQ-INV-012, REQ-INV-013, REQ-INV-014, ADR-0171
 * decisions 7 and 8, ADR-0477). Drawing allocates nothing.
 */
final class InventoryCanvas implements AutoCloseable
{
    /** Capacity of the text of a count: the digits of the largest {@code int}. */
    private static final int COUNT_CAPACITY = 10;

    /** The style. */
    private final InventoryStyle style;
    /** The shapes of the highlight and of the tooltip, closed at the close. */
    private final Shapes shapes;
    /** The box of the tooltip, closed at the close. */
    private final TooltipBox box;
    /** The text of a count, reused. */
    private final StringBuilder count = new StringBuilder(COUNT_CAPACITY);
    /** The style of a count: right-aligned, in the colors of the glyphs. */
    private final TextStyle countStyle = new TextStyle().align(TextAlign.RIGHT);

    /**
     * Creates the shapes and acquires the tooltip image of the theme.
     *
     * @param style The style.
     * @param cache The image cache of the game.
     * @param textures The texture store of the render backend.
     * @throws IllegalArgumentException If the borders of the tooltip image leave no center pixel.
     * @throws ResourceException If the tooltip image is missing or cannot be read.
     * @throws ImageDecodingException If the tooltip image cannot be decoded.
     * @throws IllegalStateException If the tooltip image would exceed the limit of the cache, or if called on another
     *             thread than the owner of the cache. On any of these failures, the shapes are closed.
     */
    InventoryCanvas(InventoryStyle style, ImageCache cache, TextureStore textures)
    {
        super();

        this.style = style;
        shapes = new Shapes(textures);
        try
        {
            box = new TooltipBox(style.getTheme(), cache, shapes);
        }
        catch (final IllegalArgumentException
                     | IllegalStateException
                     | ResourceException
                     | ImageDecodingException exception)
        {
            shapes.close();
            throw exception;
        }
    }

    /**
     * Adds the highlight of the aimed rectangle, over a visible panel.
     *
     * @param commands The command buffer.
     * @param target What lies under the pointer.
     * @param layer The layer.
     */
    void drawHighlight(CommandBuffer commands, PointerTarget target, int layer)
    {
        if (target.isAimed() && target.getPanel().isVisible())
        {
            final int color;
            if (target.getAction() == PointerTarget.REFUSE)
            {
                color = style.getRefuseColor();
            }
            else
            {
                color = style.getAcceptColor();
            }
            shapes.layer(layer)
                  .color(color)
                  .fillRectangle(commands,
                                 (float) target.getLeft(),
                                 (float) target.getTop(),
                                 (float) target.getWidth(),
                                 (float) target.getHeight());
        }
    }

    /**
     * Adds the held item at the size of its icon centered on the pointer, and the count of a stack of more than one.
     *
     * @param commands The command buffer.
     * @param item The item held.
     * @param icon The icon image.
     * @param x The horizontal position of the pointer, in pixels of the frame.
     * @param y The vertical position of the pointer, in pixels of the frame.
     * @param layer The layer.
     */
    void drawHeld(CommandBuffer commands, Item item, Image icon, double x, double y, int layer)
    {
        final ItemDefinition definition = item.getDefinition();
        final int width = IconDrawing.sourceWidth(definition, icon);
        final int height = IconDrawing.sourceHeight(definition, icon);
        final int left = (int) Math.floor(x) - Math.floorDiv(width, 2);
        final int top = (int) Math.floor(y) - Math.floorDiv(height, 2);
        IconDrawing.addIcon(commands, definition, icon).position((float) left, (float) top).layer(layer);
        if (item.getCount() > 1)
        {
            final UiTheme theme = style.getTheme();
            final BitmapFont font = theme.getFont();
            countStyle.scale(theme.getScale()).layer(layer);
            count.setLength(0);
            count.append(item.getCount());
            final int right = left + width;
            final int countTop = top + height - font.getLineHeight() * theme.getScale();
            font.draw(commands, count, right, countTop, countStyle);
        }
    }

    /**
     * Chooses the side of the pointer the tooltip opens on, and the one its lines are aligned to.
     *
     * @param mirrored {@code true} for a mirrored screen.
     */
    void setMirrored(boolean mirrored)
    {
        box.setMirrored(mirrored);
    }

    /**
     * Adds the box and the lines of the tooltip, if it shows an item with at least one line.
     *
     * @param commands The command buffer.
     * @param tooltip The tooltip.
     * @param width The width of the frame.
     * @param height The height of the frame.
     * @param layer The layer of the box and of the lines.
     */
    void drawTooltip(CommandBuffer commands, Tooltip tooltip, int width, int height, int layer)
    {
        tooltip.render(commands, box, width, height, layer);
    }

    /**
     * Closes the shapes, releasing their texture, and releases the tooltip image.
     */
    @Override
    public void close()
    {
        shapes.close();
        box.close();
    }
}
