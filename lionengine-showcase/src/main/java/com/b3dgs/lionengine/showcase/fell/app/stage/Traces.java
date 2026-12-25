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
package com.b3dgs.lionengine.showcase.fell.app.stage;

import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The fallen, the flashes of steel and the dust of the far battle. The fallen and the others have each their places, so
 * that the dust takes none of the fallen; the oldest gives its own when there are too many.
 */
final class Traces
{
    /** Most fallen at once, and most of the others. */
    private static final int HALF = 48;
    /** Seconds a fallen man takes to vanish. */
    private static final double VANISH = 4.0;

    /** The pictures. */
    private final Sprite sprite;
    /** The ground. */
    private final Battlefield field;
    /** What each is: the fallen first, then the others. */
    private final Trace[] kinds = new Trace[2 * HALF];
    /** The row of each. */
    private final int[] rows = new int[2 * HALF];
    /** The place of each, in meters. */
    private final double[] xs = new double[2 * HALF];
    /** The lines each is above the ground. */
    private final double[] heights = new double[2 * HALF];
    /** Which fallen man each is, in {@code [0, 1)}. */
    private final double[] looks = new double[2 * HALF];
    /** The seconds each is still seen. */
    private final double[] lives = new double[2 * HALF];
    /** The next place of a fallen man. */
    private int nextFallen;
    /** The next place of another trace, after those of the fallen. */
    private int nextOther;

    /**
     * Creates the traces.
     *
     * @param sprite The pictures.
     * @param field The ground.
     */
    Traces(Sprite sprite, Battlefield field)
    {
        super();

        this.sprite = sprite;
        this.field = field;
    }

    /**
     * Clears the ground.
     */
    void clear()
    {
        for (int i = 0; i < lives.length; i++)
        {
            lives[i] = 0.0;
        }
        nextFallen = 0;
        nextOther = 0;
    }

    /**
     * Adds a trace.
     *
     * @param kind What it is.
     * @param row Its row.
     * @param x Its place, in meters.
     * @param height The lines it is above the ground.
     * @param look Which fallen man it is, in {@code [0, 1)}.
     */
    void add(Trace kind, int row, double x, double height, double look)
    {
        final int index;
        if (kind.isFallen())
        {
            index = nextFallen;
            nextFallen = (nextFallen + 1) % HALF;
        }
        else
        {
            index = HALF + nextOther;
            nextOther = (nextOther + 1) % HALF;
        }
        kinds[index] = kind;
        rows[index] = row;
        xs[index] = x;
        heights[index] = Math.rint(height);
        looks[index] = look;
        lives[index] = kind.getLife();
    }

    /**
     * Advances the traces.
     *
     * @param step The step, in seconds.
     */
    void update(double step)
    {
        for (int i = 0; i < lives.length; i++)
        {
            lives[i] -= step;
        }
    }

    /**
     * Draws the fallen of a row, under its companies.
     *
     * @param commands The render commands.
     * @param layer The layer.
     * @param row The row.
     */
    void renderFallen(CommandBuffer commands, int layer, int row)
    {
        for (int i = 0; i < HALF; i++)
        {
            if (lives[i] > 0.0 && rows[i] == row)
            {
                render(commands, layer, i, looks[i], Math.min(1.0, lives[i] / VANISH));
            }
        }
    }

    /**
     * Draws the flashes and the dust of a row, over its companies.
     *
     * @param commands The render commands.
     * @param layer The layer.
     * @param row The row.
     */
    void renderOthers(CommandBuffer commands, int layer, int row)
    {
        for (int i = HALF; i < lives.length; i++)
        {
            if (lives[i] > 0.0 && rows[i] == row)
            {
                render(commands, layer, i, 1.0 - lives[i] / kinds[i].getLife(), 1.0);
            }
        }
    }

    /**
     * Draws a trace.
     *
     * @param commands The render commands.
     * @param layer The layer.
     * @param index The trace.
     * @param part What gives its frame.
     * @param alpha Its opacity.
     */
    private void render(CommandBuffer commands, int layer, int index, double part, double alpha)
    {
        final int row = rows[index];
        final double x = xs[index];
        sprite.setLayer(layer);
        sprite.setFrame(kinds[index].getFrame(part));
        sprite.setAlpha(alpha);
        sprite.render(commands, field.getColumn(row, x), field.getLine(row, x) - heights[index]);
    }

    /**
     * Counts the traces of a kind that are seen, for the tests.
     *
     * @param kind The kind.
     * @return The number.
     */
    int count(Trace kind)
    {
        int count = 0;
        for (int i = 0; i < lives.length; i++)
        {
            count += lives[i] > 0.0 && kinds[i] == kind ? 1 : 0;
        }
        return count;
    }
}
