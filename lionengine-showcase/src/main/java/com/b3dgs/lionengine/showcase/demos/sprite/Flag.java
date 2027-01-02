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
package com.b3dgs.lionengine.showcase.demos.sprite;

import com.b3dgs.lionengine.render.Mesh;
import com.b3dgs.lionengine.showcase.demos.DemoControls;
import com.b3dgs.lionengine.showcase.demos.Turn;

/**
 * A flag in the wind, held by its left side.
 *
 * @since 11.0.0
 */
final class Flag implements Bend
{
    /** Columns of the mesh. */
    private static final int COLUMNS = 24;
    /** Rows of the mesh. */
    private static final int ROWS = 8;
    /** Size of the flag for a pixel of its image. */
    private static final double SCALE = 1.5;
    /** Height of the waves, in pixels. */
    private static final double WAVE = 16.0;
    /** Length of a wave, in radians for the whole flag. */
    private static final double LENGTH = 9.0;
    /** Speed of the waves, in radians per second. */
    private static final double SPEED = 5.0;
    /** Waves from top to bottom, in radians. */
    private static final double SLANT = 0.8;
    /** Light of a flat cloth. */
    private static final double LIGHT = 0.86;
    /** Light of the folds. */
    private static final double FOLD = 0.16;
    /** Change of the wind, per second. */
    private static final double CHANGE = 1.5;

    /** The mesh. */
    private final Mesh mesh;
    /** Width of the image, in pixels. */
    private final int width;
    /** Height of the image, in pixels. */
    private final int height;
    /** Angle of the waves, in radians. */
    private double angle;
    /** Strength of the wind. */
    private double wind = 1.0;

    /**
     * Creates the flag.
     *
     * @param width Width of the image, in pixels.
     * @param height Height of the image, in pixels.
     */
    Flag(int width, int height)
    {
        super();

        this.width = width;
        this.height = height;
        mesh = Mesh.grid(COLUMNS, ROWS, width, height);
    }

    @Override
    public Mesh getMesh()
    {
        return mesh;
    }

    @Override
    public void update(DemoControls controls, double seconds)
    {
        wind += (1.0 + controls.getSteerX() - wind) * Math.min(1.0, CHANGE * seconds);
        angle = (angle + SPEED * (1.0 + wind) / 2.0 * seconds) % Math.TAU;
        for (int i = 0; i < mesh.getVertexCount(); i++)
        {
            final double across = (double) (i % (COLUMNS + 1)) / COLUMNS;
            final int row = i / (COLUMNS + 1);
            final double down = (double) row / ROWS;
            final double turn = across * LENGTH + down * SLANT - angle;
            final double x = (across - 1.0 / 2.0) * width * SCALE + Turn.cos(turn) * across * WAVE / 2.0 * wind;
            final double y = (down - 1.0 / 2.0) * height * SCALE + Turn.sin(turn) * across * WAVE * wind;
            mesh.setPosition(i, x, y);
            mesh.setColor(i, Bend.getGray(LIGHT + Turn.cos(turn) * FOLD * Math.min(1.0, across * 2.0) * wind));
        }
    }
}
