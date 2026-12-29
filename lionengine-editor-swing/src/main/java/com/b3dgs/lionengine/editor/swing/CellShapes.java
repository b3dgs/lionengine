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

import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.Path2D;

import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.editor.view.level.TileArea;
import com.b3dgs.lionengine.level.LevelCells;

/**
 * The outlines of the cells of a level in the component of its view, as the last frame drew the level (level-format.md,
 * "Level tab", REQ-MAP-028): a rectangle for square cells, a polygon for the others, a rectangle of cells being then
 * the polygons of its cells the component shows. Thread: the Swing event thread.
 */
final class CellShapes
{
    /** The view of the level. */
    private final LevelPreview preview;
    /** The horizontal positions of the corners of a cell, in meters. */
    private final double[] xs = new double[LevelCells.MAX_OUTLINE];
    /** The vertical positions of the corners of a cell, in meters. */
    private final double[] ys = new double[LevelCells.MAX_OUTLINE];

    /**
     * Creates the outlines.
     *
     * @param preview The view of the level.
     */
    CellShapes(LevelPreview preview)
    {
        super();

        this.preview = preview;
    }

    /**
     * Tells whether the cells of the level shown are square.
     *
     * @return {@code true} for square cells, drawn as rectangles, or without a level shown.
     */
    boolean isSquare()
    {
        final LevelCells cells = preview.getCells();
        return cells == null || cells.getLayout() == null;
    }

    /**
     * Returns the bounds of the level.
     *
     * @param view The view.
     * @return The box around its cells, in AWT units of the component; {@code null} without a level shown.
     */
    Rectangle getBounds(ViewPanel view)
    {
        final LevelCells cells = preview.getCells();
        Rectangle bounds = null;
        if (cells != null)
        {
            bounds = getBounds(view, 0.0, 0.0, cells.getWidth(), cells.getHeight());
        }
        return bounds;
    }

    /**
     * Returns the outline of a cell.
     *
     * @param view The view.
     * @param tx The column.
     * @param ty The row.
     * @return The outline, in AWT units of the component: a rectangle for a square, a polygon otherwise from a lowest
     *         corner; {@code null} without a level shown.
     */
    Shape getCell(ViewPanel view, int tx, int ty)
    {
        final LevelCells cells = preview.getCells();
        Shape shape = null;
        if (cells != null)
        {
            final int count = cells.getOutline(tx, ty, xs, ys);
            if (isSquare())
            {
                shape = getBounds(view, xs[0], ys[0], xs[2], ys[2]);
            }
            else
            {
                final Polygon polygon = new Polygon();
                for (int i = 0; i < count; i++)
                {
                    polygon.addPoint(toX(view, xs[i]), toY(view, ys[i]));
                }
                shape = polygon;
            }
        }
        return shape;
    }

    /**
     * Returns the outline of a rectangle of cells.
     *
     * @param view The view.
     * @param area The rectangle of cells, from its bottom-left cell.
     * @return The outline, in AWT units of the component: a rectangle for squares, the polygons of the cells shown
     *         otherwise; {@code null} without a level shown.
     */
    Shape getArea(ViewPanel view, TileArea area)
    {
        final LevelCells cells = preview.getCells();
        Shape shape = null;
        if (cells != null && isSquare())
        {
            cells.getOutline(area.tx(), area.ty(), xs, ys);
            final double left = xs[0];
            final double bottom = ys[0];
            cells.getOutline(area.tx() + area.width() - 1, area.ty() + area.height() - 1, xs, ys);
            shape = getBounds(view, left, bottom, xs[2], ys[2]);
        }
        else if (cells != null)
        {
            final Path2D path = new Path2D.Double();
            for (int ty = area.ty(); ty < area.ty() + area.height(); ty++)
            {
                appendRow(path, view, area, ty);
            }
            shape = path;
        }
        return shape;
    }

    /**
     * Adds the outlines of the cells shown of a row of a rectangle.
     *
     * @param path The outlines, completed.
     * @param view The view.
     * @param area The rectangle of cells.
     * @param ty The row.
     */
    private void appendRow(Path2D path, ViewPanel view, TileArea area, int ty)
    {
        for (int tx = area.tx(); tx < area.tx() + area.width(); tx++)
        {
            final Shape cell = getCell(view, tx, ty);
            if (cell.intersects(0.0, 0.0, view.getWidth(), view.getHeight()))
            {
                path.append(cell, false);
            }
        }
    }

    /**
     * Paints the outline of cells: a rectangle inside its bounds.
     *
     * @param g The graphics.
     * @param shape The outline, from this object.
     */
    static void draw(Graphics2D g, Shape shape)
    {
        if (shape instanceof final Rectangle area)
        {
            g.drawRect(area.x, area.y, area.width - 1, area.height - 1);
        }
        else
        {
            g.draw(shape);
        }
    }

    /**
     * Paints the outline of a rectangle of cells, if any.
     *
     * @param g The graphics.
     * @param view The view.
     * @param area The rectangle of cells, {@code null} for none.
     */
    void draw(Graphics2D g, ViewPanel view, TileArea area)
    {
        if (area != null)
        {
            draw(g, getArea(view, area));
        }
    }

    /**
     * Fills a rectangle of cells, if any.
     *
     * @param g The graphics.
     * @param view The view.
     * @param area The rectangle of cells, {@code null} for none.
     */
    void fill(Graphics2D g, ViewPanel view, TileArea area)
    {
        if (area != null)
        {
            g.fill(getArea(view, area));
        }
    }

    /**
     * Paints a side of a cell of a polygon.
     *
     * @param g The graphics.
     * @param cell The polygon.
     * @param side The index of the corner the side starts from.
     */
    static void drawSide(Graphics2D g, Polygon cell, int side)
    {
        final int next = (side + 1) % cell.npoints;
        g.drawLine(cell.xpoints[side], cell.ypoints[side], cell.xpoints[next], cell.ypoints[next]);
    }

    /**
     * Returns the bounds of a box of the level.
     *
     * @param view The view.
     * @param left The left, in meters.
     * @param bottom The bottom, in meters.
     * @param right The right, in meters.
     * @param top The top, in meters.
     * @return The bounds, in AWT units of the component.
     */
    private Rectangle getBounds(ViewPanel view, double left, double bottom, double right, double top)
    {
        final int x = toX(view, left);
        final int y = toY(view, top);
        return new Rectangle(x, y, toX(view, right) - x, toY(view, bottom) - y);
    }

    /**
     * Converts a horizontal position into the component.
     *
     * @param view The view.
     * @param meters The position, in meters.
     * @return The position, in AWT units.
     */
    int toX(ViewPanel view, double meters)
    {
        return view.toComponentX(preview.toFrameX(meters));
    }

    /**
     * Converts a vertical position into the component.
     *
     * @param view The view.
     * @param meters The position, in meters, Y up.
     * @return The position, in AWT units.
     */
    int toY(ViewPanel view, double meters)
    {
        return view.toComponentY(preview.toFrameY(meters));
    }
}
