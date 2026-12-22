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
package com.b3dgs.lionengine.showcase.hollow;

import java.util.Arrays;

import com.b3dgs.lionengine.RandomSource;

/**
 * A ground of a random level: the plain tile the auto-tiling shapes, and the tiles that vary it where it stays plain
 * (ADR-0313).
 */
enum Ground
{
    /** Grass: the plain tiles most often, then each one with a detail once. */
    GRASS(Tiles.GRASS, mix(new int[]
    {
        0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3
    }, Tiles.GRASS_DETAILS, Tiles.GRASS_DETAIL_COUNT, 1)),
    /** Dirt: the plain tile as often as the variants together. */
    DIRT(Tiles.DIRT, mix(new int[]
    {
        Tiles.DIRT, Tiles.DIRT, Tiles.DIRT, Tiles.DIRT
    }, Tiles.DIRT_VARIANTS, Tiles.VARIANT_COUNT, 1)),
    /** Ash: the plain tile as often as the variants together. */
    ASH(Tiles.ASH, mix(new int[]
    {
        Tiles.ASH, Tiles.ASH, Tiles.ASH, Tiles.ASH
    }, Tiles.ASH_VARIANTS, Tiles.VARIANT_COUNT, 1)),
    /** Planks. */
    PLANKS(Tiles.PLANKS, new int[]
    {
        Tiles.PLANKS, Tiles.PLANKS, Tiles.PLANKS_VARIANT
    }),
    /** Cobblestones. */
    COBBLE(Tiles.COBBLE, mix(new int[]
    {
        Tiles.COBBLE, Tiles.COBBLE
    }, Tiles.COBBLE_VARIANTS, Tiles.COBBLE_VARIANT_COUNT, 1));

    /**
     * Builds a table of choices: plain tiles, then a run of variants.
     *
     * @param plain The plain tiles, each as many times as it is to be drawn.
     * @param first The first variant.
     * @param count The count of variants.
     * @param times How many times each variant is in the table.
     * @return The table.
     */
    static int[] mix(int[] plain, int first, int count, int times)
    {
        final int[] choices = Arrays.copyOf(plain, plain.length + count * times);
        for (int i = 0; i < count * times; i++)
        {
            choices[plain.length + i] = first + i % count;
        }
        return choices;
    }

    /** The plain tile. */
    private final int plain;
    /** The tiles drawn in place of the plain one, each as many times as it is to be drawn. */
    private final int[] choices;

    /**
     * Creates a ground.
     *
     * @param plain The plain tile.
     * @param choices The tiles drawn in place of the plain one, each as many times as it is to be drawn.
     */
    Ground(int plain, int[] choices)
    {
        this.plain = plain;
        this.choices = choices;
    }

    /**
     * Returns the plain tile, the one the auto-tiling shapes.
     *
     * @return The tile.
     */
    int getPlain()
    {
        return plain;
    }

    /**
     * Draws a tile for a cell left plain.
     *
     * @param random The random source.
     * @return The tile.
     */
    int draw(RandomSource random)
    {
        return choices[random.nextInt(choices.length)];
    }
}
