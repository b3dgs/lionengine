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
package com.b3dgs.lionengine.editor.swing;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.List;

import com.b3dgs.lionengine.editor.view.LevelMarker;
import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.editor.view.level.LevelHits;
import com.b3dgs.lionengine.editor.view.level.LevelItem;
import com.b3dgs.lionengine.editor.view.level.ObjectTools;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.ObjectLayer;

/**
 * The part of the overlay of the level view that draws the object layers (level-format.md "The level view" and "The
 * level tab", decisions 19 and 22, ADR-0391), through the conversions of the {@link LevelPreview} as the last frame
 * drew the level: the shapes of each object layer shown, with their names; the markers of the objects of registry ids,
 * with their ids when the view draws no sprite for them; the selection, its square or its shape with the handles of
 * its points; and the gesture in progress of the {@link ObjectTools}, the object or the shape as it would be.
 * Thread: the Swing event thread.
 */
final class ObjectOverlay
{
    /** The color of the shapes. */
    static final Color SHAPE = new Color(0x40, 0xE0, 0xFF);
    /** The color of the markers. */
    static final Color MARKER = new Color(0xFF, 0x60, 0xD0);
    /** The color of the selection. */
    static final Color SELECTED = new Color(0xFF, 0xFF, 0x40);
    /** The color of the gesture in progress. */
    static final Color PENDING = SheetOverlay.CURRENT;
    /** The radius of a marker and of a point, in AWT units. */
    static final int RADIUS = 4;
    /** Half. */
    private static final double HALF = 0.5;

    /** The view of the level. */
    private final LevelPreview preview;
    /** The object and shape tools. */
    private final ObjectTools tools;

    /**
     * Creates the overlay of the objects.
     *
     * @param preview The view of the level (never {@code null}).
     * @param tools The object and shape tools, whose selection and gesture are drawn (never {@code null}).
     */
    ObjectOverlay(LevelPreview preview, ObjectTools tools)
    {
        super();

        this.preview = preview;
        this.tools = tools;
    }

    /**
     * Paints the object layers.
     *
     * @param g The graphics.
     * @param view The view.
     * @param level The level shown.
     */
    void paint(Graphics2D g, ViewPanel view, Level level)
    {
        g.setColor(SHAPE);
        for (int layer = 0; layer < level.layers().size(); layer++)
        {
            if (level.layers().get(layer) instanceof final ObjectLayer o && preview.isLayerVisible(o.name()))
            {
                for (final LevelShape shape : o.shapes())
                {
                    paintShape(g, view, shape, true);
                }
            }
        }
        paintMarkers(g, view, level);
        paintSelection(g, view, level);
        g.setColor(PENDING);
        final double[] moved = tools.getMovedObject();
        if (moved != null)
        {
            paintSquare(g, view, level, moved[0], moved[1]);
        }
        final LevelShape pending = tools.getPendingShape();
        if (pending != null)
        {
            paintShape(g, view, pending, false);
        }
    }

    /**
     * Paints the markers of the objects of registry ids of the layers shown.
     *
     * @param g The graphics.
     * @param view The view.
     * @param level The level shown.
     */
    private void paintMarkers(Graphics2D g, ViewPanel view, Level level)
    {
        g.setColor(MARKER);
        final List<LevelMarker> markers = preview.getMarkers();
        for (int i = 0; i < markers.size(); i++)
        {
            final LevelMarker marker = markers.get(i);
            if (preview.isLayerVisible(level.layers().get(marker.layer()).name()))
            {
                final LevelObject object = marker.object();
                final int x = toX(view, object.x());
                final int y = toY(view, object.y());
                g.drawOval(x - RADIUS, y - RADIUS, 2 * RADIUS, 2 * RADIUS);
                if (!marker.drawn())
                {
                    g.drawString(object.name() == null ? object.id() : object.name(), x + RADIUS + 1, y - RADIUS);
                }
            }
        }
    }

    /**
     * Paints the selection: the square of an object, or a shape with the handles of its points.
     *
     * @param g The graphics.
     * @param view The view.
     * @param level The level shown.
     */
    private void paintSelection(Graphics2D g, ViewPanel view, Level level)
    {
        final LevelItem item = tools.getSelection();
        final LevelObject object = item == null ? null : item.getObject(level);
        final LevelShape shape = item == null ? null : item.getShape(level);
        g.setColor(SELECTED);
        if (object != null)
        {
            paintSquare(g, view, level, object.x(), object.y());
        }
        if (shape != null)
        {
            paintShape(g, view, shape, false);
            final double[] points = LevelHits.getPoints(shape);
            for (int i = 0; i < points.length; i += 2)
            {
                g.fillRect(toX(view, points[i]) - RADIUS, toY(view, points[i + 1]) - RADIUS, 2 * RADIUS, 2 * RADIUS);
            }
        }
    }

    /**
     * Paints the square of an object, one tile wide around its position.
     *
     * @param g The graphics.
     * @param view The view.
     * @param level The level shown.
     * @param x The horizontal position of the object, in meters.
     * @param y The vertical position of the object, in meters.
     */
    private void paintSquare(Graphics2D g, ViewPanel view, Level level, double x, double y)
    {
        final double half = level.tileSize() * HALF;
        final int left = toX(view, x - half);
        final int top = toY(view, y + half);
        g.drawRect(left, top, toX(view, x + half) - left, toY(view, y - half) - top);
    }

    /**
     * Paints a shape, and its name.
     *
     * @param g The graphics.
     * @param view The view.
     * @param shape The shape.
     * @param named {@code true} to draw its name.
     */
    private void paintShape(Graphics2D g, ViewPanel view, LevelShape shape, boolean named)
    {
        final double[] points = LevelHits.getPoints(shape);
        final int x = toX(view, points[0]);
        final int y = toY(view, points[1]);
        if (shape.kind() == LevelShape.Kind.POINT)
        {
            g.drawLine(x - RADIUS, y, x + RADIUS, y);
            g.drawLine(x, y - RADIUS, x, y + RADIUS);
        }
        else if (shape.kind() == LevelShape.Kind.RECTANGLE)
        {
            final int top = toY(view, points[2 + 1]);
            g.drawRect(x, top, toX(view, points[2]) - x, y - top);
        }
        else
        {
            final int count = points.length / 2;
            final int[] xs = new int[count];
            final int[] ys = new int[count];
            for (int i = 0; i < count; i++)
            {
                xs[i] = toX(view, points[2 * i]);
                ys[i] = toY(view, points[2 * i + 1]);
            }
            if (shape.kind() == LevelShape.Kind.POLYGON)
            {
                g.drawPolygon(xs, ys, count);
            }
            else
            {
                g.drawPolyline(xs, ys, count);
            }
        }
        if (named)
        {
            g.drawString(shape.name(), x + RADIUS, y - RADIUS);
        }
    }

    /**
     * Returns the horizontal position of a position of the level in the component of a view.
     *
     * @param view The view.
     * @param meters The horizontal position, in meters.
     * @return The position, in AWT units of the component.
     */
    private int toX(ViewPanel view, double meters)
    {
        return view.toComponentX(preview.toFrameX(meters));
    }

    /**
     * Returns the vertical position of a position of the level in the component of a view.
     *
     * @param view The view.
     * @param meters The vertical position, in meters.
     * @return The position, in AWT units of the component.
     */
    private int toY(ViewPanel view, double meters)
    {
        return view.toComponentY(preview.toFrameY(meters));
    }
}
