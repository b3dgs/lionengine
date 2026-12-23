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

import com.b3dgs.lionengine.composition.level.LevelChange;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLoader;
import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The game of {@link LevelStreamingExample}: its world, its image cache and sheet group, the level played (read at
 * once, as a game does for its first level) and the change of level.
 */
final class StreamingGame
{
    /** The name of the tile layer the runners walk on. */
    static final String GROUND = "ground";

    /** The resources. */
    private final Resources resources;
    /** The world. */
    private final LevelSceneWorld world = new LevelSceneWorld();
    /** The image cache. */
    private final ImageCache cache;
    /** The sheet group. */
    private final SheetGroup group;
    /** The objects of the levels. */
    private final LevelSceneObjects objects;
    /** The change of level. */
    private final LevelChange change;
    /** The level played. */
    private Level level;
    /** The maps of the level played. */
    private LevelMaps maps;
    /** The objects of the level played. */
    private long[] ids;

    /**
     * Creates the game and plays its first level.
     *
     * @param resources The resources of the levels.
     * @param textures The texture store of the render backend.
     */
    StreamingGame(Resources resources, TextureStore textures)
    {
        super();

        this.resources = resources;
        cache = new ImageCache(resources, textures);
        group = new SheetGroup(cache);
        objects = new LevelSceneObjects(world, resources);
        change = new LevelChange(world.getWorld(), objects.getBuilder(), world.getCollision(), GROUND);
        level = new LevelLoader(resources).withCheck(objects.getCheck()).load(LevelStreamingExample.FIRST);
        maps = LevelMaps.create(level, group, resources);
        ids = objects.build(level);
        world.getCollision().setTiles(maps.getLayers().getMap(GROUND));
    }

    /**
     * Records the level changed to.
     *
     * @param next The new level.
     * @param nextMaps The maps of the new level.
     * @param nextIds The objects of the new level.
     */
    void play(Level next, LevelMaps nextMaps, long[] nextIds)
    {
        level = next;
        maps = nextMaps;
        ids = nextIds;
    }

    /**
     * Closes the maps of the level played and releases the group.
     */
    void close()
    {
        maps.getLayers().close();
        group.release();
    }

    /**
     * Returns the resources.
     *
     * @return The resources.
     */
    Resources getResources()
    {
        return resources;
    }

    /**
     * Returns the world and its trait factories.
     *
     * @return The world.
     */
    LevelSceneWorld getWorld()
    {
        return world;
    }

    /**
     * Returns the objects of the levels.
     *
     * @return The objects.
     */
    LevelSceneObjects getObjects()
    {
        return objects;
    }

    /**
     * Returns the image cache.
     *
     * @return The cache.
     */
    ImageCache getCache()
    {
        return cache;
    }

    /**
     * Returns the sheet group.
     *
     * @return The group.
     */
    SheetGroup getGroup()
    {
        return group;
    }

    /**
     * Returns the change of level.
     *
     * @return The change.
     */
    LevelChange getChange()
    {
        return change;
    }

    /**
     * Returns the level played.
     *
     * @return The level.
     */
    Level getLevel()
    {
        return level;
    }

    /**
     * Returns the maps of the level played.
     *
     * @return The maps.
     */
    LevelMaps getMaps()
    {
        return maps;
    }

    /**
     * Returns the objects of the level played.
     *
     * @return The IDs.
     */
    long[] getIds()
    {
        return ids;
    }
}
