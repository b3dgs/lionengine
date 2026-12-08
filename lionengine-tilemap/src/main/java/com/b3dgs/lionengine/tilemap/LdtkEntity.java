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

import java.util.Map;

/**
 * An entity of an LDtk level: a spawn point, a trigger area, a start or a goal (REQ-MAP-015, ADR-0229).
 *
 * <p>
 * Units: cells of the grid of its layer, from the bottom-left corner of the level, Y up, like the cells of
 * {@link TileMap} and the objects of {@link TiledObject}: the rectangle of the entity, placed from its pivot, has its
 * bottom-left corner at {@code (x, y)} and its size. In the world, a coordinate {@code c} of a map placed by
 * {@link TileMap#setPlacement(double, double, double)} is {@code origin + c * tileSize}.
 * </p>
 *
 * @param identifier The identifier of the entity definition in LDtk.
 * @param iid The unique instance identifier given by LDtk.
 * @param x The left edge, in cells from the left of the level.
 * @param y The bottom edge, in cells from the bottom of the level, Y up.
 * @param width The width, in cells.
 * @param height The height, in cells.
 * @param fields The fields of the entity, by identifier, their values as text; a field without value is absent;
 *            unmodifiable.
 * @since 11.0.0
 */
public record LdtkEntity(String identifier,
                         String iid,
                         double x,
                         double y,
                         double width,
                         double height,
                         Map<String, String> fields)
{
    // Value type of the LDtk loader.
}
