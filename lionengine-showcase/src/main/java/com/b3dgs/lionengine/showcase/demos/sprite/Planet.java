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
 * A flat map turned around a ball.
 *
 * @since 11.0.0
 */
final class Planet implements Bend
{
    /** Columns of the mesh. */
    private static final int COLUMNS = 24;
    /** Rows of the mesh. */
    private static final int ROWS = 18;
    /** Radius of the ball, in pixels. */
    private static final double RADIUS = 125.0;
    /** Speed of the ball, in turns per second. */
    private static final double SPEED = 0.06;
    /** Speed the player adds, in turns per second. */
    private static final double BOOST = 0.4;
    /** Direction of the sun, right, up and toward the eye. */
    private static final double[] SUN =
    {
        -0.55, 0.45, 0.7
    };
    /** Light of the night. */
    private static final double NIGHT = 0.12;

    /** The mesh. */
    private final Mesh mesh;
    /** Width of the map, in pixels. */
    private final int width;
    /** Turn of the ball, from 0 to 1. */
    private double turn;

    /**
     * Creates the ball.
     *
     * @param width Width of the map, in pixels.
     * @param height Height of the map, in pixels.
     */
    Planet(int width, int height)
    {
        super();

        this.width = width;
        mesh = Mesh.grid(COLUMNS, ROWS, width, height);
        for (int i = 0; i < mesh.getVertexCount(); i++)
        {
            final double east = getEast(i);
            final int row = i / (COLUMNS + 1);
            final double north = (1.0 / 2.0 - (double) row / ROWS) * Math.PI;
            final double x = Turn.cos(north) * Turn.sin(east);
            final double y = Turn.sin(north);
            final double z = Turn.cos(north) * Turn.cos(east);
            mesh.setPosition(i, x * RADIUS, -y * RADIUS);
            mesh.setColor(i, Bend.getGray(Math.max(0.0, x * SUN[0] + y * SUN[1] + z * SUN[2]) + NIGHT));
        }
    }

    /**
     * Returns the longitude of a corner.
     *
     * @param vertex The index of the corner.
     * @return The longitude from the middle of the visible side, in radians.
     */
    private static double getEast(int vertex)
    {
        return ((double) (vertex % (COLUMNS + 1)) / COLUMNS - 1.0 / 2.0) * Math.PI;
    }

    @Override
    public Mesh getMesh()
    {
        return mesh;
    }

    @Override
    public void update(DemoControls controls, double seconds)
    {
        turn = (turn + 1.0 - (SPEED + controls.getSteerX() * BOOST) * seconds) % 1.0;
        for (int i = 0; i < mesh.getVertexCount(); i++)
        {
            mesh.setPicture(i, (getEast(i) / Math.TAU + turn) * width, mesh.getV(i));
        }
    }
}
