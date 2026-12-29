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
package com.b3dgs.lionengine.level;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.tilemap.TileHeights;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The model of a level (ADR-0333, ADR-0380, ADR-0612, REQ-EDIT-008, REQ-MAP-028): its size, its layers, its properties
 * and the resources it names, read whole and checked by {@link LevelReader}, written by {@link LevelWriter}.
 *
 * <p>
 * A plain record of the file: no image, no tile map and no object. The level spans {@code [0, width * tileSize]} by
 * {@code [0, height * tileSize]} meters from its origin, the bottom-left corner of its cell {@code (0, 0)}, Y up, as
 * {@link TileMap#setPlacement(double, double, double)} places a map at {@code (0, 0)} with the tile size of the level.
 * Every tile layer has the size of the level. The properties are the values of the schema the game gives for its
 * levels, as read: the game reads them through its parameters ({@code new Configuration(level.properties())}); read
 * from a level file, they are its JSON object, located in the file. Two levels are equal when their properties have the
 * same content.
 * </p>
 *
 * <p>
 * A level whose {@link LevelGrid} is not square is measured on its image: the box of a cell is {@code tileSize} meters
 * wide, and the positions of its objects and its shapes are where they are seen. {@link LevelCells} gives its size and
 * its cells.
 * </p>
 *
 * <p>
 * A game finds what it needs by the lookups ({@link #getTileLayer(String)}, {@link #findEntry(String)},
 * {@link #getCheckpoints()}, {@link #getExits()}) rather than by walking the layers; each makes a new list, so a game
 * keeps the result instead of asking for it at each step (ADR-0462).
 * </p>
 *
 * <p>
 * Immutable: any thread may read it, and a loading worker may read a level (ADR-0019).
 * </p>
 *
 * @param width The width of the level, in tiles: the columns of each tile layer.
 * @param height The height of the level, in tiles: the rows of each tile layer.
 * @param tileSize The side of a tile, in meters, positive; the width of a cell on a grid that is not square.
 * @param layers The layers, in drawing order from the bottom, of unique names; unmodifiable.
 * @param properties The values of the level properties, an empty object if none.
 * @param references The resources the level names.
 * @param grid The shape of its cells, square by default.
 * @param heights The heights of its ground, on a grid that is not square (REQ-MAP-030, ADR-0617); {@code null} for a
 *            flat ground.
 * @since 11.0.0
 */
public record Level(int width,
                    int height,
                    double tileSize,
                    List<LevelLayer> layers,
                    JsonObject properties,
                    LevelReferences references,
                    LevelGrid grid,
                    TileHeights heights)
{
    /** Error: heights on a square grid. */
    static final String ERROR_HEIGHTS = "Heights of the ground on a square grid";
    /** Multiplier of the hash of a component. */
    private static final int HASH = 31;

    /**
     * Creates a level of square cells.
     *
     * @param width The width of the level, in tiles, from {@code 1}.
     * @param height The height of the level, in tiles, from {@code 1}.
     * @param tileSize The side of a tile, in meters, positive and finite.
     * @param layers The layers, in drawing order from the bottom (never {@code null}, without {@code null}); copied.
     * @param properties The values of the level properties, kept as given; {@code null} for none, an empty object.
     * @param references The resources the level names; {@code null} for none, {@link LevelReferences#NONE}.
     * @throws IllegalArgumentException As the constructor with a grid.
     */
    public Level(int width,
                 int height,
                 double tileSize,
                 List<LevelLayer> layers,
                 JsonObject properties,
                 LevelReferences references)
    {
        this(width, height, tileSize, layers, properties, references, LevelGrid.SQUARE, null);
    }

    /**
     * Creates a level of a flat ground.
     *
     * @param width The width of the level, in tiles, from {@code 1}.
     * @param height The height of the level, in tiles, from {@code 1}.
     * @param tileSize The side of a tile, in meters, positive and finite.
     * @param layers The layers, in drawing order from the bottom (never {@code null}, without {@code null}); copied.
     * @param properties The values of the level properties, kept as given; {@code null} for none, an empty object.
     * @param references The resources the level names; {@code null} for none, {@link LevelReferences#NONE}.
     * @param grid The shape of its cells; {@code null} for {@link LevelGrid#SQUARE}.
     * @throws IllegalArgumentException As the constructor with heights.
     */
    public Level(int width,
                 int height,
                 double tileSize,
                 List<LevelLayer> layers,
                 JsonObject properties,
                 LevelReferences references,
                 LevelGrid grid)
    {
        this(width, height, tileSize, layers, properties, references, grid, null);
    }

    /**
     * Creates a level.
     *
     * @param width The width of the level, in tiles, from {@code 1}.
     * @param height The height of the level, in tiles, from {@code 1}.
     * @param tileSize The side of a tile, in meters, positive and finite ({@link TileMap#DEFAULT_TILE_SIZE} by
     *            default in a file).
     * @param layers The layers, in drawing order from the bottom (never {@code null}, without {@code null}); copied.
     * @param properties The values of the level properties, kept as given; {@code null} for none, an empty object.
     * @param references The resources the level names; {@code null} for none, {@link LevelReferences#NONE}.
     * @param grid The shape of its cells; {@code null} for {@link LevelGrid#SQUARE}.
     * @param heights The heights of its ground; {@code null} for a flat ground, the only one of a square grid.
     * @throws IllegalArgumentException If a dimension is below {@code 1}, a layer would have more than
     *             {@link TileMap#MAX_CELLS} cells, the tile size is not positive and finite, the layers or one of them
     *             is {@code null}, two layers have the same name, a tile layer is not of the size of the level, two
     *             entries have the same name or two checkpoints the same order (REQ-EDIT-014), the grid
     *             is refused at this size, or heights are given to a square grid or are not of the size of the level.
     */
    public Level
    {
        if (width < 1 || height < 1 || (long) width * height > TileMap.MAX_CELLS)
        {
            throw new IllegalArgumentException("Invalid size of a level: " + width + " x " + height);
        }
        Checks.positive(tileSize, "Tile size");
        layers = LevelChecks.copy(layers, "Layers");
        checkLayers(layers, width, height);
        checkPlaces(layers);
        if (properties == null)
        {
            properties = JsonContent.EMPTY;
        }
        if (references == null)
        {
            references = LevelReferences.NONE;
        }
        if (grid == null)
        {
            grid = LevelGrid.SQUARE;
        }
        grid.createLayout(width, height);
        checkHeights(heights, grid, width, height);
    }

    /**
     * Checks the heights of the ground.
     *
     * @param heights The heights, {@code null} for a flat ground.
     * @param grid The grid of the level.
     * @param width The width of the level.
     * @param height The height of the level.
     * @throws IllegalArgumentException If heights are given to a square grid or are not of the size of the level.
     */
    private static void checkHeights(TileHeights heights, LevelGrid grid, int width, int height)
    {
        if (heights != null && grid.isSquare())
        {
            throw new IllegalArgumentException(ERROR_HEIGHTS);
        }
        if (heights != null && (heights.getWidth() != width || heights.getHeight() != height))
        {
            throw new IllegalArgumentException("Heights not of the size of the level: " + heights);
        }
    }

    /**
     * Returns the tile layers.
     *
     * @return The tile layers, in drawing order from the bottom; a new list.
     * @since 11.0.0
     */
    public List<TileLayer> getTileLayers()
    {
        final List<TileLayer> found = new ArrayList<>();
        for (int i = 0; i < layers.size(); i++)
        {
            if (layers.get(i) instanceof final TileLayer tiles)
            {
                found.add(tiles);
            }
        }
        return found;
    }

    /**
     * Returns the object layers.
     *
     * @return The object layers, in the order of the layers; a new list.
     * @since 11.0.0
     */
    public List<ObjectLayer> getObjectLayers()
    {
        final List<ObjectLayer> found = new ArrayList<>();
        for (int i = 0; i < layers.size(); i++)
        {
            if (layers.get(i) instanceof final ObjectLayer objects)
            {
                found.add(objects);
            }
        }
        return found;
    }

    /**
     * Returns the tile layer of a name.
     *
     * @param name The name.
     * @return The tile layer.
     * @throws IllegalArgumentException If the level has no tile layer of that name (an object layer included).
     * @since 11.0.0
     */
    public TileLayer getTileLayer(String name)
    {
        if (findLayer(name) instanceof final TileLayer tiles)
        {
            return tiles;
        }
        throw new IllegalArgumentException("No tile layer: " + name);
    }

    /**
     * Returns the object layer of a name.
     *
     * @param name The name.
     * @return The object layer.
     * @throws IllegalArgumentException If the level has no object layer of that name (a tile layer included).
     * @since 11.0.0
     */
    public ObjectLayer getObjectLayer(String name)
    {
        if (findLayer(name) instanceof final ObjectLayer objects)
        {
            return objects;
        }
        throw new IllegalArgumentException("No object layer: " + name);
    }

    /**
     * Finds the layer of a name.
     *
     * @param name The name.
     * @return The layer, {@code null} if the level has none of that name.
     */
    private LevelLayer findLayer(String name)
    {
        LevelLayer found = null;
        for (int i = 0; i < layers.size() && found == null; i++)
        {
            if (layers.get(i).name().equals(name))
            {
                found = layers.get(i);
            }
        }
        return found;
    }

    /**
     * Returns the objects of every object layer: the order the objects of a level are created in.
     *
     * @return The objects, layer after layer, each in the order of the file; a new list.
     * @since 11.0.0
     */
    public List<LevelObject> getObjects()
    {
        final List<LevelObject> found = new ArrayList<>();
        for (final ObjectLayer layer : getObjectLayers())
        {
            found.addAll(layer.objects());
        }
        return found;
    }

    /**
     * Returns the entries of every object layer.
     *
     * @return The entries, of unique names, layer after layer, each in the order of the file; a new list.
     * @since 11.0.0
     */
    public List<LevelEntry> getEntries()
    {
        final List<LevelEntry> found = new ArrayList<>();
        for (final ObjectLayer layer : getObjectLayers())
        {
            found.addAll(layer.entries());
        }
        return found;
    }

    /**
     * Finds the entry of a name, the one an exit or a new game names.
     *
     * @param name The name.
     * @return The entry, {@code null} if the level has none of that name.
     * @since 11.0.0
     */
    public LevelEntry findEntry(String name)
    {
        LevelEntry found = null;
        final List<LevelEntry> entries = getEntries();
        for (int i = 0; i < entries.size() && found == null; i++)
        {
            if (entries.get(i).name().equals(name))
            {
                found = entries.get(i);
            }
        }
        return found;
    }

    /**
     * Returns the checkpoints of every object layer, by their order.
     *
     * @return The checkpoints, of unique orders, from the smallest order; a new list.
     * @since 11.0.0
     */
    public List<LevelCheckpoint> getCheckpoints()
    {
        final List<LevelCheckpoint> found = new ArrayList<>();
        for (final ObjectLayer layer : getObjectLayers())
        {
            found.addAll(layer.checkpoints());
        }
        found.sort((a, b) -> Integer.compare(a.order(), b.order()));
        return found;
    }

    /**
     * Returns the exits of every object layer.
     *
     * @return The exits, layer after layer, each in the order of the file; a new list.
     * @since 11.0.0
     */
    public List<LevelExit> getExits()
    {
        final List<LevelExit> found = new ArrayList<>();
        for (final ObjectLayer layer : getObjectLayers())
        {
            found.addAll(layer.exits());
        }
        return found;
    }

    /**
     * Checks that the names of the layers are unique, and that each tile layer has the size of the level.
     *
     * @param layers The layers.
     * @param width The width of the level.
     * @param height The height of the level.
     * @throws IllegalArgumentException If two layers have the same name, or a tile layer is of another size.
     */
    private static void checkLayers(List<LevelLayer> layers, int width, int height)
    {
        final Set<String> names = new HashSet<>();
        final int count = layers.size();
        for (int i = 0; i < count; i++)
        {
            final LevelLayer layer = layers.get(i);
            if (!names.add(layer.name()))
            {
                throw new IllegalArgumentException("Layer name given twice: " + layer.name());
            }
            if (layer instanceof final TileLayer tiles && (tiles.width() != width || tiles.height() != height))
            {
                throw new IllegalArgumentException("Tile layer of another size than the level: " + layer.name());
            }
        }
    }

    /**
     * Checks that the names of the entries and the orders of the checkpoints are unique in the level.
     *
     * @param layers The layers.
     * @throws IllegalArgumentException If two entries have the same name, or two checkpoints the same order.
     */
    private static void checkPlaces(List<LevelLayer> layers)
    {
        final Set<String> names = new HashSet<>();
        final Set<Integer> orders = new HashSet<>();
        final int count = layers.size();
        for (int i = 0; i < count; i++)
        {
            if (layers.get(i) instanceof final ObjectLayer objects)
            {
                final List<LevelEntry> entries = objects.entries();
                for (int j = 0; j < entries.size(); j++)
                {
                    LevelPlaces.checkUnique(names.add(entries.get(j).name()),
                                            LevelPlaces.ERROR_ENTRY,
                                            entries.get(j).name());
                }
                final List<LevelCheckpoint> checkpoints = objects.checkpoints();
                for (int j = 0; j < checkpoints.size(); j++)
                {
                    final int order = checkpoints.get(j).order();
                    LevelPlaces.checkUnique(orders.add(Integer.valueOf(order)), LevelPlaces.ERROR_ORDER, order);
                }
            }
        }
    }

    @Override
    public boolean equals(Object object)
    {
        boolean equal = object == this;
        if (!equal && object instanceof final Level other)
        {
            equal = width == other.width && height == other.height && Double.compare(tileSize, other.tileSize) == 0;
            equal = equal
                    && layers.equals(other.layers)
                    && JsonContent.same(properties, other.properties)
                    && references.equals(other.references)
                    && grid.equals(other.grid)
                    && Objects.equals(heights, other.heights);
        }
        return equal;
    }

    @Override
    public int hashCode()
    {
        int hash = width;
        hash = HASH * hash + height;
        hash = HASH * hash + Double.hashCode(tileSize);
        hash = HASH * hash + layers.hashCode();
        hash = HASH * hash + JsonContent.hash(properties);
        hash = HASH * hash + references.hashCode();
        hash = HASH * hash + grid.hashCode();
        return HASH * hash + Objects.hashCode(heights);
    }
}
