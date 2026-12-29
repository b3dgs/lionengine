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
package com.b3dgs.lionengine.debug.drawing;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.physics.Circle;
import com.b3dgs.lionengine.physics.CompoundShape;
import com.b3dgs.lionengine.physics.ConvexShape;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Outlines the shapes of the rigid bodies of a world, for a debug overlay (ADR-0377, ADR-0477, REQ-DEBUG-004).
 *
 * <p>
 * Every object having a {@link Transformable} and a {@link RigidBody} with a shape is drawn as the outline of its
 * shape, around its center of mass: the position of the object interpolated with the {@code alpha} of the render
 * callback. A circle is outlined as a circle of its radius through the scale of the view; an oriented box or a convex
 * polygon as one line per edge between its vertices, in body coordinates, turned by the current angle of the body
 * ({@link RigidBody#getAngle()}, degrees counter-clockwise, not interpolated); a compound as each of its shapes
 * (REQ-DYN-006). The vertices are taken from the shape whatever its last pose, so a body that no {@code DynamicsSystem}
 * stepped yet is drawn at its position and angle too. A body without a shape draws nothing. The outlines are in the
 * color of {@link #SOLIDS} for a body that is not a trigger, of {@link #TRIGGERS} for a trigger, by default the colors
 * of {@link CollisionBoxes}. The meters of the world, Y up, become pixels of the logical frame, Y down, through the
 * {@link CameraView} of a camera. The objects are those of the query as of the last flush of the world.
 * </p>
 *
 * <p>
 * The outlines are entries of the {@link Shapes} given at the creation, with its line width, layer and blend mode;
 * their color is set by the drawing and left at the color of the last body. Every body is drawn, in the frame or not.
 * The query of the objects is created with this object and lives with the world. Runtime thread only; drawing allocates
 * nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class BodyOutlines implements WorldDrawing
{
    /** Family: the bodies that are not triggers. */
    public static final int SOLIDS = 1;
    /** Family: the triggers. */
    public static final int TRIGGERS = 2;
    /** Every family. */
    public static final int ALL = SOLIDS | TRIGGERS;
    /** Default color of a body that is not a trigger: the solid color of {@link CollisionBoxes}. */
    public static final int DEFAULT_SOLID = CollisionBoxes.DEFAULT_SOLID;
    /** Default color of a trigger: the trigger color of {@link CollisionBoxes}. */
    public static final int DEFAULT_TRIGGER = CollisionBoxes.DEFAULT_TRIGGER;

    /** Objects having a position and a rigid body. */
    private final Query query;
    /** Positions of the objects of the query. */
    private final TraitReader<Transformable> transformables;
    /** Rigid bodies of the objects of the query. */
    private final TraitReader<RigidBody> bodies;
    /** The shapes. */
    private final Shapes shapes;
    /** The families drawn and their colors. */
    private final Families families = new Families(DEFAULT_SOLID, DEFAULT_TRIGGER);

    /** The cosine of the turn from the pose of a shape to its body. */
    private double cos;
    /** The sine of this turn. */
    private double sin;
    /** The horizontal position of the shape, in meters. */
    private double originX;
    /** The vertical position of the shape, in meters. */
    private double originY;
    /** The horizontal position of the body, in meters. */
    private double centerX;
    /** The vertical position of the body, in meters. */
    private double centerY;

    /**
     * Creates the outlines of the rigid bodies of a world.
     *
     * @param world The world (never {@code null}).
     * @param transformables The storage of {@link Transformable#TYPE} in the world (never {@code null}).
     * @param bodies The storage of {@link RigidBody#TYPE} in the world (never {@code null}).
     * @param shapes The shapes that draw the outlines, with their width, layer and blend mode (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null} or a storage belongs to another world.
     * @throws IllegalStateException If called during a flush, or if the world failed.
     */
    public BodyOutlines(World world,
                        TraitStorage<Transformable> transformables,
                        TraitStorage<RigidBody> bodies,
                        Shapes shapes)
    {
        Checks.notNull(world, "World");
        Checks.notNull(transformables, "Transformables");
        Checks.notNull(bodies, "Bodies");
        Checks.notNull(shapes, "Shapes");
        query = world.createQuery(transformables, bodies);
        this.transformables = transformables.createReader(query);
        this.bodies = bodies.createReader(query);
        this.shapes = shapes;
    }

    @Override
    public void setFamilies(int mask)
    {
        families.set(mask);
    }

    @Override
    public int getFamilies()
    {
        return families.get();
    }

    @Override
    public void setColor(int family, int argb)
    {
        families.setColor(family, argb);
    }

    @Override
    public int getColor(int family)
    {
        return families.getColor(family);
    }

    @Override
    public int draw(CommandBuffer commands, CameraView view, int frameWidth, int frameHeight, double alpha)
    {
        DrawingChecks.checkDraw(commands, view, frameWidth, frameHeight, alpha);
        final int before = commands.size();
        final int size = families.get() == 0 ? 0 : query.getCount();
        for (int position = 0; position < size; position++)
        {
            final RigidBody body = bodies.get(position);
            final int family = body.isTrigger() ? TRIGGERS : SOLIDS;
            if (families.has(family) && body.hasShape())
            {
                shapes.color(families.getColor(family));
                drawBody(commands, view, transformables.get(position), body, alpha);
            }
        }
        return commands.size() - before;
    }

    /**
     * Draws the outline of a body: a circle as a circle, a box or a polygon as its edges.
     *
     * @param commands The command buffer of the frame.
     * @param view The view of the camera.
     * @param position The position of the object.
     * @param body The rigid body, with a shape.
     * @param alpha The interpolation factor.
     */
    private void drawBody(CommandBuffer commands,
                          CameraView view,
                          Transformable position,
                          RigidBody body,
                          double alpha)
    {
        final double x = position.getX(alpha);
        final double y = position.getY(alpha);
        if (body.isCircle())
        {
            final double radius = body.getCircle().getRadius() * view.getScale();
            shapes.circle(commands, (float) view.toScreenX(x), (float) view.toScreenY(y), (float) radius);
        }
        else if (body.isCompound())
        {
            drawParts(commands, view, body, x, y);
        }
        else
        {
            final ConvexShape shape = body.getConvexShape();
            turn(body.getAngle() - shape.getAngle(), shape.getX(), shape.getY(), x, y);
            outline(commands, view, shape);
        }
    }

    /**
     * Draws each circle, box or polygon of a compound, at its center of mass and angle.
     *
     * @param commands The command buffer of the frame.
     * @param view The view of the camera.
     * @param body The rigid body, with a compound.
     * @param x The horizontal position of the center of mass, in meters.
     * @param y The vertical position of the center of mass, in meters, Y up.
     */
    private void drawParts(CommandBuffer commands, CameraView view, RigidBody body, double x, double y)
    {
        final CompoundShape compound = body.getCompoundShape();
        turn(body.getAngle() - compound.getAngle(), compound.getX(), compound.getY(), x, y);
        for (int part = 0; part < compound.getPartCount(); part++)
        {
            if (compound.isCircle(part))
            {
                final Circle circle = compound.getCircle(part);
                shapes.circle(commands,
                              (float) view.toScreenX(toWorldX(circle.getX(), circle.getY())),
                              (float) view.toScreenY(toWorldY(circle.getX(), circle.getY())),
                              (float) (circle.getRadius() * view.getScale()));
            }
            else
            {
                outline(commands, view, compound.getPolygon(part));
            }
        }
    }

    /**
     * Sets the turn from the pose of a shape to the pose of its body.
     *
     * @param degrees The angle of the turn, in degrees.
     * @param fromX The horizontal position of the shape, in meters.
     * @param fromY The vertical position of the shape, in meters.
     * @param toX The horizontal position of the center of mass, in meters.
     * @param toY The vertical position of the center of mass, in meters, Y up.
     */
    private void turn(double degrees, double fromX, double fromY, double toX, double toY)
    {
        final double turn = Math.toRadians(degrees);
        cos = Math.cos(turn);
        sin = Math.sin(turn);
        originX = fromX;
        originY = fromY;
        centerX = toX;
        centerY = toY;
    }

    /**
     * Draws the edges of a box or a polygon through the turn.
     *
     * @param commands The command buffer of the frame.
     * @param view The view of the camera.
     * @param shape The box or the polygon.
     */
    private void outline(CommandBuffer commands, CameraView view, ConvexShape shape)
    {
        final int last = shape.getVertexCount() - 1;
        double previousX = toWorldX(shape.getVertexX(last), shape.getVertexY(last));
        double previousY = toWorldY(shape.getVertexX(last), shape.getVertexY(last));
        for (int i = 0; i <= last; i++)
        {
            final double vertexX = toWorldX(shape.getVertexX(i), shape.getVertexY(i));
            final double vertexY = toWorldY(shape.getVertexX(i), shape.getVertexY(i));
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
     * Returns the horizontal world coordinate of a point of the shape, turned and moved with its body.
     *
     * @param pointX The horizontal coordinate of the point where the shape is, in meters.
     * @param pointY The vertical coordinate of the point where the shape is, in meters.
     * @return The coordinate, in meters.
     */
    private double toWorldX(double pointX, double pointY)
    {
        return centerX + (pointX - originX) * cos - (pointY - originY) * sin;
    }

    /**
     * Returns the vertical world coordinate of a point of the shape, turned and moved with its body.
     *
     * @param pointX The horizontal coordinate of the point where the shape is, in meters.
     * @param pointY The vertical coordinate of the point where the shape is, in meters.
     * @return The coordinate, in meters, Y up.
     */
    private double toWorldY(double pointX, double pointY)
    {
        return centerY + (pointX - originX) * sin + (pointY - originY) * cos;
    }
}
