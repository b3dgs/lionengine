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
package com.b3dgs.lionengine.showcase.meadow;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.ObjectLayer;

/**
 * What the game reads of a level ({@link Level}): its objects and its shapes, never changed once read.
 */
final class LevelContent
{
    /** Name of the start. */
    private static final String TYPE_START = "start";
    /** Name of the den. */
    private static final String TYPE_DEN = "den";
    /** Name of a coin. */
    private static final String TYPE_COIN = "coin";
    /** Name of a heart block. */
    private static final String TYPE_HEART = "heart";
    /** Name of a loop. */
    private static final String TYPE_LOOP = "loop";

    /** The level as read. */
    private final com.b3dgs.lionengine.level.Level model;
    /** The objects of the level, in its order. */
    private final List<LevelObject> objects;
    /** The coins, by cell. */
    private final boolean[] coins;
    /** The heart blocks, by cell. */
    private final boolean[] hearts;
    /** The props: moving planks, lifts and crates. */
    private final List<Level.Placement> placements;
    /** The loops, in the order of the map. */
    private final List<Level.Loop> loops;
    /** The start of the fox. */
    private final Level.Area start;
    /** The den. */
    private final Level.Area den;

    /**
     * Reads the objects and the shapes of a level.
     *
     * @param level The level.
     * @throws IllegalArgumentException If the start or the den is missing or given twice, or a shape of the game
     *             neither a point nor a rectangle.
     */
    LevelContent(com.b3dgs.lionengine.level.Level level)
    {
        model = level;
        final List<LevelObject> read = new ArrayList<>();
        final Map<String, List<Level.Area>> areas = new HashMap<>();
        for (final LevelLayer layer : level.layers())
        {
            if (layer instanceof final ObjectLayer objectLayer)
            {
                read.addAll(objectLayer.objects());
                for (final LevelShape shape : objectLayer.shapes())
                {
                    areas.computeIfAbsent(shape.name(), name -> new ArrayList<>()).add(Level.Area.of(shape));
                }
            }
        }
        objects = List.copyOf(read);
        start = single(areas, TYPE_START);
        den = single(areas, TYPE_DEN);
        placements = readProps(areas);
        loops = areas(areas, TYPE_LOOP).stream()
                                       .map(area -> new Level.Loop(area.getCenterX(), area.y(), area.width() / 2.0))
                                       .toList();
        coins = mark(areas(areas, TYPE_COIN));
        hearts = mark(areas(areas, TYPE_HEART));
    }

    /**
     * Returns the level as read.
     *
     * @return The level.
     */
    com.b3dgs.lionengine.level.Level getModel()
    {
        return model;
    }

    /**
     * Returns the objects of the level.
     *
     * @return The objects, in the order of the level; unmodifiable.
     */
    List<LevelObject> getObjects()
    {
        return objects;
    }

    /**
     * Tells whether a cell holds a coin.
     *
     * @param cell The index of the cell, row by row from the bottom.
     * @return {@code true} for a coin.
     */
    boolean hasCoin(int cell)
    {
        return coins[cell];
    }

    /**
     * Tells whether a cell holds a heart block.
     *
     * @param cell The index of the cell, row by row from the bottom.
     * @return {@code true} for a heart block.
     */
    boolean hasHeart(int cell)
    {
        return hearts[cell];
    }

    /**
     * Returns the places of the props.
     *
     * @return The props, kind by kind; unmodifiable.
     */
    List<Level.Placement> getPlacements()
    {
        return placements;
    }

    /**
     * Returns the loops.
     *
     * @return The loops, in the order of the map; unmodifiable, the same list at each call.
     */
    List<Level.Loop> getLoops()
    {
        return loops;
    }

    /**
     * Returns the start of the fox.
     *
     * @return The point, in tiles.
     */
    Level.Area getStart()
    {
        return start;
    }

    /**
     * Returns the den.
     *
     * @return The rectangle, in tiles.
     */
    Level.Area getDen()
    {
        return den;
    }

    /**
     * Returns the shapes of a name.
     *
     * @param areas The shapes, by name.
     * @param name The name.
     * @return The shapes of that name, in the order of the level; empty if none.
     */
    private static List<Level.Area> areas(Map<String, List<Level.Area>> areas, String name)
    {
        return areas.getOrDefault(name, List.of());
    }

    /**
     * Returns the only shape of a name.
     *
     * @param areas The shapes, by name.
     * @param name The name.
     * @return The shape.
     * @throws IllegalArgumentException If there is not exactly one shape of that name.
     */
    private static Level.Area single(Map<String, List<Level.Area>> areas, String name)
    {
        final List<Level.Area> named = areas(areas, name);
        if (named.size() != 1)
        {
            throw new IllegalArgumentException("Not one " + name + ": " + named.size());
        }
        return named.get(0);
    }

    /**
     * Reads the places of the props.
     *
     * @param areas The shapes, by name.
     * @return The props, kind by kind; unmodifiable.
     */
    private static List<Level.Placement> readProps(Map<String, List<Level.Area>> areas)
    {
        final List<Level.Placement> props = new ArrayList<>();
        for (final PropKind kind : PropKind.values())
        {
            for (final Level.Area area : areas(areas, kind.getType()))
            {
                props.add(new Level.Placement(kind, area.x(), area.y(), area.width(), area.height()));
            }
        }
        return List.copyOf(props);
    }

    /**
     * Marks the cells of shapes of one cell each, those outside the level left out.
     *
     * @param areas The shapes.
     * @return The cells marked, row by row from the bottom.
     */
    private boolean[] mark(List<Level.Area> areas)
    {
        final int width = model.width();
        final boolean[] grid = new boolean[width * model.height()];
        for (final Level.Area area : areas)
        {
            final int x = (int) Math.floor(area.getCenterX());
            final int y = (int) Math.floor(area.getCenterY());
            if (x >= 0 && x < width && y >= 0 && y < model.height())
            {
                grid[y * width + x] = true;
            }
        }
        return grid;
    }
}
