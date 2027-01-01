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
package com.b3dgs.lionengine.editor.swing.ground;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.level.LevelEdits;

/**
 * What a stroke changes in a map.
 * 
 * @param cells The cells.
 * @param marks The marks.
 * @param unseen The places where the maps never show the two tiles that touch now.
 */
record GroundChange(List<LevelEdits.Cell> cells, List<LevelEdits.Mark> marks, int unseen)
{
    /** No change. */
    static final GroundChange NONE = new GroundChange(List.of(), List.of(), 0);

    /**
     * Get what differs between two maps.
     * 
     * @param pairs The pairs seen.
     * @param before The map before.
     * @param after The map after, of the same size.
     * @return The change.
     */
    static GroundChange of(GroundPairs pairs, GroundMap before, GroundMap after)
    {
        final List<LevelEdits.Cell> cells = new ArrayList<>();
        final List<LevelEdits.Mark> marks = new ArrayList<>();
        final int none = pairs.getTiles().getNone();
        int unseen = 0;
        for (int y = 0; y < after.getHeight(); y++)
        {
            for (int x = 0; x < after.getWidth(); x++)
            {
                final int value = after.get(x, y);
                if (value != before.get(x, y))
                {
                    cells.add(new LevelEdits.Cell(x, y, value == none ? -1 : value, 0));
                    unseen += countUnseen(pairs, after, x, y);
                }
                if (after.getMarks(x, y) != before.getMarks(x, y))
                {
                    marks.add(new LevelEdits.Mark(x, y, after.getMarks(x, y)));
                }
            }
        }
        return new GroundChange(cells, marks, unseen);
    }

    /**
     * Count the unseen pairs at the right of a cell and over it.
     * 
     * @param pairs The pairs seen.
     * @param map The map.
     * @param x The column.
     * @param y The row.
     * @return Their number.
     */
    private static int countUnseen(GroundPairs pairs, GroundMap map, int x, int y)
    {
        final int value = map.get(x, y);
        final boolean beside = map.isIn(x + 1, y) && pairs.getBeside(value, map.get(x + 1, y)) > 0.0F;
        final boolean over = map.isIn(x, y + 1) && pairs.getOver(value, map.get(x, y + 1)) > 0.0F;
        return (beside ? 1 : 0) + (over ? 1 : 0);
    }

    /**
     * Tell whether something changes.
     * 
     * @return {@code true} if nothing does.
     */
    boolean isEmpty()
    {
        return cells.isEmpty() && marks.isEmpty();
    }

    /**
     * Get the operations of the change.
     * 
     * @param edits The level.
     * @param layer The index of the layer of the ground.
     * @return The operations, one step of the undo.
     */
    OperationGroup apply(LevelEdits edits, int layer)
    {
        return marks.isEmpty() ? edits.setCells(layer, cells) : edits.setCells(layer, cells, marks);
    }
}
