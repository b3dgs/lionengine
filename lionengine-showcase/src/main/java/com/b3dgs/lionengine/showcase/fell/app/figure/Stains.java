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
package com.b3dgs.lionengine.showcase.fell.app.figure;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The blood on the ground: the spots of the drops, the stains of the blows, and the pools that grow under the bodies.
 * It stays until the next match; a new mark takes the place of the oldest one when there are too many.
 */
final class Stains
{
    /** Marks at once. */
    private static final int CAPACITY = 240;
    /** Pools at once. */
    private static final int POOLS = 8;
    /** Spots in their sheet. */
    private static final int SPOTS = 4;
    /** Pools in their sheet, before the stains. */
    private static final int SIZES = 4;
    /** Half widths of the pools of the sheet, in pixels. */
    private static final double[] WIDTHS =
    {
        12.0, 20.0, 29.0, 37.0
    };
    /** Smallest scale of a spot. */
    private static final double SMALL = 0.7;
    /** Largest scale of a spot. */
    private static final double LARGE = 1.2;
    /** Half width a pool starts at. */
    private static final double START = 5.0;
    /** Time a pool takes to grow, in seconds. */
    private static final double GROWTH = 5.0;
    /** Lowest and highest line of a mark, in meters from the ground of the soldiers. */
    private static final double DEPTH = 0.05;

    /** Files. */
    private final Art art;
    /** Numbers. */
    private final RandomSource random;
    /** Places of the marks along the ground, in meters. */
    private final double[] x = new double[CAPACITY];
    /** Their lines, in meters from the ground of the soldiers, up. */
    private final double[] line = new double[CAPACITY];
    /** Their cells: a spot, or a stain after the spots. */
    private final int[] frame = new int[CAPACITY];
    /** Their scales, negative for a mark seen in a mirror. */
    private final double[] scale = new double[CAPACITY];
    /** Number of marks made. */
    private int marks;
    /** Places of the pools, in meters. */
    private final double[] poolX = new double[POOLS];
    /** Their ages, in seconds. */
    private final double[] poolAge = new double[POOLS];
    /** Their sizes, a share of the largest one. */
    private final double[] poolSize = new double[POOLS];
    /** Number of pools made. */
    private int poolCount;

    /**
     * Creates the ground without a mark.
     *
     * @param art The files.
     * @param random The numbers.
     */
    Stains(Art art, RandomSource random)
    {
        this.art = art;
        this.random = random;
    }

    /**
     * Cleans the ground.
     */
    void clear()
    {
        marks = 0;
        poolCount = 0;
    }

    /**
     * Leaves the spot of a drop.
     *
     * @param place The place along the ground, in meters.
     * @param depth The line, in meters from the ground of the soldiers.
     * @param large {@code true} for a clot.
     */
    void spot(double place, double depth, boolean large)
    {
        final int cell = large ? SPOTS - 1 : random.nextInt(SPOTS - 1);
        mark(place, depth, cell, random.nextDouble(SMALL, LARGE));
    }

    /**
     * Leaves the stain of a blow.
     *
     * @param place The place along the ground, in meters.
     * @param size The scale.
     */
    void stain(double place, double size)
    {
        mark(place, random.nextDouble(-DEPTH, DEPTH), SPOTS + random.nextInt(SIZES), size);
    }

    /**
     * Leaves a mark.
     *
     * @param place The place along the ground, in meters.
     * @param depth The line, in meters from the ground of the soldiers.
     * @param cell The cell.
     * @param size The scale.
     */
    private void mark(double place, double depth, int cell, double size)
    {
        final int index = marks % CAPACITY;
        x[index] = place;
        line[index] = depth;
        frame[index] = cell;
        scale[index] = random.nextBoolean() ? size : -size;
        marks++;
    }

    /**
     * Starts a pool.
     *
     * @param place The place along the ground, in meters.
     * @param size Its size at the end, a share of the largest one.
     */
    void pool(double place, double size)
    {
        final int index = poolCount % POOLS;
        poolX[index] = place;
        poolAge[index] = 0.0;
        poolSize[index] = size;
        poolCount++;
    }

    /**
     * Grows the pools.
     *
     * @param step The step, in seconds.
     */
    void update(double step)
    {
        for (int i = 0; i < Math.min(poolCount, POOLS); i++)
        {
            poolAge[i] = Math.min(GROWTH, poolAge[i] + step);
        }
    }

    /**
     * Returns the half width of a pool.
     *
     * @param index The pool.
     * @return The half width, in pixels of the pictures.
     */
    private double getWidth(int index)
    {
        final double left = 1.0 - poolAge[index] / GROWTH;
        return Posture.mix(START, WIDTHS[SIZES - 1] * poolSize[index], 1.0 - left * left);
    }

    /**
     * Draws the blood.
     *
     * @param commands The render commands.
     * @param view The view.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, View view, int layer)
    {
        final SpriteSheet sheet = art.getSheet(Art.POOLS);
        for (int i = 0; i < Math.min(poolCount, POOLS); i++)
        {
            final double width = getWidth(i);
            int cell = 0;
            while (cell < SIZES - 1 && WIDTHS[cell] < width)
            {
                cell++;
            }
            final float size = (float) (width / WIDTHS[cell] * view.getFactor());
            view.stamp(commands, sheet, cell, sheet.getImage(), poolX[i], 0.0).scale(size, size).layer(layer);
        }
        final int count = Math.min(marks, CAPACITY);
        for (int i = 0; i < count; i++)
        {
            final int index = marks > CAPACITY ? (marks + i) % CAPACITY : i;
            final boolean spot = frame[index] < SPOTS;
            final SpriteSheet from = spot ? art.getSheet(Art.SPOTS) : sheet;
            final int cell = spot ? frame[index] : frame[index] - SPOTS + SIZES;
            view.stamp(commands, from, cell, from.getImage(), x[index], line[index])
                .scale((float) (scale[index] * view.getFactor()), (float) (Math.abs(scale[index]) * view.getFactor()))
                .layer(layer);
        }
    }

    /**
     * Returns the number of marks.
     *
     * @return The number of spots and stains.
     */
    int getMarks()
    {
        return Math.min(marks, CAPACITY);
    }

    /**
     * Returns the number of pools.
     *
     * @return The number.
     */
    int getPools()
    {
        return Math.min(poolCount, POOLS);
    }
}
