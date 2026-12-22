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
package com.b3dgs.lionengine.editor.view;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.Theme;
import com.b3dgs.lionengine.graphics.ThemeFade;
import com.b3dgs.lionengine.graphics.ThemeLoader;
import com.b3dgs.lionengine.graphics.ThemeView;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The themes a {@link LevelThemePreview} draws (REQ-RASTER-007, ADR-0441): the theme of the document, the second theme
 * and the fade between them, built together in the texture store of the view and closed together: the fade first, then
 * the themes.
 */
final class LevelThemeSet
{
    /**
     * Builds the theme of a file and, when a second file is given, the second theme and the fade to it.
     *
     * @param files The resources serving the theme files and the files they name.
     * @param first The key of the theme of the document.
     * @param second The key of the second theme, {@code null} for none.
     * @param cache The image cache of the view.
     * @param textures The texture store of the view.
     * @param lines The height of the logical frame, the lines of the themes.
     * @return The themes, to close, the fade at its first step.
     * @throws com.b3dgs.lionengine.DefinitionException If a theme or a file it names is not valid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a file or an image is missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the palette image cannot be decoded.
     * @throws IllegalArgumentException If the themes cannot be faded: other source colors, or other numbers of lines.
     * @throws UnsupportedOperationException If a gradation is asked and the texture store holds no raster resource.
     */
    static LevelThemeSet build(Resources files,
                               ResourceKey first,
                               ResourceKey second,
                               ImageCache cache,
                               TextureStore textures,
                               int lines)
    {
        final LevelThemeSet set = new LevelThemeSet();
        boolean built = false;
        try
        {
            final ThemeLoader loader = new ThemeLoader(files);
            set.theme = createTheme(loader, first, cache, textures, lines);
            if (second != null)
            {
                set.other = createTheme(loader, second, cache, textures, lines);
                set.fade = createFade(set.theme, set.other);
            }
            built = true;
        }
        finally
        {
            if (!built)
            {
                set.close();
            }
        }
        return set;
    }

    /**
     * Creates a theme.
     *
     * @param loader The loader of the theme files.
     * @param key The key of the theme.
     * @param cache The image cache of the view.
     * @param textures The texture store of the view.
     * @param lines The height of the logical frame.
     * @return The theme, to close.
     */
    private static Theme createTheme(ThemeLoader loader,
                                     ResourceKey key,
                                     ImageCache cache,
                                     TextureStore textures,
                                     int lines)
    {
        return new Theme(loader.load(key), cache, textures, lines);
    }

    /**
     * Creates the fade between two themes.
     *
     * @param from The first theme.
     * @param to The second theme.
     * @return The fade, to close before the themes.
     */
    private static ThemeFade createFade(Theme from, Theme to)
    {
        return new ThemeFade(from, to);
    }

    /** The theme of the document. */
    private Theme theme;
    /** The second theme, {@code null} for none. */
    private Theme other;
    /** The fade, {@code null} without second theme. */
    private ThemeFade fade;

    /**
     * Creates an empty set.
     */
    private LevelThemeSet()
    {
        super();
    }

    /**
     * Returns the theme of the document.
     *
     * @return The theme.
     */
    Theme getTheme()
    {
        return theme;
    }

    /**
     * Returns the second theme.
     *
     * @return The theme, {@code null} for none.
     */
    Theme getSecond()
    {
        return other;
    }

    /**
     * Returns the fade.
     *
     * @return The fade, {@code null} without second theme.
     */
    ThemeFade getFade()
    {
        return fade;
    }

    /**
     * Returns what the level is drawn with.
     *
     * @return The fade, else the theme.
     */
    ThemeView getView()
    {
        return fade == null ? theme : fade;
    }

    /**
     * Closes the fade, then the second theme and the theme.
     */
    void close()
    {
        if (fade != null)
        {
            fade.close();
        }
        if (other != null)
        {
            other.close();
        }
        if (theme != null)
        {
            theme.close();
        }
    }
}
