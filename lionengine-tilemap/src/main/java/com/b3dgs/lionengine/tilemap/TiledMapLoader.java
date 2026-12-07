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
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads the tile maps of the Tiled map editor, in its JSON format ({@code .tmj} map, {@code .tsj} tileset), within
 * the subset of the engine (REQ-MAP-004, REQ-MAP-008, REQ-MAP-012, REQ-MAP-013, REQ-MAP-014, REQ-DEF-001, ADR-0028,
 * ADR-0032, ADR-0088, ADR-0090, ADR-0229, ADR-0236, ADR-0240).
 *
 * <p>
 * Accepted: an {@code orthogonal}, finite map with one tile layer and one tileset; several tile layers through
 * {@link #loadLayers(SheetGroup, ResourceKey)} only (REQ-MAP-011, ADR-0182). The tileset is embedded in the map
 * or in a {@code .tsj} file named by its {@code source}, and has one image cut into a grid ({@code tilewidth},
 * {@code tileheight}, {@code columns}, {@code tilecount}, {@code margin}, {@code spacing}), with the tile size of the
 * map. The layer data is a JSON array of global tile ids ({@code csv} encoding, the default) or {@code base64} of
 * unsigned 32-bit little-endian ids, uncompressed, {@code zlib} or {@code gzip}.
 * </p>
 *
 * <p>
 * Refused with a {@link DefinitionException}: another orientation (isometric, staggered, hexagonal), an infinite map,
 * several tile layers (but through {@link #loadLayers(SheetGroup, ResourceKey)}) or none, several tilesets or none, a
 * tileset without an image (an image collection), the hexagonal rotation flag of a tile (bit {@code 28}), its diagonal
 * flip flag on a map whose tiles are not square, a flip flag on an empty cell, {@code zstd} and any other compression
 * or encoding, a global tile id outside the tileset, a number of cells other than {@code width * height}, invalid
 * base64 or compressed data. Ignored: object, image and group layers, with the layers inside a group, the properties of
 * the map, the properties of the tileset but {@code autotile}, the properties of the tiles but {@code collision} and
 * the slope heights of a slope tile, and every field this list does not name, so that files of newer Tiled versions
 * still load.
 * </p>
 *
 * <p>
 * Collision (ADR-0032, ADR-0090): the entries of the tileset array {@code tiles} give the tile property
 * {@code collision}, of type {@code string}, {@code "empty"}, {@code "solid"}, {@code "one-way"} (ADR-0132) or
 * {@code "slope"}, set on the tileset of the map ({@link Tileset#setCollision(int, TileCollision)}); a tile without it
 * is {@link TileCollision#EMPTY}. A slope tile (REQ-MAP-014, ADR-0229, ADR-0240) also has the properties
 * {@code slope-left} and {@code slope-right}, of type {@code float} or {@code int}, the heights of its surface at its
 * left and right edges in {@code [0, 1]}, set with it ({@link Tileset#setSlope(int, double, double)}); on a tile that
 * is not a slope they are ignored. Refused with a {@link DefinitionException}, before the sheet enters the group: an
 * entry that is not an object, an {@code id} missing, outside {@code tilecount} or given twice, another type or value
 * of the property {@code collision}, a slope height missing, of another type, not a number or outside {@code [0, 1]}.
 * </p>
 *
 * <p>
 * Animated tiles (REQ-MAP-013, ADR-0229, ADR-0236): the array {@code animation} of an entry of {@code tiles} gives the
 * frames of the tile, each an object of a {@code tileid}, a tile of the tileset, and a {@code duration}, a positive
 * whole number of milliseconds read as {@code duration / 1000} seconds. The animation loops
 * ({@link com.b3dgs.lionengine.graphics.AnimationLoop#LOOP}, Tiled's only mode) and is set on the tileset of the map
 * ({@link Tileset#setAnimation(int, com.b3dgs.lionengine.graphics.Animation)}), starting at its first frame; an empty
 * array is no animation. Refused with a {@link DefinitionException}, before the sheet enters the group: a field that is
 * not an array of objects, a frame whose {@code tileid} or {@code duration} is missing or not an integer, a
 * {@code tileid} outside {@code tilecount}, a {@code duration} that is not positive.
 * </p>
 *
 * <p>
 * Auto-tiling (ADR-0032, ADR-0089): the custom property {@code autotile} of the tileset, of type {@code string} or
 * {@code file}, names a {@code lionengine.autotile} file, resolved relative to the file that holds the tileset like the
 * image; it is read by an {@link AutoTileRulesLoader} with the same JSON reader, its tiles checked against the
 * {@code tilecount} of the tileset, and set on the tileset of the map
 * ({@link Tileset#setAutoTileRules(AutoTileRules)}). Without the property, the tileset has
 * {@link AutoTileRules#NONE}. A missing rules file raises its {@link com.b3dgs.lionengine.resources.ResourceException},
 * an invalid one its {@link DefinitionException}; both before the sheet enters the group.
 * </p>
 *
 * <p>
 * Conversions: Tiled writes the rows from the top; the rows are flipped, so the first row of the data is the top row
 * of the map ({@code ty = height - 1}) and the cells start from the bottom-left one (ADR-0028, decision 2). A global
 * tile id of {@code 0} is {@link TileMap#EMPTY}; any other is the tile {@code gid - firstgid}, a cell index of the
 * tileset sheet, once its flags are taken out. The flip flags give the orientation of the cell
 * ({@link TileMap#getOrientation(int, int)}, ADR-0229): bit {@code 31} {@link TileOrientation#FLIP_HORIZONTAL}, bit
 * {@code 30} {@link TileOrientation#FLIP_VERTICAL}, bit {@code 29} {@link TileOrientation#FLIP_DIAGONAL}. The flags of
 * a tile object ({@code gid} of an object) are ignored.
 * </p>
 *
 * <p>
 * Keys: the {@code source} of the tileset is resolved relative to the folder of the map, and the {@code image} of the
 * tileset relative to the folder of the file that holds the tileset ({@code .tsj} or map); {@code ..} is allowed while
 * the path stays inside the root of the resources. The sheet id of the tileset is the key of its {@code .tsj} file, or
 * the key of the map for an embedded tileset (ADR-0032). When the group already holds a sheet under that id, it is
 * used as is, after a check of its cell size and cell count, so that several maps share one tileset.
 * </p>
 *
 * <p>
 * Errors: a missing or unreadable map, {@code .tsj} file or image raises the
 * {@link com.b3dgs.lionengine.resources.ResourceException} of its key; invalid content raises a
 * {@link DefinitionException} giving the key of the file, the line, the column and the JSON path of the faulty value.
 * The map and its tileset are read and checked, and the cells decoded, before the sheet enters the group, so a failed
 * load adds nothing to the group and holds no handle. Each file is read whole, up to the document limit of the JSON
 * reader. Threads: runtime thread only, like the group; the loader keeps no state between loads.
 * </p>
 *
 * @since 11.0.0
 */
public final class TiledMapLoader implements TileMapLoader
{
    /** Field of the external tileset file. */
    private static final String SOURCE = "source";

    /** The resources of the maps. */
    private final Resources resources;
    /** The JSON reader, with its limits. */
    private final JsonReader reader;
    /** The reader of the auto-tiling rules files. */
    private final AutoTileRulesLoader rulesLoader;

    /**
     * Creates a loader with the default limits of the JSON reader (ADR-0032).
     *
     * @param resources The resources the maps are read from (never {@code null}).
     * @throws IllegalArgumentException If the resources are {@code null}.
     */
    public TiledMapLoader(Resources resources)
    {
        this(resources, new JsonReader());
    }

    /**
     * Creates a loader with a JSON reader of chosen limits.
     *
     * @param resources The resources the maps are read from (never {@code null}).
     * @param reader The JSON reader (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public TiledMapLoader(Resources resources, JsonReader reader)
    {
        super();

        checkNotNull(resources, "Resources");
        checkNotNull(reader, "Reader");
        this.resources = resources;
        this.reader = reader;
        rulesLoader = new AutoTileRulesLoader(resources, reader);
    }

    /**
     * Checks that an argument is not {@code null}.
     *
     * @param value The argument.
     * @param name The name of the argument, for the message.
     * @throws IllegalArgumentException If the argument is {@code null}.
     */
    static void checkNotNull(Object value, String name)
    {
        if (value == null)
        {
            throw new IllegalArgumentException(name + " is null");
        }
    }

    /**
     * Checks that a group can be used on this thread, before any resource is read.
     *
     * @param group The group.
     * @throws IllegalStateException If the handle is released or the thread is not the owner of the cache.
     */
    static void checkUsable(SheetGroup group)
    {
        // The size is not needed: the call checks the handle and the thread.
        group.size();
    }

    @Override
    public TileMap load(SheetGroup group, ResourceKey key)
    {
        checkArguments(group, key);
        final TiledMap map = new TiledMap(read(key));
        return build(group, prepare(key, map), map).get(0);
    }

    /**
     * Loads a map with the objects of its object layers (REQ-MAP-010, ADR-0136): the tile map as
     * {@link #load(SheetGroup, ResourceKey)} gives it, and the objects of every {@code objectgroup} layer at the top
     * level, read by the rules of {@link TiledObject}; a map without object layer gives no object. The objects are
     * read before the tileset enters the group, so an invalid object leaves the group unchanged.
     *
     * @param group The sheet group of the caller, receiving the tileset sheet.
     * @param key The key of the map, a {@code .tmj} file.
     * @return The map and its objects; the caller closes the map.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the group is released or used on another thread than its owner.
     * @throws DefinitionException If the map, its tileset or an object is not valid (polygons, polylines, texts and
     *             rotated objects are refused).
     * @throws com.b3dgs.lionengine.resources.ResourceException If the map, its tileset or its image is missing.
     * @since 11.0.0
     */
    public TiledLevel loadLevel(SheetGroup group, ResourceKey key)
    {
        checkArguments(group, key);
        final TiledMap map = new TiledMap(read(key));
        final List<TiledObject> objects = TiledObjects.read(map.getObjectLayers(), map);
        return TiledObjects.level(build(group, prepare(key, map), map).get(0), objects);
    }

    /**
     * Loads a map of several tile layers, with the objects of its object layers (REQ-MAP-011, ADR-0182): one
     * {@link TileMap} per {@code tilelayer} at the top level, in the order of the file, the first one being the layer
     * Tiled draws at the bottom, and the objects as {@link #loadLevel(SheetGroup, ResourceKey)} gives them. A map with
     * one tile layer gives one tile map.
     *
     * <p>
     * Every layer has the size of the map and the rules of {@link #load(SheetGroup, ResourceKey)} for its data. The
     * tile maps share the sheet of the one tileset, entered once in the group, and each has its own cells and its own
     * {@link Tileset}, with the collision and the animation of each tile and the auto-tiling rules of the Tiled
     * tileset: a change of one layer changes no other, and the game chooses which layers collide by the maps it gives
     * to its collision. The name of a layer is its field {@code name}, empty when absent; names may repeat. The fields
     * {@code visible}, {@code opacity}, {@code tintcolor}, the offsets, the parallax factors and the properties of a
     * layer are ignored: the game draws each map on the layer and with the scroll it chooses. Every layer and every
     * object is read and checked before the tileset enters the group, so a failed load leaves the group unchanged.
     * </p>
     *
     * @param group The sheet group of the caller, receiving the tileset sheet.
     * @param key The key of the map, a {@code .tmj} file.
     * @return The tile maps of the tile layers, their names and the objects; the caller closes the maps
     *         ({@link TiledLayers#close()}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the group is released or used on another thread than its owner.
     * @throws DefinitionException If the map, a layer, its tileset or an object is not valid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the map, its tileset or its image is missing.
     * @since 11.0.0
     */
    public TiledLayers loadLayers(SheetGroup group, ResourceKey key)
    {
        checkArguments(group, key);
        final TiledMap map = new TiledMap(read(key), true);
        final List<TiledObject> objects = TiledObjects.read(map.getObjectLayers(), map);
        final Prepared prepared = prepare(key, map);
        return TiledObjects.layers(map.getTileLayers(), build(group, prepared, map), objects);
    }

    /**
     * Checks the arguments of a load.
     *
     * @param group The sheet group.
     * @param key The key of the map.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the group is released or used on another thread than its owner.
     */
    private static void checkArguments(SheetGroup group, ResourceKey key)
    {
        checkNotNull(group, "Group");
        checkNotNull(key, "Key");
        checkUsable(group);
    }

    /**
     * Reads and checks the tileset, the auto-tiling rules and the cells of every tile layer of a read map; nothing
     * enters a group.
     *
     * @param key The key of the map.
     * @param map The read map.
     * @return The tileset, its rules and the cells of each tile layer, in the order of the layers.
     * @throws DefinitionException If the tileset or a layer is not valid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the tileset or its rules file is missing.
     */
    private Prepared prepare(ResourceKey key, TiledMap map)
    {
        final TiledTileset tileset = readTileset(key, map.getTileset());
        tileset.checkTileSize(map.getTileWidth(), map.getTileHeight());
        final int firstGid = TiledTileset.readPositive(map.getTileset(), TiledTileset.FIRST_GID);
        final List<int[]> cells = new ArrayList<>();
        for (final Configuration layer : map.getTileLayers())
        {
            cells.add(TiledLayer.decode(layer,
                                        map.getWidth(),
                                        map.getHeight(),
                                        firstGid,
                                        tileset.getTileCount(),
                                        map.getTileWidth() == map.getTileHeight()));
        }
        AutoTileRules rules = AutoTileRules.NONE;
        final ResourceKey rulesKey = tileset.getRulesKey();
        if (rulesKey != null)
        {
            rules = rulesLoader.load(rulesKey, tileset.getTileCount());
        }
        return new Prepared(tileset, rules, cells);
    }

    /**
     * Puts the tileset in the group and creates the tile map of each tile layer over it.
     *
     * @param group The sheet group.
     * @param prepared The tileset, its rules and the cells of each tile layer.
     * @param map The read map.
     * @return The tile maps, in the order of the layers, at least one.
     */
    private static List<TileMap> build(SheetGroup group, Prepared prepared, TiledMap map)
    {
        final TiledTileset tileset = prepared.tileset();
        tileset.addTo(group);
        final List<TileMap> maps = new ArrayList<>();
        for (final int[] cells : prepared.cells())
        {
            final TileMap result = new TileMap(group, tileset.getId(), map.getWidth(), map.getHeight());
            System.arraycopy(cells, 0, result.getCells(), 0, cells.length);
            result.getTileset().setAutoTileRules(prepared.rules());
            tileset.setCollisions(result.getTileset());
            tileset.setAnimations(result.getTileset());
            maps.add(result);
        }
        return maps;
    }

    /**
     * Reads the tileset of a map, embedded or from its {@code .tsj} file.
     *
     * @param key The key of the map.
     * @param entry The tileset entry of the map.
     * @return The tileset.
     * @throws DefinitionException If the tileset is not valid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the {@code .tsj} file is missing or cannot be read.
     */
    private TiledTileset readTileset(ResourceKey key, Configuration entry)
    {
        final String source = entry.getString(SOURCE, null);
        if (source == null)
        {
            return new TiledTileset(key, entry);
        }
        final ResourceKey file = TiledTileset.resolve(entry, SOURCE, key, source);
        return new TiledTileset(file, read(file));
    }

    /**
     * Reads a JSON file whose root is an object.
     *
     * @param key The key of the file.
     * @return The root object.
     * @throws DefinitionException If the file is not valid JSON or its root is not an object.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the file is missing or cannot be read.
     */
    private Configuration read(ResourceKey key)
    {
        final byte[] bytes = resources.readBytes(key, reader.getMaxDocumentSize());
        return new Configuration(reader.read(bytes, key.path()).asObject());
    }

    /**
     * A map read and checked, before anything enters a group.
     *
     * @param tileset The tileset.
     * @param rules The auto-tiling rules of the tileset.
     * @param cells The cells of each tile layer, from the bottom row, in the order of the layers.
     */
    private record Prepared(TiledTileset tileset, AutoTileRules rules, List<int[]> cells)
    {
        // Value type of the loader.
    }
}
