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
import com.b3dgs.lionengine.composition.level.LevelObjects;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.level.ValuesCheck;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * What a game gives the editor for its levels, held by the {@link EditorRegistry} ({@link EditorRegistry#getLevels()},
 * level-format.md, "The editor: formats, checks and game data", ADR-0384, ADR-0469): the schema of the level
 * properties, the registry of the object kinds and their sprites, the import table, the names of the marks of the cells
 * and the start levels (REQ-EDIT-015, ADR-0436); and the hooks of the level tab of the window, the drawings of the game
 * over the view of a level (ADR-0445) and the start of its play at a point of a level (ADR-0446).
 *
 * <p>
 * Everything is empty at first. A method named {@code set} replaces what was given before, a method named {@code add}
 * adds to it. Not thread-safe, as the registry: filled by the launcher, read by the window on the Swing event thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelData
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
     * Creates the data of a registry, empty.
     *
     * @return The data.
     */
    static LevelData create()
    {
        return new LevelData();
    }

    /**
     * Creates the data of a game that gives none.
     */
    private LevelData()
    {
        super();
    }

    /**
     * Sets the schema of the level properties of the game (level-format.md, "Level properties", ADR-0384): the values
     * of the member {@code properties} of its level files, read through its parameters when a level is checked. A game
     * that gives none has levels without properties: a member of {@code properties} is refused.
     *
     * <p>
     * Setting closes the schema ({@link Schema#close()}), as a registry does; a second call replaces the schema.
     * </p>
     *
     * @param properties The schema of the level properties (never {@code null}).
     * @throws IllegalArgumentException If the schema is {@code null}.
     */
    public void setProperties(Schema properties)
    {
        if (properties == null)
        {
            throw new IllegalArgumentException("Level properties schema must not be null");
        }
        properties.close();
        this.properties = properties;
    }

    /**
     * Returns the schema of the level properties of the game.
     *
     * @return The schema, {@code null} when the game gives none.
     */
    public Schema getProperties()
    {
        return properties;
    }

    /**
     * Sets the registry of the object kinds of the game (level-format.md decision 9, ADR-0384): the registry ids its
     * level files name, each with the schema of the values its factory reads. The editor reads the ids and the schemas,
     * to check the values of the objects of a level and to edit them; it never calls a factory. A game that gives none
     * has an empty registry: an object of a registry id is refused. The registry is kept, not copied: the game fills it
     * before it gives it; a second call replaces it.
     *
     * @param objects The registry of the object kinds, of any element type, such as the
     *            {@code Registry<LevelObjectKind>} the game builds its levels with (never {@code null}).
     * @throws IllegalArgumentException If the registry is {@code null}.
     */
    public void setObjects(Registry<?> objects)
    {
        if (objects == null)
        {
            throw new IllegalArgumentException("Level object kinds must not be null");
        }
        this.objects = objects;
    }

    /**
     * Returns the ids of the object kinds of the game.
     *
     * @return The registry ids, in registration order; an unmodifiable view of the registry, empty when the game gives
     *         none.
     */
    public List<String> getObjectIds()
    {
        return objects.getIds();
    }

    /**
     * Returns the schema of the values of an object kind of the game.
     *
     * @param id The registry id, may be {@code null}.
     * @return The schema, {@code null} if the id is not an object kind of the game or its factory declares no schema.
     */
    public Schema getObjectSchema(String id)
    {
        return objects.has(id) ? objects.getSchema(id) : null;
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
     * Adds an entry of the import table of the game (level-format.md decision 15, ADR-0384), which the importers of
     * Tiled maps and LDtk levels read to give an imported object its definition ({@link LevelImporter}, ADR-0386): an
     * object takes the first entry of its type whose property has the value of the entry, else the first entry of its
     * type alone, in registration order.
     *
     * @param entry The entry (never {@code null}).
     * @throws IllegalArgumentException If the entry is {@code null}, or an entry of the same type, property and value
     *             is already registered.
     */
    public void addImport(LevelImport entry)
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
     * Returns the import table of the game.
     *
     * @return The entries, in registration order; an unmodifiable view that follows the registrations.
     */
    public List<LevelImport> getImports()
    {
        return imports;
    }

    /**
     * Registers the sprite the game draws the objects of an object kind with (level-format.md, "The editor: formats,
     * checks and game data", ADR-0384), as {@link EditorRegistry#addObjectSprite(ResourceKey, ResourceKey, String)}
     * does for an object file: a sprite sheet file and one of its animations, which the level view draws at the
     * position of an object of the kind.
     *
     * @param id The registry id of the object kind, such as {@code game:monster} (never {@code null} or empty).
     * @param sheet The key of the sprite sheet file, in the resources of the levels (never {@code null}).
     * @param animation The name of the animation of the sheet the objects are drawn with (never {@code null} or
     *            empty).
     * @throws IllegalArgumentException If the id is {@code null} or empty, the key is {@code null}, the animation is
     *             {@code null} or empty, or a sprite is already registered for the kind.
     */
    public void addSprite(String id, ResourceKey sheet, String animation)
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
     * Returns the sprite the game draws the objects of an object kind with.
     *
     * @param id The registry id of the object kind, may be {@code null}.
     * @return The sprite, {@code null} if the game gives none for this kind.
     */
    public ObjectSprite getSprite(String id)
    {
        return sprites.get(id);
    }

    /**
     * Sets the names of the marks of the cells of the game (REQ-EDIT-015, ADR-0436): the palette of the marks tool of
     * the level tab shows them; without them, the marks are shown by number. A second call replaces them.
     *
     * @param names The names, the name of the mark {@code i} at index {@code i} (never {@code null}, at most
     *            {@value #MARK_COUNT}, no {@code null} or empty name); copied.
     * @throws IllegalArgumentException If the names are {@code null}, more than {@value #MARK_COUNT}, or a
     *             name is {@code null} or empty.
     */
    public void setMarkNames(List<String> names)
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
     * Returns the names of the marks of the cells of the game.
     *
     * @return The names, the name of the mark {@code i} at index {@code i}; unmodifiable, empty when the game gives
     *         none.
     */
    public List<String> getMarkNames()
    {
        return markNames;
    }

    /**
     * Sets the start levels of the game (REQ-EDIT-015, ADR-0436): the level files a game starts from, which the stage
     * map puts in its first column and never reports as reached by no exit. A second call replaces them.
     *
     * @param keys The resource keys of the level files, in the resources of the levels (never {@code null}, no
     *            {@code null}); copied.
     * @throws IllegalArgumentException If the keys are {@code null} or hold {@code null}.
     */
    public void setStartLevels(List<ResourceKey> keys)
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
     * Returns the start levels of the game.
     *
     * @return The resource keys of the level files a game starts from; unmodifiable, empty when the game gives none.
     */
    public List<ResourceKey> getStartLevels()
    {
        return startLevels;
    }

    /**
     * Adds a drawing of the game over the view of a level (ADR-0445): the window calls the drawings, in the order they
     * were added, each time it paints the view of a level tab, so that a game shows what its objects do (the path of a
     * platform, the reach of a shooter) from its own types. A game that adds none sees the level as the engine draws
     * it.
     *
     * @param drawing The drawing (never {@code null}).
     * @throws IllegalArgumentException If the drawing is {@code null}.
     */
    public void addDrawing(LevelDrawing drawing)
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
     * @return The drawings, in the order they were added; unmodifiable, empty when the game gives none.
     */
    public List<LevelDrawing> getDrawings()
    {
        return drawings;
    }

    /**
     * Gives the hook that starts the game at a point of a level (ADR-0446): the window offers
     * {@code Game > Play from cursor} on a level tab, which calls it with the level as edited and the cell under the
     * pointer, to test a passage without playing the whole stage. A second call replaces the hook.
     *
     * @param hook The hook of the game (never {@code null}).
     * @throws IllegalArgumentException If the hook is {@code null}.
     */
    public void setPlayFrom(PlayFrom hook)
    {
        if (hook == null)
        {
            throw new IllegalArgumentException("Play from must not be null");
        }
        playFrom = hook;
    }

    /**
     * Returns the hook that starts the game at a point of a level.
     *
     * @return The hook given, {@code null} if the launcher gives none: the window then refuses to play from the cursor.
     */
    public PlayFrom getPlayFrom()
    {
        return playFrom;
    }
}
