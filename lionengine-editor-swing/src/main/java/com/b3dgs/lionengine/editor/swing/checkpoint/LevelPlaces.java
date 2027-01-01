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
package com.b3dgs.lionengine.editor.swing.checkpoint;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.swing.GroundSurface;
import com.b3dgs.lionengine.editor.view.level.LevelEdit;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelArea;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.tilemap.TilesetDefinition;

/**
 * The start and the checkpoints of a level, and their changes. The places are those of the first layer that has an
 * entry, else of the first object layer; a level has one.
 */
final class LevelPlaces
{
    /** Half a tile. */
    private static final double HALF = 0.5;
    /** The start of the name of a new checkpoint: followed by a number. */
    private static final String NAME = "restart-";

    /** How the game uses them. */
    private final CheckpointRules rules;
    /** The level. */
    private final Level level;
    /** The tiles of its ground, {@code null} without one. */
    private final TilesetDefinition tileset;
    /** The ground, {@code null} without one. */
    private final TileLayer ground;
    /** The index of the layer of the places, -1 without one. */
    private final int index;

    /**
     * Create the places of a level.
     * 
     * @param rules How the game uses them.
     * @param level The level, {@code null} while its file is not valid.
     * @param ground Its ground, {@code null} without one.
     * @param tileset The tiles of its ground, {@code null} without one.
     */
    LevelPlaces(CheckpointRules rules, Level level, TileLayer ground, TilesetDefinition tileset)
    {
        super();
        this.rules = rules;
        this.level = level;
        this.ground = ground;
        this.tileset = tileset;
        index = level == null ? -1 : find(level);
    }

    /**
     * Find the layer of the places.
     * 
     * @param level The level.
     * @return Its index, -1 without an object layer.
     */
    private static int find(Level level)
    {
        int found = -1;
        for (int i = level.layers().size() - 1; i >= 0; i--)
        {
            final LevelLayer layer = level.layers().get(i);
            if (layer instanceof final ObjectLayer objects && (found < 0 || !objects.entries().isEmpty()))
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Tell whether the level can hold checkpoints.
     * 
     * @return {@code true} if it has an object layer.
     */
    boolean isUsable()
    {
        return index >= 0;
    }

    /**
     * Get the height of the feet on the ground under a place.
     * 
     * @param x The horizontal place, tiles.
     * @param y The vertical place, tiles.
     * @return The height, tiles.
     */
    double getFeet(double x, double y)
    {
        return findGround(x, y) + rules.feet();
    }

    /**
     * Get the width of the level: a place out of it is never met.
     * 
     * @return The width, tiles, 0 without a level.
     */
    double getWidth()
    {
        return level == null ? 0.0 : level.width();
    }

    /**
     * Get the height of the level.
     * 
     * @return The height, tiles, 0 without a level.
     */
    double getHeight()
    {
        return level == null ? 0.0 : level.height();
    }

    /**
     * Tell whether a place is in the level.
     * 
     * @param x The horizontal place, tiles.
     * @param y The vertical place, tiles.
     * @return {@code true} if it is.
     */
    boolean isIn(double x, double y)
    {
        return x >= 0.0 && x < getWidth() && y >= 0.0 && y < getHeight();
    }

    /**
     * Get the layer of the places.
     * 
     * @return The layer.
     */
    private ObjectLayer getLayer()
    {
        return (ObjectLayer) level.layers().get(index);
    }

    /**
     * Get the checkpoints by their order.
     * 
     * @return The checkpoints.
     */
    List<LevelCheckpoint> getCheckpoints()
    {
        final List<LevelCheckpoint> checkpoints = new ArrayList<>();
        if (isUsable())
        {
            checkpoints.addAll(getLayer().checkpoints());
            checkpoints.sort(Comparator.comparingInt(LevelCheckpoint::order));
        }
        return checkpoints;
    }

    /**
     * Get the start of the level.
     * 
     * @return The entry, {@code null} without one.
     */
    LevelEntry getStart()
    {
        final int start = isUsable() ? findStart() : -1;
        return start < 0 ? null : getLayer().entries().get(start);
    }

    /**
     * Find the start of the level.
     * 
     * @return The index of the entry, -1 without one.
     */
    private int findStart()
    {
        final List<LevelEntry> entries = getLayer().entries();
        for (int i = 0; i < entries.size(); i++)
        {
            if (rules.start().equals(entries.get(i).name()))
            {
                return i;
            }
        }
        return -1;
    }

    /**
     * Find the cell of the ground under a place.
     * 
     * @param x The horizontal place, tiles.
     * @param y The vertical place, tiles.
     * @return The row of the first cell with a surface at the place or under it, the row of the place without one.
     */
    private int findGround(double x, double y)
    {
        final int column = (int) Math.floor(x);
        final int row = (int) Math.floor(y);
        if (ground != null && column >= 0 && column < ground.width())
        {
            for (int ty = Math.min(row, ground.height() - 1); ty >= 0; ty--)
            {
                if (isGround(column, ty))
                {
                    return ty;
                }
            }
        }
        return row;
    }

    /**
     * Tell whether a player can stand in a cell.
     * 
     * @param tx The column.
     * @param ty The row.
     * @return {@code true} if it has a surface that is not inside the ground.
     */
    private boolean isGround(int tx, int ty)
    {
        final int tile = ground.getTile(tx, ty);
        final int over = ty + 1 < ground.height() ? ground.getTile(tx, ty + 1) : -1;
        final int marks = ground.hasMarks() ? ground.getMarks(tx, ty) : 0;
        return !GroundSurface.isInside(tileset, tile, over) && rules.surfaces().get(tileset, tile, marks) != null;
    }

    /**
     * Create a checkpoint on the ground under a place.
     * 
     * @param x The horizontal place, tiles.
     * @param y The vertical place, tiles.
     * @return The checkpoint, the last one.
     */
    LevelCheckpoint create(double x, double y)
    {
        final List<LevelCheckpoint> checkpoints = getCheckpoints();
        final int order = checkpoints.isEmpty() ? 0 : checkpoints.get(checkpoints.size() - 1).order() + 1;
        final double column = Math.floor(x);
        final int row = findGround(x, y);
        return new LevelCheckpoint(getFreeName(checkpoints),
                                   new LevelArea(column, row, 1.0, rules.height()),
                                   column + HALF,
                                   getFeet(x, y),
                                   order);
    }

    /**
     * Get a name no checkpoint has.
     * 
     * @param checkpoints The checkpoints.
     * @return The name.
     */
    private static String getFreeName(List<LevelCheckpoint> checkpoints)
    {
        int number = 0;
        boolean used = true;
        while (used)
        {
            number++;
            final String name = NAME + number;
            used = checkpoints.stream().anyMatch(checkpoint -> checkpoint.name().equals(name));
        }
        return NAME + number;
    }

    /**
     * Get the change that adds a checkpoint.
     * 
     * @param checkpoint The checkpoint.
     * @return The change.
     */
    LevelEdit add(LevelCheckpoint checkpoint)
    {
        return edits -> edits.addCheckpoint(index, checkpoint);
    }

    /**
     * Get the change of a checkpoint.
     * 
     * @param before The checkpoint.
     * @param after The checkpoint changed.
     * @return The change.
     */
    LevelEdit set(LevelCheckpoint before, LevelCheckpoint after)
    {
        return edits -> edits.setCheckpoint(index, getLayer().checkpoints().indexOf(before), after);
    }

    /**
     * Get the change that removes a checkpoint.
     * 
     * @param checkpoint The checkpoint.
     * @return The change.
     */
    LevelEdit remove(LevelCheckpoint checkpoint)
    {
        return edits -> edits.removeCheckpoint(index, getLayer().checkpoints().indexOf(checkpoint));
    }

    /**
     * Get the change that moves the start.
     * 
     * @param x The horizontal place, tiles.
     * @param y The vertical place, tiles.
     * @return The change.
     */
    LevelEdit moveStart(double x, double y)
    {
        return edits -> edits.setEntry(index, findStart(), new LevelEntry(rules.start(), x, y));
    }

    /**
     * Get the change that gives the checkpoints their order.
     * 
     * @param checkpoints The checkpoints, the first met first.
     * @return The change.
     */
    LevelEdit order(List<LevelCheckpoint> checkpoints)
    {
        final List<Operation> operations = new ArrayList<>();
        for (int i = 0; i < checkpoints.size(); i++)
        {
            final int place = getLayer().checkpoints().indexOf(checkpoints.get(i));
            operations.add(Operation.replace("/layers/" + index + "/checkpoints/" + place + "/order", i));
        }
        return edits -> new OperationGroup(operations, "Order the checkpoints");
    }

    /**
     * Get the checkpoints from the nearest to the farthest from the start, left to right, or right to left when most
     * of the level is at the left of the start.
     * 
     * @return The checkpoints.
     */
    List<LevelCheckpoint> getSorted()
    {
        final List<LevelCheckpoint> checkpoints = getCheckpoints();
        final LevelEntry start = getStart();
        final boolean back = start != null && start.x() > level.width() * HALF;
        final Comparator<LevelCheckpoint> comparator = Comparator.comparingDouble(LevelCheckpoint::restartX);
        checkpoints.sort(back ? comparator.reversed() : comparator);
        return checkpoints;
    }
}
