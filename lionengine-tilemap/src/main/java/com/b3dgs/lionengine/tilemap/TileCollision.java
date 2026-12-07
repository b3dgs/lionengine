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
package com.b3dgs.lionengine.tilemap;

/**
 * The collision property of a tile of a {@link Tileset}: what the shape queries of its {@link TileMap} find in each
 * cell holding the tile (REQ-MAP-008, REQ-MAP-009, REQ-MAP-014, ADR-0028, ADR-0032, ADR-0090, ADR-0132, ADR-0240).
 *
 * <p>
 * A cell is solid when its tile is {@link #SOLID}: the query of the map returns its full box, placed in the world by
 * the origin and the tile size of the map ({@link TileMap#setPlacement(double, double, double)}). A cell is a one-way
 * platform when its tile is {@link #ONE_WAY}: the platform query of the map
 * ({@link TileMap#queryPlatforms(com.b3dgs.lionengine.physics.Box, com.b3dgs.lionengine.physics.Box[])}) returns its
 * full box, and the collision of the standard traits lands an object falling onto its top only (REQ-MAP-009,
 * ADR-0132). An empty cell ({@link TileMap#EMPTY}) and a cell whose tile is {@link #EMPTY} have no box. A Tiled tileset
 * gives the property with the tile property {@code collision}, value {@code "empty"}, {@code "solid"} or
 * {@code "one-way"}; a map built in code sets it with {@link Tileset#setCollision(int, TileCollision)}. A cell is a
 * floor slope when its tile is {@link #SLOPE}: the slope query of the map
 * ({@link TileMap#querySlopes(com.b3dgs.lionengine.physics.Box, com.b3dgs.lionengine.physics.Slope[])}) returns its
 * box with the surface heights of its tile (REQ-MAP-014, ADR-0229, ADR-0240).
 * </p>
 *
 * @since 11.0.0
 */
public enum TileCollision
{
    /** Default: the tile blocks nothing, the query finds no box in its cells. */
    EMPTY,
    /** The tile blocks on its full box: the query finds one box per cell holding it. */
    SOLID,
    /**
     * The tile is a one-way platform: passable from below and from the sides, it holds an object falling onto its top;
     * the platform query finds one box per cell holding it, the solid query none (REQ-MAP-009, ADR-0132).
     *
     * @since 11.0.0
     */
    ONE_WAY,
    /**
     * The tile is a floor slope: solid under a straight surface from the height of its left edge to the height of its
     * right edge, set with the property by {@link Tileset#setSlope(int, double, double)}, the horizontal flip of a cell
     * swapping the two heights. The slope query of the map finds one slope per cell holding it, the solid and the
     * platform queries none; a Tiled tileset gives it with the tile property {@code collision} {@code "slope"} and the
     * properties {@code slope-left} and {@code slope-right} (REQ-MAP-014, ADR-0229, ADR-0240).
     *
     * @since 11.0.0
     */
    SLOPE
}
