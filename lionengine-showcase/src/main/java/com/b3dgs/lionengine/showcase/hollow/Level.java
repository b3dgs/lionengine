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
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.MapLayers;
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
 * solid tiles stop the walkers (the {@link Field} of each hunt reads them);
 * {@value #TOPS_LAYER} is what rises above the walkers, tree tops, wall tops and peaks, drawn over them. The object
 * layer gives the {@code start} of the soldier, each first {@code monster}, each {@code lair} monsters come out of
 * later and each {@code prop} (a tree, a barrel, a fire, ADR-0188), the last three with their {@code kind}. Positions
 * are in tiles from the bottom-left corner of the map, a tile being one meter.
 * </p>
 *
 * <p>
 * The same class holds the level drawn in Tiled and a level made by {@link Wilds}: both are layers and objects. The
 * cell of a tree is closed to the paths; a barrel closes its cell only while it stands, which the {@link Field} of
 * each hunt knows.
 * </p>
 *
 * <p>
 * The tileset names the auto-tiling rules of its terrains ({@code levels/hollow.autotile}, ADR-0320): a level made
 * by {@link Wilds} is shaped by them, and the drawn level has its ground (with the rounded corners of the dirt and of
 * the ash, ADR-0305) and the banks of its water shaped by them when it is loaded, which leaves them as drawn.
 * </p>
 *
 * <p>
 * The low props of the layer {@value #THINGS_LAYER} (a rock, small stones, a bush, a stump, a grave, a cross, old
 * bones) are listed apart, from the farthest to the nearest by the middle of their base ({@link #getLows()}): the view
 * draws their upright part among the walkers, so that they sort with them by their feet (ADR-0313).
 * </p>
 *
 * <p>
 * The water tiles of the tileset are animated tiles, its shimmer (REQ-MAP-013, ADR-0268): {@link #update(double)}
 * advances them with the step of the hunt, so they stand still while the game is paused. Half of the crests of the
 * cliffs are the other half mirrored left to right (REQ-MAP-012).
 * </p>
 *
 * @since 11.0.0
 */
public final class Level
{
    /** The level of the game. */
    static final ResourceKey MAP = new ResourceKey("levels/hollow.tmj");
    /** Name of the layer of the ground. */
    static final String GROUND_LAYER = "ground";
    /** Name of the layer of what stands on the ground. */
    static final String THINGS_LAYER = "things";
    /** Name of the layer of what rises above the walkers. */
    static final String TOPS_LAYER = "tops";

    /** Type of a prop. */
    static final String TYPE_PROP = "prop";
    /** Type of the start. */
    static final String TYPE_START = "start";
    /** Type of a monster. */
    static final String TYPE_MONSTER = "monster";
    /** Type of a lair. */
    static final String TYPE_LAIR = "lair";
    /** Property of the kind of a monster, a lair or a prop. */
    static final String KIND = "kind";
    /** How far the walls of a shelter are looked for, in cells. */
    private static final int ROOM = 6;
    /** Sides of a shelter with a wall. */
    private static final int CLOSED_SIDES = 3;
    /** Horizontal direction of each side of a cell. */
    private static final int[] SIDES_X =
    {
        1, -1, 0, 0
    };
    /** Vertical direction of each side of a cell. */
    private static final int[] SIDES_Y =
    {
        0, 0, 1, -1
    };

    /**
     * Loads the level, the layer {@value #THINGS_LAYER} shaped by the auto-tiling rules of its tileset (ADR-0320).
     *
     * @param resources The resources of the game.
     * @param group The sheet group its tileset joins.
     * @return The level.
     */
    public static Level load(Resources resources, SheetGroup group)
    {
        final TiledLayers loaded = new TiledMapLoader(resources).loadLayers(group, MAP);
        loaded.layers().getMap(GROUND_LAYER).autoTile();
        loaded.layers().getMap(THINGS_LAYER).autoTile();
        return new Level(loaded);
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

    /**
     * Reads the cells a walker can enter: those without a solid tile.
     *
     * @param things The layer of what stands on the ground.
     * @return The cells, row by row from the bottom.
     */
    private static boolean[] open(TileMap things)
    {
        final int width = things.getWidth();
        final boolean[] open = new boolean[width * things.getHeight()];
        for (int y = 0; y < things.getHeight(); y++)
        {
            for (int x = 0; x < width; x++)
            {
                open[y * width + x] = things.isEmpty(x, y)
                                      || things.getTileset().getCollision(things.get(x, y)) != TileCollision.SOLID;
            }
        }
        return open;
    }

    /**
     * Lists the props, from the farthest to the nearest, each row from the left: the order they are drawn in.
     *
     * @param objects The objects of the props.
     * @return The props, with their kind.
     */
    private static List<Prop> props(List<TiledObject> objects)
    {
        final List<Prop> props = new ArrayList<>();
        for (final TiledObject object : objects)
        {
            props.add(new Prop(PropKind.of(object.getProperty(KIND, "")), object.getCenterX(), object.getCenterY()));
        }
        props.sort(Level::compare);
        return Collections.unmodifiableList(props);
    }

    /**
     * Lists the low props of the layer of what stands on the ground, from the farthest to the nearest by the middle of
     * their base, each row from the left: the order they are drawn in.
     *
     * @param things The layer of what stands on the ground.
     * @return The low props, unmodifiable.
     */
    private static List<Low> lows(TileMap things)
    {
        final List<Low> lows = new ArrayList<>();
        for (int y = 0; y < things.getHeight(); y++)
        {
            for (int x = 0; x < things.getWidth(); x++)
            {
                if (!things.isEmpty(x, y) && Tiles.getUpright(things.get(x, y)) >= 0)
                {
                    lows.add(new Low(things.get(x, y), x, y));
                }
            }
        }
        lows.sort(Level::compare);
        return Collections.unmodifiableList(lows);
    }

    /**
     * Orders two low props as they are drawn.
     *
     * @param first The first one.
     * @param second The second one.
     * @return A negative value if the first is drawn before the second.
     */
    private static int compare(Low first, Low second)
    {
        final int bases = Double.compare(second.getBase(), first.getBase());
        return bases == 0 ? Integer.compare(first.column(), second.column()) : bases;
    }

    /**
     * Orders two props as they are drawn.
     *
     * @param first The first prop.
     * @param second The second prop.
     * @return A negative value if the first is drawn before the second.
     */
    private static int compare(Prop first, Prop second)
    {
        final int rows = Double.compare(second.y(), first.y());
        return rows == 0 ? Double.compare(first.x(), second.x()) : rows;
    }

    /** The layers. */
    private final MapLayers layers;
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
    /** The props. */
    private final List<Prop> props;
    /** The low props of the layer of what stands on the ground. */
    private final List<Low> lows;

    /**
     * Reads the layers.
     *
     * @param loaded The layers and the objects of the map.
     * @throws IllegalArgumentException If a layer is missing, the map has not one start, a kind is unknown, or a
     *             prop stands outside the map.
     */
    Level(TiledLayers loaded)
    {
        layers = loaded.layers();
        ground = layers.getMap(GROUND_LAYER);
        things = layers.getMap(THINGS_LAYER);
        tops = layers.getMap(TOPS_LAYER);
        width = things.getWidth();
        height = things.getHeight();
        passable = open(things);
        final List<TiledObject> starts = loaded.getObjects(TYPE_START);
        if (starts.size() != 1)
        {
            throw new IllegalArgumentException("Not one start: " + starts.size());
        }
        start = starts.get(0);
        monsters = places(loaded.getObjects(TYPE_MONSTER));
        lairs = places(loaded.getObjects(TYPE_LAIR));
        props = props(loaded.getObjects(TYPE_PROP));
        lows = lows(things);
        for (final Prop prop : props)
        {
            root(prop);
        }
    }

    /**
     * Closes the cell of a tree to the paths.
     *
     * @param prop The prop.
     * @throws IllegalArgumentException If the prop stands outside the map.
     */
    private void root(Prop prop)
    {
        final int x = (int) Math.floor(prop.x());
        final int y = (int) Math.floor(prop.y());
        final boolean inside = x >= 0 && x < width && y >= 0 && y < height;
        if (!inside)
        {
            throw new IllegalArgumentException("Prop outside the map: " + prop);
        }
        if (prop.kind() != PropKind.BARREL && prop.kind().isStanding())
        {
            passable[y * width + x] = false;
        }
    }

    /**
     * Advances the animated tiles of the layers, the shimmer of the water, in game time.
     *
     * @param seconds The step, in seconds, zero or positive.
     */
    void update(double seconds)
    {
        layers.update(seconds);
    }

    /**
     * Closes the maps of the layers.
     */
    public void close()
    {
        layers.close();
    }

    /**
     * Returns the width of the level.
     *
     * @return The width, in tiles.
     */
    public int getWidth()
    {
        return width;
    }

    /**
     * Returns the height of the level.
     *
     * @return The height, in tiles.
     */
    public int getHeight()
    {
        return height;
    }

    /**
     * Copies the cells a walker can enter when a hunt starts, for the {@link Field} of the hunt, which changes them.
     *
     * @return The cells, row by row from the bottom.
     */
    boolean[] copyPassable()
    {
        return passable.clone();
    }

    /**
     * Tells whether a walker can enter a cell of the map.
     *
     * @param x The column, inside the map.
     * @param y The row, from the bottom, inside the map.
     * @return {@code true} if nothing solid stands in it.
     */
    boolean isPassable(int x, int y)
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
    public boolean isFree(int x, int y)
    {
        final boolean inside = x >= 0 && x < width && y >= 0 && y < height;
        return inside && passable[y * width + x];
    }

    /**
     * Tells whether a cell holds a wall, a pillar or a cliff.
     *
     * @param x The column, in the map or not.
     * @param y The row, from the bottom, in the map or not.
     * @return {@code true} if it stops the light; {@code false} outside the map.
     */
    public boolean isWall(int x, int y)
    {
        final boolean inside = x >= 0 && x < width && y >= 0 && y < height;
        return inside && !things.isEmpty(x, y) && Tiles.isWall(things.get(x, y));
    }

    /**
     * Tells what stands around a place: a house on a floor of boards, a chapel on an old paving, when walls stand on
     * at least three of its four sides, at most {@value #ROOM} cells away; a door or a breach may open the last side.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return The shelter, {@link Shelter#NONE} in the open air and outside the map.
     */
    public Shelter getShelter(double x, double y)
    {
        final int column = (int) Math.floor(x);
        final int row = (int) Math.floor(y);
        final boolean inside = column >= 0 && column < width && row >= 0 && row < height;
        if (!inside || ground.isEmpty(column, row))
        {
            return Shelter.NONE;
        }
        final Shelter floor = Tiles.getShelter(ground.get(column, row));
        int sides = 0;
        if (floor != Shelter.NONE)
        {
            for (int side = 0; side < SIDES_X.length; side++)
            {
                sides += isClosed(column, row, SIDES_X[side], SIDES_Y[side]) ? 1 : 0;
            }
        }
        return sides >= CLOSED_SIDES ? floor : Shelter.NONE;
    }

    /**
     * Tells whether a wall stands on a side of a cell, close to it.
     *
     * @param x The column.
     * @param y The row, from the bottom.
     * @param sideX The horizontal direction of the side.
     * @param sideY The vertical direction of the side.
     * @return {@code true} if it stands at most {@value #ROOM} cells away.
     */
    private boolean isClosed(int x, int y, int sideX, int sideY)
    {
        boolean closed = false;
        for (int i = 1; i <= ROOM && !closed; i++)
        {
            closed = isWall(x + i * sideX, y + i * sideY);
        }
        return closed;
    }

    /**
     * Returns the ground.
     *
     * @return The map of the layer {@value #GROUND_LAYER}.
     */
    public TileMap getGround()
    {
        return ground;
    }

    /**
     * Returns what stands on the ground.
     *
     * @return The map of the layer {@value #THINGS_LAYER}, whose solid tiles stop the walkers.
     */
    public TileMap getThings()
    {
        return things;
    }

    /**
     * Returns what rises above the walkers.
     *
     * @return The map of the layer {@value #TOPS_LAYER}.
     */
    public TileMap getTops()
    {
        return tops;
    }

    /**
     * Returns the horizontal coordinate of the start.
     *
     * @return The coordinate, in meters.
     */
    public double getStartX()
    {
        return start.getCenterX();
    }

    /**
     * Returns the vertical coordinate of the start.
     *
     * @return The coordinate, in meters.
     */
    public double getStartY()
    {
        return start.getCenterY();
    }

    /**
     * Returns the first monsters.
     *
     * @return Their places and kinds, not to be changed.
     */
    public List<Place> getMonsters()
    {
        return monsters;
    }

    /**
     * Returns the props.
     *
     * @return The trees, the barrels and the fires, from the farthest to the nearest, each row from the left;
     *         unmodifiable.
     */
    List<Prop> getProps()
    {
        return props;
    }

    /**
     * Returns the low props of the layer of what stands on the ground: a rock, small stones, a bush, a stump, a grave,
     * a cross, old bones (ADR-0313).
     *
     * @return The low props, from the farthest to the nearest by the middle of their base, each row from the left;
     *         unmodifiable.
     */
    public List<Low> getLows()
    {
        return lows;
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

    /**
     * A low prop of the layer of what stands on the ground, which sorts with the walkers by its base.
     *
     * @param tile The tile, one with an upright part ({@link Tiles#getUpright(int)}).
     * @param column The column of its cell.
     * @param row The row of its cell, from the bottom.
     * @since 11.0.0
     */
    public record Low(int tile, int column, int row)
    {
        /** Half of a size. */
        private static final double HALF = 0.5;

        /**
         * Returns the vertical coordinate of the middle of the base of the prop: the box that stops the walkers,
         * standing on the foot of its cell. A walker whose position is above it stands behind the prop.
         *
         * @return The coordinate, in meters.
         */
        public double getBase()
        {
            return row + Tiles.getFootprintHeight(tile) * HALF;
        }
    }

    /**
     * A prop of the level.
     *
     * @param kind The kind.
     * @param x The horizontal coordinate of the middle of its cell, in meters.
     * @param y The vertical coordinate of the middle of its cell, in meters.
     */
    record Prop(PropKind kind, double x, double y)
    {
        // Value type of the level.
    }
}
