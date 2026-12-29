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

/**
 * The root object of a Tiled map file, checked against the subset of the loader (ADR-0032, ADR-0088).
 *
 * <p>
 * Fields read: {@code orientation} and the shape of the grid ({@link TiledGrid}), {@code infinite} ({@code false} by
 * default, {@code true} refused), {@code width} and {@code height} in tiles (positive, at most {@link
 * TileMap#MAX_CELLS} cells) and {@code tilewidth} and {@code tileheight} in pixels (positive), {@code layers} (exactly
 * one {@code tilelayer} at the top level, or one and more for {@link TiledMapLoader#loadLayers} (ADR-0182); the {@code
 * objectgroup} layers at the top level kept for {@link TiledObjects}, read by {@link TiledMapLoader#loadLayers} only
 * (ADR-0136); {@code imagelayer} and {@code group} layers ignored with their content; any other type refused) and
 * {@code tilesets} (one or more, in the order of the file, ADR-0291). On a map that is not orthogonal, the tile layer
 * with the custom property {@value #HEIGHT_STEP} gives the heights of the ground and is no layer to draw (REQ-MAP-030,
 * ADR-0617); a second one is refused. Other fields and properties are ignored.
 * </p>
 */
final class TiledMap
{
    /** Field of the layers. */
    private static final String LAYERS = "layers";
    /** Field of the tilesets. */
    private static final String TILESETS = "tilesets";
    /** Field of the infinite flag. */
    private static final String INFINITE = "infinite";
    /** Field of a layer type. */
    private static final String TYPE = "type";
    /** Type of a tile layer. */
    private static final String TILE_LAYER = "tilelayer";
    /** Custom property of the tile layer that gives the heights of the ground: the pixels of a step (ADR-0617). */
    static final String HEIGHT_STEP = "heightStep";
    /** Type of an object layer, kept for {@link TiledObjects}. */
    private static final String OBJECT_LAYER = "objectgroup";
    /** Type of an image layer, ignored. */
    private static final String IMAGE_LAYER = "imagelayer";
    /** Type of a group layer, ignored with its content. */
    private static final String GROUP_LAYER = "group";

    /** The width in tiles. */
    private final int width;
    /** The height in tiles. */
    private final int height;
    /** The shape of the grid. */
    private final TiledGrid grid;
    /** The tile width in pixels. */
    private final int tileWidth;
    /** The tile height in pixels. */
    private final int tileHeight;
    /** The tile layers at the top level, in their order: the first one is drawn at the bottom. */
    private final List<Configuration> tileLayers = new ArrayList<>();
    /** The tile layer of the heights, {@code null} for none. */
    private Configuration heightLayer;
    /** The tileset entries, in the order of the file: each an embedded tileset or a {@code source}, and a firstgid. */
    private final List<Configuration> tilesetEntries = new ArrayList<>();
    /** The object layers at the top level, in their order. */
    private final List<Configuration> objectLayers = new ArrayList<>();

    /**
     * Reads and checks the root of a map with exactly one tile layer.
     *
     * @param root The root object.
     * @throws DefinitionException If the map is not in the subset.
     */
    TiledMap(Configuration root)
    {
        this(root, false);
    }

    /**
     * Reads and checks the root of a map.
     *
     * @param root The root object.
     * @param several {@code true} to accept several tile layers and every shape of grid, {@code false} to refuse a
     *            second layer and any orientation but the orthogonal one.
     * @throws DefinitionException If the map is not in the subset.
     */
    TiledMap(Configuration root, boolean several)
    {
        super();

        if (root.getBoolean(INFINITE, false))
        {
            throw root.createError(INFINITE, "Infinite maps are not supported");
        }
        width = TiledTileset.readPositive(root, TiledLayer.WIDTH_FIELD);
        height = TiledTileset.readPositive(root, TiledLayer.HEIGHT_FIELD);
        TileCells.checkMapSize(root, TiledLayer.WIDTH_FIELD, width, height, 1);
        grid = TiledGrid.read(root, several, width, height);
        tileWidth = TiledTileset.readPositive(root, TiledTileset.TILE_WIDTH);
        tileHeight = TiledTileset.readPositive(root, TiledTileset.TILE_HEIGHT);
        readLayers(root, several);
        readTilesets(root);
    }

    /**
     * Finds the tile layers and the object layers.
     *
     * @param root The root object.
     * @param several {@code true} to accept several tile layers.
     * @throws DefinitionException If there is no tile layer, a second one that is not accepted, or a layer type is
     *             unknown.
     */
    private void readLayers(Configuration root, boolean several)
    {
        final JsonArray layers = root.getArray(LAYERS);
        for (int i = 0; i < layers.size(); i++)
        {
            final Configuration current = new Configuration(layers.get(i).asObject());
            final String type = current.getString(TYPE);
            if (TILE_LAYER.equals(type))
            {
                addTileLayer(current, several);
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
        if (tileLayers.isEmpty())
        {
            throw root.createError(LAYERS, "No tile layer");
        }
    }

    /**
     * Keeps a tile layer, to draw or of heights.
     *
     * @param layer The tile layer.
     * @param several {@code true} to accept several tile layers.
     * @throws DefinitionException If it is a second layer that is not accepted, or a second layer of heights.
     */
    private void addTileLayer(Configuration layer, boolean several)
    {
        if (!isHeights(layer))
        {
            if (!several && !tileLayers.isEmpty())
            {
                throw layer.createError(TYPE, "Several tile layers are not supported");
            }
            tileLayers.add(layer);
        }
        else if (heightLayer == null)
        {
            heightLayer = layer;
        }
        else
        {
            throw layer.createError(TYPE, "Several layers of heights: property " + HEIGHT_STEP);
        }
    }

    /**
     * Tells whether a tile layer gives the heights of the ground.
     *
     * @param layer The tile layer.
     * @return {@code true} on a map that is not orthogonal, for a layer with the property of the heights.
     */
    private boolean isHeights(Configuration layer)
    {
        return grid.getLayout() != null
               && TiledTileset.findProperty(layer.getArray(TiledTileset.PROPERTIES, null), HEIGHT_STEP) != null;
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
     * Finds the tileset entries.
     *
     * @param root The root object.
     * @throws DefinitionException If there is no tileset, or an entry is not an object.
     */
    private void readTilesets(Configuration root)
    {
        final JsonArray entries = root.getArray(TILESETS);
        if (entries.size() == 0)
        {
            throw root.createError(TILESETS, "No tileset");
        }
        for (int i = 0; i < entries.size(); i++)
        {
            tilesetEntries.add(new Configuration(entries.get(i).asObject()));
        }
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
     * Returns the shape of the grid.
     *
     * @return The grid, with the layout of a map that is not orthogonal.
     */
    TiledGrid getGrid()
    {
        return grid;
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
     * Returns the tile layers at the top level.
     *
     * @return The layer objects, in their order, without the one of the heights, at least one; exactly
     *         one unless several were accepted.
     */
    List<Configuration> getTileLayers()
    {
        return tileLayers;
    }

    /**
     * Returns the tile layer of the heights of the ground.
     *
     * @return The layer object, {@code null} for none.
     */
    Configuration getHeightLayer()
    {
        return heightLayer;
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
     * Returns the tileset entries.
     *
     * @return The entry objects, in the order of the file, at least one.
     */
    List<Configuration> getTilesets()
    {
        return tilesetEntries;
    }
}
