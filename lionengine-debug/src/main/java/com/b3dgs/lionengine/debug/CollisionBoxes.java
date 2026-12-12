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
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.ecs.TraitReader;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Outlines the collision shapes of the objects of a world, for a debug overlay (ADR-0215, ADR-0369, REQ-DEBUG-004).
 *
 * <p>
 * Every object having a {@link Transformable} and a {@link Collidable} is drawn as the outline of its shape, centered
 * on its position interpolated with the {@code alpha} of the render callback plus the offset of the shape, as the
 * {@code CollisionSystem} sees it after the last step: a box as the outline of its rectangle, a circle
 * ({@link Collidable#isCircle()}) as the outline of its circle, of its radius through the scale of the view; in
 * {@link #getSolidColor()} for a solid shape, in {@link #getTriggerColor()} for a trigger. The meters of the world, Y
 * up, become pixels of the logical frame, Y down, through the {@link ViewTransform} of a camera. A shape of no area (a
 * size or a radius of {@code 0}) draws nothing. The objects are those of the query as of the last flush of the world.
 * The rigid bodies of {@code dynamics} are outlined by {@link BodyOutlines}.
 * </p>
 *
 * <p>
 * The outlines are entries of the {@link Shapes} given to {@link #draw(CommandBuffer, Shapes, ViewTransform, double)},
 * with its line width, layer and blend mode; their color is set by the drawing and left at the color of the last shape.
 * The query of the objects is created with this object and lives with the world. Runtime thread only; drawing
 * allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class CollisionBoxes
{
    /** Default color of a solid box: opaque green. */
    public static final int DEFAULT_SOLID = 0xFF00FF00;
    /** Default color of a trigger: opaque yellow. */
    public static final int DEFAULT_TRIGGER = 0xFFFFFF00;

    /** Half of a size. */
    private static final double HALF = 0.5;

    /**
     * Checks that an argument is not {@code null}.
     *
     * @param argument The argument.
     * @param name The name of the argument, for the message.
     * @throws IllegalArgumentException If the argument is {@code null}.
     */
    static void checkNotNull(Object argument, String name)
    {
        if (argument == null)
        {
            throw new IllegalArgumentException(name + " must not be null");
        }
    }

    /**
     * Checks the arguments of a drawing.
     *
     * @param commands The command buffer of the frame.
     * @param shapes The shapes.
     * @param view The view of the camera.
     * @param alpha The interpolation factor.
     * @throws IllegalArgumentException If an argument is {@code null} or {@code alpha} is outside [0, 1].
     */
    static void checkDraw(CommandBuffer commands, Shapes shapes, ViewTransform view, double alpha)
    {
        checkNotNull(commands, "Commands");
        checkNotNull(shapes, "Shapes");
        checkNotNull(view, "View");
        if (!(alpha >= 0.0 && alpha <= 1.0))
        {
            throw new IllegalArgumentException("Alpha outside [0, 1]: " + alpha);
        }
    }

    /** Objects having a position and a box. */
    private final Query query;
    /** Positions of the objects of the query. */
    private final TraitReader<Transformable> transformables;
    /** Boxes of the objects of the query. */
    private final TraitReader<Collidable> collidables;
    /** Color of a solid box. */
    private int solid = DEFAULT_SOLID;
    /** Color of a trigger. */
    private int trigger = DEFAULT_TRIGGER;

    /**
     * Creates the outlines of the objects of a world.
     *
     * @param world The world (never {@code null}).
     * @param transformables The storage of {@link Transformable#TYPE} in the world (never {@code null}).
     * @param collidables The storage of {@link Collidable#TYPE} in the world (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null} or a storage belongs to another world.
     * @throws IllegalStateException If called during a flush, or if the world failed.
     */
    public CollisionBoxes(World world,
                          TraitStorage<Transformable> transformables,
                          TraitStorage<Collidable> collidables)
    {
        checkNotNull(world, "World");
        checkNotNull(transformables, "Transformables");
        checkNotNull(collidables, "Collidables");
        query = world.createQuery(transformables, collidables);
        this.transformables = transformables.createReader(query);
        this.collidables = collidables.createReader(query);
    }

    /**
     * Sets the colors of the outlines.
     *
     * @param solidColor The color of a solid box, packed {@code 0xAARRGGBB}.
     * @param triggerColor The color of a trigger, packed {@code 0xAARRGGBB}.
     */
    public void setColors(int solidColor, int triggerColor)
    {
        solid = solidColor;
        trigger = triggerColor;
    }

    /**
     * Returns the color of a solid box.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_SOLID} by default.
     */
    public int getSolidColor()
    {
        return solid;
    }

    /**
     * Returns the color of a trigger.
     *
     * @return The color, packed {@code 0xAARRGGBB}, {@link #DEFAULT_TRIGGER} by default.
     */
    public int getTriggerColor()
    {
        return trigger;
    }

    /**
     * Draws the outline of the shape of each object: a box as a rectangle, a circle as a circle.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param shapes The shapes that draw the outlines, with their width, layer and blend mode (never {@code null}).
     * @param view The view of the camera, from meters to pixels of the logical frame (never {@code null}).
     * @param alpha The interpolation factor of the render callback, in [0, 1].
     * @return The number of shapes drawn: the objects whose shape has an area.
     * @throws IllegalArgumentException If an argument is {@code null} or {@code alpha} is outside [0, 1]; nothing is
     *             drawn then.
     * @throws IllegalStateException If the shapes are closed.
     */
    public int draw(CommandBuffer commands, Shapes shapes, ViewTransform view, double alpha)
    {
        checkDraw(commands, shapes, view, alpha);
        int drawn = 0;
        final int size = query.getCount();
        for (int position = 0; position < size; position++)
        {
            final Collidable box = collidables.get(position);
            if (box.getWidth() > 0.0 && box.getHeight() > 0.0)
            {
                shapes.color(box.isTrigger() ? trigger : solid);
                outline(commands, shapes, view, transformables.get(position), box, alpha);
                drawn++;
            }
        }
        return drawn;
    }

    /**
     * Draws the outline of one shape: its rectangle, or its circle.
     *
     * @param commands The command buffer of the frame.
     * @param shapes The shapes.
     * @param view The view of the camera.
     * @param position The position of the object.
     * @param box The shape of the object, with an area.
     * @param alpha The interpolation factor.
     */
    private static void outline(CommandBuffer commands,
                                Shapes shapes,
                                ViewTransform view,
                                Transformable position,
                                Collidable box,
                                double alpha)
    {
        final double x = position.getPreviousX() + (position.getX() - position.getPreviousX()) * alpha;
        final double y = position.getPreviousY() + (position.getY() - position.getPreviousY()) * alpha;
        if (box.isCircle())
        {
            final double centerX = view.toScreenX(x + box.getOffsetX());
            final double centerY = view.toScreenY(y + box.getOffsetY());
            final double radius = box.getRadius() * view.scale();
            shapes.circle(commands, (float) centerX, (float) centerY, (float) radius);
        }
        else
        {
            final double halfWidth = box.getWidth() * HALF;
            final double halfHeight = box.getHeight() * HALF;
            final double left = view.toScreenX(x + box.getOffsetX() - halfWidth);
            final double right = view.toScreenX(x + box.getOffsetX() + halfWidth);
            final double top = view.toScreenY(y + box.getOffsetY() + halfHeight);
            final double bottom = view.toScreenY(y + box.getOffsetY() - halfHeight);
            shapes.rectangle(commands, (float) left, (float) top, (float) (right - left), (float) (bottom - top));
        }
    }
}
