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
package com.b3dgs.lionengine.showcase.hollow;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.pathfinding.PathGrid;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TiledLayers;
import com.b3dgs.lionengine.tilemap.TiledMapLoader;
import com.b3dgs.lionengine.tilemap.TiledObject;

/**
 * The hollow: a Tiled map of three tile layers over one tileset, read with
 * {@link TiledMapLoader#loadLayers(SheetGroup, ResourceKey)} (REQ-MAP-011, ADR-0182), and its objects.
 *
 * <p>
 * The layer {@value #GROUND_LAYER} is the ground, drawn first; {@value #THINGS_LAYER} is what stands on it, and its
 * solid tiles stop the walkers (it is the shape query of the collision and the grid of the paths);
 * {@value #TOPS_LAYER} is what rises above the walkers, tree tops, wall tops and peaks, drawn over them. The object
 * layer gives the {@code start} of the soldier, each first {@code monster} and each {@code lair} monsters come out of
 * later, the last two with their {@code kind}. Positions are in tiles from the bottom-left corner of the map, a tile
 * being one meter.
 * </p>
 */
final class Level implements PathGrid
{
    /** The level of the game. */
    static final ResourceKey MAP = new ResourceKey("levels/hollow.tmj");
    /** Name of the layer of the ground. */
    static final String GROUND_LAYER = "ground";
    /** Name of the layer of what stands on the ground. */
    static final String THINGS_LAYER = "things";
    /** Name of the layer of what rises above the walkers. */
    static final String TOPS_LAYER = "tops";

    /** Type of the start. */
    private static final String TYPE_START = "start";
    /** Type of a monster. */
    private static final String TYPE_MONSTER = "monster";
    /** Type of a lair. */
    private static final String TYPE_LAIR = "lair";
    /** Property of the kind of a monster or a lair. */
    private static final String KIND = "kind";

    /**
     * Loads the level.
     *
     * @param resources The resources of the game.
     * @param group The sheet group its tileset joins.
     * @return The level.
     */
    static Level load(Resources resources, SheetGroup group)
    {
        return new Level(new TiledMapLoader(resources).loadLayers(group, MAP));
    }

    /**
     * Lists the places of a type.
     *
     * @param objects The objects of the type.
     * @return The places, with their kind.
     */
    private static List<Place> places(List<TiledObject> objects)
    {
        final List<Place> places = new ArrayList<>();
        for (final TiledObject object : objects)
        {
            places.add(new Place(Kind.of(object.getProperty(KIND, "")), object.getCenterX(), object.getCenterY()));
        }
        return Collections.unmodifiableList(places);
    }

    /** The layers. */
    private final TiledLayers layers;
    /** The ground. */
    private final TileMap ground;
    /** What stands on the ground. */
    private final TileMap things;
    /** What rises above the walkers. */
    private final TileMap tops;
    /** Width, in tiles. */
    private final int width;
    /** Height, in tiles. */
    private final int height;
    /** The cells a walker can enter, row by row from the bottom. */
    private final boolean[] passable;
    /** The start of the soldier. */
    private final TiledObject start;
    /** The first monsters. */
    private final List<Place> monsters;
    /** The lairs. */
    private final List<Place> lairs;

    /**
     * Reads the layers.
     *
     * @param layers The layers and the objects of the map.
     * @throws IllegalArgumentException If a layer is missing, the map has not one start, or a kind is unknown.
     */
    Level(TiledLayers layers)
    {
        this.layers = layers;
        ground = layers.getMap(GROUND_LAYER);
        things = layers.getMap(THINGS_LAYER);
        tops = layers.getMap(TOPS_LAYER);
        width = things.getWidth();
        height = things.getHeight();
        passable = new boolean[width * height];
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                passable[y * width + x] = things.isEmpty(x, y)
                                          || things.getTileset().getCollision(things.get(x, y)) != TileCollision.SOLID;
            }
        }
        final List<TiledObject> starts = layers.getObjects(TYPE_START);
        if (starts.size() != 1)
        {
            throw new IllegalArgumentException("Not one start: " + starts.size());
        }
        start = starts.get(0);
        monsters = places(layers.getObjects(TYPE_MONSTER));
        lairs = places(layers.getObjects(TYPE_LAIR));
    }

    /**
     * Closes the maps of the layers.
     */
    void close()
    {
        layers.close();
    }

    @Override
    public int getWidth()
    {
        return width;
    }

    @Override
    public int getHeight()
    {
        return height;
    }

    @Override
    public boolean isPassable(int x, int y)
    {
        return passable[y * width + x];
    }

    /**
     * Tells whether a walker can stand in a cell.
     *
     * @param x The column.
     * @param y The row, from the bottom.
     * @return {@code true} if the cell is inside the map and nothing solid stands in it.
     */
    boolean isFree(int x, int y)
    {
        final boolean inside = x >= 0 && x < width && y >= 0 && y < height;
        return inside && passable[y * width + x];
    }

    /**
     * Returns the ground.
     *
     * @return The map of the layer {@value #GROUND_LAYER}.
     */
    TileMap getGround()
    {
        return ground;
    }

    /**
     * Returns what stands on the ground.
     *
     * @return The map of the layer {@value #THINGS_LAYER}, whose solid tiles stop the walkers.
     */
    TileMap getThings()
    {
        return things;
    }

    /**
     * Returns what rises above the walkers.
     *
     * @return The map of the layer {@value #TOPS_LAYER}.
     */
    TileMap getTops()
    {
        return tops;
    }

    /**
     * Returns the horizontal coordinate of the start.
     *
     * @return The coordinate, in meters.
     */
    double getStartX()
    {
        return start.getCenterX();
    }

    /**
     * Returns the vertical coordinate of the start.
     *
     * @return The coordinate, in meters.
     */
    double getStartY()
    {
        return start.getCenterY();
    }

    /**
     * Returns the first monsters.
     *
     * @return Their places and kinds, not to be changed.
     */
    List<Place> getMonsters()
    {
        return monsters;
    }

    /**
     * Returns the lairs.
     *
     * @return Their places and the kinds that come out of them, not to be changed.
     */
    List<Place> getLairs()
    {
        return lairs;
    }

    /**
     * A place of the level with a kind of monster.
     *
     * @param kind The kind.
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    record Place(Kind kind, double x, double y)
    {
        // Value type of the level.
    }
}
