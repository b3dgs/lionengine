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

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The check of the links of the exits of a level file, as {@code LevelReader.load} checks them (REQ-EDIT-015,
 * ADR-0436): the target level of each exit is read from the resources of the file, for its entries only, once per key,
 * and must have the entry of the exit; an exit to the level itself is checked against its own entries. A target that
 * cannot be read is an error located at the {@code level} of the exit, an entry the target lacks an error located at
 * its {@code entry}, both at their line in the file. Used by the reader of the level format of the editor, so that
 * {@code validate} and the problems of a project report them.
 */
final class ExitLinks
{
    /** Error start of a target that cannot be read, as the level reader writes it. */
    static final String ERROR_TARGET = "Target level cannot be read: ";
    /** Error start of an entry the target lacks, as the level reader writes it. */
    static final String ERROR_ENTRY = "Target level has no entry ";
    /** Member of the layers. */
    private static final String LAYERS = "layers";
    /** Member of the exits of a layer. */
    private static final String EXITS = "exits";
    /** Member of the level of an exit. */
    private static final String LEVEL = "level";
    /** Member of the entry of an exit. */
    private static final String ENTRY = "entry";
    /** Name of the parameter of the target. */
    private static final String PARAMETER_LEVEL = "layers.exits.level";
    /** Name of the parameter of the entry. */
    private static final String PARAMETER_ENTRY = "layers.exits.entry";

    /**
     * Returns the names of the entries of a level.
     *
     * @param level The level.
     * @return The names.
     */
    static Set<String> entries(Level level)
    {
        final Set<String> names = new HashSet<>();
        final List<LevelLayer> layers = level.layers();
        for (int i = 0; i < layers.size(); i++)
        {
            if (layers.get(i) instanceof final ObjectLayer objects)
            {
                final List<LevelEntry> entries = objects.entries();
                for (int j = 0; j < entries.size(); j++)
                {
                    names.add(entries.get(j).name());
                }
            }
        }
        return names;
    }

    /** The resources of the level file. */
    private final Resources resources;
    /** The key of the level file. */
    private final ResourceKey key;
    /** The schema of the level properties, {@code null} for none. */
    private final Schema properties;
    /** The entries of each target read, by its path. */
    private final Map<String, Set<String>> targets = new HashMap<>();
    /** The reader of the targets. */
    private final JsonReader reader = new JsonReader();

    /**
     * Creates the check of a level file.
     *
     * @param resources The resources of the level file.
     * @param key The key of the level file.
     * @param properties The schema of the level properties of the game, {@code null} for none.
     */
    ExitLinks(Resources resources, ResourceKey key, Schema properties)
    {
        super();

        this.resources = resources;
        this.key = key;
        this.properties = properties;
    }

    /**
     * Checks the links of the exits of a level read from a root.
     *
     * @param root The root of the level file, valid.
     * @param level The level read from it.
     * @throws DefinitionException If a target cannot be read or lacks the entry of an exit, located at the exit.
     */
    void check(JsonValue root, Level level)
    {
        final Set<String> own = entries(level);
        final List<LevelLayer> layers = level.layers();
        for (int i = 0; i < layers.size(); i++)
        {
            if (layers.get(i) instanceof final ObjectLayer objects)
            {
                final List<LevelExit> exits = objects.exits();
                for (int j = 0; j < exits.size(); j++)
                {
                    final JsonValue place = root.asObject()
                                                .get(LAYERS)
                                                .asArray()
                                                .get(i)
                                                .asObject()
                                                .get(EXITS)
                                                .asArray()
                                                .get(j);
                    check(place, exits.get(j), own);
                }
            }
        }
    }

    /**
     * Checks the link of an exit.
     *
     * @param place The value of the exit in the file.
     * @param exit The exit.
     * @param own The names of the entries of the level itself.
     * @throws DefinitionException If its target cannot be read or lacks its entry.
     */
    private void check(JsonValue place, LevelExit exit, Set<String> own)
    {
        final ResourceKey target = exit.level();
        final Set<String> names;
        if (target.path().equals(key.path()))
        {
            names = own;
        }
        else if (targets.containsKey(target.path()))
        {
            names = targets.get(target.path());
        }
        else
        {
            names = readTarget(place, target);
            targets.put(target.path(), names);
        }
        if (!names.contains(exit.entry()))
        {
            final JsonValue at = place.asObject().get(ENTRY);
            throw new DefinitionException(ERROR_ENTRY + exit.entry() + ": " + target.path(), at, null, PARAMETER_ENTRY);
        }
    }

    /**
     * Reads the entries of a target.
     *
     * @param place The value of the exit in the file.
     * @param target The key of the target.
     * @return The names of the entries of the target.
     * @throws DefinitionException If the target cannot be read, located at the {@code level} of the exit.
     */
    private Set<String> readTarget(JsonValue place, ResourceKey target)
    {
        try
        {
            final byte[] bytes = resources.readBytes(target, reader.getMaxDocumentSize());
            return entries(LevelReader.read(reader.read(bytes, target.path()), properties, null));
        }
        catch (final ResourceException | DefinitionException exception)
        {
            final JsonValue at = place.asObject().get(LEVEL);
            final DefinitionException error = new DefinitionException(ERROR_TARGET
                                                                      + target.path()
                                                                      + " ("
                                                                      + exception.getMessage()
                                                                      + ")",
                                                                      at,
                                                                      null,
                                                                      PARAMETER_LEVEL);
            error.initCause(exception);
            throw error;
        }
    }
}
