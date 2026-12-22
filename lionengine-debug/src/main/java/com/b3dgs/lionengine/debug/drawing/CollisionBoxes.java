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
 * Outlines the collision shapes of the objects of a world, for a debug overlay (ADR-0215, ADR-0377, ADR-0477,
 * REQ-DEBUG-004).
 *
 * <p>
 * Every object having a {@link Transformable} and a {@link Collidable} is drawn as the outline of its shape, centered
 * on its position interpolated with the {@code alpha} of the render callback plus the offset of the shape, as the
 * {@code CollisionSystem} sees it after the last step: a box as the outline of its rectangle, a circle
 * ({@link Collidable#isCircle()}) as the outline of its circle, of its radius through the scale of the view; in
 * the color of {@link #SOLIDS} for a solid shape, of {@link #TRIGGERS} for a trigger. The meters of the world, Y
 * up, become pixels of the logical frame, Y down, through the {@link ViewTransform} of a camera. A shape of no area (a
 * size or a radius of {@code 0}) draws nothing. The objects are those of the query as of the last flush of the world.
 * The rigid bodies of {@code dynamics} are outlined by {@link BodyOutlines}.
 * </p>
 *
 * <p>
 * The outlines are entries of the {@link Shapes} given at the creation, with its line width, layer and blend mode;
 * their color is set by the drawing and left at the color of the last shape. Every shape is drawn, in the frame or not.
 * The query of the objects is created with this object and lives with the world. Runtime thread only; drawing allocates
 * nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class CollisionBoxes implements WorldDrawing
{
    /** Family: the solid shapes. */
    public static final int SOLIDS = 1;
    /** Family: the triggers. */
    public static final int TRIGGERS = 2;
    /** Every family. */
    public static final int ALL = SOLIDS | TRIGGERS;
    /** Default color of the solid shapes: opaque green. */
    public static final int DEFAULT_SOLID = 0xFF00FF00;
    /** Default color of the triggers: opaque yellow. */
    public static final int DEFAULT_TRIGGER = 0xFFFFFF00;

    /** Half of a size. */
    private static final double HALF = 0.5;

    /** Objects having a position and a box. */
    private final Query query;
    /** Positions of the objects of the query. */
    private final TraitReader<Transformable> transformables;
    /** Boxes of the objects of the query. */
    private final TraitReader<Collidable> collidables;
    /** The shapes. */
    private final Shapes shapes;
    /** The families drawn and their colors. */
    private final Families families = new Families(DEFAULT_SOLID, DEFAULT_TRIGGER);

    /**
     * Creates the outlines of the objects of a world.
     *
     * @param world The world (never {@code null}).
     * @param transformables The storage of {@link Transformable#TYPE} in the world (never {@code null}).
     * @param collidables The storage of {@link Collidable#TYPE} in the world (never {@code null}).
     * @param shapes The shapes that draw the outlines, with their width, layer and blend mode (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null} or a storage belongs to another world.
     * @throws IllegalStateException If called during a flush, or if the world failed.
     */
    public CollisionBoxes(World world,
                          TraitStorage<Transformable> transformables,
                          TraitStorage<Collidable> collidables,
                          Shapes shapes)
    {
        DrawingChecks.checkNotNull(world, "World");
        DrawingChecks.checkNotNull(transformables, "Transformables");
        DrawingChecks.checkNotNull(collidables, "Collidables");
        DrawingChecks.checkNotNull(shapes, "Shapes");
        query = world.createQuery(transformables, collidables);
        this.transformables = transformables.createReader(query);
        this.collidables = collidables.createReader(query);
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
    public int draw(CommandBuffer commands, ViewTransform view, int frameWidth, int frameHeight, double alpha)
    {
        DrawingChecks.checkDraw(commands, view, frameWidth, frameHeight, alpha);
        final int before = commands.size();
        final int size = families.get() == 0 ? 0 : query.getCount();
        for (int position = 0; position < size; position++)
        {
            final Collidable box = collidables.get(position);
            final int family = box.isTrigger() ? TRIGGERS : SOLIDS;
            if (families.has(family) && box.getWidth() > 0.0 && box.getHeight() > 0.0)
            {
                shapes.color(families.getColor(family));
                outline(commands, view, transformables.get(position), box, alpha);
            }
        }
        return commands.size() - before;
    }

    /**
     * Draws the outline of one shape: its rectangle, or its circle.
     *
     * @param commands The command buffer of the frame.
     * @param view The view of the camera.
     * @param position The position of the object.
     * @param box The shape of the object, with an area.
     * @param alpha The interpolation factor.
     */
    private void outline(CommandBuffer commands,
                         ViewTransform view,
                         Transformable position,
                         Collidable box,
                         double alpha)
    {
        final double x = position.getX(alpha);
        final double y = position.getY(alpha);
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
