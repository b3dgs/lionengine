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

import java.util.Collections;
import java.util.List;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.inventory.DescriptionLine;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemDescriber;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The tooltip of the screen: the description lines of one item, kept until the item or its content changes, and their
 * drawing on a plain background beside a position, inside the frame (REQ-INV-014, ADR-0171 decision 8, ADR-0179).
 *
 * <p>
 * The content of an item is its count and the value of each attribute of its definition: the lines are described
 * again when one of them changes, or when another describer is given; checking it allocates nothing. The box is the
 * widest line and the lines one per row, with the padding of the style around them; its left edge is {@link #GAP}
 * pixels right of the position and its top edge on the position, moved to the left of the position when it would
 * cross the right edge of the frame, then moved inside the frame. Drawing allocates nothing.
 * </p>
 */
final class Tooltip
{
    /** Horizontal gap between the position and the box, in pixels. */
    static final int GAP = 4;

    /** Opaque bits of a color. */
    private static final int OPAQUE = 0xFF000000;
    /** Shift of the alpha of a packed color. */
    private static final int ALPHA_SHIFT = 24;
    /** Largest alpha of a packed color. */
    private static final double ALPHA_MAX = 255.0;
    /** No attribute values. */
    private static final double[] NO_NUMBERS = new double[0];
    /** No attribute texts. */
    private static final String[] NO_TEXTS = new String[0];

    /**
     * Returns the left edge of the box.
     *
     * @param x The horizontal position, in pixels of the frame.
     * @param width The width of the box.
     * @param frame The width of the frame.
     * @return The left edge: right of the position, else left of it, inside the frame, {@code 0} for a box wider than
     *         the frame.
     */
    static int left(int x, int width, int frame)
    {
        int left = x + GAP;
        if (left + width > frame)
        {
            left = x - GAP - width;
        }
        return Math.clamp(left, 0, Math.max(0, frame - width));
    }

    /**
     * Returns the top edge of the box.
     *
     * @param y The vertical position, in pixels of the frame.
     * @param height The height of the box.
     * @param frame The height of the frame.
     * @return The top edge: on the position, moved up to stay inside the frame, {@code 0} for a box taller than the
     *         frame.
     */
    static int top(int y, int height, int frame)
    {
        return Math.clamp(y, 0, Math.max(0, frame - height));
    }

    /** The lines of the item, empty without item. */
    private List<DescriptionLine> lines = Collections.emptyList();
    /** The item described, {@code null} for none. */
    private Item item;
    /** The panel of the item, whose white pixel draws the background. */
    private InventoryPanel panel;
    /** The describer that gave the lines. */
    private ItemDescriber describer;
    /** The count of the item when it was described. */
    private int count;
    /** The number of each attribute of the definition when the item was described. */
    private double[] numbers = NO_NUMBERS;
    /** The text of each attribute when the item was described, {@code null} for a number. */
    private String[] texts = NO_TEXTS;
    /** The style of the text. */
    private final TextStyle textStyle = new TextStyle();
    /** The horizontal position, in pixels of the frame. */
    private double x;
    /** The vertical position, in pixels of the frame. */
    private double y;

    /**
     * Creates a tooltip showing nothing.
     */
    Tooltip()
    {
        super();
    }

    /**
     * Shows the description of an item beside a position, describing it only if it is another item, its content
     * changed, or the describer is another one.
     *
     * @param panel The panel of the item.
     * @param shown The item.
     * @param itemDescriber The describer.
     * @param px The horizontal position, in pixels of the frame.
     * @param py The vertical position, in pixels of the frame.
     * @throws IllegalArgumentException If the describer cannot describe the item; nothing is shown then.
     */
    void show(InventoryPanel panel, Item shown, ItemDescriber itemDescriber, double px, double py)
    {
        if (shown != item || itemDescriber != describer || hasChanged(shown))
        {
            describe(shown, itemDescriber);
        }
        this.panel = panel;
        x = px;
        y = py;
    }

    /**
     * Shows nothing.
     */
    void hide()
    {
        item = null;
        panel = null;
        describer = null;
        lines = Collections.emptyList();
    }

    /**
     * Returns the item shown.
     *
     * @return The item, {@code null} for none.
     */
    Item getItem()
    {
        return item;
    }

    /**
     * Returns the panel of the item shown.
     *
     * @return The panel, {@code null} without item.
     */
    InventoryPanel getPanel()
    {
        return panel;
    }

    /**
     * Returns the horizontal position.
     *
     * @return The position given with the item, in pixels of the frame.
     */
    double getX()
    {
        return x;
    }

    /**
     * Returns the vertical position.
     *
     * @return The position given with the item, in pixels of the frame.
     */
    double getY()
    {
        return y;
    }

    /**
     * Adds the background and the lines, if an item with at least one line is shown.
     *
     * @param commands The command buffer.
     * @param style The style: font, scale, background color and padding.
     * @param width The width of the frame.
     * @param height The height of the frame.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, UiStyle style, int width, int height, int layer)
    {
        final int size = lines.size();
        if (size > 0)
        {
            final BitmapFont font = style.getFont();
            final int scale = style.getScale();
            final int padding = style.getTooltipPadding();
            final int lineHeight = font.getLineHeight() * scale;
            int textWidth = 0;
            for (int i = 0; i < size; i++)
            {
                textWidth = Math.max(textWidth, font.getWidth(lines.get(i).text(), scale));
            }
            final int boxWidth = textWidth + 2 * padding;
            final int boxHeight = size * lineHeight + 2 * padding;
            final int left = left((int) Math.floor(x), boxWidth, width);
            final int top = top((int) Math.floor(y), boxHeight, height);
            final int color = style.getTooltipBackground();
            final double alpha = (color >>> ALPHA_SHIFT) / ALPHA_MAX;
            commands.add(panel.getWhiteTexture(), 0, 0, 1, 1)
                    .position((float) left, (float) top)
                    .scale((float) boxWidth, (float) boxHeight)
                    .tint(color | OPAQUE)
                    .alpha((float) alpha)
                    .layer(layer);
            textStyle.scale(scale).layer(layer);
            final int textLeft = left + padding;
            for (int i = 0; i < size; i++)
            {
                final DescriptionLine line = lines.get(i);
                final int lineTop = top + padding + i * lineHeight;
                font.draw(commands, line.text(), textLeft, lineTop, textStyle.tint(line.color()));
            }
        }
    }

    /**
     * Tells whether the content of the item shown changed since it was described.
     *
     * @param shown The item, the one shown.
     * @return {@code true} if its count or the value of one of its attributes changed.
     */
    private boolean hasChanged(Item shown)
    {
        boolean changed = shown.getCount() != count;
        final List<String> attributes = shown.getDefinition().getAttributeIds();
        final int size = attributes.size();
        for (int i = 0; i < size && !changed; i++)
        {
            changed = hasChanged(shown, attributes.get(i), i);
        }
        return changed;
    }

    /**
     * Tells whether the value of an attribute changed since the item was described.
     *
     * @param shown The item.
     * @param attribute The attribute id.
     * @param index The index of the attribute in its definition.
     * @return {@code true} if its value or its kind changed.
     */
    private boolean hasChanged(Item shown, String attribute, int index)
    {
        final boolean changed;
        if (shown.isNumber(attribute))
        {
            changed = texts[index] != null || Double.compare(numbers[index], shown.getNumber(attribute)) != 0;
        }
        else
        {
            changed = !shown.getText(attribute).equals(texts[index]);
        }
        return changed;
    }

    /**
     * Describes an item and keeps its content.
     *
     * @param shown The item.
     * @param itemDescriber The describer.
     * @throws IllegalArgumentException If the describer cannot describe the item; nothing is shown then.
     */
    private void describe(Item shown, ItemDescriber itemDescriber)
    {
        hide();
        final List<DescriptionLine> described = itemDescriber.describe(shown);
        if (described == null)
        {
            throw new IllegalArgumentException("Describer returned no lines for item "
                                               + shown.getDefinition().getId());
        }
        final List<String> attributes = shown.getDefinition().getAttributeIds();
        final int size = attributes.size();
        if (numbers.length < size)
        {
            numbers = new double[size];
            texts = new String[size];
        }
        for (int i = 0; i < size; i++)
        {
            final String attribute = attributes.get(i);
            if (shown.isNumber(attribute))
            {
                numbers[i] = shown.getNumber(attribute);
                texts[i] = null;
            }
            else
            {
                texts[i] = shown.getText(attribute);
            }
        }
        count = shown.getCount();
        lines = described;
        item = shown;
        describer = itemDescriber;
    }
}
