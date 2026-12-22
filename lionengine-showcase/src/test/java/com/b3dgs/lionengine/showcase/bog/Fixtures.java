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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.PackagedResources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * The maps of the game loaded headless, as the assets load them, for the tests of the rules.
 */
public final class Fixtures implements AutoCloseable
{
    /** A step of the rules, in seconds. */
    public static final double STEP = 1.0 / 60.0;

    /** The resources of the game. */
    private final Resources resources = PackagedResources.create(Maps.class);
    /** The sheets. */
    private final SheetGroup group = new SheetGroup(new ImageCache(resources, new RecordingBackend().getTextureStore()));
    /** The maps. */
    private final Maps maps = new Maps(resources, group);

    /**
     * Loads the maps.
     */
    public Fixtures()
    {
        super();
    }

    /**
     * Returns the resources of the game.
     *
     * @return The resources.
     */
    public Resources getResources()
    {
        return resources;
    }

    /**
     * Returns the sheets.
     *
     * @return The sheet group.
     */
    public SheetGroup getGroup()
    {
        return group;
    }

    /**
     * Returns the maps.
     *
     * @return The maps.
     */
    public Maps getMaps()
    {
        return maps;
    }

    /**
     * Builds the passability of a level with the footprints of its town halls and mines, as a match does.
     *
     * @param level The level.
     * @return The passability.
     */
    static Ground ground(Level level)
    {
        final Ground ground = new Ground(Level.SIZE, Level.SIZE);
        ground.read(level);
        for (int side = 1; side <= Side.COUNT; side++)
        {
            ground.occupy(level.getStartX(side), level.getStartY(side), Kind.GREAT_HUT.getSize(), true);
        }
        for (final MineSpot mine : level.getMines())
        {
            ground.occupy(mine.x(), mine.y(), Mine.SIZE, true);
        }
        return ground;
    }

    /**
     * Lists the trees of a level.
     *
     * @param level The level.
     * @return {@code true} for each cell of the forest layer that holds a tree, row by row from the bottom.
     */
    private static boolean[] trees(Level level)
    {
        final boolean[] trees = new boolean[Level.SIZE * Level.SIZE];
        for (int y = 0; y < Level.SIZE; y++)
        {
            for (int x = 0; x < Level.SIZE; x++)
            {
                trees[y * Level.SIZE + x] = !level.getMap(Level.FOREST_LAYER).isEmpty(x, y);
            }
        }
        return trees;
    }

    /**
     * Counts the trees with wood of a match.
     *
     * @param match The match.
     * @return The count.
     */
    public static int countTrees(Match match)
    {
        int count = 0;
        for (int cell = 0; cell < Level.SIZE * Level.SIZE; cell++)
        {
            count += match.getRealm().getWoods().isTree(cell % Level.SIZE, cell / Level.SIZE) ? 1 : 0;
        }
        return count;
    }

    /**
     * Checks a level.
     *
     * @param level The level.
     * @return The checks.
     */
    public static MapCheck check(Level level)
    {
        return new MapCheck(ground(level),
                            trees(level),
                            new int[]
                            {
                                level.getStartX(1), level.getStartY(1), level.getStartX(2), level.getStartY(2)
                            },
                            level.getMines(),
                            Kind.GREAT_HUT.getSize());
    }

    @Override
    public void close()
    {
        maps.close();
        group.release();
    }
}
