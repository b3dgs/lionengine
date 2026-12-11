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
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TiledLevel;
import com.b3dgs.lionengine.tilemap.TiledMapLoader;
import com.b3dgs.lionengine.tilemap.TiledObject;

/**
 * The level as designed in Tiled: the tile map of {@code levels/meadow.tmj} with its tileset {@code meadow.tsj} (the
 * collision of each tile: ground, stone and blocks {@code solid}, planks {@code one-way}, the slopes of the hills
 * {@code slope} with their heights, the earth under their low ends {@code solid}, decorations empty), and the objects
 * of its object layer (ADR-0136, ADR-0268, ADR-0298).
 *
 * <p>
 * Objects, by type: {@code start} (a point, where the fox stands), {@code den} (the rectangle of the goal),
 * {@code monster} (a point on the ground or in the air, its property {@code kind} the name of a {@link Kind}),
 * {@code coin} (the cell of a coin), {@code heart} (the cell of a bonus block holding a heart instead of a coin), and
 * the props (ADR-0210): {@code plank} (the rectangle a moving plank crosses, left and right), {@code lift} (the
 * rectangle a lift crosses, up and down, as wide as the lift) and {@code crate} (the cell a crate stands on);
 * {@code body} (a point, the center of a rigid body, REQ-DYN-005, ADR-0266), its property {@code definition} naming
 * its object definition file {@code levels/<definition>.json} ({@code lionengine.object}, the parameters of
 * {@code lionengine:rigid-body}), read once with the level; {@code loop} (the square of a loop standing on the
 * ground, as wide as it, ADR-0312), which the fox runs round when fast enough. The map is changed during a life by the
 * blocks hit; {@link #restore()} puts the cells back as designed for the next life, each with its orientation (the
 * descent of a hill is its rise mirrored, REQ-MAP-012). One tile is one meter; outside the map nothing is solid, so
 * the fox falls into the pits under the bottom row.
 * </p>
 */
final class Level
{
    /** The level of the game. */
    static final ResourceKey MEADOW = new ResourceKey("levels/meadow.tmj");
    /** Its tileset. */
    static final ResourceKey TILESET = new ResourceKey("levels/meadow.tsj");

    /** Type of the start. */
    private static final String TYPE_START = "start";
    /** Type of the den. */
    private static final String TYPE_DEN = "den";
    /** Type of a monster. */
    private static final String TYPE_MONSTER = "monster";
    /** Type of a coin. */
    private static final String TYPE_COIN = "coin";
    /** Type of a heart block. */
    private static final String TYPE_HEART = "heart";
    /** Type of a rigid body. */
    private static final String TYPE_BODY = "body";
    /** Type of a loop. */
    private static final String TYPE_LOOP = "loop";
    /** Property of the kind of a monster. */
    private static final String KIND = "kind";
    /** Property of the definition file of a rigid body. */
    private static final String DEFINITION = "definition";
    /** Folder of the definition files of the rigid bodies. */
    private static final String FOLDER = "levels/";
    /** Extension of a definition file. */
    private static final String EXTENSION = ".json";
    /** Largest definition file, in bytes. */
    private static final int DEFINITION_LIMIT = 65_536;

    /**
     * Loads the level of the game.
     *
     * @param resources The resources of the game.
     * @param group The sheet group receiving the tileset.
     * @return The level.
     */
    static Level load(Resources resources, SheetGroup group)
    {
        return new Level(new TiledMapLoader(resources).loadLevel(group, MEADOW), resources);
    }

    /** The map. */
    private final TileMap map;
    /** Width, in tiles. */
    private final int width;
    /** Height, in tiles. */
    private final int height;
    /** The cells as designed, row by row from the bottom. */
    private final int[] cells;
    /** The orientations of the cells as designed, row by row from the bottom. */
    private final int[] orientations;
    /** The coins, by cell. */
    private final boolean[] coins;
    /** The heart blocks, by cell. */
    private final boolean[] hearts;
    /** The monsters. */
    private final List<Spawn> spawns = new ArrayList<>();
    /** The props: moving planks, lifts and crates. */
    private final List<Placement> placements = new ArrayList<>();
    /** The rigid bodies. */
    private final List<BodyPlacement> bodies = new ArrayList<>();
    /** The loops, in the order of the map. */
    private final List<Loop> placedLoops = new ArrayList<>();
    /** The loops, unmodifiable, read by each frame without allocation. */
    private final List<Loop> loops = Collections.unmodifiableList(placedLoops);
    /** The definition files of the rigid bodies, by name. */
    private final Map<String, JsonValue> definitions = new HashMap<>();
    /** The start of the fox. */
    private final TiledObject start;
    /** The den. */
    private final TiledObject den;

    /**
     * Reads a level, the definition files of its rigid bodies read from the packaged files of the game.
     *
     * @param level The Tiled map and its objects.
     * @throws IllegalArgumentException If the start or the den is missing or given twice, or a monster kind unknown.
     */
    Level(TiledLevel level)
    {
        this(level, Assets.createResources());
    }

    /**
     * Reads a level and the definition files of its rigid bodies.
     *
     * @param level The Tiled map and its objects.
     * @param resources The resources holding the definition files.
     * @throws IllegalArgumentException If the start or the den is missing or given twice, or a monster kind unknown.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a definition file of a body is missing.
     * @throws com.b3dgs.lionengine.DefinitionException If a definition file of a body is not valid JSON.
     */
    Level(TiledLevel level, Resources resources)
    {
        map = level.map();
        width = map.getWidth();
        height = map.getHeight();
        cells = new int[width * height];
        orientations = new int[cells.length];
        coins = new boolean[cells.length];
        hearts = new boolean[cells.length];
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                cells[y * width + x] = map.get(x, y);
                orientations[y * width + x] = map.getOrientation(x, y);
            }
        }
        start = single(level.getObjects(TYPE_START), TYPE_START);
        den = single(level.getObjects(TYPE_DEN), TYPE_DEN);
        for (final TiledObject monster : level.getObjects(TYPE_MONSTER))
        {
            spawns.add(new Spawn(Kind.of(monster.getProperty(KIND, "")), monster.x(), monster.y()));
        }
        for (final PropKind kind : PropKind.values())
        {
            for (final TiledObject prop : level.getObjects(kind.getType()))
            {
                placements.add(new Placement(kind, prop.x(), prop.y(), prop.width(), prop.height()));
            }
        }
        for (final TiledObject body : level.getObjects(TYPE_BODY))
        {
            final String name = body.getProperty(DEFINITION, "");
            bodies.add(new BodyPlacement(name, body.x(), body.y()));
            definitions.computeIfAbsent(name, definition -> readDefinition(resources, definition));
        }
        for (final TiledObject loop : level.getObjects(TYPE_LOOP))
        {
            placedLoops.add(new Loop(loop.getCenterX(), loop.y(), loop.width() / 2.0));
        }
        mark(level.getObjects(TYPE_COIN), coins);
        mark(level.getObjects(TYPE_HEART), hearts);
    }

    /**
     * Returns the only object of a list.
     *
     * @param objects The objects.
     * @param name The type, for the error.
     * @return The object.
     * @throws IllegalArgumentException If there is not exactly one object.
     */
    private static TiledObject single(List<TiledObject> objects, String name)
    {
        if (objects.size() != 1)
        {
            throw new IllegalArgumentException("Not one " + name + ": " + objects.size());
        }
        return objects.get(0);
    }

    /**
     * Reads a definition file of rigid bodies.
     *
     * @param resources The resources of the game.
     * @param name The name of the definition, the file {@code levels/<name>.json}.
     * @return The root value of the file.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the file cannot be read.
     * @throws com.b3dgs.lionengine.DefinitionException If the file is not valid JSON.
     */
    private static JsonValue readDefinition(Resources resources, String name)
    {
        final ResourceKey key = getDefinitionKey(name);
        return new JsonReader().read(resources.readBytes(key, DEFINITION_LIMIT), key.path());
    }

    /**
     * Returns the key of the definition file of rigid bodies.
     *
     * @param name The name of the definition, as the bodies give it.
     * @return The key of the file, {@code levels/<name>.json}.
     */
    static ResourceKey getDefinitionKey(String name)
    {
        return new ResourceKey(FOLDER + name + EXTENSION);
    }

    /**
     * Marks the cells of objects.
     *
     * @param objects The objects, one cell each.
     * @param grid The grid to mark.
     */
    private void mark(List<TiledObject> objects, boolean[] grid)
    {
        for (final TiledObject object : objects)
        {
            final int x = (int) Math.floor(object.getCenterX());
            final int y = (int) Math.floor(object.getCenterY());
            if (isInside(x, y))
            {
                grid[y * width + x] = true;
            }
        }
    }

    /**
     * Puts the cells of the map back as designed, with their orientations.
     */
    void restore()
    {
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                final int tile = cells[y * width + x];
                if (tile == TileMap.EMPTY)
                {
                    map.clear(x, y);
                }
                else
                {
                    map.set(x, y, tile, orientations[y * width + x]);
                }
            }
        }
    }

    /**
     * Returns the map.
     *
     * @return The tile map, changed during a life.
     */
    TileMap getMap()
    {
        return map;
    }

    /**
     * Returns the width.
     *
     * @return The width, in tiles.
     */
    int getWidth()
    {
        return width;
    }

    /**
     * Returns the height.
     *
     * @return The height, in tiles.
     */
    int getHeight()
    {
        return height;
    }

    /**
     * Returns the tile of a cell as designed.
     *
     * @param x The column, any value.
     * @param y The row from the bottom, any value.
     * @return The tile, {@link TileMap#EMPTY} outside the level.
     */
    int getTile(int x, int y)
    {
        return isInside(x, y) ? cells[y * width + x] : TileMap.EMPTY;
    }

    /**
     * Tells whether a cell is solid as designed.
     *
     * @param x The column, any value.
     * @param y The row from the bottom, any value.
     * @return {@code true} if its tile is {@code solid}; {@code false} outside the level.
     */
    boolean isSolid(int x, int y)
    {
        return getCollision(x, y) == TileCollision.SOLID;
    }

    /**
     * Tells whether a cell holds a walker as designed: solid, a plank, or the slope of a hill.
     *
     * @param x The column, any value.
     * @param y The row from the bottom, any value.
     * @return {@code true} if its tile is {@code solid}, {@code one-way} or {@code slope}.
     */
    boolean isGround(int x, int y)
    {
        return getCollision(x, y) != TileCollision.EMPTY;
    }

    /**
     * Tells whether a cell is the slope of a hill as designed.
     *
     * @param x The column, any value.
     * @param y The row from the bottom, any value.
     * @return {@code true} if its tile is {@code slope}; {@code false} outside the level.
     */
    boolean isSlope(int x, int y)
    {
        return getCollision(x, y) == TileCollision.SLOPE;
    }

    /**
     * Returns the collision of a cell as designed.
     *
     * @param x The column, any value.
     * @param y The row from the bottom, any value.
     * @return The collision, {@link TileCollision#EMPTY} outside the level or for an empty cell.
     */
    private TileCollision getCollision(int x, int y)
    {
        final int tile = getTile(x, y);
        return tile == TileMap.EMPTY ? TileCollision.EMPTY : map.getTileset().getCollision(tile);
    }

    /**
     * Tells whether a cell holds a coin as designed.
     *
     * @param x The column, inside the level.
     * @param y The row, inside the level.
     * @return {@code true} for a coin.
     */
    boolean hasCoin(int x, int y)
    {
        return coins[y * width + x];
    }

    /**
     * Tells whether a bonus block holds a heart.
     *
     * @param x The column, any value.
     * @param y The row, any value.
     * @return {@code true} for a heart, {@code false} for a coin or outside the level.
     */
    boolean isHeart(int x, int y)
    {
        return isInside(x, y) && hearts[y * width + x];
    }

    /**
     * Tells whether a cell is inside the level.
     *
     * @param x The column, any value.
     * @param y The row, any value.
     * @return {@code true} if inside.
     */
    private boolean isInside(int x, int y)
    {
        return x >= 0 && x < width && y >= 0 && y < height;
    }

    /**
     * Returns the monsters.
     *
     * @return The spawns, in the order of the map; unmodifiable.
     */
    List<Spawn> getSpawns()
    {
        return Collections.unmodifiableList(spawns);
    }

    /**
     * Returns the places of the props.
     *
     * @return The moving planks, the lifts and the crates, in the order of the map; unmodifiable.
     */
    List<Placement> getPlacements()
    {
        return Collections.unmodifiableList(placements);
    }

    /**
     * Returns the places of the rigid bodies.
     *
     * @return The bodies, in the order of the map; unmodifiable.
     */
    List<BodyPlacement> getBodies()
    {
        return Collections.unmodifiableList(bodies);
    }

    /**
     * Returns the loops.
     *
     * @return The loops, in the order of the map; unmodifiable, the same list at each call.
     */
    List<Loop> getLoops()
    {
        return loops;
    }

    /**
     * Returns the definition file of rigid bodies.
     *
     * @param name The name of the definition, as the bodies give it.
     * @return The root value of the file, read once.
     * @throws IllegalArgumentException If no body of the level names it.
     */
    JsonValue getDefinition(String name)
    {
        final JsonValue root = definitions.get(name);
        if (root == null)
        {
            throw new IllegalArgumentException("No body definition: " + name);
        }
        return root;
    }

    /**
     * Returns the start of the fox.
     *
     * @return The point, in tiles.
     */
    TiledObject getStart()
    {
        return start;
    }

    /**
     * Returns the den.
     *
     * @return The rectangle, in tiles.
     */
    TiledObject getDen()
    {
        return den;
    }

    /**
     * A monster of the level.
     *
     * @param kind The kind.
     * @param x The horizontal center, in meters.
     * @param y The bottom, in meters.
     */
    record Spawn(Kind kind, double x, double y)
    {
        // Value type of the level.
    }

    /**
     * A prop placed in the level: the rectangle of its course, or the cell of a crate.
     *
     * @param kind The kind.
     * @param x The left side, in meters.
     * @param y The bottom, in meters.
     * @param width The width, in meters.
     * @param height The height, in meters.
     */
    record Placement(PropKind kind, double x, double y, double width, double height)
    {
        // Value type of the level.
    }

    /**
     * A rigid body placed in the level.
     *
     * @param definition The name of its definition file, {@code levels/<definition>.json}.
     * @param x The horizontal coordinate of its center, in meters.
     * @param y The vertical coordinate of its center, in meters.
     */
    record BodyPlacement(String definition, double x, double y)
    {
        // Value type of the level.
    }

    /**
     * A loop of the level: a circle standing on the ground, which the fox enters at its bottom running right, goes
     * round upside down and leaves where it entered (ADR-0312).
     *
     * @param x The horizontal coordinate of its bottom, the start and the end of its track, in meters.
     * @param y The vertical coordinate of its bottom, the top of the ground under it, in meters.
     * @param radius The radius of the circle of its track, in meters.
     */
    record Loop(double x, double y, double radius)
    {
        // Value type of the level.
    }
}
