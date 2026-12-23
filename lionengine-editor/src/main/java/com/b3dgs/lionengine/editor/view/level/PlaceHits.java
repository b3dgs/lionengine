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
package com.b3dgs.lionengine.editor.view.level;

import java.util.List;

import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelArea;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.ObjectLayer;

/**
 * Finds the entry, the checkpoint or the exit of a level under the pointer, and moves one (REQ-EDIT-015, ADR-0436):
 * the layers from the top; in a layer an entry near the pointer, then the restart point of a checkpoint near it, then
 * the area of an exit, then the area of a checkpoint holding it.
 */
final class PlaceHits
{
    /**
     * Returns the place under the pointer.
     *
     * @param level The level shown.
     * @param x The horizontal position of the pointer, in meters.
     * @param y The vertical position of the pointer, in meters, Y up.
     * @param tolerance The distance of a point to the pointer that picks it, in meters.
     * @return The place, {@code null} for none.
     */
    static PlaceItem pick(Level level, double x, double y, double tolerance)
    {
        final List<LevelLayer> layers = level.layers();
        PlaceItem found = null;
        for (int i = layers.size() - 1; found == null && i >= 0; i--)
        {
            if (layers.get(i) instanceof final ObjectLayer objects)
            {
                found = pick(objects, i, x, y, tolerance);
            }
        }
        return found;
    }

    /**
     * Returns an entry moved.
     *
     * @param entry The entry.
     * @param dx The horizontal translation, in meters.
     * @param dy The vertical translation, in meters.
     * @return The entry moved.
     */
    static LevelEntry move(LevelEntry entry, double dx, double dy)
    {
        return new LevelEntry(entry.name(), entry.x() + dx, entry.y() + dy);
    }

    /**
     * Returns a checkpoint moved, its area and its restart point.
     *
     * @param checkpoint The checkpoint.
     * @param dx The horizontal translation, in meters.
     * @param dy The vertical translation, in meters.
     * @return The checkpoint moved.
     */
    static LevelCheckpoint move(LevelCheckpoint checkpoint, double dx, double dy)
    {
        return new LevelCheckpoint(checkpoint.name(),
                                   move(checkpoint.area(), dx, dy),
                                   checkpoint.restartX() + dx,
                                   checkpoint.restartY() + dy,
                                   checkpoint.order());
    }

    /**
     * Returns an exit moved.
     *
     * @param exit The exit.
     * @param dx The horizontal translation, in meters.
     * @param dy The vertical translation, in meters.
     * @return The exit moved.
     */
    static LevelExit move(LevelExit exit, double dx, double dy)
    {
        return new LevelExit(exit.name(), move(exit.area(), dx, dy), exit.level(), exit.entry(), exit.transition());
    }

    /**
     * Returns the area between two corners.
     *
     * @param x1 The horizontal position of a corner, in meters.
     * @param y1 The vertical position of a corner, in meters.
     * @param x2 The horizontal position of the other corner, in meters.
     * @param y2 The vertical position of the other corner, in meters.
     * @return The area, {@code null} if it has no positive size.
     */
    static LevelArea area(double x1, double y1, double x2, double y2)
    {
        final double width = Math.abs(x2 - x1);
        final double height = Math.abs(y2 - y1);
        LevelArea area = null;
        if (width > 0.0 && height > 0.0)
        {
            area = new LevelArea(Math.min(x1, x2), Math.min(y1, y2), width, height);
        }
        return area;
    }

    /**
     * Returns the place of a layer under the pointer.
     *
     * @param objects The layer.
     * @param layer Its index.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @param tolerance The tolerance, in meters.
     * @return The place, {@code null} for none.
     */
    private static PlaceItem pick(ObjectLayer objects, int layer, double x, double y, double tolerance)
    {
        PlaceItem found = null;
        final List<LevelEntry> entries = objects.entries();
        for (int j = entries.size() - 1; found == null && j >= 0; j--)
        {
            if (isNear(entries.get(j).x(), entries.get(j).y(), x, y, tolerance))
            {
                found = new PlaceItem(LevelTool.ENTRY, layer, j);
            }
        }
        final List<LevelCheckpoint> checkpoints = objects.checkpoints();
        for (int j = checkpoints.size() - 1; found == null && j >= 0; j--)
        {
            if (isNear(checkpoints.get(j).restartX(), checkpoints.get(j).restartY(), x, y, tolerance))
            {
                found = new PlaceItem(LevelTool.CHECKPOINT, layer, j);
            }
        }
        if (found == null)
        {
            found = pickArea(objects, layer, x, y);
        }
        return found;
    }

    /**
     * Returns the exit, else the checkpoint, of a layer whose area holds a point, the last one first.
     *
     * @param objects The layer.
     * @param layer Its index.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @return The place, {@code null} for none.
     */
    private static PlaceItem pickArea(ObjectLayer objects, int layer, double x, double y)
    {
        PlaceItem found = null;
        final List<LevelExit> exits = objects.exits();
        for (int j = exits.size() - 1; found == null && j >= 0; j--)
        {
            if (isInside(exits.get(j).area(), x, y))
            {
                found = new PlaceItem(LevelTool.EXIT, layer, j);
            }
        }
        final List<LevelCheckpoint> checkpoints = objects.checkpoints();
        for (int j = checkpoints.size() - 1; found == null && j >= 0; j--)
        {
            if (isInside(checkpoints.get(j).area(), x, y))
            {
                found = new PlaceItem(LevelTool.CHECKPOINT, layer, j);
            }
        }
        return found;
    }

    /**
     * Returns an area moved.
     *
     * @param area The area.
     * @param dx The horizontal translation.
     * @param dy The vertical translation.
     * @return The area moved.
     */
    private static LevelArea move(LevelArea area, double dx, double dy)
    {
        return new LevelArea(area.x() + dx, area.y() + dy, area.width(), area.height());
    }

    /**
     * Tells whether a point is near the pointer.
     *
     * @param px The horizontal position of the point.
     * @param py The vertical position of the point.
     * @param x The horizontal position of the pointer.
     * @param y The vertical position of the pointer.
     * @param tolerance The tolerance.
     * @return {@code true} if within the tolerance on both axes.
     */
    private static boolean isNear(double px, double py, double x, double y, double tolerance)
    {
        return Math.abs(px - x) <= tolerance && Math.abs(py - y) <= tolerance;
    }

    /**
     * Tells whether a position is inside an area.
     *
     * @param area The area.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @return {@code true} if inside.
     */
    private static boolean isInside(LevelArea area, double x, double y)
    {
        final boolean horizontal = x >= area.x() && x <= area.x() + area.width();
        return horizontal && y >= area.y() && y <= area.y() + area.height();
    }

    /**
     * Private constructor.
     */
    private PlaceHits()
    {
        throw new UnsupportedOperationException();
    }
}
