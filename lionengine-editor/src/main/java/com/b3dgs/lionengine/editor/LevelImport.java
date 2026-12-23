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
package com.b3dgs.lionengine.editor;

import java.util.Objects;

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * An entry of the import table of a game (level-format.md, "Import of Tiled and LDtk", ADR-0384): the objects of a
 * Tiled map of a {@link #type()}, or the entities of an LDtk level of that identifier, alone or with the value of one
 * of their properties, become objects of a level naming one definition, an object definition file ({@link #file()}) or
 * a registry id of the object kinds of the game ({@link #id()}). Game data of the launcher, given by the extension of
 * the game to the {@link EditorRegistry} ({@link LevelData#addImport(LevelImport)}) and read by the importers; an
 * object of no entry becomes a named shape.
 *
 * <p>
 * For example, Fox Hop's Tiled objects of type {@code body} whose property {@code definition} is {@code post} map to
 * the object file {@code levels/post.json}: {@code new LevelImport("body", "definition", "post", new
 * ResourceKey("levels/post.json"), null)}; its objects of type {@code monster} to a registry id of its object kinds:
 * {@code new LevelImport("monster", null, null, null, "foxhop:monster")}.
 * </p>
 *
 * @param type The Tiled type or the LDtk entity identifier (never {@code null} or empty).
 * @param property The name of the property whose value selects the entry, {@code null} for an entry of the type alone
 *            (never empty).
 * @param value The text of the value of {@code property}, {@code null} if and only if {@code property} is {@code null}.
 * @param file The key of the object definition file of the entry, {@code null} for an entry of a registry id.
 * @param id The registry id of the entry, an object kind of the game, {@code null} for an entry of an object file
 *            (never empty).
 * @since 11.0.0
 */
public record LevelImport(String type, String property, String value, ResourceKey file, String id)
{
    /**
     * Checks the entry.
     *
     * @throws IllegalArgumentException If the type is {@code null} or empty, the property is empty, the value is given
     *             without a property or a property without its value, the id is empty, or not exactly one of the file
     *             and the id is given.
     */
    public LevelImport
    {
        if (type == null || type.isEmpty())
        {
            throw new IllegalArgumentException("Import type must not be empty");
        }
        if (property != null && property.isEmpty())
        {
            throw new IllegalArgumentException("Import property must not be empty: " + type);
        }
        if (property == null != (value == null))
        {
            throw new IllegalArgumentException("Import property and value must be given together: " + type);
        }
        if (id != null && id.isEmpty())
        {
            throw new IllegalArgumentException("Import id must not be empty: " + type);
        }
        if (file == null == (id == null))
        {
            throw new IllegalArgumentException("Import needs either a file or an id: " + type);
        }
    }

    /**
     * Tells whether another entry selects the same objects: the same type, property and value.
     *
     * @param other The other entry (never {@code null}).
     * @return {@code true} if both select the same objects, whatever their definitions.
     */
    boolean isSameSelection(LevelImport other)
    {
        final boolean sameProperty = Objects.equals(property, other.property);
        return type.equals(other.type) && sameProperty && Objects.equals(value, other.value);
    }
}
