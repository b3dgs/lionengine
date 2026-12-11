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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.graphics.Water;
import com.b3dgs.lionengine.graphics.WaterDefinition;
import com.b3dgs.lionengine.graphics.WaterLoader;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The live reloader of the water files ({@value WaterLoader#FORMAT}): gives the new definition of a changed file to
 * the waters the game built from it (ADR-0357, ADR-0349, REQ-EDIT-004).
 *
 * <p>
 * The game tells which water was built from which file ({@link #add(ResourceKey, Water)}) and forgets a water it
 * closes ({@link #remove(ResourceKey, Water)}). When the document of such a file changed,
 * {@link #reload(EditDocument)} reads the new {@link WaterDefinition} with {@link WaterLoader} through resources that
 * serve the bytes of the document under its key, then gives it to each water ({@link Water#setDefinition}): a
 * definition the reader refuses is refused before any water is changed, so none is. A water takes any definition, so
 * the next frame resolves and draws the new surface, tide, bands, ripple and colors.
 * </p>
 *
 * <p>
 * A water the game closed while it was still added is skipped, and reported as a refusal
 * ({@link IllegalArgumentException}) once the others are done, never as an {@link IllegalStateException} (owner
 * decision of 2026-12-11). The waters stay the game's: never closed here.
 * </p>
 *
 * <p>
 * Runtime thread only, with the {@link LiveEditor} it is registered on; a reload allocates (the file read again), at
 * the rate of the changes, and nothing is allocated while no file changes.
 * </p>
 *
 * @since 11.0.0
 */
public final class WaterReloader implements LiveReloader
{
    /** The resources of the game. */
    private final Resources resources;
    /** The waters, by the key of their file. */
    private final Map<ResourceKey, List<Water>> waters = new HashMap<>();

    /**
     * Creates a reloader with no water.
     *
     * @param resources The resources of the game, which serve the files the water files may refer to (never
     *            {@code null}).
     * @throws IllegalArgumentException If {@code resources} is {@code null}.
     */
    public WaterReloader(Resources resources)
    {
        if (resources == null)
        {
            throw new IllegalArgumentException("Resources must not be null");
        }
        this.resources = resources;
    }

    /**
     * Tells the reloader that a water was built from a water file.
     *
     * @param key The key of the file (never {@code null}).
     * @param water The water (never {@code null}); added once.
     * @throws IllegalArgumentException If an argument is {@code null}, or the water is already added for the key.
     */
    public void add(ResourceKey key, Water water)
    {
        checkArguments(key, water);
        List<Water> list = waters.get(key);
        if (list == null)
        {
            list = new ArrayList<>();
            waters.put(key, list);
        }
        if (indexOf(list, water) >= 0)
        {
            throw new IllegalArgumentException("Water already added for " + key);
        }
        list.add(water);
    }

    /**
     * Forgets a water, for example before the game closes it.
     *
     * @param key The key of its file (never {@code null}).
     * @param water The water (never {@code null}).
     * @return {@code true} if it was added for the key.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public boolean remove(ResourceKey key, Water water)
    {
        checkArguments(key, water);
        final List<Water> list = waters.get(key);
        final int index = list == null ? -1 : indexOf(list, water);
        if (index >= 0)
        {
            list.remove(index);
        }
        return index >= 0;
    }

    /**
     * Returns the number of waters of a file.
     *
     * @param key The key of the file.
     * @return The number of waters added for it and not removed.
     */
    public int getCount(ResourceKey key)
    {
        final List<Water> list = waters.get(key);
        return list == null ? 0 : list.size();
    }

    /**
     * Gives the new definition of the file to its waters; a file without water is left alone.
     *
     * @param document The document of the water file, just changed (never {@code null}).
     * @throws DefinitionException If the water reader refuses the new content; no water is changed.
     * @throws ResourceException If the file cannot be read.
     * @throws IllegalArgumentException If a water of the file was closed: the closed ones are skipped and the others
     *             changed.
     */
    @Override
    public void reload(EditDocument document)
    {
        final List<Water> list = waters.get(document.getKey());
        if (list != null && !list.isEmpty())
        {
            final WaterDefinition definition = WaterLoader.load(DocumentProvider.serve(document, resources),
                                                                document.getKey());
            int open = 0;
            for (int i = 0; i < list.size(); i++)
            {
                if (!list.get(i).isClosed())
                {
                    list.get(i).setDefinition(definition);
                    open++;
                }
            }
            if (open < list.size())
            {
                throw new IllegalArgumentException("Closed water skipped for " + document.getKey());
            }
        }
    }

    /**
     * Finds a water in a list, by identity.
     *
     * @param list The list.
     * @param water The water.
     * @return Its index, {@code -1} if absent.
     */
    private static int indexOf(List<Water> list, Water water)
    {
        int index = -1;
        for (int i = 0; index < 0 && i < list.size(); i++)
        {
            if (list.get(i) == water)
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Checks a key and a water.
     *
     * @param key The key.
     * @param water The water.
     * @throws IllegalArgumentException If one is {@code null}.
     */
    private static void checkArguments(ResourceKey key, Water water)
    {
        if (key == null || water == null)
        {
            throw new IllegalArgumentException("Key and water must not be null");
        }
    }
}
