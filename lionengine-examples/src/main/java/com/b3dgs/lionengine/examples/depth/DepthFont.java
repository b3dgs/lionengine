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
package com.b3dgs.lionengine.examples.depth;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The font of the depth launchers: the proportional font of the graphics examples, read from its BMFont file packaged
 * with the classes, the one the debug examples draw with; {@link #release()} releases it (REQ-DOC-001, ADR-0254).
 *
 * <p>
 * The package rule keeps the launchers of this package from the font of the debug examples, a sibling package: this
 * record loads the same file.
 * </p>
 *
 * @param sheets The sheets holding the page image of the font.
 * @param font The font.
 * @since 11.0.0
 */
public record DepthFont(SheetGroup sheets, BitmapFont font)
{
    /** Folder of the font in the class path: the files of the graphics examples. */
    public static final String ROOT = "com/b3dgs/lionengine/examples/graphics";
    /** Key of the font file. */
    public static final ResourceKey FONT_KEY = new ResourceKey("fonts/proportional.fnt");

    /**
     * Loads the font.
     *
     * @param textures The texture store of the render backend.
     * @return The font, to release.
     */
    public static DepthFont load(TextureStore textures)
    {
        final Resources resources = new Resources(new ClassPathProvider(DepthFont.class.getClassLoader(), ROOT));
        final SheetGroup sheets = new SheetGroup(new ImageCache(resources, textures));
        return new DepthFont(sheets, new FontLoader(resources).load(sheets, FONT_KEY));
    }

    /**
     * Creates the style of the values drawn over a scene: from their left edge, in the colors of the font.
     *
     * @param layer The layer of the text.
     * @return The style.
     */
    static TextStyle createStyle(int layer)
    {
        return new TextStyle().layer(layer);
    }

    /**
     * Releases the page image of the font.
     */
    public void release()
    {
        sheets.release();
    }
}
