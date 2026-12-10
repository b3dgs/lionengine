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
 * The frame behind the heading and the rows of a menu page: a veil of one color, so that the pale text reads over the
 * background of the game (ADR-0225). It spans the labels and the values with a margin for the marks of a choice, from
 * above the heading to under the last row, and stops above the help line, which a long page reaches.
 *
 * <p>
 * Made once by a menu with its fixed lines, then drawn at each frame from the bottom of the rows shown; nothing is
 * allocated per frame. Presentation only; runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class MenuFrame
{
    /** Margin of the frame above the heading and under the last row, and above the help line, in pixels. */
    public static final int MARGIN = 8;
    /** Margin of the frame left of the labels and right of the values, in pixels: the marks of a choice fit in. */
    public static final int SIDE = 24;

    /** The left edge, in pixels. */
    private final int left;
    /** The top edge, in pixels. */
    private final int top;
    /** The width, in pixels. */
    private final int width;
    /** The lowest bottom edge: above the help line, in pixels. */
    private final int limit;
    /** The color of the veil, packed {@code 0xAARRGGBB}. */
    private final int color;
    /** The opacity of the veil, from {@code 0} to {@code 1}. */
    private final float alpha;
    /** The layer of the veil, over the background and under the rows. */
    private final int layer;

    /**
     * Creates the frame of a menu.
     *
     * @param layout Where the rows are put.
     * @param headingY The top of the heading, in pixels.
     * @param helpY The top of the help line, in pixels.
     * @param color The color of the veil, packed {@code 0xAARRGGBB}.
     * @param alpha The opacity of the veil, from {@code 0} to {@code 1}.
     * @param layer The layer of the veil.
     * @return The frame.
     */
    public static MenuFrame create(MenuLayout layout, int headingY, int helpY, int color, float alpha, int layer)
    {
        return new MenuFrame(layout, headingY, helpY, color, alpha, layer);
    }

    /**
     * Creates the frame of a menu.
     *
     * @param layout Where the rows are put.
     * @param headingY The top of the heading, in pixels.
     * @param helpY The top of the help line, in pixels.
     * @param color The color of the veil, packed {@code 0xAARRGGBB}.
     * @param alpha The opacity of the veil, from {@code 0} to {@code 1}.
     * @param layer The layer of the veil.
     */
    private MenuFrame(MenuLayout layout, int headingY, int helpY, int color, float alpha, int layer)
    {
        super();

        left = layout.labelX() - SIDE;
        top = headingY - MARGIN;
        width = layout.valueX() + SIDE - left;
        limit = helpY - MARGIN;
        this.color = color;
        this.alpha = alpha;
        this.layer = layer;
    }

    /**
     * Returns the left edge.
     *
     * @return The left edge, in pixels.
     */
    public int getLeft()
    {
        return left;
    }

    /**
     * Returns the top edge.
     *
     * @return The top edge, in pixels.
     */
    public int getTop()
    {
        return top;
    }

    /**
     * Returns the right edge.
     *
     * @return The right edge, in pixels.
     */
    public int getRight()
    {
        return left + width;
    }

    /**
     * Returns the bottom edge for rows.
     *
     * @param rowsBottom The bottom of the last row shown, in pixels.
     * @return The bottom edge, in pixels: a margin under the rows, and above the help line.
     */
    public int getBottom(int rowsBottom)
    {
        return Math.min(rowsBottom + MARGIN, limit);
    }

    /**
     * Draws the frame.
     *
     * @param commands The commands of the frame.
     * @param white The white image, tinted.
     * @param rowsBottom The bottom of the last row shown, in pixels.
     */
    public void draw(CommandBuffer commands, Image white, int rowsBottom)
    {
        fill(commands.add(white.getTexture(),
                          white.getTextureX(),
                          white.getTextureY(),
                          white.getWidth(),
                          white.getHeight()),
             white.getWidth(),
             white.getHeight(),
             rowsBottom);
    }

    /**
     * Draws the frame with the first cell of a sheet of white pixels.
     *
     * @param commands The commands of the frame.
     * @param white The sheet of the white cell, tinted.
     * @param rowsBottom The bottom of the last row shown, in pixels.
     */
    public void draw(CommandBuffer commands, SpriteSheet white, int rowsBottom)
    {
        fill(commands.add(white.getImage().getTexture(),
                          white.getCellX(0),
                          white.getCellY(0),
                          white.getCellWidth(),
                          white.getCellHeight()),
             white.getCellWidth(),
             white.getCellHeight(),
             rowsBottom);
    }

    /**
     * Places, scales and tints the command of the frame.
     *
     * @param command The buffer, a command just added with the region of the white pixels.
     * @param regionWidth The width of the region, in pixels.
     * @param regionHeight The height of the region, in pixels.
     * @param rowsBottom The bottom of the last row shown, in pixels.
     */
    private void fill(CommandBuffer command, int regionWidth, int regionHeight, int rowsBottom)
    {
        command.position((float) left, (float) top)
               .scale((float) ((double) width / regionWidth),
                      (float) ((double) (getBottom(rowsBottom) - top) / regionHeight))
               .tint(color)
               .alpha(alpha)
               .layer(layer);
    }
}
