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

import com.b3dgs.lionengine.level.Level;

/**
 * What a game does with the level a {@link LevelReloader} follows (ADR-0385, level-format.md, "In a running game",
 * REQ-EDIT-004): it owns the tile maps it created from the level and the objects built from it, and the reloader tells
 * it what changed.
 *
 * <p>
 * {@code edit-live} depends neither on {@code tilemap} nor on {@code composition}: the game sets a cell in the map of a
 * layer ({@code maps.getLayers().getMap(layer).set(tx, ty, tile, orientation)} over the {@code LevelMaps} of
 * {@code level}) and builds the objects of a level with the builder it uses at load time
 * ({@code LevelObjects.build(level)} of {@code composition}). Every method is called on the runtime thread, at the
 * start of a turn, by {@link LevelReloader#reload(com.b3dgs.lionengine.edit.EditDocument)}.
 * </p>
 *
 * @since 11.0.0
 */
public interface LevelGame
{
    /**
     * Sets a cell of the map of a tile layer, which changed in the level.
     *
     * @param layer The name of the tile layer.
     * @param tx The column of the cell, from {@code 0} on the left.
     * @param ty The row of the cell, from {@code 0} at the bottom.
     * @param tile The tile, from {@code 0}, or {@code -1} for an empty cell (the {@code EMPTY} of {@code TileMap}).
     * @param orientation The orientation of the tile, from {@code 0} to {@code 7} ({@code TileOrientation}),
     *            {@code 0} for an empty cell.
     * @throws IllegalArgumentException If the map cannot take the cell; reported by the editor.
     */
    void setCell(String layer, int tx, int ty, int tile, int orientation);

    /**
     * Sets the own marks of a cell of the map of a tile layer, which changed in the level (REQ-MAP-023,
     * REQ-EDIT-015, ADR-0436): the game sets them in the {@code TileMarks} of the map
     * ({@code maps.getMarks(layer).set(tx, ty, marks)} over the {@code LevelMaps} of {@code level}). Called only for
     * a layer that has marks before and after the change; a layer that gains or loses its marks is a change of the
     * layers, which the reloader refuses (the scene loaded again).
     *
     * <p>
     * The default ignores the marks, for a game whose maps keep no marks.
     * </p>
     *
     * @param layer The name of the tile layer.
     * @param tx The column of the cell, from {@code 0} on the left.
     * @param ty The row of the cell, from {@code 0} at the bottom.
     * @param marks The own marks of the cell, a mask of 32 marks, {@code 0} for none.
     * @throws IllegalArgumentException If the marks of the map cannot take them; reported by the editor.
     * @since 11.0.0
     */
    default void setMarks(String layer, int tx, int ty, int marks)
    {
        // A game whose maps keep no marks ignores them.
    }

    /**
     * Creates the objects of a level, as the game builds them when it loads it.
     *
     * @param level The level (never {@code null}).
     * @return The IDs of the objects created, in the order of the level (its object layers from the bottom, the objects
     *         of each layer in order), never {@code null}.
     * @throws com.b3dgs.lionengine.DefinitionException If a definition or a value of an object is refused, nothing
     *             created then; reported by the editor.
     * @throws com.b3dgs.lionengine.resources.ResourceException If an object file cannot be read, nothing created then;
     *             reported by the editor.
     * @throws IllegalArgumentException If an object cannot be created, nothing created then; reported by the editor.
     */
    long[] build(Level level);

    /**
     * Takes the level the game now shows, after a change applied: its shapes, its entries, checkpoints and exits, its
     * properties and references, the heights of its ground ({@code maps.setHeights(level.heights())} over the
     * {@code LevelMaps} of {@code level}, REQ-MAP-030, ADR-0617), and the IDs of its objects, built again when they
     * changed.
     *
     * @param level The level (never {@code null}).
     * @param objects The IDs of the objects of the level, in its order, as {@link #build(Level)} returned them; a copy
     *            the game may keep.
     */
    void setLevel(Level level, long[] objects);
}
