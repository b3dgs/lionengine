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
package com.b3dgs.lionengine.showcase.fell.app.stage;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.IndexMap;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The pictures of the stage, loaded once and released together. A picture of the landscape is drawn with the palette
 * of the hour; the lights and the motes keep their colors, or take a tint.
 */
final class Pictures
{
    /** Folder of the files. */
    private static final String FOLDER = "stage/";
    /** End of the name of a picture. */
    private static final String IMAGE = ".png";
    /** End of the name of a sheet. */
    private static final String SHEET = "-sheet.json";

    /** The image cache. */
    private final ImageCache cache;
    /** The sheets. */
    private final SheetGroup sheets;
    /** The reader of the sheets. */
    private final SheetLoader loader;
    /** The hours, for their palette. */
    private final Hours hours;
    /** The images loaded, to release. */
    private final List<Image> images = new ArrayList<>();

    /**
     * Creates the pictures; each one is loaded when it is first asked for, by the constructors of the stage.
     *
     * @param resources The resources of the game.
     * @param cache The image cache over the same resources.
     * @param hours The hours.
     */
    Pictures(Resources resources, ImageCache cache, Hours hours)
    {
        super();

        this.cache = cache;
        this.hours = hours;
        sheets = new SheetGroup(cache);
        loader = new SheetLoader(resources);
    }

    /**
     * Loads an image.
     *
     * @param name The name of its file, without folder and extension.
     * @return The image, released with the pictures.
     */
    Image load(String name)
    {
        final Image image = cache.load(new ResourceKey(FOLDER + name + IMAGE));
        images.add(image);
        return image;
    }

    /**
     * Loads a picture drawn in its own colors.
     *
     * @param name The name of its file, without folder and extension.
     * @return A sprite of it, its pivot in its middle.
     */
    Sprite light(String name)
    {
        return new Sprite(load(name));
    }

    /**
     * Loads a picture of the landscape.
     *
     * @param name The name of its file, without folder and extension.
     * @return A sprite of it, in the colors of the hour.
     */
    Sprite scenery(String name)
    {
        final Sprite sprite = light(name);
        sprite.setRaster(hours.bake(sprite.getImage()), hours.getColors());
        return sprite;
    }

    /**
     * Loads a sheet.
     *
     * @param name The name of its file, without folder and end.
     * @return The sheet, released with the pictures.
     */
    SpriteSheet sheet(String name)
    {
        return loader.load(sheets, new ResourceKey(FOLDER + name + SHEET));
    }

    /**
     * Creates sprites of a sheet of the landscape.
     *
     * @param name The name of its file, without folder and end.
     * @param count The number of sprites.
     * @return The sprites, in the colors of the hour, each with its own frame.
     */
    Sprite[] scenery(String name, int count)
    {
        final SpriteSheet sheet = sheet(name);
        final IndexMap map = hours.bake(sheet.getImage());
        final Sprite[] sprites = new Sprite[count];
        for (int i = 0; i < count; i++)
        {
            sprites[i] = new Sprite(sheet);
            sprites[i].setRaster(map, hours.getColors());
        }
        return sprites;
    }

    /**
     * Releases the images and the sheets.
     */
    void release()
    {
        sheets.release();
        for (final Image image : images)
        {
            image.release();
        }
    }
}
