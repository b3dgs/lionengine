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
package com.b3dgs.lionengine.editor.view.level;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The cells of a tile gesture painted with the rules of its tileset (level-format.md, "Level tab", ADR-0389): each cell
 * of the gesture goes, in its order, through the map's own {@link TileMap#place(int, int, int)} (a tile) or
 * {@link TileMap#destroy(int, int)} (an empty cell), and the cells are every cell the engine changed, read back from
 * the map, so that the group holds what the game shows. The map is the one the level view draws for the layer: it is
 * set back to the layer shown before the cells are returned, the view showing them once the document has them.
 */
final class AutoTiledCells
{
    /**
     * Returns the cells the engine changes when a gesture is painted with the rules of the tileset of a map.
     *
     * @param map The map of the layer, showing the layer (never {@code null}); set back to it before the return.
     * @param shown The layer the map shows (never {@code null}).
     * @param gesture The cells of the gesture, in their order: a tile placed, or {@link TileMap#EMPTY} destroyed; their
     *            orientation is not used, the engine placing its tiles upright.
     * @return Every cell whose tile or orientation the engine changed, by rows from the bottom, each from the left,
     *         with its new tile and orientation; empty if none changed.
     * @throws IllegalArgumentException If a tile is not a tile of the tileset of the map.
     * @throws IndexOutOfBoundsException If a cell is outside the map.
     */
    static List<LevelEdits.Cell> of(TileMap map, TileLayer shown, List<LevelEdits.Cell> gesture)
    {
        try
        {
            final int count = gesture.size();
            for (int i = 0; i < count; i++)
            {
                final LevelEdits.Cell cell = gesture.get(i);
                if (cell.tile() == TileMap.EMPTY)
                {
                    map.destroy(cell.tx(), cell.ty());
                }
                else
                {
                    map.place(cell.tx(), cell.ty(), cell.tile());
                }
            }
            return read(map, shown);
        }
        finally
        {
            restore(map, shown);
        }
    }

    /**
     * Reads the cells of a map that differ from a layer.
     *
     * @param map The map.
     * @param shown The layer, of the size of the map.
     * @return The cells of the map that differ, with their tile and orientation in the map.
     */
    private static List<LevelEdits.Cell> read(TileMap map, TileLayer shown)
    {
        final List<LevelEdits.Cell> changed = new ArrayList<>();
        final int width = shown.width();
        final int height = shown.height();
        for (int ty = 0; ty < height; ty++)
        {
            for (int tx = 0; tx < width; tx++)
            {
                final int tile = map.get(tx, ty);
                final int orientation = map.getOrientation(tx, ty);
                if (tile != shown.getTile(tx, ty) || orientation != shown.getOrientation(tx, ty))
                {
                    changed.add(new LevelEdits.Cell(tx, ty, tile, orientation));
                }
            }
        }
        return changed;
    }

    /**
     * Sets back in a map the cells of a layer that differ.
     *
     * @param map The map.
     * @param shown The layer, of the size of the map.
     */
    private static void restore(TileMap map, TileLayer shown)
    {
        final List<LevelEdits.Cell> changed = read(map, shown);
        final int count = changed.size();
        for (int i = 0; i < count; i++)
        {
            final int tx = changed.get(i).tx();
            final int ty = changed.get(i).ty();
            map.set(tx, ty, shown.getTile(tx, ty), shown.getOrientation(tx, ty));
        }
    }

    /**
     * Private constructor.
     */
    private AutoTiledCells()
    {
        throw new UnsupportedOperationException();
    }
}
