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
package com.b3dgs.lionengine.showcase.ridge.app.stage;

import java.util.List;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.showcase.Draw;
import com.b3dgs.lionengine.showcase.ridge.Cart;
import com.b3dgs.lionengine.showcase.ridge.Flying;
import com.b3dgs.lionengine.showcase.ridge.Landscape;
import com.b3dgs.lionengine.showcase.ridge.Match;
import com.b3dgs.lionengine.showcase.ridge.RidgeData;
import com.b3dgs.lionengine.showcase.ridge.Tuning;
import com.b3dgs.lionengine.tilemap.TileMapOverview;

/**
 * The whole ridge in the top left corner of the frame, under the health of the first crew, where the sky is when the
 * camera shows the whole ridge: a pixel for a tile, its ground as it is dug, its water, a dot for each
 * living cart in the color of its crew, one for each crate and each shot, and the edges of what the camera shows.
 */
final class Minimap
{
    /** Horizontal place of the map, in pixels. */
    static final int X = 8;
    /** Vertical place of the map, in pixels. */
    static final int Y = 30;
    /** Colors of the crews. */
    static final int[] CREWS =
    {
        0xFFFF7A48, 0xFFA8B0FF
    };

    /** Border of the frame, in pixels. */
    private static final int BORDER = 6;
    /** Part of the border that covers the map, in pixels. */
    private static final int COVER = 1;
    /** Parts of the frame in a direction. */
    private static final int PARTS = 3;
    /** Time between two updates of the picture, in seconds. */
    private static final double PERIOD = 0.1;
    /** Color of the sky. */
    private static final int SKY = 0xFF2A2440;
    /** Opacity of the sky. */
    private static final float SKY_ALPHA = 0.62F;
    /** Color of the water. */
    private static final int WATER = 0xFF5AA0F0;
    /** Opacity of the water. */
    private static final float WATER_ALPHA = 0.5F;
    /** Color of the edges of the view, and of the shots. */
    private static final int LIGHT = 0xFFFFF6E0;
    /** Opacity of the edges of the view. */
    private static final float VIEW_ALPHA = 0.7F;
    /** Color of a crate. */
    private static final int CRATE = 0xFFFFD060;
    /** Color around a cart. */
    private static final int DARK = 0xFF2E1A28;
    /** Side of a cart, in pixels. */
    private static final int CART = 3;

    /**
     * Tells whether a place of the frame is on the map.
     *
     * @param x The horizontal place, in pixels.
     * @param y The vertical place, in pixels.
     * @return {@code true} on it or on its frame.
     */
    static boolean isOn(double x, double y)
    {
        return x >= X - BORDER && x < X + Tuning.COLUMNS + BORDER && y >= Y - BORDER && y < Y + Tuning.ROWS + BORDER;
    }

    /** The ground of each landscape. */
    private final TileMapOverview[] grounds = new TileMapOverview[Landscape.COUNT];
    /** The frame. */
    private final Image frame;
    /** A white pixel. */
    private final Image white;
    /** The landscape shown. */
    private int land;
    /** Time since the last update of the picture, in seconds. */
    private double time;

    /**
     * Prepares the map of every landscape.
     *
     * @param data The data of the rules, which own the maps.
     * @param textures The texture store of the render backend.
     * @param frame The frame.
     * @param white A white pixel.
     */
    Minimap(RidgeData data, TextureStore textures, Image frame, Image white)
    {
        super();

        this.frame = frame;
        this.white = white;
        for (final Landscape landscape : Landscape.values())
        {
            grounds[landscape.ordinal()] = TileMapOverview.create(List.of(data.getMap(landscape)), textures);
        }
    }

    /**
     * Shows a match that starts.
     *
     * @param landscape The landscape.
     */
    void start(Landscape landscape)
    {
        land = landscape.ordinal();
        time = 0.0;
        grounds[land].update();
    }

    /**
     * Follows the ground that is dug.
     *
     * @param stepSeconds The step, in seconds.
     */
    void update(double stepSeconds)
    {
        time += stepSeconds;
        if (time >= PERIOD)
        {
            time = 0.0;
            grounds[land].update();
        }
    }

    /**
     * Draws the map, at the size of the frame.
     *
     * @param commands The render commands.
     * @param lens Where the world is seen.
     * @param match The match.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, Lens lens, Match match, int layer)
    {
        fill(commands, X, Y, Tuning.COLUMNS, Tuning.ROWS, SKY, SKY_ALPHA, layer);
        grounds[land].render(commands, X, Y, 1);
        commands.layer(layer);
        final int water = (int) Math.round(match.getWater() / Tuning.TILE);
        fill(commands, X, (double) Y + Tuning.ROWS - water, Tuning.COLUMNS, water, WATER, WATER_ALPHA, layer);
        renderView(commands, lens, layer);
        for (int i = 0; i < match.getCrateCount(); i++)
        {
            dot(commands, match.getCrate(i).getX(1.0), match.getCrate(i).getY(1.0), 2, CRATE, layer);
        }
        for (int i = 0; i < Tuning.CARTS; i++)
        {
            final Cart cart = match.getCart(i);
            if (cart.isAlive())
            {
                dot(commands, cart.getX(1.0), cart.getY(1.0) + Tuning.CART_HEIGHT / 2.0, CART + 2, DARK, layer);
                dot(commands, cart.getX(1.0), cart.getY(1.0) + Tuning.CART_HEIGHT / 2.0, CART, CREWS[cart.getCrew()],
                    layer);
            }
        }
        for (int i = 0; i < match.getFlyingCount(); i++)
        {
            final Flying flying = match.getFlying(i);
            dot(commands, flying.getX(1.0), flying.getY(1.0), 2, LIGHT, layer);
        }
        renderFrame(commands, layer);
    }

    /**
     * Draws the edges of what the camera shows.
     *
     * @param commands The render commands.
     * @param lens Where the world is seen.
     * @param layer The layer.
     */
    private void renderView(CommandBuffer commands, Lens lens, int layer)
    {
        final double left = toMapX(lens.toWorldX(0.0));
        final double right = toMapX(lens.toWorldX(StageCamera.WIDTH)) - 1.0;
        final double top = toMapY(lens.toWorldY(0.0));
        final double bottom = toMapY(lens.toWorldY(StageCamera.HEIGHT)) - 1.0;
        final double width = right - left + 1.0;
        final double height = bottom - top - 1.0;
        fill(commands, left, top, width, 1.0, LIGHT, VIEW_ALPHA, layer);
        fill(commands, left, bottom, width, 1.0, LIGHT, VIEW_ALPHA, layer);
        fill(commands, left, top + 1.0, 1.0, height, LIGHT, VIEW_ALPHA, layer);
        fill(commands, right, top + 1.0, 1.0, height, LIGHT, VIEW_ALPHA, layer);
    }

    /**
     * Draws the frame around the map: its corners as they are, its sides stretched, nothing in its middle.
     *
     * @param commands The render commands.
     * @param layer The layer.
     */
    private void renderFrame(CommandBuffer commands, int layer)
    {
        for (int part = 0; part < PARTS * PARTS; part++)
        {
            final int column = part % PARTS;
            final int row = part / PARTS;
            if (column != 1 || row != 1)
            {
                renderPart(commands, column, row, layer);
            }
        }
    }

    /**
     * Draws a part of the frame.
     *
     * @param commands The render commands.
     * @param column The rank of its column.
     * @param row The rank of its row.
     * @param layer The layer.
     */
    private void renderPart(CommandBuffer commands, int column, int row, int layer)
    {
        final int inner = frame.getWidth() - 2 * BORDER;
        final int width = Tuning.COLUMNS - 2 * COVER;
        final int height = Tuning.ROWS - 2 * COVER;
        final int left = X + COVER + getPlace(column, width);
        final int top = Y + COVER + getPlace(row, height);
        frame.draw(commands, getSource(column), getSource(row), getExtent(column, inner), getExtent(row, inner))
             .position((float) left, (float) top)
             .scale(getStretch(column, width, inner), getStretch(row, height, inner))
             .layer(layer);
    }

    /**
     * Returns the size of a part in the picture of the frame.
     *
     * @param rank The rank of its column or of its row.
     * @param inner The size of the middle part, in pixels.
     * @return The size, in pixels.
     */
    private static int getExtent(int rank, int inner)
    {
        return rank == 1 ? inner : BORDER;
    }

    /**
     * Returns the scale of a part of the frame.
     *
     * @param rank The rank of its column or of its row.
     * @param size The size of the map in this direction, in pixels.
     * @param inner The size of the middle part, in pixels.
     * @return The scale, the middle stretched over the map.
     */
    private static float getStretch(int rank, int size, int inner)
    {
        return rank == 1 ? (float) ((double) size / inner) : 1.0F;
    }

    /**
     * Returns where a part starts in the picture of the frame.
     *
     * @param rank The rank of its column or of its row.
     * @return The place, in pixels.
     */
    private int getSource(int rank)
    {
        return rank == 2 ? frame.getWidth() - BORDER : rank * BORDER;
    }

    /**
     * Returns where a part of the frame is drawn.
     *
     * @param rank The rank of its column or of its row.
     * @param size The size of the map in this direction, in pixels.
     * @return The place from the start of the map, in pixels.
     */
    private static int getPlace(int rank, int size)
    {
        final int place;
        if (rank == 0)
        {
            place = -BORDER;
        }
        else
        {
            place = rank == 1 ? 0 : size;
        }
        return place;
    }

    /**
     * Draws a dot at a place of the world.
     *
     * @param commands The render commands.
     * @param x The horizontal place, in meters.
     * @param y The vertical place, in meters.
     * @param size The side, in pixels.
     * @param color The color.
     * @param layer The layer.
     */
    private void dot(CommandBuffer commands, double x, double y, int size, int color, int layer)
    {
        final double half = Math.floor(size / 2.0);
        fill(commands, toMapX(x) - half, toMapY(y) - half, size, size, color, 1.0F, layer);
    }

    /**
     * Draws a rectangle, kept in the map.
     *
     * @param commands The render commands.
     * @param x The left edge, in pixels.
     * @param y The top edge, in pixels.
     * @param width The width, in pixels.
     * @param height The height, in pixels.
     * @param color The color.
     * @param opacity The opacity.
     * @param layer The layer.
     */
    private void fill(CommandBuffer commands, double x, double y, double width, double height, int color,
                      float opacity, int layer)
    {
        final double left = Math.max(X, x);
        final double top = Math.max(Y, y);
        final double right = Math.min((double) X + Tuning.COLUMNS, x + width);
        final double bottom = Math.min((double) Y + Tuning.ROWS, y + height);
        if (right > left && bottom > top)
        {
            Draw.bar(commands, white, left, top, right - left, bottom - top).tint(color).alpha(opacity).layer(layer);
        }
    }

    /**
     * Returns the horizontal place of a place of the world.
     *
     * @param x The place in the world, in meters.
     * @return The place in the frame, in whole pixels.
     */
    private static double toMapX(double x)
    {
        return X + Math.floor(x / Tuning.TILE);
    }

    /**
     * Returns the vertical place of a place of the world.
     *
     * @param y The place in the world, in meters.
     * @return The place in the frame, in whole pixels.
     */
    private static double toMapY(double y)
    {
        return Y + Math.floor(Tuning.ROWS - y / Tuning.TILE);
    }

    /**
     * Returns the texture of the ground shown, for the tests.
     *
     * @return The texture.
     */
    int getTexture()
    {
        return grounds[land].getTexture();
    }

    /**
     * Releases the pictures of the maps, before the maps.
     */
    void close()
    {
        for (final TileMapOverview ground : grounds)
        {
            ground.close();
        }
    }
}
