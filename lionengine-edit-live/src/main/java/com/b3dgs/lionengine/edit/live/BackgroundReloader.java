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
import com.b3dgs.lionengine.graphics.Background;
import com.b3dgs.lionengine.graphics.BackgroundDefinition;
import com.b3dgs.lionengine.graphics.BackgroundLoader;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The live reloader of the background files ({@value BackgroundLoader#FORMAT}): gives the new definition of a changed
 * file to the backgrounds the game built from it (ADR-0355, ADR-0349, REQ-EDIT-004).
 *
 * <p>
 * The game tells which background was built from which file ({@link #add(ResourceKey, Background)}) and forgets a
 * background it closes ({@link #remove(ResourceKey, Background)}). When the document of such a file changed,
 * {@link #reload(EditDocument)} reads the new {@link BackgroundDefinition} with {@link BackgroundLoader} through
 * resources that serve the bytes of the document under its key, the other files from the resources of the game. It
 * checks it on every background of the file ({@link Background#checkDefinition(BackgroundDefinition)}) before it gives
 * it to any ({@link Background#setDefinition(BackgroundDefinition)}): a definition of other layers, names or images is
 * refused for all of them, none changed. The next render of each background draws the new values, the planes kept in
 * place at the scroll of their last render.
 * </p>
 *
 * <p>
 * A background the game closed while it was still added is skipped, and reported as a refusal
 * ({@link IllegalArgumentException}) once the others are done, never as an {@link IllegalStateException} (owner
 * decision of 2026-12-11). The backgrounds stay the game's: never closed here.
 * </p>
 *
 * <p>
 * Runtime thread only, with the {@link LiveEditor} it is registered on; a reload allocates (the file read again), at
 * the rate of the changes, and nothing is allocated while no file changes.
 * </p>
 *
 * @since 11.0.0
 */
public final class BackgroundReloader implements LiveReloader
{
    /** The resources of the game. */
    private final Resources resources;
    /** The backgrounds, by the key of their file. */
    private final Map<ResourceKey, List<Background>> backgrounds = new HashMap<>();

    /**
     * Creates a reloader with no background.
     *
     * @param resources The resources of the game, which serve the files the background files refer to (never
     *            {@code null}).
     * @throws IllegalArgumentException If {@code resources} is {@code null}.
     */
    public BackgroundReloader(Resources resources)
    {
        if (resources == null)
        {
            throw new IllegalArgumentException("Resources must not be null");
        }
        this.resources = resources;
    }

    /**
     * Tells the reloader that a background was built from a background file.
     *
     * @param key The key of the file (never {@code null}).
     * @param background The background (never {@code null}); added once.
     * @throws IllegalArgumentException If an argument is {@code null}, or the background is already added for the key.
     */
    public void add(ResourceKey key, Background background)
    {
        checkArguments(key, background);
        List<Background> list = backgrounds.get(key);
        if (list == null)
        {
            list = new ArrayList<>();
            backgrounds.put(key, list);
        }
        if (indexOf(list, background) >= 0)
        {
            throw new IllegalArgumentException("Background already added for " + key);
        }
        list.add(background);
    }

    /**
     * Forgets a background, for example before the game closes it.
     *
     * @param key The key of its file (never {@code null}).
     * @param background The background (never {@code null}).
     * @return {@code true} if it was added for the key.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public boolean remove(ResourceKey key, Background background)
    {
        checkArguments(key, background);
        final List<Background> list = backgrounds.get(key);
        final int index = list == null ? -1 : indexOf(list, background);
        if (index >= 0)
        {
            list.remove(index);
        }
        return index >= 0;
    }

    /**
     * Returns the number of backgrounds of a file.
     *
     * @param key The key of the file.
     * @return The number of backgrounds added for it and not removed.
     */
    public int getCount(ResourceKey key)
    {
        final List<Background> list = backgrounds.get(key);
        return list == null ? 0 : list.size();
    }

    /**
     * Gives the new definition of the file to its backgrounds; a file without background is left alone.
     *
     * @param document The document of the background file, just changed (never {@code null}).
     * @throws DefinitionException If the background reader refuses the new content.
     * @throws ResourceException If the file or an image it names cannot be read.
     * @throws IllegalArgumentException If the new definition has other layers, names or images than a background's, or
     *             a background of the file was closed; in the first case no background is changed, in the second the
     *             closed ones are skipped and the others changed.
     */
    @Override
    public void reload(EditDocument document)
    {
        final List<Background> list = backgrounds.get(document.getKey());
        if (list != null && !list.isEmpty())
        {
            final BackgroundDefinition definition = BackgroundLoader.load(DocumentProvider.serve(document, resources),
                                                                          document.getKey());
            final int open = checkAll(list, definition);
            for (int i = 0; i < list.size(); i++)
            {
                if (!list.get(i).isClosed())
                {
                    list.get(i).setDefinition(definition);
                }
            }
            if (open < list.size())
            {
                throw new IllegalArgumentException("Closed background skipped for " + document.getKey());
            }
        }
    }

    /**
     * Checks that every open background can take a definition, changing none.
     *
     * @param list The backgrounds.
     * @param definition The new definition.
     * @return The number of open backgrounds.
     * @throws IllegalArgumentException If a background refuses the definition.
     */
    private static int checkAll(List<Background> list, BackgroundDefinition definition)
    {
        int open = 0;
        for (int i = 0; i < list.size(); i++)
        {
            final Background background = list.get(i);
            if (!background.isClosed())
            {
                background.checkDefinition(definition);
                open++;
            }
        }
        return open;
    }

    /**
     * Finds a background in a list, by identity.
     *
     * @param list The list.
     * @param background The background.
     * @return Its index, {@code -1} if absent.
     */
    private static int indexOf(List<Background> list, Background background)
    {
        int index = -1;
        for (int i = 0; index < 0 && i < list.size(); i++)
        {
            if (list.get(i) == background)
            {
                index = i;
            }
        }
        return index;
    }

    /**
     * Checks a key and a background.
     *
     * @param key The key.
     * @param background The background.
     * @throws IllegalArgumentException If one is {@code null}.
     */
    private static void checkArguments(ResourceKey key, Background background)
    {
        if (key == null || background == null)
        {
            throw new IllegalArgumentException("Key and background must not be null");
        }
    }
}
