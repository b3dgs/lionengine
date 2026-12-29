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
package com.b3dgs.lionengine.showcase.ridge.app.hud;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.Draw;

/**
 * The pictures of the display and how they are cut: the cells of the icons, the gauges filled in part, the banner and
 * the panel stretched to their size.
 */
final class HudPictures implements AutoCloseable
{
    /** Icon: the slot of a crop. */
    static final int SLOT = 0;
    /** Icon: the slot of the crop chosen. */
    static final int SLOT_CHOSEN = SLOT + 1;
    /** Icon: the case of the clock. */
    static final int CLOCK = SLOT_CHOSEN + 1;
    /** Icon: the pennant of the first crew, before the one of the second. */
    static final int PENNANT = CLOCK + 1;
    /** Icon: the wheel, for the fuel. */
    static final int WHEEL = 6;
    /** Icon: a crop without end. */
    static final int ENDLESS = WHEEL + 1;
    /** Icon: the way of the wind, to the right. */
    static final int ARROW = ENDLESS + 1;
    /** Gauge: the wind. */
    static final int GAUGE_WIND = 0;
    /** Gauge: the power. */
    static final int GAUGE_POWER = GAUGE_WIND + 2;
    /** Gauge: the fuel. */
    static final int GAUGE_FUEL = GAUGE_POWER + 2;

    /** Border of the panel, in pixels. */
    private static final int BORDER = 8;
    /** Side of a cell of the banner, in pixels. */
    private static final int CELL = 16;
    /** Cells of a row of the banner. */
    private static final int COLUMNS = 3;

    /** The sheets. */
    private final SheetGroup sheets;
    /** The icons. */
    private final SpriteSheet icons;
    /** The gauges. */
    private final SpriteSheet gauges;
    /** The crops. */
    private final SpriteSheet crops;
    /** The banner. */
    private final SpriteSheet banner;
    /** The panel. */
    private final Image panel;
    /** The white image. */
    private final Image white;

    /**
     * Loads the pictures.
     *
     * @param resources The resources of the game.
     * @param cache The cache of the images.
     */
    HudPictures(Resources resources, ImageCache cache)
    {
        super();

        sheets = new SheetGroup(cache);
        final SheetLoader loader = new SheetLoader(resources);
        icons = load(loader, "hud");
        gauges = load(loader, "gauges");
        crops = load(loader, "crops");
        banner = load(loader, "banner");
        panel = cache.load(new ResourceKey("images/panel.png"));
        white = cache.load(new ResourceKey("images/white.png"));
    }

    /**
     * Loads a sheet.
     *
     * @param loader The loader.
     * @param name The name of its file.
     * @return The sheet.
     */
    private SpriteSheet load(SheetLoader loader, String name)
    {
        return loader.load(sheets, new ResourceKey("sheets/" + name + ".json"));
    }

    /**
     * Returns the pictures of the display.
     *
     * @return The sheet.
     */
    SpriteSheet getIcons()
    {
        return icons;
    }

    /**
     * Draws an icon.
     *
     * @param commands The render commands.
     * @param icon The icon.
     * @param x The left edge of its cell, in pixels.
     * @param y The top of its cell, in pixels.
     * @return The commands, to set the icon further.
     */
    CommandBuffer drawIcon(CommandBuffer commands, int icon, int x, int y)
    {
        return icons.draw(commands, icon).position((float) x, (float) y);
    }

    /**
     * Draws a crop.
     *
     * @param commands The render commands.
     * @param crop The rank of the crop.
     * @param x The left edge of its cell, in pixels.
     * @param y The top of its cell, in pixels.
     * @return The commands, to set the crop further.
     */
    CommandBuffer drawCrop(CommandBuffer commands, int crop, int x, int y)
    {
        return crops.draw(commands, crop).position((float) x, (float) y);
    }

    /**
     * Draws the frame of a gauge.
     *
     * @param commands The render commands.
     * @param gauge The gauge.
     * @param x The left edge of its cell, in pixels.
     * @param y The top of its cell, in pixels.
     * @param layer The layer.
     */
    void drawGauge(CommandBuffer commands, int gauge, int x, int y, int layer)
    {
        gauges.draw(commands, gauge).position((float) x, (float) y).layer(layer);
    }

    /**
     * Draws a part of the fill of a gauge, over its frame.
     *
     * @param commands The render commands.
     * @param gauge The gauge.
     * @param x The left edge of its cell, in pixels.
     * @param y The top of its cell, in pixels.
     * @param from The first column of the part, in pixels of the cell.
     * @param width The width of the part, in pixels; nothing is drawn when not positive.
     * @param layer The layer.
     */
    void drawFill(CommandBuffer commands, int gauge, int x, int y, int from, int width, int layer)
    {
        if (width > 0)
        {
            final int cell = gauge + 1;
            final int left = x + from;
            gauges.getImage()
                  .draw(commands, gauges.getCellX(cell) + from, gauges.getCellY(cell), width, gauges.getCellHeight())
                  .position((float) left, (float) y)
                  .layer(layer);
        }
    }

    /**
     * Draws a banner, its middle repeated.
     *
     * @param commands The render commands.
     * @param style The row of its colors.
     * @param x The left edge, in pixels.
     * @param y The top, in pixels.
     * @param parts The number of cells it is wide, at least {@code 2}.
     * @param opacity The opacity.
     * @param layer The layer.
     */
    void drawBanner(CommandBuffer commands, int style, int x, int y, int parts, float opacity, int layer)
    {
        for (int part = 0; part < parts; part++)
        {
            final int column;
            if (part == 0)
            {
                column = 0;
            }
            else
            {
                column = part == parts - 1 ? 2 : 1;
            }
            final int left = x + part * CELL;
            banner.draw(commands, style * COLUMNS + column)
                  .position((float) left, (float) y)
                  .alpha(opacity)
                  .layer(layer);
        }
    }

    /**
     * Draws the panel at a size, its corners whole and its sides stretched.
     *
     * @param commands The render commands.
     * @param x The left edge, in pixels.
     * @param y The top, in pixels.
     * @param width The width, in pixels.
     * @param height The height, in pixels.
     * @param layer The layer.
     */
    void drawPanel(CommandBuffer commands, int x, int y, int width, int height, int layer)
    {
        final int middle = panel.getWidth() - 2 * BORDER;
        for (int row = 0; row < COLUMNS; row++)
        {
            final int partY = getPlace(row, panel.getHeight());
            final float scaleY = row == 1 ? (float) ((height - 2.0 * BORDER) / middle) : 1.0F;
            for (int column = 0; column < COLUMNS; column++)
            {
                final float scaleX = column == 1 ? (float) ((width - 2.0 * BORDER) / middle) : 1.0F;
                final int left = x + getPlace(column, width);
                final int top = y + getPlace(row, height);
                panel.draw(commands, getPlace(column, panel.getWidth()), partY, BORDER, BORDER)
                     .position((float) left, (float) top)
                     .scale(scaleX, scaleY)
                     .layer(layer);
            }
        }
    }

    /**
     * Returns where a third of a stretched picture starts.
     *
     * @param rank {@code 0} for the first border, {@code 1} for the middle, {@code 2} for the last border.
     * @param size The size of the picture, in pixels.
     * @return The place, in pixels.
     */
    private static int getPlace(int rank, int size)
    {
        return rank == 2 ? size - BORDER : rank * BORDER;
    }

    /**
     * Fills a rectangle.
     *
     * @param commands The render commands.
     * @param x The left edge, in pixels.
     * @param y The top, in pixels.
     * @param width The width, in pixels.
     * @param height The height, in pixels.
     * @return The commands, to set the color and the layer.
     */
    CommandBuffer fill(CommandBuffer commands, double x, double y, double width, double height)
    {
        return Draw.bar(commands, white, x, y, width, height);
    }

    @Override
    public void close()
    {
        white.release();
        panel.release();
        sheets.release();
    }
}
