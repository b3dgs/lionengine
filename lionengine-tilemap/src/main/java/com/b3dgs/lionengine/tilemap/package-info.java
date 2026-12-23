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
 * Tile maps: grid, tileset, loaders, rendering, auto-tiling and tile collision through the queries of {@code physics}.
 *
 * <p>
 * A {@link com.b3dgs.lionengine.tilemap.TileMap} is a single-layer grid of tiles, edited by {@code int} tile
 * coordinates from the bottom-left cell, Y up, each tile upright or in one of the orientations of {@link
 * com.b3dgs.lionengine.tilemap.TileOrientation}; its {@link com.b3dgs.lionengine.tilemap.Tileset} is a sprite sheet of
 * a sheet group, on which the map holds its own handle until it is closed (ADR-0009, ADR-0028, ADR-0086), with the
 * properties of its tiles: collision, slope heights, solid sides, marks and animation. Every change of a cell is
 * reported to the synchronous {@link com.b3dgs.lionengine.tilemap.TileChangedListener}s of the map (ADR-0089,
 * ADR-0462).
 * </p>
 *
 * <p>
 * Loading: {@link com.b3dgs.lionengine.tilemap.TiledMapLoader} reads the maps of the Tiled editor, {@link
 * com.b3dgs.lionengine.tilemap.LdtkMapLoader} the levels of LDtk, and {@link
 * com.b3dgs.lionengine.tilemap.TilesetLoader} the tileset file of the engine, {@code lionengine.tileset}, which serves
 * any map; the levels of the engine are in {@code level}. What a loader gives holds its maps and their names in a
 * {@link com.b3dgs.lionengine.tilemap.MapLayers}, whatever the file (ADR-0475). An invalid file is refused with its
 * location before anything enters the sheet group.
 * </p>
 *
 * <p>
 * Rendering: a map renders the tiles of a visible rectangle in map pixels, plus a margin, as render commands
 * (ADR-0087); its {@link com.b3dgs.lionengine.tilemap.TileMapChunks} draw it by cached textures (ADR-0158), and a
 * {@link com.b3dgs.lionengine.tilemap.TileMapOverview} shows the layers of a level one pixel per cell (ADR-0282).
 * </p>
 *
 * <p>
 * Tiling: a destroyed or placed tile updates its 8 neighbors with the {@link
 * com.b3dgs.lionengine.tilemap.AutoTileRules} of the tileset, given in code, read from a {@code lionengine.autotile}
 * file or from the wang set of a Tiled tileset (ADR-0089, ADR-0318, ADR-0319). {@link
 * com.b3dgs.lionengine.tilemap.TileClasses}, {@link com.b3dgs.lionengine.tilemap.TileAdjacency} and {@link
 * com.b3dgs.lionengine.tilemap.TileFill} learn which tiles stand side by side in a map and fill cells by these pairs,
 * and a {@link com.b3dgs.lionengine.tilemap.TileBlock} is a piece cut from a map (ADR-0434).
 * </p>
 *
 * <p>
 * Collision: a tile is empty, solid, one-way or a slope ({@link com.b3dgs.lionengine.tilemap.TileCollision}), and an
 * empty or slope tile may have solid sides. The map answers the shape, platform, slope and side queries of {@code
 * physics} from its cells, in a world placement in meters, for the collision of the standard traits (ADR-0090,
 * ADR-0132, ADR-0240, ADR-0424), and its {@link com.b3dgs.lionengine.tilemap.TileMarks} the marks of its cells.
 * </p>
 */
package com.b3dgs.lionengine.tilemap;
