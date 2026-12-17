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
package com.b3dgs.lionengine.edit.live;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.TileLayer;

/**
 * The groups of the cells of a level document (ADR-0382): the cells of a tile layer set, a {@code replace} of each row
 * they change; the level resized from its bottom-left corner, the rows of every tile layer cut or filled with empty
 * cells. Each row is written by the writer of {@code level} from the model of the row, so a row keeps the encoding of
 * the level file.
 */
final class TileEdits
{
    /** Tile of an empty cell, the value of {@code TileMap.EMPTY} the model of a level takes. */
    private static final int EMPTY = -1;
    /** Member of the width of a level. */
    private static final String WIDTH = "/width";
    /** Member of the height of a level. */
    private static final String HEIGHT = "/height";
    /** Error start: a cell outside its layer. */
    private static final String ERROR_CELL = "Cell outside the layer: ";

    /**
     * Returns the group that sets cells of a tile layer.
     *
     * @param root The root of the document.
     * @param index The index of the tile layer.
     * @param layer The tile layer, read from the root.
     * @param cells The cells, a later cell of the same place winning.
     * @param label The label of the group.
     * @return The group: the test of each row touched, then the {@code replace} of the rows that change.
     * @throws IllegalArgumentException If the cells are {@code null}, empty or hold {@code null}, a cell is outside
     *             the layer, or a tile or an orientation is not valid.
     */
    static OperationGroup setCells(JsonObject root,
                                   int index,
                                   TileLayer layer,
                                   List<LevelEdits.Cell> cells,
                                   String label)
    {
        if (cells == null || cells.isEmpty())
        {
            throw new IllegalArgumentException("A gesture sets one cell at least");
        }
        final LevelEdits.Cell[] sorted = new LevelEdits.Cell[cells.size()];
        for (int i = 0; i < sorted.length; i++)
        {
            sorted[i] = check(cells.get(i), layer);
        }
        Arrays.sort(sorted, Comparator.comparingInt(LevelEdits.Cell::ty));
        final GroupBuilder builder = new GroupBuilder(root);
        final String rows = rows(index);
        int start = 0;
        while (start < sorted.length)
        {
            int end = start + 1;
            while (end < sorted.length && sorted[end].ty() == sorted[start].ty())
            {
                end++;
            }
            setRow(builder, rows, layer, Arrays.copyOfRange(sorted, start, end));
            start = end;
        }
        return builder.build(label);
    }

    /**
     * Returns the group that resizes a level from its bottom-left corner.
     *
     * @param root The root of the document.
     * @param level The level, read from the root.
     * @param width The new width, in tiles.
     * @param height The new height, in tiles.
     * @param label The label of the group.
     * @return The group: the size and the rows of each tile layer, each tested then replaced when it changes.
     * @throws IllegalArgumentException If a dimension is below {@code 1}, or a layer would have more than
     *             {@link Integer#MAX_VALUE} cells.
     */
    static OperationGroup resize(JsonObject root, Level level, int width, int height, String label)
    {
        if (width < 1 || height < 1 || (long) width * height > Integer.MAX_VALUE)
        {
            throw new IllegalArgumentException("Invalid size of a level: " + width + " x " + height);
        }
        final GroupBuilder builder = new GroupBuilder(root);
        size(builder, WIDTH, level.width(), width);
        size(builder, HEIGHT, level.height(), height);
        if (width != level.width() || height != level.height())
        {
            final List<LevelLayer> layers = level.layers();
            final int count = layers.size();
            for (int i = 0; i < count; i++)
            {
                if (layers.get(i) instanceof final TileLayer tiles)
                {
                    final TileLayer resized = resized(tiles, width, height);
                    builder.replace(rows(i), LevelJson.writtenRows(resized));
                    resizeMarks(builder, i, resized);
                }
            }
        }
        return builder.build(label);
    }

    /**
     * Adds the operation of the marks of a resized tile layer: the rows replaced, removed when no cell keeps a mark,
     * added when the layer had none (REQ-MAP-023).
     *
     * @param builder The builder.
     * @param index The index of the layer.
     * @param resized The layer resized, with its marks.
     */
    private static void resizeMarks(GroupBuilder builder, int index, TileLayer resized)
    {
        final String pointer = member(index, LevelJson.MARKS);
        final JsonValue written = LevelJson.writtenMarks(resized);
        final boolean had = builder.find(pointer) != null;
        if (written != null)
        {
            if (had)
            {
                builder.replace(pointer, written);
            }
            else
            {
                builder.add(pointer, written);
            }
        }
        else if (had)
        {
            builder.remove(pointer);
        }
    }

    /**
     * Returns the pointer of a member of a layer.
     *
     * @param index The index of the layer.
     * @param member The member.
     * @return The pointer.
     */
    private static String member(int index, String member)
    {
        return GroupBuilder.below(GroupBuilder.below("", LevelJson.LAYERS), Integer.toString(index)) + '/' + member;
    }

    /**
     * Returns the pointer of the rows of a tile layer.
     *
     * @param index The index of the layer.
     * @return The pointer.
     */
    private static String rows(int index)
    {
        return member(index, LevelJson.ROWS);
    }

    /**
     * Checks a cell.
     *
     * @param cell The cell.
     * @param layer The layer.
     * @return The cell.
     * @throws IllegalArgumentException If the cell is {@code null} or outside the layer.
     */
    private static LevelEdits.Cell check(LevelEdits.Cell cell, TileLayer layer)
    {
        if (cell == null)
        {
            throw new IllegalArgumentException("Cell must not be null");
        }
        if (cell.tx() < 0 || cell.tx() >= layer.width() || cell.ty() < 0 || cell.ty() >= layer.height())
        {
            throw new IllegalArgumentException(ERROR_CELL + cell.tx() + ", " + cell.ty());
        }
        return cell;
    }

    /**
     * Adds the test of a row, and its {@code replace} when the cells change it.
     *
     * @param builder The builder.
     * @param rows The pointer of the rows of the layer.
     * @param layer The layer.
     * @param cells The cells of the row, in order.
     * @throws IllegalArgumentException If a tile or an orientation is not valid.
     */
    private static void setRow(GroupBuilder builder, String rows, TileLayer layer, LevelEdits.Cell[] cells)
    {
        final int width = layer.width();
        final int ty = cells[0].ty();
        final int[] tiles = new int[width];
        final int[] orientations = new int[width];
        for (int tx = 0; tx < width; tx++)
        {
            tiles[tx] = layer.getTile(tx, ty);
            orientations[tx] = layer.getOrientation(tx, ty);
        }
        for (final LevelEdits.Cell cell : cells)
        {
            tiles[cell.tx()] = cell.tile();
            orientations[cell.tx()] = cell.orientation();
        }
        final TileLayer row = new TileLayer(layer.name(), layer.tileset(), width, 1, tiles, orientations);
        final JsonValue text = LevelJson.writtenRows(row).get(0);
        final String pointer = GroupBuilder.below(rows, Integer.toString(ty));
        if (text.asString().equals(builder.find(pointer).asString()))
        {
            builder.test(pointer);
        }
        else
        {
            builder.replace(pointer, text);
        }
    }

    /**
     * Adds the test of a dimension of the level, and its {@code replace} when it changes.
     *
     * @param builder The builder.
     * @param pointer The pointer of the dimension.
     * @param old The dimension of the level.
     * @param value The new dimension.
     */
    private static void size(GroupBuilder builder, String pointer, int old, int value)
    {
        if (old == value)
        {
            builder.test(pointer);
        }
        else
        {
            builder.replace(pointer, value);
        }
    }

    /**
     * Returns a tile layer resized from its bottom-left corner.
     *
     * @param layer The layer.
     * @param width The new width.
     * @param height The new height.
     * @return The layer of the new size, its cells and marks kept where both sizes have them, empty elsewhere.
     */
    private static TileLayer resized(TileLayer layer, int width, int height)
    {
        final int[] tiles = new int[width * height];
        final int[] orientations = new int[width * height];
        final int[] marks = new int[width * height];
        Arrays.fill(tiles, EMPTY);
        final int columns = Math.min(width, layer.width());
        final int lines = Math.min(height, layer.height());
        for (int ty = 0; ty < lines; ty++)
        {
            for (int tx = 0; tx < columns; tx++)
            {
                tiles[ty * width + tx] = layer.getTile(tx, ty);
                orientations[ty * width + tx] = layer.getOrientation(tx, ty);
                marks[ty * width + tx] = layer.getMarks(tx, ty);
            }
        }
        return new TileLayer(layer.name(), layer.tileset(), width, height, tiles, orientations, marks);
    }

    /**
     * Private constructor.
     */
    private TileEdits()
    {
        throw new UnsupportedOperationException();
    }
}
