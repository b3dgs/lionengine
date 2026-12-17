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

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The check of the links of the exits of a level read from its resources (REQ-EDIT-014, ADR-0428): the target level of
 * each exit is read for its entries only (not its tilesets, objects or links), once per key and per read, so two
 * levels that link to each other read without a loop; a target that is the level itself is checked against its own
 * entries without being read again.
 */
final class LevelLinks
{
    /** Error start: a target level that cannot be read. */
    static final String ERROR_TARGET = "Target level cannot be read: ";
    /** Error start: a target level without the entry. */
    static final String ERROR_ENTRY = "Target level has no entry ";

    /** The resources of the levels. */
    private final Resources resources;
    /** The key of the level read. */
    private final ResourceKey key;
    /** The reader of the target documents. */
    private final JsonReader reader;
    /** The names of the entries of the targets read, by path. */
    private final Map<String, Set<String>> targets = new HashMap<>();

    /**
     * Creates the check of the links of one read.
     *
     * @param resources The resources of the levels.
     * @param key The key of the level read.
     * @param reader The reader of the target documents.
     */
    LevelLinks(Resources resources, ResourceKey key, JsonReader reader)
    {
        this.resources = resources;
        this.key = key;
        this.reader = reader;
    }

    /**
     * Checks the link of an exit.
     *
     * @param place The configuration of the exit, the place of its errors.
     * @param exit The exit.
     * @param own The names of the entries of the level read.
     * @throws DefinitionException If the target level cannot be read, located at the {@code level} of the exit, its
     *             cause the error of the target; or it has no entry of the name, located at the {@code entry}.
     */
    void check(Configuration place, LevelExit exit, Set<String> own)
    {
        final ResourceKey target = exit.level();
        final Set<String> names;
        if (target.path().equals(key.path()))
        {
            names = own;
        }
        else
        {
            names = targets.computeIfAbsent(target.path(), path -> readEntries(place, target));
        }
        if (!names.contains(exit.entry()))
        {
            throw place.createError(LevelSchema.EXIT_ENTRY.getName(),
                                    ERROR_ENTRY + exit.entry() + ": " + target.path());
        }
    }

    /**
     * Reads the names of the entries of a target level.
     *
     * @param place The configuration of the exit, the place of its errors.
     * @param target The key of the target level.
     * @return The names of its entries.
     * @throws DefinitionException If the target cannot be read, located at the {@code level} of the exit.
     */
    private Set<String> readEntries(Configuration place, ResourceKey target)
    {
        try
        {
            final byte[] bytes = resources.readBytes(target, reader.getMaxDocumentSize());
            final Configuration file = new Configuration(reader.read(bytes, target.path()).asObject());
            LevelSchema.KIND.read(file);
            LevelSchema.FILE_VERSION.readInt(file);
            final Set<String> names = new HashSet<>();
            final List<Configuration> layers = LevelSchema.LAYERS.read(file);
            for (int i = 0; i < layers.size(); i++)
            {
                final List<Configuration> entries = LevelSchema.ENTRIES.read(layers.get(i));
                for (int j = 0; j < entries.size(); j++)
                {
                    names.add(LevelSchema.ENTRY_NAME.read(entries.get(j)));
                }
            }
            return names;
        }
        catch (final ResourceException | DefinitionException exception)
        {
            final String message = ERROR_TARGET + target.path() + " (" + exception.getMessage() + ")";
            final DefinitionException error = place.createError(LevelSchema.EXIT_LEVEL.getName(), message);
            error.initCause(exception);
            throw error;
        }
    }
}
