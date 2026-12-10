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
package com.b3dgs.lionengine.examples.tilemap;

import com.b3dgs.lionengine.tilemap.AutoTileRules;

/**
 * The tiles of a pond tileset of two terrains and their auto-tiling rules, for {@link TerrainTransitionsExample}
 * (REQ-MAP-018, ADR-0318).
 *
 * <p>
 * The tileset has 100 tiles of 16 by 16 pixels, 10 by 10: two tiles of grass, of no terrain; the 47 shapes of mud
 * from {@link #MUD_FIRST} then a puddle, {@link #PUDDLE}, a variant of full mud; the 47 shapes of water from
 * {@link #WATER_FIRST}. The shapes of each terrain are those of {@link LakeTiles}, in the same order, full last. The
 * rules declare the tiles of each terrain, make the mud join the water, so that the mud runs under the water and only
 * the water draws a bank between them, declare the puddle, and give each terrain its 47 shape rules. They are written
 * in code here; a game writes them in a {@code lionengine.autotile} file of version {@code 2} next to its tileset
 * ({@link com.b3dgs.lionengine.tilemap.AutoTileRulesLoader}).
 * </p>
 *
 * @since 11.0.0
 */
public final class PondTiles
{
    /** Terrain of the mud. */
    public static final int MUD = 0;
    /** Terrain of the water. */
    public static final int WATER = 1;
    /** First tile of grass, of no terrain; the next tile is grass too. */
    public static final int GRASS = 0;
    /** First shape of the mud. */
    public static final int MUD_FIRST = 2;
    /** Full mud, every neighbor mud or water: the last shape of the mud. */
    public static final int MUD_FULL = MUD_FIRST + LakeTiles.OPEN_WATER;
    /** Puddle, a variant of full mud. */
    public static final int PUDDLE = MUD_FULL + 1;
    /** First shape of the water. */
    public static final int WATER_FIRST = PUDDLE + 1;
    /** Open water, every neighbor water: the last shape of the water. */
    public static final int WATER_FULL = WATER_FIRST + LakeTiles.OPEN_WATER;
    /** Number of tiles of the tileset image. */
    public static final int TILE_COUNT = 100;

    /**
     * Private constructor.
     */
    private PondTiles()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the auto-tiling rules of the pond: the terrains, the join of the mud to the water, the puddle and the
     * 47 shape rules of each terrain, those of {@link LakeTiles#createRules()} moved to the tiles of the terrain.
     *
     * @return The rules.
     */
    public static AutoTileRules createRules()
    {
        final AutoTileRules.Builder builder = new AutoTileRules.Builder().terrain(MUD, MUD_FIRST, PUDDLE)
                                                                         .terrain(WATER, WATER_FIRST, WATER_FULL)
                                                                         .join(MUD, WATER)
                                                                         .variant(MUD_FULL, PUDDLE);
        final AutoTileRules shapes = LakeTiles.createRules();
        for (int i = 0; i < shapes.size(); i++)
        {
            builder.add(MUD, shapes.getNeighbors(i), shapes.getCare(i), MUD_FIRST + shapes.getTile(i));
        }
        for (int i = 0; i < shapes.size(); i++)
        {
            builder.add(WATER, shapes.getNeighbors(i), shapes.getCare(i), WATER_FIRST + shapes.getTile(i));
        }
        return builder.build();
    }
}
