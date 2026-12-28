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
package com.b3dgs.lionengine.showcase.ridge;

import com.b3dgs.lionengine.Angles;
import com.b3dgs.lionengine.RandomSource;

/**
 * Draws the shape of a landscape from a random source: the height of each column, from sums of sines whose phases are
 * drawn, and where the ground is rock, from a second pattern of sines under the surface.
 *
 * <p>
 * The same numbers drawn give the same relief on every platform: the sines are those of {@link Angles}.
 * </p>
 */
final class Relief
{
    /** Least height of the ground, in meters. */
    static final double LEAST = 3.0;
    /** Greatest height of the ground, in meters. */
    static final double MOST = 14.0;
    /** Least height of the ground of the isles: the bottom of the water. */
    static final double SEA_LEAST = 1.0;
    /** Rows always of rock at the bottom of the map, before the waves of the bedrock. */
    static final int BEDROCK = 4;

    /** Full turn, in degrees. */
    private static final double TURN = 360.0;
    /** The waves of the fields: height in meters, then turns over the width of the map, for each wave. */
    private static final double[] FIELD_WAVES =
    {
        2.3, 1.3, 1.1, 3.1, 0.4, 6.7
    };
    /** The waves over the isles and the bluffs, as those of the fields. */
    private static final double[] SMALL_WAVES =
    {
        0.45, 3.7, 0.2, 8.3
    };
    /** Middle height of the fields, in meters. */
    private static final double FIELD_HEIGHT = 7.0;

    /** Number of isles. */
    private static final int ISLES = 3;
    /** Height of the bottom of the water between the isles, in meters. */
    private static final double SEA = 1.2;
    /** Largest change of the middle of an isle from its place, in meters. */
    private static final double ISLE_SHIFT = 0.6;
    /** Least half width of an isle, in meters. */
    private static final double ISLE_LEAST = 5.0;
    /** Greatest half width of an isle, in meters. */
    private static final double ISLE_MOST = 5.6;
    /** Least height of an isle, in meters. */
    private static final double ISLE_LOW = 5.0;
    /** Greatest height of an isle, in meters. */
    private static final double ISLE_HIGH = 8.0;
    /** Part of the half width of an isle its shore takes. */
    private static final double SHORE = 0.45;

    /** Least height of a plateau, in meters. */
    private static final double PLATEAU_LOW = 8.5;
    /** Greatest height of a plateau, in meters. */
    private static final double PLATEAU_HIGH = 12.0;
    /** Width of a plateau, in meters. */
    private static final double PLATEAU_WIDTH = 13.0;
    /** Largest change of the width of a plateau, in meters. */
    private static final double PLATEAU_SHIFT = 0.8;
    /** Width of the cliff from a plateau to the valley, in meters. */
    private static final double CLIFF = 1.5;
    /** Height of the valley, in meters. */
    private static final double VALLEY = 4.0;
    /** Distance of the spires of rock from the middle of the valley, in meters. */
    private static final double SPIRE_PLACE = 1.6;
    /** Largest change of the place of a spire, in meters. */
    private static final double SPIRE_SHIFT = 0.5;
    /** Width of a spire, in tiles. */
    private static final int SPIRE_TILES = 3;
    /** Least height of a spire, in meters. */
    private static final double SPIRE_LOW = 7.0;
    /** Greatest height of a spire, in meters. */
    private static final double SPIRE_HIGH = 10.0;

    /** Tiles of soil over the rock, at least. */
    private static final int COVER = 4;
    /** Height of the waves of the bedrock, in tiles. */
    private static final double BEDROCK_WAVE = 2.0;
    /** Turns of the waves of the bedrock over the width of the map. */
    private static final double BEDROCK_TURNS = 4.0;
    /** Width of the pattern of the rock, in tiles. */
    private static final double VEIN_WIDTH = 29.0;
    /** Height of the pattern of the rock, in tiles. */
    private static final double VEIN_HEIGHT = 17.0;
    /** Slope of the pattern of the rock, in tiles. */
    private static final double VEIN_SLOPE = 41.0;
    /** Level of the pattern over which the ground is rock. */
    private static final double VEIN_LEVEL = 1.6;

    /** Height of each column, in meters. */
    private final double[] heights = new double[Tuning.COLUMNS];
    /** Tells the columns of rock from the bottom to the top. */
    private final boolean[] spires = new boolean[Tuning.COLUMNS];
    /** Phases of the pattern of the rock, in degrees. */
    private final double[] phases = new double[Waves.PHASES];
    /** The waves of the surface. */
    private final Waves waves = new Waves();

    /**
     * Creates the relief, flat; {@link #draw(Landscape, RandomSource)} shapes it.
     */
    Relief()
    {
        super();
    }

    /**
     * Draws a landscape.
     *
     * @param landscape The landscape.
     * @param random The random source.
     */
    void draw(Landscape landscape, RandomSource random)
    {
        for (int column = 0; column < Tuning.COLUMNS; column++)
        {
            spires[column] = false;
        }
        final double least;
        switch (landscape)
        {
            case ISLES ->
            {
                drawIsles(random);
                least = SEA_LEAST;
            }
            case BLUFFS ->
            {
                drawBluffs(random);
                least = LEAST;
            }
            default ->
            {
                drawFields(random);
                least = LEAST;
            }
        }
        for (int column = 0; column < Tuning.COLUMNS; column++)
        {
            heights[column] = Math.clamp(heights[column], least, MOST);
        }
        for (int i = 0; i < phases.length; i++)
        {
            phases[i] = random.nextDouble(0.0, TURN);
        }
    }

    /**
     * Returns the height of a column.
     *
     * @param column The column.
     * @return The number of tiles of ground from the bottom of the map.
     */
    int getRows(int column)
    {
        return (int) Math.round(heights[column] / Tuning.TILE);
    }

    /**
     * Tells whether the ground is rock in a cell under the surface: the spires, the bedrock, and the veins under a
     * cover of soil.
     *
     * @param column The column.
     * @param row The row.
     * @return {@code true} for rock, {@code false} for soil.
     */
    boolean isRock(int column, int row)
    {
        final double part = (double) column / Tuning.COLUMNS;
        final double bed = BEDROCK + BEDROCK_WAVE * Angles.sin(TURN * BEDROCK_TURNS * part + phases[0]);
        final boolean deep = row < getRows(column) - COVER;
        return spires[column] || row < Math.max(2.0, bed) || deep && getVein(column, row) > VEIN_LEVEL;
    }

    /**
     * Returns the level of the pattern of the rock in a cell.
     *
     * @param column The column.
     * @param row The row.
     * @return The level, from {@code -3} to {@code 3}.
     */
    private double getVein(int column, int row)
    {
        return Angles.sin(TURN * column / VEIN_WIDTH + phases[1])
               + Angles.sin(TURN * row / VEIN_HEIGHT + phases[2])
               + Angles.sin(TURN * (column + row) / VEIN_SLOPE + phases[phases.length - 1]);
    }

    /**
     * Draws the fields: hills all along.
     *
     * @param random The random source.
     */
    private void drawFields(RandomSource random)
    {
        waves.draw(FIELD_WAVES, random);
        for (int column = 0; column < Tuning.COLUMNS; column++)
        {
            heights[column] = FIELD_HEIGHT + waves.get(column);
        }
    }

    /**
     * Draws the isles: three of them over a sea floor under the water.
     *
     * @param random The random source.
     */
    private void drawIsles(RandomSource random)
    {
        waves.draw(SMALL_WAVES, random);
        for (int column = 0; column < Tuning.COLUMNS; column++)
        {
            heights[column] = SEA;
        }
        for (int isle = 0; isle < ISLES; isle++)
        {
            final double middle = Tuning.WIDTH * (isle * 2 + 1) / (ISLES * 2)
                                  + random.nextDouble(-ISLE_SHIFT, ISLE_SHIFT);
            final double half = random.nextDouble(ISLE_LEAST, ISLE_MOST);
            final double top = random.nextDouble(ISLE_LOW, ISLE_HIGH);
            for (int column = 0; column < Tuning.COLUMNS; column++)
            {
                final double inside = 1.0 - Math.abs(getX(column) - middle) / half;
                final double rise = smooth(inside / SHORE);
                heights[column] += rise * (top - SEA + waves.get(column));
            }
        }
    }

    /**
     * Draws the bluffs: a plateau on each side, the valley between them and its spires.
     *
     * @param random The random source.
     */
    private void drawBluffs(RandomSource random)
    {
        waves.draw(SMALL_WAVES, random);
        final double left = random.nextDouble(PLATEAU_LOW, PLATEAU_HIGH);
        final double right = random.nextDouble(PLATEAU_LOW, PLATEAU_HIGH);
        final double leftEdge = PLATEAU_WIDTH + random.nextDouble(-PLATEAU_SHIFT, PLATEAU_SHIFT);
        final double rightEdge = Tuning.WIDTH - PLATEAU_WIDTH + random.nextDouble(-PLATEAU_SHIFT, PLATEAU_SHIFT);
        for (int column = 0; column < Tuning.COLUMNS; column++)
        {
            final double x = getX(column);
            heights[column] = VALLEY
                              + smooth((leftEdge - x) / CLIFF) * (left - VALLEY)
                              + smooth((x - rightEdge) / CLIFF) * (right - VALLEY)
                              + waves.get(column);
        }
        drawSpire(Tuning.WIDTH / 2.0 - SPIRE_PLACE, random);
        drawSpire(Tuning.WIDTH / 2.0 + SPIRE_PLACE, random);
    }

    /**
     * Draws a spire of rock.
     *
     * @param middle Its place before the change drawn, in meters.
     * @param random The random source.
     */
    private void drawSpire(double middle, RandomSource random)
    {
        final int first = (int) Math.floor((middle + random.nextDouble(-SPIRE_SHIFT, SPIRE_SHIFT)) / Tuning.TILE);
        final double top = random.nextDouble(SPIRE_LOW, SPIRE_HIGH);
        for (int i = 0; i < SPIRE_TILES; i++)
        {
            heights[first + i] = top;
            spires[first + i] = true;
        }
    }

    /**
     * Returns the middle of a column.
     *
     * @param column The column.
     * @return Its horizontal place, in meters.
     */
    private static double getX(int column)
    {
        return column * Tuning.TILE + Tuning.TILE / 2.0;
    }

    /**
     * Returns a smooth step.
     *
     * @param value The place in the step, its start at {@code 0}, its end at {@code 1}.
     * @return From {@code 0} before the step to {@code 1} after it.
     */
    private static double smooth(double value)
    {
        final double part = Math.clamp(value, 0.0, 1.0);
        return part * part * (1.0 + 2.0 * (1.0 - part));
    }
}
