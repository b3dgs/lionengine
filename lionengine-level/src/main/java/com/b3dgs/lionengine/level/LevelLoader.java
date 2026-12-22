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
package com.b3dgs.lionengine.level;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * Loads the level files of a game, {@code lionengine.level} (REQ-EDIT-008, REQ-EDIT-014, ADR-0381, ADR-0462): the
 * format and the checks are those of {@link LevelReader}.
 *
 * <p>
 * Created over the resources of the game, then given what the levels of the game add to the format: the schema of
 * their properties ({@link #withProperties(Schema)}) and the check of the values of their objects
 * ({@link #withCheck(ValuesCheck)}, for example the one of the object kinds of {@code composition}). Without them, a
 * level has no property and the values of its objects are kept as they are.
 * </p>
 *
 * <p>
 * Immutable: the {@code with} methods return another loader. A loader keeps no state between loads and may be used by
 * several threads, a loading worker included (ADR-0019), when the check it is given may.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelLoader
{
    /** The resources of the levels. */
    private final Resources resources;
    /** The JSON reader, with its limits. */
    private final JsonReader reader;
    /** The schema of the level properties, {@code null} for none. */
    private final Schema properties;
    /** The check of the values of the objects, {@code null} for none. */
    private final ValuesCheck check;

    /**
     * Creates a loader with the default limits of the JSON reader, without properties and without check.
     *
     * @param resources The resources of the level files, their tileset files and their images (never {@code null}).
     * @throws IllegalArgumentException If the resources are {@code null}.
     * @since 11.0.0
     */
    public LevelLoader(Resources resources)
    {
        this(resources, new JsonReader());
    }

    /**
     * Creates a loader with a JSON reader of chosen limits, without properties and without check.
     *
     * @param resources The resources of the level files, their tileset files and their images (never {@code null}).
     * @param reader The JSON reader (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @since 11.0.0
     */
    public LevelLoader(Resources resources, JsonReader reader)
    {
        this(LevelChecks.checkNotNull(resources, "Resources"),
             LevelChecks.checkNotNull(reader, "Reader"),
             null,
             null);
    }

    /**
     * Creates a loader.
     *
     * @param resources The resources of the levels.
     * @param reader The JSON reader.
     * @param properties The schema of the level properties, {@code null} for none.
     * @param check The check of the values of the objects, {@code null} for none.
     */
    private LevelLoader(Resources resources, JsonReader reader, Schema properties, ValuesCheck check)
    {
        super();

        this.resources = resources;
        this.reader = reader;
        this.properties = properties;
        this.check = check;
    }

    /**
     * Returns this loader with a schema of the level properties: a level then holds the values of its member
     * {@code properties}, read through it.
     *
     * @param schema The schema of the level properties of the game (never {@code null}). Read through, never changed.
     * @return Another loader.
     * @throws IllegalArgumentException If the schema is {@code null}.
     * @since 11.0.0
     */
    public LevelLoader withProperties(Schema schema)
    {
        return new LevelLoader(resources, reader, LevelChecks.checkNotNull(schema, "Properties"), check);
    }

    /**
     * Returns this loader with a check of the values of the objects, called for each object in the order of the file,
     * on the thread that loads the level.
     *
     * @param values The check (never {@code null}).
     * @return Another loader.
     * @throws IllegalArgumentException If the check is {@code null}.
     * @since 11.0.0
     */
    public LevelLoader withCheck(ValuesCheck values)
    {
        return new LevelLoader(resources, reader, properties, LevelChecks.checkNotNull(values, "Check"));
    }

    /**
     * Loads a level file with the tileset files of its tile layers, each read once without its image, the tiles checked
     * against them, and the links of its exits checked: the target level of each exit is read from the same resources
     * for its entries only, once per key, and must have the entry of the exit; an exit to the level itself is checked
     * against its own entries. To read a level alone, without the other files, read its document with
     * {@link LevelReader#read(com.b3dgs.lionengine.JsonValue, Schema, ValuesCheck)}.
     *
     * @param key The resource key of the level file (never {@code null}).
     * @return The level.
     * @throws IllegalArgumentException If the key is {@code null}.
     * @throws ResourceException If the file or a tileset file is missing ({@code MISSING}) or cannot be read
     *             ({@code INACCESSIBLE}), or the check cannot read a definition.
     * @throws DefinitionException If the file is not valid JSON or past a limit, the level is not valid, a tile is
     *             refused by its tileset or a tileset file is not valid; a target level of an exit cannot be read
     *             (missing, not valid), located at the {@code level} of the exit, its cause the error of the target, or
     *             has no entry of the name, located at the {@code entry} of the exit; or the check refuses values.
     * @since 11.0.0
     */
    public Level load(ResourceKey key)
    {
        LevelChecks.checkNotNull(key, "Key");
        return load(key, new LevelTilesets(createTilesetLoader()));
    }

    /**
     * Loads a level file, the definitions of its tileset files kept for the caller.
     *
     * @param key The resource key of the level file.
     * @param tilesets The tilesets of the level, none read yet; receiving those of its tile layers.
     * @return The level.
     */
    Level load(ResourceKey key, LevelTilesets tilesets)
    {
        return LevelReader.read(resources.readJson(key, reader),
                                properties,
                                check,
                                tilesets,
                                new LevelLinks(resources, key, reader));
    }

    /**
     * Creates a loader of the tileset files of the levels.
     *
     * @return The loader, over the same resources, with the same limits.
     */
    TilesetLoader createTilesetLoader()
    {
        return new TilesetLoader(resources, reader);
    }
}
