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
package com.b3dgs.lionengine.editor.swing;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * The tile tools of the level tab (level-format.md "The level tab", decisions 22 and 23, ADR-0389): a gesture on the
 * cells of a tile layer, from the press to the release of the left button, which becomes one group of the level
 * document.
 *
 * <p>
 * {@link LevelTool#PAINT} and {@link LevelTool#ERASE} take each cell of the level the pointer crosses, a line of cells
 * between two positions of a drag so that a fast drag leaves no gap; {@link LevelTool#FILL} takes the rectangle of
 * cells from the press to the last position, cut to the level; {@link LevelTool#PICK} selects in the palette the tile
 * and the orientation of the cell pressed, nothing for an empty cell. At the release the cells become the group of
 * {@link LevelEdits#setCells(int, List)}: the selected tile with its orientation, or an empty cell; with the
 * auto-tiling of the palette on, every cell the map's own rules change ({@link AutoTiledCells}). Cells are given by
 * column and row from the bottom-left of the level, any value: those outside the level are left out. Thread: the Swing
 * event thread.
 * </p>
 */
final class TilePainter implements LevelGesture
{
    /** No layer: no gesture. */
    private static final int NO_LAYER = -1;

    /** The view of the level. */
    private final LevelPreview preview;
    /** The palette: the tile, its orientation and the auto-tiling. */
    private final TilePalette palette;
    /** Applies the group of a gesture. */
    private final Predicate<LevelEdit> post;
    /** The cells of a paint or an erase, in the order the pointer crossed them. */
    private final Set<Spot> stroke = new LinkedHashSet<>();
    /** The tool of the gesture, {@code null} if none. */
    private LevelTool tool;
    /** The index of the layer of the gesture. */
    private int layer = NO_LAYER;
    /** The cell pressed. */
    private Point start;
    /** The last cell of the gesture. */
    private Point end;

    /**
     * Creates the tools.
     *
     * @param preview The view of the level (never {@code null}).
     * @param palette The palette (never {@code null}).
     * @param post Applies the group of a gesture, {@code true} if the document took it (never {@code null}).
     */
    TilePainter(LevelPreview preview, TilePalette palette, Predicate<LevelEdit> post)
    {
        super();

        this.preview = preview;
        this.palette = palette;
        this.post = post;
    }

    /**
     * Starts a gesture on a cell of a tile layer, the gesture in progress dropped: a paint, an erase or a fill starts
     * there; a pick selects the tile of the cell in the palette.
     *
     * @param press The pointer.
     * @return {@code true} if a gesture started or a tile was picked, {@code false} for a cell outside the level, a
     *         layer that is not a tile layer shown, or an empty cell picked.
     */
    @Override
    public boolean press(LevelPress press)
    {
        cancel();
        final TileLayer tiles = getTiles(press.layer());
        final Point cell = press.cell();
        boolean done = false;
        if (tiles != null && isInside(tiles, cell.x, cell.y))
        {
            if (press.tool() == LevelTool.PICK)
            {
                done = pick(tiles, cell.x, cell.y);
            }
            else
            {
                begin(press.tool(), press.layer(), new Point(cell));
                done = true;
            }
        }
        return done;
    }

    /**
     * Continues the gesture to a cell: the cells crossed since the last one for a paint or an erase, the corner of the
     * rectangle for a fill; nothing without a gesture.
     *
     * @param press The pointer.
     */
    @Override
    public void drag(LevelPress press)
    {
        final TileLayer tiles = getTiles(layer);
        if (tool != null && tiles != null)
        {
            if (tool != LevelTool.FILL)
            {
                line(tiles, press.cell().x, press.cell().y);
            }
            end = new Point(press.cell());
        }
    }

    /**
     * Ends the gesture: its cells become one group. With the auto-tiling, the group sets the cells the rules change
     * from the map, through the map's own {@code place} and {@code destroy}.
     *
     * @param press The pointer.
     * @return {@code true} if the group was applied, {@code false} when no cell changes or the document refuses it (the
     *         selected tile is not a tile of the tileset).
     */
    @Override
    public boolean release(LevelPress press)
    {
        final TileLayer tiles = getTiles(layer);
        final int released = layer;
        final Rectangle area = getFill();
        List<LevelEdits.Cell> cells = List.of();
        if (area != null)
        {
            cells = fillCells(area);
        }
        else if (tool != null && tiles != null)
        {
            cells = strokeCells();
        }
        cancel();
        final List<LevelEdits.Cell> gesture = cells;
        boolean applied = false;
        if (!gesture.isEmpty())
        {
            final TileMap map = palette.isAutoTiling() ? preview.getMap(released) : null;
            applied = post.test(edits -> setCells(edits,
                                                  released,
                                                  map == null ? gesture : AutoTiledCells.of(map, tiles, gesture)));
        }
        return applied;
    }

    /**
     * Drops the gesture in progress.
     */
    @Override
    public void cancel()
    {
        tool = null;
        layer = NO_LAYER;
        start = null;
        end = null;
        stroke.clear();
    }

    /**
     * Tells whether a gesture is in progress.
     *
     * @return {@code true} from the press of a paint, an erase or a fill to its release.
     */
    @Override
    public boolean isActive()
    {
        return tool != null;
    }

    /**
     * Returns the cells of the paint or the erase in progress.
     *
     * @return The cells, in the order the pointer crossed them; a new list, empty without such a gesture.
     */
    List<Point> getStroke()
    {
        final List<Point> cells = new ArrayList<>(stroke.size());
        for (final Spot cell : stroke)
        {
            cells.add(new Point(cell.x(), cell.y()));
        }
        return cells;
    }

    /**
     * Returns the rectangle of the fill in progress.
     *
     * @return The rectangle of cells, from its bottom-left cell, cut to the level; {@code null} without a fill.
     */
    Rectangle getFill()
    {
        final TileLayer tiles = getTiles(layer);
        Rectangle fill = null;
        if (tool == LevelTool.FILL && tiles != null)
        {
            final int lowX = Math.min(start.x, end.x);
            final int lowY = Math.min(start.y, end.y);
            final int highX = Math.max(start.x, end.x);
            final int highY = Math.max(start.y, end.y);
            final int left = Math.max(0, lowX);
            final int bottom = Math.max(0, lowY);
            final int right = Math.min(tiles.width() - 1, highX);
            final int top = Math.min(tiles.height() - 1, highY);
            fill = new Rectangle(left, bottom, right - left + 1, top - bottom + 1);
        }
        return fill;
    }

    /**
     * Returns a tile layer of the level shown, drawn by a map of the view.
     *
     * @param index The index of the layer.
     * @return The layer, {@code null} for an object layer, an index outside the layers or no level shown.
     */
    private TileLayer getTiles(int index)
    {
        final Level level = preview.getLevel();
        TileLayer found = null;
        if (level != null
            && index >= 0
            && index < level.layers().size()
            && level.layers().get(index) instanceof final TileLayer tiles)
        {
            found = tiles;
        }
        return found;
    }

    /**
     * Starts a paint, an erase or a fill.
     *
     * @param pressed The tool.
     * @param tileLayer The index of the layer.
     * @param cell The cell pressed.
     */
    private void begin(LevelTool pressed, int tileLayer, Point cell)
    {
        tool = pressed;
        layer = tileLayer;
        start = cell;
        end = cell;
        if (pressed != LevelTool.FILL)
        {
            stroke.add(new Spot(cell.x, cell.y));
        }
    }

    /**
     * Selects the tile and the orientation of a cell in the palette.
     *
     * @param tiles The layer.
     * @param tx The column.
     * @param ty The row.
     * @return {@code true} if the cell holds a tile.
     */
    private boolean pick(TileLayer tiles, int tx, int ty)
    {
        final int tile = tiles.getTile(tx, ty);
        final boolean picked = tile != TileMap.EMPTY;
        if (picked)
        {
            palette.select(tile, tiles.getOrientation(tx, ty));
        }
        return picked;
    }

    /**
     * Adds the cells of the line from the last cell to a cell, the last excluded, the cell included.
     *
     * @param tiles The layer.
     * @param toX The column of the end of the line.
     * @param toY The row of the end of the line.
     */
    private void line(TileLayer tiles, int toX, int toY)
    {
        int x = end.x;
        int y = end.y;
        final int dx = Math.abs(toX - x);
        final int dy = -Math.abs(toY - y);
        final int stepX = x < toX ? 1 : -1;
        final int stepY = y < toY ? 1 : -1;
        int error = dx + dy;
        while (x != toX || y != toY)
        {
            final int doubled = 2 * error;
            if (doubled >= dy)
            {
                error += dy;
                x += stepX;
            }
            if (doubled <= dx)
            {
                error += dx;
                y += stepY;
            }
            if (isInside(tiles, x, y))
            {
                stroke.add(new Spot(x, y));
            }
        }
    }

    /**
     * Returns the cells of the paint or the erase.
     *
     * @return The cells, with the selected tile and orientation, or empty for an erase.
     */
    private List<LevelEdits.Cell> strokeCells()
    {
        final boolean erase = tool == LevelTool.ERASE;
        final int tile = erase ? TileMap.EMPTY : palette.getTile();
        final int orientation = erase ? TileOrientation.NONE : palette.getOrientation();
        final List<LevelEdits.Cell> cells = new ArrayList<>(stroke.size());
        for (final Spot cell : stroke)
        {
            cells.add(new LevelEdits.Cell(cell.x(), cell.y(), tile, orientation));
        }
        return cells;
    }

    /**
     * Returns the cells of the fill.
     *
     * @param area The rectangle of the fill, cut to the level ({@link #getFill()}).
     * @return The cells of the rectangle, by rows from the bottom, with the selected tile and orientation.
     */
    private List<LevelEdits.Cell> fillCells(Rectangle area)
    {
        final int tile = palette.getTile();
        final int orientation = palette.getOrientation();
        final List<LevelEdits.Cell> cells = new ArrayList<>(area.width * area.height);
        for (int ty = area.y; ty < area.y + area.height; ty++)
        {
            for (int tx = area.x; tx < area.x + area.width; tx++)
            {
                cells.add(new LevelEdits.Cell(tx, ty, tile, orientation));
            }
        }
        return cells;
    }

    /**
     * Returns the group setting cells of a tile layer.
     *
     * @param edits The groups of the level document.
     * @param tileLayer The index of the layer.
     * @param cells The cells.
     * @return The group, {@code null} without cells.
     */
    private static OperationGroup setCells(LevelEdits edits, int tileLayer, List<LevelEdits.Cell> cells)
    {
        return cells.isEmpty() ? null : edits.setCells(tileLayer, cells);
    }

    /**
     * Tells whether a cell is in the level.
     *
     * @param tiles The layer, of the size of the level.
     * @param tx The column.
     * @param ty The row.
     * @return {@code true} if inside.
     */
    private static boolean isInside(TileLayer tiles, int tx, int ty)
    {
        final boolean column = tx >= 0 && tx < tiles.width();
        return column && ty >= 0 && ty < tiles.height();
    }

    /**
     * A cell of a paint or an erase.
     *
     * @param x The column, from the left of the level.
     * @param y The row, from the bottom of the level.
     */
    private record Spot(int x, int y)
    {
        // Data only.
    }
}
