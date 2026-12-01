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
 * An object of an object layer of a Tiled map: a spawn point, a trigger area, a start or a goal (REQ-MAP-010,
 * ADR-0135).
 *
 * <p>
 * Units: tiles of the map, from its bottom-left corner, Y up, like the cells of {@link TileMap}: a rectangle has its
 * bottom-left corner at {@code (x, y)} and its size; a point has a size of {@code 0}; a tile object (inserted as a tile
 * in Tiled) is the rectangle of its tile; an ellipse is its bounding rectangle. In the world, a coordinate {@code c} of
 * a map placed by {@link TileMap#setPlacement(double, double, double)} is {@code origin + c * tileSize}.
 * </p>
 *
 * @param name The name given in Tiled, empty if none.
 * @param type The type (the field {@code type}, or {@code class} of Tiled 1.9), empty if none.
 * @param x The left edge, or the point, in tiles from the left of the map.
 * @param y The bottom edge, or the point, in tiles from the bottom of the map, Y up.
 * @param width The width, in tiles, {@code 0} for a point.
 * @param height The height, in tiles, {@code 0} for a point.
 * @param properties The custom properties, by name, their values as text ({@code true}, {@code 3}, {@code 2.5}, a
 *            string, a color, a file); unmodifiable.
 * @since 11.0.0
 */
public record TiledObject(String name,
                          String type,
                          double x,
                          double y,
                          double width,
                          double height,
                          Map<String, String> properties)
{
    /**
     * Returns the center of the object on X.
     *
     * @return The center, in tiles.
     */
    public double getCenterX()
    {
        return x + width / 2.0;
    }

    /**
     * Returns the center of the object on Y.
     *
     * @return The center, in tiles, Y up.
     */
    public double getCenterY()
    {
        return y + height / 2.0;
    }

    /**
     * Returns a custom property.
     *
     * @param key The name of the property.
     * @param defaultValue The value without the property.
     * @return The value as text, or the default value.
     */
    public String getProperty(String key, String defaultValue)
    {
        return properties.getOrDefault(key, defaultValue);
    }
}
