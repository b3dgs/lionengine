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
package com.b3dgs.lionengine.examples.shadow;

import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The tiles and the map of {@link CaveExample}. The map is drawn in the code; a game loads it from a file.
 */
final class CaveArt
{
    /** Tileset of the cave. */
    static final ResourceKey TILES = new ResourceKey("cave.png");
    /** Folder of the example on the class path. */
    private static final String ROOT = "com/b3dgs/lionengine/examples/shadow";
    /** Tile of the rocks, the first of the image; the floor is the second. */
    private static final int ROCK = 0;
    /** Rock in the drawing of the cave. */
    private static final char ROCK_SIGN = '#';
    /** The cave, from its top row, a line for each. */
    private static final String CAVE = """
                                       ####################
                                       #......#...........#
                                       #......#...........#
                                       #......#....##.....#
                                       #...........##.....#
                                       #..................#
                                       #......#...........#
                                       ############..######
                                       #..................#
                                       #..................#
                                       #.............#....#
                                       #...#..............#
                                       #.............#....#
                                       #..................#
                                       ####################
                                       """;

    /**
     * Private constructor.
     */
    private CaveArt()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the resources that hold the image of the tiles, in the files of the class path.
     *
     * @return The resources.
     */
    static Resources createResources()
    {
        return new Resources(new ClassPathProvider(CaveArt.class.getClassLoader(), ROOT));
    }

    /**
     * Fills the map, its rocks solid.
     *
     * @param map The map, of the size of the cave.
     */
    static void fill(TileMap map)
    {
        map.getTileset().setCollision(ROCK, TileCollision.SOLID);
        for (int ty = 0; ty < map.getHeight(); ty++)
        {
            final int row = (map.getHeight() - 1 - ty) * (map.getWidth() + 1);
            for (int tx = 0; tx < map.getWidth(); tx++)
            {
                map.set(tx, ty, CAVE.charAt(row + tx) == ROCK_SIGN ? ROCK : ROCK + 1);
            }
        }
    }
}
