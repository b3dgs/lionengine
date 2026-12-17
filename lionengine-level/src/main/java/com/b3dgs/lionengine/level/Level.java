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

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The model of a level (ADR-0333, ADR-0380, REQ-EDIT-008): its size, its layers, its properties and the resources it
 * names, read whole and checked by {@link LevelReader}, written by {@link LevelWriter}.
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
 * Immutable: any thread may read it, and a loading worker may read a level (ADR-0019).
 * </p>
 *
 * @param width The width of the level, in tiles: the columns of each tile layer.
 * @param height The height of the level, in tiles: the rows of each tile layer.
 * @param tileSize The side of a tile, in meters, positive.
 * @param layers The layers, in drawing order from the bottom, of unique names; unmodifiable.
 * @param properties The values of the level properties, an empty object if none.
 * @param references The resources the level names.
 * @since 11.0.0
 */
public record Level(int width,
                    int height,
                    double tileSize,
                    List<LevelLayer> layers,
                    JsonObject properties,
                    LevelReferences references)
{
    /** Multiplier of the hash of a component. */
    private static final int HASH = 31;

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
     * @throws IllegalArgumentException If a dimension is below {@code 1}, a layer would have more than
     *             {@link Integer#MAX_VALUE} cells, the tile size is not positive and finite, the layers or one of them
     *             is {@code null}, two layers have the same name, a tile layer is not of the size of the level, two
     *             entries have the same name or two checkpoints the same order (REQ-EDIT-014).
     */
    public Level
    {
        if (width < 1 || height < 1 || (long) width * height > Integer.MAX_VALUE)
        {
            throw new IllegalArgumentException("Invalid size of a level: " + width + " x " + height);
        }
        if (tileSize <= 0.0 || !Double.isFinite(tileSize))
        {
            throw new IllegalArgumentException("Invalid tile size: " + tileSize);
        }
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
                    && references.equals(other.references);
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
        return HASH * hash + references.hashCode();
    }
}
