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
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLoader;
import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.level.ValuesCheck;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The level and images of {@link LevelSceneExample}: the level file read with its tileset file and the check of the
 * values of its objects, the tile map of its tile layer, the sky, the runner and the crate; released on close.
 */
final class LevelSceneAssets
{
    /** The images of the tiles, the crate among them. */
    static final ResourceKey TILES = new ResourceKey("composition/hills/tiles.png");
    /** The name of the tile layer of the level. */
    static final String GROUND = "ground";

    /** The resources. */
    private final Resources resources;
    /** The image cache. */
    private final ImageCache images;
    /** The sheets of the tilesets. */
    private final SheetGroup sheets;
    /** The level. */
    private final Level level;
    /** The tile maps of the level. */
    private LevelMaps maps;
    /** The sky. */
    private final Image sky;
    /** The runner. */
    private final Image runner;
    /** The tiles, for the crate. */
    private final Image tileImage;

    /**
     * Loads the level and the images.
     *
     * @param resources The resources of the example.
     * @param textures The texture store of the render backend.
     * @param check The check of the values of the objects of the level.
     */
    LevelSceneAssets(Resources resources, TextureStore textures, ValuesCheck check)
    {
        super();

        this.resources = resources;
        images = new ImageCache(resources, textures);
        sheets = new SheetGroup(images);
        level = new LevelLoader(resources).withCheck(check).load(LevelSceneExample.LEVEL);
        maps = LevelMaps.create(level, sheets, resources);
        sky = images.load(HillsFiles.SKY);
        runner = images.load(HillsFiles.HERO);
        tileImage = images.load(TILES);
    }

    /**
     * Creates the sky layer, fixed behind the level.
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
     * Returns the level.
     *
     * @return The level.
     */
    Level getLevel()
    {
        return level;
    }

    /**
     * Returns the tile maps of the level.
     *
     * @return The maps, one per tile layer.
     */
    LevelMaps getMaps()
    {
        return maps;
    }

    /**
     * Creates the tile maps of the level again, as its file has them.
     *
     * @return The maps they replace, to close once nothing shows them.
     */
    LevelMaps reloadMaps()
    {
        final LevelMaps old = maps;
        maps = LevelMaps.create(level, sheets, resources);
        return old;
    }

    /**
     * Returns the tile map of the ground.
     *
     * @return The map, placed at the origin with the tile size of the level.
     */
    TileMap getMap()
    {
        return maps.getLayers().getMap(GROUND);
    }

    /**
     * Returns the image of the runner.
     *
     * @return The image.
     */
    Image getRunner()
    {
        return runner;
    }

    /**
     * Returns the image of the tiles.
     *
     * @return The image.
     */
    Image getTiles()
    {
        return tileImage;
    }

    /**
     * Releases the level and the images.
     */
    void release()
    {
        maps.getLayers().close();
        sheets.release();
        tileImage.release();
        runner.release();
        sky.release();
    }
}
