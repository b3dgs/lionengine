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

import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.ui.file.Pages;
import com.b3dgs.lionengine.ui.file.PagesDefinition;

/**
 * The live reloader of the files of interface pages ({@link PagesDefinition#FORMAT}, REQ-EDIT-018, ADR-0595): the pages
 * created from a file take its new places and texts, with {@link Pages#follow(PagesDefinition)}, while they are shown.
 *
 * <p>
 * The game registers it on its {@link LiveEditor} and adds the pages it created, by the key of their file. A file
 * without pages added is left alone. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class PagesReloader implements LiveReloader
{
    /** The pages, by the key of their file. */
    private final ReloadTargets<Pages> targets = new ReloadTargets<>("Pages");

    /**
     * Creates a reloader with no pages.
     */
    public PagesReloader()
    {
        super();
    }

    /**
     * Tells the reloader that pages were created from a file.
     *
     * @param key The key of the file (never {@code null}).
     * @param pages The pages (never {@code null}); added once.
     * @throws IllegalArgumentException If an argument is {@code null}, or the pages are already added for the key.
     */
    public void add(ResourceKey key, Pages pages)
    {
        targets.add(key, pages);
    }

    /**
     * Forgets pages, for example before the game drops their screen.
     *
     * @param key The key of their file (never {@code null}).
     * @param pages The pages (never {@code null}).
     * @return {@code true} if they were added for the key.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public boolean remove(ResourceKey key, Pages pages)
    {
        return targets.remove(key, pages);
    }

    /**
     * Returns the number of pages added for a file.
     *
     * @param key The key of the file.
     * @return The number of {@link Pages} added for it and not removed.
     */
    public int getCount(ResourceKey key)
    {
        return targets.count(key);
    }

    /**
     * Gives the new content of the file to its pages.
     *
     * @param document The document of the file, just changed (never {@code null}).
     * @throws DefinitionException If the file is not a valid file of pages.
     * @throws IllegalArgumentException If the menu must be created again to show the new content, as described by
     *             {@link Pages#follow(PagesDefinition)}; the pages are left as they are then.
     */
    @Override
    public void reload(EditDocument document)
    {
        final List<Pages> list = targets.get(document.getKey());
        if (!list.isEmpty())
        {
            final PagesDefinition definition = PagesDefinition.read(document.getRoot());
            for (int i = 0; i < list.size(); i++)
            {
                list.get(i).follow(definition);
            }
        }
    }
}
