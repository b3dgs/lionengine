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
package com.b3dgs.lionengine.edit.level;

import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.tilemap.TileHeights;

/**
 * The groups of the heights of the ground of a level whose grid is not square (REQ-MAP-030, ADR-0617): the
 * {@code replace} of each row a gesture changes, the member {@code heights} added with the first height, and its rows
 * cut or filled with cells that are not raised when the level is resized, each with the {@code test} of the old value
 * it replaces.
 */
final class HeightEdits
{
    /** Pointer of the heights. */
    private static final JsonPointer HEIGHTS = JsonPointer.ROOT.child(LevelJson.HEIGHTS);
    /** Pointer of the rows of the heights. */
    private static final JsonPointer ROWS = HEIGHTS.child(LevelJson.ROWS);
    /** Pointer of the grid. */
    private static final JsonPointer GRID = JsonPointer.ROOT.child("grid");

    /**
     * Returns the group that sets the heights of cells.
     *
     * @param root The root of the level document.
     * @param level The level, read from the root.
     * @param cells The heights of the cells (never {@code null}, at least one, no {@code null}).
     * @param label The label of the group.
     * @return The group.
     * @throws IllegalArgumentException If the grid is square, the heights are {@code null}, empty or hold
     *             {@code null}, a cell is outside the level, or a height is negative or too large.
     */
    static OperationGroup setHeights(JsonObject root, Level level, List<LevelEdits.Height> cells, String label)
    {
        if (level.grid().isSquare())
        {
            throw new IllegalArgumentException("No heights of the ground on a square grid");
        }
        if (cells == null || cells.isEmpty())
        {
            throw new IllegalArgumentException("A gesture sets the height of one cell at least");
        }
        final TileHeights old = level.heights();
        final int width = level.width();
        final int[] steps = resized(old, width, level.height());
        final boolean[] touched = new boolean[level.height()];
        for (int i = 0; i < cells.size(); i++)
        {
            final LevelEdits.Height cell = check(cells.get(i), level);
            steps[cell.ty() * width + cell.tx()] = cell.steps();
            touched[cell.ty()] = true;
        }
        final int step = old == null ? level.grid().cellHeight() / 2 : old.getStep();
        final TileHeights heights = new TileHeights(width, level.height(), step, steps);
        final GroupBuilder builder = new GroupBuilder(root);
        if (old != null)
        {
            setRows(builder,
                    LevelJson.writtenHeights(level.grid(), old),
                    LevelJson.writtenHeights(level.grid(), heights),
                    touched);
        }
        else
        {
            builder.test(GRID);
            if (heights.getMaxPixels() > 0)
            {
                builder.add(HEIGHTS, LevelJson.writtenHeights(level.grid(), heights));
            }
        }
        return builder.build(label);
    }

    /**
     * Adds the operation of the heights of a resized level, none for a flat ground.
     *
     * @param builder The builder of the resize.
     * @param level The level before.
     * @param width The new width, in tiles.
     * @param height The new height, in tiles.
     */
    static void resize(GroupBuilder builder, Level level, int width, int height)
    {
        final TileHeights old = level.heights();
        if (old != null)
        {
            final TileHeights heights = new TileHeights(width, height, old.getStep(), resized(old, width, height));
            builder.replace(ROWS, LevelJson.writtenHeights(level.grid(), heights).get(LevelJson.ROWS));
        }
    }

    /**
     * Adds the test of each row touched, then its {@code replace} when its text changes.
     *
     * @param builder The builder.
     * @param former The former heights, as written.
     * @param written The new heights, as written.
     * @param touched The rows the gesture touched.
     */
    private static void setRows(GroupBuilder builder, JsonObject former, JsonObject written, boolean[] touched)
    {
        final JsonArray before = new Configuration(former).getArray(LevelJson.ROWS);
        final JsonArray rows = new Configuration(written).getArray(LevelJson.ROWS);
        for (int ty = 0; ty < touched.length; ty++)
        {
            if (touched[ty])
            {
                final JsonPointer pointer = ROWS.child(ty);
                final String text = rows.get(ty).asString();
                if (text.equals(before.get(ty).asString()))
                {
                    builder.test(pointer);
                }
                else
                {
                    builder.replace(pointer, text);
                }
            }
        }
    }

    /**
     * Returns the steps of a ground cut or filled to a size, anchored at its bottom-left corner.
     *
     * @param old The heights, {@code null} for a flat ground.
     * @param width The width, in tiles.
     * @param height The height, in tiles.
     * @return The steps, row after row from the bottom.
     */
    private static int[] resized(TileHeights old, int width, int height)
    {
        final int[] steps = new int[width * height];
        if (old != null)
        {
            for (int ty = 0; ty < Math.min(height, old.getHeight()); ty++)
            {
                for (int tx = 0; tx < Math.min(width, old.getWidth()); tx++)
                {
                    steps[ty * width + tx] = old.getSteps(tx, ty);
                }
            }
        }
        return steps;
    }

    /**
     * Checks the height of a cell.
     *
     * @param cell The height of the cell.
     * @param level The level.
     * @return The height.
     * @throws IllegalArgumentException If {@code null}, or the cell is outside the level.
     */
    private static LevelEdits.Height check(LevelEdits.Height cell, Level level)
    {
        Checks.notNull(cell, "Height");
        if (cell.tx() < 0 || cell.tx() >= level.width() || cell.ty() < 0 || cell.ty() >= level.height())
        {
            throw new IllegalArgumentException("Cell outside the level: " + cell.tx() + ", " + cell.ty());
        }
        return cell;
    }

    /**
     * Private constructor.
     */
    private HeightEdits()
    {
        throw new UnsupportedOperationException();
    }
}
