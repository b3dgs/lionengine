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

/**
 * Tile maps: grid, tileset reference, loaders, viewport rendering, auto-tiling and tile collision through the physics
 * shape query.
 *
 * <p>
 * A {@link com.b3dgs.lionengine.tilemap.TileMap} is a single-layer grid of tiles, edited by {@code int} tile
 * coordinates from the bottom-left cell, Y up; its {@link com.b3dgs.lionengine.tilemap.Tileset} is a sprite sheet of a
 * sheet group, on which the map holds its own handle until it is closed (ADR-0009, ADR-0028, ADR-0086). It renders
 * the tiles of a visible rectangle in map pixels, plus a margin, as render commands (ADR-0087). A destroyed tile
 * updates its 8 neighbors with the {@link com.b3dgs.lionengine.tilemap.AutoTileRules} of the tileset, given in code or
 * read from a {@code lionengine.autotile} file, and every change of a cell is reported to the synchronous
 * {@link com.b3dgs.lionengine.tilemap.TileChangedListener} (ADR-0089). Each tile of the tileset is
 * {@link com.b3dgs.lionengine.tilemap.TileCollision#EMPTY} or {@link com.b3dgs.lionengine.tilemap.TileCollision#SOLID},
 * from the code or the Tiled tile property {@code collision}, and the map is the {@code physics} shape query of its
 * solid cells in a world placement in meters, for the collision of the standard traits (ADR-0028, ADR-0090).
 * </p>
 */
package com.b3dgs.lionengine.tilemap;
