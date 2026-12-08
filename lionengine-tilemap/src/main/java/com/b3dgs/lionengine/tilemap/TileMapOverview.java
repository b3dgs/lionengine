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
package com.b3dgs.lionengine.tilemap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * An overview of the layers of a level: one pixel per cell, kept up to date through the changes of the cells, drawn at
 * a whole scale, a point of it turned into a cell; the minimap of a strategy game (REQ-MAP-017, ADR-0272, ADR-0281).
 *
 * <p>
 * <b>Content.</b> The overview is built over one or more {@link TileMap} of the same size in cells, the layers of a
 * level, the bottom one first ({@link #create(TextureStore, List, List)}). Each map gives one color per tile of its
 * tileset, packed {@code 0xAARRGGBB} with straight alpha: the colors the game gives, or the mean colors of the tiles
 * ({@link #getMeanColors(TileMap)}), each channel the alpha-weighted mean of the texels of the tile in its cell of the
 * sheet, the alpha the mean alpha, computed once when the overview is built. An empty cell is transparent; the
 * orientation and the animation of a cell are not shown: a cell shows the color of the tile placed in it.
 * </p>
 *
 * <p>
 * <b>Composition.</b> The pixel of a cell is the colors of its layers composed from the bottom one with the
 * straight-alpha <i>over</i> operator ({@code a = as + ad (1 - as)}, {@code c = (cs as + cd ad (1 - as)) / a}),
 * computed in {@code double} and rounded once to 8 bits per channel, the nearest value, a half up; a pixel of alpha
 * {@code 0} is {@code 0x00000000}. The image has one pixel per cell, {@link TileMap#getWidth()} by
 * {@link TileMap#getHeight()}, its top row the top row of the map: the cell {@code (tx, ty)} is the pixel
 * {@code (tx, height - 1 - ty)} of the image, Y down.
 * </p>
 *
 * <p>
 * <b>Changes.</b> Every change of a cell of one of its maps ({@link TileMap#set(int, int, int)}, the auto-tiling, a
 * destruction, a change of the orientation alone included) marks the cell, through an internal hook of the map beside
 * the one of its chunks; the {@link TileChangedListener} of the map stays the game's. {@link #update()}, called by the
 * game when it wants (a strategy game four times a second), composes the marked cells again, and when a pixel
 * changed gives the frontend a new texture: two pixel arrays used in turn, the new texture created from one, then the
 * previous texture, created from the other, released ({@link TextureStore#create(int, int, int[])} shares its array
 * read-only until the release, ADR-0047; a texture is not updated in place, ADR-0245). Nothing is done when no pixel
 * changed. A map has at most one overview.
 * </p>
 *
 * <p>
 * <b>Drawing.</b> {@link #render(CommandBuffer, int, int, int)} adds one entry drawing the whole image at a position of
 * the viewport and a whole scale of at least {@code 1}. {@link #getCellX(int, int, int)} and
 * {@link #getCellY(int, int, int)} turn a point of the viewport into the cell under it, for an overview drawn there.
 * </p>
 *
 * <p>
 * <b>Cost.</b> Composed whole once by {@link #create(TextureStore, List, List)}, which creates the first texture; then
 * only the marked cells, so the cost of an update grows with the cells changed since the previous one. No allocation
 * in {@link #update()}, {@link #render(CommandBuffer, int, int, int)} and the point calls. Memory: 13 bytes per cell
 * (the two pixel arrays, the list of marked cells and their flags) beside the texture of the frontend.
 * </p>
 *
 * <p>
 * <b>Lifecycle.</b> Built, updated, drawn and closed on the runtime thread, with its maps and the texture store
 * (ADR-0018). {@link #close()} releases its texture and unhooks it from its maps, which may then get another overview.
 * Closing a map does not close the overview: its next {@link #update()} or
 * {@link #render(CommandBuffer, int, int, int)} throws an {@link IllegalStateException}, and the game closes it. A
 * closed overview refuses every call but {@link #close()} and {@link #isClosed()}.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileMapOverview
{
    /** Shift of the alpha component in a pixel. */
    private static final int ALPHA_SHIFT = 24;
    /** Shift of the red component in a pixel. */
    private static final int RED_SHIFT = 16;
    /** Shift of the green component in a pixel. */
    private static final int GREEN_SHIFT = 8;
    /** Largest value of a component. */
    private static final int COMPONENT = 0xFF;
    /** Largest value of a component, as a {@code double}. */
    private static final double MAX = 255.0;
    /** Half, added before a truncation to round to the nearest value. */
    private static final double HALF = 0.5;
    /** Value of a point outside the overview. */
    private static final int OUTSIDE = -1;
    /** Message of a closed overview. */
    private static final String ERROR_CLOSED = "Tile map overview closed";
    /** Message of a closed map. */
    private static final String ERROR_MAP_CLOSED = "Tile map of the overview closed: ";
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";
    /** Start of a message about a map. */
    private static final String MAP = "Map ";

    /** The texture store of the frontend. */
    private final TextureStore textures;
    /** The maps, the bottom one first. */
    private final TileMap[] maps;
    /** The colors of the tiles, per map. */
    private final int[][] colors;
    /** Width in cells. */
    private final int width;
    /** Height in cells. */
    private final int height;
    /** Whether a cell is marked, by index of the cells of the maps. */
    private final boolean[] marked;
    /** The marked cells, indices of the cells of the maps, in the order of their changes. */
    private final int[] marks;
    /** Number of marked cells. */
    private int markCount;
    /** Pixels of the current texture, shared with the texture store. */
    private int[] current;
    /** Pixels of the previous texture, released: written by the next update. */
    private int[] spare;
    /** The current texture. */
    private int texture;
    /** Whether the overview is closed. */
    private boolean closed;

    /**
     * Creates the overview, composed whole into its first texture, not hooked yet.
     *
     * @param textures The texture store, checked.
     * @param maps The maps, checked.
     * @param colors The colors of the tiles per map, copied and checked.
     */
    private TileMapOverview(TextureStore textures, TileMap[] maps, int[][] colors)
    {
        super();

        this.textures = textures;
        this.maps = maps;
        this.colors = colors;
        width = maps[0].getWidth();
        height = maps[0].getHeight();
        final int cells = width * height;
        marked = new boolean[cells];
        marks = new int[cells];
        current = new int[cells];
        spare = new int[cells];
        for (int index = 0; index < cells; index++)
        {
            current[pixelOf(index)] = compose(index);
        }
        texture = textures.create(width, height, current);
    }

    /**
     * Creates the overview of the layers of a level with the mean colors of their tiles
     * ({@link #getMeanColors(TileMap)}), and hooks it onto its maps: like
     * {@link #create(TextureStore, List, List)}.
     *
     * @param textures The texture store of the render backend that draws the overview (never {@code null}).
     * @param maps The maps, the bottom one first: at least one, open, of the same size in cells, each without an
     *            overview and given once; read, not kept.
     * @return The overview, composed and holding its first texture.
     * @throws IllegalArgumentException If an argument or a map is {@code null}, no map is given, the maps differ in
     *             size, a map is given twice or already has an overview; nothing is built.
     * @throws IllegalStateException If a map is closed, or the image of a tileset is released; nothing is built.
     */
    public static TileMapOverview create(TextureStore textures, List<TileMap> maps)
    {
        checkMaps(maps);
        final List<int[]> means = new ArrayList<>(maps.size());
        for (int i = 0; i < maps.size(); i++)
        {
            means.add(getMeanColors(maps.get(i)));
        }
        return create(textures, maps, means);
    }

    /**
     * Creates the overview of the layers of a level with the colors the game gives, and hooks it onto its maps, so
     * that every later change of their cells marks the cell for the next {@link #update()}. The image is composed
     * whole and its first texture created: the overview can be drawn at once.
     *
     * @param textures The texture store of the render backend that draws the overview (never {@code null}).
     * @param maps The maps, the bottom one first: at least one, open, of the same size in cells, each without an
     *            overview and given once; read, not kept.
     * @param colors The colors of the tiles of each map, in the order of the maps: an array per map, packed
     *            {@code 0xAARRGGBB} with straight alpha, at least as long as its tileset
     *            ({@link Tileset#getTileCount()}; the values beyond it ignored), copied at the call;
     *            {@link #getMeanColors(TileMap)} gives the default ones.
     * @return The overview, composed and holding its first texture.
     * @throws IllegalArgumentException If an argument, a map or an array is {@code null}, no map is given, the numbers
     *             of maps and of arrays differ, the maps differ in size, a map is given twice or already has an
     *             overview, or an array is shorter than its tileset; nothing is built.
     * @throws IllegalStateException If a map is closed; nothing is built.
     */
    public static TileMapOverview create(TextureStore textures, List<TileMap> maps, List<int[]> colors)
    {
        if (textures == null)
        {
            throw new IllegalArgumentException("Texture store is null");
        }
        checkMaps(maps);
        if (colors == null || colors.size() != maps.size())
        {
            throw new IllegalArgumentException("Not one color array per map");
        }
        final TileMap[] layers = new TileMap[maps.size()];
        final int[][] copies = new int[layers.length][];
        for (int i = 0; i < layers.length; i++)
        {
            layers[i] = maps.get(i);
            copies[i] = copyColors(layers[i], colors.get(i), i);
        }
        final TileMapOverview overview = new TileMapOverview(textures, layers, copies);
        overview.hook();
        return overview;
    }

    /**
     * Returns the mean colors of the tiles of a map, the default colors of an overview: for each tile, each channel is
     * the mean of the texels of the tile in its cell of the sheet weighted by their alpha, the alpha the mean alpha,
     * each rounded to the nearest value, a half up; a tile whose texels are all transparent is {@code 0x00000000}. The
     * orientation and the animation of the cells play no part. A game copies them and changes the colors of a few
     * tiles before {@link #create(TextureStore, List, List)}.
     *
     * @param map The map (never {@code null}), open.
     * @return A new array of one color per tile of its tileset ({@link Tileset#getTileCount()}), packed
     *         {@code 0xAARRGGBB} with straight alpha, owned by the caller.
     * @throws IllegalArgumentException If the map is {@code null}.
     * @throws IllegalStateException If the map is closed, or the image of its tileset is released.
     */
    public static int[] getMeanColors(TileMap map)
    {
        if (map == null)
        {
            throw new IllegalArgumentException(MAP + "is null");
        }
        final Tileset tileset = map.getTileset();
        final SpriteSheet sheet = tileset.getSheet();
        final Image image = sheet.getImage();
        final int[] means = new int[tileset.getTileCount()];
        for (int tile = 0; tile < means.length; tile++)
        {
            means[tile] = mean(image,
                               sheet.getCellX(tile) - image.getTextureX(),
                               sheet.getCellY(tile) - image.getTextureY(),
                               map.getTileWidth(),
                               map.getTileHeight());
        }
        return means;
    }

    /**
     * Checks the maps of an overview: at least one, none {@code null}, open, of the same size, none given twice.
     *
     * @param maps The maps.
     * @throws IllegalArgumentException If the list or a map is {@code null}, the list is empty, the maps differ in
     *             size, or a map is given twice.
     * @throws IllegalStateException If a map is closed.
     */
    private static void checkMaps(List<TileMap> maps)
    {
        if (maps == null || maps.isEmpty())
        {
            throw new IllegalArgumentException("No map");
        }
        for (int i = 0; i < maps.size(); i++)
        {
            final TileMap map = maps.get(i);
            if (map == null)
            {
                throw new IllegalArgumentException(MAP + i + " is null");
            }
            if (map.isClosed())
            {
                throw new IllegalStateException(ERROR_MAP_CLOSED + i);
            }
            final TileMap first = maps.get(0);
            if (map.getWidth() != first.getWidth() || map.getHeight() != first.getHeight())
            {
                throw new IllegalArgumentException(MAP + i + " not of the size of the first: "
                                                   + map.getWidth()
                                                   + SEPARATOR
                                                   + map.getHeight());
            }
            checkOnce(maps, i);
        }
    }

    /**
     * Checks that a map is not given before its index.
     *
     * @param maps The maps.
     * @param index The index of the map.
     * @throws IllegalArgumentException If the map is given before.
     */
    private static void checkOnce(List<TileMap> maps, int index)
    {
        for (int i = 0; i < index; i++)
        {
            if (maps.get(i) == maps.get(index))
            {
                throw new IllegalArgumentException("Map given twice: " + i + SEPARATOR + index);
            }
        }
    }

    /**
     * Checks and copies the colors of a map.
     *
     * @param map The map, open.
     * @param colors The colors given.
     * @param index The index of the map, for the message.
     * @return The copy, one color per tile.
     * @throws IllegalArgumentException If the colors are {@code null} or shorter than the tileset.
     */
    private static int[] copyColors(TileMap map, int[] colors, int index)
    {
        final int count = map.getTileset().getTileCount();
        if (colors == null || colors.length < count)
        {
            throw new IllegalArgumentException("Colors of map " + index
                                               + " null or shorter than its tileset: "
                                               + count);
        }
        return Arrays.copyOf(colors, count);
    }

    /**
     * Returns the mean color of a rectangle of an image, the channels weighted by the alpha.
     *
     * @param image The image.
     * @param x The left edge of the rectangle, in the image.
     * @param y The top edge of the rectangle, in the image.
     * @param tileWidth The width of the rectangle.
     * @param tileHeight The height of the rectangle.
     * @return The mean color, {@code 0x00000000} for a transparent rectangle.
     */
    private static int mean(Image image, int x, int y, int tileWidth, int tileHeight)
    {
        long alpha = 0L;
        long red = 0L;
        long green = 0L;
        long blue = 0L;
        for (int py = 0; py < tileHeight; py++)
        {
            for (int px = 0; px < tileWidth; px++)
            {
                final int pixel = image.getPixel(x + px, y + py);
                final int a = pixel >>> ALPHA_SHIFT;
                alpha += a;
                red += (long) a * (pixel >> RED_SHIFT & COMPONENT);
                green += (long) a * (pixel >> GREEN_SHIFT & COMPONENT);
                blue += (long) a * (pixel & COMPONENT);
            }
        }
        if (alpha == 0L)
        {
            return 0;
        }
        final long texels = (long) tileWidth * tileHeight;
        return (int) divide(alpha, texels) << ALPHA_SHIFT
               | (int) divide(red, alpha) << RED_SHIFT
               | (int) divide(green, alpha) << GREEN_SHIFT
               | (int) divide(blue, alpha);
    }

    /**
     * Divides two positive numbers, rounded to the nearest value, a half up.
     *
     * @param dividend The dividend, zero or positive.
     * @param divisor The divisor, positive.
     * @return The rounded quotient.
     */
    private static long divide(long dividend, long divisor)
    {
        return (2L * dividend + divisor) / (2L * divisor);
    }

    /**
     * Rounds a value to the nearest component, a half up.
     *
     * @param value The value, in {@code [0, 255]}.
     * @return The component, in {@code [0, 255]}.
     */
    private static int round(double value)
    {
        return Math.min(COMPONENT, (int) (value + HALF));
    }

    /**
     * Composes the marked cells again and, when a pixel changed, gives the frontend a new texture: the pixels written
     * into the array of the previous texture, released at the previous update, a copy of the current pixels with the
     * changed ones; the new texture created from it, then the current one released. Nothing is done when no cell is
     * marked or no pixel changed. Called by the game when it wants, in the update phase; allocates nothing.
     *
     * @throws IllegalStateException If the overview or one of its maps is closed; nothing is changed.
     */
    public void update()
    {
        checkMapsOpen();
        boolean changed = false;
        for (int i = 0; i < markCount; i++)
        {
            final int index = marks[i];
            final int pixel = pixelOf(index);
            final int value = compose(index);
            if (value != current[pixel])
            {
                if (!changed)
                {
                    System.arraycopy(current, 0, spare, 0, current.length);
                    changed = true;
                }
                spare[pixel] = value;
            }
        }
        if (changed)
        {
            final int previous = texture;
            texture = textures.create(width, height, spare);
            final int[] pixels = current;
            current = spare;
            spare = pixels;
            textures.release(previous);
        }
        for (int i = 0; i < markCount; i++)
        {
            marked[marks[i]] = false;
        }
        markCount = 0;
    }

    /**
     * Adds the entry of the overview, in the render phase: the whole image, its source rectangle {@code (0, 0)} and
     * the size of the maps in cells, its top-left corner at {@code (x, y)} relative to the current viewport of the
     * buffer, Y down, scaled by {@code scale} on both axes around that corner, so that a cell is a square of
     * {@code scale} pixels; the other fields have the defaults of the buffer (layer {@code 0}). The entry being the
     * last of the buffer, the game sets its layer, tint or alpha with the setters of {@link CommandBuffer}, such as
     * {@link CommandBuffer#layer(int)}. Reads the overview and changes nothing; allocates nothing unless the buffer
     * grows (ADR-0019).
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param x The left edge of the overview, in pixels of the logical frame relative to the viewport (any value).
     * @param y The top edge of the overview, in pixels of the logical frame relative to the viewport, Y down (any
     *            value).
     * @param scale The side of a cell on screen, in pixels (at least {@code 1}).
     * @throws IllegalArgumentException If {@code commands} is {@code null} or the scale is under {@code 1}; nothing is
     *             added.
     * @throws IllegalStateException If the overview or one of its maps is closed (checked first); nothing is added.
     */
    public void render(CommandBuffer commands, int x, int y, int scale)
    {
        checkMapsOpen();
        if (commands == null)
        {
            throw new IllegalArgumentException("Commands are null");
        }
        checkScale(scale);
        final float side = (float) scale;
        commands.add(texture, 0, 0, width, height).position((float) x, (float) y).scale(side, side);
    }

    /**
     * Returns the column of the cell under a point, for an overview drawn at {@code x} with {@code scale} by
     * {@link #render(CommandBuffer, int, int, int)}. Allocates nothing.
     *
     * @param pointX The horizontal position of the point, in pixels of the logical frame relative to the viewport.
     * @param x The left edge of the overview, as given to {@link #render(CommandBuffer, int, int, int)}.
     * @param scale The scale of the overview, as given to {@link #render(CommandBuffer, int, int, int)} (at least
     *            {@code 1}).
     * @return The column, from {@code 0} on the left to the width of the maps minus {@code 1}, or {@code -1} when the
     *         point is left or right of the overview.
     * @throws IllegalArgumentException If the scale is under {@code 1}.
     * @throws IllegalStateException If the overview is closed.
     */
    public int getCellX(int pointX, int x, int scale)
    {
        checkOpen();
        checkScale(scale);
        return offset(pointX, x, scale, width);
    }

    /**
     * Returns the row of the cell under a point, for an overview drawn at {@code y} with {@code scale} by
     * {@link #render(CommandBuffer, int, int, int)}: a row of the maps, from {@code 0} at the bottom, Y up, while the
     * point is Y down. Allocates nothing.
     *
     * @param pointY The vertical position of the point, in pixels of the logical frame relative to the viewport, Y
     *            down.
     * @param y The top edge of the overview, as given to {@link #render(CommandBuffer, int, int, int)}.
     * @param scale The scale of the overview, as given to {@link #render(CommandBuffer, int, int, int)} (at least
     *            {@code 1}).
     * @return The row, from {@code 0} at the bottom to the height of the maps minus {@code 1} at the top, or
     *         {@code -1} when the point is above or below the overview.
     * @throws IllegalArgumentException If the scale is under {@code 1}.
     * @throws IllegalStateException If the overview is closed.
     */
    public int getCellY(int pointY, int y, int scale)
    {
        checkOpen();
        checkScale(scale);
        final int offset = offset(pointY, y, scale, height);
        if (offset == OUTSIDE)
        {
            return OUTSIDE;
        }
        return height - 1 - offset;
    }

    /**
     * Returns the current texture: the image of the overview at the last {@link #update()} that changed a pixel, or
     * at its creation; released and replaced by such an update.
     *
     * @return The texture handle of the store given at creation.
     * @throws IllegalStateException If the overview is closed.
     */
    public int getTexture()
    {
        checkOpen();
        return texture;
    }

    /**
     * Tells whether the overview is closed.
     *
     * @return {@code true} once {@link #close()} was called.
     */
    public boolean isClosed()
    {
        return closed;
    }

    /**
     * Closes the overview: releases its texture and unhooks it from its maps, open or closed, which may then get
     * another overview. Idempotent.
     */
    public void close()
    {
        if (!closed)
        {
            closed = true;
            textures.release(texture);
            unhook(maps.length);
            current = null;
            spare = null;
        }
    }

    /**
     * Marks a changed cell, called by a map.
     *
     * @param tx The horizontal tile coordinate, inside the maps.
     * @param ty The vertical tile coordinate, inside the maps.
     */
    void mark(int tx, int ty)
    {
        final int index = ty * width + tx;
        if (!marked[index])
        {
            marked[index] = true;
            marks[markCount] = index;
            markCount++;
        }
    }

    /**
     * Hooks the overview onto its maps; when a map already has an overview, unhooks the maps hooked so far and
     * releases the texture.
     *
     * @throws IllegalArgumentException If a map already has an overview.
     */
    private void hook()
    {
        int hooked = 0;
        try
        {
            for (final TileMap map : maps)
            {
                map.setOverview(this);
                hooked++;
            }
        }
        finally
        {
            if (hooked < maps.length)
            {
                closed = true;
                textures.release(texture);
                unhook(hooked);
            }
        }
    }

    /**
     * Unhooks the overview from its first maps.
     *
     * @param count The number of maps to unhook, from the first one.
     */
    private void unhook(int count)
    {
        for (int i = 0; i < count; i++)
        {
            maps[i].setOverview(null);
        }
    }

    /**
     * Returns the index of the pixel of a cell in the image: rows from the top.
     *
     * @param index The index of the cell in the cells of the maps, rows from the bottom.
     * @return The index of the pixel.
     */
    private int pixelOf(int index)
    {
        final int ty = index / width;
        return (height - 1 - ty) * width + index - ty * width;
    }

    /**
     * Composes the colors of the layers of a cell, from the bottom one, with the straight-alpha over operator, in
     * premultiplied form, rounded once.
     *
     * @param index The index of the cell in the cells of the maps.
     * @return The pixel, packed {@code 0xAARRGGBB} with straight alpha.
     */
    private int compose(int index)
    {
        double alpha = 0.0;
        double red = 0.0;
        double green = 0.0;
        double blue = 0.0;
        for (int layer = 0; layer < maps.length; layer++)
        {
            final int tile = TileCells.tileOf(maps[layer].getCells()[index]);
            if (tile != TileMap.EMPTY)
            {
                final int color = colors[layer][tile];
                final double source = (color >>> ALPHA_SHIFT) / MAX;
                final double kept = 1.0 - source;
                alpha = source + alpha * kept;
                red = (color >> RED_SHIFT & COMPONENT) * source + red * kept;
                green = (color >> GREEN_SHIFT & COMPONENT) * source + green * kept;
                blue = (color & COMPONENT) * source + blue * kept;
            }
        }
        if (alpha <= 0.0)
        {
            return 0;
        }
        return round(alpha * MAX) << ALPHA_SHIFT
               | round(red / alpha) << RED_SHIFT
               | round(green / alpha) << GREEN_SHIFT
               | round(blue / alpha);
    }

    /**
     * Returns the offset of the cell under a point along an axis.
     *
     * @param point The position of the point.
     * @param origin The edge of the overview.
     * @param scale The scale, at least {@code 1}.
     * @param cells The number of cells along the axis.
     * @return The cell from the edge, or {@link #OUTSIDE}.
     */
    private static int offset(int point, int origin, int scale, int cells)
    {
        final long distance = (long) point - origin;
        if (distance < 0L || distance / scale >= cells)
        {
            return OUTSIDE;
        }
        return (int) (distance / scale);
    }

    /**
     * Checks a scale.
     *
     * @param scale The scale.
     * @throws IllegalArgumentException If the scale is under {@code 1}.
     */
    private static void checkScale(int scale)
    {
        if (scale < 1)
        {
            throw new IllegalArgumentException("Scale under 1: " + scale);
        }
    }

    /**
     * Checks that the overview and its maps are open.
     *
     * @throws IllegalStateException If the overview or a map is closed.
     */
    private void checkMapsOpen()
    {
        checkOpen();
        for (int i = 0; i < maps.length; i++)
        {
            if (maps[i].isClosed())
            {
                throw new IllegalStateException(ERROR_MAP_CLOSED + i);
            }
        }
    }

    /**
     * Checks that the overview is open.
     *
     * @throws IllegalStateException If the overview is closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
        }
    }
}
