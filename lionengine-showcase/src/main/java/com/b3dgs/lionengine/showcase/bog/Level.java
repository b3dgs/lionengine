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
package com.b3dgs.lionengine.showcase.bog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TiledLayers;
import com.b3dgs.lionengine.tilemap.TiledObject;

/**
 * A map of the marsh (ADR-0272, "Map and layers"): four tile layers of {@value #SIZE} by {@value #SIZE} cells, each
 * over its own tileset, the starts of the two sides and the mines.
 *
 * <p>
 * The layers are {@value #GROUND} (always full), {@value #WATER} (animated, solid), {@value #MOUNTAINS} and
 * {@value #FOREST} (one tree a cell, solid); a cell holds at most one of the last three. Each layer has its tileset
 * ({@code levels/<layer>.tsj} and its image, ADR-0291, ADR-0296), its tiles numbered from {@code 0}: the ground and
 * its variants, then the stumps and the rubble; the {@value #SHAPES} shapes of the water, then their three other
 * frames, each {@value #FRAME_SLOTS} tiles after the one before; the {@value #SHAPES} shapes of the crags; the
 * {@value #SHAPES} shapes of the forest. Each shape is the tile its rules give for the 8 neighbours of the cell. A
 * map drawn in Tiled and a map made by {@link RandomMap} are both a level; the maps belong to the assets, which close
 * them.
 * </p>
 *
 * <p>
 * The object layer of a drawn map gives a {@value #TYPE_START} object for each side (property {@value #SIDE}, the
 * bottom-left cell of its town hall) and a {@value #TYPE_MINE} object for each mine (property {@value #GOLD}, the
 * bottom-left cell of its footprint).
 * </p>
 *
 * @since 11.0.0
 */
public final class Level
{
    /** Width and height of a map, in cells. */
    public static final int SIZE = 64;
    /** Name of the layer of the ground. */
    static final String GROUND = "ground";
    /** Name of the layer of the water. */
    static final String WATER = "water";
    /** Name of the layer of the crags. */
    static final String MOUNTAINS = "mountains";
    /** Name of the layer of the forest. */
    static final String FOREST = "forest";
    /** The names of the layers, in the order they are drawn. */
    public static final List<String> NAMES = List.of(GROUND, WATER, MOUNTAINS, FOREST);
    /** Index of the layer of the ground. */
    public static final int GROUND_LAYER = 0;
    /** Index of the layer of the water. */
    public static final int WATER_LAYER = 1;
    /** Index of the layer of the crags. */
    public static final int MOUNTAINS_LAYER = 2;
    /** Index of the layer of the forest. */
    public static final int FOREST_LAYER = 3;
    /** First tile of the grass, in 4 variants. */
    static final int GRASS = 0;
    /** First tile of the mud, in 4 variants. */
    static final int MUD = 4;
    /** First tile of the moss, in 2 variants. */
    static final int MOSS = 10;
    /** Number of shapes of a layer that is auto-tiled. */
    public static final int SHAPES = 47;
    /** Tiles between two frames of the water in its tileset: one per shape. */
    static final int FRAME_SLOTS = SHAPES;
    /** Type of the object of a start. */
    static final String TYPE_START = "start";
    /** Type of the object of a mine. */
    static final String TYPE_MINE = "mine";
    /** Property of a start: its side. */
    static final String SIDE = "side";
    /** Property of a mine: its gold. */
    static final String GOLD = "gold";
    /** Number of starts. */
    private static final int START_COUNT = 2;
    /** Value of a missing number property. */
    private static final String NONE = "0";

    /**
     * Reads a map drawn in Tiled.
     *
     * @param layers The layers and the objects of the map.
     * @return The level.
     * @throws IllegalArgumentException If a layer is missing, a map is not {@value #SIZE} by {@value #SIZE} cells or
     *             the map has not one start for each side.
     */
    static Level of(TiledLayers layers)
    {
        final List<TileMap> maps = new ArrayList<>();
        for (final String name : NAMES)
        {
            maps.add(layers.getMap(name));
        }
        final int[] starts = new int[START_COUNT * 2];
        int found = 0;
        for (final TiledObject start : layers.getObjects(TYPE_START))
        {
            final int side = Integer.parseInt(start.getProperty(SIDE, NONE));
            if (side < 1 || side > START_COUNT)
            {
                throw new IllegalArgumentException("Start of no side: " + side);
            }
            starts[(side - 1) * 2] = (int) Math.floor(start.getCenterX());
            starts[(side - 1) * 2 + 1] = (int) Math.floor(start.getCenterY());
            found |= side;
        }
        if (found != START_COUNT + 1)
        {
            throw new IllegalArgumentException("Not one start a side");
        }
        final List<MineSpot> mines = new ArrayList<>();
        for (final TiledObject mine : layers.getObjects(TYPE_MINE))
        {
            mines.add(new MineSpot((int) Math.floor(mine.getCenterX()),
                                   (int) Math.floor(mine.getCenterY()),
                                   Integer.parseInt(mine.getProperty(GOLD, NONE))));
        }
        return new Level(maps, starts, mines);
    }

    /** The layers, in the order of {@link #NAMES}. */
    private final List<TileMap> maps;
    /** The bottom-left cells of the town halls: {@code x, y} of side 1, then of side 2. */
    private final int[] starts;
    /** The mines. */
    private final List<MineSpot> mines;

    /**
     * Creates a level.
     *
     * @param maps The four layers, in the order of {@link #NAMES}, each {@value #SIZE} by {@value #SIZE} cells.
     * @param starts The bottom-left cells of the town halls, {@code x, y} of side 1, then of side 2; copied.
     * @param mines The mines; copied.
     * @throws IllegalArgumentException If a map has another size.
     */
    Level(List<TileMap> maps, int[] starts, List<MineSpot> mines)
    {
        for (final TileMap map : maps)
        {
            if (map.getWidth() != SIZE || map.getHeight() != SIZE)
            {
                throw new IllegalArgumentException("Map not of " + SIZE + " cells: " + map.getWidth());
            }
        }
        this.maps = List.copyOf(maps);
        this.starts = starts.clone();
        this.mines = Collections.unmodifiableList(new ArrayList<>(mines));
    }

    /**
     * Copies the map into other layers of the same tilesets, so that a match changes the copy (a tree felled, a stump)
     * and never the map loaded with the assets.
     *
     * @param layers The four layers to write, of the size of the map.
     * @return The copy, over those layers.
     */
    Level copyTo(List<TileMap> layers)
    {
        for (int layer = 0; layer < maps.size(); layer++)
        {
            copy(maps.get(layer), layers.get(layer));
        }
        return new Level(layers, starts, mines);
    }

    /**
     * Copies a layer.
     *
     * @param from The layer read.
     * @param to The layer written.
     */
    private static void copy(TileMap from, TileMap to)
    {
        for (int y = 0; y < SIZE; y++)
        {
            for (int x = 0; x < SIZE; x++)
            {
                copy(from, to, x, y);
            }
        }
    }

    /**
     * Copies a cell of a layer.
     *
     * @param from The layer read.
     * @param to The layer written.
     * @param x The column.
     * @param y The row.
     */
    private static void copy(TileMap from, TileMap to, int x, int y)
    {
        if (from.isEmpty(x, y))
        {
            if (!to.isEmpty(x, y))
            {
                to.clear(x, y);
            }
        }
        else
        {
            to.set(x, y, from.get(x, y), from.getOrientation(x, y));
        }
    }

    /**
     * Gives each layer the shapes of its rules (REQ-MAP-016, REQ-MAP-018, ADR-0275, ADR-0318): the tile of each filled
     * cell of the water, the mountains and the forest from its 8 neighbours, and of each cell of dirt of the ground
     * (mud, a puddle or peat, ADR-0314) from its neighbours of dirt, by the terrains of the rules of the ground, the
     * grass of the others growing over its edge and the other ground left as it is; a map drawn by the asset script,
     * from the same rules, does not change.
     */
    void autoTile()
    {
        for (int layer = GROUND_LAYER; layer <= FOREST_LAYER; layer++)
        {
            maps.get(layer).autoTile();
        }
    }

    /**
     * Advances the animated tiles, the water, in game time.
     *
     * @param seconds The step, in seconds.
     */
    public void update(double seconds)
    {
        maps.get(WATER_LAYER).update(seconds);
    }

    /**
     * Tells whether a cell holds water, a crag or a tree.
     *
     * @param x The column, inside the map.
     * @param y The row, inside the map.
     * @return {@code true} if one of the three layers fills it.
     */
    boolean isFilled(int x, int y)
    {
        boolean filled = false;
        for (int layer = WATER_LAYER; layer <= FOREST_LAYER; layer++)
        {
            filled = filled || !maps.get(layer).isEmpty(x, y);
        }
        return filled;
    }

    /**
     * Returns a layer.
     *
     * @param layer The index of the layer, from {@link #GROUND_LAYER} to {@link #FOREST_LAYER}.
     * @return The tile map of the layer.
     */
    public TileMap getMap(int layer)
    {
        return maps.get(layer);
    }

    /**
     * Returns the column of the bottom-left cell of the town hall of a side.
     *
     * @param side The side, {@code 1} or {@code 2}.
     * @return The column.
     */
    public int getStartX(int side)
    {
        return starts[(side - 1) * 2];
    }

    /**
     * Returns the row of the bottom-left cell of the town hall of a side.
     *
     * @param side The side, {@code 1} or {@code 2}.
     * @return The row.
     */
    public int getStartY(int side)
    {
        return starts[(side - 1) * 2 + 1];
    }

    /**
     * Returns the mines.
     *
     * @return The mines, unmodifiable.
     */
    public List<MineSpot> getMines()
    {
        return mines;
    }
}
