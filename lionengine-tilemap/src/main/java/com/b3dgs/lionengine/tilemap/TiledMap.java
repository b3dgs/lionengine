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
package com.b3dgs.lionengine.tilemap;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonValue;

/**
 * The root object of a Tiled map file, checked against the subset of the loader (ADR-0032, ADR-0088).
 *
 * <p>
 * Fields read: {@code orientation} ({@code orthogonal} only), {@code infinite} ({@code false} by default, {@code true}
 * refused), {@code width} and {@code height} in tiles and {@code tilewidth} and {@code tileheight} in pixels
 * (positive), {@code layers} (exactly one {@code tilelayer} at the top level; the {@code objectgroup} layers at the top
 * level kept for {@link TiledObjects}, read by {@link TiledMapLoader#loadLevel} only (ADR-0135); {@code imagelayer} and
 * {@code group} layers ignored with their content; any other type refused) and {@code tilesets} (exactly one).
 * Other fields, properties included, are ignored.
 * </p>
 */
final class TiledMap
{
    /** Field of the layers. */
    private static final String LAYERS = "layers";
    /** Field of the tilesets. */
    private static final String TILESETS = "tilesets";
    /** Field of the orientation. */
    private static final String ORIENTATION = "orientation";
    /** Field of the infinite flag. */
    private static final String INFINITE = "infinite";
    /** Field of a layer type. */
    private static final String TYPE = "type";
    /** Supported orientation. */
    private static final String ORTHOGONAL = "orthogonal";
    /** Type of a tile layer. */
    private static final String TILE_LAYER = "tilelayer";
    /** Type of an object layer, ignored. */
    private static final String OBJECT_LAYER = "objectgroup";
    /** Type of an image layer, ignored. */
    private static final String IMAGE_LAYER = "imagelayer";
    /** Type of a group layer, ignored with its content. */
    private static final String GROUP_LAYER = "group";
    /** Largest number of cells of a map. */
    private static final long MAX_CELLS = Integer.MAX_VALUE;

    /** The width in tiles. */
    private final int width;
    /** The height in tiles. */
    private final int height;
    /** The tile width in pixels. */
    private final int tileWidth;
    /** The tile height in pixels. */
    private final int tileHeight;
    /** The tile layer. */
    private final Configuration layer;
    /** The tileset entry: an embedded tileset or a {@code source} and a {@code firstgid}. */
    private final Configuration tileset;
    /** The object layers at the top level, in their order. */
    private final List<Configuration> objectLayers = new ArrayList<>();

    /**
     * Reads and checks the root of a map.
     *
     * @param root The root object.
     * @throws DefinitionException If the map is not in the subset.
     */
    TiledMap(Configuration root)
    {
        super();

        final String orientation = root.getString(ORIENTATION);
        if (!ORTHOGONAL.equals(orientation))
        {
            throw root.createError(ORIENTATION, "Unsupported orientation: " + orientation);
        }
        if (root.getBoolean(INFINITE, false))
        {
            throw root.createError(INFINITE, "Infinite maps are not supported");
        }
        width = TiledTileset.readPositive(root, TiledLayer.WIDTH_FIELD);
        height = TiledTileset.readPositive(root, TiledLayer.HEIGHT_FIELD);
        if ((long) width * height > MAX_CELLS)
        {
            throw root.createError(TiledLayer.WIDTH_FIELD, "Too many cells: " + width + 'x' + height);
        }
        tileWidth = TiledTileset.readPositive(root, TiledTileset.TILE_WIDTH);
        tileHeight = TiledTileset.readPositive(root, TiledTileset.TILE_HEIGHT);
        layer = readLayer(root);
        tileset = readTileset(root);
    }

    /**
     * Finds the tile layer.
     *
     * @param root The root object.
     * @return The tile layer.
     * @throws DefinitionException If there is not exactly one tile layer, or a layer type is unknown.
     */
    private Configuration readLayer(Configuration root)
    {
        final JsonArray layers = root.getArray(LAYERS);
        Configuration found = null;
        for (int i = 0; i < layers.size(); i++)
        {
            final Configuration current = new Configuration(layers.get(i).asObject());
            final String type = current.getString(TYPE);
            if (TILE_LAYER.equals(type))
            {
                if (found != null)
                {
                    throw current.createError(TYPE, "Several tile layers are not supported");
                }
                found = current;
            }
            else if (OBJECT_LAYER.equals(type))
            {
                objectLayers.add(current);
            }
            else if (!isIgnored(type))
            {
                throw current.createError(TYPE, "Unknown layer type: " + type);
            }
        }
        if (found == null)
        {
            throw root.createError(LAYERS, "No tile layer");
        }
        return found;
    }

    /**
     * Tells whether a layer type is ignored.
     *
     * @param type The type.
     * @return {@code true} for an image or group layer.
     */
    private static boolean isIgnored(String type)
    {
        return IMAGE_LAYER.equals(type) || GROUP_LAYER.equals(type);
    }

    /**
     * Finds the tileset entry.
     *
     * @param root The root object.
     * @return The entry.
     * @throws DefinitionException If there is not exactly one tileset.
     */
    private static Configuration readTileset(Configuration root)
    {
        final JsonArray tilesets = root.getArray(TILESETS);
        if (tilesets.size() == 0)
        {
            throw root.createError(TILESETS, "No tileset");
        }
        if (tilesets.size() > 1)
        {
            final JsonValue second = tilesets.get(1);
            throw new DefinitionException("Several tilesets are not supported", second, null, TILESETS);
        }
        return new Configuration(tilesets.get(0).asObject());
    }

    /**
     * Returns the width.
     *
     * @return The width in tiles.
     */
    int getWidth()
    {
        return width;
    }

    /**
     * Returns the height.
     *
     * @return The height in tiles.
     */
    int getHeight()
    {
        return height;
    }

    /**
     * Returns the tile width.
     *
     * @return The tile width in pixels.
     */
    int getTileWidth()
    {
        return tileWidth;
    }

    /**
     * Returns the tile height.
     *
     * @return The tile height in pixels.
     */
    int getTileHeight()
    {
        return tileHeight;
    }

    /**
     * Returns the tile layer.
     *
     * @return The layer object.
     */
    Configuration getLayer()
    {
        return layer;
    }

    /**
     * Returns the object layers at the top level.
     *
     * @return The layers, in their order.
     */
    List<Configuration> getObjectLayers()
    {
        return objectLayers;
    }

    /**
     * Returns the tileset entry.
     *
     * @return The entry object.
     */
    Configuration getTileset()
    {
        return tileset;
    }
}
