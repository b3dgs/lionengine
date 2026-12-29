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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.IndexMap;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Draws a {@link TileMap} through a {@link TileLayout}, as an isometric, staggered or hexagonal map (REQ-MAP-026,
 * REQ-MAP-027, ADR-0610).
 *
 * <p>
 * The map is unchanged: its cells, its tileset, the animations, orientations, normal map and raster of its tiles, its
 * layer and its collision are those of any map, and a cell set or cleared is drawn or not from the next frame on. The
 * view only gives each cell its place, the box of the layout. {@link TileMap#render}, its render margin and its chunks
 * keep drawing squares and play no part here.
 * </p>
 *
 * <p>
 * Images: a tile is drawn with the bottom-left corner of its image at the bottom-left corner of the box of its cell, so
 * an image taller than the box rises above its cell, as a tree or a building does, and one of the size of the box
 * fills it. {@link Tileset#setImageOffset(int, int)} moves every image, for tiles drawn with a border under their
 * ground.
 * </p>
 *
 * <p>
 * Depth: the tiles are added from the farthest to the nearest, those of the same distance from the left, so an image
 * covers those behind it. By default they are all in the layer of the map, which suits a flat ground. With
 * {@link #setDepthSorted(boolean)} each depth line has a layer of its own, from the layer of the map up, with a free
 * one between two of them: a moving object drawn in {@link #getLayerAt(double)} goes behind the tiles in front of it
 * and before those behind it. The layers of the map up to {@link #getLayerCount()} are then taken: draw the ground by a
 * view that is not sorted, under it, and what stands on the ground by a sorted one.
 * </p>
 *
 * <p>
 * Raised ground: {@link #setHeight(int, int, int)} draws the tile of a cell some pixels higher, for a ground of several
 * levels whose slopes and cliffs are tile images; {@link #getCellAt(double, double)} finds the cell under a point of
 * the raised ground. The depth of a cell is the one of its place on the flat ground. The heights belong to the view:
 * views of the same ground are given the same ones, and the collision and path finding of the map do not see them.
 * </p>
 *
 * <p>
 * The view owns nothing and is not closed: it draws as long as its map is open. Runtime thread only, like the map; it
 * changes in the update phase and {@code render} changes nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileLayoutView
{
    /** Name of the margins, in a message. */
    private static final String MARGIN = "Render margin";
    /** Half. */
    private static final double HALF = 0.5;

    /** The map drawn. */
    private final TileMap map;
    /** The places of its cells. */
    private final TileLayout layout;
    /** The cells of the map, shared. */
    private final int[] cells;
    /** The pixels each cell is raised by, {@code null} while none is. */
    private int[] heights;
    /** Bound of the pixels a cell is raised by. */
    private int maxHeight;
    /** {@code true} if each depth line has its own layer. */
    private boolean depthSorted;

    /**
     * Creates a view.
     *
     * @param map The map to draw (never {@code null}), open.
     * @param layout The places of its cells (never {@code null}), of the same size.
     * @throws IllegalArgumentException If an argument is {@code null} or the layout is not of the size of the map.
     * @throws IllegalStateException If the map is closed.
     */
    public TileLayoutView(TileMap map, TileLayout layout)
    {
        super();

        Checks.notNull(map, "Map");
        Checks.notNull(layout, "Layout");
        if (map.getWidth() != layout.getWidth() || map.getHeight() != layout.getHeight())
        {
            throw new IllegalArgumentException("Layout not of the size of the map: "
                                               + layout.getWidth()
                                               + 'x'
                                               + layout.getHeight()
                                               + ", map "
                                               + map.getWidth()
                                               + 'x'
                                               + map.getHeight());
        }
        this.map = map;
        this.layout = layout;
        cells = map.getCells();
    }

    /**
     * Returns the map.
     *
     * @return The map drawn, owned by its creator.
     */
    public TileMap getMap()
    {
        return map;
    }

    /**
     * Returns the layout.
     *
     * @return The places of the cells.
     */
    public TileLayout getLayout()
    {
        return layout;
    }

    /**
     * Gives each depth line its own layer, or draws the map in one layer.
     *
     * @param depthSorted {@code true} for a layer by depth line, {@code false} for the layer of the map, the default.
     */
    public void setDepthSorted(boolean depthSorted)
    {
        this.depthSorted = depthSorted;
    }

    /**
     * Tells whether each depth line has its own layer.
     *
     * @return {@code true} if they have, {@code false} by default.
     */
    public boolean isDepthSorted()
    {
        return depthSorted;
    }

    /**
     * Returns the number of layers of a sorted view, those of its tiles and those left for the objects between them.
     *
     * @return The number of layers from the one of the map, which {@link #getLayerAt(double)} stays in.
     */
    public int getLayerCount()
    {
        return 2 * layout.getLineCount() + 1;
    }

    /**
     * Returns the layer to draw an object in, among the tiles of a sorted view: before the tiles whose center is
     * farther than the object or at its place, behind the nearer ones.
     *
     * @param py The vertical position of the object on the ground, its feet, in map pixels, Y up, without the height it
     *            is raised by (any value).
     * @return The layer, from the one of the map.
     * @throws IllegalStateException If the map is closed.
     */
    public int getLayerAt(double py)
    {
        final int count = layout.getLineCount();
        final double line = Math.ceil((py - layout.getCellHeight() * HALF) / layout.getLineSpacing());
        final int nearer = (int) Math.clamp(line, 0.0, count);
        return map.getLayer() + 2 * (count - nearer);
    }

    /**
     * Raises the tile of a cell, in the update phase.
     *
     * @param tx The column.
     * @param ty The row.
     * @param pixels The pixels its image is drawn higher by (zero or positive).
     * @throws IllegalArgumentException If the height is negative; nothing is changed.
     * @throws IndexOutOfBoundsException If the cell is outside the map; nothing is changed.
     */
    public void setHeight(int tx, int ty, int pixels)
    {
        layout.checkCell(tx, ty);
        Checks.notNegative(pixels, "Height");
        if (heights == null)
        {
            heights = new int[cells.length];
        }
        heights[layout.toCell(tx, ty)] = pixels;
        maxHeight = Math.max(maxHeight, pixels);
    }

    /**
     * Returns the height of a cell.
     *
     * @param tx The column.
     * @param ty The row.
     * @return The pixels its tile is raised by, {@code 0} by default.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     */
    public int getHeight(int tx, int ty)
    {
        layout.checkCell(tx, ty);
        return heightOf(layout.toCell(tx, ty));
    }

    /**
     * Returns the cell under a point of the ground as drawn, raised cells included: the nearest one whose shape, raised
     * by its height, holds the point. The images are not looked at: the front of a cliff and a building belong to the
     * cells behind them.
     *
     * @param px The horizontal position, in map pixels (any value).
     * @param py The vertical position, in map pixels, Y up (any value).
     * @return The cell, read by {@link TileLayout#getColumn(int)} and {@link TileLayout#getRow(int)},
     *         {@link TileLayout#NONE} if none.
     */
    public int getCellAt(double px, double py)
    {
        int cell = TileLayout.NONE;
        if (maxHeight == 0)
        {
            cell = layout.getCellAt(px, py);
        }
        else
        {
            final int spacing = layout.getLineSpacing();
            final int last = clampLine(Math.floor(py / spacing));
            int line = clampLine(Math.floor((py - maxHeight - layout.getCellHeight()) / spacing));
            while (cell == TileLayout.NONE && line <= last)
            {
                cell = getRaisedCell(line, px, py);
                line++;
            }
        }
        return cell;
    }

    /**
     * Adds the render commands of the tiles whose image is in a visible rectangle of the drawn map, and of the cells
     * raised over it whose ground is in it, in the render phase, as
     * {@link TileMap#render(CommandBuffer, int, int, int, int)} does for squares: the bottom-left corner of the
     * rectangle is drawn at the bottom-left of the current viewport. The cost depends on the rectangle, never on the
     * size of the map, and nothing is allocated unless the buffer grows.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param x The left edge of the visible rectangle, in map pixels (any value).
     * @param y The bottom edge of the visible rectangle, in map pixels, Y up (any value).
     * @param width The width of the visible rectangle in pixels, usually the viewport width (positive).
     * @param height The height of the visible rectangle in pixels, usually the viewport height (positive).
     * @throws IllegalArgumentException If {@code commands} is {@code null} or a size is not positive; nothing is
     *             added.
     * @throws IllegalStateException If the map is closed, or if its normal map or the index map of its raster is
     *             released or its line palette closed; nothing is added.
     */
    public void render(CommandBuffer commands, int x, int y, int width, int height)
    {
        render(commands, x, y, width, height, 0, 0);
    }

    /**
     * Adds the render commands of the tiles of a visible rectangle and of a margin around it, for a view that is
     * turned, as {@link TileMap#render(CommandBuffer, int, int, int, int, int, int)} does.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param x The left edge of the visible rectangle, in map pixels (any value).
     * @param y The bottom edge of the visible rectangle, in map pixels, Y up (any value).
     * @param width The width of the visible rectangle in pixels, usually the viewport width (positive).
     * @param height The height of the visible rectangle in pixels, usually the viewport height (positive).
     * @param marginX The pixels also covered on the left and on the right of the rectangle, zero or positive.
     * @param marginY The pixels also covered under and over the rectangle, zero or positive.
     * @throws IllegalArgumentException If {@code commands} is {@code null}, a size is not positive or a margin is
     *             negative; nothing is added.
     * @throws IllegalStateException If the map is closed, or if its normal map or the index map of its raster is
     *             released or its line palette closed; nothing is added.
     */
    public void render(CommandBuffer commands, int x, int y, int width, int height, int marginX, int marginY)
    {
        Checks.notNull(commands, "Commands");
        Checks.positive(width, "Render width");
        Checks.positive(height, "Render height");
        Checks.notNegative(marginX, MARGIN);
        Checks.notNegative(marginY, MARGIN);
        final int tileHeight = map.getTileHeight();
        final int offsetY = map.getTileset().getImageOffsetY();
        final long left = (long) map.getTileset().getImageOffsetX() - x;
        final long viewTop = (long) y + height - offsetY;
        final long spacing = layout.getLineSpacing();
        final long bottom = (long) y - marginY - offsetY - maxHeight - tileHeight;
        final long first = Math.max(0L, Math.floorDiv(bottom, spacing) + 1L);
        final long last = Math.min(layout.getLineCount() - 1L, Math.floorDiv(viewTop + marginY - 1L, spacing));
        for (long line = last; line >= first; line--)
        {
            renderLine(commands,
                       (int) line,
                       left + layout.getLineLeft((int) line),
                       viewTop - line * spacing - tileHeight,
                       -marginX,
                       (long) width + marginX,
                       (long) height + marginY);
        }
    }

    /**
     * Adds the render commands of the cells of a depth line that are in view.
     *
     * @param commands The command buffer of the frame.
     * @param line The line.
     * @param left The left edge of its first cell, relative to the viewport.
     * @param top The top edge of its images on the flat ground, relative to the viewport, Y down.
     * @param viewLeft The left edge of the visible part, relative to the viewport.
     * @param viewRight The right edge of the visible part, relative to the viewport.
     * @param viewBottom The bottom edge of the visible part, relative to the viewport, Y down.
     */
    private void renderLine(CommandBuffer commands,
                            int line,
                            long left,
                            long top,
                            long viewLeft,
                            long viewRight,
                            long viewBottom)
    {
        final int layer = map.getLayer() + (depthSorted ? 2 * (layout.getLineCount() - line) - 1 : 0);
        final long advance = layout.getLineAdvance();
        final long first = Math.max(0L, Math.floorDiv(viewLeft - left - map.getTileWidth(), advance) + 1L);
        final long last = Math.min(layout.getLineLength(line) - 1L, Math.floorDiv(viewRight - left - 1L, advance));
        final int start = layout.getLineStart(line);
        final int step = layout.getLineStep();
        for (long i = first; i <= last; i++)
        {
            final int index = start + (int) i * step;
            final long cellTop = top - heightOf(index);
            if (cells[index] != TileMap.EMPTY && cellTop < viewBottom)
            {
                renderCell(commands, index, left + i * advance, cellTop, layer);
            }
        }
    }

    /**
     * Adds the render command of a non-empty cell at a place: the entry {@link TileMap#renderRow} adds, in a given
     * layer.
     *
     * @param commands The command buffer of the frame.
     * @param index The index of the cell, not empty.
     * @param screenX The horizontal position of the left edge of the tile, relative to the viewport.
     * @param screenY The vertical position of the top edge of the tile, relative to the viewport, Y down.
     * @param entryLayer The layer of the entry.
     */
    private void renderCell(CommandBuffer commands, int index, long screenX, long screenY, int entryLayer)
    {
        final Tileset tileset = map.getTileset();
        final SpriteSheet sheet = tileset.getSheet();
        final int cell = map.getCells()[index];
        final int tile = tileset.getFrames()[cell & TileCells.TILE_MASK];
        final Image normals = map.getNormalMap();
        final IndexMap slots = map.getIndexMap();
        final LinePalette colors = map.getLinePalette();
        final int width = map.getTileWidth();
        final int height = map.getTileHeight();
        commands.add(sheet.getImage().getTexture(), sheet.getCellX(tile), sheet.getCellY(tile), width, height)
                .position((float) screenX, (float) screenY)
                .layer(entryLayer)
                .normalMap(normals == null ? CommandBuffer.NO_NORMAL_MAP : normals.getTexture())
                .raster(slots == null ? CommandBuffer.NO_RASTER : slots.getHandle(),
                        colors == null ? CommandBuffer.NO_RASTER : colors.getHandle());
        if (cell > TileCells.TILE_MASK)
        {
            TileCells.orient(commands, cell >>> TileCells.ORIENTATION_SHIFT, screenX, screenY, width, height);
        }
    }

    /**
     * Returns the cell of a depth line whose raised shape holds a point.
     *
     * @param line The line.
     * @param px The horizontal position, in map pixels.
     * @param py The vertical position, in map pixels.
     * @return The cell, {@link TileLayout#NONE} if none.
     */
    private int getRaisedCell(int line, double px, double py)
    {
        final double place = Math.floor((px - layout.getLineLeft(line)) / layout.getLineAdvance());
        int found = TileLayout.NONE;
        if (place >= 0.0 && place < layout.getLineLength(line))
        {
            final int cell = layout.getLineStart(line) + (int) place * layout.getLineStep();
            if (layout.getCellAt(px, py - heightOf(cell)) == cell)
            {
                found = cell;
            }
        }
        return found;
    }

    /**
     * Returns the height of a cell.
     *
     * @param cell The index of the cell.
     * @return The pixels it is raised by.
     */
    private int heightOf(int cell)
    {
        return heights == null ? 0 : heights[cell];
    }

    /**
     * Returns the nearest line of the layout.
     *
     * @param line The line, any value.
     * @return The line, inside the layout.
     */
    private int clampLine(double line)
    {
        return (int) Math.clamp(line, 0.0, layout.getLineCount() - 1.0);
    }
}
