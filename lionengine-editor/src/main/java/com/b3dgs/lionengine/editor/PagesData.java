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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * What a game gives the editor for its interface pages, held by the {@link EditorRegistry}
 * ({@link EditorRegistry#getPages()}, ADR-0594): the theme its pages are drawn with and the strings of one language.
 *
 * <p>
 * Both are absent at first: the pages are then drawn with the font and the colors of the editor, and a key of the
 * strings as the key itself. Not thread-safe, as the registry.
 * </p>
 *
 * @since 11.0.0
 */
public final class PagesData
{
    /**
     * Creates the data of a registry, empty.
     *
     * @return The data.
     */
    static PagesData create()
    {
        return new PagesData();
    }

    /** The theme of the game, {@code null} for the one of the editor. */
    private PagesTheme theme;
    /** The key of the strings file, {@code null} when the game gives none. */
    private ResourceKey strings;

    /**
     * Creates the data, empty.
     */
    private PagesData()
    {
        super();
    }

    /**
     * Sets the theme the pages are drawn with.
     *
     * @param theme The theme of the game (never {@code null}).
     * @throws IllegalArgumentException If the theme is {@code null}.
     */
    public void setTheme(PagesTheme theme)
    {
        Checks.notNull(theme, "Pages theme");
        this.theme = theme;
    }

    /**
     * Returns the theme the pages are drawn with.
     *
     * @return The theme of the game, {@code null} for the one of the editor.
     */
    public PagesTheme getTheme()
    {
        return theme;
    }

    /**
     * Sets the strings the keys of the texts are read in.
     *
     * @param key The key of the strings file, relative to the resource root of the page files (never {@code null}).
     * @throws IllegalArgumentException If the key is {@code null}.
     */
    public void setStrings(ResourceKey key)
    {
        Checks.notNull(key, "Pages strings");
        strings = key;
    }

    /**
     * Returns the strings the keys of the texts are read in.
     *
     * @return The key of the strings file, {@code null} when the game gives none.
     */
    public ResourceKey getStrings()
    {
        return strings;
    }
}
