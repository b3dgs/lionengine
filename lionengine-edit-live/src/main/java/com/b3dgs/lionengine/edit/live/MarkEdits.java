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

import java.util.List;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.level.TileLayer;

/**
 * The group of the marks of cells of a tile layer set by a gesture of the level tab (REQ-EDIT-015, ADR-0436): the
 * {@code replace} of each marks row the gesture changes, the member {@code marks} added with the first mark of the
 * layer and removed with its last (REQ-MAP-023, ADR-0424), each with the {@code test} of the old value it replaces.
 */
final class MarkEdits
{
    /** Member of the name of a layer. */
    private static final String NAME = "name";

    /**
     * Returns the group that sets the marks of cells.
     *
     * @param root The root of the level document.
     * @param index The index of the tile layer.
     * @param layer The tile layer.
     * @param marks The marks of the cells (never {@code null}, at least one, no {@code null}).
     * @param label The label of the group.
     * @return The group.
     * @throws IllegalArgumentException If the marks are {@code null}, empty or hold {@code null}, or a cell is outside
     *             the layer.
     */
    static OperationGroup setMarks(JsonObject root,
                                   int index,
                                   TileLayer layer,
                                   List<LevelEdits.Mark> marks,
                                   String label)
    {
        if (marks == null || marks.isEmpty())
        {
            throw new IllegalArgumentException("A gesture sets the marks of one cell at least");
        }
        final int width = layer.width();
        final int height = layer.height();
        final int[] values = new int[width * height];
        for (int ty = 0; ty < height; ty++)
        {
            for (int tx = 0; tx < width; tx++)
            {
                values[ty * width + tx] = layer.getMarks(tx, ty);
            }
        }
        final boolean[] touched = new boolean[height];
        for (int i = 0; i < marks.size(); i++)
        {
            final LevelEdits.Mark mark = check(marks.get(i), layer);
            values[mark.ty() * width + mark.tx()] = mark.marks();
            touched[mark.ty()] = true;
        }
        final TileLayer marked = new TileLayer(layer.name(),
                                               layer.tileset(),
                                               width,
                                               height,
                                               cells(layer, true),
                                               cells(layer, false),
                                               values);
        final GroupBuilder builder = new GroupBuilder(root);
        final String layerPointer = GroupBuilder.below(GroupBuilder.below("", LevelJson.LAYERS),
                                                       Integer.toString(index));
        final String member = GroupBuilder.below(layerPointer, LevelJson.MARKS);
        final JsonArray written = LevelJson.writtenMarks(marked);
        if (layer.hasMarks() && written != null)
        {
            setRows(builder, member, written, touched);
        }
        else if (written != null)
        {
            builder.test(GroupBuilder.below(layerPointer, NAME));
            builder.add(member, written);
        }
        else if (layer.hasMarks())
        {
            builder.remove(member);
        }
        else
        {
            builder.test(GroupBuilder.below(layerPointer, NAME));
        }
        return builder.build(label);
    }

    /**
     * Adds the test of each row touched, then its {@code replace} when its text changes.
     *
     * @param builder The builder.
     * @param member The pointer of the member {@code marks}.
     * @param written The new rows, from the bottom.
     * @param touched The rows the gesture touched.
     */
    private static void setRows(GroupBuilder builder, String member, JsonArray written, boolean[] touched)
    {
        for (int ty = 0; ty < touched.length; ty++)
        {
            if (touched[ty])
            {
                final String pointer = GroupBuilder.below(member, Integer.toString(ty));
                final String text = written.get(ty).asString();
                if (text.equals(builder.find(pointer).asString()))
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
     * Returns the tiles or the orientations of the cells of a layer.
     *
     * @param layer The layer.
     * @param tiles {@code true} for the tiles, {@code false} for the orientations.
     * @return The values, row after row from the bottom.
     */
    private static int[] cells(TileLayer layer, boolean tiles)
    {
        final int width = layer.width();
        final int[] values = new int[width * layer.height()];
        for (int ty = 0; ty < layer.height(); ty++)
        {
            for (int tx = 0; tx < width; tx++)
            {
                values[ty * width + tx] = tiles ? layer.getTile(tx, ty) : layer.getOrientation(tx, ty);
            }
        }
        return values;
    }

    /**
     * Checks the marks of a cell.
     *
     * @param mark The marks of the cell.
     * @param layer The layer.
     * @return The marks.
     * @throws IllegalArgumentException If {@code null}, or the cell is outside the layer.
     */
    private static LevelEdits.Mark check(LevelEdits.Mark mark, TileLayer layer)
    {
        if (mark == null)
        {
            throw new IllegalArgumentException("Marks must not be null");
        }
        if (mark.tx() < 0 || mark.tx() >= layer.width() || mark.ty() < 0 || mark.ty() >= layer.height())
        {
            throw new IllegalArgumentException("Cell outside the layer: " + mark.tx() + ", " + mark.ty());
        }
        return mark;
    }

    /**
     * Private constructor.
     */
    private MarkEdits()
    {
        throw new UnsupportedOperationException();
    }
}
