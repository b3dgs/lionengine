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
package com.b3dgs.lionengine.editor;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.tilemap.IsometricLayout;
import com.b3dgs.lionengine.tilemap.TileLayout;

/**
 * Where the objects of an imported map are in the level (level-format.md, "Import", REQ-MAP-028, ADR-0612), in meters
 * from its bottom-left corner.
 *
 * <p>
 * The objects of a square map are given in cells. Those of an isometric map are given in cells of the ground, which the
 * layout places on the image: a rectangle of the ground becomes a diamond, a polygon of the level. Those of a hexagonal
 * or staggered map are given on the image, in boxes of a cell.
 * </p>
 */
final class ImportPlane
{
    /** The width of a cell, in meters. */
    private final double tileSize;
    /** The layout of the map, {@code null} for square cells. */
    private final TileLayout layout;

    /**
     * Creates the plane of a map.
     *
     * @param tileSize The width of a cell, in meters.
     * @param layout The layout of the map, {@code null} for square cells.
     */
    ImportPlane(double tileSize, TileLayout layout)
    {
        super();

        this.tileSize = tileSize;
        this.layout = layout;
    }

    /**
     * Returns the horizontal position of a point of the source.
     *
     * @param x The horizontal position in the source.
     * @param y The vertical position in the source.
     * @return The position, in meters.
     */
    double toX(double x, double y)
    {
        final double cells;
        if (layout instanceof final IsometricLayout isometric)
        {
            cells = isometric.toPixelX(x, y) / layout.getCellWidth();
        }
        else
        {
            cells = x;
        }
        return cells * tileSize;
    }

    /**
     * Returns the vertical position of a point of the source.
     *
     * @param x The horizontal position in the source.
     * @param y The vertical position in the source.
     * @return The position, in meters, Y up.
     */
    double toY(double x, double y)
    {
        final double cells;
        if (layout == null)
        {
            cells = y;
        }
        else if (layout instanceof final IsometricLayout isometric)
        {
            cells = isometric.toPixelY(x, y) / layout.getCellWidth();
        }
        else
        {
            cells = y * layout.getCellHeight() / layout.getCellWidth();
        }
        return cells * tileSize;
    }

    /**
     * Returns the shape of an object: a point at its center without an area, else its area, a polygon on an isometric
     * map.
     *
     * @param name The name of the shape.
     * @param object The object.
     * @return The shape, in meters.
     */
    LevelShape toShape(String name, SourceObject object)
    {
        final double x = object.x();
        final double y = object.y();
        final double right = x + object.width();
        final double top = y + object.height();
        final List<Double> coordinates = new ArrayList<>();
        final LevelShape.Kind kind;
        if (!object.hasArea())
        {
            kind = LevelShape.Kind.POINT;
            add(coordinates, object.centerX(), object.centerY());
        }
        else if (layout instanceof IsometricLayout)
        {
            kind = LevelShape.Kind.POLYGON;
            add(coordinates, x, y);
            add(coordinates, right, y);
            add(coordinates, right, top);
            add(coordinates, x, top);
        }
        else
        {
            kind = LevelShape.Kind.RECTANGLE;
            add(coordinates, x, y);
            add(coordinates, object.width(), object.height());
        }
        return new LevelShape(name, kind, coordinates);
    }

    /**
     * Adds a point of the source to coordinates.
     *
     * @param coordinates The coordinates, changed.
     * @param x The horizontal position in the source.
     * @param y The vertical position in the source.
     */
    private void add(List<Double> coordinates, double x, double y)
    {
        coordinates.add(Double.valueOf(toX(x, y)));
        coordinates.add(Double.valueOf(toY(x, y)));
    }
}
