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

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.composition.LevelObjects;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.level.ValuesCheck;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The game data of the levels of a game, held by the {@link EditorRegistry} (level-format.md, "The editor: formats,
 * checks and game data", ADR-0384): the schema of the level properties, the registry of the object kinds, the import
 * table and the sprites of the object kinds; the names of the marks of the cells and the start levels (REQ-EDIT-015,
 * ADR-0436).
 *
 * <p>
 * Not thread-safe, as the registry.
 * </p>
 */
final class LevelGameData
{
    /** The number of marks of a cell. */
    static final int MARK_COUNT = Integer.SIZE;

    /** The schema of the level properties, {@code null} when the game gives none. */
    private Schema properties;
    /** The object kinds of the game, empty when the game gives none. */
    private Registry<?> objects = new Registry<>();
    /** The entries of the import table, in registration order. */
    private final List<LevelImport> importList = new ArrayList<>();
    /** The view of the import table. */
    private final List<LevelImport> imports = Collections.unmodifiableList(importList);
    /** The sprite of each object kind, by its registry id. */
    private final Map<String, ObjectSprite> sprites = new HashMap<>();
    /** The names of the marks, the name of the mark {@code i} at index {@code i}; empty when the game gives none. */
    private List<String> markNames = List.of();
    /** The keys of the start levels; empty when the game gives none. */
    private List<ResourceKey> startLevels = List.of();
    /** The drawings of the game over the view of a level, in registration order. */
    private final List<LevelDrawing> drawingList = new ArrayList<>();
    /** The view of the drawings. */
    private final List<LevelDrawing> drawings = Collections.unmodifiableList(drawingList);
    /** The hook starting the game at a point of a level, {@code null} when the game gives none. */
    private PlayFrom playFrom;

    /**
     * Creates the data of a game that gives none, for the registry.
     *
     * @return The data: no schema of the level properties, an empty registry of object kinds, an empty import table
     *         and no sprite.
     */
    static LevelGameData create()
    {
        return new LevelGameData();
    }

    /**
     * Creates the data of a game that gives none.
     */
    private LevelGameData()
    {
        super();
    }

    /**
     * Sets the schema of the level properties.
     *
     * @param properties The schema (never {@code null}), closed.
     * @throws IllegalArgumentException If the schema is {@code null}.
     */
    void setProperties(Schema properties)
    {
        if (properties == null)
        {
            throw new IllegalArgumentException("Level properties schema must not be null");
        }
        properties.close();
        this.properties = properties;
    }

    /**
     * Returns the schema of the level properties.
     *
     * @return The schema, {@code null} when the game gives none.
     */
    Schema getProperties()
    {
        return properties;
    }

    /**
     * Sets the registry of the object kinds.
     *
     * @param objects The registry (never {@code null}).
     * @throws IllegalArgumentException If the registry is {@code null}.
     */
    void setObjects(Registry<?> objects)
    {
        if (objects == null)
        {
            throw new IllegalArgumentException("Level object kinds must not be null");
        }
        this.objects = objects;
    }

    /**
     * Returns the ids of the object kinds.
     *
     * @return The registry ids, in registration order; an unmodifiable view of the registry.
     */
    List<String> getObjectIds()
    {
        return objects.getIds();
    }

    /**
     * Returns the schema of an object kind.
     *
     * @param id The registry id, may be {@code null}.
     * @return The schema, {@code null} if the id is not an object kind or its factory declares no schema.
     */
    Schema getObjectSchema(String id)
    {
        final List<String> ids = objects.getIds();
        final int count = ids.size();
        boolean found = false;
        for (int i = 0; !found && i < count; i++)
        {
            found = ids.get(i).equals(id);
        }
        return found ? objects.getSchema(id) : null;
    }

    /**
     * Returns the check of the values of the objects of a level, over the object kinds of the game.
     *
     * @param resources The resources of the level file (never {@code null}).
     * @param traits The trait factories of the object files (never {@code null}).
     * @return The check of {@link LevelObjects#check(Resources, TraitFactoryRegistry, Registry)}.
     */
    ValuesCheck getCheck(Resources resources, TraitFactoryRegistry traits)
    {
        return LevelObjects.check(resources, traits, objects);
    }

    /**
     * Adds an entry of the import table.
     *
     * @param entry The entry (never {@code null}).
     * @throws IllegalArgumentException If the entry is {@code null}, or an entry of the same type, property and value
     *             is already registered.
     */
    void addImport(LevelImport entry)
    {
        if (entry == null)
        {
            throw new IllegalArgumentException("Import must not be null");
        }
        final int count = importList.size();
        for (int i = 0; i < count; i++)
        {
            if (importList.get(i).isSameSelection(entry))
            {
                throw new IllegalArgumentException("Import already registered: " + entry);
            }
        }
        importList.add(entry);
    }

    /**
     * Returns the import table.
     *
     * @return The entries, in registration order; an unmodifiable view that follows the registrations.
     */
    List<LevelImport> getImports()
    {
        return imports;
    }

    /**
     * Registers the sprite of an object kind.
     *
     * @param id The registry id of the kind (never {@code null} or empty).
     * @param sheet The key of the sprite sheet file (never {@code null}).
     * @param animation The name of the animation (never {@code null} or empty).
     * @throws IllegalArgumentException If the id is {@code null} or empty or already has a sprite, the key is
     *             {@code null}, or the animation is {@code null} or empty.
     */
    void addSprite(String id, ResourceKey sheet, String animation)
    {
        if (id == null || id.isEmpty())
        {
            throw new IllegalArgumentException("Object kind id must not be empty");
        }
        if (sprites.containsKey(id))
        {
            throw new IllegalArgumentException("Object kind sprite already registered: " + id);
        }
        sprites.put(id, ObjectSprite.of(sheet, animation));
    }

    /**
     * Returns the sprite of an object kind.
     *
     * @param id The registry id, may be {@code null}.
     * @return The sprite, {@code null} if the game gives none for this kind.
     */
    ObjectSprite getSprite(String id)
    {
        return sprites.get(id);
    }

    /**
     * Sets the names of the marks of the cells.
     *
     * @param names The names, the name of the mark {@code i} at index {@code i} (never {@code null}, at most
     *            {@value #MARK_COUNT}, no {@code null} or empty name); copied.
     * @throws IllegalArgumentException If the names are {@code null}, more than {@value #MARK_COUNT}, or a name is
     *             {@code null} or empty.
     */
    void setMarkNames(List<String> names)
    {
        if (names == null || names.size() > MARK_COUNT)
        {
            throw new IllegalArgumentException("Mark names must be at most " + MARK_COUNT);
        }
        for (int i = 0; i < names.size(); i++)
        {
            final String name = names.get(i);
            if (name == null || name.isEmpty())
            {
                throw new IllegalArgumentException("Mark name must not be empty: " + i);
            }
        }
        markNames = List.copyOf(names);
    }

    /**
     * Returns the names of the marks of the cells.
     *
     * @return The names, the name of the mark {@code i} at index {@code i}; unmodifiable, empty when the game gives
     *         none.
     */
    List<String> getMarkNames()
    {
        return markNames;
    }

    /**
     * Sets the start levels.
     *
     * @param keys The resource keys of the level files a game starts from (never {@code null}, no {@code null});
     *            copied.
     * @throws IllegalArgumentException If the keys are {@code null} or hold {@code null}.
     */
    void setStartLevels(List<ResourceKey> keys)
    {
        if (keys == null)
        {
            throw new IllegalArgumentException("Start levels must not be null");
        }
        for (int i = 0; i < keys.size(); i++)
        {
            if (keys.get(i) == null)
            {
                throw new IllegalArgumentException("Start level must not be null: " + i);
            }
        }
        startLevels = List.copyOf(keys);
    }

    /**
     * Returns the start levels.
     *
     * @return The resource keys of the level files a game starts from; unmodifiable, empty when the game gives none.
     */
    List<ResourceKey> getStartLevels()
    {
        return startLevels;
    }

    /**
     * Adds a drawing of the game over the view of a level.
     *
     * @param drawing The drawing (never {@code null}).
     * @throws IllegalArgumentException If the drawing is {@code null}.
     */
    void addDrawing(LevelDrawing drawing)
    {
        if (drawing == null)
        {
            throw new IllegalArgumentException("Drawing must not be null");
        }
        drawingList.add(drawing);
    }

    /**
     * Returns the drawings of the game over the view of a level.
     *
     * @return The drawings, in registration order; unmodifiable, empty when the game gives none.
     */
    List<LevelDrawing> getDrawings()
    {
        return drawings;
    }

    /**
     * Sets the hook starting the game at a point of a level.
     *
     * @param hook The hook (never {@code null}).
     * @throws IllegalArgumentException If the hook is {@code null}.
     */
    void setPlayFrom(PlayFrom hook)
    {
        if (hook == null)
        {
            throw new IllegalArgumentException("Play from must not be null");
        }
        playFrom = hook;
    }

    /**
     * Returns the hook starting the game at a point of a level.
     *
     * @return The hook, {@code null} when the game gives none.
     */
    PlayFrom getPlayFrom()
    {
        return playFrom;
    }
}
