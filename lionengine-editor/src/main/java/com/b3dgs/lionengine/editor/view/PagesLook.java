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

import com.b3dgs.lionengine.editor.EditorImages;
import com.b3dgs.lionengine.editor.PagesData;
import com.b3dgs.lionengine.editor.PagesTheme;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StringTableLoader;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.UiTheme;
import com.b3dgs.lionengine.ui.file.PagesContent;

/**
 * What the pages of a view are drawn with: the theme and the strings of the game, or the font of the editor when the
 * game gives none.
 */
final class PagesLook
{
    /** The resources of the page file. */
    private final Resources resources;
    /** The texture store of the view. */
    private final TextureStore textures;
    /** The images of the pages and of their theme. */
    private final ImageCache cache;
    /** The sheets of the font. */
    private final SheetGroup sheets;
    /** The theme. */
    private final UiTheme theme;
    /** The key of the strings, {@code null} for none. */
    private final ResourceKey strings;

    /**
     * Loads the theme.
     *
     * @param data What the game gives.
     * @param resources The resources of the page file.
     * @param textures The texture store of the view.
     */
    PagesLook(PagesData data, Resources resources, TextureStore textures)
    {
        super();

        this.resources = resources;
        this.textures = textures;
        strings = data.getStrings();
        cache = EditorImages.createCache(resources, textures);
        final PagesTheme given = data.getTheme();
        if (given == null)
        {
            final EditorFont font = EditorFont.load(textures);
            sheets = font.sheets();
            theme = new UiTheme(font.font());
        }
        else
        {
            sheets = new SheetGroup(cache);
            theme = given.create(sheets, resources);
        }
    }

    /**
     * Creates a screen with the theme.
     *
     * @return The screen, closed by the caller.
     */
    UiScreen createScreen()
    {
        return new UiScreen(theme, cache, textures);
    }

    /**
     * Creates the content of the pages, which stands in for what only the running game gives.
     *
     * @return The content, with the strings of the game as they are now.
     */
    PagesContent createContent()
    {
        final PagesContent content = PagesContent.createDraft();
        if (strings != null)
        {
            content.setStrings(new StringTableLoader(resources).load(strings));
        }
        return content;
    }

    /**
     * Releases the font.
     */
    void close()
    {
        sheets.release();
    }
}
