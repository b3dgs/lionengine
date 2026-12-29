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
package com.b3dgs.lionengine.edit.live;

import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.ui.file.Pages;

/**
 * What a game exposes to the selection of its in-game editor: its objects, each with its box, and its effects, each
 * with its position, and the key of the file each was built from (ADR-0335 decisions 1 and 3, ADR-0354, REQ-EDIT-004).
 *
 * <p>
 * Units: positions and sizes in meters, in world coordinates, Y up. An object is an entry with a box, given by its
 * center and its size; an effect (a particle emitter) is an entry with a position only, which the selection finds in
 * the square of {@value #EFFECT_SIZE} pixels of the frame centered on it. The id of an entry is the game's: the id of
 * its object in its world, or any number that tells apart the effects of one file. The editor selects the last listed
 * entry under the pointer, so an entry listed after another is chosen when both hold the pointer.
 * </p>
 *
 * <p>
 * The registry of the traits of the game, given at the creation, names the schemas of the parameters of the traits of
 * its object definitions ({@link TraitFactoryRegistry#getSchema(String)}): the inspector builds the page of a trait
 * from it. Without registry, the page of an object definition lists its traits with no parameter.
 * </p>
 *
 * <p>
 * The game lists its entries when it opens the interface, and keeps them current: {@link #move(int, double, double)}
 * an entry by its index at each step, or {@link #clear()} and list them again. An index is valid until the next
 * {@link #clear()}; the selection of the editor names its entry by file, id and kind, so a list built again keeps it.
 * The objects and effects stay the game's: the editor keeps their keys and ids, never the objects. Runtime thread only;
 * listing allocates only when the arrays grow, moving and clearing allocate nothing.
 * </p>
 *
 * <p>
 * <b>A level</b> (ADR-0385, level-format.md, "In a running game"). A game that follows its level with a
 * {@link LevelReloader} sets it before it opens the interface ({@link #setLevel(ResourceKey, List)}), with the
 * definitions it offers to place, and lists each object of the level with the key of the level file and, as id, the
 * index of the object in the order of the level (its object layers from the bottom, the objects of each layer in order:
 * the order of the IDs its builder returns), its box centered on the object. The interface then selects, drags, removes
 * and places the objects of the level ({@link LiveEditor}). The game lists them again after each reload
 * ({@link LevelGame#setLevel(com.b3dgs.lionengine.level.Level, long[])}): an object moved keeps its index, so its
 * selection is kept.
 * </p>
 *
 * <p>
 * <b>Interface pages</b> (ADR-0595). A game that creates its menu from a file of pages and follows it with a
 * {@link PagesReloader} sets them before it opens the interface ({@link #setPages(ResourceKey, Pages)}). While one of
 * these pages is the one open on its screen, the interface selects its widgets, moves and resizes them where they are
 * drawn. The game keeps drawing its screen, below the editor, and does not update it while the interface is open, so
 * that a press selects a button instead of activating it. For the development profile: a player lays out no page.
 * </p>
 *
 * @since 11.0.0
 */
public final class LiveObjects
{
    /** Side of the square in which an effect is selected, in pixels of the frame. */
    public static final int EFFECT_SIZE = 16;

    /** Separator of two numbers in a message. */
    private static final String SEPARATOR = ", ";
    /** Initial capacity of the arrays. */
    private static final int CAPACITY = 16;
    /** Name of the argument in the message of a check. */
    private static final String POSITION_NAME = "Position";
    /** Name of the argument in the message of a check. */
    private static final String KEY_NAME = "Key";

    /** The registry of the traits, {@code null} if none. */
    private final TraitFactoryRegistry traits;
    /** The key of the level, {@code null} if none. */
    private ResourceKey level;
    /** The key of the file of the pages, {@code null} if none. */
    private ResourceKey pagesKey;
    /** The pages, {@code null} if none. */
    private Pages pages;
    /** The definitions offered to place in the level. */
    private List<LevelObject> definitions = List.of();
    /** The files of the entries. */
    private ResourceKey[] files = new ResourceKey[CAPACITY];
    /** The ids of the entries. */
    private long[] ids = new long[CAPACITY];
    /** The horizontal centers, in meters. */
    private double[] xs = new double[CAPACITY];
    /** The vertical centers, in meters, Y up. */
    private double[] ys = new double[CAPACITY];
    /** The widths, in meters, {@code 0} for an effect. */
    private double[] widths = new double[CAPACITY];
    /** The heights, in meters, {@code 0} for an effect. */
    private double[] heights = new double[CAPACITY];
    /** The kinds: {@code true} for an effect. */
    private boolean[] effects = new boolean[CAPACITY];
    /** The number of entries. */
    private int count;

    /**
     * Creates an empty list without registry of traits, for a game that exposes only effects or files without traits.
     */
    public LiveObjects()
    {
        this(null);
    }

    /**
     * Creates an empty list with the registry of the traits of the game.
     *
     * @param traits The registry whose schemas name the parameters of the traits, {@code null} if none.
     */
    public LiveObjects(TraitFactoryRegistry traits)
    {
        this.traits = traits;
    }

    /**
     * Returns the registry of the traits.
     *
     * @return The registry given at the creation, {@code null} if none.
     */
    public TraitFactoryRegistry getTraits()
    {
        return traits;
    }

    /**
     * Sets the level whose objects the game lists, and the definitions it offers to place in it: the level mode of the
     * interface opened after it, as described in the class documentation.
     *
     * @param key The key of the level file the game loaded, the file the entries of its objects name (never
     *            {@code null}).
     * @param definitions The objects the game offers to place, each placed with its definition, name and values at the
     *            point chosen, its position replaced (never {@code null}, no {@code null} element, empty for none);
     *            copied.
     * @throws IllegalArgumentException If an argument is {@code null} or a definition is {@code null}.
     */
    public void setLevel(ResourceKey key, List<LevelObject> definitions)
    {
        Checks.notNull(key, KEY_NAME);
        Checks.notNull(definitions, "Definitions");
        for (int i = 0; i < definitions.size(); i++)
        {
            if (definitions.get(i) == null)
            {
                throw new IllegalArgumentException("Definition must not be null: " + i);
            }
        }
        level = key;
        this.definitions = List.copyOf(definitions);
    }

    /**
     * Returns the level.
     *
     * @return The key of the level file set, {@code null} if none.
     */
    public ResourceKey getLevel()
    {
        return level;
    }

    /**
     * Returns the definitions offered to place in the level.
     *
     * @return The definitions set with the level, none before; unmodifiable.
     */
    public List<LevelObject> getDefinitions()
    {
        return definitions;
    }

    /**
     * Sets the interface pages the editor lays out: the page mode of the interface opened after it, as described in the
     * class documentation.
     *
     * @param key The key of the file the pages were created from (never {@code null}).
     * @param pages The pages (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public void setPages(ResourceKey key, Pages pages)
    {
        Checks.notNull(key, KEY_NAME);
        Checks.notNull(pages, "Pages");
        pagesKey = key;
        this.pages = pages;
    }

    /**
     * Returns the file of the interface pages.
     *
     * @return The key set with the pages, {@code null} if none.
     */
    public ResourceKey getPagesKey()
    {
        return pagesKey;
    }

    /**
     * Returns the interface pages the editor lays out.
     *
     * @return The pages set, {@code null} if none.
     */
    public Pages getPages()
    {
        return pages;
    }

    /**
     * Lists an object with its box.
     *
     * @param file The key of the definition file it was built from (never {@code null}).
     * @param id The id of the object in its world.
     * @param x The horizontal center of its box, in meters.
     * @param y The vertical center of its box, in meters, Y up.
     * @param width The width of its box, in meters (positive and finite).
     * @param height The height of its box, in meters (positive and finite).
     * @return The index of the entry, valid until {@link #clear()}.
     * @throws IllegalArgumentException If the file is {@code null}, a coordinate not finite or a size not positive and
     *             finite.
     */
    public int addObject(ResourceKey file, long id, double x, double y, double width, double height)
    {
        if (!(width > 0.0 && height > 0.0 && Double.isFinite(width) && Double.isFinite(height)))
        {
            throw new IllegalArgumentException("Size not positive and finite: " + width + SEPARATOR + height);
        }
        return add(file, id, x, y, width, height, false);
    }

    /**
     * Lists an effect with its position.
     *
     * @param file The key of the particle file it was built from (never {@code null}).
     * @param id The id the game gives the effect, which tells apart the effects of one file.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters, Y up.
     * @return The index of the entry, valid until {@link #clear()}.
     * @throws IllegalArgumentException If the file is {@code null} or a coordinate not finite.
     */
    public int addEffect(ResourceKey file, long id, double x, double y)
    {
        return add(file, id, x, y, 0.0, 0.0, true);
    }

    /**
     * Moves an entry: the center of the box of an object, the position of an effect. Allocates nothing.
     *
     * @param index The index of the entry, in {@code [0, getCount())}.
     * @param x The new horizontal center or position, in meters.
     * @param y The new vertical center or position, in meters, Y up.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCount())}.
     * @throws IllegalArgumentException If a coordinate is not finite.
     */
    public void move(int index, double x, double y)
    {
        checkIndex(index);
        Checks.finite(x, y, POSITION_NAME);
        xs[index] = x;
        ys[index] = y;
    }

    /**
     * Removes every entry. Allocates nothing.
     */
    public void clear()
    {
        Arrays.fill(files, 0, count, null);
        count = 0;
    }

    /**
     * Returns the number of entries.
     *
     * @return The entries listed since the last {@link #clear()}.
     */
    public int getCount()
    {
        return count;
    }

    /**
     * Returns the file of an entry.
     *
     * @param index The index of the entry, in {@code [0, getCount())}.
     * @return The key of the file it was built from.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCount())}.
     */
    public ResourceKey getFile(int index)
    {
        checkIndex(index);
        return files[index];
    }

    /**
     * Returns the id of an entry.
     *
     * @param index The index of the entry, in {@code [0, getCount())}.
     * @return The id given by the game.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCount())}.
     */
    public long getId(int index)
    {
        checkIndex(index);
        return ids[index];
    }

    /**
     * Tells whether an entry is an effect.
     *
     * @param index The index of the entry, in {@code [0, getCount())}.
     * @return {@code true} for an effect, {@code false} for an object.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCount())}.
     */
    public boolean isEffect(int index)
    {
        checkIndex(index);
        return effects[index];
    }

    /**
     * Returns the horizontal center of the box of an object or the position of an effect.
     *
     * @param index The index of the entry, in {@code [0, getCount())}.
     * @return The coordinate, in meters.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCount())}.
     */
    public double getX(int index)
    {
        checkIndex(index);
        return xs[index];
    }

    /**
     * Returns the vertical center of the box of an object or the position of an effect.
     *
     * @param index The index of the entry, in {@code [0, getCount())}.
     * @return The coordinate, in meters, Y up.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCount())}.
     */
    public double getY(int index)
    {
        checkIndex(index);
        return ys[index];
    }

    /**
     * Returns the width of the box of an entry.
     *
     * @param index The index of the entry, in {@code [0, getCount())}.
     * @return The width, in meters, {@code 0} for an effect.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCount())}.
     */
    public double getWidth(int index)
    {
        checkIndex(index);
        return widths[index];
    }

    /**
     * Returns the height of the box of an entry.
     *
     * @param index The index of the entry, in {@code [0, getCount())}.
     * @return The height, in meters, {@code 0} for an effect.
     * @throws IndexOutOfBoundsException If the index is outside {@code [0, getCount())}.
     */
    public double getHeight(int index)
    {
        checkIndex(index);
        return heights[index];
    }

    /**
     * Finds an entry. Allocates nothing.
     *
     * @param file The key of its file.
     * @param id Its id.
     * @param effect {@code true} for an effect.
     * @return The index of the last entry of that file, id and kind, {@code -1} if none.
     */
    int find(ResourceKey file, long id, boolean effect)
    {
        int found = -1;
        for (int i = count - 1; i >= 0 && found < 0; i--)
        {
            if (ids[i] == id && effects[i] == effect && files[i].equals(file))
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Adds an entry.
     *
     * @param file The key of its file.
     * @param id Its id.
     * @param x The horizontal center.
     * @param y The vertical center.
     * @param width The width, {@code 0} for an effect.
     * @param height The height, {@code 0} for an effect.
     * @param effect {@code true} for an effect.
     * @return The index of the entry.
     * @throws IllegalArgumentException If the file is {@code null} or a coordinate not finite.
     */
    private int add(ResourceKey file, long id, double x, double y, double width, double height, boolean effect)
    {
        Checks.notNull(file, "File");
        Checks.finite(x, y, POSITION_NAME);
        if (count == files.length)
        {
            grow();
        }
        files[count] = file;
        ids[count] = id;
        xs[count] = x;
        ys[count] = y;
        widths[count] = width;
        heights[count] = height;
        effects[count] = effect;
        count++;
        return count - 1;
    }

    /**
     * Doubles the capacity of the arrays.
     */
    private void grow()
    {
        final int capacity = files.length * 2;
        files = Arrays.copyOf(files, capacity);
        ids = Arrays.copyOf(ids, capacity);
        xs = Arrays.copyOf(xs, capacity);
        ys = Arrays.copyOf(ys, capacity);
        widths = Arrays.copyOf(widths, capacity);
        heights = Arrays.copyOf(heights, capacity);
        effects = Arrays.copyOf(effects, capacity);
    }

    /**
     * Checks an index.
     *
     * @param index The index.
     * @throws IndexOutOfBoundsException If outside {@code [0, getCount())}.
     */
    private void checkIndex(int index)
    {
        if (index < 0 || index >= count)
        {
            throw new IndexOutOfBoundsException("Index outside [0, " + count + "): " + index);
        }
    }
}
