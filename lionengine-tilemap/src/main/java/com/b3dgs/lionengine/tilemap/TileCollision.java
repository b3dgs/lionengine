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
 * The collision property of a tile of a {@link Tileset}: what the shape query of its {@link TileMap} finds in each
 * cell holding the tile (REQ-MAP-008, ADR-0028, ADR-0032, ADR-0090).
 *
 * <p>
 * A cell is solid when its tile is {@link #SOLID}: the query of the map returns its full box, placed in the world by
 * the origin and the tile size of the map ({@link TileMap#setPlacement(double, double, double)}). A cell is a one-way
 * platform when its tile is {@link #ONE_WAY}: the platform query of the map
 * ({@link TileMap#queryPlatforms(com.b3dgs.lionengine.physics.Box, com.b3dgs.lionengine.physics.Box[])}) returns its
 * full box, and the collision of the standard traits lands an object falling onto its top only (REQ-MAP-009,
 * ADR-0132). An empty cell ({@link TileMap#EMPTY}) and a cell whose tile is {@link #EMPTY} have no box. A Tiled tileset
 * gives the property with the tile property {@code collision}, value {@code "empty"}, {@code "solid"} or
 * {@code "one-way"}; a map built in code sets it with {@link Tileset#setCollision(int, TileCollision)}. Slopes come
 * later, with their own value (ADR-0034).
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
    ONE_WAY
}
