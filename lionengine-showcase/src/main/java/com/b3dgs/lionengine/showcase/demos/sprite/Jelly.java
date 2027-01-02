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
import com.b3dgs.lionengine.showcase.demos.DemoKit;
import com.b3dgs.lionengine.showcase.demos.Turn;

/**
 * A soft picture whose corners are held by springs.
 *
 * @since 11.0.0
 */
final class Jelly implements Bend
{
    /** Columns and rows of the mesh. */
    private static final int CELLS = 12;
    /** Corners of a row. */
    private static final int CORNERS = CELLS + 1;
    /** Size of the picture for a pixel of its image. */
    private static final double SCALE = 1.1;
    /** Pull of the springs to their place. */
    private static final double STIFFNESS = 30.0;
    /** Pull of the springs to their neighbours. */
    private static final double TENSION = 260.0;
    /** Loss of the speed, per second. */
    private static final double DAMPING = 2.4;
    /** Strength of the hand. */
    private static final double PULL = 60.0;
    /** Reach of the hand, in pixels. */
    private static final double REACH = 55.0;
    /** Seconds between two pokes without a hand. */
    private static final double PERIOD = 2.5;
    /** Strength of a poke, in pixels per second. */
    private static final double POKE = 420.0;
    /** Turn of the place of the pokes, in radians. */
    private static final double TURN = 2.4;

    /** The mesh. */
    private final Mesh mesh;
    /** Size of the image, in pixels. */
    private final int size;
    /** Moves of the corners from their place, across then down, in pixels. */
    private final double[][] moves = new double[2][CORNERS * CORNERS];
    /** Speeds of the corners, across then down, in pixels per second. */
    private final double[][] speeds = new double[2][CORNERS * CORNERS];
    /** Seconds without a hand. */
    private double idle = PERIOD;
    /** Angle of the next poke, in radians. */
    private double angle;

    /**
     * Creates the picture.
     *
     * @param size Width and height of the image, in pixels.
     */
    Jelly(int size)
    {
        super();

        this.size = size;
        mesh = Mesh.grid(CELLS, CELLS, size, size);
    }

    /**
     * Returns the place of a corner at rest.
     *
     * @param rank The column or the row.
     * @return The place from the middle, in pixels.
     */
    private double getRest(int rank)
    {
        return ((double) rank / CELLS - 1.0 / 2.0) * size * SCALE;
    }

    /**
     * Pushes the corners near a place.
     *
     * @param x The place from the middle, in pixels.
     * @param y The place from the middle, in pixels.
     * @param speedX The speed given, in pixels per second.
     * @param speedY The speed given, in pixels per second.
     */
    private void push(double x, double y, double speedX, double speedY)
    {
        for (int i = 0; i < mesh.getVertexCount(); i++)
        {
            final double far = Math.hypot(mesh.getX(i) - x, mesh.getY(i) - y) / REACH;
            final double part = Math.exp(-far * far);
            speeds[0][i] += speedX * part;
            speeds[1][i] += speedY * part;
        }
    }

    /**
     * Applies the hand of the player, or a poke now and then.
     *
     * @param controls What the player does.
     * @param seconds The time of the step, in seconds.
     */
    private void touch(DemoControls controls, double seconds)
    {
        idle += seconds;
        if (controls.isPointing())
        {
            idle = 0.0;
            final double x = controls.getPointerX() - DemoKit.WIDTH / 2.0;
            final double y = controls.getPointerY() - MeshesDemo.MIDDLE_Y;
            push(x / 2.0, y / 2.0, x * PULL * seconds, y * PULL * seconds);
        }
        else if (controls.isMoving())
        {
            idle = 0.0;
            final double strength = POKE * PULL / 2.0 * seconds;
            push(0.0, 0.0, controls.getMoveX() * strength, -controls.getMoveY() * strength);
        }
        else if (idle >= PERIOD)
        {
            idle = 0.0;
            angle = (angle + TURN) % Math.TAU;
            push(Turn.cos(angle) * REACH, Turn.sin(angle) * REACH, Turn.cos(angle) * POKE, Turn.sin(angle) * POKE);
        }
    }

    /**
     * Returns the pull of the springs on a corner.
     *
     * @param from The moves of the corners.
     * @param index The index of the corner.
     * @return The pull.
     */
    private static double getPull(double[] from, int index)
    {
        final int column = index % CORNERS;
        final double here = from[index];
        double pull = 0.0;
        if (column > 0)
        {
            pull += from[index - 1] - here;
        }
        if (column < CELLS)
        {
            pull += from[index + 1] - here;
        }
        if (index >= CORNERS)
        {
            pull += from[index - CORNERS] - here;
        }
        if (index + CORNERS < from.length)
        {
            pull += from[index + CORNERS] - here;
        }
        return pull * TENSION - here * STIFFNESS;
    }

    @Override
    public Mesh getMesh()
    {
        return mesh;
    }

    @Override
    public void update(DemoControls controls, double seconds)
    {
        touch(controls, seconds);
        for (int axis = 0; axis < moves.length; axis++)
        {
            for (int i = 0; i < moves[axis].length; i++)
            {
                speeds[axis][i] += (getPull(moves[axis], i) - speeds[axis][i] * DAMPING) * seconds;
            }
            for (int i = 0; i < moves[axis].length; i++)
            {
                moves[axis][i] += speeds[axis][i] * seconds;
            }
        }
        for (int i = 0; i < mesh.getVertexCount(); i++)
        {
            mesh.setPosition(i, getRest(i % CORNERS) + moves[0][i], getRest(i / CORNERS) + moves[1][i]);
        }
    }
}
