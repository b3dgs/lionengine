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
 * In a development build the in-game editor changes the level while it is played ({@link LiveLevel}): the game then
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
    /** Folder of the definition files of the rigid bodies. */
    private static final String FOLDER = "levels/";
    /** Extension of a definition file. */
    private static final String EXTENSION = ".json";
    /** Largest definition file, in bytes. */
    private static final int DEFINITION_LIMIT = 65_536;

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

    /** The level as read, the one the game follows ({@link #follow(com.b3dgs.lionengine.level.Level)}). */
    private com.b3dgs.lionengine.level.Level model;
    /** The resources of the definition files of the bodies. */
    private final Resources resources;
    /** The objects of the level, in its order. */
    private List<LevelObject> objects = new ArrayList<>();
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
    private boolean[] coins;
    /** The heart blocks, by cell. */
    private boolean[] hearts;
    /** The monsters. */
    private List<Spawn> spawns = new ArrayList<>();
    /** The props: moving planks, lifts and crates. */
    private List<Placement> placements = new ArrayList<>();
    /** The rigid bodies. */
    private List<BodyPlacement> bodies = new ArrayList<>();
    /** The loops, in the order of the map. */
    private List<Loop> placedLoops = new ArrayList<>();
    /** The loops, unmodifiable, read by each frame without allocation. */
    private List<Loop> loops = Collections.unmodifiableList(placedLoops);
    /** The definition files of the rigid bodies, by name. */
    private Map<String, JsonValue> definitions = new HashMap<>();
    /** The start of the fox. */
    private Area start;
    /** The den. */
    private Area den;

    /**
     * Reads a level, the definition files of its rigid bodies read from the packaged files of the game.
     *
     * @param level The level as read, its objects and shapes.
     * @param map The map of its tile layer.
     * @throws IllegalArgumentException If the start or the den is missing or given twice, or a monster kind unknown.
     */
    Level(com.b3dgs.lionengine.level.Level level, TileMap map)
    {
        this(level, map, Assets.createResources());
    }

    /**
     * Reads a level and the definition files of its rigid bodies.
     *
     * @param level The level as read, its objects and shapes.
     * @param map The map of its tile layer.
     * @param resources The resources holding the definition files.
     * @throws IllegalArgumentException If the start or the den is missing or given twice, a monster kind unknown, a
     *             shape of the game neither a point nor a rectangle, or a body not of a file {@code levels/*.json}.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a definition file of a body is missing.
     * @throws com.b3dgs.lionengine.DefinitionException If a definition file of a body is not valid JSON.
     */
    Level(com.b3dgs.lionengine.level.Level level, TileMap map, Resources resources)
    {
        model = level;
        this.resources = resources;
        this.map = map;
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
        final Map<String, List<Area>> areas = new HashMap<>();
        for (final LevelLayer layer : level.layers())
        {
            if (layer instanceof final ObjectLayer objectLayer)
            {
                objects.addAll(objectLayer.objects());
                for (final LevelShape shape : objectLayer.shapes())
                {
                    areas.computeIfAbsent(shape.name(), name -> new ArrayList<>()).add(Area.of(shape));
                }
            }
        }
        start = single(areas(areas, TYPE_START), TYPE_START);
        den = single(areas(areas, TYPE_DEN), TYPE_DEN);
        for (final LevelObject object : objects)
        {
            readObject(object, resources);
        }
        for (final PropKind kind : PropKind.values())
        {
            for (final Area prop : areas(areas, kind.getType()))
            {
                placements.add(new Placement(kind, prop.x(), prop.y(), prop.width(), prop.height()));
            }
        }
        for (final Area loop : areas(areas, TYPE_LOOP))
        {
            placedLoops.add(new Loop(loop.getCenterX(), loop.y(), loop.width() / 2.0));
        }
        mark(areas(areas, TYPE_COIN), coins);
        mark(areas(areas, TYPE_HEART), hearts);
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
        return areas.getOrDefault(name, Collections.emptyList());
    }

    /**
     * Reads an object of the level: a monster, or a rigid body with its definition file, read once.
     *
     * @param object The object.
     * @param resources The resources holding the definition files.
     * @throws IllegalArgumentException If the kind of a monster is unknown, or a body not of a file
     *             {@code levels/*.json}.
     */
    private void readObject(LevelObject object, Resources resources)
    {
        final ResourceKey file = object.file();
        if (file == null)
        {
            if (LevelKinds.MONSTER.equals(object.id()))
            {
                final JsonValue kind = object.values().get(LevelKinds.KIND);
                spawns.add(new Spawn(Kind.of(kind == null ? "" : kind.asString()), object.x(), object.y()));
            }
        }
        else
        {
            final String name = getDefinitionName(file);
            bodies.add(new BodyPlacement(name, object.x(), object.y()));
            definitions.computeIfAbsent(name, definition -> readDefinition(resources, file));
        }
    }

    /**
     * Returns the name of the definition file of a rigid body.
     *
     * @param file The key of the file.
     * @return Its name, {@code <name>} for {@code levels/<name>.json}.
     * @throws IllegalArgumentException If the file is not {@code levels/<name>.json}.
     */
    private static String getDefinitionName(ResourceKey file)
    {
        final String path = file.path();
        final boolean named = path.length() > FOLDER.length() + EXTENSION.length();
        if (!named || !path.startsWith(FOLDER) || !path.endsWith(EXTENSION))
        {
            throw new IllegalArgumentException("Not a body definition of the level: " + path);
        }
        return path.substring(FOLDER.length(), path.length() - EXTENSION.length());
    }

    /**
     * Returns the only object of a list.
     *
     * @param objects The objects.
     * @param name The type, for the error.
     * @return The object.
     * @throws IllegalArgumentException If there is not exactly one object.
     */
    private static Area single(List<Area> objects, String name)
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
     * @param key The key of the file.
     * @return The root value of the file.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the file cannot be read.
     * @throws com.b3dgs.lionengine.DefinitionException If the file is not valid JSON.
     */
    private static JsonValue readDefinition(Resources resources, ResourceKey key)
    {
        return new JsonReader().read(resources.readBytes(key, DEFINITION_LIMIT), key.path());
    }

    /**
     * Marks the cells of objects.
     *
     * @param objects The objects, one cell each.
     * @param grid The grid to mark.
     */
    private void mark(List<Area> objects, boolean[] grid)
    {
        for (final Area object : objects)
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
     * Follows a level the in-game editor changed ({@link LiveLevel}, level-format.md decision 26): the objects, shapes
     * and cells of the new level become the level of the game, so that the next life is built from them. The map is
     * not touched: the editor set its changed cells itself, and {@link #restore()} puts it back to these cells. Nothing
     * changes if the new level is refused.
     *
     * @param level The new level, of the size of this one, its tile layer {@value #TILES} of this one's tileset.
     * @throws IllegalArgumentException If the size differs, the tile layer is missing, the start or the den is missing
     *             or given twice, a monster kind unknown, a shape of the game neither a point nor a rectangle, or a
     *             body not of a file {@code levels/*.json}.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a definition file of a body is missing.
     * @throws com.b3dgs.lionengine.DefinitionException If a definition file of a body is not valid JSON.
     */
    void follow(com.b3dgs.lionengine.level.Level level)
    {
        final TileLayer layer = findTiles(level);
        if (layer == null || level.width() != width || level.height() != height)
        {
            throw new IllegalArgumentException("Not the layer and the size of the level: " + level.width() + " x "
                                               + level.height());
        }
        final Level next = new Level(level, map, resources);
        model = level;
        objects = next.objects;
        coins = next.coins;
        hearts = next.hearts;
        spawns = next.spawns;
        placements = next.placements;
        bodies = next.bodies;
        placedLoops = next.placedLoops;
        loops = next.loops;
        definitions = next.definitions;
        start = next.start;
        den = next.den;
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
        return model;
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
     * Returns the objects of the level, which {@link #build(World, TraitFactoryRegistry, Registry)} creates.
     *
     * @return The monsters and the rigid bodies, in the order of the level, the order of the IDs of a build;
     *         unmodifiable.
     */
    List<LevelObject> getObjects()
    {
        return Collections.unmodifiableList(objects);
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
        return build(model, world, traits, kinds);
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
        return start;
    }

    /**
     * Returns the den.
     *
     * @return The rectangle, in tiles.
     */
    Area getDen()
    {
        return den;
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
