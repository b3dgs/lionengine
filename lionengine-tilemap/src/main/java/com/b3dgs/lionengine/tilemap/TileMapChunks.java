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

import java.util.Arrays;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.IndexMap;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * Cached chunks of a {@link TileMap}: squares of tiles baked once into a texture each and drawn with one render
 * command per chunk instead of one per tile (REQ-MAP-005, REQ-SPRITE-007, REQ-MAP-012, REQ-MAP-013, ADR-0158, ADR-0231,
 * ADR-0236).
 *
 * <p>
 * An opt-in for maps whose views show many tiles. The game creates it once for a map
 * ({@link #create(TileMap, TextureStore, int, int)}) with the texture store of its render backend, a chunk size in
 * tiles and the largest number of chunks kept, then calls
 * {@link #render(CommandBuffer, int, int, int, int)} each frame in place of
 * {@link TileMap#render(CommandBuffer, int, int, int, int)}, with the same visible rectangle; both draw the same
 * pixels at the layer of the map. The map is cut in squares of {@link #getChunkTiles()} tiles from its bottom-left
 * cell (the chunks of the right and top edges are smaller). A chunk is baked at the first frame that shows it: the
 * pixels of its tiles are copied from the tileset image into one texture of the chunk size, an empty cell left
 * transparent, an oriented cell ({@link TileOrientation}) turned as the map draws it. A chunk with no tile adds no
 * command and takes no texture.
 * </p>
 *
 * <p>
 * <b>Normal map</b> (REQ-SPRITE-017, ADR-0223). While the map has a normal map ({@link TileMap#setNormalMap(Image)}),
 * a normal chunk is baked beside each chunk, in the same step and from the same cells of the normal image, into a
 * second texture of the same size, and the command of the chunk carries it; an empty cell is left transparent, as it
 * has no coverage. The normals of an oriented cell are turned with its pixels, in the order of the bits of its
 * orientation: the diagonal flip swaps the red and green components and negates both (red becomes {@code 255 - green},
 * green {@code 255 - red}), then the horizontal flip negates the red one ({@code c} becomes {@code 255 - c}), then the
 * vertical flip the green one; the alpha and the blue component are kept (ADR-0231). The chunks give the normals of the
 * tiles within one unit of the encoding. The normal chunk is released with its chunk (a change, a drop,
 * {@link #close()}), and every baked chunk is baked again after the normal map of the map changes. It costs a third
 * array and texture of the chunk size per baked chunk, allocated at the first bake that needs it.
 * </p>
 *
 * <p>
 * <b>Raster</b> (REQ-RASTER-004, ADR-0245, ADR-0249). While the map has a raster
 * ({@link TileMap#setRaster(IndexMap, LinePalette)}), an index-map chunk is baked beside each chunk, in the same step:
 * the slots of its cells in the index map of the tileset image, turned as the cells are, an empty or animated cell
 * left at the slot {@code 0}, created in the texture store with the size of the chunk
 * ({@link TextureStore#createIndexMap(int, int, int, int, int, byte[])}); the command of the chunk carries it with the
 * line palette of the map, so that the chunks and the tiles drawn one by one show the same colors on every line. It is
 * released with its chunk, and every baked chunk is baked again after the index map of the map changes; a change of
 * the line palette alone bakes nothing. A map whose index map is released, or whose line palette is closed, is not
 * drawn: {@link #render(CommandBuffer, int, int, int, int)} throws an {@link IllegalStateException} before it adds
 * or bakes anything, as the rendering of the map does. It costs one byte per pixel of the chunk in an array, and as
 * much in the backend, a quarter of the pixels of the chunk.
 * </p>
 *
 * <p>
 * <b>Animated tiles</b> (REQ-MAP-013, ADR-0236). A chunk is baked without its cells whose tile has an animation in the
 * tileset ({@link Tileset#setAnimation(int, com.b3dgs.lionengine.graphics.Animation)}): they are left transparent, in
 * the chunk and its normal chunk, and drawn each frame as entries over the chunk, as the map draws them (the current
 * frame, the orientation of the cell, the normal map of the map), at the layer of the map, right after the entry of the
 * chunk, from its top row down, each row from the left. A frame change bakes nothing; setting or removing an animation
 * bakes every baked chunk again at the next frame that shows it. The animated cells of a chunk are found at its bake,
 * in an array of the chunk size in cells allocated at the first bake of the slot that finds one.
 * </p>
 *
 * <p>
 * <b>Changes.</b> A cell changed by {@link TileMap#set(int, int, int)}, {@link TileMap#set(int, int, int, int)},
 * {@link TileMap#clear(int, int)} or {@link TileMap#destroy(int, int)}, its orientation alone included, marks its
 * chunk: the chunk is baked again at the next frame that shows it.
 * </p>
 *
 * <p>
 * <b>Memory.</b> A baked chunk holds its pixels twice, 8 bytes per pixel: the texture of the backend, and the array
 * shared with it ({@link TextureStore#create(int, int, int[])}), twice more for its normal chunk and 2 bytes per
 * pixel for its index-map chunk. At most
 * {@link #getMaxChunks()} chunks are kept; when all are taken, the chunk drawn longest ago and not shown by the
 * current frame is dropped for the new one. When the frame itself shows more chunks than the limit, the chunks beyond
 * it are drawn tile by tile, as the map does, so the picture stays complete. The arrays are allocated at the first
 * bakes and reused afterwards: once the limit is reached, baking allocates nothing; drawing chunks already baked never
 * allocates.
 * </p>
 *
 * <p>
 * <b>Ownership.</b> One per map. {@link #close()} releases the textures and detaches from the map; closing the map
 * closes it too. Unlike the rendering of the map, {@link #render(CommandBuffer, int, int, int, int)} changes this
 * cache (never the map). Not thread-safe: runtime thread only, with its map.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileMapChunks
{
    /** Slot of a chunk that is not baked. */
    private static final int NONE = -1;
    /** Slot of a chunk known to hold no tile. */
    private static final int VOID = -2;
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";
    /** Texture of a slot without one. */
    private static final int NO_TEXTURE = 0;
    /** Shift of the red component in a pixel. */
    private static final int RED_SHIFT = 16;
    /** Shift of the green component in a pixel. */
    private static final int GREEN_SHIFT = 8;
    /** Largest value of a component. */
    private static final int COMPONENT = 0xFF;
    /** Components kept when a normal is turned: the alpha and the blue ones. */
    private static final int KEPT = 0xFF0000FF;

    /** The map. */
    private final TileMap map;
    /** The texture store. */
    private final TextureStore textures;
    /** Side of a chunk, in tiles. */
    private final int chunkTiles;
    /** Number of chunk columns of the map. */
    private final int columns;
    /** Slot per chunk, {@link #NONE} or {@link #VOID}. */
    private final int[] slots;
    /** Chunk per slot, {@link #NONE} for a free slot. */
    private final int[] chunks;
    /** Texture handle per slot. */
    private final int[] handles;
    /** Whether the texture of a slot exists. */
    private final boolean[] created;
    /** Whether the chunk of a slot changed since it was baked. */
    private final boolean[] dirty;
    /** Frame that last drew each slot. */
    private final long[] used;
    /** Pixels per slot, allocated at the first bake of the slot. */
    private final int[][] pixels;
    /** Normal texture handle per slot, {@link #NO_TEXTURE} without one. */
    private final int[] normalHandles;
    /** Normal pixels per slot, allocated at the first bake of the slot with a normal map. */
    private final int[][] normalPixels;
    /** Index-map handle per slot, {@link #NO_TEXTURE} without one. */
    private final int[] indexHandles;
    /** Slots of the index-map chunk per slot, allocated at the first bake of the slot with a raster. */
    private final byte[][] indexSlots;
    /** Animated cells per slot, indices in the cells of the map, allocated at the first bake that finds one. */
    private final int[][] animated;
    /** Number of animated cells per slot. */
    private final int[] animatedCounts;
    /** Number of animations set or removed in the tileset when the chunks were last checked. */
    private int animationChanges;
    /** Current frame, counted by the renders. */
    private long frame;
    /** Line-palette handle of the frame being rendered, {@link CommandBuffer#NO_RASTER} without raster. */
    private int linePalette;
    /** Number of colors of the index map of the map at the frame being rendered, {@code 0} without raster. */
    private int rasterColors;
    /** Whether the cache is closed. */
    private boolean closed;

    /**
     * Creates the chunks of a map, not attached yet.
     *
     * @param map The map, checked.
     * @param textures The texture store, checked.
     * @param chunkTiles The side of a chunk, in tiles, checked.
     * @param maxChunks The largest number of baked chunks kept, checked.
     */
    private TileMapChunks(TileMap map, TextureStore textures, int chunkTiles, int maxChunks)
    {
        super();

        this.map = map;
        this.textures = textures;
        this.chunkTiles = chunkTiles;
        columns = count(map.getWidth(), chunkTiles);
        slots = new int[columns * count(map.getHeight(), chunkTiles)];
        Arrays.fill(slots, NONE);
        chunks = new int[maxChunks];
        Arrays.fill(chunks, NONE);
        handles = new int[maxChunks];
        created = new boolean[maxChunks];
        dirty = new boolean[maxChunks];
        used = new long[maxChunks];
        pixels = new int[maxChunks][];
        normalHandles = new int[maxChunks];
        normalPixels = new int[maxChunks][];
        indexHandles = new int[maxChunks];
        indexSlots = new byte[maxChunks][];
        animated = new int[maxChunks][];
        animatedCounts = new int[maxChunks];
        animationChanges = map.getTileset().getAnimationChanges();
    }

    /**
     * Creates the chunks of a map and attaches them to it. Nothing is baked yet.
     *
     * @param map The map, open, without chunks yet.
     * @param textures The texture store of the render backend that draws the map.
     * @param chunkTiles The side of a chunk, in tiles (positive): a chunk is a texture of that many tiles on each
     *            side.
     * @param maxChunks The largest number of baked chunks kept (positive): at least the number a view shows, or the
     *            others are drawn tile by tile.
     * @return The chunks of the map.
     * @throws IllegalArgumentException If an argument is {@code null}, a number is not positive, or the pixels of a
     *             chunk do not fit an array.
     * @throws IllegalStateException If the map is closed or already has chunks.
     */
    public static TileMapChunks create(TileMap map, TextureStore textures, int chunkTiles, int maxChunks)
    {
        if (map == null || textures == null)
        {
            throw new IllegalArgumentException("Map or texture store is null");
        }
        if (chunkTiles < 1 || maxChunks < 1)
        {
            throw new IllegalArgumentException("Chunk size or count not positive: " + chunkTiles
                                               + SEPARATOR
                                               + maxChunks);
        }
        final long area = (long) chunkTiles * map.getTileWidth() * chunkTiles * map.getTileHeight();
        if (area > Integer.MAX_VALUE)
        {
            throw new IllegalArgumentException("Chunk too large: " + chunkTiles + " tiles");
        }
        final TileMapChunks chunks = new TileMapChunks(map, textures, chunkTiles, maxChunks);
        map.setChunks(chunks);
        return chunks;
    }

    /**
     * Turns a normal of the normal map for an orientation (ADR-0231): the diagonal flip first, which swaps the red and
     * green components and negates both, then the horizontal flip, which negates the red one, then the vertical flip,
     * which negates the green one; a component {@code c} is negated as {@code 255 - c}.
     *
     * @param normal The normal, packed {@code 0xAARRGGBB}, red to the right and green up.
     * @param orientation The orientation of the cell, valid.
     * @return The turned normal, its alpha and blue components kept.
     */
    static int turnNormal(int normal, int orientation)
    {
        int red = normal >> RED_SHIFT & COMPONENT;
        int green = normal >> GREEN_SHIFT & COMPONENT;
        if (TileOrientation.isDiagonal(orientation))
        {
            final int swapped = red;
            red = COMPONENT - green;
            green = COMPONENT - swapped;
        }
        if ((orientation & TileOrientation.FLIP_HORIZONTAL) != 0)
        {
            red = COMPONENT - red;
        }
        if ((orientation & TileOrientation.FLIP_VERTICAL) != 0)
        {
            green = COMPONENT - green;
        }
        return normal & KEPT | red << RED_SHIFT | green << GREEN_SHIFT;
    }

    /**
     * Returns the number of chunks along a number of tiles.
     *
     * @param tiles The tiles (positive).
     * @param chunkTiles The side of a chunk, in tiles (positive).
     * @return The chunks, the last one possibly smaller.
     */
    private static int count(int tiles, int chunkTiles)
    {
        return (tiles - 1) / chunkTiles + 1;
    }

    /**
     * Adds the render commands of the visible part of the map, one per baked chunk that intersects the rectangle,
     * baking the chunks seen for the first time or changed since. Same rectangle and same picture as
     * {@link TileMap#render(CommandBuffer, int, int, int, int)}, whose margin is not used: a chunk is drawn whole.
     *
     * @param commands The command buffer of the frame.
     * @param x The left edge of the visible rectangle, in map pixels.
     * @param y The bottom edge of the visible rectangle, in map pixels, Y up.
     * @param width The width of the visible rectangle in pixels (positive).
     * @param height The height of the visible rectangle in pixels (positive).
     * @throws IllegalArgumentException If {@code commands} is {@code null} or a size is not positive; nothing is
     *             added.
     * @throws IllegalStateException If the chunks or the map are closed, or the line palette of the map is closed or
     *             its index map released: nothing is added. If the normal map of the map is released: the chunks
     *             drawn before the one that needs a bake are added.
     */
    public void render(CommandBuffer commands, int x, int y, int width, int height)
    {
        if (closed)
        {
            throw new IllegalStateException("Tile map chunks closed");
        }
        if (commands == null || width < 1 || height < 1)
        {
            throw new IllegalArgumentException("Commands null or size not positive: " + width + SEPARATOR + height);
        }
        readRaster();
        final int changes = map.getTileset().getAnimationChanges();
        if (changes != animationChanges)
        {
            animationChanges = changes;
            invalidateAll();
        }
        final int tileWidth = map.getTileWidth();
        final int tileHeight = map.getTileHeight();
        final long firstColumn = TileCells.firstTile(x, tileWidth, 0) / chunkTiles;
        final long lastColumn = TileCells.lastTile(x, width, tileWidth, 0, map.getWidth());
        final long firstRow = TileCells.firstTile(y, tileHeight, 0) / chunkTiles;
        final long lastRow = TileCells.lastTile(y, height, tileHeight, 0, map.getHeight());
        frame++;
        if (lastColumn >= 0L && lastRow >= 0L)
        {
            final long top = (long) y + height;
            for (int row = (int) (lastRow / chunkTiles); row >= firstRow; row--)
            {
                for (int column = (int) firstColumn; column <= lastColumn / chunkTiles; column++)
                {
                    renderChunk(commands, column, row, x, top);
                }
            }
        }
    }

    /**
     * Returns the side of a chunk.
     *
     * @return The side, in tiles.
     */
    public int getChunkTiles()
    {
        return chunkTiles;
    }

    /**
     * Reads the raster of the map for the frame being rendered, before anything is added or baked: the handle of its
     * line palette and the number of colors of its index map.
     *
     * @throws IllegalStateException If the line palette of the map is closed or its index map is released.
     */
    private void readRaster()
    {
        final LinePalette palette = map.getLinePalette();
        final IndexMap indexMap = map.getIndexMap();
        linePalette = palette == null ? CommandBuffer.NO_RASTER : palette.getHandle();
        rasterColors = indexMap == null ? 0 : indexMap.getColorCount();
    }

    /**
     * Returns the largest number of baked chunks kept.
     *
     * @return The limit given at creation.
     */
    public int getMaxChunks()
    {
        return chunks.length;
    }

    /**
     * Returns the number of chunks baked now, each holding a texture.
     *
     * @return The baked chunks, at most {@link #getMaxChunks()}.
     */
    public int getBakedCount()
    {
        int count = 0;
        for (final boolean texture : created)
        {
            if (texture)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Tells whether the chunks are closed.
     *
     * @return {@code true} once {@link #close()} was called, or the map closed.
     */
    public boolean isClosed()
    {
        return closed;
    }

    /**
     * Closes the chunks: releases their textures and detaches from the map, which may then get new chunks.
     * Idempotent.
     */
    public void close()
    {
        if (!closed)
        {
            closed = true;
            for (int slot = 0; slot < chunks.length; slot++)
            {
                release(slot);
                pixels[slot] = null;
                normalPixels[slot] = null;
                indexSlots[slot] = null;
                animated[slot] = null;
            }
            map.setChunks(null);
        }
    }

    /**
     * Marks every baked chunk, called by the map when its normal map or the index map of its raster changes: each is
     * baked again at the next frame that shows it.
     */
    void invalidateAll()
    {
        for (int slot = 0; slot < chunks.length; slot++)
        {
            if (chunks[slot] != NONE)
            {
                dirty[slot] = true;
            }
        }
    }

    /**
     * Marks the chunk of a changed cell, called by the map.
     *
     * @param tx The horizontal tile coordinate, inside the map.
     * @param ty The vertical tile coordinate, inside the map.
     */
    void invalidate(int tx, int ty)
    {
        final int chunk = ty / chunkTiles * columns + tx / chunkTiles;
        final int slot = slots[chunk];
        if (slot == VOID)
        {
            slots[chunk] = NONE;
        }
        else if (slot != NONE)
        {
            dirty[slot] = true;
        }
    }

    /**
     * Draws a chunk: its texture, baked if needed, or its tiles one by one when no slot is free for it.
     *
     * @param commands The command buffer.
     * @param column The chunk column.
     * @param row The chunk row.
     * @param x The left edge of the visible rectangle, in map pixels.
     * @param top The top edge of the visible rectangle, in map pixels.
     */
    private void renderChunk(CommandBuffer commands, int column, int row, int x, long top)
    {
        final int chunk = row * columns + column;
        final int firstTx = column * chunkTiles;
        final int firstTy = row * chunkTiles;
        final int lastTx = Math.min(firstTx + chunkTiles, map.getWidth()) - 1;
        final int lastTy = Math.min(firstTy + chunkTiles, map.getHeight()) - 1;
        final int slot = prepare(chunk, firstTx, firstTy, lastTx, lastTy);
        final int tileHeight = map.getTileHeight();
        if (slot >= 0)
        {
            used[slot] = frame;
            final long screenX = (long) firstTx * map.getTileWidth() - x;
            final long screenY = top - (lastTy + 1L) * tileHeight;
            commands.add(handles[slot],
                         0,
                         0,
                         (lastTx - firstTx + 1) * map.getTileWidth(),
                         (lastTy - firstTy + 1) * tileHeight)
                    .position((float) screenX, (float) screenY)
                    .layer(map.getLayer())
                    .normalMap(normalHandles[slot])
                    .raster(indexHandles[slot], linePalette);
            renderAnimated(commands, slot, x, top);
        }
        else if (slot == NONE)
        {
            for (int ty = lastTy; ty >= firstTy; ty--)
            {
                map.renderRow(commands, ty, firstTx, lastTx, x, top - (ty + 1L) * tileHeight);
            }
        }
    }

    /**
     * Returns the slot holding the baked texture of a chunk, baking it if it is new or changed.
     *
     * @param chunk The chunk.
     * @param firstTx The first column of the chunk, in tiles.
     * @param firstTy The first row of the chunk, in tiles.
     * @param lastTx The last column of the chunk, in tiles.
     * @param lastTy The last row of the chunk, in tiles.
     * @return The slot, {@link #VOID} for a chunk without tile, {@link #NONE} when every slot is used by this frame.
     */
    private int prepare(int chunk, int firstTx, int firstTy, int lastTx, int lastTy)
    {
        int slot = slots[chunk];
        if (slot == NONE)
        {
            if (isVoid(firstTx, firstTy, lastTx, lastTy))
            {
                slot = VOID;
            }
            else
            {
                slot = take();
            }
            if (slot != NONE)
            {
                slots[chunk] = slot;
            }
            if (slot >= 0)
            {
                chunks[slot] = chunk;
                dirty[slot] = true;
            }
        }
        if (slot >= 0 && dirty[slot])
        {
            if (isVoid(firstTx, firstTy, lastTx, lastTy))
            {
                release(slot);
                slots[chunk] = VOID;
                slot = VOID;
            }
            else
            {
                bake(slot, firstTx, firstTy, lastTx, lastTy);
            }
        }
        return slot;
    }

    /**
     * Tells whether a range of cells holds no tile.
     *
     * @param firstTx The first column.
     * @param firstTy The first row.
     * @param lastTx The last column.
     * @param lastTy The last row.
     * @return {@code true} if every cell is empty.
     */
    private boolean isVoid(int firstTx, int firstTy, int lastTx, int lastTy)
    {
        final int[] cells = map.getCells();
        final int width = map.getWidth();
        boolean empty = true;
        for (int ty = firstTy; ty <= lastTy && empty; ty++)
        {
            for (int tx = firstTx; tx <= lastTx && empty; tx++)
            {
                empty = cells[ty * width + tx] == TileMap.EMPTY;
            }
        }
        return empty;
    }

    /**
     * Takes a slot for a new chunk: a free one, else the one drawn longest ago before this frame, whose chunk is
     * dropped.
     *
     * @return The slot, {@link #NONE} when this frame uses them all.
     */
    private int take()
    {
        int found = NONE;
        long oldest = frame;
        for (int slot = 0; slot < chunks.length && oldest >= 0L; slot++)
        {
            if (chunks[slot] == NONE)
            {
                found = slot;
                oldest = -1L;
            }
            else if (used[slot] < oldest)
            {
                found = slot;
                oldest = used[slot];
            }
        }
        if (found != NONE && chunks[found] != NONE)
        {
            slots[chunks[found]] = NONE;
            release(found);
        }
        return found;
    }

    /**
     * Releases the texture of a slot and frees the slot.
     *
     * @param slot The slot.
     */
    private void release(int slot)
    {
        if (created[slot])
        {
            textures.release(handles[slot]);
            created[slot] = false;
            handles[slot] = NO_TEXTURE;
        }
        if (normalHandles[slot] != NO_TEXTURE)
        {
            textures.release(normalHandles[slot]);
            normalHandles[slot] = NO_TEXTURE;
        }
        if (indexHandles[slot] != NO_TEXTURE)
        {
            textures.release(indexHandles[slot]);
            indexHandles[slot] = NO_TEXTURE;
        }
        chunks[slot] = NONE;
        dirty[slot] = false;
        animatedCounts[slot] = 0;
    }

    /**
     * Adds the entries of the animated cells of a baked chunk, over its entry, as the map draws them.
     *
     * @param commands The command buffer of the frame.
     * @param slot The slot of the chunk.
     * @param x The left edge of the visible rectangle, in map pixels.
     * @param top The top edge of the visible rectangle, in map pixels from the bottom edge of the map.
     */
    private void renderAnimated(CommandBuffer commands, int slot, int x, long top)
    {
        final int count = animatedCounts[slot];
        if (count > 0)
        {
            final int[] cells = animated[slot];
            final int width = map.getWidth();
            final int tileHeight = map.getTileHeight();
            for (int i = 0; i < count; i++)
            {
                final int ty = cells[i] / width;
                final int tx = cells[i] - ty * width;
                map.renderRow(commands, ty, tx, tx, x, top - (ty + 1L) * tileHeight);
            }
        }
    }

    /**
     * Finds the cells of a chunk whose tile has an animation, from its top row down, each row from the left.
     *
     * @param slot The slot of the chunk.
     * @param firstTx The first column of the chunk.
     * @param firstTy The first row of the chunk.
     * @param lastTx The last column of the chunk.
     * @param lastTy The last row of the chunk.
     */
    private void findAnimated(int slot, int firstTx, int firstTy, int lastTx, int lastTy)
    {
        final int[] cells = map.getCells();
        final int width = map.getWidth();
        final Tileset tiles = map.getTileset();
        int count = 0;
        for (int ty = lastTy; ty >= firstTy; ty--)
        {
            for (int tx = firstTx; tx <= lastTx; tx++)
            {
                final int index = ty * width + tx;
                final int tile = TileCells.tileOf(cells[index]);
                if (tile != TileMap.EMPTY && tiles.isAnimated(tile))
                {
                    addAnimated(slot, count, index);
                    count++;
                }
            }
        }
        animatedCounts[slot] = count;
    }

    /**
     * Adds an animated cell to the list of a slot, allocated at its first use.
     *
     * @param slot The slot of the chunk.
     * @param count The number of animated cells of the slot already listed.
     * @param index The index of the cell in the cells of the map.
     */
    private void addAnimated(int slot, int count, int index)
    {
        if (animated[slot] == null)
        {
            animated[slot] = new int[chunkTiles * chunkTiles];
        }
        animated[slot][count] = index;
    }

    /**
     * Bakes a chunk into the texture of its slot, its normal chunk beside it when the map has a normal map and its
     * index-map chunk when the map has a raster: copies the pixels of its tiles, rows from the top, an empty cell
     * transparent. The previous textures of the slot are released first, so that their arrays can be written again. A
     * normal map that is released throws before any texture is created, and the chunk stays to bake: the next frame
     * that shows it throws again, until the map gets another normal map or none.
     *
     * @param slot The slot.
     * @param firstTx The first column of the chunk, in tiles.
     * @param firstTy The first row of the chunk, in tiles.
     * @param lastTx The last column of the chunk, in tiles.
     * @param lastTy The last row of the chunk, in tiles.
     * @throws IllegalStateException If the normal map of the map is released.
     */
    private void bake(int slot, int firstTx, int firstTy, int lastTx, int lastTy)
    {
        final int chunk = chunks[slot];
        release(slot);
        chunks[slot] = chunk;
        // Until the bake is complete the chunk stays to bake: a bake stopped by a released image is tried again.
        dirty[slot] = true;
        final int size = chunkTiles * map.getTileWidth() * chunkTiles * map.getTileHeight();
        if (pixels[slot] == null)
        {
            pixels[slot] = new int[size];
        }
        final int stride = (lastTx - firstTx + 1) * map.getTileWidth();
        final int rows = (lastTy - firstTy + 1) * map.getTileHeight();
        findAnimated(slot, firstTx, firstTy, lastTx, lastTy);
        paint(pixels[slot], map.getTileset().getSheet().getImage(), false, firstTx, firstTy, lastTx, lastTy);
        final Image normal = map.getNormalMap();
        if (normal == null)
        {
            normalPixels[slot] = null;
        }
        else
        {
            if (normalPixels[slot] == null)
            {
                normalPixels[slot] = new int[size];
            }
            paint(normalPixels[slot], normal, true, firstTx, firstTy, lastTx, lastTy);
        }
        final IndexMap indexMap = map.getIndexMap();
        if (indexMap == null)
        {
            indexSlots[slot] = null;
        }
        else
        {
            if (indexSlots[slot] == null)
            {
                indexSlots[slot] = new byte[size];
            }
            TileIndexChunk.paint(map, indexMap, indexSlots[slot], firstTx, firstTy, lastTx, lastTy);
        }
        handles[slot] = textures.create(stride, rows, pixels[slot]);
        created[slot] = true;
        if (normal != null)
        {
            normalHandles[slot] = textures.create(stride, rows, normalPixels[slot]);
        }
        if (indexMap != null)
        {
            indexHandles[slot] = textures.createIndexMap(0, 0, stride, rows, rasterColors, indexSlots[slot]);
        }
        dirty[slot] = false;
    }

    /**
     * Paints the cells of a chunk from an image of the size of the tileset image, rows from the top, an empty cell
     * transparent, an oriented cell turned.
     *
     * @param target The pixels of the chunk, at least as long as the chunk.
     * @param image The tileset image, or its normal map.
     * @param normals {@code true} if the image is the normal map, whose normals are turned with the cells.
     * @param firstTx The first column of the chunk, in tiles.
     * @param firstTy The first row of the chunk, in tiles.
     * @param lastTx The last column of the chunk, in tiles.
     * @param lastTy The last row of the chunk, in tiles.
     */
    private void paint(int[] target, Image image, boolean normals, int firstTx, int firstTy, int lastTx, int lastTy)
    {
        final int tileWidth = map.getTileWidth();
        final int tileHeight = map.getTileHeight();
        final int stride = (lastTx - firstTx + 1) * tileWidth;
        Arrays.fill(target, 0, stride * (lastTy - firstTy + 1) * tileHeight, 0);
        final int[] cells = map.getCells();
        final Tileset tiles = map.getTileset();
        final SpriteSheet sheet = tiles.getSheet();
        final Image tileset = sheet.getImage();
        final int originX = tileset.getTextureX();
        final int originY = tileset.getTextureY();
        for (int ty = firstTy; ty <= lastTy; ty++)
        {
            final int offsetY = (lastTy - ty) * tileHeight;
            for (int tx = firstTx; tx <= lastTx; tx++)
            {
                final int cell = cells[ty * map.getWidth() + tx];
                final int tile = TileCells.tileOf(cell);
                final int offset = offsetY * stride + (tx - firstTx) * tileWidth;
                final int orientation = TileCells.orientationOf(cell);
                // An empty cell and an animated one stay transparent: the animated cells are drawn over the chunk.
                final boolean baked = tile != TileMap.EMPTY && !tiles.isAnimated(tile);
                if (baked && orientation != TileOrientation.NONE)
                {
                    copyOriented(image, tile, orientation, normals, target, stride, offset);
                }
                else if (baked)
                {
                    copy(image, sheet.getCellX(tile) - originX, sheet.getCellY(tile) - originY, target, stride, offset);
                }
            }
        }
    }

    /**
     * Copies the pixels of a tile into a chunk.
     *
     * @param image The tileset image.
     * @param sourceX The left edge of the tile in the image.
     * @param sourceY The top edge of the tile in the image.
     * @param target The pixels of the chunk.
     * @param stride The width of the chunk, in pixels.
     * @param offset The index of the top-left pixel of the tile in the chunk.
     */
    private void copy(Image image, int sourceX, int sourceY, int[] target, int stride, int offset)
    {
        final int tileWidth = map.getTileWidth();
        final int tileHeight = map.getTileHeight();
        for (int py = 0; py < tileHeight; py++)
        {
            final int line = offset + py * stride;
            for (int px = 0; px < tileWidth; px++)
            {
                target[line + px] = image.getPixel(sourceX + px, sourceY + py);
            }
        }
    }

    /**
     * Copies the pixels of an oriented tile into a chunk, turned: the target pixel {@code (px, py)} of the tile reads
     * the source pixel found by undoing the flips in the reverse order of the bits, the vertical one first (ADR-0231).
     *
     * @param image The tileset image, or its normal map.
     * @param tile The tile of the cell.
     * @param orientation The orientation of the cell, not {@link TileOrientation#NONE}; square tiles with the diagonal
     *            flip.
     * @param normals {@code true} if the image is the normal map, whose normals are turned.
     * @param target The pixels of the chunk.
     * @param stride The width of the chunk, in pixels.
     * @param offset The index of the top-left pixel of the tile in the chunk.
     */
    private void copyOriented(Image image,
                              int tile,
                              int orientation,
                              boolean normals,
                              int[] target,
                              int stride,
                              int offset)
    {
        final SpriteSheet sheet = map.getTileset().getSheet();
        final Image tileset = sheet.getImage();
        final int sourceX = sheet.getCellX(tile) - tileset.getTextureX();
        final int sourceY = sheet.getCellY(tile) - tileset.getTextureY();
        final int tileWidth = map.getTileWidth();
        final int tileHeight = map.getTileHeight();
        final boolean diagonal = TileOrientation.isDiagonal(orientation);
        final int lastX = tileWidth - 1;
        final int lastY = tileHeight - 1;
        for (int py = 0; py < tileHeight; py++)
        {
            final int line = offset + py * stride;
            final int y = flip(py, lastY, orientation, TileOrientation.FLIP_VERTICAL);
            for (int px = 0; px < tileWidth; px++)
            {
                final int x = flip(px, lastX, orientation, TileOrientation.FLIP_HORIZONTAL);
                final int pixel;
                if (diagonal)
                {
                    pixel = image.getPixel(sourceX + y, sourceY + x);
                }
                else
                {
                    pixel = image.getPixel(sourceX + x, sourceY + y);
                }
                if (normals)
                {
                    target[line + px] = turnNormal(pixel, orientation);
                }
                else
                {
                    target[line + px] = pixel;
                }
            }
        }
    }

    /**
     * Flips a coordinate in a tile when an orientation has a flip bit.
     *
     * @param value The coordinate, in {@code [0, last]}.
     * @param last The last coordinate of the tile on the axis.
     * @param orientation The orientation.
     * @param bit The flip bit of the axis.
     * @return {@code last - value} with the bit, otherwise {@code value}.
     */
    static int flip(int value, int last, int orientation, int bit)
    {
        if ((orientation & bit) != 0)
        {
            return last - value;
        }
        return value;
    }
}
