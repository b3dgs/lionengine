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
package com.b3dgs.lionengine.edit.live;

import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The selection of an entry of {@link LiveObjects} by the pointer, through the view of the camera, and its outline
 * (ADR-0335 decisions 1 and 3, ADR-0354).
 *
 * <p>
 * The pointer, in pixels of the frame, is converted to meters through the {@link CameraView} of the camera, zoom
 * included; the last listed entry that holds it is selected: an object whose box holds the point, edges included, or
 * an effect whose square of {@value LiveObjects#EFFECT_SIZE} pixels centered on its position holds the pointer. A press
 * on no entry clears the selection. The selection names its entry by file, id and kind, found again in the list at
 * each frame. The outline is the rectangle of the box through the view, as the debug overlay outlines the collision
 * boxes, moved by the offset of a drag of the level mode (ADR-0385). Runtime thread only; allocates nothing.
 * </p>
 */
final class ObjectPicker
{
    /** Color of the outline: opaque magenta. */
    static final int OUTLINE = 0xFFFF00FF;
    /** Half of a size. */
    private static final double HALF = 0.5;

    /** The entries. */
    private final LiveObjects objects;
    /** The file of the selected entry, {@code null} if none. */
    private ResourceKey file;
    /** The id of the selected entry. */
    private long id;
    /** {@code true} if the selected entry is an effect. */
    private boolean effect;
    /** The horizontal offset of the outline, in meters. */
    private double offsetX;
    /** The vertical offset of the outline, in meters. */
    private double offsetY;

    /**
     * Creates a picker without selection.
     *
     * @param objects The entries the game lists.
     */
    ObjectPicker(LiveObjects objects)
    {
        this.objects = objects;
    }

    /**
     * Returns the entry under the pointer.
     *
     * @param view The view of the camera.
     * @param x The horizontal position of the pointer, in pixels of the frame.
     * @param y The vertical position of the pointer, in pixels of the frame, Y down.
     * @return The index of the last listed entry that holds it, {@code -1} if none.
     */
    int pick(CameraView view, double x, double y)
    {
        int found = -1;
        for (int i = objects.getCount() - 1; i >= 0 && found < 0; i--)
        {
            if (holds(i, view, x, y))
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Selects the entry under the pointer, or clears the selection when none holds it.
     *
     * @param view The view of the camera.
     * @param x The horizontal position of the pointer, in pixels of the frame.
     * @param y The vertical position of the pointer, in pixels of the frame, Y down.
     */
    void select(CameraView view, double x, double y)
    {
        final int index = pick(view, x, y);
        if (index < 0)
        {
            clear();
        }
        else
        {
            file = objects.getFile(index);
            id = objects.getId(index);
            effect = objects.isEffect(index);
        }
    }

    /**
     * Clears the selection.
     */
    void clear()
    {
        file = null;
    }

    /**
     * Returns the file of the selected entry.
     *
     * @return The key, {@code null} if nothing is selected.
     */
    ResourceKey getFile()
    {
        return file;
    }

    /**
     * Returns the id of the selected entry.
     *
     * @return The id given by the game, meaningful while {@link #getFile()} is not {@code null}.
     */
    long getId()
    {
        return id;
    }

    /**
     * Moves the outline of the selected entry, while it is dragged. Allocates nothing.
     *
     * @param x The horizontal offset, in meters, {@code 0} for none.
     * @param y The vertical offset, in meters, {@code 0} for none.
     */
    void setOffset(double x, double y)
    {
        offsetX = x;
        offsetY = y;
    }

    /**
     * Returns the index of the selected entry in the list.
     *
     * @return The index, {@code -1} if nothing is selected or the entry is no longer listed.
     */
    int getIndex()
    {
        int index = -1;
        if (file != null)
        {
            index = objects.find(file, id, effect);
        }
        return index;
    }

    /**
     * Outlines the selected entry.
     *
     * @param commands The command buffer of the frame.
     * @param shapes The shapes of the outline, with their layer.
     * @param view The view of the camera.
     * @return {@code true} if an outline was drawn.
     */
    boolean draw(CommandBuffer commands, Shapes shapes, CameraView view)
    {
        final int index = getIndex();
        if (index >= 0)
        {
            final double x = objects.getX(index) + offsetX;
            final double y = objects.getY(index) + offsetY;
            final double left;
            final double top;
            final double width;
            final double height;
            if (objects.isEffect(index))
            {
                left = view.toScreenX(x) - LiveObjects.EFFECT_SIZE * HALF;
                top = view.toScreenY(y) - LiveObjects.EFFECT_SIZE * HALF;
                width = LiveObjects.EFFECT_SIZE;
                height = LiveObjects.EFFECT_SIZE;
            }
            else
            {
                final double halfWidth = objects.getWidth(index) * HALF;
                final double halfHeight = objects.getHeight(index) * HALF;
                left = view.toScreenX(x - halfWidth);
                top = view.toScreenY(y + halfHeight);
                width = view.toScreenX(x + halfWidth) - left;
                height = view.toScreenY(y - halfHeight) - top;
            }
            shapes.color(OUTLINE);
            shapes.rectangle(commands, (float) left, (float) top, (float) width, (float) height);
        }
        return index >= 0;
    }

    /**
     * Tells whether an entry holds the pointer.
     *
     * @param index The index of the entry.
     * @param view The view of the camera.
     * @param x The horizontal position of the pointer, in pixels.
     * @param y The vertical position of the pointer, in pixels.
     * @return {@code true} if it holds it.
     */
    private boolean holds(int index, CameraView view, double x, double y)
    {
        final boolean holds;
        if (objects.isEffect(index))
        {
            final double half = LiveObjects.EFFECT_SIZE * HALF;
            final double centerX = objects.getX(index);
            final double centerY = objects.getY(index);
            holds = Math.abs(x - view.toScreenX(centerX, centerY)) <= half
                    && Math.abs(y - view.toScreenY(centerX, centerY)) <= half;
        }
        else
        {
            holds = Math.abs(view.toWorldX(x, y) - objects.getX(index)) <= objects.getWidth(index) * HALF
                    && Math.abs(view.toWorldY(x, y) - objects.getY(index)) <= objects.getHeight(index) * HALF;
        }
        return holds;
    }
}
