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
package com.b3dgs.lionengine.tilemap;

import com.b3dgs.lionengine.RandomSource;

/**
 * Two terrains of the 47 shapes of {@link BlobTiles} and their reference, computed without the auto-tiling of the map
 * (REQ-MAP-018, ADR-0318).
 *
 * <p>
 * Tileset of 128 tiles: mud from tile {@link #MUD_FIRST}, water from tile {@link #WATER_FIRST}, each its 47 shapes
 * then a variant of its full shape; tiles from {@link #GRASS} are of no terrain.
 * </p>
 */
final class TerrainTiles
{
    /** Terrain of the mud. */
    static final int MUD = 0;
    /** Terrain of the water. */
    static final int WATER = 1;
    /** First tile of the mud. */
    static final int MUD_FIRST = 0;
    /** First tile of the water. */
    static final int WATER_FIRST = 48;
    /** First tile of the grass, of no terrain. */
    static final int GRASS = 96;
    /** Number of tiles of the tileset. */
    static final int TILE_COUNT = 128;
    /** Offset of the full shape from the first tile of a terrain. */
    static final int FULL = BlobTiles.SHAPES - 1;
    /** Offset of the variant of the full shape from the first tile of a terrain. */
    static final int VARIANT = BlobTiles.SHAPES;
    /** Tiles of a terrain: its shapes and its variant. */
    private static final int TERRAIN_TILES = BlobTiles.SHAPES + 1;
    /** Tiles of no terrain. */
    private static final int GRASS_TILES = TILE_COUNT - GRASS;
    /** Kinds of a random cell: empty, grass, then three of mud and three of water. */
    private static final int KINDS = 8;
    /** Last kind of a random cell of mud. */
    private static final int LAST_MUD = 4;

    /**
     * Creates the helper.
     */
    private TerrainTiles()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the rules of the two terrains: the ranges, the joins, the variants of the full shapes and the 47 shape
     * rules of each terrain.
     *
     * @param mudJoinsWater {@code true} if the mud counts the water as its own.
     * @param waterJoinsMud {@code true} if the water counts the mud as its own.
     * @return The rules.
     */
    static AutoTileRules createRules(boolean mudJoinsWater, boolean waterJoinsMud)
    {
        final AutoTileRules.Builder builder = new AutoTileRules.Builder();
        builder.terrain(MUD, MUD_FIRST, MUD_FIRST + VARIANT).terrain(WATER, WATER_FIRST, WATER_FIRST + VARIANT);
        if (mudJoinsWater)
        {
            builder.join(MUD, WATER);
        }
        if (waterJoinsMud)
        {
            builder.join(WATER, MUD);
        }
        builder.variant(MUD_FIRST + FULL, MUD_FIRST + VARIANT).variant(WATER_FIRST + FULL, WATER_FIRST + VARIANT);
        BlobTiles.addRules(builder, MUD, MUD_FIRST);
        BlobTiles.addRules(builder, WATER, WATER_FIRST);
        return builder.build();
    }

    /**
     * Returns the terrain of a tile, by the ranges of the tileset.
     *
     * @param tile The tile, {@link TileMap#EMPTY} included.
     * @return The terrain, {@link AutoTileRules#NO_TERRAIN} for an empty cell or a tile of grass.
     */
    static int terrain(int tile)
    {
        final int terrain;
        if (tile >= MUD_FIRST && tile < WATER_FIRST)
        {
            terrain = MUD;
        }
        else if (tile >= WATER_FIRST && tile < GRASS)
        {
            terrain = WATER;
        }
        else
        {
            terrain = AutoTileRules.NO_TERRAIN;
        }
        return terrain;
    }

    /**
     * Returns the first tile of a terrain.
     *
     * @param terrain The terrain.
     * @return Its first tile.
     */
    static int first(int terrain)
    {
        return terrain == MUD ? MUD_FIRST : WATER_FIRST;
    }

    /**
     * Returns the terrain mask of a cell of a layer: a bit set for each neighbor outside or of a terrain the terrain of
     * the cell joins.
     *
     * @param layer The layer, {@code layer[ty][tx]}.
     * @param tx The horizontal coordinate of a cell of a terrain.
     * @param ty The vertical coordinate of a cell of a terrain.
     * @param mudJoinsWater {@code true} if the mud counts the water as its own.
     * @param waterJoinsMud {@code true} if the water counts the mud as its own.
     * @return The mask.
     */
    static int mask(int[][] layer, int tx, int ty, boolean mudJoinsWater, boolean waterJoinsMud)
    {
        final int terrain = terrain(layer[ty][tx]);
        final boolean joinsOther = terrain == MUD ? mudJoinsWater : waterJoinsMud;
        int mask = 0;
        for (int bit = 0; bit < BlobTiles.DX.length; bit++)
        {
            final int x = tx + BlobTiles.DX[bit];
            final int y = ty + BlobTiles.DY[bit];
            final boolean outside = y < 0 || y >= layer.length || x < 0 || x >= layer[0].length;
            final int other = outside ? AutoTileRules.NO_TERRAIN : terrain(layer[y][x]);
            final boolean joined = other == terrain || other != AutoTileRules.NO_TERRAIN && joinsOther;
            if (outside || joined)
            {
                mask |= 1 << bit;
            }
        }
        return mask;
    }

    /**
     * Returns the reference of a layer: each cell of a terrain the shape of its mask, kept when it holds that shape or
     * the variant of the full shape where the full shape is due; the other cells as they are.
     *
     * @param layer The layer, {@code layer[ty][tx]}.
     * @param mudJoinsWater {@code true} if the mud counts the water as its own.
     * @param waterJoinsMud {@code true} if the water counts the mud as its own.
     * @return The reference, a new array.
     */
    static int[][] reference(int[][] layer, boolean mudJoinsWater, boolean waterJoinsMud)
    {
        final int[][] expected = new int[layer.length][layer[0].length];
        for (int ty = 0; ty < layer.length; ty++)
        {
            for (int tx = 0; tx < layer[0].length; tx++)
            {
                final int tile = layer[ty][tx];
                final int terrain = terrain(tile);
                expected[ty][tx] = tile;
                if (terrain != AutoTileRules.NO_TERRAIN)
                {
                    final int shape = first(terrain)
                                      + BlobTiles.tile(mask(layer, tx, ty, mudJoinsWater, waterJoinsMud));
                    final boolean variant = tile == first(terrain) + VARIANT && shape == first(terrain) + FULL;
                    expected[ty][tx] = variant ? tile : shape;
                }
            }
        }
        return expected;
    }

    /**
     * Creates a random layer: each cell empty, grass, mud or water, of any tile of its kind.
     *
     * @param random The random source.
     * @param width The width in cells.
     * @param height The height in cells.
     * @return The layer, {@code layer[ty][tx]}.
     */
    static int[][] randomLayer(RandomSource random, int width, int height)
    {
        final int[][] layer = new int[height][width];
        for (int ty = 0; ty < height; ty++)
        {
            for (int tx = 0; tx < width; tx++)
            {
                layer[ty][tx] = randomTile(random);
            }
        }
        return layer;
    }

    /**
     * Draws a random cell: empty, grass, mud or water, of any tile of its kind.
     *
     * @param random The random source.
     * @return The tile, {@link TileMap#EMPTY} for an empty cell.
     */
    static int randomTile(RandomSource random)
    {
        final int kind = random.nextInt(KINDS);
        final int tile;
        if (kind == 0)
        {
            tile = TileMap.EMPTY;
        }
        else if (kind == 1)
        {
            tile = GRASS + random.nextInt(GRASS_TILES);
        }
        else
        {
            tile = (kind <= LAST_MUD ? MUD_FIRST : WATER_FIRST) + random.nextInt(TERRAIN_TILES);
        }
        return tile;
    }
}
