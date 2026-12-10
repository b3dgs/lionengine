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
package com.b3dgs.lionengine.examples.tilemap;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMapLoader;
import com.b3dgs.lionengine.tilemap.TiledMapLoader;

/**
 * Loads a tile map saved by the Tiled map editor, renders it, and reports the error of a map outside the supported
 * subset (REQ-MAP-004, REQ-DEF-002, ADR-0028, ADR-0032, ADR-0088).
 *
 * <p>
 * The level {@code maps/level.tmj} is a Tiled JSON map of 10 by 4 tiles of 16 pixels, its tileset in its own file
 * {@code tilesets/ground.tsj}, named relative to the map, whose image {@code images/ground.png} is named relative to
 * the tileset, as Tiled writes them:
 * </p>
 *
 * <pre>
 * {
 *   "type": "map", "orientation": "orthogonal", "infinite": false,
 *   "width": 10, "height": 4, "tilewidth": 16, "tileheight": 16,
 *   "layers": [{"type": "tilelayer", "name": "ground", "width": 10, "height": 4,
 *               "data": [0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
 *                        0, 0, 0, 2, 2, 2, 2, 0, 0, 0,
 *                        0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
 *                        1, 1, 1, 1, 0, 1, 1, 1, 1, 1]}],
 *   "tilesets": [{"firstgid": 1, "source": "../tilesets/ground.tsj"}]
 * }
 *
 * {"type": "tileset", "image": "../images/ground.png", "imagewidth": 32, "imageheight": 16,
 *  "tilewidth": 16, "tileheight": 16, "columns": 2, "tilecount": 2}
 * </pre>
 *
 * <p>
 * A {@link TileMapLoader} reads it through {@link Resources} into the scene's {@link SheetGroup}: the
 * {@link TiledMapLoader} adds the tileset sheet under the key of the {@code .tsj} file, or uses it when another map
 * already added it, and returns a {@link TileMap} that holds its own handle on the group. Tiled writes the rows from
 * the top, so the last row of {@code data} is the bottom row of the map, {@code ty = 0}; a global tile id of
 * {@code 0} is {@link TileMap#EMPTY} and any other is the tile {@code gid - firstgid}. The data may also be base64,
 * uncompressed, zlib or gzip (the layer format options of Tiled). A map outside the subset, here one whose tile has
 * the hexagonal rotation flag, is a {@link DefinitionException} naming the file, the line, the column and the JSON
 * path, and adds nothing to the group.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileMapLoadExample
{
    /** Key of the level map. */
    public static final ResourceKey LEVEL = new ResourceKey("maps/level.tmj");
    /** Key of the tileset file, relative to the map {@code ../tilesets/ground.tsj}. */
    public static final ResourceKey TILESET = new ResourceKey("tilesets/ground.tsj");
    /** Key of the tileset image, relative to the tileset {@code ../images/ground.png}: 32 by 16 pixels. */
    public static final ResourceKey TILESET_IMAGE = new ResourceKey("images/ground.png");
    /** Key of a map with a tile of the hexagonal rotation flag, outside the subset. */
    public static final ResourceKey HEXAGONAL = new ResourceKey("maps/hexagonal.tmj");
    /** Width of the view in pixels: the whole map. */
    public static final int VIEW_WIDTH = 160;
    /** Height of the view in pixels: the whole map. */
    public static final int VIEW_HEIGHT = 64;

    /** Column of the hole in the ground. */
    private static final int HOLE = 4;
    /** Column of the first platform tile. */
    private static final int PLATFORM_START = 3;
    /** Row of the platform, from {@code 0} at the bottom. */
    private static final int PLATFORM_ROW = 2;
    /** Initial capacity of the command buffer. */
    private static final int CAPACITY = 64;

    /**
     * Private constructor.
     */
    private TileMapLoadExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Loads {@link #LEVEL}, reads some cells, renders the whole map, tries {@link #HEXAGONAL}, then releases the
     * scene's handle and closes the map.
     *
     * @param resources The resources holding the maps, the tileset and its image.
     * @param textures The texture store of the render backend.
     * @return What was read and drawn, and the error of the hexagonal map.
     */
    public static Result run(Resources resources, TextureStore textures)
    {
        // #region map-load
        final ImageCache cache = new ImageCache(resources, textures);
        final SheetGroup scene = new SheetGroup(cache);
        final TileMapLoader loader = new TiledMapLoader(resources);

        final TileMap map = loader.load(scene, LEVEL);
        // #endregion map-load
        DefinitionException error = null;
        try
        {
            loader.load(scene, HEXAGONAL);
        }
        catch (final DefinitionException exception)
        {
            error = exception;
        }

        final CommandBuffer commands = new CommandBuffer(VIEW_WIDTH, VIEW_HEIGHT, CAPACITY);
        commands.clear();
        map.render(commands, 0, 0, VIEW_WIDTH, VIEW_HEIGHT);

        final Result result = new Result(map.getWidth(),
                                         map.getHeight(),
                                         map.getTileset().getId(),
                                         map.get(0, 0),
                                         map.get(HOLE, 0),
                                         map.get(PLATFORM_START, PLATFORM_ROW),
                                         commands.size(),
                                         error);
        scene.release();
        map.close();
        return result;
    }

    /**
     * Result of the example.
     *
     * @param width The width of the map in tiles.
     * @param height The height of the map in tiles.
     * @param tileset The id of the tileset sheet: the key of the {@code .tsj} file.
     * @param ground The tile of the bottom-left cell: the ground, the first tile.
     * @param hole The tile of the hole in the ground: {@link TileMap#EMPTY}.
     * @param platform The tile of the first platform cell: the second tile.
     * @param commands The number of render commands of the whole map: one per non-empty tile.
     * @param error The error of the hexagonal map: its message gives the file, line, column and JSON path.
     * @since 11.0.0
     */
    public record Result(int width,
                         int height,
                         ResourceKey tileset,
                         int ground,
                         int hole,
                         int platform,
                         int commands,
                         DefinitionException error)
    {
        // Value type of the example.
    }
}
