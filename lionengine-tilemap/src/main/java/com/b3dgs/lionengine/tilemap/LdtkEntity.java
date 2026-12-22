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

import java.util.List;
import java.util.Map;

/**
 * An entity of an LDtk level: a spawn point, a trigger area, a start or a goal (REQ-MAP-015, ADR-0229, ADR-0267).
 *
 * <p>
 * Units: cells of the grid of its layer, from the bottom-left corner of the level, Y up, like the cells of
 * {@link TileMap} and the objects of {@link TiledObject}: the rectangle of the entity, placed from its pivot, has its
 * bottom-left corner at {@code (x, y)} and its size. In the world, a coordinate {@code c} of a map placed by
 * {@link TileMap#setPlacement(double, double, double)} is {@code origin + c * tileSize}.
 * </p>
 *
 * <p>
 * Fields: each field of the entity is a text, by its identifier: an {@code Int} as a {@code long}
 * ({@link Long#toString(long)}), a {@code Float} as a {@code double} ({@link Double#toString(double)}, {@code 2.5},
 * {@code 0.0}), a {@code Bool} as {@code true} or {@code false}, a {@code String}, a {@code Multilines}, a
 * {@code Color} ({@code #RRGGBB}), a {@code FilePath} and an enum value as written in LDtk; a {@code Point} as
 * {@code x,y}, the center of its cell in cells of the grid of the layer from the bottom-left corner of the level, Y up
 * (the cell {@code 5, 3} of a layer of 10 rows gives {@code 5.5,6.5}); an {@code EntityRef} as the {@code iid} of the
 * entity it names ({@link LdtkLevel#getObject(String)} finds it in the level); a {@code Tile} as the index of its tile
 * in its tileset. A field of no value is absent. An array field ({@code Array<...>}) is in {@code arrays} instead, its
 * elements as the same texts, in their order, an element of no value as an empty text.
 * </p>
 *
 * @param identifier The identifier of the entity definition in LDtk.
 * @param iid The unique instance identifier given by LDtk.
 * @param x The left edge, in cells from the left of the level.
 * @param y The bottom edge, in cells from the bottom of the level, Y up.
 * @param width The width, in cells, zero or positive.
 * @param height The height, in cells, zero or positive.
 * @param fields The fields of the entity that are not arrays, by identifier, their values as text; a field without
 *            value is absent; unmodifiable.
 * @param arrays The array fields of the entity, by identifier, the text of each element in order, an empty list for
 *            an empty array; an array without value is absent; unmodifiable, as are the lists.
 * @since 11.0.0
 */
public record LdtkEntity(String identifier,
                         String iid,
                         double x,
                         double y,
                         double width,
                         double height,
                         Map<String, String> fields,
                         Map<String, List<String>> arrays)
{
    /**
     * Returns the center of the entity on X.
     *
     * @return The center, in cells.
     * @since 11.0.0
     */
    public double getCenterX()
    {
        return x + width / 2.0;
    }

    /**
     * Returns the center of the entity on Y.
     *
     * @return The center, in cells, Y up.
     * @since 11.0.0
     */
    public double getCenterY()
    {
        return y + height / 2.0;
    }

    /**
     * Returns a field that is not an array, as {@link TiledObject#getProperty(String, String)} returns a property.
     *
     * @param key The identifier of the field.
     * @param defaultValue The value without the field.
     * @return The value as text, or the default value.
     * @since 11.0.0
     */
    public String getProperty(String key, String defaultValue)
    {
        return fields.getOrDefault(key, defaultValue);
    }

    /**
     * Returns a field read as an integer.
     *
     * @param key The identifier of the field.
     * @param defaultValue The value without it.
     * @return The integer, or the default value.
     * @throws com.b3dgs.lionengine.DefinitionException If the value is not an integer of an {@code int}; the message
     *             names the object, the property and the value.
     * @since 11.0.0
     */
    public int getInt(String key, int defaultValue)
    {
        return ObjectValues.getInt(fields, describe(), key, defaultValue);
    }

    /**
     * Returns a field read as a number.
     *
     * @param key The identifier of the field.
     * @param defaultValue The value without it.
     * @return The number, or the default value.
     * @throws com.b3dgs.lionengine.DefinitionException If the value is not a number; the message names the object, the
     *             property and the value.
     * @since 11.0.0
     */
    public double getDouble(String key, double defaultValue)
    {
        return ObjectValues.getDouble(fields, describe(), key, defaultValue);
    }

    /**
     * Returns a field read as a boolean.
     *
     * @param key The identifier of the field.
     * @param defaultValue The value without it.
     * @return The boolean, or the default value.
     * @throws com.b3dgs.lionengine.DefinitionException If the value is neither {@code true} nor {@code false}; the
     *             message names the object, the property and the value.
     * @since 11.0.0
     */
    public boolean getBoolean(String key, boolean defaultValue)
    {
        return ObjectValues.getBoolean(fields, describe(), key, defaultValue);
    }

    /**
     * Describes the entity for a message.
     *
     * @return Its definition, its instance identifier and its position in cells.
     */
    private String describe()
    {
        return "entity " + identifier + " " + iid + " at " + x + ", " + y;
    }
}
