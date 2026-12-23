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

import java.util.ArrayList;
import java.util.List;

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
    /** Workers of a side at the start of a match. */
    public static final int WORKERS = Match.WORKERS;
    /** Gold of a side at the start of a match. */
    public static final int START_GOLD = Side.START_GOLD;
    /** Wood of a side at the start of a match. */
    public static final int START_WOOD = Side.START_WOOD;
    /** Number of the statistics of a side. */
    public static final int STATISTICS = Side.STATISTICS;
    /** Statistic of a side: the units trained. */
    public static final int TRAINED = Side.TRAINED;
    /** Statistic of a side: the units lost. */
    public static final int LOST = Side.LOST;
    /** Statistic of a side: the units of another side slain. */
    public static final int SLAIN = Side.SLAIN;
    /** Steps between two updates of the sight. */
    public static final int SIGHT_PERIOD = Sight.PERIOD;
    /** Least units of an army of the demo. */
    public static final int DEMO_LEAST = DemoBattle.LEAST;
    /** Distance of the front of each army of the demo from the middle of the map, in meters. */
    public static final double DEMO_FRONT = DemoBattle.FRONT;
    /** Time from the fall of the last soldier of a side to the end of a battle of the demo, in seconds. */
    public static final double DEMO_AFTER = DemoBattle.AFTER;
    /** Event: the message of a building complete. */
    public static final int CONSTRUCTION_COMPLETE = Events.CONSTRUCTION_COMPLETE;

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

    /**
     * Returns Mire Crossing as loaded, the map a match plays on a copy of.
     *
     * @param maps The maps.
     * @return The level.
     */
    public static Level crossing(Maps maps)
    {
        return maps.getCrossing();
    }

    /**
     * Returns Twin Barrows as loaded, the map a match plays on a copy of.
     *
     * @param maps The maps.
     * @return The level.
     */
    public static Level barrows(Maps maps)
    {
        return maps.getBarrows();
    }

    /**
     * Returns the mines of a level.
     *
     * @param level The level.
     * @return The column, the row and the gold of each mine in turn.
     */
    public static List<Integer> mines(Level level)
    {
        final List<Integer> mines = new ArrayList<>();
        for (final MineSpot mine : level.getMines())
        {
            mines.add(Integer.valueOf(mine.x()));
            mines.add(Integer.valueOf(mine.y()));
            mines.add(Integer.valueOf(mine.gold()));
        }
        return mines;
    }

    /**
     * Returns the place of the first mine of a level.
     *
     * @param level The level.
     * @return The column, then the row, of the bottom-left cell of its footprint.
     */
    public static int[] firstMine(Level level)
    {
        final MineSpot mine = level.getMines().get(0);
        return new int[]
        {
            mine.x(), mine.y()
        };
    }

    /**
     * Opens a match without fog on Mire Crossing, the goblins on side 1 and the skeletons on side 2.
     *
     * @param seed The seed of the match.
     * @return The match, to close.
     */
    public Match open(long seed)
    {
        return new Match(maps.getCrossing(), Faction.GOBLINS, Faction.SKELETONS, seed);
    }

    @Override
    public void close()
    {
        maps.close();
        group.release();
    }
}
