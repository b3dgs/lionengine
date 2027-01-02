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
package com.b3dgs.lionengine.showcase.demos.app;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.demos.DemoKit;

/**
 * The images of the menu and of the panel; each demo loads its own.
 */
final class Assets
{
    /** The font. */
    private static final ResourceKey FONT_KEY = new ResourceKey("fonts/proportional.fnt");
    /** Name of the background of the menu. */
    private static final String MENU_NAME = "menu";
    /** Name of the white pixel. */
    private static final String WHITE_NAME = "white";
    /** The white color. */
    private static final int WHITE_COLOR = 0xFFFFFFFF;

    /** The sheets of the font. */
    private final SheetGroup sheets;
    /** The font. */
    private final BitmapFont font;
    /** The background of the menu. */
    private final Image menu;
    /** A white pixel. */
    private final Image white;

    /**
     * Loads the images.
     *
     * @param resources The files.
     * @param textures The textures.
     */
    Assets(Resources resources, TextureStore textures)
    {
        final ImageCache cache = new ImageCache(resources, textures);
        sheets = new SheetGroup(cache);
        font = new FontLoader(resources).load(sheets, FONT_KEY);
        menu = cache.load(DemoKit.image(MENU_NAME));
        final PixelBuffer pixel = new PixelBuffer(1, 1);
        pixel.setPixel(0, 0, WHITE_COLOR);
        white = cache.add(FONT_KEY, WHITE_NAME, pixel);
    }

    /**
     * Returns the font.
     *
     * @return The font.
     */
    BitmapFont getFont()
    {
        return font;
    }

    /**
     * Returns the background of the menu.
     *
     * @return The background.
     */
    Image getMenu()
    {
        return menu;
    }

    /**
     * Returns a white pixel.
     *
     * @return The pixel.
     */
    Image getWhite()
    {
        return white;
    }

    /**
     * Releases the images.
     */
    void release()
    {
        menu.release();
        white.release();
        sheets.release();
    }
}
