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
package com.b3dgs.lionengine.showcase.ridge.app;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.FontLoader;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.PackagedResources;

/**
 * The images the scenes share: the font of the texts and the white image of the fills. Loaded once, on the thread that
 * creates the game.
 */
final class Assets
{
    /** The font. */
    private static final ResourceKey FONT = new ResourceKey("fonts/proportional.fnt");
    /** The white image. */
    private static final ResourceKey WHITE = new ResourceKey("images/white.png");

    /**
     * Creates the resources of the files packaged with the game.
     *
     * @return The resources, serving the files under their keys.
     */
    static Resources createResources()
    {
        return PackagedResources.create(Assets.class);
    }

    /** The cache of the images. */
    private final ImageCache cache;
    /** The sheets of the font. */
    private final SheetGroup sheets;
    /** The font. */
    private final BitmapFont bitmapFont;
    /** The white image. */
    private final Image whiteImage;

    /**
     * Loads the images.
     *
     * @param resources The resources of the game.
     * @param textures The texture store of the render backend.
     */
    Assets(Resources resources, TextureStore textures)
    {
        super();

        cache = new ImageCache(resources, textures);
        sheets = new SheetGroup(cache);
        bitmapFont = new FontLoader(resources).load(sheets, FONT);
        whiteImage = cache.load(WHITE);
    }

    /**
     * Returns the cache of the images, which the screens of the menu share.
     *
     * @return The cache.
     */
    ImageCache getCache()
    {
        return cache;
    }

    /**
     * Returns the font.
     *
     * @return The font.
     */
    BitmapFont getFont()
    {
        return bitmapFont;
    }

    /**
     * Returns the white image, to tint and to stretch.
     *
     * @return The image.
     */
    Image getWhite()
    {
        return whiteImage;
    }

    /**
     * Releases the images.
     */
    void release()
    {
        sheets.release();
        whiteImage.release();
    }
}
