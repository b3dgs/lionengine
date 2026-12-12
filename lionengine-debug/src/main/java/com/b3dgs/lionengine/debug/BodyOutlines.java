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
package com.b3dgs.lionengine.debug;

import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Outlines the shapes of the rigid bodies of a world, for a debug overlay (ADR-0369, REQ-DEBUG-004).
 *
 * <p>
 * Every object having a {@link Transformable} and a {@link RigidBody} with a shape is drawn as the outline of its
 * shape, around its center of mass: the position of the object interpolated with the {@code alpha} of the render
 * callback. A circle is outlined as a circle of its radius through the scale of the view; an oriented box or a convex
 * polygon as one line per edge between its vertices, in body coordinates, turned by the current angle of the body
 * ({@link RigidBody#getAngle()}, degrees counter-clockwise, not interpolated). The vertices are taken from the shape
 * whatever its last pose, so a body that no {@code DynamicsSystem} stepped yet is drawn at its position and angle too.
 * A body without a shape draws nothing. The outlines are in {@link #getSolidColor()} for a body that is not a sensor,
 * in {@link #getSensorColor()} for a sensor, by default the colors of {@link CollisionBoxes}. The meters of the world,
 * Y up, become pixels of the logical frame, Y down, through the {@link ViewTransform} of a camera. The objects are
 * those of the query as of the last flush of the world.
 * </p>
 *
 * <p>
 * The outlines are entries of the {@link Shapes} given to {@link #draw(CommandBuffer, Shapes, ViewTransform, double)},
 * with its line width, layer and blend mode; their color is set by the drawing and left at the color of the last body.
 * The query of the objects is created with this object and lives with the world. Runtime thread only; drawing
 * allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class BodyOutlines
{
    /** Default color of a body that is not a sensor: the solid color of {@link CollisionBoxes}. */
    public static final int DEFAULT_SOLID = CollisionBoxes.DEFAULT_SOLID;
    /** Default color of a sensor: the trigger color of {@link CollisionBoxes}. */
    public static final int DEFAULT_SENSOR = CollisionBoxes.DEFAULT_TRIGGER;

    /** Objects having a position and a rigid body. */
    private final Query query;
    /** Positions of the objects of the query. */
    private final TraitReader<Transformable> transformables;
    /** Rigid bodies of the objects of the query. */
    private final TraitReader<RigidBody> bodies;
    /** Color of a body that is not a sensor. */
    private int solid = DEFAULT_SOLID;
    /** Color of a sensor. */
    private int sensor = DEFAULT_SENSOR;

    /**
     * Creates the outlines of the rigid bodies of a world.
     *
     * @param world The world (never {@code null}).
     * @param transformables The storage of {@link Transformable#TYPE} in the world (never {@code null}).
     * @param bodies The storage of {@link RigidBody#TYPE} in the world (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null} or a storage belongs to another world.
     * @throws IllegalStateException If called during a flush, or if the world failed.
     */
    public BodyOutlines(World world, TraitStorage<Transformable> transformables, TraitStorage<RigidBody> bodies)
    {
        CollisionBoxes.checkNotNull(world, "World");
        CollisionBoxes.checkNotNull(transformables, "Transformables");
        CollisionBoxes.checkNotNull(bodies, "Bodies");
        query = world.createQuery(transformables, bodies);
        this.transformables = transformables.createReader(query);
        this.bodies = bodies.createReader(query);
    }

    /**
     * Sets the colors of the outlines.
     *
     * @param solidColor The color of a body that is not a sensor, packed {@code 0xAARRGGBB}.
     * @param sensorColor The color of a sensor, packed {@code 0xAARRGGBB}.
     */
    public void setColors(int solidColor, int sensorColor)
    {
        solid = solidColor;
        sensor = sensorColor;
    }

    /**
     * Returns the color of a body that is not a sensor.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_SOLID} by default.
     */
    public int getSolidColor()
    {
        return solid;
    }

    /**
     * Returns the color of a sensor.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_SENSOR} by default.
     */
    public int getSensorColor()
    {
        return sensor;
    }

    /**
     * Draws the outline of the shape of each rigid body: a circle as a circle, a box or a polygon as its edges.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param shapes The shapes that draw the outlines, with their width, layer and blend mode (never {@code null}).
     * @param view The view of the camera, from meters to pixels of the logical frame (never {@code null}).
     * @param alpha The interpolation factor of the render callback, in [0, 1].
     * @return The number of bodies drawn: the bodies having a shape.
     * @throws IllegalArgumentException If an argument is {@code null} or {@code alpha} is outside [0, 1]; nothing is
     *             drawn then.
     * @throws IllegalStateException If the shapes are closed.
     */
    public int draw(CommandBuffer commands, Shapes shapes, ViewTransform view, double alpha)
    {
        CollisionBoxes.checkDraw(commands, shapes, view, alpha);
        int drawn = 0;
        final int size = query.getCount();
        for (int position = 0; position < size; position++)
        {
            final RigidBody body = bodies.get(position);
            if (body.hasShape())
            {
                final Transformable transformable = transformables.get(position);
                final double x = transformable.getPreviousX()
                                 + (transformable.getX() - transformable.getPreviousX()) * alpha;
                final double y = transformable.getPreviousY()
                                 + (transformable.getY() - transformable.getPreviousY()) * alpha;
                shapes.color(body.isSensor() ? sensor : solid);
                if (body.isCircle())
                {
                    final double radius = body.getCircle().getRadius() * view.scale();
                    shapes.circle(commands, (float) view.toScreenX(x), (float) view.toScreenY(y), (float) radius);
                }
                else
                {
                    outline(commands, shapes, view, body, x, y);
                }
                drawn++;
            }
        }
        return drawn;
    }

    /**
     * Draws the edges of the box or the polygon of a body, at its center of mass and angle.
     *
     * @param commands The command buffer of the frame.
     * @param shapes The shapes.
     * @param view The view of the camera.
     * @param body The rigid body, with a box or a polygon.
     * @param x The horizontal position of the center of mass, in meters.
     * @param y The vertical position of the center of mass, in meters, Y up.
     */
    private static void outline(CommandBuffer commands,
                                Shapes shapes,
                                ViewTransform view,
                                RigidBody body,
                                double x,
                                double y)
    {
        final ConvexShape shape = body.getConvexShape();
        final double turn = Math.toRadians(body.getAngle() - shape.getAngle());
        final double cos = Math.cos(turn);
        final double sin = Math.sin(turn);
        final int count = shape.getVertexCount();
        double previousX = vertexX(shape, count - 1, cos, sin, x);
        double previousY = vertexY(shape, count - 1, cos, sin, y);
        for (int i = 0; i < count; i++)
        {
            final double vertexX = vertexX(shape, i, cos, sin, x);
            final double vertexY = vertexY(shape, i, cos, sin, y);
            shapes.line(commands,
                        (float) view.toScreenX(previousX),
                        (float) view.toScreenY(previousY),
                        (float) view.toScreenX(vertexX),
                        (float) view.toScreenY(vertexY));
            previousX = vertexX;
            previousY = vertexY;
        }
    }

    /**
     * Returns the horizontal world coordinate of a vertex, turned from the pose of the shape to the angle of the body
     * and moved to its position.
     *
     * @param shape The shape.
     * @param index The vertex index.
     * @param cos The cosine of the turn from the angle of the shape to the angle of the body.
     * @param sin The sine of the turn.
     * @param x The horizontal position of the center of mass, in meters.
     * @return The coordinate, in meters.
     */
    private static double vertexX(ConvexShape shape, int index, double cos, double sin, double x)
    {
        final double dx = shape.getVertexX(index) - shape.getX();
        final double dy = shape.getVertexY(index) - shape.getY();
        return x + dx * cos - dy * sin;
    }

    /**
     * Returns the vertical world coordinate of a vertex, turned from the pose of the shape to the angle of the body
     * and moved to its position.
     *
     * @param shape The shape.
     * @param index The vertex index.
     * @param cos The cosine of the turn from the angle of the shape to the angle of the body.
     * @param sin The sine of the turn.
     * @param y The vertical position of the center of mass, in meters, Y up.
     * @return The coordinate, in meters.
     */
    private static double vertexY(ConvexShape shape, int index, double cos, double sin, double y)
    {
        final double dx = shape.getVertexX(index) - shape.getX();
        final double dy = shape.getVertexY(index) - shape.getY();
        return y + dx * sin + dy * cos;
    }
}
