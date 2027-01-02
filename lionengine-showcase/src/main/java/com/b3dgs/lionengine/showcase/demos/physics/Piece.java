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
package com.b3dgs.lionengine.showcase.demos.physics;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.showcase.demos.Turn;

/**
 * A body of {@link RigidScene} as it is drawn: its shapes around its center.
 *
 * @since 11.0.0
 */
final class Piece
{
    /** The object. */
    private final long id;
    /** The color. */
    private final int color;
    /** The corners of each polygon, in meters. */
    private final List<double[]> polygons = new ArrayList<>();
    /** The corners of each polygon in the frame, in pixels. */
    private final List<float[]> points = new ArrayList<>();
    /** The balls: place and radius, in meters. */
    private final List<double[]> balls = new ArrayList<>();
    /** The angle at the step before, in degrees. */
    private double lastAngle;

    /**
     * Creates a body without a shape.
     *
     * @param id The object.
     * @param color The color.
     */
    Piece(long id, int color)
    {
        super();

        this.id = id;
        this.color = color;
    }

    /**
     * Returns the object.
     *
     * @return The object.
     */
    long getId()
    {
        return id;
    }

    /**
     * Keeps the angle of the body, before a step.
     *
     * @param angle The angle, in degrees.
     */
    void capture(double angle)
    {
        lastAngle = angle;
    }

    /**
     * Returns the angle between the step before and the last one.
     *
     * @param angle The angle of the body, in degrees.
     * @param alpha The part of the step.
     * @return The angle, in degrees.
     */
    double getAngle(double angle, double alpha)
    {
        return lastAngle + (angle - lastAngle) * alpha;
    }

    /**
     * Adds a ball.
     *
     * @param circle The ball.
     */
    void add(Circle circle)
    {
        balls.add(new double[]
        {
            circle.getX(), circle.getY(), circle.getRadius()
        });
    }

    /**
     * Adds a polygon.
     *
     * @param shape The polygon.
     */
    void add(ConvexShape shape)
    {
        final double[] corners = new double[2 * shape.getVertexCount()];
        for (int i = 0; i < shape.getVertexCount(); i++)
        {
            corners[2 * i] = shape.getVertexX(i);
            corners[2 * i + 1] = shape.getVertexY(i);
        }
        polygons.add(corners);
        points.add(new float[corners.length]);
    }

    /**
     * Draws the body.
     *
     * @param commands The commands of the frame.
     * @param pen What draws.
     * @param x The place of its center, in meters.
     * @param y The place of its center, in meters, up.
     * @param angle The angle, in radians.
     */
    void render(CommandBuffer commands, Shapes pen, double x, double y, double angle)
    {
        final double cos = Turn.cos(angle);
        final double sin = Turn.sin(angle);
        for (int i = 0; i < polygons.size(); i++)
        {
            final double[] corners = polygons.get(i);
            final float[] corner = points.get(i);
            for (int j = 0; j < corners.length; j += 2)
            {
                corner[j] = RigidScene.toX(x + cos * corners[j] - sin * corners[j + 1]);
                corner[j + 1] = RigidScene.toY(y + sin * corners[j] + cos * corners[j + 1]);
            }
            pen.color(color).fillPolygon(commands, corner);
            pen.color(RigidScene.EDGE).polygon(commands, corner);
        }
        for (int i = 0; i < balls.size(); i++)
        {
            final double[] ball = balls.get(i);
            final double centerX = x + cos * ball[0] - sin * ball[1];
            final double centerY = y + sin * ball[0] + cos * ball[1];
            final float radius = (float) (ball[2] * RigidScene.SCALE);
            pen.color(color).fillCircle(commands, RigidScene.toX(centerX), RigidScene.toY(centerY), radius);
            pen.color(RigidScene.EDGE).circle(commands, RigidScene.toX(centerX), RigidScene.toY(centerY), radius);
            pen.line(commands,
                     RigidScene.toX(centerX),
                     RigidScene.toY(centerY),
                     RigidScene.toX(centerX + cos * ball[2]),
                     RigidScene.toY(centerY + sin * ball[2]));
        }
    }
}
