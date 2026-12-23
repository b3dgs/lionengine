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

/**
 * The tiles a front end offers to the tile tools ({@link TilePainter}): its palette (ADR-0480). Thread: the one of the
 * view.
 *
 * @since 11.0.0
 */
public interface TileChoices
{
    /**
     * Returns the selected tile.
     *
     * @return The index of the tile in the tileset, {@link com.b3dgs.lionengine.tilemap.TileMap#EMPTY} if none.
     */
    int getTile();

    /**
     * Returns the selected orientation.
     *
     * @return One of the orientations of {@link com.b3dgs.lionengine.tilemap.TileOrientation}.
     */
    int getOrientation();

    /**
     * Tells whether the tiles are placed with the auto-tiling rules of the tileset.
     *
     * @return {@code true} to apply the rules.
     */
    boolean isAutoTiling();

    /**
     * Selects the tile picked in the level.
     *
     * @param tile The index of the tile in the tileset shown.
     * @param orientation Its orientation.
     * @throws IllegalArgumentException If the tile or the orientation is not offered.
     */
    void select(int tile, int orientation);
}
