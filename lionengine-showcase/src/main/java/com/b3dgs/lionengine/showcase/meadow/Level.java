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

import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.composition.LevelObjectKind;
import com.b3dgs.lionengine.composition.LevelObjects;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The level in the level format of the engine (ADR-0333, ADR-0390): the file {@code levels/meadow.json}
 * ({@code lionengine.level}), imported once from its Tiled map by the command {@code import} of the editor with the
 * import table of the editor launcher of the game, its tile layer {@value #TILES} over the tileset file
 * {@code levels/meadow-tiles.json} ({@code lionengine.tileset}: the collision of each tile: ground, stone and blocks
 * {@code solid}, planks {@code one-way}, the slopes of the hills {@code slope} with their heights, the earth under
 * their low ends {@code solid}, decorations empty), and its object layer (ADR-0136, ADR-0268, ADR-0298).
 *
 * <p>
 * The objects of the level, created by the builder of the engine ({@link LevelObjects}, {@link #build(World,
 * TraitFactoryRegistry, Registry)}): the monsters, of the registry id {@value LevelKinds#MONSTER}, their value
 * {@code kind} the name of a {@link Kind} ({@link LevelKinds}), placed at their horizontal center and their bottom; the
 * rigid bodies (REQ-DYN-005, ADR-0266), each naming its object definition file {@code levels/<definition>.json}
 * ({@code lionengine.object}, the parameters of {@code lionengine:rigid-body}), placed at their center. The shapes of
 * the level, by name: {@code start} (a point, where the fox stands), {@code den} (the rectangle of the goal),
 * {@code coin} (the cell of a coin), {@code heart} (the cell of a bonus block holding a heart instead of a coin), and
 * the props (ADR-0210): {@code plank} (the rectangle a moving plank crosses, left and right), {@code lift} (the
 * rectangle a lift crosses, up and down, as wide as the lift) and {@code crate} (the cell a crate stands on);
 * {@code loop} (the square of a loop standing on the ground, as wide as it, ADR-0312), which the fox runs round when
 * fast enough. The map is changed during a life by the blocks hit; {@link #restore()} puts the cells back as designed
 * for the next life, each with its orientation (the descent of a hill is its rise mirrored, REQ-MAP-012). One tile is
 * one meter; outside the map nothing is solid, so the fox falls into the pits under the bottom row.
 * </p>
 *
 * <p>
 * In a development build the in-game editor changes the level while it is played: the game then
 * {@link #follow follows} the level the editor holds, objects, shapes and cells, and takes the level of the file back
 * when the editor closes.
 * </p>
 */
final class Level
{
    /** The level of the game. */
    static final ResourceKey MEADOW = new ResourceKey("levels/meadow.json");
    /** Its tile layer. */
    static final String TILES = "tiles";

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

    /**
     * Loads the level of the game, its values checked by the builder of its objects (level-format.md decision 9).
     *
     * @param resources The resources of the game.
     * @param group The sheet group receiving the tileset.
     * @return The level.
     */
    static Level load(Resources resources, SheetGroup group)
    {
        final com.b3dgs.lionengine.level.Level level = LevelReader.load(resources,
                                                                        MEADOW,
                                                                        null,
                                                                        Physics.check(resources));
        final LevelMaps maps = LevelMaps.create(level, group, resources);
        return new Level(level, maps.getMap(TILES), resources);
    }

    /** The resources of the definition files of the bodies. */
    private final Resources resources;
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
    /** The level the game follows, as it reads it ({@link #follow(com.b3dgs.lionengine.level.Level)}). */
    private Content content;

    /**
     * Reads a level.
     *
     * @param level The level as read, its objects and shapes, the values of its objects checked by its reader
     *            ({@link Physics#check(Resources)}).
     * @param map The map of its tile layer.
     * @param resources The resources holding the definition files of the rigid bodies.
     * @throws IllegalArgumentException If the start or the den is missing or given twice, or a shape of the game
     *             neither a point nor a rectangle.
     */
    Level(com.b3dgs.lionengine.level.Level level, TileMap map, Resources resources)
    {
        this.resources = resources;
        this.map = map;
        width = map.getWidth();
        height = map.getHeight();
        cells = new int[width * height];
        orientations = new int[cells.length];
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                cells[y * width + x] = map.get(x, y);
                orientations[y * width + x] = map.getOrientation(x, y);
            }
        }
        content = new Content(level);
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
     * Follows a level the in-game editor changed (level-format.md decision 26): the objects, shapes and cells
     * of the new level become the level of the game, so that the next life is built from them. The map is not touched:
     * the editor set its changed cells itself, and {@link #restore()} puts it back to these cells. Nothing changes if
     * the new level is refused.
     *
     * @param level The new level, of the size of this one, its tile layer {@value #TILES} of this one's tileset, the
     *            values of its objects checked by its reader ({@link Physics#check(Resources)}).
     * @throws IllegalArgumentException If the size differs, the tile layer is missing, the start or the den is missing
     *             or given twice, or a shape of the game neither a point nor a rectangle.
     */
    void follow(com.b3dgs.lionengine.level.Level level)
    {
        final TileLayer layer = findTiles(level);
        if (layer == null || level.width() != width || level.height() != height)
        {
            throw new IllegalArgumentException("Not the layer and the size of the level: " + level.width() + " x "
                                               + level.height());
        }
        content = new Content(level);
        for (int y = 0; y < height; y++)
        {
            for (int x = 0; x < width; x++)
            {
                cells[y * width + x] = layer.getTile(x, y);
                orientations[y * width + x] = layer.getOrientation(x, y);
            }
        }
    }

    /**
     * Finds the tile layer {@value #TILES} of a level.
     *
     * @param level The level.
     * @return The layer, {@code null} if the level has none.
     */
    private static TileLayer findTiles(com.b3dgs.lionengine.level.Level level)
    {
        TileLayer found = null;
        for (final LevelLayer candidate : level.layers())
        {
            if (candidate instanceof final TileLayer tiles && TILES.equals(tiles.name()))
            {
                found = tiles;
            }
        }
        return found;
    }

    /**
     * Returns the level as the game follows it.
     *
     * @return The level read from the file, or the last one {@link #follow(com.b3dgs.lionengine.level.Level)} took.
     */
    com.b3dgs.lionengine.level.Level getModel()
    {
        return content.model;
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
        return content.coins[y * width + x];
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
        return isInside(x, y) && content.hearts[y * width + x];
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
     * Returns the places of the props.
     *
     * @return The moving planks, the lifts and the crates, in the order of the map; unmodifiable.
     */
    List<Placement> getPlacements()
    {
        return content.placements;
    }

    /**
     * Returns the loops.
     *
     * @return The loops, in the order of the map; unmodifiable, the same list at each call.
     */
    List<Loop> getLoops()
    {
        return content.loops;
    }

    /**
     * Returns the objects of the level, which {@link #build(World, TraitFactoryRegistry, Registry)} creates.
     *
     * @return The monsters and the rigid bodies, in the order of the level, the order of the IDs of a build;
     *         unmodifiable.
     */
    List<LevelObject> getObjects()
    {
        return content.objects;
    }

    /**
     * Creates the objects of the level in a world, with the builder of the engine ({@link LevelObjects}): each rigid
     * body from its definition file, placed at its center, each monster by the kind its values give.
     *
     * @param world The world of a life.
     * @param traits The factories of the traits of the definition files, of that world, with the position.
     * @param kinds The object kinds of the level, creating in that world.
     * @return The IDs of the objects created, alive, in the order of {@link #getObjects()}.
     */
    long[] build(World world, TraitFactoryRegistry traits, Registry<LevelObjectKind> kinds)
    {
        return build(content.model, world, traits, kinds);
    }

    /**
     * Creates the objects of another level in a world, as {@link #build(World, TraitFactoryRegistry, Registry)} does
     * for this one: the level the in-game editor gives, before the game follows it.
     *
     * @param other The level, whose object files this level's resources read.
     * @param world The world of a life.
     * @param traits The factories of the traits of the definition files, of that world, with the position.
     * @param kinds The object kinds of the level, creating in that world.
     * @return The IDs of the objects created, alive, in the order of the objects of {@code other}.
     */
    long[] build(com.b3dgs.lionengine.level.Level other,
                 World world,
                 TraitFactoryRegistry traits,
                 Registry<LevelObjectKind> kinds)
    {
        return new LevelObjects(resources, traits, kinds, world).build(other);
    }

    /**
     * Returns the start of the fox.
     *
     * @return The point, in tiles.
     */
    Area getStart()
    {
        return content.start;
    }

    /**
     * Returns the den.
     *
     * @return The rectangle, in tiles.
     */
    Area getDen()
    {
        return content.den;
    }

    /**
     * A point or a rectangle of the level, a shape of a name the game reads.
     *
     * @param x The left side, or the point, in meters.
     * @param y The bottom, or the point, in meters.
     * @param width The width, in meters, {@code 0} for a point.
     * @param height The height, in meters, {@code 0} for a point.
     */
    record Area(double x, double y, double width, double height)
    {
        /** Index of the width of a rectangle in its coordinates. */
        private static final int INDEX_WIDTH = 2;
        /** Index of the height of a rectangle in its coordinates. */
        private static final int INDEX_HEIGHT = 3;

        /**
         * Reads a shape of the level.
         *
         * @param shape The shape.
         * @return The area of the shape.
         * @throws IllegalArgumentException If the shape is neither a point nor a rectangle.
         */
        static Area of(LevelShape shape)
        {
            final List<Double> coordinates = shape.coordinates();
            final double x = coordinates.get(0).doubleValue();
            final double y = coordinates.get(1).doubleValue();
            return switch (shape.kind())
            {
                case POINT -> new Area(x, y, 0.0, 0.0);
                case RECTANGLE -> new Area(x,
                                           y,
                                           coordinates.get(INDEX_WIDTH).doubleValue(),
                                           coordinates.get(INDEX_HEIGHT).doubleValue());
                default -> throw new IllegalArgumentException("Not a point or a rectangle: " + shape.name());
            };
        }

        /**
         * Returns the horizontal center.
         *
         * @return The center, in meters.
         */
        double getCenterX()
        {
            return x + width / 2.0;
        }

        /**
         * Returns the vertical center.
         *
         * @return The center, in meters.
         */
        double getCenterY()
        {
            return y + height / 2.0;
        }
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

    /**
     * What the game reads of a level: its objects and its shapes, never changed once read.
     */
    private static final class Content
    {
        /** The level as read. */
        private final com.b3dgs.lionengine.level.Level model;
        /** The objects of the level, in its order. */
        private final List<LevelObject> objects;
        /** The coins, by cell. */
        private final boolean[] coins;
        /** The heart blocks, by cell. */
        private final boolean[] hearts;
        /** The props: moving planks, lifts and crates. */
        private final List<Placement> placements;
        /** The loops, in the order of the map. */
        private final List<Loop> loops;
        /** The start of the fox. */
        private final Area start;
        /** The den. */
        private final Area den;

        /**
         * Reads the objects and the shapes of a level.
         *
         * @param level The level.
         * @throws IllegalArgumentException If the start or the den is missing or given twice, or a shape of the game
         *             neither a point nor a rectangle.
         */
        Content(com.b3dgs.lionengine.level.Level level)
        {
            model = level;
            final List<LevelObject> read = new ArrayList<>();
            final Map<String, List<Area>> areas = new HashMap<>();
            for (final LevelLayer layer : level.layers())
            {
                if (layer instanceof final ObjectLayer objectLayer)
                {
                    read.addAll(objectLayer.objects());
                    for (final LevelShape shape : objectLayer.shapes())
                    {
                        areas.computeIfAbsent(shape.name(), name -> new ArrayList<>()).add(Area.of(shape));
                    }
                }
            }
            objects = List.copyOf(read);
            start = single(areas, TYPE_START);
            den = single(areas, TYPE_DEN);
            placements = readProps(areas);
            loops = areas(areas, TYPE_LOOP).stream()
                                           .map(area -> new Loop(area.getCenterX(), area.y(), area.width() / 2.0))
                                           .toList();
            coins = mark(areas(areas, TYPE_COIN));
            hearts = mark(areas(areas, TYPE_HEART));
        }

        /**
         * Returns the shapes of a name.
         *
         * @param areas The shapes, by name.
         * @param name The name.
         * @return The shapes of that name, in the order of the level; empty if none.
         */
        private static List<Area> areas(Map<String, List<Area>> areas, String name)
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
        private static Area single(Map<String, List<Area>> areas, String name)
        {
            final List<Area> named = areas(areas, name);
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
        private static List<Placement> readProps(Map<String, List<Area>> areas)
        {
            final List<Placement> props = new ArrayList<>();
            for (final PropKind kind : PropKind.values())
            {
                for (final Area area : areas(areas, kind.getType()))
                {
                    props.add(new Placement(kind, area.x(), area.y(), area.width(), area.height()));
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
        private boolean[] mark(List<Area> areas)
        {
            final int width = model.width();
            final boolean[] grid = new boolean[width * model.height()];
            for (final Area area : areas)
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
}
