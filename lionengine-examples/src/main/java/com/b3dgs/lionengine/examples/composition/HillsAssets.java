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
package com.b3dgs.lionengine.examples.composition;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.ParallaxLayer;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TiledLayers;
import com.b3dgs.lionengine.tilemap.TiledMapLoader;

/**
 * The level and images of {@link PlatformGameExample}, owned by the game: loaded on creation, released by {@link
 * #release()} (ADR-0151).
 */
final class HillsAssets
{
    /** Vertical offset of the ridge, in pixels from the top of the view. */
    private static final double RIDGE_TOP = 84.0;
    /** Part of the camera scroll the ridge follows. */
    private static final double RIDGE_FACTOR = 0.5;

    /** The images. */
    private final ImageCache images;
    /** The tile sheets of the level. */
    private final SheetGroup sheets;
    /** The level: its tile map and its objects. */
    private final TiledLayers level;
    /** The sky image. */
    private final Image sky;
    /** The ridge image. */
    private final Image ridge;
    /** The hero image. */
    private final Image hero;

    /**
     * Loads the level and the images.
     *
     * @param resources The resources of the example.
     * @param textures The texture store of the render backend.
     */
    HillsAssets(Resources resources, TextureStore textures)
    {
        super();

        images = new ImageCache(resources, textures);
        sheets = new SheetGroup(images);
        level = new TiledMapLoader(resources).loadLayers(sheets, HillsFiles.LEVEL);
        getGround().setPlacement(0.0, 0.0, 1.0);
        sky = images.load(HillsFiles.SKY);
        ridge = images.load(HillsFiles.RIDGE);
        hero = images.load(HillsFiles.HERO);
    }

    /**
     * Creates the sky layer: fixed, not repeated.
     *
     * @return The layer.
     */
    ParallaxLayer createSky()
    {
        final ParallaxLayer layer = new ParallaxLayer(sky);
        layer.setFactor(0.0, 0.0);
        layer.setRepeat(false, false);
        return layer;
    }

    /**
     * Creates the ridge layer: half the horizontal scroll, repeated horizontally.
     *
     * @return The layer.
     */
    ParallaxLayer createRidge()
    {
        final ParallaxLayer layer = new ParallaxLayer(ridge);
        layer.setFactor(RIDGE_FACTOR, 0.0);
        layer.setOffset(0.0, RIDGE_TOP);
        return layer;
    }

    /**
     * Returns the level.
     *
     * @return The level.
     */
    TiledLayers getLevel()
    {
        return level;
    }

    /**
     * Returns the tile map of the level.
     *
     * @return The map of its one tile layer.
     */
    TileMap getGround()
    {
        return level.layers().getMap(LevelSceneAssets.GROUND);
    }

    /**
     * Returns the hero image.
     *
     * @return The image.
     */
    Image getHero()
    {
        return hero;
    }

    /**
     * Releases the map and the images.
     */
    void release()
    {
        level.layers().close();
        sheets.release();
        hero.release();
        ridge.release();
        sky.release();
    }
}
