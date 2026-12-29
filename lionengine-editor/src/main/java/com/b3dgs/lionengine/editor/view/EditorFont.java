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
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The font of the editor, read from its own class path, for a view whose game gives none.
 *
 * @param sheets The sheets of the font, released by the caller.
 * @param font The font.
 */
record EditorFont(SheetGroup sheets, BitmapFont font)
{
    /** The font file. */
    private static final ResourceKey FONT_KEY = new ResourceKey("font/proportional.fnt");

    /**
     * Loads the font.
     *
     * @param textures The texture store of the view.
     * @return The font.
     */
    static EditorFont load(TextureStore textures)
    {
        final Resources own = new Resources(new ClassPathProvider(EditorFont.class));
        final SheetGroup sheets = new SheetGroup(EditorImages.createCache(own, textures));
        return new EditorFont(sheets, new FontLoader(own).load(sheets, FONT_KEY));
    }
}
