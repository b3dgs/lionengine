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

import java.util.HashMap;
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The project file of an LDtk level ({@code .ldtk}): its version, its worlds, its levels and the definitions of its
 * tilesets (REQ-MAP-015, ADR-0229, ADR-0264, ADR-0267).
 *
 * <p>
 * Fields read: {@code jsonVersion} (of major version {@code 1}), {@code worlds} (empty or absent: a project of several
 * worlds is refused), {@code levels} (each with its {@code identifier}) and {@code defs.tilesets} (each with its
 * {@code uid}). A tileset definition is read when a layer first uses it, once per load, so that a tileset no layer uses
 * (LDtk's own icons, an image not shipped) is not checked; the tile of an entity field reads only the grid of its
 * tileset. Other fields are ignored.
 * </p>
 */
final class LdtkProject
{
    /** Field of the identifier of a level or a tileset. */
    static final String IDENTIFIER = "identifier";
    /** Field of the version of the format. */
    private static final String JSON_VERSION = "jsonVersion";
    /** Field of the worlds of a project of several worlds. */
    private static final String WORLDS = "worlds";
    /** Field of the levels. */
    private static final String LEVELS = "levels";
    /** Field of the definitions. */
    private static final String DEFS = "defs";
    /** Field of the tileset definitions. */
    private static final String FIELD_TILESETS = "tilesets";
    /** Field of the unique id of a tileset definition. */
    private static final String UID = "uid";
    /** The major version of the format read. */
    private static final String SUPPORTED_MAJOR = "1";

    /** The key of the project file. */
    private final ResourceKey key;
    /** The root object. */
    private final Configuration root;
    /** The tileset definitions. */
    private final JsonArray tilesets;
    /** The tilesets read, by uid. */
    private final Map<Integer, LdtkTileset> read = new HashMap<>();

    /**
     * Reads the header of a project.
     *
     * @param key The key of the project file.
     * @param object The root object of the file.
     * @throws com.b3dgs.lionengine.DefinitionException If the version is not supported, the project has several worlds,
     *             or the definitions of the tilesets are missing.
     */
    LdtkProject(ResourceKey key, JsonObject object)
    {
        super();

        this.key = key;
        root = new Configuration(object);
        final String version = root.getString(JSON_VERSION);
        final int dot = version.indexOf('.');
        final String major = dot < 0 ? version : version.substring(0, dot);
        if (!SUPPORTED_MAJOR.equals(major))
        {
            throw root.createError(JSON_VERSION, "Unsupported LDtk version: " + version);
        }
        final JsonArray worlds = root.getArray(WORLDS, null);
        if (worlds != null && worlds.size() > 0)
        {
            throw root.createError(WORLDS, "Several worlds are not supported");
        }
        tilesets = root.getObject(DEFS).getArray(FIELD_TILESETS);
    }

    /**
     * Tells whether an object has a member that is not the JSON {@code null}.
     *
     * @param object The object.
     * @param name The member name.
     * @return {@code true} if the member is present and not {@code null}.
     */
    static boolean isSet(JsonObject object, String name)
    {
        final JsonValue value = object.get(name);
        return value != null && !value.isNull();
    }

    /**
     * Reads an optional string member that may be the JSON {@code null}.
     *
     * @param object The object.
     * @param name The member name.
     * @return The string, {@code null} if the member is missing or {@code null}.
     * @throws com.b3dgs.lionengine.DefinitionException If the member is not a string.
     */
    static String readText(JsonObject object, String name)
    {
        String text = null;
        if (isSet(object, name))
        {
            text = object.get(name).asString();
        }
        return text;
    }

    /**
     * Returns the key of the project file, the base of the relative paths.
     *
     * @return The key.
     */
    ResourceKey getKey()
    {
        return key;
    }

    /**
     * Finds a level by its identifier.
     *
     * @param identifier The identifier.
     * @return The level object, the first of that identifier.
     * @throws com.b3dgs.lionengine.DefinitionException If no level has that identifier, or a level is not valid.
     */
    JsonObject findLevel(String identifier)
    {
        final JsonArray levels = root.getArray(LEVELS);
        final int count = levels.size();
        for (int i = 0; i < count; i++)
        {
            final JsonObject level = levels.get(i).asObject();
            if (identifier.equals(new Configuration(level).getString(IDENTIFIER)))
            {
                return level;
            }
        }
        throw root.createError(LEVELS, "Unknown level: " + identifier);
    }

    /**
     * Returns the tileset of a uid, read on its first use.
     *
     * @param layer The layer that uses it, for the error.
     * @param field The field of the layer that names it, for the error.
     * @param uid The uid of the tileset definition.
     * @return The tileset.
     * @throws com.b3dgs.lionengine.DefinitionException If no tileset has that uid, or the tileset is not valid.
     */
    LdtkTileset getTileset(Configuration layer, String field, int uid)
    {
        LdtkTileset tileset = read.get(Integer.valueOf(uid));
        if (tileset == null)
        {
            tileset = new LdtkTileset(key, findTileset(layer, field, uid));
            read.put(Integer.valueOf(uid), tileset);
        }
        return tileset;
    }

    /**
     * Finds the definition of a tileset by its uid, without reading it.
     *
     * @param user The layer or the value that uses it, for the error.
     * @param field The field of the user that names it, for the error.
     * @param uid The uid.
     * @return The definition.
     * @throws com.b3dgs.lionengine.DefinitionException If no tileset has that uid.
     */
    JsonObject findTileset(Configuration user, String field, int uid)
    {
        final int count = tilesets.size();
        for (int i = 0; i < count; i++)
        {
            final JsonObject tileset = tilesets.get(i).asObject();
            if (new Configuration(tileset).getInt(UID) == uid)
            {
                return tileset;
            }
        }
        throw user.createError(field, "Unknown tileset: " + uid);
    }
}
